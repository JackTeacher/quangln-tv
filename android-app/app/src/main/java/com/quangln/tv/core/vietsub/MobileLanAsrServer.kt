package com.quangln.tv.core.vietsub

import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.nio.charset.StandardCharsets
import java.security.SecureRandom

data class MobileLanAsrStatus(
    val running: Boolean = false,
    val url: String = "",
    val requestsHandled: Int = 0,
    val lastError: String? = null
)

/**
 * Lightweight Wi-Fi LAN HTTP server allowing a stronger Android phone to act as a zero-API-key
 * On-Device ASR station (Silero VAD + SenseVoice-Small Int8) for low-RAM Android TV Boxes.
 * Exposes an OpenAI-Whisper-compatible POST /v1/audio/transcriptions endpoint.
 */
class MobileLanAsrServer(
    private val sileroVad: SileroVadEngine,
    private val senseVoice: SenseVoiceOnnxEngine,
    private val piperTts: VietnamesePiperTtsEngine? = null,
    private val port: Int = DEFAULT_PORT,
    private val asrRouter: AsrEngineRouter? = null
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var serverSocket: ServerSocket? = null
    private var acceptJob: Job? = null

    @Volatile
    private var sessionToken: String = ""

    private val _status = MutableStateFlow(MobileLanAsrStatus())
    val status: StateFlow<MobileLanAsrStatus> = _status.asStateFlow()

    fun start(): String {
        if (_status.value.running && serverSocket != null) {
            return _status.value.url
        }
        val tokBytes = ByteArray(4).also { SecureRandom().nextBytes(it) }
        val token = tokBytes.joinToString("") { "%02x".format(it) }
        sessionToken = token
        val url = "http://${findLocalIpv4()}:$port/t/$token"
        _status.value = MobileLanAsrStatus(running = true, url = url)
        acceptJob = scope.launch {
            val ss = runCatching { ServerSocket(port) }.getOrElse { err ->
                _status.update { it.copy(running = false, lastError = "Không mở được cổng $port: ${err.message}") }
                return@launch
            }
            serverSocket = ss
            while (isActive && _status.value.running) {
                val client = runCatching { ss.accept() }.getOrNull() ?: break
                launch { handleClient(client) }
            }
        }
        return url
    }

    fun stop() {
        acceptJob?.cancel()
        acceptJob = null
        sessionToken = ""
        runCatching { serverSocket?.close() }
        serverSocket = null
        _status.value = MobileLanAsrStatus(running = false, url = "")
    }

    fun release() {
        stop()
        scope.cancel()
    }

    private fun handleClient(socket: Socket) {
        socket.use { s ->
            runCatching {
                s.soTimeout = 25_000
                val input = BufferedInputStream(s.getInputStream())
                val req = readRawHttpRequest(input) ?: return
                val (code, contentType, bytes) = if (req.method == "OPTIONS") {
                    Triple("204 No Content", "text/plain", ByteArray(0))
                } else {
                    val authPath = stripAuthorizedPath(
                        rawPath = req.path,
                        authHeader = req.authHeader,
                        tokenHeader = req.tokenHeader,
                        expectedToken = sessionToken
                    )
                    when {
                        authPath == null -> Triple(
                            "401 Unauthorized",
                            "application/json; charset=utf-8",
                            """{"error":"unauthorized"}""".toByteArray(Charsets.UTF_8)
                        )
                        req.method == "GET" && authPath.startsWith("/health") -> {
                            val ready = asrRouter?.hasAnyOfflineAsrAvailable ?: senseVoice.isModelAvailable
                            val packs = asrRouter?.installedPackIds()?.toList().orEmpty()
                            val obj = JSONObject()
                                .put("ok", true)
                                .put("engine", if (packs.isNotEmpty()) packs.joinToString(",") else "sensevoice-small-int8")
                                .put("ready", ready)
                                .put("vadReady", sileroVad.isModelAvailable)
                                .put("ttsReady", piperTts?.hasAnyInstalledVoice == true)
                                .put("device", Build.MODEL.orEmpty())
                            Triple("200 OK", "application/json; charset=utf-8", obj.toString().toByteArray(Charsets.UTF_8))
                        }
                        req.method == "POST" && authPath.startsWith("/v1/audio/transcriptions") -> {
                            val (st, bodyJson) = handleTranscriptionRequest(req)
                            Triple(st, "application/json; charset=utf-8", bodyJson.toByteArray(Charsets.UTF_8))
                        }
                        req.method == "POST" && (authPath.startsWith("/v1/audio/speech") || authPath.startsWith("/tts")) -> {
                            handleSpeechSynthesisRequest(req)
                        }
                        else -> Triple("404 Not Found", "application/json; charset=utf-8", """{"error":"not_found"}""".toByteArray(Charsets.UTF_8))
                    }
                }
                val headers = buildString {
                    append("HTTP/1.1 $code\r\n")
                    append("Content-Type: $contentType\r\n")
                    append("Access-Control-Allow-Origin: *\r\n")
                    append("Access-Control-Allow-Headers: Content-Type, Authorization, X-Quangln-Token\r\n")
                    append("Content-Length: ${bytes.size}\r\n")
                    append("Connection: close\r\n\r\n")
                }
                val out = s.getOutputStream()
                out.write(headers.toByteArray(Charsets.US_ASCII))
                if (bytes.isNotEmpty()) out.write(bytes)
                out.flush()
            }
        }
    }

    private fun handleTranscriptionRequest(req: RawHttpRequest): Pair<String, String> {
        val anyReady = asrRouter?.hasAnyOfflineAsrAvailable ?: senseVoice.isModelAvailable
        if (!anyReady) {
            return "503 Service Unavailable" to """{"error":"Chưa tải gói AI Offline nào trên điện thoại"}"""
        }
        val boundary = extractBoundary(req.contentType)
        val (wavBytes, langCode) = if (!boundary.isNullOrBlank()) {
            parseMultipartAudio(req.body, boundary)
        } else {
            req.body to "auto"
        }
        if (wavBytes.size < 44) {
            return "400 Bad Request" to """{"error":"Audio WAV rỗng hoặc không hợp lệ"}"""
        }
        val pcm = PcmWavCodec.decodeWav16kMonoToShortArray(wavBytes)
        if (pcm.size < 3_200) {
            return "200 OK" to """{"text":"","segments":[]}"""
        }

        val totalMs = (pcm.size.toLong() * 1000L) / PcmWavCodec.SAMPLE_RATE_16K
        val utterances = if (totalMs > 10_000L) {
            sileroVad.segmentUtterances(pcm)
        } else {
            listOf(VadUtteranceSegment(0L, totalMs, pcm))
        }

        val fullParts = mutableListOf<String>()
        val segArr = JSONArray()
        for (u in utterances) {
            val res = if (asrRouter != null) {
                asrRouter.transcribePcm16(u.pcm, langHint = langCode).getOrNull()
            } else {
                senseVoice.transcribePcm16(u.pcm, langHint = langCode).getOrNull()
            } ?: continue
            if (!res.isValidSpeech || res.text.isBlank()) continue
            fullParts.add(res.text)
            segArr.put(
                JSONObject()
                    .put("start", u.startMs / 1000.0)
                    .put("end", u.endMs / 1000.0)
                    .put("text", res.text)
                    .put("emotion", res.emotionTag)
            )
        }

        _status.update { it.copy(requestsHandled = it.requestsHandled + 1, lastError = null) }
        val payload = JSONObject()
            .put("text", fullParts.joinToString(" "))
            .put("segments", segArr)
        return "200 OK" to payload.toString()
    }

    private fun handleSpeechSynthesisRequest(req: RawHttpRequest): Triple<String, String, ByteArray> {
        val tts = piperTts ?: return Triple(
            "503 Service Unavailable",
            "application/json; charset=utf-8",
            """{"error":"TTS engine chưa sẵn sàng"}""".toByteArray(Charsets.UTF_8)
        )
        if (!tts.hasAnyInstalledVoice) {
            return Triple(
                "503 Service Unavailable",
                "application/json; charset=utf-8",
                """{"error":"Chưa tải gói giọng ONNX trên điện thoại"}""".toByteArray(Charsets.UTF_8)
            )
        }
        val bodyJson = runCatching { JSONObject(String(req.body, Charsets.UTF_8)) }.getOrNull()
            ?: return Triple("400 Bad Request", "application/json; charset=utf-8", """{"error":"JSON không hợp lệ"}""".toByteArray(Charsets.UTF_8))
        val text = bodyJson.optString("text").ifBlank { bodyJson.optString("input") }.trim()
        if (text.isEmpty()) {
            return Triple("400 Bad Request", "application/json; charset=utf-8", """{"error":"Thiếu nội dung text"}""".toByteArray(Charsets.UTF_8))
        }
        val voiceId = bodyJson.optString("voiceId", "auto").ifBlank { "auto" }
        val isMale = bodyJson.optBoolean("isMale", bodyJson.optString("speaker").equals("male", true))
        val emotion = bodyJson.optString("emotionTag", "")
        val genreName = bodyJson.optString("genre", "MODERN_DRAMA")
        val genre = runCatching { SubtitleGenreProfile.valueOf(genreName) }.getOrDefault(SubtitleGenreProfile.MODERN_DRAMA)
        val rate = bodyJson.optDouble("rate", 1.0).toFloat().coerceIn(0.80f, 1.35f)

        val wavBytes = tts.synthesizeWav(
            rawText = text,
            preferredVoiceId = if (isMale) "auto" else voiceId,
            preferredMaleVoiceId = if (isMale) voiceId else "auto",
            wantMale = isMale,
            genre = genre,
            emotionTag = emotion,
            baseSpeechRate = rate
        ) ?: return Triple(
            "500 Internal Server Error",
            "application/json; charset=utf-8",
            """{"error":"Tổng hợp giọng ONNX thất bại"}""".toByteArray(Charsets.UTF_8)
        )
        _status.update { it.copy(requestsHandled = it.requestsHandled + 1, lastError = null) }
        return Triple("200 OK", "audio/wav", wavBytes)
    }

    private fun extractBoundary(contentType: String): String? {
        val idx = contentType.indexOf("boundary=", ignoreCase = true)
        if (idx < 0) return null
        return contentType.substring(idx + 9).substringBefore(';').trim().trim('"').ifBlank { null }
    }

    private fun parseMultipartAudio(body: ByteArray, boundary: String): Pair<ByteArray, String> {
        val sep = "--$boundary".toByteArray(StandardCharsets.ISO_8859_1)
        val headerEndMarker = "\r\n\r\n".toByteArray(StandardCharsets.ISO_8859_1)
        var audioBytes = ByteArray(0)
        var lang = "auto"

        var cursor = indexOfBytes(body, sep, 0)
        while (cursor >= 0) {
            val partStart = cursor + sep.size
            if (partStart + 2 <= body.size && body[partStart] == '-'.code.toByte() && body[partStart + 1] == '-'.code.toByte()) {
                break
            }
            val nextSep = indexOfBytes(body, sep, partStart)
            if (nextSep < 0) break
            val headerStart = if (partStart + 2 <= body.size && body[partStart] == '\r'.code.toByte() && body[partStart + 1] == '\n'.code.toByte()) {
                partStart + 2
            } else {
                partStart
            }
            val headerEnd = indexOfBytes(body, headerEndMarker, headerStart)
            if (headerEnd in headerStart until nextSep) {
                val headersStr = String(body, headerStart, headerEnd - headerStart, StandardCharsets.UTF_8)
                val dataStart = headerEnd + 4
                var dataEnd = nextSep
                if (dataEnd >= dataStart + 2 && body[dataEnd - 2] == '\r'.code.toByte() && body[dataEnd - 1] == '\n'.code.toByte()) {
                    dataEnd -= 2
                }
                when {
                    headersStr.contains("name=\"file\"", ignoreCase = true) -> {
                        audioBytes = body.copyOfRange(dataStart, dataEnd)
                    }
                    headersStr.contains("name=\"language\"", ignoreCase = true) -> {
                        lang = String(body, dataStart, dataEnd - dataStart, StandardCharsets.UTF_8).trim().ifBlank { "auto" }
                    }
                }
            }
            cursor = nextSep
        }
        return audioBytes to lang
    }

    private fun indexOfBytes(haystack: ByteArray, needle: ByteArray, from: Int): Int {
        if (needle.isEmpty() || from > haystack.size - needle.size) return -1
        val first = needle[0]
        var i = from
        val limit = haystack.size - needle.size
        while (i <= limit) {
            if (haystack[i] == first) {
                var ok = true
                for (j in 1 until needle.size) {
                    if (haystack[i + j] != needle[j]) {
                        ok = false
                        break
                    }
                }
                if (ok) return i
            }
            i++
        }
        return -1
    }

    private fun readRawHttpRequest(input: BufferedInputStream): RawHttpRequest? {
        val headerBuf = ByteArrayOutputStream(1024)
        var prev3 = 0
        var prev2 = 0
        var prev1 = 0
        while (headerBuf.size() < 16_384) {
            val b = input.read()
            if (b < 0) return null
            headerBuf.write(b)
            if (prev3 == '\r'.code && prev2 == '\n'.code && prev1 == '\r'.code && b == '\n'.code) {
                break
            }
            prev3 = prev2
            prev2 = prev1
            prev1 = b
        }
        val headerText = headerBuf.toString(StandardCharsets.ISO_8859_1.name())
        val lines = headerText.split("\r\n").filter { it.isNotBlank() }
        val reqLine = lines.firstOrNull()?.split(' ') ?: return null
        if (reqLine.size < 2) return null

        var contentLength = 0
        var contentType = ""
        var authHeader = ""
        var tokenHeader = ""
        for (line in lines.drop(1)) {
            val colon = line.indexOf(':')
            if (colon <= 0) continue
            val k = line.substring(0, colon).trim().lowercase()
            val v = line.substring(colon + 1).trim()
            when (k) {
                "content-length" -> contentLength = v.toIntOrNull()?.coerceIn(0, MAX_BODY_BYTES) ?: 0
                "content-type" -> contentType = v
                "authorization" -> authHeader = v
                "x-quangln-token" -> tokenHeader = v
            }
        }

        val body = ByteArray(contentLength)
        var offset = 0
        while (offset < contentLength) {
            val read = input.read(body, offset, contentLength - offset)
            if (read <= 0) break
            offset += read
        }
        val actualBody = if (offset == contentLength) body else body.copyOf(offset)
        return RawHttpRequest(reqLine[0].uppercase(), reqLine[1], contentType, authHeader, tokenHeader, actualBody)
    }

    private fun findLocalIpv4(): String = runCatching {
        val ifaces = NetworkInterface.getNetworkInterfaces() ?: return "127.0.0.1"
        while (ifaces.hasMoreElements()) {
            val iface = ifaces.nextElement()
            if (!iface.isUp || iface.isLoopback) continue
            val addrs = iface.inetAddresses
            while (addrs.hasMoreElements()) {
                val addr = addrs.nextElement()
                if (addr is Inet4Address && !addr.isLoopbackAddress && addr.isSiteLocalAddress) {
                    return addr.hostAddress ?: continue
                }
            }
        }
        "127.0.0.1"
    }.getOrDefault("127.0.0.1")

    private data class RawHttpRequest(
        val method: String,
        val path: String,
        val contentType: String,
        val authHeader: String,
        val tokenHeader: String,
        val body: ByteArray
    )

    companion object {
        const val DEFAULT_PORT = 8791
        private const val MAX_BODY_BYTES = 12 * 1024 * 1024

        /**
         * Validates the per-session LAN token carried via `/t/<token>/...` path prefix,
         * `Authorization: Bearer <token>`, or `X-Quangln-Token: <token>`. Returns the stripped route path
         * or `null` if unauthorized.
         */
        internal fun stripAuthorizedPath(
            rawPath: String,
            authHeader: String,
            tokenHeader: String,
            expectedToken: String
        ): String? {
            if (expectedToken.isBlank()) return rawPath
            val prefix = "/t/$expectedToken"
            if (rawPath.startsWith("$prefix/")) return rawPath.removePrefix(prefix)
            if (rawPath == prefix) return "/"
            if (authHeader.trim().equals("Bearer $expectedToken", ignoreCase = true)) return rawPath
            if (tokenHeader.trim() == expectedToken) return rawPath
            return null
        }
    }
}
