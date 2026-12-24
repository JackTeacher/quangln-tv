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
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Locale
import java.util.concurrent.TimeUnit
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

data class SubtitleLlmCredentials(
    val groqApiKey: String = "",
    val geminiApiKey: String = "",
    val enabled: Boolean = true
) {
    val hasAnyKey: Boolean
        get() = enabled && (groqApiKey.trim().isNotEmpty() || geminiApiKey.trim().isNotEmpty())
}

/**
 * Context-aware 4-tier hybrid subtitle translator:
 *  - Tier 0: Disk phrase cache (LRU 3,000 entries)
 *  - Tier 1A: Fast Emotional Cinema LLM (Groq Llama / Gemini Flash Lite text-only) when user supplies a free key
 *  - Tier 1B: Rolling context-seeded online translation (sentinel-delimited, now supports 1-line Live TV!)
 *             with Entity Lock, Han-Viet glossary, spoken idioms & emotion harmonization (0 API Key)
 *  - Tier 2: 100% Offline Google ML Kit On-Device Translation fallback (~30 MB/lang, no API key)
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

    @Volatile
    private var llmCooldownUntilMs: Long = 0L

    private val llmHttp by lazy {
        OkHttpClient.Builder()
            .connectTimeout(4, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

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
        sourceLangHint: String = "auto",
        emotionHints: List<String> = emptyList(),
        speakerGenderHints: List<Boolean?> = emptyList(),
        llmCredentials: SubtitleLlmCredentials = SubtitleLlmCredentials()
    ): Map<String, String> = withContext(Dispatchers.IO) {
        ensureCacheLoaded()
        val genre = detectGenreProfile(movieContext)
        val useLlm = llmCredentials.hasAnyKey && System.currentTimeMillis() >= llmCooldownUntilMs

        // Keep original index metadata aligned with deduplicated normalized inputs
        val inputMeta = LinkedHashMap<String, Pair<String, Boolean?>>(lines.size)
        lines.forEachIndexed { idx, raw ->
            val norm = normalizeInput(raw)
            if (norm.isNotEmpty() && !inputMeta.containsKey(norm)) {
                inputMeta[norm] = (emotionHints.getOrNull(idx).orEmpty()) to speakerGenderHints.getOrNull(idx)
            }
        }
        if (inputMeta.isEmpty()) return@withContext emptyMap()

        val result = LinkedHashMap<String, String>(inputMeta.size)
        val missing = mutableListOf<String>()
        val missingEmotions = mutableListOf<String>()
        val missingGenders = mutableListOf<Boolean?>()

        for ((line, meta) in inputMeta) {
            val (emo, male) = meta
            if (!baseTranslator.needsTranslation(line, translateLatin = true)) {
                result[line] = polishWithEmotionAndGenre(line, genre, emo, male)
                continue
            }
            val llmKey = "LLM\t${genre.name}\t${emo.trim().uppercase(Locale.ROOT)}\t$line"
            val stdKey = "${genre.name}\t$line"
            val cached = synchronized(cacheLock) {
                if (useLlm) phraseCache[llmKey] else (phraseCache[llmKey] ?: phraseCache[stdKey])
            }
            if (!cached.isNullOrBlank()) {
                result[line] = cached
            } else {
                missing.add(line)
                missingEmotions.add(emo)
                missingGenders.add(male)
            }
        }
        if (missing.isEmpty()) return@withContext result

        // Protect Han-Viet / Anime glossary entities before translation.
        val lockedItems = missing.map { applyEntityLock(it, genre) }
        val contextSlice = previousContextLines.map { normalizeInput(it) }.filter { it.isNotEmpty() }.takeLast(3)

        // Tier 1A: Fast Emotional Cinema LLM (text-only on top of On-Device ASR).
        val llmTranslated = if (useLlm && missing.size in 1..6) {
            tryLlmEmotionalBatch(
                lines = missing,
                emotions = missingEmotions,
                genders = missingGenders,
                contextLines = contextSlice,
                movieContext = movieContext,
                genre = genre,
                credentials = llmCredentials
            )
        } else {
            null
        }

        val afterLlmMissing = mutableListOf<Int>()
        for (i in missing.indices) {
            val rawLine = missing[i]
            val candidate = llmTranslated?.getOrNull(i)?.trim()
            if (!candidate.isNullOrBlank()) {
                val emo = missingEmotions[i]
                val polished = cleanCinemaPunctuation(candidate, emo)
                result[rawLine] = polished
                putCache("LLM\t${genre.name}\t${emo.trim().uppercase(Locale.ROOT)}\t$rawLine", polished)
            } else {
                afterLlmMissing.add(i)
            }
        }
        if (afterLlmMissing.isEmpty()) {
            persistCacheIfDirty()
            return@withContext result
        }

        // Tier 1B: Context-seeded sentinel batch via free Google GTX / MyMemory translator (0 API Key).
        val subLocked = afterLlmMissing.map { lockedItems[it] }
        val batchTranslated = tryContextSeededBatch(subLocked, contextSlice.takeLast(2))
        val stillMissing = mutableListOf<Int>()

        for (pos in afterLlmMissing.indices) {
            val origIdx = afterLlmMissing[pos]
            val rawLine = missing[origIdx]
            val locked = lockedItems[origIdx]
            val candidate = batchTranslated?.getOrNull(pos)
            if (!candidate.isNullOrBlank() && candidate != locked.maskedText) {
                val restored = polishWithEmotionAndGenre(
                    text = restoreEntityLock(candidate, locked.tokens),
                    genre = genre,
                    emotionTag = missingEmotions[origIdx],
                    inferredMale = missingGenders[origIdx]
                )
                result[rawLine] = restored
                putCache("${genre.name}\t$rawLine", restored)
            } else {
                stillMissing.add(origIdx)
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
                    val restored = polishWithEmotionAndGenre(
                        text = restoreEntityLock(tr, locked.tokens),
                        genre = genre,
                        emotionTag = missingEmotions[idx],
                        inferredMale = missingGenders[idx]
                    )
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
                        polishWithEmotionAndGenre(
                            text = restoreEntityLock(mlOut, locked.tokens),
                            genre = genre,
                            emotionTag = missingEmotions[idx],
                            inferredMale = missingGenders[idx]
                        ).also {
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

    private fun tryLlmEmotionalBatch(
        lines: List<String>,
        emotions: List<String>,
        genders: List<Boolean?>,
        contextLines: List<String>,
        movieContext: SubtitleMovieContext,
        genre: SubtitleGenreProfile,
        credentials: SubtitleLlmCredentials
    ): List<String>? {
        val prompt = buildCinemaLlmPrompt(lines, emotions, genders, contextLines, movieContext, genre)
        val groqKey = credentials.groqApiKey.trim()
        if (groqKey.isNotEmpty()) {
            val out = callGroqTextChat(prompt, groqKey, "llama-3.3-70b-versatile")
                ?: callGroqTextChat(prompt, groqKey, "llama-3.1-8b-instant")
            val parsed = out?.let { parseNumberedBatchOutput(it, lines.size) }
            if (parsed != null) return parsed
        }
        val geminiKey = credentials.geminiApiKey.trim()
        if (geminiKey.isNotEmpty()) {
            val out = callGeminiTextChat(prompt, geminiKey, "gemini-2.5-flash-lite")
                ?: callGeminiTextChat(prompt, geminiKey, "gemini-2.0-flash")
            val parsed = out?.let { parseNumberedBatchOutput(it, lines.size) }
            if (parsed != null) return parsed
        }
        return null
    }

    private fun buildCinemaLlmPrompt(
        lines: List<String>,
        emotions: List<String>,
        genders: List<Boolean?>,
        contextLines: List<String>,
        movieContext: SubtitleMovieContext,
        genre: SubtitleGenreProfile
    ): String = buildString {
        val genreDesc = when (genre) {
            SubtitleGenreProfile.ANCIENT_WUXIA -> "cổ trang/kiếm hiệp (xưng hô ta/ngươi/huynh/đệ/tại hạ/các hạ)"
            SubtitleGenreProfile.ANIME_SCHOOL -> "anime/hoạt hình (tự nhiên, trẻ trung, tránh cứng nhắc)"
            SubtitleGenreProfile.ACTION_CRIME -> "hành động/hình sự (dứt khoát, căng thẳng, đúng sắc thái)"
            SubtitleGenreProfile.DOCUMENTARY -> "tài liệu/tin tức (chuẩn xác, trung lập, rõ nghĩa)"
            SubtitleGenreProfile.MODERN_DRAMA -> "phim tâm lý/điện ảnh hiện đại (tự nhiên, giàu cảm xúc)"
        }
        append("Bạn là biên dịch viên phụ đề điện ảnh chuyên nghiệp (thể loại: ").append(genreDesc).append(").\n")
        if (movieContext.title.isNotBlank()) {
            append("Kênh/Phim: ").append(movieContext.title.take(60)).append('\n')
        }
        if (contextLines.isNotEmpty()) {
            append("Mạch thoại trước:\n")
            contextLines.forEach { append("- ").append(it.take(120)).append('\n') }
        }
        append("Hãy dịch sát nghĩa, tự nhiên như phụ đề Netflix/rạp phim, hòa hợp cảm xúc & xưng hô nhất quán, gọn gàng dễ đọc (tối đa ~76 ký tự/câu). ")
        append("CHỈ trả về đúng định dạng ⟦i⟧ <câu tiếng Việt>, không giải thích thêm:\n")
        lines.forEachIndexed { idx, text ->
            val emoLabel = emotionHumanLabel(emotions.getOrNull(idx).orEmpty())
            val spkLabel = when (genders.getOrNull(idx)) {
                true -> "Nam"
                false -> "Nữ"
                null -> ""
            }
            val tags = listOf(emoLabel, spkLabel).filter { it.isNotEmpty() }.joinToString(", ")
            append("⟦").append(idx).append("⟧ ")
            if (tags.isNotEmpty()) append("(").append(tags).append(") ")
            append(text).append('\n')
        }
    }

    private fun emotionHumanLabel(rawTag: String): String {
        val t = rawTag.uppercase(Locale.ROOT)
        return when {
            "ANGRY" in t -> "giận dữ"
            "SAD" in t -> "buồn bã"
            "HAPPY" in t -> "vui vẻ"
            "SURPRISED" in t -> "ngạc nhiên"
            "FEAR" in t -> "lo sợ"
            else -> ""
        }
    }

    private fun callGroqTextChat(prompt: String, apiKey: String, model: String): String? {
        val body = JSONObject()
            .put("model", model)
            .put("temperature", 0.25)
            .put("max_tokens", 280)
            .put(
                "messages",
                JSONArray().put(JSONObject().put("role", "user").put("content", prompt))
            )
            .toString()
        val req = Request.Builder()
            .url("https://api.groq.com/openai/v1/chat/completions")
            .header("Authorization", "Bearer $apiKey")
            .header("Content-Type", "application/json")
            .post(body.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()
        return runCatching {
            llmHttp.newCall(req).execute().use { resp ->
                if (resp.code == 429 || resp.code == 401 || resp.code == 403) {
                    llmCooldownUntilMs = System.currentTimeMillis() + 30_000L
                    return@use null
                }
                if (!resp.isSuccessful) return@use null
                val json = JSONObject(resp.body?.string().orEmpty())
                json.optJSONArray("choices")
                    ?.optJSONObject(0)
                    ?.optJSONObject("message")
                    ?.optString("content")
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }
            }
        }.getOrNull()
    }

    private fun callGeminiTextChat(prompt: String, apiKey: String, model: String): String? {
        val body = JSONObject()
            .put(
                "contents",
                JSONArray().put(
                    JSONObject().put(
                        "parts",
                        JSONArray().put(JSONObject().put("text", prompt))
                    )
                )
            )
            .put(
                "generationConfig",
                JSONObject()
                    .put("temperature", 0.25)
                    .put("maxOutputTokens", 280)
            )
            .toString()
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey"
        val req = Request.Builder()
            .url(url)
            .header("Content-Type", "application/json")
            .post(body.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()
        return runCatching {
            llmHttp.newCall(req).execute().use { resp ->
                if (resp.code == 429 || resp.code == 401 || resp.code == 403) {
                    llmCooldownUntilMs = System.currentTimeMillis() + 30_000L
                    return@use null
                }
                if (!resp.isSuccessful) return@use null
                val json = JSONObject(resp.body?.string().orEmpty())
                json.optJSONArray("candidates")
                    ?.optJSONObject(0)
                    ?.optJSONObject("content")
                    ?.optJSONArray("parts")
                    ?.optJSONObject(0)
                    ?.optString("text")
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }
            }
        }.getOrNull()
    }

    private suspend fun tryContextSeededBatch(
        items: List<LockedText>,
        contextLines: List<String>
    ): List<String>? {
        if (items.isEmpty() || items.size > 6 || (items.size == 1 && contextLines.isEmpty())) return null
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

        return parseNumberedBatchOutput(joinedOut, items.size)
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

    private fun polishByGenre(text: String, genre: SubtitleGenreProfile): String =
        polishWithEmotionAndGenre(text, genre)

    private fun cleanCinemaPunctuation(text: String, emotionTag: String): String {
        var out = text.replace(MULTI_SPACE_REGEX, " ").trim()
            .replace(" ,", ",")
            .replace(" .", ".")
            .replace(" ?", "?")
            .replace(" !", "!")
            .replace("?.", "?")
            .replace("!.", "!")
            .replace(",,", ",")
            .trim()
        val emoUpper = emotionTag.uppercase(Locale.ROOT)
        if (out.isNotEmpty() && out.last() !in charArrayOf('.', '?', '!', '…', '。', '？', '！', '"', '\'')) {
            if (("ANGRY" in emoUpper || "SURPRISED" in emoUpper) && out.length <= 42) {
                out += "!"
            } else if ("SAD" in emoUpper && out.length <= 48) {
                out += "…"
            }
        }
        return out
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

        private val WUXIA_TOI_BAO_BAN = Regex("(?i)(?<!\\p{L})tôi bảo bạn(?!\\p{L})")
        private val WUXIA_XIN_HOI_BAN = Regex("(?i)(?<!\\p{L})xin hỏi bạn(?!\\p{L})")
        private val WUXIA_BAN_LA_AI = Regex("(?i)(?<!\\p{L})bạn là ai(?!\\p{L})")
        private val WUXIA_KHONG_CAN_BAN = Regex("(?i)(?<!\\p{L})không cần bạn(?!\\p{L})")
        private val ANIME_SENPAI_REGEX = Regex("(?i)(?<!\\p{L})senpai(?!\\p{L})")
        private val ANIME_SENSEI_REGEX = Regex("(?i)(?<!\\p{L})sensei(?!\\p{L})")

        private val SPOKEN_IDIOM_REPLACEMENTS: List<Pair<Regex, String>> = listOf(
            Regex("(?i)(?<!\\p{L})bạn đang đùa tôi à(?!\\p{L})") to "Đùa tôi à",
            Regex("(?i)(?<!\\p{L})bạn đùa tôi à(?!\\p{L})") to "Đùa tôi à",
            Regex("(?i)(?<!\\p{L})chuyện gì đang xảy ra vậy(?!\\p{L})") to "Chuyện gì vậy",
            Regex("(?i)(?<!\\p{L})cái quái gì đang xảy ra(?!\\p{L})") to "Chuyện quái gì vậy",
            Regex("(?i)(?<!\\p{L})không có vấn đề gì đâu(?!\\p{L})") to "Không sao đâu",
            Regex("(?i)(?<!\\p{L})không có gì phải lo đâu(?!\\p{L})") to "Đừng lo",
            Regex("(?i)(?<!\\p{L})tôi không thể tin được điều đó(?!\\p{L})") to "Không thể tin nổi",
            Regex("(?i)(?<!\\p{L})tôi không thể tin được(?!\\p{L})") to "Không thể tin nổi",
            Regex("(?i)(?<!\\p{L})hãy cẩn thận đi(?!\\p{L})") to "Cẩn thận đấy",
            Regex("(?i)(?<!\\p{L})hãy đi thôi nào(?!\\p{L})") to "Đi thôi nào",
            Regex("(?i)(?<!\\p{L})làm ơn hãy(?!\\p{L})") to "làm ơn",
            Regex("(?i)(?<!\\p{L})có chuyện gì với bạn vậy(?!\\p{L})") to "Cậu sao thế"
        )

        /**
         * Parses `⟦0⟧ ... ⟦1⟧ ...` (or fallback `[0]` / `0.` for single-line responses) from LLM or context batches.
         */
        internal fun parseNumberedBatchOutput(raw: String, expectedCount: Int): List<String>? {
            if (expectedCount <= 0 || raw.isBlank()) return null
            val text = raw.trim()

            // Primary marker: ⟦i⟧
            val extracted = MutableList(expectedCount) { "" }
            var foundAll = true
            for (i in 0 until expectedCount) {
                val marker = "⟦$i⟧"
                val start = text.indexOf(marker)
                if (start < 0) {
                    foundAll = false
                    break
                }
                val contentStart = start + marker.length
                val nextMarkerPos = if (i < expectedCount - 1) {
                    text.indexOf("⟦${i + 1}⟧", contentStart)
                } else {
                    text.length
                }
                if (nextMarkerPos < contentStart) {
                    foundAll = false
                    break
                }
                extracted[i] = text.substring(contentStart, nextMarkerPos).trim()
            }
            if (foundAll && extracted.all { it.isNotEmpty() }) {
                return extracted
            }

            // Secondary marker: [i]
            val bracketed = MutableList(expectedCount) { "" }
            var foundBracket = true
            for (i in 0 until expectedCount) {
                val marker = "[$i]"
                val start = text.indexOf(marker)
                if (start < 0) {
                    foundBracket = false
                    break
                }
                val contentStart = start + marker.length
                val nextMarkerPos = if (i < expectedCount - 1) {
                    text.indexOf("[${i + 1}]", contentStart)
                } else {
                    text.length
                }
                if (nextMarkerPos < contentStart) {
                    foundBracket = false
                    break
                }
                bracketed[i] = text.substring(contentStart, nextMarkerPos).trim()
            }
            if (foundBracket && bracketed.all { it.isNotEmpty() }) {
                return bracketed
            }

            if (expectedCount == 1) {
                val stripped = text
                    .removePrefix("0.")
                    .removePrefix("0:")
                    .removePrefix("- ")
                    .trim()
                if (stripped.isNotEmpty() && !stripped.startsWith("⟦C⟧")) {
                    return listOf(stripped)
                }
            }
            return null
        }

        /**
         * Applies genre pronouns, spoken cinema idiom naturalization, and subtle emotional punctuation.
         * Keeps DOCUMENTARY lines neutral without casual slang rewrites.
         */
        internal fun polishWithEmotionAndGenre(
            text: String,
            genre: SubtitleGenreProfile,
            emotionTag: String = "",
            inferredMale: Boolean? = null
        ): String {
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
            if (genre != SubtitleGenreProfile.DOCUMENTARY && genre != SubtitleGenreProfile.ANCIENT_WUXIA) {
                for ((regex, rep) in SPOKEN_IDIOM_REPLACEMENTS) {
                    out = regex.replace(out, rep)
                }
            }
            val emoUpper = emotionTag.uppercase(Locale.ROOT)
            out = out
                .replace(" ,", ",")
                .replace(" .", ".")
                .replace(" ?", "?")
                .replace(" !", "!")
                .replace("?.", "?")
                .replace("!.", "!")
                .replace(",,", ",")
                .trim()
            if (out.isNotEmpty() && out.last() !in charArrayOf('.', '?', '!', '…', '。', '？', '！', '"', '\'')) {
                if (("ANGRY" in emoUpper || "SURPRISED" in emoUpper) && out.length <= 42) {
                    out += "!"
                } else if ("SAD" in emoUpper && out.length <= 48) {
                    out += "…"
                }
            }
            return out
        }
    }
}
