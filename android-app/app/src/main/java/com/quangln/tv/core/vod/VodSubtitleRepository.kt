package com.quangln.tv.core.vod

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.URLEncoder
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.Charset
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.zip.GZIPInputStream
import java.util.zip.ZipInputStream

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
        episodeLabel: String,
        originalTitle: String = "",
        streamUrl: String = "",
        streamHeaders: Map<String, String> = emptyMap()
    ): Result<List<VodSubtitleTrackOption>> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanTitle = cleanSearchTitle(title)
            val cleanOrig = cleanSearchTitle(originalTitle)
            if (cleanTitle.length < 2 && cleanOrig.length < 2 && streamUrl.isBlank()) return@runCatching emptyList()
            val primaryQuery = when {
                cleanOrig.length >= 2 && cleanOrig.all { it.code < 128 } -> cleanOrig
                cleanTitle.length >= 2 -> cleanTitle
                else -> cleanOrig
            }
            val (seasonNum, epNum) = extractSeasonAndEpisode(episodeLabel)
            val yr = year.filter(Char::isDigit).take(4)
            val isSeries = epNum != null && (seasonNum != null || episodeLabel.contains("Tập", true) || episodeLabel.contains("Ep", true))

            val results = coroutineScope {
                val hashJob = async {
                    if (streamUrl.isNotBlank()) {
                        withTimeoutOrNull(5_000L) {
                            computeRemoteMovieHash(streamUrl, streamHeaders)?.let { (hash, size) ->
                                searchByMovieHash(hash, size)
                            }
                        }.orEmpty()
                    } else {
                        emptyList()
                    }
                }
                val legacyJob = async {
                    if (primaryQuery.length >= 2) {
                        withTimeoutOrNull(8_000L) {
                            searchLegacyOpenSubtitles(primaryQuery, yr, epNum).ifEmpty {
                                if (cleanTitle.isNotBlank() && !cleanTitle.equals(primaryQuery, true)) {
                                    searchLegacyOpenSubtitles(cleanTitle, yr, epNum)
                                } else emptyList()
                            }
                        }.orEmpty()
                    } else emptyList()
                }
                val v3AndYifyJob = async {
                    if (primaryQuery.length >= 2) {
                        withTimeoutOrNull(9_000L) {
                            val imdbMatch = lookupImdbIdViaCinemeta(primaryQuery, isSeries)
                                ?: if (cleanTitle.isNotBlank() && !cleanTitle.equals(primaryQuery, true)) {
                                    lookupImdbIdViaCinemeta(cleanTitle, isSeries)
                                } else null
                            if (imdbMatch == null) {
                                emptyList()
                            } else {
                                val (imdbId, mediaType) = imdbMatch
                                val v3Job = async {
                                    searchOpenSubtitlesV3(imdbId, mediaType, seasonNum, epNum)
                                }
                                val yifyJob = async {
                                    if (mediaType == "movie") searchYifySubtitles(imdbId) else emptyList()
                                }
                                v3Job.await() + yifyJob.await()
                            }
                        }.orEmpty()
                    } else emptyList()
                }
                hashJob.await() + legacyJob.await() + v3AndYifyJob.await()
            }

            results
                .distinctBy { it.downloadUrl.ifBlank { it.fileName.lowercase(Locale.US) } }
                .sortedWith(
                    compareBy<VodSubtitleTrackOption> {
                        val isHash = it.fileName.startsWith("[Khớp Hash]")
                        when {
                            isHash && it.isVietnamese -> 0
                            isHash && it.languageCode.startsWith("en") -> 1
                            isHash -> 2
                            it.isVietnamese -> 3
                            it.languageCode.startsWith("en") -> 4
                            it.languageCode in PRIORITY_FOREIGN_ISO -> 5
                            else -> 6
                        }
                    }.thenBy { it.fileName }
                )
                .take(24)
        }
    }

    private fun computeRemoteMovieHash(
        streamUrl: String,
        headers: Map<String, String>
    ): Pair<String, Long>? = runCatching {
        val clean = streamUrl.trim()
        if (!clean.startsWith("http://", true) && !clean.startsWith("https://", true)) return null
        val pathLower = clean.substringBefore('?').lowercase(Locale.US)
        if (pathLower.endsWith(".m3u8") || pathLower.endsWith(".mpd") || "m3u8" in pathLower) return null

        val probeClient = client.newBuilder()
            .connectTimeout(4, TimeUnit.SECONDS)
            .readTimeout(4, TimeUnit.SECONDS)
            .build()

        fun buildRangeReq(rangeValue: String): Request {
            val rb = Request.Builder()
                .url(clean)
                .header("Range", rangeValue)
            var hasUa = false
            headers.forEach { (k, v) ->
                val kl = k.trim().lowercase(Locale.US)
                if (kl == "user-agent" || kl == "referer" || kl == "origin") {
                    if (kl == "user-agent") hasUa = true
                    rb.header(k.trim(), v.trim())
                }
            }
            if (!hasUa) rb.header("User-Agent", "Mozilla/5.0 (Android) QUANGLN-TV")
            return rb.build()
        }

        val headResult = probeClient.newCall(buildRangeReq("bytes=0-${HASH_CHUNK_BYTES - 1}")).execute().use { resp ->
            if (resp.code != 206) return null
            val contentRange = resp.header("Content-Range").orEmpty()
            val totalSize = contentRange.substringAfterLast('/', "").trim().toLongOrNull() ?: return null
            if (totalSize < HASH_CHUNK_BYTES * 2L) return null
            val bytes = resp.body?.byteStream()?.use { ins -> readBoundedBytes(ins, HASH_CHUNK_BYTES) } ?: return null
            if (bytes.size != HASH_CHUNK_BYTES) return null
            totalSize to bytes
        }
        val (totalSize, headBytes) = headResult
        val tailStart = totalSize - HASH_CHUNK_BYTES
        val tailBytes = probeClient.newCall(buildRangeReq("bytes=$tailStart-${totalSize - 1}")).execute().use { resp ->
            if (resp.code != 206) return null
            val bytes = resp.body?.byteStream()?.use { ins -> readBoundedBytes(ins, HASH_CHUNK_BYTES) } ?: return null
            if (bytes.size != HASH_CHUNK_BYTES) return null
            bytes
        }
        computeOpenSubtitlesHash(totalSize, headBytes, tailBytes) to totalSize
    }.getOrNull()

    private fun searchByMovieHash(hash: String, fileSize: Long): List<VodSubtitleTrackOption> = runCatching {
        val url = "https://rest.opensubtitles.org/search/moviebytesize-$fileSize/moviehash-$hash"
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "TemporaryUserAgent")
            .header("Accept", "application/json")
            .build()
        val body = client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@runCatching emptyList()
            resp.body?.string().orEmpty()
        }
        parseOpenSubtitlesJsonArray(body, fileNamePrefix = "[Khớp Hash] ", idPrefix = "hash_")
    }.getOrDefault(emptyList())

    private fun searchLegacyOpenSubtitles(
        cleanTitle: String,
        yr: String,
        epNum: Int?
    ): List<VodSubtitleTrackOption> = runCatching {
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
            if (!resp.isSuccessful) return@runCatching emptyList()
            resp.body?.string().orEmpty()
        }
        parseOpenSubtitlesJsonArray(body, fileNamePrefix = "", idPrefix = "leg_")
    }.getOrDefault(emptyList())

    private fun parseOpenSubtitlesJsonArray(
        body: String,
        fileNamePrefix: String,
        idPrefix: String
    ): List<VodSubtitleTrackOption> {
        if (body.isBlank() || !body.trimStart().startsWith("[")) return emptyList()
        val arr = JSONArray(body)
        return buildList {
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
                add(
                    VodSubtitleTrackOption(
                        id = obj.optString("IDSubtitleFile").ifBlank { "$idPrefix$i" },
                        fileName = "$fileNamePrefix$fileName",
                        languageCode = iso.ifBlank { langId },
                        languageLabel = formatLanguageLabel(iso, langId, langName, isVi),
                        downloadUrl = dlUrl,
                        isVietnamese = isVi,
                        format = format.ifBlank { "srt" }
                    )
                )
            }
        }
    }

    private fun lookupImdbIdViaCinemeta(query: String, preferSeries: Boolean): Pair<String, String>? {
        val types = if (preferSeries) listOf("series", "movie") else listOf("movie", "series")
        val encoded = URLEncoder.encode(query.trim(), "UTF-8").replace("+", "%20")
        for (type in types) {
            val found = runCatching {
                val url = "https://v3-cinemeta.strem.io/catalog/$type/top/search=$encoded.json"
                val req = Request.Builder()
                    .url(url)
                    .header("User-Agent", "Mozilla/5.0 (Android) QUANGLN-TV")
                    .header("Accept", "application/json")
                    .build()
                val body = client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use ""
                    resp.body?.string().orEmpty()
                }
                if (!body.startsWith("{")) return@runCatching null
                val metas = JSONObject(body).optJSONArray("metas") ?: return@runCatching null
                for (i in 0 until minOf(metas.length(), 4)) {
                    val m = metas.optJSONObject(i) ?: continue
                    val id = m.optString("id").trim()
                    if (IMDB_ID_REGEX.matches(id)) {
                        return@runCatching id to type
                    }
                }
                null
            }.getOrNull()
            if (found != null) return found
        }
        return null
    }

    private fun searchOpenSubtitlesV3(
        imdbId: String,
        mediaType: String,
        seasonNum: Int?,
        epNum: Int?
    ): List<VodSubtitleTrackOption> = runCatching {
        val videoId = if (mediaType == "series" && epNum != null) {
            "$imdbId:${seasonNum ?: 1}:$epNum"
        } else {
            imdbId
        }
        val url = "https://opensubtitles-v3.strem.io/subtitles/$mediaType/$videoId.json"
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "Mozilla/5.0 (Android) QUANGLN-TV")
            .header("Accept", "application/json")
            .build()
        val body = client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@use ""
            resp.body?.string().orEmpty()
        }
        if (!body.startsWith("{")) return@runCatching emptyList()
        val arr = JSONObject(body).optJSONArray("subtitles") ?: return@runCatching emptyList()
        buildList {
            for (i in 0 until arr.length()) {
                val s = arr.optJSONObject(i) ?: continue
                val dlUrl = s.optString("url").trim()
                if (!dlUrl.startsWith("http://") && !dlUrl.startsWith("https://")) continue
                val rawLang = s.optString("lang").trim().lowercase(Locale.US)
                val isVi = rawLang == "vie" || rawLang == "vi" || rawLang.startsWith("vi-") || "viet" in rawLang
                val fmt = if (dlUrl.substringBefore('?').endsWith(".vtt", true)) "vtt" else "srt"
                val subId = s.optString("id").ifBlank { "${rawLang}_$i" }
                add(
                    VodSubtitleTrackOption(
                        id = "osv3_${subId.hashCode()}_$i",
                        fileName = "[OSv3] ${formatLanguageLabel(rawLang, rawLang, "", isVi)} #$i.$fmt",
                        languageCode = rawLang.take(3).ifBlank { "en" },
                        languageLabel = formatLanguageLabel(rawLang, rawLang, "", isVi),
                        downloadUrl = dlUrl,
                        isVietnamese = isVi,
                        format = fmt
                    )
                )
            }
        }.take(16)
    }.getOrDefault(emptyList())

    private fun searchYifySubtitles(imdbId: String): List<VodSubtitleTrackOption> = runCatching {
        val pageUrl = "https://yifysubtitles.ch/movie-imdb/$imdbId"
        val req = Request.Builder()
            .url(pageUrl)
            .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/131.0.0.0 Mobile Safari/537.36")
            .build()
        val html = client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@use ""
            resp.body?.string().orEmpty()
        }
        if (html.isBlank()) return@runCatching emptyList()
        val links = YIFY_SUB_LINK_REGEX.findAll(html)
            .map { it.groupValues[1] }
            .distinct()
            .toList()
        val preferred = links.filter { path ->
            val low = path.lowercase(Locale.US)
            "vietnamese" in low || "english" in low
        }.sortedBy { if ("vietnamese" in it.lowercase(Locale.US)) 0 else 1 }.take(6)

        preferred.mapIndexed { idx, relPath ->
            val slug = relPath.substringAfterLast('/').trim()
            val isVi = relPath.contains("vietnamese", ignoreCase = true)
            val dlUrl = "https://yifysubtitles.ch/subtitle/$slug.zip"
            VodSubtitleTrackOption(
                id = "yify_${slug.hashCode()}_$idx",
                fileName = "[YIFY] $slug.srt",
                languageCode = if (isVi) "vi" else "en",
                languageLabel = if (isVi) "Tiếng Việt" else "Tiếng Anh (Tự dịch)",
                downloadUrl = dlUrl,
                isVietnamese = isVi,
                format = "srt"
            )
        }
    }.getOrDefault(emptyList())

    private fun formatLanguageLabel(iso: String, langId: String, langName: String, isVi: Boolean): String = when {
        isVi -> "Tiếng Việt"
        iso.startsWith("en") || langId.startsWith("eng") -> "Tiếng Anh (Tự dịch)"
        iso.startsWith("zh") || langId.startsWith("chi") || langId.startsWith("zho") -> "Tiếng Trung (Tự dịch)"
        iso.startsWith("ko") || langId.startsWith("kor") -> "Tiếng Hàn (Tự dịch)"
        iso.startsWith("ja") || langId.startsWith("jpn") -> "Tiếng Nhật (Tự dịch)"
        iso.startsWith("th") || langId.startsWith("tha") -> "Tiếng Thái (Tự dịch)"
        iso.startsWith("fr") || langId.startsWith("fra") -> "Tiếng Pháp (Tự dịch)"
        langName.isNotBlank() -> "$langName (Tự dịch)"
        else -> iso.uppercase(Locale.US).ifBlank { "SUB" }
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
                resp.body?.byteStream()?.use { ins -> readBoundedBytes(ins, MAX_SUBTITLE_BYTES) } ?: ByteArray(0)
            }
            if (bytes.isEmpty()) error("Tệp phụ đề rỗng")

            val isGzip = cleanUrl.endsWith(".gz", ignoreCase = true) ||
                (bytes.size >= 2 && bytes[0] == 0x1F.toByte() && bytes[1] == 0x8B.toByte())
            val isZip = cleanUrl.endsWith(".zip", ignoreCase = true) ||
                (bytes.size >= 4 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte())
            val plainBytes = when {
                isGzip -> GZIPInputStream(ByteArrayInputStream(bytes)).use { readBoundedBytes(it, MAX_SUBTITLE_BYTES) }
                isZip -> extractSubtitleBytesFromZip(bytes) ?: error("Không thấy tệp .srt/.vtt trong tệp ZIP")
                else -> bytes
            }
            val text = decodeSubtitleText(plainBytes)
            val cues = parseSrtOrVtt(text)
            if (cues.isEmpty()) error("Không đọc được mốc phụ đề SRT/VTT từ tệp này")
            cues
        }
    }

    private fun extractSubtitleBytesFromZip(zipBytes: ByteArray): ByteArray? = runCatching {
        ZipInputStream(ByteArrayInputStream(zipBytes)).use { zis ->
            var fallback: ByteArray? = null
            while (true) {
                val entry = zis.nextEntry ?: break
                if (!entry.isDirectory) {
                    val nameLow = entry.name.lowercase(Locale.US)
                    if (nameLow.endsWith(".srt") || nameLow.endsWith(".vtt")) {
                        val content = readBoundedBytes(zis, MAX_SUBTITLE_BYTES)
                        if (content.size > 12) return@use content
                    } else if (fallback == null && nameLow.endsWith(".txt")) {
                        fallback = readBoundedBytes(zis, MAX_SUBTITLE_BYTES)
                    }
                }
                zis.closeEntry()
            }
            fallback
        }
    }.getOrNull()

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

    private fun extractSeasonAndEpisode(epLabel: String): Pair<Int?, Int?> {
        val seMatch = SEASON_EP_REGEX.find(epLabel)
        if (seMatch != null) {
            return seMatch.groupValues[1].toIntOrNull() to seMatch.groupValues[2].toIntOrNull()
        }
        val epNum = EP_NUMBER_REGEX.find(epLabel)?.groupValues?.getOrNull(1)?.toIntOrNull()?.takeIf { it > 0 }
        return null to epNum
    }

    companion object {
        internal const val MAX_SUBTITLE_BYTES = 2 * 1024 * 1024
        internal const val HASH_CHUNK_BYTES = 65_536

        /**
         * Computes the standard OpenSubtitles 64-bit moviehash (fileSize + sum of 64-bit LE longs
         * across the first and last 64KB chunks), formatted as a 16-char lowercase hex string.
         */
        internal fun computeOpenSubtitlesHash(
            fileSize: Long,
            head64k: ByteArray,
            tail64k: ByteArray
        ): String {
            var hash = fileSize
            fun accumulate(bytes: ByteArray) {
                val len = minOf(bytes.size, HASH_CHUNK_BYTES) and 7.inv()
                val bb = ByteBuffer.wrap(bytes, 0, len).order(ByteOrder.LITTLE_ENDIAN)
                while (bb.hasRemaining()) {
                    hash += bb.long
                }
            }
            accumulate(head64k)
            accumulate(tail64k)
            return String.format(Locale.US, "%016x", hash)
        }

        /**
         * Reads at most [maxBytes] from [ins] to defend against oversized responses or zip/gzip bombs.
         */
        internal fun readBoundedBytes(ins: InputStream, maxBytes: Int = MAX_SUBTITLE_BYTES): ByteArray {
            val out = ByteArrayOutputStream()
            val buf = ByteArray(8 * 1024)
            var total = 0
            while (true) {
                val n = ins.read(buf)
                if (n < 0) break
                total += n
                if (total > maxBytes) {
                    throw IllegalStateException("Tệp phụ đề vượt quá giới hạn ${maxBytes / (1024 * 1024)} MB")
                }
                out.write(buf, 0, n)
            }
            return out.toByteArray()
        }

        private val BLOCK_SPLIT_REGEX = Regex("\\n\\s*\\n+")
        private val ASS_TAG_REGEX = Regex("\\{\\\\[^\\}]*\\}")
        private val HTML_TAG_REGEX = Regex("<[^>]+>")
        private val MULTI_SPACE_REGEX = Regex("\\s+")
        private val BRACKETS_REGEX = Regex("\\([^\\)]*\\)|\\[[^\\]]*\\]")
        private val EP_NUMBER_REGEX = Regex("(\\d+)")
        private val SEASON_EP_REGEX = Regex("(?i)S(\\d+)\\s*E(\\d+)")
        private val IMDB_ID_REGEX = Regex("^tt\\d+$", RegexOption.IGNORE_CASE)
        private val YIFY_SUB_LINK_REGEX = Regex("""href=["'](/subtitles/[^"']+)["']""", RegexOption.IGNORE_CASE)
        private val SUPPORTED_FORMATS = setOf("srt", "vtt", "webvtt")
        private val PRIORITY_FOREIGN_ISO = setOf("zh", "ko", "ja", "th", "fr", "es")
    }
}
