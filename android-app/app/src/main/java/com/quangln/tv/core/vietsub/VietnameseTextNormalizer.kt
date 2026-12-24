package com.quangln.tv.core.vietsub

import android.content.Context
import java.io.InputStream
import java.text.Normalizer
import java.util.Locale

/**
 * Pure-Kotlin Vietnamese spoken text normalizer (numbers, decimals, clock times, dates, currency, %,
 * abbreviations) paired with an O(1) precomputed espeak-ng IPA lexicon (vi_espeak_lexicon.tsv).
 */
object VietnameseTextNormalizer {
    private val STAGE_BRACKETS_REGEX = Regex("\\[[^\\]]*\\]|\\([^\\)]*\\)")
    private val MUSIC_NOTE_REGEX = Regex("[♪♫]+")
    private val TIME_REGEX = Regex("(?<!\\d)(\\d{1,2}):(\\d{2})(?!\\d)")
    private val DATE_REGEX = Regex("(?<!\\d)(\\d{1,2})/(\\d{1,2})(?:/(\\d{2,4}))?(?!\\d)")
    private val PERCENT_REGEX = Regex("(\\d+(?:[.,]\\d+)?)\\s*%")
    private val USD_PREFIX_REGEX = Regex("\\$\\s*(\\d+(?:[.,]\\d+)?)")
    private val VND_SUFFIX_REGEX = Regex("(\\d+(?:[.,]\\d+)*)\\s*(?:vnđ|vnd|đồng|₫)", RegexOption.IGNORE_CASE)
    private val DECIMAL_REGEX = Regex("(?<!\\d)(\\d+)[.,](\\d+)(?!\\d)")
    private val INTEGER_REGEX = Regex("(?<!\\d)(\\d+)(?!\\d)")
    private val MULTI_SPACE_REGEX = Regex("\\s+")

    private val ABBREVIATIONS = listOf(
        Regex("(?i)(?<!\\p{L})tp\\.(?!\\p{L})") to "thành phố",
        Regex("(?i)(?<!\\p{L})hn(?!\\p{L})") to "Hà Nội",
        Regex("(?i)(?<!\\p{L})vn(?!\\p{L})") to "Việt Nam",
        Regex("(?i)(?<!\\p{L})vtv(?!\\p{L})") to "vê tê vê",
        Regex("(?i)(?<!\\p{L})htv(?!\\p{L})") to "hát tê vê",
        Regex("(?i)(?<!\\p{L})fhd(?!\\p{L})") to "phun hát đê",
        Regex("(?i)(?<!\\p{L})hd(?!\\p{L})") to "hát đê",
        Regex("(?i)(?<!\\p{L})km/h(?!\\p{L})") to "ki lô mét trên giờ",
        Regex("(?i)(?<!\\p{L})kg(?!\\p{L})") to "ki lô gam",
        Regex("(?i)(?<!\\p{L})cm(?!\\p{L})") to "xăng ti mét",
        Regex("(?i)(?<!\\p{L})km(?!\\p{L})") to "ki lô mét"
    )

    private val DIGITS = arrayOf("không", "một", "hai", "ba", "bốn", "năm", "sáu", "bảy", "tám", "chín")

    fun normalizeForSpeech(raw: String): String {
        var text = Normalizer.normalize(raw, Normalizer.Form.NFC)
            .replace(STAGE_BRACKETS_REGEX, " ")
            .replace(MUSIC_NOTE_REGEX, " ")
            .replace("...", "…")
            .replace("—", ", ")
            .replace("–", ", ")
            .replace("\"", " ")
            .replace("“", " ")
            .replace("”", " ")
            .trim()

        if (text.isEmpty()) return ""

        // Abbreviations
        for ((rx, rep) in ABBREVIATIONS) {
            text = rx.replace(text, rep)
        }

        // Clock times: 14:30 -> mười bốn giờ ba mươi
        text = TIME_REGEX.replace(text) { m ->
            val hh = m.groupValues[1].toLongOrNull() ?: 0L
            val mm = m.groupValues[2].toLongOrNull() ?: 0L
            if (mm == 0L) "${readNumberVi(hh)} giờ"
            else "${readNumberVi(hh)} giờ ${readNumberVi(mm)}"
        }

        // Dates: 24/12/2026 -> ngày hai mươi bốn tháng mười hai năm hai nghìn không trăm hai mươi sáu
        text = DATE_REGEX.replace(text) { m ->
            val d = m.groupValues[1].toLongOrNull() ?: return@replace m.value
            val mo = m.groupValues[2].toLongOrNull() ?: return@replace m.value
            if (d !in 1..31 || mo !in 1..12) return@replace m.value
            val yStr = m.groupValues[3]
            if (yStr.isNotEmpty()) {
                val yr = yStr.toLongOrNull() ?: 0L
                "ngày ${readNumberVi(d)} tháng ${readNumberVi(mo)} năm ${readNumberVi(yr)}"
            } else {
                "ngày ${readNumberVi(d)} tháng ${readNumberVi(mo)}"
            }
        }

        // Percentages & currencies
        text = PERCENT_REGEX.replace(text) { m -> "${readDecimalVi(m.groupValues[1])} phần trăm" }
        text = USD_PREFIX_REGEX.replace(text) { m -> "${readDecimalVi(m.groupValues[1])} đô la" }
        text = VND_SUFFIX_REGEX.replace(text) { m ->
            val cleanInt = m.groupValues[1].replace(".", "").replace(",", "")
            val v = cleanInt.toLongOrNull()
            if (v != null) "${readNumberVi(v)} đồng" else m.value
        }

        // Decimals & integers
        text = DECIMAL_REGEX.replace(text) { m ->
            val a = m.groupValues[1].toLongOrNull() ?: return@replace m.value
            val b = m.groupValues[2].toLongOrNull() ?: return@replace m.value
            if (m.groupValues[2].length == 3 && a in 1..999) {
                // Thousands separator e.g. 1.500 -> 1500
                readNumberVi(a * 1000L + b)
            } else {
                "${readNumberVi(a)} phẩy ${readNumberVi(b)}"
            }
        }
        text = INTEGER_REGEX.replace(text) { m ->
            val v = m.groupValues[1].toLongOrNull() ?: return@replace m.value
            readNumberVi(v)
        }

        return text.replace(MULTI_SPACE_REGEX, " ").trim()
    }

    private fun readDecimalVi(numStr: String): String {
        val parts = numStr.replace(',', '.').split('.')
        val intPart = parts.getOrNull(0)?.toLongOrNull() ?: return numStr
        if (parts.size < 2) return readNumberVi(intPart)
        val fracPart = parts[1].toLongOrNull() ?: return readNumberVi(intPart)
        return "${readNumberVi(intPart)} phẩy ${readNumberVi(fracPart)}"
    }

    fun readNumberVi(n: Long): String {
        if (n < 0L) return "âm ${readNumberVi(-n)}"
        if (n < 10L) return DIGITS[n.toInt()]
        if (n < 1_000L) return readThreeDigits(n.toInt(), forceHundred = false)
        if (n < 1_000_000L) {
            val thousands = (n / 1_000L).toInt()
            val rem = (n % 1_000L).toInt()
            val head = "${readThreeDigits(thousands, false)} nghìn"
            return if (rem == 0) head else "$head ${readThreeDigits(rem, true)}"
        }
        if (n < 1_000_000_000L) {
            val millions = (n / 1_000_000L).toInt()
            val rem = n % 1_000_000L
            val head = "${readThreeDigits(millions, false)} triệu"
            return if (rem == 0L) head else "$head ${readNumberVi(rem)}"
        }
        return n.toString().map { ch -> if (ch in '0'..'9') DIGITS[ch - '0'] else "" }.joinToString(" ")
    }

    private fun readThreeDigits(value: Int, forceHundred: Boolean): String {
        val h = value / 100
        val t = (value % 100) / 10
        val u = value % 10
        val parts = mutableListOf<String>()

        if (h > 0 || forceHundred) {
            parts.add("${DIGITS[h]} trăm")
        }
        when {
            t > 1 -> {
                parts.add("${DIGITS[t]} mươi")
                when (u) {
                    1 -> parts.add("mốt")
                    4 -> parts.add("tư")
                    5 -> parts.add("lăm")
                    in 2..9 -> parts.add(DIGITS[u])
                }
            }
            t == 1 -> {
                parts.add("mười")
                when (u) {
                    5 -> parts.add("lăm")
                    in 1..9 -> parts.add(DIGITS[u])
                }
            }
            t == 0 && u > 0 -> {
                if (h > 0 || forceHundred) parts.add("linh")
                parts.add(DIGITS[u])
            }
        }
        return parts.joinToString(" ")
    }
}

data class SpeechClause(
    val text: String,
    val pauseAfterMs: Int
)

/**
 * Pure-Kotlin Vietnamese phonemizer backed by precomputed espeak-ng IPA dictionary (vi_espeak_lexicon.tsv).
 * Avoids shipping native libespeak-ng.so while preserving exact Vietnamese tonal encoding for Piper/VITS ONNX.
 */
class VietnameseEspeakPhonemizer internal constructor(
    private val lexicon: Map<String, String>
) {
    val size: Int get() = lexicon.size

    fun lookupWord(word: String): String {
        val clean = Normalizer.normalize(word, Normalizer.Form.NFC).lowercase(VI_LOCALE)
        if (clean.isEmpty()) return ""
        lexicon[clean]?.let { return it }

        // Handle hyphenated/joined words e.g. "co-op", "ha-noi"
        if ('-' in clean) {
            val parts = clean.split('-').filter { it.isNotEmpty() }.map { lookupWord(it) }
            if (parts.isNotEmpty()) return parts.joinToString(" ")
        }
        return fallbackRulePhonemize(clean)
    }

    fun textToClauseIpa(clauseText: String): String {
        val words = WORD_TOKEN_REGEX.findAll(clauseText).map { it.value }.toList()
        if (words.isEmpty()) return ""
        return words.mapNotNull { w -> lookupWord(w).takeIf { it.isNotBlank() } }.joinToString(" ")
    }

    fun splitIntoClauses(normalizedText: String): List<SpeechClause> {
        if (normalizedText.isBlank()) return emptyList()
        val out = mutableListOf<SpeechClause>()
        val sb = StringBuilder()

        fun flush(pauseMs: Int) {
            val txt = sb.toString().trim()
            sb.setLength(0)
            if (txt.any { it.isLetterOrDigit() }) {
                out.add(SpeechClause(txt, pauseMs))
            }
        }

        for (ch in normalizedText) {
            when (ch) {
                '…' -> {
                    sb.append('.')
                    flush(220)
                }
                '.', '!', '?' -> {
                    sb.append(ch)
                    flush(170)
                }
                ';', ':' -> {
                    sb.append(ch)
                    flush(135)
                }
                ',' -> {
                    sb.append(ch)
                    flush(95)
                }
                else -> sb.append(ch)
            }
        }
        flush(0)
        return out
    }

    /**
     * Converts an espeak IPA string into exact Piper/VITS phoneme IDs:
     * [BOS=1, PAD=0, id0, 0, id1, 0, ..., EOS=2]
     */
    fun toPiperPhonemeIds(ipa: String, phonemeIdMap: Map<String, Int>): LongArray {
        val bos = phonemeIdMap["^"] ?: 1
        val eos = phonemeIdMap["$"] ?: 2
        val pad = phonemeIdMap["_"] ?: 0

        val ids = ArrayList<Long>(ipa.length * 2 + 4)
        ids.add(bos.toLong())
        ids.add(pad.toLong())
        for (ch in ipa) {
            val id = phonemeIdMap[ch.toString()] ?: continue
            ids.add(id.toLong())
            ids.add(pad.toLong())
        }
        ids.add(eos.toLong())
        return ids.toLongArray()
    }

    private fun fallbackRulePhonemize(word: String): String {
        val sb = StringBuilder()
        var i = 0
        while (i < word.length) {
            val ch = word[i]
            val mapped = when (ch) {
                'đ' -> "ɗ"
                'ă', 'â' -> "a"
                'ê' -> "e"
                'ô', 'ơ' -> "o"
                'ư' -> "ɯ"
                'y' -> "i"
                'c' -> if (i + 1 < word.length && word[i + 1] == 'h') { i++; "tʃ" } else "k"
                'g' -> if (i + 1 < word.length && word[i + 1] == 'h') { i++; "ɣ" } else "z"
                'n' -> when {
                    i + 2 < word.length && word[i + 1] == 'g' && word[i + 2] == 'h' -> { i += 2; "ŋ" }
                    i + 1 < word.length && word[i + 1] == 'g' -> { i++; "ŋ" }
                    i + 1 < word.length && word[i + 1] == 'h' -> { i++; "ɲ" }
                    else -> "n"
                }
                'p' -> if (i + 1 < word.length && word[i + 1] == 'h') { i++; "f" } else "p"
                't' -> when {
                    i + 1 < word.length && word[i + 1] == 'h' -> { i++; "tʰ" }
                    i + 1 < word.length && word[i + 1] == 'r' -> { i++; "tʃ" }
                    else -> "t̪"
                }
                'k' -> if (i + 1 < word.length && word[i + 1] == 'h') { i++; "x" } else "k"
                'x' -> "s"
                'd', 'r' -> "z"
                else -> ch.toString()
            }
            sb.append(mapped)
            i++
        }
        return sb.toString()
    }

    companion object {
        private val VI_LOCALE = Locale("vi", "VN")
        private val WORD_TOKEN_REGEX = Regex("[\\p{L}\\p{N}-]+")
        const val ASSET_FILE_NAME = "vi_espeak_lexicon.tsv"

        fun fromAssets(context: Context): VietnameseEspeakPhonemizer {
            val appCtx = context.applicationContext ?: context
            return runCatching {
                appCtx.assets.open(ASSET_FILE_NAME).use { fromStream(it) }
            }.getOrElse { VietnameseEspeakPhonemizer(emptyMap()) }
        }

        fun fromStream(input: InputStream): VietnameseEspeakPhonemizer {
            val map = HashMap<String, String>(20_000)
            input.bufferedReader(Charsets.UTF_8).useLines { lines ->
                lines.forEach { raw ->
                    val tab = raw.indexOf('\t')
                    if (tab > 0 && tab < raw.lastIndex) {
                        val key = raw.substring(0, tab).trim()
                        val ipa = raw.substring(tab + 1).trim()
                        if (key.isNotEmpty() && ipa.isNotEmpty()) {
                            map[key] = ipa
                        }
                    }
                }
            }
            return VietnameseEspeakPhonemizer(map)
        }
    }
}
