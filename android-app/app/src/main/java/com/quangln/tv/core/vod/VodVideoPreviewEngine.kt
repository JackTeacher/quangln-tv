package com.quangln.tv.core.vod

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.media.MediaMetadataRetriever
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.net.URI
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.min

data class VodPreviewFrame(
    val filePath: String,
    val timestampMs: Long,
    val durationMs: Long
)

data class VodVideoPreviewResult(
    val storyboardImageUrl: String = "",
    val storyboardReferer: String = "",
    val frames: List<VodPreviewFrame> = emptyList(),
    val sourceLabel: String = ""
) {
    val hasPreview: Boolean
        get() = storyboardImageUrl.isNotBlank() || frames.isNotEmpty()
}

fun formatVodPreviewTimestamp(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    } else {
        String.format(Locale.US, "%02d:%02d", m, s)
    }
}

class VodVideoPreviewEngine(private val context: Context) {

    private val client: OkHttpClient = SHARED_CLIENT

    private val cacheRoot: File
        get() = File(context.cacheDir, "vod_preview_grids").apply { if (!exists()) mkdirs() }

    suspend fun resolvePreview(item: VodItem, episode: VodEpisode): VodVideoPreviewResult =
        withContext(Dispatchers.IO) {
            if (episode.url.isBlank() || episode.isLazyStremio) {
                return@withContext VodVideoPreviewResult()
            }

            // Tier 1a: storyboard already captured on detail page
            if (item.previewStoryboardUrl.isNotBlank()) {
                return@withContext VodVideoPreviewResult(
                    storyboardImageUrl = item.previewStoryboardUrl,
                    storyboardReferer = episode.url.ifBlank { item.referer },
                    sourceLabel = "Xem trước"
                )
            }

            // Tier 1b: extract pre-generated storyboard / poster contact sheet from embed HTML
            if (episode.isEmbed) {
                val ref = episode.headers.entries
                    .firstOrNull { it.key.equals("Referer", ignoreCase = true) }
                    ?.value
                    ?: item.referer
                val extracted = runCatching {
                    extractEmbedStoryboardUrl(episode.url, ref)
                }.getOrDefault("")
                if (extracted.isNotBlank()) {
                    return@withContext VodVideoPreviewResult(
                        storyboardImageUrl = extracted,
                        storyboardReferer = episode.url,
                        sourceLabel = "Xem trước lưới"
                    )
                }
                return@withContext VodVideoPreviewResult()
            }

            // Tier 2: on-device 2x3 highlight grid (6 frames) for direct HLS / MP4
            val cached = loadCachedGrid(episode.url)
            if (cached.isNotEmpty()) {
                return@withContext VodVideoPreviewResult(
                    frames = cached,
                    sourceLabel = "Lưới 2×3"
                )
            }

            val headers = buildHeaders(item, episode)
            val generated = runCatching {
                if (isHlsUrl(episode)) {
                    extractHlsHighlightFrames(episode.url, headers)
                } else {
                    emptyList()
                }
            }.getOrDefault(emptyList())
                .ifEmpty {
                    runCatching { extractDirectRetrieverFrames(episode.url, headers) }
                        .getOrDefault(emptyList())
                }

            if (generated.isNotEmpty()) {
                saveCacheMeta(episode.url, generated)
                pruneCache()
                VodVideoPreviewResult(
                    frames = generated,
                    sourceLabel = "Lưới 2×3"
                )
            } else {
                VodVideoPreviewResult()
            }
        }

    private fun extractEmbedStoryboardUrl(embedUrl: String, referer: String): String {
        val html = fetchText(embedUrl, referer, maxChars = 280_000)
        if (html.isBlank()) return ""

        val candidates = ArrayList<String>()
        candidates += html
        DEAN_PACKED_REGEX.findAll(html).take(4).forEach { match ->
            val p = match.groupValues.getOrNull(1).orEmpty()
            val a = match.groupValues.getOrNull(2)?.toIntOrNull() ?: 36
            val c = match.groupValues.getOrNull(3)?.toIntOrNull() ?: 0
            val kRaw = match.groupValues.getOrNull(4).orEmpty()
            if (p.isNotBlank() && c > 0 && kRaw.isNotBlank()) {
                val unpacked = unpackDeanEdwards(p, a, c, kRaw.split('|'))
                if (unpacked.isNotBlank()) candidates += unpacked
            }
        }

        val origin = extractOrigin(embedUrl)
        for (blob in candidates) {
            val clean = blob.replace("\\/", "/").replace("\\\"", "\"").replace("\\'", "'")
            HOST_STORYBOARD_REGEX.findAll(clean).forEach { m ->
                val url = normalizeUrl(origin, m.groupValues[0])
                if (isUsablePreviewImage(url)) return url
            }
            PLAYER_IMAGE_REGEX.findAll(clean).forEach { m ->
                val url = normalizeUrl(origin, m.groupValues[1])
                if (isUsablePreviewImage(url)) return url
            }
            PLAYER_POSTER_REGEX.findAll(clean).forEach { m ->
                val url = normalizeUrl(origin, m.groupValues[1])
                if (isUsablePreviewImage(url)) return url
            }
            OG_IMAGE_REGEX.findAll(clean).forEach { m ->
                val url = normalizeUrl(origin, m.groupValues[1])
                if (isUsablePreviewImage(url)) return url
            }
        }
        return ""
    }

    private suspend fun extractHlsHighlightFrames(
        playlistUrl: String,
        headers: Map<String, String>
    ): List<VodPreviewFrame> {
        val referer = headers.entries.firstOrNull { it.key.equals("Referer", true) }?.value.orEmpty()
        var currentUrl = playlistUrl
        var playlistText = fetchText(currentUrl, referer, maxChars = 400_000)
        if (playlistText.isBlank() || "#EXTM3U" !in playlistText.uppercase(Locale.US)) {
            return emptyList()
        }

        // If master playlist, pick lowest bandwidth variant for fast lightweight segment grabs
        if ("#EXT-X-STREAM-INF" in playlistText.uppercase(Locale.US)) {
            val chosenVariant = pickLowestBandwidthVariant(playlistText, currentUrl)
            if (chosenVariant.isNullOrBlank()) return emptyList()
            currentUrl = chosenVariant
            playlistText = fetchText(currentUrl, referer, maxChars = 400_000)
            if (playlistText.isBlank()) return emptyList()
        }

        // Encrypted HLS needs ExoPlayer/DRM, skip raw segment download and let retriever try fallback
        if (playlistText.contains("#EXT-X-KEY", ignoreCase = true) &&
            !playlistText.contains("METHOD=NONE", ignoreCase = true)
        ) {
            return emptyList()
        }

        val segments = parseHlsSegments(playlistText, currentUrl)
        if (segments.isEmpty()) return emptyList()
        val totalDurationMs = segments.last().let { it.startMs + it.durationMs }.coerceAtLeast(1_000L)

        val targets = PREVIEW_FRACTIONS.map { frac ->
            val targetMs = (totalDurationMs * frac).toLong()
            segments.firstOrNull { targetMs in it.startMs..(it.startMs + it.durationMs) }
                ?: segments.lastOrNull { it.startMs <= targetMs }
                ?: segments.first()
        }.distinctBy { it.url }

        val dir = dirForUrl(playlistUrl).apply { if (!exists()) mkdirs() }
        val results = ArrayList<VodPreviewFrame>()

        // Download in 2 batches of 3 segments (never downloads the whole video)
        for ((batchIdx, batch) in targets.chunked(3).withIndex()) {
            val batchFrames = coroutineScope {
                batch.mapIndexed { innerIdx, seg ->
                    val frameIndex = batchIdx * 3 + innerIdx
                    async {
                        withTimeoutOrNull(8_000L) {
                            grabSingleSegmentFrame(
                                seg = seg,
                                totalDurationMs = totalDurationMs,
                                referer = referer.ifBlank { currentUrl },
                                outFile = File(dir, "f_$frameIndex.jpg")
                            )
                        }
                    }
                }.awaitAll().filterNotNull()
            }
            results += batchFrames
        }

        return results.sortedBy { it.timestampMs }
    }

    private fun grabSingleSegmentFrame(
        seg: HlsSegmentInfo,
        totalDurationMs: Long,
        referer: String,
        outFile: File
    ): VodPreviewFrame? {
        val tempFile = File.createTempFile("lcr_seg_", ".ts", context.cacheDir)
        var retriever: MediaMetadataRetriever? = null
        return try {
            val reqBuilder = Request.Builder()
                .url(seg.url)
                .header("User-Agent", VodWebPageResolver.MOBILE_CHROME_UA)
            if (referer.isNotBlank()) reqBuilder.header("Referer", referer)

            client.newCall(reqBuilder.build()).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val body = resp.body ?: return null
                val len = body.contentLength()
                if (len > MAX_SEGMENT_BYTES) return null
                body.byteStream().use { input ->
                    FileOutputStream(tempFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        var total = 0L
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            total += read
                            if (total > MAX_SEGMENT_BYTES) return null
                            output.write(buffer, 0, read)
                        }
                    }
                }
            }
            if (tempFile.length() < 1024L) return null

            retriever = MediaMetadataRetriever().apply {
                setDataSource(tempFile.absolutePath)
            }
            val bmp = extractBrightFrame(retriever, preferredUs = 0L, retryOffsetUs = 1_500_000L) ?: return null
            saveScaledJpeg(bmp, outFile)
            VodPreviewFrame(
                filePath = outFile.absolutePath,
                timestampMs = seg.startMs,
                durationMs = totalDurationMs
            )
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { retriever?.release() }
            runCatching { if (tempFile.exists()) tempFile.delete() }
        }
    }

    private fun extractDirectRetrieverFrames(
        streamUrl: String,
        headers: Map<String, String>
    ): List<VodPreviewFrame> {
        var retriever: MediaMetadataRetriever? = null
        return try {
            retriever = MediaMetadataRetriever().apply {
                setDataSource(streamUrl, headers)
            }
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()
                ?.coerceAtLeast(0L)
                ?: 0L
            if (durationMs <= 1_000L) return emptyList()

            val dir = dirForUrl(streamUrl).apply { if (!exists()) mkdirs() }
            val frames = ArrayList<VodPreviewFrame>(PREVIEW_FRACTIONS.size)
            PREVIEW_FRACTIONS.forEachIndexed { idx, frac ->
                val tsMs = (durationMs * frac).toLong().coerceIn(0L, (durationMs - 500L).coerceAtLeast(0L))
                val bmp = extractBrightFrame(
                    retriever = retriever,
                    preferredUs = tsMs * 1_000L,
                    retryOffsetUs = 3_000_000L
                ) ?: return@forEachIndexed
                val outFile = File(dir, "f_$idx.jpg")
                saveScaledJpeg(bmp, outFile)
                frames += VodPreviewFrame(
                    filePath = outFile.absolutePath,
                    timestampMs = tsMs,
                    durationMs = durationMs
                )
            }
            frames
        } catch (_: Throwable) {
            emptyList()
        } finally {
            runCatching { retriever?.release() }
        }
    }

    private fun extractBrightFrame(
        retriever: MediaMetadataRetriever,
        preferredUs: Long,
        retryOffsetUs: Long
    ): Bitmap? {
        val first = runCatching {
            retriever.getFrameAtTime(preferredUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
        }.getOrNull() ?: return null
        if (averageLuma(first) >= MIN_FRAME_LUMA) return first
        val second = runCatching {
            retriever.getFrameAtTime(preferredUs + retryOffsetUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
        }.getOrNull()
        return if (second != null && averageLuma(second) > averageLuma(first)) {
            first.recycle()
            second
        } else {
            second?.recycle()
            first
        }
    }

    private fun averageLuma(bmp: Bitmap): Int {
        val w = bmp.width
        val h = bmp.height
        if (w <= 0 || h <= 0) return 0
        var sum = 0L
        var count = 0
        val stepX = (w / 10).coerceAtLeast(1)
        val stepY = (h / 10).coerceAtLeast(1)
        var y = stepY / 2
        while (y < h) {
            var x = stepX / 2
            while (x < w) {
                val px = bmp.getPixel(x, y)
                val luma = (Color.red(px) * 299 + Color.green(px) * 587 + Color.blue(px) * 114) / 1000
                sum += luma
                count++
                x += stepX
            }
            y += stepY
        }
        return if (count == 0) 0 else (sum / count).toInt()
    }

    private fun saveScaledJpeg(src: Bitmap, outFile: File) {
        val scale = min(MAX_FRAME_WIDTH.toFloat() / src.width.coerceAtLeast(1), MAX_FRAME_HEIGHT.toFloat() / src.height.coerceAtLeast(1))
        val target = if (scale < 1f) {
            val tw = (src.width * scale).toInt().coerceAtLeast(1)
            val th = (src.height * scale).toInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(src, tw, th, true)
        } else {
            src
        }
        try {
            FileOutputStream(outFile).use { fos ->
                target.compress(Bitmap.CompressFormat.JPEG, 78, fos)
            }
        } finally {
            if (target !== src) target.recycle()
            src.recycle()
        }
    }

    private fun pickLowestBandwidthVariant(masterPlaylist: String, baseUrl: String): String? {
        val lines = masterPlaylist.lines().map { it.trim() }
        var bestBw = Long.MAX_VALUE
        var bestUrl: String? = null
        var i = 0
        while (i < lines.size) {
            val line = lines[i]
            if (line.startsWith("#EXT-X-STREAM-INF", ignoreCase = true)) {
                val bw = BANDWIDTH_REGEX.find(line)?.groupValues?.getOrNull(1)?.toLongOrNull() ?: Long.MAX_VALUE - 1
                var j = i + 1
                while (j < lines.size && (lines[j].isBlank() || lines[j].startsWith("#"))) j++
                if (j < lines.size && bw < bestBw) {
                    bestBw = bw
                    bestUrl = resolveRelativeUrl(baseUrl, lines[j])
                }
                i = j
            }
            i++
        }
        return bestUrl
    }

    private fun parseHlsSegments(mediaPlaylist: String, baseUrl: String): List<HlsSegmentInfo> {
        val out = ArrayList<HlsSegmentInfo>()
        val lines = mediaPlaylist.lines()
        var pendingDurMs = 0L
        var accMs = 0L
        for (raw in lines) {
            val line = raw.trim()
            if (line.isBlank()) continue
            if (line.startsWith("#EXTINF:", ignoreCase = true)) {
                val sec = line.substringAfter(':').substringBefore(',').trim().toDoubleOrNull() ?: 0.0
                pendingDurMs = (sec * 1000.0).toLong().coerceAtLeast(0L)
            } else if (!line.startsWith("#") && pendingDurMs > 0L) {
                val abs = resolveRelativeUrl(baseUrl, line)
                if (abs.isNotBlank()) {
                    out += HlsSegmentInfo(url = abs, startMs = accMs, durationMs = pendingDurMs)
                    accMs += pendingDurMs
                }
                pendingDurMs = 0L
            }
        }
        return out
    }

    private fun dirForUrl(url: String): File {
        val normalized = url.trim().substringBefore('#')
        val digest = MessageDigest.getInstance("SHA-256").digest(normalized.toByteArray(Charsets.UTF_8))
        val hex = digest.joinToString("") { "%02x".format(it) }.take(16)
        return File(cacheRoot, hex)
    }

    private fun loadCachedGrid(url: String): List<VodPreviewFrame> {
        val dir = dirForUrl(url)
        val meta = File(dir, "meta.txt")
        if (!meta.exists()) return emptyList()
        return runCatching {
            val frames = meta.readLines(Charsets.UTF_8).mapNotNull { line ->
                val parts = line.split('|')
                if (parts.size < 3) return@mapNotNull null
                val f = File(parts[0])
                if (!f.exists() || f.length() < 512L) return@mapNotNull null
                VodPreviewFrame(
                    filePath = f.absolutePath,
                    timestampMs = parts[1].toLongOrNull() ?: 0L,
                    durationMs = parts[2].toLongOrNull() ?: 0L
                )
            }
            if (frames.size >= 4) {
                meta.setLastModified(System.currentTimeMillis())
                frames
            } else {
                emptyList()
            }
        }.getOrDefault(emptyList())
    }

    private fun saveCacheMeta(url: String, frames: List<VodPreviewFrame>) {
        val dir = dirForUrl(url).apply { if (!exists()) mkdirs() }
        val meta = File(dir, "meta.txt")
        val content = frames.joinToString("\n") { "${it.filePath}|${it.timestampMs}|${it.durationMs}" }
        runCatching { meta.writeText(content, Charsets.UTF_8) }
    }

    private fun pruneCache() {
        runCatching {
            val dirs = cacheRoot.listFiles()?.filter { it.isDirectory }.orEmpty()
            if (dirs.size <= MAX_CACHED_VIDEOS) return@runCatching
            dirs.sortedBy { d -> File(d, "meta.txt").lastModified().takeIf { it > 0L } ?: d.lastModified() }
                .take(dirs.size - MAX_CACHED_VIDEOS)
                .forEach { it.deleteRecursively() }
        }
    }

    private fun buildHeaders(item: VodItem, episode: VodEpisode): Map<String, String> {
        val out = LinkedHashMap<String, String>()
        out["User-Agent"] = VodWebPageResolver.MOBILE_CHROME_UA
        episode.headers.forEach { (k, v) ->
            if (k.isNotBlank() && v.isNotBlank()) out[k.trim()] = v.trim()
        }
        if (!episode.skipDefaultReferer && item.referer.isNotBlank() &&
            out.keys.none { it.equals("Referer", ignoreCase = true) }
        ) {
            out["Referer"] = item.referer
        }
        return out
    }

    private fun isHlsUrl(episode: VodEpisode): Boolean {
        if (episode.streamType.equals("hls", ignoreCase = true)) return true
        val lower = episode.url.substringBefore('?').substringBefore('#').lowercase(Locale.US)
        return lower.endsWith(".m3u8") || ".m3u8" in lower || lower.endsWith(".vl")
    }

    private fun fetchText(url: String, referer: String, maxChars: Int): String = runCatching {
        val reqBuilder = Request.Builder()
            .url(url)
            .header("User-Agent", VodWebPageResolver.MOBILE_CHROME_UA)
            .header("Accept", "text/html,application/xhtml+xml,application/vnd.apple.mpegurl,*/*;q=0.8")
        if (referer.isNotBlank()) reqBuilder.header("Referer", referer)
        client.newCall(reqBuilder.build()).execute().use { resp ->
            if (!resp.isSuccessful) return@runCatching ""
            resp.body?.string().orEmpty().take(maxChars)
        }
    }.getOrDefault("")

    private fun unpackDeanEdwards(payload: String, radix: Int, count: Int, words: List<String>): String {
        if (radix < 2 || radix > 62) return ""
        val dict = HashMap<String, String>(count)
        for (i in count - 1 downTo 0) {
            val key = encodeBaseN(i, radix)
            val word = words.getOrNull(i).orEmpty()
            dict[key] = word.ifBlank { key }
        }
        return WORD_TOKEN_REGEX.replace(payload) { m ->
            val token = m.value
            dict[token] ?: token
        }
    }

    private fun encodeBaseN(num: Int, radix: Int): String {
        if (num == 0) return "0"
        val chars = "0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ"
        var n = num
        val sb = StringBuilder()
        while (n > 0) {
            sb.append(chars[n % radix])
            n /= radix
        }
        return sb.reverse().toString()
    }

    private fun isUsablePreviewImage(url: String): Boolean {
        if (url.isBlank()) return false
        val l = url.lowercase(Locale.US)
        if (!l.startsWith("http://") && !l.startsWith("https://")) return false
        return "logo" !in l &&
            "/ico/" !in l &&
            "favicon" !in l &&
            "avatar" !in l &&
            "blank." !in l &&
            !l.endsWith("/default.png")
    }

    private fun normalizeUrl(origin: String, raw: String): String {
        val clean = raw.trim().trim('"', '\'')
        return when {
            clean.startsWith("http://", true) || clean.startsWith("https://", true) -> clean
            clean.startsWith("//") -> "https:$clean"
            clean.startsWith("/") -> "$origin$clean"
            else -> ""
        }
    }

    private fun extractOrigin(rawUrl: String): String = runCatching {
        val uri = URI(rawUrl.trim())
        val portPart = if (uri.port > 0) ":${uri.port}" else ""
        "${uri.scheme}://${uri.host}$portPart"
    }.getOrDefault("")

    private fun resolveRelativeUrl(baseUrl: String, ref: String): String = runCatching {
        val clean = ref.trim()
        when {
            clean.startsWith("http://", true) || clean.startsWith("https://", true) -> clean
            clean.startsWith("//") -> "https:$clean"
            else -> URI(baseUrl).resolve(clean).toString()
        }
    }.getOrDefault("")

    companion object {
        private val PREVIEW_FRACTIONS = floatArrayOf(0.10f, 0.26f, 0.42f, 0.58f, 0.74f, 0.90f)
        private const val MAX_SEGMENT_BYTES = 2L * 1024L * 1024L
        private const val MAX_FRAME_WIDTH = 320
        private const val MAX_FRAME_HEIGHT = 180
        private const val MIN_FRAME_LUMA = 18
        private const val MAX_CACHED_VIDEOS = 40

        private val SHARED_CLIENT: OkHttpClient by lazy {
            OkHttpClient.Builder()
                .connectTimeout(7, TimeUnit.SECONDS)
                .readTimeout(10, TimeUnit.SECONDS)
                .followRedirects(true)
                .followSslRedirects(true)
                .build()
        }

        private val WORD_TOKEN_REGEX = Regex("\\b\\w+\\b")
        private val BANDWIDTH_REGEX = Regex("BANDWIDTH=(\\d+)", RegexOption.IGNORE_CASE)
        private val DEAN_PACKED_REGEX = Regex(
            "eval\\(function\\(p,a,c,k,e,d\\)\\{.*?\\}\\('((?:[^'\\\\]|\\\\.)*)',(\\d+),(\\d+),'([^']*)'\\.split\\('\\|'\\)",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
        )
        private val HOST_STORYBOARD_REGEX = Regex(
            "https?://[a-z0-9.\\-]+/i/[a-z0-9_./\\-]+\\.(?:jpg|jpeg|png|webp)",
            RegexOption.IGNORE_CASE
        )
        private val PLAYER_IMAGE_REGEX = Regex(
            "[\"']?image[\"']?\\s*:\\s*[\"'](https?://[^\"']+\\.(?:jpg|jpeg|png|webp)[^\"']*)[\"']",
            RegexOption.IGNORE_CASE
        )
        private val PLAYER_POSTER_REGEX = Regex(
            "[\"']?poster[\"']?\\s*[:=]\\s*[\"'](https?://[^\"']+\\.(?:jpg|jpeg|png|webp)[^\"']*)[\"']",
            RegexOption.IGNORE_CASE
        )
        private val OG_IMAGE_REGEX = Regex(
            "<meta[^>]*property=[\"']og:image[\"'][^>]*content=[\"'](https?://[^\"']+)[\"']",
            RegexOption.IGNORE_CASE
        )
    }
}
