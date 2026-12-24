package com.quangln.tv.core.vietsub

import android.content.Context
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import com.quangln.tv.core.vod.VodVietnameseTranslator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import kotlin.coroutines.resume

enum class SubtitleGenreProfile {
    ANCIENT_WUXIA,
    ANIME_SCHOOL,
    MODERN_DRAMA,
    ACTION_CRIME,
    DOCUMENTARY
}

data class SubtitleMovieContext(
    val title: String = "",
    val category: String = "",
    val area: String = "",
    val overview: String = ""
)

/**
 * Context-aware 3-tier Zero-API-Key subtitle translator:
 *  - Tier 0: Disk phrase cache (LRU 3,000 entries)
 *  - Tier 1: Rolling context-seeded batch online translation (sentinel-delimited) with Entity Lock & Han-Viet glossary
 *  - Tier 2: 100% Offline Google ML Kit On-Device Translation fallback (~30 MB/lang, no API key)
 *  - Post-processing: Genre pronoun tuning (Wuxia/Xianxia, Anime)
 */
class SubtitleContextTranslator(
    private val context: Context,
    private val baseTranslator: VodVietnameseTranslator = VodVietnameseTranslator()
) {
    private val cacheLock = Any()
    private val phraseCache = object : LinkedHashMap<String, String>(512, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?): Boolean = size > MAX_CACHE_ENTRIES
    }
    private val mlTranslators = mutableMapOf<String, Translator>()
    private var cacheLoaded = false
    private var cacheDirtyWrites = 0

    private val cacheFile: File
        get() = File(context.filesDir, "vietsub_phrase_cache.tsv")

    fun detectGenreProfile(movie: SubtitleMovieContext): SubtitleGenreProfile {
        val blob = "${movie.title} ${movie.category} ${movie.area} ${movie.overview}".lowercase(Locale.ROOT)
        return when {
            WUXIA_KEYWORDS.any { it in blob } -> SubtitleGenreProfile.ANCIENT_WUXIA
            ANIME_KEYWORDS.any { it in blob } -> SubtitleGenreProfile.ANIME_SCHOOL
            ACTION_KEYWORDS.any { it in blob } -> SubtitleGenreProfile.ACTION_CRIME
            DOC_KEYWORDS.any { it in blob } -> SubtitleGenreProfile.DOCUMENTARY
            else -> SubtitleGenreProfile.MODERN_DRAMA
        }
    }

    suspend fun translateBatchWithContext(
        lines: List<String>,
        previousContextLines: List<String> = emptyList(),
        movieContext: SubtitleMovieContext = SubtitleMovieContext(),
        allowOfflineFallback: Boolean = true,
        sourceLangHint: String = "auto"
    ): Map<String, String> = withContext(Dispatchers.IO) {
        ensureCacheLoaded()
        val genre = detectGenreProfile(movieContext)
        val cleanInputs = lines.map { normalizeInput(it) }.filter { it.isNotEmpty() }.distinct()
        if (cleanInputs.isEmpty()) return@withContext emptyMap()

        val result = LinkedHashMap<String, String>(cleanInputs.size)
        val missing = mutableListOf<String>()

        for (line in cleanInputs) {
            if (!baseTranslator.needsTranslation(line, translateLatin = true)) {
                result[line] = polishByGenre(line, genre)
                continue
            }
            val key = "${genre.name}\t$line"
            val cached = synchronized(cacheLock) { phraseCache[key] }
            if (!cached.isNullOrBlank()) {
                result[line] = cached
            } else {
                missing.add(line)
            }
        }
        if (missing.isEmpty()) return@withContext result

        // Protect Han-Viet / Anime glossary entities before translation.
        val lockedItems = missing.map { applyEntityLock(it, genre) }

        // Tier 1: Context-seeded sentinel batch via free Google GTX / MyMemory translator.
        val batchTranslated = tryContextSeededBatch(lockedItems, previousContextLines.takeLast(2))
        val stillMissing = mutableListOf<Int>()

        for (i in missing.indices) {
            val rawLine = missing[i]
            val locked = lockedItems[i]
            val candidate = batchTranslated?.getOrNull(i)
            if (!candidate.isNullOrBlank() && candidate != locked.maskedText) {
                val restored = polishByGenre(restoreEntityLock(candidate, locked.tokens), genre)
                result[rawLine] = restored
                putCache("${genre.name}\t$rawLine", restored)
            } else {
                stillMissing.add(i)
            }
        }

        // Fallback to standard per-line online batch if sentinel formatting was disturbed.
        if (stillMissing.isNotEmpty()) {
            val fallbackRaw = stillMissing.map { lockedItems[it].maskedText }
            val fallbackMap = runCatching {
                baseTranslator.translateLinesToVietnamese(fallbackRaw, forceLatin = true)
            }.getOrDefault(emptyMap())
            val offlineQueue = mutableListOf<Int>()
            for (idx in stillMissing) {
                val locked = lockedItems[idx]
                val tr = fallbackMap[locked.maskedText]
                if (!tr.isNullOrBlank() && (!tr.equals(locked.maskedText, true) || baseTranslator.hasVietnameseDiacritics(tr))) {
                    val restored = polishByGenre(restoreEntityLock(tr, locked.tokens), genre)
                    result[missing[idx]] = restored
                    putCache("${genre.name}\t${missing[idx]}", restored)
                } else {
                    offlineQueue.add(idx)
                }
            }

            // Tier 2: 100% Offline Google ML Kit On-Device Translation fallback.
            if (offlineQueue.isNotEmpty() && allowOfflineFallback) {
                for (idx in offlineQueue) {
                    val orig = missing[idx]
                    val locked = lockedItems[idx]
                    val detected = resolveMlKitLang(orig, sourceLangHint)
                    val mlOut = if (detected != null) {
                        translateWithMlKitOffline(locked.maskedText, detected)
                    } else null
                    val finalLine = if (!mlOut.isNullOrBlank()) {
                        polishByGenre(restoreEntityLock(mlOut, locked.tokens), genre).also {
                            putCache("${genre.name}\t$orig", it)
                        }
                    } else {
                        orig
                    }
                    result[orig] = finalLine
                }
            } else {
                for (idx in offlineQueue) {
                    result[missing[idx]] = missing[idx]
                }
            }
        }

        persistCacheIfDirty()
        result
    }

    fun release() {
        synchronized(mlTranslators) {
            mlTranslators.values.forEach { runCatching { it.close() } }
            mlTranslators.clear()
        }
        persistCacheIfDirty(force = true)
    }

    private suspend fun tryContextSeededBatch(
        items: List<LockedText>,
        contextLines: List<String>
    ): List<String>? {
        if (items.size !in 2..6) return null
        val sb = StringBuilder()
        if (contextLines.isNotEmpty()) {
            sb.append("⟦C⟧ ").append(contextLines.joinToString(" ")).append('\n')
        }
        items.forEachIndexed { idx, it ->
            sb.append("⟦").append(idx).append("⟧ ").append(it.maskedText).append('\n')
        }
        val prompt = sb.toString().trim()
        val translatedMap = runCatching {
            baseTranslator.translateLinesToVietnamese(listOf(prompt), forceLatin = true)
        }.getOrNull() ?: return null
        val joinedOut = translatedMap[normalizeInput(prompt)] ?: translatedMap.values.firstOrNull() ?: return null
        if (joinedOut.isBlank()) return null

        val extracted = MutableList(items.size) { "" }
        for (i in items.indices) {
            val marker = "⟦$i⟧"
            val start = joinedOut.indexOf(marker)
            if (start < 0) return null
            val contentStart = start + marker.length
            val nextMarkerPos = if (i < items.lastIndex) {
                joinedOut.indexOf("⟦${i + 1}⟧", contentStart)
            } else {
                joinedOut.length
            }
            if (nextMarkerPos < contentStart) return null
            extracted[i] = joinedOut.substring(contentStart, nextMarkerPos).trim()
        }
        return if (extracted.all { it.isNotEmpty() }) extracted else null
    }

    private fun resolveMlKitLang(text: String, hint: String): String? {
        val normHint = hint.trim().lowercase(Locale.US)
        val detected = when (normHint) {
            "zh", "zh-cn", "zh-tw", "yue" -> TranslateLanguage.CHINESE
            "ja" -> TranslateLanguage.JAPANESE
            "ko" -> TranslateLanguage.KOREAN
            "en" -> TranslateLanguage.ENGLISH
            "fr" -> TranslateLanguage.FRENCH
            "ru" -> TranslateLanguage.RUSSIAN
            "es" -> TranslateLanguage.SPANISH
            else -> when (baseTranslator.detectForeignScriptLang(text)) {
                "zh-CN" -> TranslateLanguage.CHINESE
                "ja" -> TranslateLanguage.JAPANESE
                "ko" -> TranslateLanguage.KOREAN
                "ru" -> TranslateLanguage.RUSSIAN
                "th" -> TranslateLanguage.THAI
                else -> TranslateLanguage.ENGLISH
            }
        }
        return detected
    }

    private suspend fun translateWithMlKitOffline(text: String, sourceLang: String): String? {
        val translator = synchronized(mlTranslators) {
            mlTranslators.getOrPut(sourceLang) {
                val opts = TranslatorOptions.Builder()
                    .setSourceLanguage(sourceLang)
                    .setTargetLanguage(TranslateLanguage.VIETNAMESE)
                    .build()
                Translation.getClient(opts)
            }
        }
        val ready = suspendCancellableCoroutine<Boolean> { cont ->
            translator.downloadModelIfNeeded(DownloadConditions.Builder().build())
                .addOnSuccessListener { if (cont.isActive) cont.resume(true) }
                .addOnFailureListener { if (cont.isActive) cont.resume(false) }
        }
        if (!ready) return null
        return suspendCancellableCoroutine { cont ->
            translator.translate(text)
                .addOnSuccessListener { out -> if (cont.isActive) cont.resume(out.trim()) }
                .addOnFailureListener { if (cont.isActive) cont.resume(null) }
        }
    }

    private fun applyEntityLock(text: String, genre: SubtitleGenreProfile): LockedText {
        var masked = text
        val tokens = mutableListOf<Pair<String, String>>()
        val glossary = when (genre) {
            SubtitleGenreProfile.ANCIENT_WUXIA -> HAN_VIET_WUXIA_GLOSSARY
            SubtitleGenreProfile.ANIME_SCHOOL -> ANIME_HONORIFIC_GLOSSARY
            else -> COMMON_CJK_TITLE_GLOSSARY
        }
        for ((src, vi) in glossary) {
            if (masked.contains(src, ignoreCase = false)) {
                val placeholder = "__E${tokens.size}__"
                masked = masked.replace(src, " $placeholder ")
                tokens.add(placeholder to vi)
                if (tokens.size >= 8) break
            }
        }
        return LockedText(masked.replace(MULTI_SPACE_REGEX, " ").trim(), tokens)
    }

    private fun restoreEntityLock(text: String, tokens: List<Pair<String, String>>): String {
        var out = text
        for ((placeholder, vi) in tokens) {
            val loose = Regex(placeholder.replace("_", "\\s*_\\s*"), RegexOption.IGNORE_CASE)
            out = out.replace(placeholder, vi, ignoreCase = true)
            if (placeholder in out || loose.containsMatchIn(out)) {
                out = loose.replace(out, vi)
            }
        }
        return out.replace(MULTI_SPACE_REGEX, " ").trim()
    }

    private fun polishByGenre(text: String, genre: SubtitleGenreProfile): String {
        var out = text.replace(MULTI_SPACE_REGEX, " ").trim()
        if (genre == SubtitleGenreProfile.ANCIENT_WUXIA) {
            out = out
                .replace(WUXIA_TOI_BAO_BAN, "Ta bảo ngươi")
                .replace(WUXIA_XIN_HOI_BAN, "Xin hỏi các hạ")
                .replace(WUXIA_BAN_LA_AI, "Ngươi là ai")
                .replace(WUXIA_KHONG_CAN_BAN, "Không cần ngươi")
        } else if (genre == SubtitleGenreProfile.ANIME_SCHOOL) {
            out = out
                .replace(ANIME_SENPAI_REGEX, "đàn anh")
                .replace(ANIME_SENSEI_REGEX, "thầy")
        }
        return out
            .replace(" ,", ",")
            .replace(" .", ".")
            .replace(" ?", "?")
            .replace(" !", "!")
            .trim()
    }

    private fun normalizeInput(text: String): String =
        text.replace("\r", " ").replace("\n", " ").replace(MULTI_SPACE_REGEX, " ").trim()

    private fun ensureCacheLoaded() {
        if (cacheLoaded) return
        synchronized(cacheLock) {
            if (cacheLoaded) return
            cacheLoaded = true
            runCatching {
                if (cacheFile.exists()) {
                    cacheFile.forEachLine(Charsets.UTF_8) { line ->
                        val parts = line.split('\t', limit = 3)
                        if (parts.size == 3) {
                            phraseCache["${parts[0]}\t${parts[1]}"] = parts[2]
                        }
                    }
                }
            }
        }
    }

    private fun putCache(key: String, value: String) {
        synchronized(cacheLock) {
            phraseCache[key] = value
            cacheDirtyWrites++
        }
    }

    private fun persistCacheIfDirty(force: Boolean = false) {
        val snapshot = synchronized(cacheLock) {
            if (!force && cacheDirtyWrites < 20) return
            cacheDirtyWrites = 0
            phraseCache.entries.toList()
        }
        runCatching {
            val sb = StringBuilder(snapshot.size * 48)
            for ((k, v) in snapshot) {
                val safeV = v.replace('\t', ' ').replace('\n', ' ').trim()
                if (safeV.isNotEmpty()) sb.append(k).append('\t').append(safeV).append('\n')
            }
            cacheFile.writeText(sb.toString(), Charsets.UTF_8)
        }
    }

    private data class LockedText(
        val maskedText: String,
        val tokens: List<Pair<String, String>>
    )

    companion object {
        private const val MAX_CACHE_ENTRIES = 3_000
        private val MULTI_SPACE_REGEX = Regex("\\s+")

        private val WUXIA_KEYWORDS = listOf(
            "cổ trang", "tiên hiệp", "kiếm hiệp", "võ hiệp", "huyền huyễn", "tu tiên", "cung đấu",
            "triều đại", "vương phi", "hoàng đế", "wuxia", "xianxia", "historical", "古装", "武侠", "仙侠"
        )
        private val ANIME_KEYWORDS = listOf(
            "anime", "hoạt hình", "học đường", "isekai", "manga", "shonen", "animation", "动漫", "动画"
        )
        private val ACTION_KEYWORDS = listOf(
            "hành động", "hình sự", "tội phạm", "action", "crime", "thriller", "动作", "犯罪"
        )
        private val DOC_KEYWORDS = listOf(
            "tài liệu", "khoa học", "documentary", "history", "纪录片"
        )

        private val HAN_VIET_WUXIA_GLOSSARY = listOf(
            "师兄" to "sư huynh",
            "师姐" to "sư tỷ",
            "师弟" to "sư đệ",
            "师妹" to "sư muội",
            "师父" to "sư phụ",
            "师尊" to "sư tôn",
            "宗主" to "tông chủ",
            "掌门" to "chưởng môn",
            "长老" to "trưởng lão",
            "陛下" to "bệ hạ",
            "皇上" to "hoàng thượng",
            "太子" to "thái tử",
            "殿下" to "điện hạ",
            "公主" to "công chúa",
            "丞相" to "thừa tướng",
            "将军" to "tướng quân",
            "奴婢" to "nô tỳ",
            "属下" to "thuộc hạ",
            "在下" to "tại hạ",
            "前辈" to "tiền bối",
            "筑基" to "Trúc Cơ",
            "金丹" to "Kim Đan",
            "元婴" to "Nguyên Anh",
            "灵气" to "linh khí",
            "仙尊" to "Tiên Tôn",
            "魔尊" to "Ma Tôn",
            "大侠" to "đại hiệp",
            "江湖" to "giang hồ",
            "武林" to "võ lâm",
            "公子" to "công tử",
            "少爷" to "thiếu gia",
            "小姐" to "tiểu thư",
            "夫人" to "phu nhân"
        )

        private val ANIME_HONORIFIC_GLOSSARY = listOf(
            "先輩" to "đàn anh",
            "先生" to "thầy",
            "お兄ちゃん" to "anh hai",
            "お姉ちゃん" to "chị hai",
            "せんぱい" to "đàn anh",
            "선배" to "tiền bối",
            "선생님" to "thầy"
        )

        private val COMMON_CJK_TITLE_GLOSSARY = listOf(
            "师兄" to "sư huynh",
            "师父" to "sư phụ",
            "陛下" to "bệ hạ",
            "小姐" to "tiểu thư",
            "公子" to "công tử",
            "先生" to "tiên sinh"
        )

        private val WUXIA_TOI_BAO_BAN = Regex("(?i)\\btôi bảo bạn\\b")
        private val WUXIA_XIN_HOI_BAN = Regex("(?i)\\bxin hỏi bạn\\b")
        private val WUXIA_BAN_LA_AI = Regex("(?i)\\bbạn là ai\\b")
        private val WUXIA_KHONG_CAN_BAN = Regex("(?i)\\bkhông cần bạn\\b")
        private val ANIME_SENPAI_REGEX = Regex("(?i)\\bsenpai\\b")
        private val ANIME_SENSEI_REGEX = Regex("(?i)\\bsensei\\b")
    }
}
