package com.quangln.tv.core.vietsub

import android.content.Context
import com.google.mlkit.nl.translate.TranslateLanguage
import com.quangln.tv.core.vod.VodVietnameseTranslator
import java.util.Locale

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
    val enabled: Boolean = true,
    val lanTranslateUrl: String = ""
) {
    val hasAnyKey: Boolean
        get() = enabled && (groqApiKey.trim().isNotEmpty() || geminiApiKey.trim().isNotEmpty())

    val hasLanTranslator: Boolean
        get() {
            val u = lanTranslateUrl.trim()
            return u.startsWith("http://", ignoreCase = true) || u.startsWith("https://", ignoreCase = true)
        }
}

internal data class LockedText(
    val maskedText: String,
    val tokens: List<Pair<String, String>>
)

internal data class SubtitleGlossaryBank(
    val wuxia: List<Pair<String, String>> = emptyList(),
    val anime: List<Pair<String, String>> = emptyList(),
    val common: List<Pair<String, String>> = emptyList(),
    val actionEn: List<Pair<String, String>> = emptyList(),
    val idiomEn: List<Pair<String, String>> = emptyList(),
    val idiomNonAscii: List<Pair<String, String>> = emptyList()
)

/**
 * Pure glossary, entity-lock, genre/emotion polishing, and batch-output parsing helpers
 * extracted from [SubtitleContextTranslator] to keep translation orchestration focused.
 */
internal object SubtitleGlossaryAndPolish {

    internal val MULTI_SPACE_REGEX = Regex("\\s+")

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

    fun loadGlossaryBank(context: Context): SubtitleGlossaryBank {
        return runCatching {
            val wuxia = mutableListOf<Pair<String, String>>()
            val anime = mutableListOf<Pair<String, String>>()
            val common = mutableListOf<Pair<String, String>>()
            val actionEn = mutableListOf<Pair<String, String>>()
            val idiomEn = mutableListOf<Pair<String, String>>()
            val idiomNonAscii = mutableListOf<Pair<String, String>>()
            context.assets.open("vietsub_cinema_glossary.tsv").bufferedReader(Charsets.UTF_8).useLines { seq ->
                seq.forEach { line ->
                    val parts = line.split('\t', limit = 3)
                    if (parts.size != 3) return@forEach
                    val cat = parts[0].trim()
                    val src = parts[1].trim()
                    val dst = parts[2].trim()
                    if (src.isEmpty() || dst.isEmpty()) return@forEach
                    val hasNonAscii = src.any { it.code > 127 }
                    when (cat) {
                        "WUXIA" -> wuxia.add(src to dst)
                        "ANIME" -> anime.add(src to dst)
                        "COMMON" -> common.add(src to dst)
                        "ACTION" -> if (hasNonAscii) idiomNonAscii.add(src to dst) else actionEn.add(src to dst)
                        "IDIOM" -> if (hasNonAscii) idiomNonAscii.add(src to dst) else idiomEn.add(src to dst)
                    }
                }
            }
            SubtitleGlossaryBank(
                wuxia = wuxia.sortedByDescending { it.first.length },
                anime = anime.sortedByDescending { it.first.length },
                common = common.sortedByDescending { it.first.length },
                actionEn = actionEn.sortedByDescending { it.first.length },
                idiomEn = idiomEn.sortedByDescending { it.first.length },
                idiomNonAscii = idiomNonAscii.sortedByDescending { it.first.length }
            )
        }.getOrDefault(SubtitleGlossaryBank())
    }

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

    fun emotionHumanLabel(rawTag: String): String {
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

    fun applyEntityLock(text: String, genre: SubtitleGenreProfile, bank: SubtitleGlossaryBank): LockedText {
        var masked = text
        val tokens = mutableListOf<Pair<String, String>>()
        val glossary = when (genre) {
            SubtitleGenreProfile.ANCIENT_WUXIA -> bank.wuxia.ifEmpty { HAN_VIET_WUXIA_GLOSSARY }
            SubtitleGenreProfile.ANIME_SCHOOL -> bank.anime.ifEmpty { ANIME_HONORIFIC_GLOSSARY }
            else -> bank.common.ifEmpty { COMMON_CJK_TITLE_GLOSSARY }
        }
        for ((src, vi) in glossary) {
            if (masked.contains(src, ignoreCase = false)) {
                val placeholder = "__E${tokens.size}__"
                masked = masked.replace(src, " $placeholder ")
                tokens.add(placeholder to vi)
                if (tokens.size >= 10) break
            }
        }
        if (genre != SubtitleGenreProfile.DOCUMENTARY &&
            tokens.size < 10 &&
            masked.any { it in 'a'..'z' || it in 'A'..'Z' }
        ) {
            val enEntries = if (genre == SubtitleGenreProfile.ACTION_CRIME) {
                bank.actionEn + bank.idiomEn
            } else {
                bank.idiomEn + bank.actionEn
            }
            if (enEntries.isNotEmpty()) {
                masked = lockAsciiPhrases(masked, enEntries, tokens, maxTotalTokens = 10)
            }
        }
        return LockedText(masked.replace(MULTI_SPACE_REGEX, " ").trim(), tokens)
    }

    fun restoreEntityLock(text: String, tokens: List<Pair<String, String>>): String {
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

    fun applyExtendedIdiomPolish(text: String, genre: SubtitleGenreProfile, bank: SubtitleGlossaryBank): String {
        if (genre == SubtitleGenreProfile.DOCUMENTARY || bank.idiomNonAscii.isEmpty()) return text
        var out = text
        for ((src, vi) in bank.idiomNonAscii) {
            if (out.contains(src, ignoreCase = false)) {
                out = out.replace(src, vi)
            }
        }
        return out
    }

    fun cleanCinemaPunctuation(text: String, emotionTag: String): String {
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

    fun normalizeInput(text: String): String =
        text.replace("\r", " ").replace("\n", " ").replace(MULTI_SPACE_REGEX, " ").trim()

    /**
     * Maps an ASR/movie language hint (or detected script) to the ML Kit Translate language code.
     */
    fun resolveMlKitLang(
        text: String,
        hint: String,
        baseTranslator: VodVietnameseTranslator = VodVietnameseTranslator()
    ): String {
        val normHint = hint.trim().lowercase(Locale.US)
        return when (normHint) {
            "zh", "zh-cn", "zh-tw", "yue" -> TranslateLanguage.CHINESE
            "ja" -> TranslateLanguage.JAPANESE
            "ko" -> TranslateLanguage.KOREAN
            "en" -> TranslateLanguage.ENGLISH
            "th" -> TranslateLanguage.THAI
            "fr" -> TranslateLanguage.FRENCH
            "ru" -> TranslateLanguage.RUSSIAN
            "es" -> TranslateLanguage.SPANISH
            "de" -> TranslateLanguage.GERMAN
            "pt" -> TranslateLanguage.PORTUGUESE
            else -> when (baseTranslator.detectForeignScriptLang(text)) {
                "zh-CN" -> TranslateLanguage.CHINESE
                "ja" -> TranslateLanguage.JAPANESE
                "ko" -> TranslateLanguage.KOREAN
                "ru" -> TranslateLanguage.RUSSIAN
                "th" -> TranslateLanguage.THAI
                else -> TranslateLanguage.ENGLISH
            }
        }
    }

    /**
     * Locks English cinema idioms / action phrases by exact ASCII word boundary before translation
     * so phrases like "Hands up!" or "Are you kidding me?" translate naturally without corrupting substrings.
     */
    fun lockAsciiPhrases(
        text: String,
        entries: List<Pair<String, String>>,
        existingTokens: MutableList<Pair<String, String>>,
        maxTotalTokens: Int = 10
    ): String {
        var masked = text
        for ((src, vi) in entries) {
            if (existingTokens.size >= maxTotalTokens) break
            if (src.length < 3) continue
            var fromIdx = 0
            while (fromIdx < masked.length && existingTokens.size < maxTotalTokens) {
                val idx = masked.indexOf(src, startIndex = fromIdx, ignoreCase = true)
                if (idx < 0) break
                val endIdx = idx + src.length
                val leftOk = idx == 0 || !masked[idx - 1].isLetterOrDigit()
                val rightOk = endIdx >= masked.length || !masked[endIdx].isLetterOrDigit()
                if (leftOk && rightOk) {
                    val placeholder = "__E${existingTokens.size}__"
                    val replacement = " $placeholder "
                    masked = masked.substring(0, idx) + replacement + masked.substring(endIdx)
                    existingTokens.add(placeholder to vi)
                    fromIdx = idx + replacement.length
                } else {
                    fromIdx = idx + 1
                }
            }
        }
        return masked
    }

    /**
     * Parses a persisted TSV cache line supporting both 2-part standard keys (`GENRE\tRAW\tVAL`)
     * and 4-part LLM keys (`LLM\tGENRE\tEMO\tRAW\tVAL`).
     */
    fun parseCacheLine(line: String): Pair<String, String>? {
        val lastTab = line.lastIndexOf('\t')
        if (lastTab <= 0 || lastTab >= line.lastIndex) return null
        val key = line.substring(0, lastTab)
        val value = line.substring(lastTab + 1).trim()
        if (key.isBlank() || value.isEmpty()) return null
        return key to value
    }

    /**
     * Infers an ASR language code hint from movie area/category/title so ONNX models avoid blind `auto` mis-detection.
     */
    fun inferLanguageCodeFromContext(movie: SubtitleMovieContext): String {
        val blob = "${movie.area} ${movie.category} ${movie.title}".lowercase(Locale.ROOT)
        if (blob.isBlank()) return "auto"
        return when {
            listOf("trung quốc", "đài loan", "hồng kông", "hoa ngữ", "china", "taiwan", "hong kong", "c-drama", "wuxia", "xianxia").any { it in blob } -> "zh"
            listOf("hàn quốc", "korea", "k-drama", "korean").any { it in blob } -> "ko"
            listOf("nhật bản", "anime", "japan", "japanese", "j-drama").any { it in blob } -> "ja"
            listOf("thái lan", "thailand", "thai").any { it in blob } -> "th"
            listOf("pháp", "france", "french").any { it in blob } -> "fr"
            listOf("tây ban nha", "spain", "mexico", "spanish").any { it in blob } -> "es"
            listOf("nga", "russia", "russian").any { it in blob } -> "ru"
            listOf("đức", "germany", "german").any { it in blob } -> "de"
            listOf("bồ đào nha", "brazil", "portugal", "portuguese").any { it in blob } -> "pt"
            listOf("mỹ", "hoa kỳ", "âu mỹ", "anh", "úc", "canada", "usa", "uk", "hollywood", "english").any { it in blob } -> "en"
            else -> "auto"
        }
    }

    /**
     * Parses `⟦0⟧ ...`, `[#0] ...`, `[0] ...` (or fallback single-line) from LLM or context batches.
     */
    fun parseNumberedBatchOutput(raw: String, expectedCount: Int): List<String>? {
        if (expectedCount <= 0 || raw.isBlank()) return null
        val text = raw.trim()

        val markerTemplates = listOf(
            { i: Int -> "⟦$i⟧" },
            { i: Int -> "[#$i]" },
            { i: Int -> "[$i]" },
            { i: Int -> "[# $i]" },
            { i: Int -> "$i)" }
        )
        for (fmt in markerTemplates) {
            val extracted = MutableList(expectedCount) { "" }
            var foundAll = true
            for (i in 0 until expectedCount) {
                val marker = fmt(i)
                val start = text.indexOf(marker)
                if (start < 0) {
                    foundAll = false
                    break
                }
                val contentStart = start + marker.length
                val nextMarkerPos = if (i < expectedCount - 1) {
                    text.indexOf(fmt(i + 1), contentStart)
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
        }

        if (expectedCount == 1) {
            val stripped = text
                .removePrefix("[#0]")
                .removePrefix("[0]")
                .removePrefix("0.")
                .removePrefix("0:")
                .removePrefix("- ")
                .trim()
            if (stripped.isNotEmpty() && !stripped.startsWith("⟦C⟧") && !stripped.startsWith("[#C]")) {
                return listOf(stripped)
            }
        }
        return null
    }

    /**
     * Applies genre pronouns, spoken cinema idiom naturalization, and subtle emotional punctuation.
     * Keeps DOCUMENTARY lines neutral without casual slang rewrites.
     */
    fun polishWithEmotionAndGenre(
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
