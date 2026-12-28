package com.quangln.tv.core.player

import android.net.Uri
import android.webkit.CookieManager
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.HttpUtil
import okhttp3.Call
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody
import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.InputStream
import java.io.InterruptedIOException
import java.io.SequenceInputStream
import java.net.URI
import java.net.URLEncoder
import java.util.Locale

object VodStreamHttpUtils {
    const val CHROME_131_MOBILE_UA =
        "Mozilla/5.0 (Linux; Android 14; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

    const val CHROME_131_DESKTOP_UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

    private val PROGRESSIVE_EXTENSIONS = listOf(
        ".mp4", ".m4v", ".mkv", ".webm", ".mov", ".avi", ".flv", ".3gp", ".m4a", ".mp3"
    )

    fun isProgressiveExtension(cleanPath: String): Boolean {
        val lower = cleanPath.substringBefore('?').substringBefore('#').lowercase(Locale.US)
        return PROGRESSIVE_EXTENSIONS.any { lower.endsWith(it) }
    }

    fun inferStreamTypeFromBytes(
        headBytes: ByteArray,
        len: Int,
        contentType: String,
        finalUrl: String
    ): String {
        val ctLower = contentType.lowercase(Locale.US)
        val safeLen = len.coerceIn(0, headBytes.size)
        var start = 0
        if (safeLen >= 3 &&
            (headBytes[0].toInt() and 0xFF) == 0xEF &&
            (headBytes[1].toInt() and 0xFF) == 0xBB &&
            (headBytes[2].toInt() and 0xFF) == 0xBF
        ) {
            start = 3
        }
        while (start < safeLen && (headBytes[start] == ' '.code.toByte() || headBytes[start] == '\t'.code.toByte() ||
                headBytes[start] == '\r'.code.toByte() || headBytes[start] == '\n'.code.toByte())
        ) {
            start++
        }
        if (safeLen - start >= 7) {
            val prefix = String(headBytes, start, 7, Charsets.US_ASCII)
            if (prefix.equals("#EXTM3U", ignoreCase = true)) return "hls"
        }
        if ("mpegurl" in ctLower) return "hls"
        if ("video/mp4" in ctLower ||
            "video/webm" in ctLower ||
            "video/x-matroska" in ctLower ||
            "video/quicktime" in ctLower ||
            "video/x-flv" in ctLower
        ) {
            return "mp4"
        }
        if (safeLen >= 8) {
            val box = String(headBytes, 4, 4, Charsets.US_ASCII)
            if (box == "ftyp" || box == "moov" || box == "mdat" || box == "wide") return "mp4"
        }
        if (safeLen >= 4 &&
            (headBytes[0].toInt() and 0xFF) == 0x1A &&
            (headBytes[1].toInt() and 0xFF) == 0x45 &&
            (headBytes[2].toInt() and 0xFF) == 0xDF &&
            (headBytes[3].toInt() and 0xFF) == 0xA3
        ) {
            return "mp4"
        }
        if (safeLen >= 4 &&
            headBytes[0] == 'F'.code.toByte() &&
            headBytes[1] == 'L'.code.toByte() &&
            headBytes[2] == 'V'.code.toByte() &&
            headBytes[3].toInt() == 1
        ) {
            return "mp4"
        }
        if (safeLen >= 12 &&
            headBytes[0] == 'R'.code.toByte() &&
            headBytes[1] == 'I'.code.toByte() &&
            headBytes[2] == 'F'.code.toByte() &&
            headBytes[3] == 'F'.code.toByte() &&
            headBytes[8] == 'A'.code.toByte() &&
            headBytes[9] == 'V'.code.toByte() &&
            headBytes[10] == 'I'.code.toByte() &&
            headBytes[11] == ' '.code.toByte()
        ) {
            return "mp4"
        }
        if (safeLen >= 189 && headBytes[0] == 0x47.toByte() && headBytes[188] == 0x47.toByte()) {
            return "mpegts"
        }
        val cleanPath = finalUrl.substringBefore('?').substringBefore('#').lowercase(Locale.US)
        return when {
            isProgressiveExtension(cleanPath) -> "mp4"
            cleanPath.endsWith(".m3u8") -> "hls"
            else -> "auto"
        }
    }

    fun nextVodTransientRetryDelayMs(attempt: Int): Long? = when (attempt) {
        0 -> 600L
        1 -> 1_500L
        2 -> 2_800L
        else -> null
    }

    internal val FORBIDDEN_STREAM_HEADERS = setOf(
        "host",
        "connection",
        "keep-alive",
        "content-length",
        "transfer-encoding",
        "te",
        "upgrade",
        "proxy-connection",
        "range",
        "accept-encoding"
    )

    fun sanitizeHttpStreamUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return ""
        val withScheme = if (trimmed.startsWith("//")) "https:$trimmed" else trimmed
        val parsed = withScheme.toHttpUrlOrNull()
        if (parsed != null) return parsed.toString()

        // Fallback: preserve ASCII URL structure while percent-encoding spaces and non-ASCII chars.
        val sb = StringBuilder(withScheme.length + 16)
        for (ch in withScheme) {
            when {
                ch == ' ' -> sb.append("%20")
                ch.code in 0x21..0x7E -> sb.append(ch)
                else -> sb.append(URLEncoder.encode(ch.toString(), "UTF-8").replace("+", "%20"))
            }
        }
        return sb.toString()
    }

    fun sanitizeStreamHeaders(rawHeaders: Map<String, String>): Pair<String?, Map<String, String>> {
        var extractedUa: String? = null
        val cleaned = LinkedHashMap<String, String>()
        for ((rawKey, rawVal) in rawHeaders) {
            val k = rawKey.trim()
            val v = rawVal.trim()
            if (k.isEmpty() || v.isEmpty()) continue
            val lower = k.lowercase(Locale.US)
            if (lower == "user-agent") {
                extractedUa = v
                continue
            }
            if (lower in FORBIDDEN_STREAM_HEADERS) continue
            val existing = cleaned.keys.firstOrNull { it.equals(k, ignoreCase = true) }
            if (existing != null) cleaned.remove(existing)
            cleaned[k] = v
        }
        return extractedUa to cleaned
    }

    fun extractHttpStatusCode(error: PlaybackException): Int {
        var cur: Throwable? = error.cause
        var hops = 0
        while (cur != null && hops < 5) {
            if (cur is HttpDataSource.InvalidResponseCodeException) {
                return cur.responseCode
            }
            cur = cur.cause
            hops++
        }
        return 0
    }

    fun formatReadablePlaybackError(errorCodeName: String, httpCode: Int): String = when (httpCode) {
        403 -> "Lỗi HTTP 403 (bị chặn truy cập / hotlink)"
        401 -> "Lỗi HTTP 401 (cần xác thực / token hết hạn)"
        404, 410 -> "Lỗi HTTP $httpCode (link phát đã hết hạn)"
        429 -> "Lỗi HTTP 429 (server giới hạn tốc độ)"
        400, 416, 421 -> "Lỗi HTTP $httpCode (yêu cầu không hợp lệ)"
        in 500..599 -> "Lỗi máy chủ HTTP $httpCode"
        in 1..499 -> "Lỗi HTTP $httpCode"
        else -> "Lỗi phát ($errorCodeName)"
    }

    /**
     * Detects MacCMS/CDN HLS MPEG-TS segments disguised with a fake image header (PNG/JPEG/GIF/BMP)
     * and returns the byte offset where 3 consecutive 188-byte MPEG-TS sync bytes (0x47) begin.
     */
    fun findDisguisedTsOffset(buf: ByteArray, len: Int, url: String, contentType: String): Int {
        if (len < 400 || buf[0] == 0x47.toByte()) return 0
        val ctLower = contentType.lowercase(Locale.US)
        if ("text/" in ctLower || "mpegurl" in ctLower || "json" in ctLower || "xml" in ctLower) return 0
        // Skip HLS playlists (#EXTM3U) and MP4 boxes (ftyp at offset 4..8)
        if (buf[0] == '#'.code.toByte() || buf[0] == '{'.code.toByte() || buf[0] == '<'.code.toByte()) return 0
        if (len >= 8 &&
            buf[4] == 'f'.code.toByte() &&
            buf[5] == 't'.code.toByte() &&
            buf[6] == 'y'.code.toByte() &&
            buf[7] == 'p'.code.toByte()
        ) {
            return 0
        }

        val isPng = (buf[0].toInt() and 0xFF) == 0x89 &&
            buf[1] == 'P'.code.toByte() && buf[2] == 'N'.code.toByte() && buf[3] == 'G'.code.toByte()
        val isJpeg = (buf[0].toInt() and 0xFF) == 0xFF &&
            (buf[1].toInt() and 0xFF) == 0xD8 && (buf[2].toInt() and 0xFF) == 0xFF
        val isGif = buf[0] == 'G'.code.toByte() && buf[1] == 'I'.code.toByte() &&
            buf[2] == 'F'.code.toByte() && buf[3] == '8'.code.toByte()
        val isBmp = buf[0] == 'B'.code.toByte() && buf[1] == 'M'.code.toByte()
        val pathLower = url.substringBefore('?').substringBefore('#').lowercase(Locale.US)
        val hasCandidateExt = pathLower.endsWith(".ts") ||
            pathLower.endsWith(".png") ||
            pathLower.endsWith(".jpg") ||
            pathLower.endsWith(".jpeg") ||
            pathLower.endsWith(".gif") ||
            pathLower.endsWith(".webp") ||
            pathLower.endsWith(".bmp")
        if (!isPng && !isJpeg && !isGif && !isBmp && !hasCandidateExt) return 0

        val scanEnd = (len - 377).coerceAtMost(4096)
        var i = 1
        while (i <= scanEnd) {
            if (buf[i] == 0x47.toByte() &&
                buf[i + 188] == 0x47.toByte() &&
                buf[i + 376] == 0x47.toByte()
            ) {
                return i
            }
            i++
        }
        return 0
    }

    /**
     * Progressive skip offsets for recovering past a corrupted mid-movie HLS/container segment.
     */
    fun nextContainerSkipMs(attempt: Int): Long? = when (attempt) {
        0 -> 6_000L
        1 -> 12_000L
        2 -> 20_000L
        else -> null
    }
}

@UnstableApi
class OkHttpMediaDataSource(
    private val callFactory: Call.Factory,
    private val userAgent: String,
    defaultHeaders: Map<String, String> = emptyMap()
) : BaseDataSource(/* isNetwork = */ true), HttpDataSource {

    class Factory(
        private val callFactory: Call.Factory,
        private val userAgent: String
    ) : HttpDataSource.Factory {
        private val defaultRequestProperties = LinkedHashMap<String, String>()

        override fun setDefaultRequestProperties(defaultRequestProperties: MutableMap<String, String>): HttpDataSource.Factory {
            synchronized(this.defaultRequestProperties) {
                this.defaultRequestProperties.clear()
                this.defaultRequestProperties.putAll(defaultRequestProperties)
            }
            return this
        }

        override fun createDataSource(): HttpDataSource {
            val snapshot = synchronized(defaultRequestProperties) {
                LinkedHashMap(defaultRequestProperties)
            }
            return OkHttpMediaDataSource(callFactory, userAgent, snapshot)
        }
    }

    private val defaultProperties = LinkedHashMap(defaultHeaders)
    private val requestProperties = LinkedHashMap<String, String>()
    private var dataSpec: DataSpec? = null
    private var activeCall: Call? = null
    private var response: Response? = null
    private var responseByteStream: InputStream? = null
    private var opened: Boolean = false
    private var bytesToRead: Long = C.LENGTH_UNSET.toLong()
    private var bytesRead: Long = 0L

    override fun getUri(): Uri? {
        val finalUrl = response?.request?.url?.toString()
        return if (!finalUrl.isNullOrBlank()) Uri.parse(finalUrl) else dataSpec?.uri
    }

    override fun getResponseCode(): Int = response?.code ?: -1

    override fun getResponseHeaders(): Map<String, List<String>> =
        response?.headers?.toMultimap() ?: emptyMap()

    override fun setRequestProperty(name: String, value: String) {
        synchronized(requestProperties) {
            requestProperties[name] = value
        }
    }

    override fun clearRequestProperty(name: String) {
        synchronized(requestProperties) {
            requestProperties.remove(name)
        }
    }

    override fun clearAllRequestProperties() {
        synchronized(requestProperties) {
            requestProperties.clear()
        }
    }

    override fun open(dataSpec: DataSpec): Long {
        this.dataSpec = dataSpec
        bytesRead = 0L
        bytesToRead = 0L
        transferInitializing(dataSpec)

        val request = buildOkHttpRequest(dataSpec)
        val call = callFactory.newCall(request)
        activeCall = call
        val execResponse: Response = try {
            call.execute()
        } catch (e: IOException) {
            activeCall = null
            throw HttpDataSource.HttpDataSourceException.createForIOException(
                e,
                dataSpec,
                HttpDataSource.HttpDataSourceException.TYPE_OPEN
            )
        }

        this.response = execResponse
        val body: ResponseBody? = execResponse.body
        val code = execResponse.code
        val headersMap = execResponse.headers.toMultimap()

        if (!execResponse.isSuccessful) {
            val errorBodyBytes = runCatching {
                body?.byteStream()?.use { ins -> readUpTo(ins, 4096) } ?: ByteArray(0)
            }.getOrDefault(ByteArray(0))
            closeConnectionQuietly()
            throw HttpDataSource.InvalidResponseCodeException(
                code,
                execResponse.message,
                null,
                headersMap,
                dataSpec,
                errorBodyBytes
            )
        }

        val inputStream = body?.byteStream() ?: run {
            closeConnectionQuietly()
            throw HttpDataSource.HttpDataSourceException(
                "Empty HTTP response body",
                dataSpec,
                PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
                HttpDataSource.HttpDataSourceException.TYPE_OPEN
            )
        }
        responseByteStream = inputStream

        val bytesToSkip = if (code == 200 && dataSpec.position != 0L) dataSpec.position else 0L
        val contentLength = HttpUtil.getContentLength(
            execResponse.header("Content-Length"),
            execResponse.header("Content-Range")
        )
        bytesToRead = if (dataSpec.length != C.LENGTH_UNSET.toLong()) {
            dataSpec.length
        } else if (contentLength != C.LENGTH_UNSET.toLong()) {
            if (code == 200 && bytesToSkip > 0L) (contentLength - bytesToSkip).coerceAtLeast(0L) else contentLength
        } else {
            C.LENGTH_UNSET.toLong()
        }

        var activeStream: InputStream = inputStream
        if (bytesToSkip > 0L) {
            if (bytesToSkip > 4L * 1024L * 1024L) {
                closeConnectionQuietly()
                throw HttpDataSource.HttpDataSourceException(
                    dataSpec,
                    PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE,
                    HttpDataSource.HttpDataSourceException.TYPE_OPEN
                )
            }
            try {
                skipFully(activeStream, bytesToSkip, dataSpec)
            } catch (e: IOException) {
                closeConnectionQuietly()
                throw if (e is HttpDataSource.HttpDataSourceException) {
                    e
                } else {
                    HttpDataSource.HttpDataSourceException.createForIOException(
                        e,
                        dataSpec,
                        HttpDataSource.HttpDataSourceException.TYPE_OPEN
                    )
                }
            }
        } else if (dataSpec.position == 0L) {
            val finalUrl = execResponse.request.url.toString()
            val contentType = execResponse.header("Content-Type").orEmpty()
            val ctLower = contentType.lowercase(Locale.US)
            val pathLower = finalUrl.substringBefore('?').substringBefore('#').lowercase(Locale.US)
            val isMouflonPlaylist = ("mpegurl" in ctLower || pathLower.endsWith(".m3u8")) &&
                StripchatMouflonDecryptor.isCandidateMouflonUrl(finalUrl)
            val isTextOrPlaylist = "text/" in ctLower || "mpegurl" in ctLower || "json" in ctLower || "xml" in ctLower
            if (isMouflonPlaylist) {
                val rawBytes = try {
                    readUpTo(activeStream, 512 * 1024)
                } catch (e: IOException) {
                    closeConnectionQuietly()
                    throw HttpDataSource.HttpDataSourceException.createForIOException(
                        e,
                        dataSpec,
                        HttpDataSource.HttpDataSourceException.TYPE_OPEN
                    )
                }
                val rawText = String(rawBytes, Charsets.UTF_8)
                val originHint = execResponse.request.header("Origin")?.takeIf { it.isNotBlank() }
                    ?: execResponse.request.header("Referer")?.let { ref ->
                        runCatching {
                            val u = URI(ref)
                            if (u.scheme != null && u.host != null) {
                                val p = if (u.port > 0 && u.port != 80 && u.port != 443) ":${u.port}" else ""
                                "${u.scheme}://${u.host}$p"
                            } else {
                                null
                            }
                        }.getOrNull()
                    }
                when (val tx = StripchatMouflonDecryptor.transformPlaylistIfNeeded(rawText, finalUrl, callFactory, originHint)) {
                    is StripchatMouflonDecryptor.TransformResult.Rewritten -> {
                        val rewrittenBytes = tx.body.toByteArray(Charsets.UTF_8)
                        activeStream = ByteArrayInputStream(rewrittenBytes)
                        responseByteStream = activeStream
                        bytesToRead = rewrittenBytes.size.toLong()
                    }
                    is StripchatMouflonDecryptor.TransformResult.KeyMissing -> {
                        closeConnectionQuietly()
                        throw HttpDataSource.HttpDataSourceException(
                            "Không có khóa giải mã luồng Live (pkey=${tx.pkey})",
                            dataSpec,
                            PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
                            HttpDataSource.HttpDataSourceException.TYPE_OPEN
                        )
                    }
                    StripchatMouflonDecryptor.TransformResult.Unchanged -> {
                        activeStream = ByteArrayInputStream(rawBytes)
                        responseByteStream = activeStream
                        bytesToRead = rawBytes.size.toLong()
                    }
                }
            } else if (!isTextOrPlaylist &&
                "video/mp4" !in ctLower &&
                "video/webm" !in ctLower &&
                "video/x-matroska" !in ctLower &&
                !VodStreamHttpUtils.isProgressiveExtension(pathLower)
            ) {
                val peekLimit = if (dataSpec.length != C.LENGTH_UNSET.toLong()) {
                    minOf(4096L, dataSpec.length).toInt().coerceAtLeast(0)
                } else {
                    4096
                }
                val peekBuf = ByteArray(peekLimit)
                var peekLen = 0
                while (peekLen < peekBuf.size) {
                    val r = try {
                        activeStream.read(peekBuf, peekLen, peekBuf.size - peekLen)
                    } catch (e: IOException) {
                        closeConnectionQuietly()
                        throw HttpDataSource.HttpDataSourceException.createForIOException(
                            e,
                            dataSpec,
                            HttpDataSource.HttpDataSourceException.TYPE_OPEN
                        )
                    }
                    if (r < 0) break
                    peekLen += r
                    if (peekLen >= 16 && peekBuf[0] == 0x47.toByte()) break
                    if (peekLen >= 8 &&
                        peekBuf[4] == 'f'.code.toByte() &&
                        peekBuf[5] == 't'.code.toByte() &&
                        peekBuf[6] == 'y'.code.toByte() &&
                        peekBuf[7] == 'p'.code.toByte()
                    ) break
                    if (peekBuf[0] == '#'.code.toByte()) break
                }
                if (peekLen > 0) {
                    val tsOffset = VodStreamHttpUtils.findDisguisedTsOffset(
                        buf = peekBuf,
                        len = peekLen,
                        url = execResponse.request.url.toString(),
                        contentType = contentType
                    )
                    if (tsOffset > 0 && bytesToRead != C.LENGTH_UNSET.toLong()) {
                        bytesToRead = (bytesToRead - tsOffset).coerceAtLeast(0L)
                    }
                    activeStream = SequenceInputStream(
                        ByteArrayInputStream(peekBuf, tsOffset, peekLen - tsOffset),
                        activeStream
                    )
                    responseByteStream = activeStream
                }
            }
        }

        opened = true
        transferStarted(dataSpec)
        return bytesToRead
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        if (bytesToRead != C.LENGTH_UNSET.toLong()) {
            val remaining = bytesToRead - bytesRead
            if (remaining <= 0L) return C.RESULT_END_OF_INPUT
        }
        val toRead = if (bytesToRead != C.LENGTH_UNSET.toLong()) {
            minOf(length.toLong(), bytesToRead - bytesRead).toInt()
        } else {
            length
        }
        val stream = responseByteStream ?: return C.RESULT_END_OF_INPUT
        val read = try {
            stream.read(buffer, offset, toRead)
        } catch (e: IOException) {
            throw HttpDataSource.HttpDataSourceException.createForIOException(
                e,
                checkNotNull(dataSpec),
                HttpDataSource.HttpDataSourceException.TYPE_READ
            )
        }
        if (read == -1) return C.RESULT_END_OF_INPUT
        bytesRead += read
        bytesTransferred(read)
        return read
    }

    override fun close() {
        try {
            closeConnectionQuietly()
        } finally {
            if (opened) {
                opened = false
                transferEnded()
            }
            dataSpec = null
        }
    }

    private fun buildOkHttpRequest(dataSpec: DataSpec): Request {
        val rawUrl = dataSpec.uri.toString()
        val sanitizedUrl = VodStreamHttpUtils.sanitizeHttpStreamUrl(rawUrl)
        val parsedUrl = sanitizedUrl.toHttpUrlOrNull()
            ?: throw HttpDataSource.HttpDataSourceException(
                "Invalid stream URL: $rawUrl",
                dataSpec,
                PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
                HttpDataSource.HttpDataSourceException.TYPE_OPEN
            )

        val builder = Request.Builder().url(parsedUrl)
        val mergedHeaders = LinkedHashMap<String, String>()
        synchronized(defaultProperties) {
            mergedHeaders.putAll(defaultProperties)
        }
        synchronized(requestProperties) {
            mergedHeaders.putAll(requestProperties)
        }
        mergedHeaders.putAll(dataSpec.httpRequestHeaders)

        val (overrideUa, cleanHeaders) = VodStreamHttpUtils.sanitizeStreamHeaders(mergedHeaders)
        val effectiveUa = overrideUa?.takeIf { it.isNotBlank() } ?: userAgent
        builder.header("User-Agent", effectiveUa)
        cleanHeaders.forEach { (k, v) -> builder.header(k, v) }

        val rangeHeader = HttpUtil.buildRangeRequestHeader(dataSpec.position, dataSpec.length)
        if (rangeHeader != null) {
            builder.header("Range", rangeHeader)
        }

        when (dataSpec.httpMethod) {
            DataSpec.HTTP_METHOD_HEAD -> builder.head()
            DataSpec.HTTP_METHOD_GET -> builder.get()
            else -> builder.method(dataSpec.httpMethodString, null)
        }
        return builder.build()
    }

    private fun skipFully(ins: InputStream, bytesToSkip: Long, dataSpec: DataSpec) {
        var remaining = bytesToSkip
        val skipBuf = ByteArray(32 * 1024)
        while (remaining > 0L) {
            if (Thread.currentThread().isInterrupted) {
                throw InterruptedIOException("Seek skip interrupted")
            }
            val chunk = minOf(remaining, skipBuf.size.toLong()).toInt()
            val n = ins.read(skipBuf, 0, chunk)
            if (n == -1) {
                throw HttpDataSource.HttpDataSourceException(
                    dataSpec,
                    PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE,
                    HttpDataSource.HttpDataSourceException.TYPE_OPEN
                )
            }
            remaining -= n
            bytesTransferred(n)
        }
    }

    private fun readUpTo(ins: InputStream, maxBytes: Int): ByteArray {
        val buf = ByteArray(maxBytes)
        var total = 0
        while (total < maxBytes) {
            val n = ins.read(buf, total, maxBytes - total)
            if (n <= 0) break
            total += n
        }
        return if (total == buf.size) buf else buf.copyOf(total)
    }

    private fun closeConnectionQuietly() {
        runCatching { activeCall?.cancel() }
        activeCall = null
        runCatching { responseByteStream?.close() }
        responseByteStream = null
        runCatching { response?.close() }
        response = null
    }
}

/**
 * Domain-scoped OkHttp CookieJar backed by Android WebView CookieManager so cookies follow
 * only their matching origin/domain across redirects instead of leaking via a static header.
 */
class WebViewCookieJar : CookieJar {
    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        val raw = runCatching { CookieManager.getInstance().getCookie(url.toString()) }
            .getOrNull()
            ?.takeIf { it.isNotBlank() }
            ?: return emptyList()
        val out = ArrayList<Cookie>()
        raw.split(';').forEach { part ->
            val trimmed = part.trim()
            val eq = trimmed.indexOf('=')
            if (eq <= 0) return@forEach
            val parsed = Cookie.parse(url, trimmed)
                ?: runCatching {
                    Cookie.Builder()
                        .name(trimmed.substring(0, eq).trim())
                        .value(trimmed.substring(eq + 1).trim())
                        .domain(url.host)
                        .path("/")
                        .build()
                }.getOrNull()
            if (parsed != null) out.add(parsed)
        }
        return out
    }

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        if (cookies.isEmpty()) return
        runCatching {
            val cm = CookieManager.getInstance()
            cookies.forEach { cookie ->
                cm.setCookie(url.toString(), cookie.toString())
            }
        }
    }
}

object VodHttpPlaybackRecovery {
    sealed class ProbeOutcome {
        data class RetryDirect(
            val finalUrl: String,
            val streamType: String,
            val headers: Map<String, String>
        ) : ProbeOutcome()

        data class UseWebView(
            val targetUrl: String,
            val reason: String
        ) : ProbeOutcome()

        data class Failed(
            val httpCode: Int,
            val detail: String
        ) : ProbeOutcome()
    }

    fun probeAndRecover(
        client: OkHttpClient,
        originalUrl: String,
        initialHeaders: Map<String, String>,
        initialUserAgent: String,
        failedHttpCode: Int
    ): ProbeOutcome {
        val sanitizedUrl = VodStreamHttpUtils.sanitizeHttpStreamUrl(originalUrl)
        if (!sanitizedUrl.startsWith("http://") && !sanitizedUrl.startsWith("https://")) {
            return ProbeOutcome.Failed(failedHttpCode, "URL phát không hợp lệ")
        }
        val origin = extractOrigin(sanitizedUrl)
        val (_, cleanedInitial) = VodStreamHttpUtils.sanitizeStreamHeaders(initialHeaders)
        val chromeUa = VodStreamHttpUtils.CHROME_131_MOBILE_UA
        val desktopUa = VodStreamHttpUtils.CHROME_131_DESKTOP_UA

        val noRefHeaders = LinkedHashMap(cleanedInitial).apply {
            keys.removeAll { it.equals("Referer", ignoreCase = true) || it.equals("Origin", ignoreCase = true) }
        }
        val refOnlyHeaders = LinkedHashMap(cleanedInitial).apply {
            keys.removeAll { it.equals("Origin", ignoreCase = true) }
        }
        val sameOriginHeaders = LinkedHashMap(noRefHeaders).apply {
            if (origin.isNotBlank()) {
                put("Referer", "$origin/")
                put("Origin", origin)
            }
        }

        val candidates = ArrayList<Triple<Map<String, String>, String, Boolean>>(10)
        fun addCandidate(hdrs: Map<String, String>, ua: String, useRange: Boolean) {
            val sig = Triple(LinkedHashMap(hdrs), ua, useRange)
            if (candidates.none { it == sig }) candidates.add(sig)
        }

        val effectiveInitialUa = initialUserAgent.ifBlank { chromeUa }
        addCandidate(cleanedInitial, effectiveInitialUa, true)
        addCandidate(cleanedInitial, chromeUa, true)
        addCandidate(cleanedInitial, desktopUa, true)
        addCandidate(refOnlyHeaders, chromeUa, true)
        addCandidate(refOnlyHeaders, desktopUa, true)
        addCandidate(noRefHeaders, chromeUa, true)
        addCandidate(noRefHeaders, desktopUa, true)
        if (origin.isNotBlank()) addCandidate(sameOriginHeaders, chromeUa, true)
        if (failedHttpCode in setOf(400, 405, 416)) {
            addCandidate(noRefHeaders, chromeUa, false)
        }

        var lastCode = failedHttpCode
        var lastHtmlGateCode = 0
        var lastErrorMsg = ""

        for ((hdrs, ua, useRange) in candidates) {
            val reqBuilder = Request.Builder()
                .url(sanitizedUrl)
                .header("User-Agent", ua)
                .header("Accept", "*/*")
            if (useRange) {
                reqBuilder.header("Range", "bytes=0-2047")
            }
            hdrs.forEach { (k, v) -> reqBuilder.header(k, v) }

            val result = try {
                client.newCall(reqBuilder.build()).execute().use { resp ->
                    val code = resp.code
                    val contentType = resp.header("Content-Type").orEmpty().lowercase(Locale.US)
                    val cfMitigated = resp.header("cf-mitigated").orEmpty().lowercase(Locale.US)
                    val finalUrl = resp.request.url.toString()
                    val headBytes = readHeadBytes(resp.body, 512)
                    val headText = String(headBytes, Charsets.UTF_8)
                    val headLower = headText.trimStart().lowercase(Locale.US)
                    val looksHtml = "text/html" in contentType ||
                        headLower.startsWith("<!doctype") ||
                        headLower.startsWith("<html") ||
                        headLower.startsWith("<iframe") ||
                        headLower.startsWith("<script")
                    when {
                        code in 200..299 && looksHtml -> {
                            ProbeOutcome.UseWebView(finalUrl, "Luồng là trang phát WebView")
                        }
                        code in 200..299 -> {
                            val streamType = VodStreamHttpUtils.inferStreamTypeFromBytes(
                                headBytes = headBytes,
                                len = headBytes.size,
                                contentType = contentType,
                                finalUrl = finalUrl
                            )
                            val winHeaders = LinkedHashMap(hdrs).apply {
                                put("User-Agent", ua)
                            }
                            ProbeOutcome.RetryDirect(finalUrl, streamType, winHeaders)
                        }
                        else -> {
                            lastCode = code
                            if ((code == 403 || code == 503) && (looksHtml || cfMitigated.isNotBlank())) {
                                lastHtmlGateCode = code
                            }
                            null
                        }
                    }
                }
            } catch (e: Exception) {
                lastErrorMsg = e.message.orEmpty()
                null
            }
            if (result != null) return result
        }

        if (lastHtmlGateCode > 0) {
            return ProbeOutcome.UseWebView(
                targetUrl = sanitizedUrl,
                reason = "Cần mở qua WebView (HTTP $lastHtmlGateCode)"
            )
        }
        return ProbeOutcome.Failed(
            httpCode = lastCode,
            detail = lastErrorMsg.ifBlank { VodStreamHttpUtils.formatReadablePlaybackError("HTTP_ERROR", lastCode) }
        )
    }

    private fun readHeadBytes(body: ResponseBody?, maxBytes: Int): ByteArray {
        if (body == null) return ByteArray(0)
        return runCatching {
            val ins = body.byteStream()
            val buf = ByteArray(maxBytes)
            var total = 0
            while (total < maxBytes) {
                val n = ins.read(buf, total, maxBytes - total)
                if (n <= 0) break
                total += n
            }
            if (total == buf.size) buf else buf.copyOf(total)
        }.getOrDefault(ByteArray(0))
    }

    private fun extractOrigin(url: String): String = runCatching {
        val u = URI(url)
        val scheme = u.scheme ?: return@runCatching ""
        val host = u.host ?: return@runCatching ""
        val portPart = if (u.port > 0 && u.port != 80 && u.port != 443) ":${u.port}" else ""
        "$scheme://$host$portPart"
    }.getOrDefault("")
}
