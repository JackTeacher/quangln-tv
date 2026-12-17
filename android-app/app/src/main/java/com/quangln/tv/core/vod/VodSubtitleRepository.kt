package com.quangln.tv.core.vod

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.io.ByteArrayInputStream
import java.net.URLEncoder
import java.nio.charset.Charset
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.zip.GZIPInputStream

class VodSubtitleRepository {

    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    fun parseSrtOrVtt(rawText: String): List<VodSubtitleCue> {
        val cleanInput = rawText
            .removePrefix("\uFEFF")
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .trim()
        if (cleanInput.isBlank()) return emptyList()

        val blocks = cleanInput.split(BLOCK_SPLIT_REGEX)
        val cues = ArrayList<VodSubtitleCue>(blocks.size)
        for (block in blocks) {
            val lines = block.lines().map { it.trim() }.filter { it.isNotEmpty() }
            if (lines.isEmpty()) continue
            val tsIdx = lines.indexOfFirst { "-->" in it }
            if (tsIdx < 0) continue

            val tsLine = lines[tsIdx]
            val arrowParts = tsLine.split("-->", limit = 2)
            if (arrowParts.size != 2) continue
            val startMs = parseTimestampMs(arrowParts[0]) ?: continue
            val endRaw = arrowParts[1].trim().substringBefore(' ').substringBefore('\t')
            val parsedEnd = parseTimestampMs(endRaw) ?: (startMs + 2_500L)
            val endMs = maxOf(parsedEnd, startMs + 800L)

            val rawBody = lines.drop(tsIdx + 1)
                .joinToString(" ")
                .let(::cleanCueTags)
                .trim()
            if (rawBody.isBlank() || isSpamAdLine(rawBody)) continue

            cues.add(
                VodSubtitleCue(
                    index = cues.size,
                    startMs = startMs,
                    endMs = endMs,
                    rawText = rawBody
                )
            )
        }
        return cues.sortedBy { it.startMs }
            .mapIndexed { idx, cue -> cue.copy(index = idx) }
    }

    suspend fun searchOpenSubtitles(
        title: String,
        year: String,
        episodeLabel: String
    ): Result<List<VodSubtitleTrackOption>> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanTitle = cleanSearchTitle(title)
            if (cleanTitle.length < 2) return@runCatching emptyList()
            val epNum = extractEpisodeNumber(episodeLabel)
            val yr = year.filter(Char::isDigit).take(4)

            val queryParts = buildList {
                add(cleanTitle)
                if (yr.length == 4 && yr !in cleanTitle) add(yr)
                if (epNum != null) add("E${epNum.toString().padStart(2, '0')}")
            }
            val encoded = URLEncoder.encode(queryParts.joinToString(" "), "UTF-8").replace("+", "%20")
            val url = "https://rest.opensubtitles.org/search/query-$encoded"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "TemporaryUserAgent")
                .header("Accept", "application/json")
                .build()

            val body = client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("OpenSubtitles HTTP ${resp.code}")
                resp.body?.string().orEmpty()
            }
            if (body.isBlank() || !body.trimStart().startsWith("[")) return@runCatching emptyList()

            val arr = JSONArray(body)
            val parsed = buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val dlUrl = obj.optString("SubDownloadLink").trim()
                    val fileName = obj.optString("SubFileName").trim()
                    val format = obj.optString("SubFormat").trim().lowercase(Locale.US)
                    if (dlUrl.isBlank() || fileName.isBlank()) continue
                    if (format.isNotBlank() && format !in SUPPORTED_FORMATS) continue

                    val iso = obj.optString("ISO639").trim().lowercase(Locale.US)
                    val langId = obj.optString("SubLanguageID").trim().lowercase(Locale.US)
                    val langName = obj.optString("LanguageName").trim()
                    val isVi = iso == "vi" || langId == "vie" || langName.contains("viet", ignoreCase = true)
                    val rank = when {
                        isVi -> 0
                        iso == "en" || langId == "eng" -> 1
                        iso in PRIORITY_FOREIGN_ISO -> 2
                        else -> 3
                    }
                    val label = when {
                        isVi -> "Tiếng Việt"
                        iso == "en" || langId == "eng" -> "Tiếng Anh (Tự dịch)"
                        iso == "zh" || langId == "chi" -> "Tiếng Trung (Tự dịch)"
                        iso == "ko" || langId == "kor" -> "Tiếng Hàn (Tự dịch)"
                        iso == "ja" || langId == "jpn" -> "Tiếng Nhật (Tự dịch)"
                        langName.isNotBlank() -> "$langName (Tự dịch)"
                        else -> iso.uppercase(Locale.US).ifBlank { "SUB" }
                    }
                    val opt = VodSubtitleTrackOption(
                        id = obj.optString("IDSubtitleFile").ifBlank { "$i" },
                        fileName = fileName,
                        languageCode = iso.ifBlank { langId },
                        languageLabel = label,
                        downloadUrl = dlUrl,
                        isVietnamese = isVi,
                        format = format.ifBlank { "srt" }
                    )
                    add(rank to opt)
                }
            }

            parsed.sortedBy { it.first }
                .map { it.second }
                .distinctBy { it.fileName.lowercase(Locale.US) }
                .take(14)
        }
    }

    suspend fun downloadSubtitle(downloadUrl: String): Result<List<VodSubtitleCue>> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanUrl = downloadUrl.trim()
            if (!cleanUrl.startsWith("http://") && !cleanUrl.startsWith("https://")) {
                error("URL phụ đề không hợp lệ")
            }
            val req = Request.Builder()
                .url(cleanUrl)
                .header("User-Agent", "TemporaryUserAgent")
                .build()
            val bytes = client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("Tải phụ đề lỗi HTTP ${resp.code}")
                resp.body?.bytes() ?: ByteArray(0)
            }
            if (bytes.isEmpty()) error("Tệp phụ đề rỗng")

            val isGzip = cleanUrl.endsWith(".gz", ignoreCase = true) ||
                (bytes.size >= 2 && bytes[0] == 0x1F.toByte() && bytes[1] == 0x8B.toByte())
            val plainBytes = if (isGzip) {
                GZIPInputStream(ByteArrayInputStream(bytes)).use { it.readBytes() }
            } else {
                bytes
            }
            val text = decodeSubtitleText(plainBytes)
            val cues = parseSrtOrVtt(text)
            if (cues.isEmpty()) error("Không đọc được mốc phụ đề SRT/VTT từ tệp này")
            cues
        }
    }

    suspend fun translateCueWindow(
        cues: List<VodSubtitleCue>,
        startIndex: Int,
        windowSize: Int = 24,
        translator: VodVietnameseTranslator
    ): List<VodSubtitleCue> {
        if (cues.isEmpty()) return cues
        val safeStart = startIndex.coerceIn(0, cues.lastIndex)
        val safeEnd = (safeStart + windowSize).coerceAtMost(cues.size)
        val needLines = (safeStart until safeEnd)
            .map { cues[it] }
            .filter { it.translatedText == null }
            .map { it.rawText }
            .distinct()
        if (needLines.isEmpty()) return cues

        val mapped = translator.translateLinesToVietnamese(needLines, forceLatin = true)
        if (mapped.isEmpty()) return cues

        return cues.mapIndexed { idx, cue ->
            if (idx in safeStart until safeEnd && cue.translatedText == null) {
                val translated = mapped[cue.rawText.trim()]
                if (!translated.isNullOrBlank()) cue.copy(translatedText = translated) else cue
            } else {
                cue
            }
        }
    }

    private fun decodeSubtitleText(bytes: ByteArray): String {
        val utf8 = bytes.toString(Charsets.UTF_8)
        return if (utf8.count { it == '\uFFFD' } > 8) {
            bytes.toString(Charset.forName("ISO-8859-1"))
        } else {
            utf8
        }
    }

    private fun parseTimestampMs(raw: String): Long? {
        val clean = raw.trim().replace(',', '.')
        val parts = clean.split(':')
        return when (parts.size) {
            3 -> {
                val h = parts[0].filter(Char::isDigit).toLongOrNull() ?: return null
                val m = parts[1].filter(Char::isDigit).toLongOrNull() ?: return null
                val secParts = parts[2].split('.')
                val s = secParts.getOrNull(0)?.filter(Char::isDigit)?.toLongOrNull() ?: return null
                val msStr = secParts.getOrNull(1)?.filter(Char::isDigit).orEmpty().padEnd(3, '0').take(3)
                val ms = msStr.toLongOrNull() ?: 0L
                (h * 3_600_000L) + (m * 60_000L) + (s * 1_000L) + ms
            }
            2 -> {
                val m = parts[0].filter(Char::isDigit).toLongOrNull() ?: return null
                val secParts = parts[1].split('.')
                val s = secParts.getOrNull(0)?.filter(Char::isDigit)?.toLongOrNull() ?: return null
                val msStr = secParts.getOrNull(1)?.filter(Char::isDigit).orEmpty().padEnd(3, '0').take(3)
                val ms = msStr.toLongOrNull() ?: 0L
                (m * 60_000L) + (s * 1_000L) + ms
            }
            else -> null
        }
    }

    private fun cleanCueTags(raw: String): String {
        return raw
            .replace(ASS_TAG_REGEX, "")
            .replace(HTML_TAG_REGEX, "")
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&nbsp;", " ")
            .replace(MULTI_SPACE_REGEX, " ")
            .trim()
    }

    private fun isSpamAdLine(text: String): Boolean {
        val lower = text.lowercase(Locale.US)
        return "opensubtitles" in lower ||
            "getray.app" in lower ||
            "advertise your product" in lower ||
            "osdb.link" in lower ||
            "subscene" in lower ||
            "yify" in lower
    }

    private fun cleanSearchTitle(title: String): String {
        return title
            .substringBefore(" - Tập")
            .substringBefore(" - Ep")
            .replace(BRACKETS_REGEX, " ")
            .replace(MULTI_SPACE_REGEX, " ")
            .trim()
    }

    private fun extractEpisodeNumber(epLabel: String): Int? {
        val m = EP_NUMBER_REGEX.find(epLabel) ?: return null
        return m.groupValues[1].toIntOrNull()?.takeIf { it > 0 }
    }

    companion object {
        private val BLOCK_SPLIT_REGEX = Regex("\\n\\s*\\n+")
        private val ASS_TAG_REGEX = Regex("\\{\\\\[^\\}]*\\}")
        private val HTML_TAG_REGEX = Regex("<[^>]+>")
        private val MULTI_SPACE_REGEX = Regex("\\s+")
        private val BRACKETS_REGEX = Regex("\\([^\\)]*\\)|\\[[^\\]]*\\]")
        private val EP_NUMBER_REGEX = Regex("(\\d+)")
        private val SUPPORTED_FORMATS = setOf("srt", "vtt", "webvtt")
        private val PRIORITY_FOREIGN_ISO = setOf("zh", "ko", "ja", "th", "fr", "es")
    }
}
