package com.quangln.tv.core.player

import android.util.Base64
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
    val vietnameseText: String? = null
)

class LiveAudioAsrClient {

    private val http = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    suspend fun processChunk(
        wavBytes: ByteArray,
        config: LiveTvVietsubConfig,
        previousContext: String
    ): Result<LiveAsrResult> = withContext(Dispatchers.IO) {
        runCatching {
            when (config.resolvedEngine) {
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
                append("Listen to this short TV audio clip. If there is only music, noise, or silence, reply ONLY with NONE. Otherwise reply strictly in 2 lines:\nORIG: <short verbatim transcript>\nVI: <natural concise Vietnamese TV subtitle>")
            } else {
                append("Listen to this short TV audio clip and translate speech into a natural, concise Vietnamese TV subtitle (max 2 short lines, no explanations or quotes). If there is only music, noise, or silence, reply ONLY with NONE.")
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

    private fun callGeminiEndpoint(model: String, apiKey: String, payload: JSONObject): String? {
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey"
        val req = Request.Builder()
            .url(url)
            .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()
        http.newCall(req).execute().use { resp ->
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
