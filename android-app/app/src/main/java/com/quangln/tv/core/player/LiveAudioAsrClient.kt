package com.quangln.tv.core.player

import android.util.Base64
import com.quangln.tv.core.vietsub.AudioVocalFrontend
import com.quangln.tv.core.vietsub.PcmWavCodec
import com.quangln.tv.core.vietsub.StreamingTranscriptStabilizer
import com.quangln.tv.core.vietsub.ZeroApiVietsubRuntime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.TimeUnit

data class LiveAsrResult(
    val originalText: String,
    val vietnameseText: String? = null,
    val detectedLang: String = "",
    val emotionTag: String = "",
    val inferredMale: Boolean? = null,
    val medianF0Hz: Float = 0f,
    val speakerEmbedding: FloatArray? = null
)

data class TimedAsrSegment(
    val startMs: Long,
    val endMs: Long,
    val originalText: String,
    val vietnameseText: String? = null,
    val detectedLang: String = "",
    val emotionTag: String = "",
    val inferredMale: Boolean? = null,
    val medianF0Hz: Float = 0f,
    val speakerEmbedding: FloatArray? = null
)

class LiveAudioAsrClient(
    private val localRuntime: ZeroApiVietsubRuntime? = null
) {
    private val streamStabilizer = StreamingTranscriptStabilizer()
    private val audioEnhancer = AudioVocalFrontend()

    private val http = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val windowHttp by lazy {
        http.newBuilder()
            .readTimeout(38, TimeUnit.SECONDS)
            .build()
    }

    suspend fun transcribeTimedWindow(
        wavBytes: ByteArray,
        windowStartMs: Long,
        windowDurationMs: Long,
        config: LiveTvVietsubConfig,
        previousContext: String,
        needAcousticPitch: Boolean = false,
        needSpeakerEmbedding: Boolean = false
    ): Result<List<TimedAsrSegment>> = withContext(Dispatchers.IO) {
        runCatching {
            when (config.resolvedEngine) {
                LiveAsrEngine.ON_DEVICE_AI -> transcribeTimedOnDeviceWindow(
                    wavBytes = wavBytes,
                    windowStartMs = windowStartMs,
                    config = config,
                    needAcousticPitch = needAcousticPitch,
                    needSpeakerEmbedding = needSpeakerEmbedding
                )
                LiveAsrEngine.GEMINI_AUDIO -> transcribeTimedGeminiWindow(
                    wavBytes, windowStartMs, windowDurationMs, config, previousContext
                )
                LiveAsrEngine.GROQ_WHISPER -> transcribeTimedWhisperWindow(
                    url = "https://api.groq.com/openai/v1/audio/transcriptions",
                    apiKey = config.groqApiKey.trim(),
                    model = "whisper-large-v3-turbo",
                    wavBytes = wavBytes,
                    windowStartMs = windowStartMs,
                    windowDurationMs = windowDurationMs,
                    langCode = config.sourceLangCode,
                    previousContext = previousContext
                )
                LiveAsrEngine.CUSTOM_LAN_WHISPER -> transcribeTimedWhisperWindow(
                    url = normalizeWhisperUrl(config.customWhisperUrl),
                    apiKey = "",
                    model = config.customWhisperModel.trim().ifBlank { "whisper-1" },
                    wavBytes = wavBytes,
                    windowStartMs = windowStartMs,
                    windowDurationMs = windowDurationMs,
                    langCode = config.sourceLangCode,
                    previousContext = previousContext
                )
            }
        }
    }

    suspend fun processChunk(
        wavBytes: ByteArray,
        config: LiveTvVietsubConfig,
        previousContext: String,
        alreadyVocalEnhanced: Boolean = false,
        needAcousticPitch: Boolean = false
    ): Result<LiveAsrResult> = withContext(Dispatchers.IO) {
        runCatching {
            when (config.resolvedEngine) {
                LiveAsrEngine.ON_DEVICE_AI -> transcribeOnDeviceChunk(
                    wavBytes = wavBytes,
                    config = config,
                    alreadyVocalEnhanced = alreadyVocalEnhanced,
                    needAcousticPitch = needAcousticPitch
                )
                LiveAsrEngine.GEMINI_AUDIO -> transcribeWithGemini(wavBytes, config, previousContext)
                LiveAsrEngine.GROQ_WHISPER -> transcribeWithWhisperEndpoint(
                    url = "https://api.groq.com/openai/v1/audio/transcriptions",
                    apiKey = config.groqApiKey.trim(),
                    model = "whisper-large-v3-turbo",
                    wavBytes = wavBytes,
                    langCode = config.sourceLangCode,
                    previousContext = previousContext
                )
                LiveAsrEngine.CUSTOM_LAN_WHISPER -> transcribeWithWhisperEndpoint(
                    url = normalizeWhisperUrl(config.customWhisperUrl),
                    apiKey = "",
                    model = config.customWhisperModel.trim().ifBlank { "whisper-1" },
                    wavBytes = wavBytes,
                    langCode = config.sourceLangCode,
                    previousContext = previousContext
                )
            }
        }
    }

    private fun transcribeTimedOnDeviceWindow(
        wavBytes: ByteArray,
        windowStartMs: Long,
        config: LiveTvVietsubConfig,
        needAcousticPitch: Boolean = false,
        needSpeakerEmbedding: Boolean = false
    ): List<TimedAsrSegment> {
        val rt = localRuntime ?: error("Runtime AI Offline chưa khởi tạo")
        if (!rt.asrRouter.hasAnyOfflineAsrAvailable) {
            error("Chưa tải gói AI Offline nào — mở cài đặt Vietsub để tải")
        }
        val rawPcm = PcmWavCodec.decodeWav16kMonoToShortArray(wavBytes)
        if (rawPcm.size < 3_200) return emptyList()
        val enhanced = audioEnhancer.enhanceMonoPcm16(rawPcm)
        val utterances = rt.sileroVad.segmentUtterances(enhanced)
        if (utterances.isEmpty()) return emptyList()

        val lang = config.sourceLangCode.ifBlank { "auto" }
        val out = mutableListOf<TimedAsrSegment>()
        for (u in utterances) {
            val tr = rt.asrRouter.transcribePcm16(
                pcm16k = u.pcm,
                langHint = lang,
                preferredId = config.preferredOnDeviceAsrId,
                isLiveStreaming = false,
                computeAcousticPitch = needAcousticPitch
            ).getOrNull() ?: continue
            if (!tr.isValidSpeech || tr.text.isBlank()) continue
            val emb = if (needSpeakerEmbedding && u.pcm.size >= 14_400 && rt.speakerDiarization.isAvailable) {
                rt.speakerDiarization.extractEmbedding(u.pcm)
            } else null
            out.add(
                TimedAsrSegment(
                    startMs = windowStartMs + u.startMs,
                    endMs = windowStartMs + u.endMs,
                    originalText = tr.text,
                    vietnameseText = null,
                    detectedLang = tr.detectedLang,
                    emotionTag = tr.emotionTag,
                    inferredMale = tr.acousticHint.inferredMale,
                    medianF0Hz = tr.acousticHint.medianF0Hz,
                    speakerEmbedding = emb
                )
            )
        }
        return out
    }

    private fun transcribeOnDeviceChunk(
        wavBytes: ByteArray,
        config: LiveTvVietsubConfig,
        alreadyVocalEnhanced: Boolean = false,
        needAcousticPitch: Boolean = false
    ): LiveAsrResult {
        val rt = localRuntime ?: error("Runtime AI Offline chưa khởi tạo")
        if (!rt.asrRouter.hasAnyOfflineAsrAvailable) {
            error("Chưa tải gói AI Offline nào — mở cài đặt Vietsub để tải")
        }
        val rawPcm = PcmWavCodec.decodeWav16kMonoToShortArray(wavBytes)
        if (rawPcm.size < 3_200) return LiveAsrResult("")
        val inputPcm = if (alreadyVocalEnhanced) rawPcm else audioEnhancer.enhanceMonoPcm16(rawPcm)
        val lang = config.sourceLangCode.ifBlank { "auto" }
        val tr = rt.asrRouter.transcribePcm16(
            pcm16k = inputPcm,
            langHint = lang,
            preferredId = config.preferredOnDeviceAsrId,
            isLiveStreaming = false,
            computeAcousticPitch = needAcousticPitch
        ).getOrThrow()
        if (!tr.isValidSpeech || tr.text.isBlank()) return LiveAsrResult("")
        val committed = streamStabilizer.deduplicateAndCommit(tr.text)
        return LiveAsrResult(
            originalText = committed,
            vietnameseText = null,
            detectedLang = tr.detectedLang,
            emotionTag = tr.emotionTag,
            inferredMale = tr.acousticHint.inferredMale,
            medianF0Hz = tr.acousticHint.medianF0Hz
        )
    }

    private fun transcribeWithGemini(
        wavBytes: ByteArray,
        config: LiveTvVietsubConfig,
        previousContext: String
    ): LiveAsrResult {
        val apiKey = config.geminiApiKey.trim()
        if (apiKey.isBlank()) error("Chưa nhập Gemini API Key")

        val b64 = Base64.encodeToString(wavBytes, Base64.NO_WRAP)
        val langHint = if (config.resolvedLanguage == LiveSourceLanguage.AUTO) {
            "auto-detect spoken language"
        } else {
            "spoken language is ${config.resolvedLanguage.label} (${config.resolvedLanguage.code})"
        }
        val prompt = buildString {
            append("You are a fast Live TV Vietnamese subtitle engine (")
            append(langHint)
            append("). ")
            if (previousContext.isNotBlank()) {
                append("Previous subtitle for continuity: \"")
                append(previousContext.take(140))
                append("\". ")
            }
            if (config.showOriginalLine) {
                append("Listen to this short TV audio clip. If there is only music, noise, or silence, reply ONLY with NONE. Otherwise reply strictly in 2 lines:\nORIG: <short verbatim transcript>\nVI: <natural, faithful, emotionally harmonious Vietnamese cinema subtitle with appropriate pronouns & idioms>")
            } else {
                append("Listen to this short TV audio clip and translate speech into a natural, faithful, emotionally harmonious Vietnamese cinema subtitle (natural spoken idioms & pronouns, max 2 short lines, no explanations or quotes). If there is only music, noise, or silence, reply ONLY with NONE.")
            }
        }

        val payload = JSONObject().apply {
            put(
                "contents",
                JSONArray().put(
                    JSONObject().put(
                        "parts",
                        JSONArray()
                            .put(JSONObject().put("text", prompt))
                            .put(
                                JSONObject().put(
                                    "inline_data",
                                    JSONObject()
                                        .put("mime_type", "audio/wav")
                                        .put("data", b64)
                                )
                            )
                    )
                )
            )
            put(
                "generationConfig",
                JSONObject()
                    .put("temperature", 0.1)
                    .put("maxOutputTokens", 180)
            )
        }

        val rawText = callGeminiEndpoint("gemini-2.0-flash", apiKey, payload)
            ?: callGeminiEndpoint("gemini-2.5-flash", apiKey, payload)
            ?: error("Gemini không phản hồi")

        val cleaned = rawText.trim()
        if (cleaned.isBlank() || cleaned.equals("NONE", ignoreCase = true)) {
            return LiveAsrResult(originalText = "", vietnameseText = "")
        }

        if (config.showOriginalLine && "VI:" in cleaned) {
            var orig = ""
            var vi = ""
            cleaned.lines().forEach { line ->
                val l = line.trim()
                when {
                    l.startsWith("ORIG:", ignoreCase = true) -> orig = l.substringAfter(":").trim()
                    l.startsWith("VI:", ignoreCase = true) -> vi = l.substringAfter(":").trim()
                }
            }
            val safeVi = vi.ifBlank { cleaned }
            return LiveAsrResult(
                originalText = if (isLikelyHallucination(orig)) "" else orig,
                vietnameseText = if (isLikelyHallucination(safeVi)) "" else safeVi
            )
        }

        val cleanVi = cleaned.removePrefix("VI:").trim()
        return if (isLikelyHallucination(cleanVi)) {
            LiveAsrResult("", "")
        } else {
            LiveAsrResult(originalText = "", vietnameseText = cleanVi)
        }
    }

    private fun transcribeTimedGeminiWindow(
        wavBytes: ByteArray,
        windowStartMs: Long,
        windowDurationMs: Long,
        config: LiveTvVietsubConfig,
        previousContext: String
    ): List<TimedAsrSegment> {
        val apiKey = config.geminiApiKey.trim()
        if (apiKey.isBlank()) error("Chưa nhập Gemini API Key")

        val b64 = Base64.encodeToString(wavBytes, Base64.NO_WRAP)
        val durSec = (windowDurationMs / 1000.0).coerceAtLeast(1.0)
        val langHint = if (config.resolvedLanguage == LiveSourceLanguage.AUTO) {
            "auto-detect spoken language"
        } else {
            "spoken language is ${config.resolvedLanguage.label} (${config.resolvedLanguage.code})"
        }
        val prompt = buildString {
            append("You are an accurate movie Vietnamese subtitle engine (")
            append(langHint)
            append(", clip length ").append(String.format(Locale.US, "%.1f", durSec)).append("s). ")
            if (previousContext.isNotBlank()) {
                append("Previous subtitle for continuity: \"").append(previousContext.take(160)).append("\". ")
            }
            append("Transcribe speech and translate directly into natural, concise Vietnamese movie subtitles with relative timestamps in seconds. ")
            append("Output STRICTLY one cue per line in this exact format:\n[startSec-endSec] Vietnamese subtitle line\n")
            append("Example: [1.2-3.8] Chúng ta đi thôi.\n")
            append("If there is only music, noise, or silence, reply ONLY with NONE.")
        }

        val payload = JSONObject().apply {
            put(
                "contents",
                JSONArray().put(
                    JSONObject().put(
                        "parts",
                        JSONArray()
                            .put(JSONObject().put("text", prompt))
                            .put(
                                JSONObject().put(
                                    "inline_data",
                                    JSONObject()
                                        .put("mime_type", "audio/wav")
                                        .put("data", b64)
                                )
                            )
                    )
                )
            )
            put(
                "generationConfig",
                JSONObject()
                    .put("temperature", 0.1)
                    .put("maxOutputTokens", 900)
            )
        }

        val rawText = callGeminiEndpoint("gemini-2.0-flash", apiKey, payload, windowHttp)
            ?: callGeminiEndpoint("gemini-2.5-flash", apiKey, payload, windowHttp)
            ?: error("Gemini không phản hồi")

        val trimmed = rawText.trim()
        if (trimmed.isBlank() || trimmed.equals("NONE", ignoreCase = true)) return emptyList()

        val maxEndMs = windowStartMs + windowDurationMs + 1_500L
        val parsed = buildList {
            trimmed.lines().forEach { line ->
                val cleanLine = line.trim()
                val m = GEMINI_TIMED_LINE_REGEX.matchEntire(cleanLine) ?: return@forEach
                val sSec = m.groupValues[1].toDoubleOrNull() ?: return@forEach
                val eSec = m.groupValues[2].toDoubleOrNull() ?: (sSec + 2.5)
                val text = m.groupValues[3].trim()
                if (text.isBlank() || isLikelyHallucination(text)) return@forEach
                val startMs = (windowStartMs + (sSec * 1000.0).toLong()).coerceIn(windowStartMs, maxEndMs - 300L)
                val endMs = (windowStartMs + (eSec * 1000.0).toLong()).coerceIn(startMs + 600L, maxEndMs)
                add(TimedAsrSegment(startMs = startMs, endMs = endMs, originalText = text, vietnameseText = text))
            }
        }
        return parsed
    }

    private fun transcribeTimedWhisperWindow(
        url: String,
        apiKey: String,
        model: String,
        wavBytes: ByteArray,
        windowStartMs: Long,
        windowDurationMs: Long,
        langCode: String,
        previousContext: String
    ): List<TimedAsrSegment> {
        if (url.isBlank()) error("Chưa nhập URL Server Whisper")
        if (url.contains("api.groq.com") && apiKey.isBlank()) error("Chưa nhập Groq API Key")

        val bodyBuilder = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart(
                "file",
                "window.wav",
                wavBytes.toRequestBody("audio/wav".toMediaType())
            )
            .addFormDataPart("model", model)
            .addFormDataPart("response_format", "verbose_json")
            .addFormDataPart("timestamp_granularities[]", "segment")

        val cleanLang = langCode.trim().lowercase(Locale.US)
        if (cleanLang.isNotBlank() && cleanLang != "auto") {
            bodyBuilder.addFormDataPart("language", cleanLang)
        }
        if (previousContext.isNotBlank()) {
            bodyBuilder.addFormDataPart("prompt", previousContext.takeLast(180))
        }

        val reqBuilder = Request.Builder()
            .url(url)
            .post(bodyBuilder.build())
        if (apiKey.isNotBlank()) {
            reqBuilder.header("Authorization", "Bearer $apiKey")
        }

        windowHttp.newCall(reqBuilder.build()).execute().use { resp ->
            val respBody = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                val errMsg = runCatching {
                    JSONObject(respBody).optJSONObject("error")?.optString("message").orEmpty()
                }.getOrDefault("")
                error("Whisper HTTP ${resp.code}: ${errMsg.ifBlank { respBody.take(90) }}")
            }
            val root = runCatching { JSONObject(respBody) }.getOrNull() ?: return emptyList()
            val segArr = root.optJSONArray("segments")
            val maxEndMs = windowStartMs + windowDurationMs + 1_500L
            if (segArr != null && segArr.length() > 0) {
                return buildList {
                    for (i in 0 until segArr.length()) {
                        val s = segArr.optJSONObject(i) ?: continue
                        val text = s.optString("text").trim()
                        if (text.isBlank() || isLikelyHallucination(text)) continue
                        val startSec = s.optDouble("start", 0.0).coerceAtLeast(0.0)
                        val endSec = s.optDouble("end", startSec + 2.5).coerceAtLeast(startSec + 0.5)
                        val startMs = (windowStartMs + (startSec * 1000.0).toLong()).coerceIn(windowStartMs, maxEndMs - 300L)
                        val endMs = (windowStartMs + (endSec * 1000.0).toLong()).coerceIn(startMs + 600L, maxEndMs)
                        val directVi = s.optString("vi").trim().ifBlank { null }
                        add(TimedAsrSegment(startMs = startMs, endMs = endMs, originalText = text, vietnameseText = directVi))
                    }
                }
            }
            val plainText = root.optString("text").trim()
            if (plainText.isBlank() || isLikelyHallucination(plainText)) return emptyList()
            return listOf(
                TimedAsrSegment(
                    startMs = windowStartMs,
                    endMs = windowStartMs + windowDurationMs.coerceAtLeast(2_500L),
                    originalText = plainText,
                    vietnameseText = root.optString("vi").trim().ifBlank { null }
                )
            )
        }
    }

    private fun callGeminiEndpoint(
        model: String,
        apiKey: String,
        payload: JSONObject,
        clientToUse: OkHttpClient = http
    ): String? {
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey"
        val req = Request.Builder()
            .url(url)
            .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()
        clientToUse.newCall(req).execute().use { resp ->
            val bodyStr = resp.body?.string().orEmpty()
            if (resp.code == 404 && model == "gemini-2.0-flash") return null
            if (!resp.isSuccessful) {
                val msg = runCatching {
                    JSONObject(bodyStr).optJSONObject("error")?.optString("message").orEmpty()
                }.getOrDefault("")
                error("Gemini HTTP ${resp.code}: ${msg.ifBlank { "Lỗi API" }}")
            }
            val root = JSONObject(bodyStr)
            val candidates = root.optJSONArray("candidates") ?: return ""
            val parts = candidates.optJSONObject(0)
                ?.optJSONObject("content")
                ?.optJSONArray("parts") ?: return ""
            return buildString {
                for (i in 0 until parts.length()) {
                    val t = parts.optJSONObject(i)?.optString("text").orEmpty()
                    if (t.isNotBlank()) append(t)
                }
            }
        }
    }

    private fun transcribeWithWhisperEndpoint(
        url: String,
        apiKey: String,
        model: String,
        wavBytes: ByteArray,
        langCode: String,
        previousContext: String
    ): LiveAsrResult {
        if (url.isBlank()) error("Chưa nhập URL Server Whisper")
        if (url.contains("api.groq.com") && apiKey.isBlank()) error("Chưa nhập Groq API Key")

        val bodyBuilder = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart(
                "file",
                "chunk.wav",
                wavBytes.toRequestBody("audio/wav".toMediaType())
            )
            .addFormDataPart("model", model)
            .addFormDataPart("response_format", "json")

        val cleanLang = langCode.trim().lowercase(Locale.US)
        if (cleanLang.isNotBlank() && cleanLang != "auto") {
            bodyBuilder.addFormDataPart("language", cleanLang)
        }
        if (previousContext.isNotBlank()) {
            bodyBuilder.addFormDataPart("prompt", previousContext.takeLast(120))
        }

        val reqBuilder = Request.Builder()
            .url(url)
            .post(bodyBuilder.build())
        if (apiKey.isNotBlank()) {
            reqBuilder.header("Authorization", "Bearer $apiKey")
        }

        http.newCall(reqBuilder.build()).execute().use { resp ->
            val respBody = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                val errMsg = runCatching {
                    JSONObject(respBody).optJSONObject("error")?.optString("message").orEmpty()
                }.getOrDefault("")
                error("Whisper HTTP ${resp.code}: ${errMsg.ifBlank { respBody.take(90) }}")
            }
            val root = runCatching { JSONObject(respBody) }.getOrNull()
            val text = (root?.optString("text") ?: respBody).trim()
            if (text.isBlank() || isLikelyHallucination(text)) {
                return LiveAsrResult("", "")
            }
            val directVi = root?.optString("vi")?.trim().orEmpty().ifBlank { null }
            return LiveAsrResult(originalText = text, vietnameseText = directVi)
        }
    }

    private fun normalizeWhisperUrl(raw: String): String {
        val clean = raw.trim().trimEnd('/')
        if (!clean.startsWith("http://", ignoreCase = true) && !clean.startsWith("https://", ignoreCase = true)) {
            return ""
        }
        val lower = clean.lowercase(Locale.US)
        return when {
            lower.endsWith("/transcriptions") || lower.endsWith("/translations") -> clean
            else -> "$clean/v1/audio/transcriptions"
        }
    }

    private fun isLikelyHallucination(text: String): Boolean {
        val clean = text.trim()
        if (clean.length <= 1) return true
        if (clean.all { !it.isLetterOrDigit() }) return true
        val lower = clean.lowercase(Locale.US)
        return HALLUCINATION_PHRASES.any { lower == it || lower.startsWith("$it.") || lower.startsWith("$it!") }
    }

    companion object {
        private val GEMINI_TIMED_LINE_REGEX = Regex("^\\[(\\d+(?:\\.\\d+)?)\\s*-\\s*(\\d+(?:\\.\\d+)?)\\]\\s*(.+)$")
        private val HALLUCINATION_PHRASES = listOf(
            "thank you",
            "thank you for watching",
            "thanks for watching",
            "please subscribe",
            "subtitles by",
            "amara.org",
            "you",
            "mbc 뉴스",
            "ご視聴ありがとうございました",
            "チャンネル登録",
            "字幕提供"
        )
    }
}
