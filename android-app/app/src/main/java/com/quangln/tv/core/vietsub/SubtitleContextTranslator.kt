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

/**
 * Context-aware 4-tier hybrid subtitle translator:
 *  - Tier 0: Disk phrase cache (LRU 3,000 entries)
 *  - Tier 1A: Fast Emotional Cinema LLM (Groq Llama / Gemini Flash Lite text-only) when user supplies a free key
 *  - Tier 1B: Rolling context-seeded online translation (sentinel-delimited, supports 1-line Live TV)
 *             with Entity Lock, Han-Viet glossary, spoken idioms & emotion harmonization (0 API Key)
 *  - Tier 2: 100% Offline Google ML Kit On-Device Translation fallback (~30 MB/lang, no API key)
 *
 * Pure glossary/entity-lock/polishing logic lives in [SubtitleGlossaryAndPolish].
 */
class SubtitleContextTranslator(
    private val context: Context,
    private val baseTranslator: VodVietnameseTranslator = VodVietnameseTranslator(),
    private val marianTranslator: OnDeviceMarianTranslator? = null
) {
    @Volatile
    var onTranslateMeasured: ((tier: String, latencyMs: Long, fromCache: Boolean) -> Unit)? = null

    private val cacheLock = Any()
    private val phraseCache = object : LinkedHashMap<String, String>(512, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?): Boolean = size > MAX_CACHE_ENTRIES
    }
    private val mlTranslators = mutableMapOf<String, Translator>()
    private var cacheLoaded = false
    private var cacheDirtyWrites = 0

    @Volatile
    private var llmCooldownUntilMs: Long = 0L

    @Volatile
    private var lanCooldownUntilMs: Long = 0L

    @Volatile
    private var edgeCooldownUntilMs: Long = 0L

    @Volatile
    private var cachedEdgeJwt: String = ""

    @Volatile
    private var cachedEdgeJwtExpiryMs: Long = 0L

    @Volatile
    private var glossaryLoaded = false
    private var glossaryBank = SubtitleGlossaryBank()

    private val llmHttp by lazy {
        OkHttpClient.Builder()
            .connectTimeout(2_500, TimeUnit.MILLISECONDS)
            .readTimeout(5_000, TimeUnit.MILLISECONDS)
            .followRedirects(true)
            .build()
    }

    private val cacheFile: File
        get() = File(context.filesDir, "vietsub_phrase_cache.tsv")

    fun detectGenreProfile(movie: SubtitleMovieContext): SubtitleGenreProfile =
        SubtitleGlossaryAndPolish.detectGenreProfile(movie)

    suspend fun translateBatchWithContext(
        lines: List<String>,
        previousContextLines: List<String> = emptyList(),
        movieContext: SubtitleMovieContext = SubtitleMovieContext(),
        allowOfflineFallback: Boolean = true,
        sourceLangHint: String = "auto",
        emotionHints: List<String> = emptyList(),
        speakerGenderHints: List<Boolean?> = emptyList(),
        llmCredentials: SubtitleLlmCredentials = SubtitleLlmCredentials(),
        preferOnDeviceNeuralTranslate: Boolean = false,
        fastSingleTier: Boolean = false
    ): Map<String, String> = withContext(Dispatchers.IO) {
        ensureCacheLoaded()
        ensureGlossaryLoaded()
        val startedNs = System.nanoTime()
        val genre = detectGenreProfile(movieContext)
        val useLan = llmCredentials.hasLanTranslator && System.currentTimeMillis() >= lanCooldownUntilMs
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
                if (useLlm || useLan) phraseCache[llmKey] else (phraseCache[llmKey] ?: phraseCache[stdKey])
            }
            if (!cached.isNullOrBlank()) {
                result[line] = cached
            } else {
                missing.add(line)
                missingEmotions.add(emo)
                missingGenders.add(male)
            }
        }
        if (missing.isEmpty()) {
            onTranslateMeasured?.invoke("Cache", ((System.nanoTime() - startedNs) / 1_000_000L).coerceAtLeast(0L), true)
            return@withContext result
        }

        // Protect Han-Viet / Anime glossary entities before translation.
        val lockedItems = missing.map { applyEntityLock(it, genre) }
        val contextSlice = previousContextLines.map { normalizeInput(it) }.filter { it.isNotEmpty() }.takeLast(3)

        // Tier 1A-LAN: Local PC/NAS Ollama/Qwen cinema translator (0 API key, private LAN).
        val lanTranslated = if (useLan && missing.size in 1..6) {
            tryLanCinemaTranslateBatch(
                lanBaseUrl = llmCredentials.lanTranslateUrl,
                lines = missing,
                emotions = missingEmotions,
                contextLines = contextSlice,
                movieContext = movieContext,
                genre = genre
            )
        } else {
            null
        }
        val afterLanMissing = mutableListOf<Int>()
        for (i in missing.indices) {
            val rawLine = missing[i]
            val candidate = lanTranslated?.getOrNull(i)?.trim()
            if (!candidate.isNullOrBlank()) {
                val emo = missingEmotions[i]
                val polished = cleanCinemaPunctuation(candidate, emo)
                result[rawLine] = polished
                putCache("LLM\t${genre.name}\t${emo.trim().uppercase(Locale.ROOT)}\t$rawLine", polished)
            } else {
                afterLanMissing.add(i)
            }
        }
        if (afterLanMissing.isEmpty()) {
            persistCacheIfDirty()
            onTranslateMeasured?.invoke("LAN Ollama", ((System.nanoTime() - startedNs) / 1_000_000L).coerceAtLeast(0L), false)
            return@withContext result
        }

        // Tier 1A: Fast Emotional Cinema LLM (text-only on top of On-Device ASR).
        val llmTranslated = if (useLlm && afterLanMissing.size in 1..6) {
            tryLlmEmotionalBatch(
                lines = afterLanMissing.map { missing[it] },
                emotions = afterLanMissing.map { missingEmotions[it] },
                genders = afterLanMissing.map { missingGenders[it] },
                contextLines = contextSlice,
                movieContext = movieContext,
                genre = genre,
                credentials = llmCredentials
            )
        } else {
            null
        }

        val afterLlmMissingRaw = mutableListOf<Int>()
        for (pos in afterLanMissing.indices) {
            val origIdx = afterLanMissing[pos]
            val rawLine = missing[origIdx]
            val candidate = llmTranslated?.getOrNull(pos)?.trim()
            if (!candidate.isNullOrBlank()) {
                val emo = missingEmotions[origIdx]
                val polished = cleanCinemaPunctuation(candidate, emo)
                result[rawLine] = polished
                putCache("LLM\t${genre.name}\t${emo.trim().uppercase(Locale.ROOT)}\t$rawLine", polished)
            } else {
                afterLlmMissingRaw.add(origIdx)
            }
        }
        if (afterLlmMissingRaw.isEmpty()) {
            persistCacheIfDirty()
            onTranslateMeasured?.invoke("LLM", ((System.nanoTime() - startedNs) / 1_000_000L).coerceAtLeast(0L), false)
            return@withContext result
        }

        // Optional On-Device Multilingual OPUS-MT priority mode (0 network dependency after download).
        val afterLlmMissing = if (preferOnDeviceNeuralTranslate && marianTranslator?.hasAnyVietnameseRoute == true && afterLlmMissingRaw.isNotEmpty()) {
            val (onnxOut, onnxTier) = marianTranslator.translateBatchToVietnamese(
                lines = afterLlmMissingRaw.map { missing[it] },
                sourceLangHint = sourceLangHint
            )
            val remaining = mutableListOf<Int>()
            for (pos in afterLlmMissingRaw.indices) {
                val origIdx = afterLlmMissingRaw[pos]
                val rawLine = missing[origIdx]
                val tr = onnxOut.getOrNull(pos)?.trim()
                if (!tr.isNullOrBlank()) {
                    val polished = polishWithEmotionAndGenre(
                        text = applyExtendedIdiomPolish(tr, genre),
                        genre = genre,
                        emotionTag = missingEmotions[origIdx],
                        inferredMale = missingGenders[origIdx]
                    )
                    result[rawLine] = polished
                    putCache("${genre.name}\t$rawLine", polished)
                } else {
                    remaining.add(origIdx)
                }
            }
            if (remaining.isEmpty()) {
                persistCacheIfDirty()
                onTranslateMeasured?.invoke(onnxTier.ifBlank { "ONNX NMT" }, ((System.nanoTime() - startedNs) / 1_000_000L).coerceAtLeast(0L), false)
                return@withContext result
            }
            remaining
        } else {
            afterLlmMissingRaw
        }

        // Tier 1B: Context-seeded sentinel batch via free Google GTX (skip double-call for 1-line Live fast mode).
        val subLocked = afterLlmMissing.map { lockedItems[it] }
        val batchTranslated = if (fastSingleTier && afterLlmMissing.size <= 1) {
            null
        } else {
            tryContextSeededBatch(subLocked, contextSlice.takeLast(2))
        }
        val stillMissing = mutableListOf<Int>()

        for (pos in afterLlmMissing.indices) {
            val origIdx = afterLlmMissing[pos]
            val rawLine = missing[origIdx]
            val locked = lockedItems[origIdx]
            val candidate = batchTranslated?.getOrNull(pos)
            if (!candidate.isNullOrBlank() && candidate != locked.maskedText) {
                val restored = polishWithEmotionAndGenre(
                    text = applyExtendedIdiomPolish(restoreEntityLock(candidate, locked.tokens), genre),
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
        var winningTier = if (afterLlmMissing.size != afterLanMissing.size) "LLM" else "Google GTX"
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
                        text = applyExtendedIdiomPolish(restoreEntityLock(tr, locked.tokens), genre),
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

            // Tier 1C: Free Edge/Bing Web Translator (0 API key) — skip in fastSingleTier to avoid stacking network calls.
            val edgeRemaining = mutableListOf<Int>()
            if (!fastSingleTier && offlineQueue.isNotEmpty() && System.currentTimeMillis() >= edgeCooldownUntilMs) {
                val edgeBatch = tryEdgeFreeTranslate(offlineQueue.map { lockedItems[it].maskedText })
                for (pos in offlineQueue.indices) {
                    val idx = offlineQueue[pos]
                    val tr = edgeBatch?.getOrNull(pos)?.trim()
                    if (!tr.isNullOrBlank() && (!tr.equals(lockedItems[idx].maskedText, true) || baseTranslator.hasVietnameseDiacritics(tr))) {
                        winningTier = "Edge 0-Key"
                        val restored = polishWithEmotionAndGenre(
                            text = applyExtendedIdiomPolish(restoreEntityLock(tr, lockedItems[idx].tokens), genre),
                            genre = genre,
                            emotionTag = missingEmotions[idx],
                            inferredMale = missingGenders[idx]
                        )
                        result[missing[idx]] = restored
                        putCache("${genre.name}\t${missing[idx]}", restored)
                    } else {
                        edgeRemaining.add(idx)
                    }
                }
            } else {
                edgeRemaining.addAll(offlineQueue)
            }

            // Tier 1.8: Multilingual On-Device OPUS-MT Neural Translator (skip in fastSingleTier after network fail unless explicitly preferred).
            val mlQueue = if (!fastSingleTier && edgeRemaining.isNotEmpty() && marianTranslator?.hasAnyVietnameseRoute == true) {
                val (onnxOut, onnxTier) = marianTranslator.translateBatchToVietnamese(
                    lines = edgeRemaining.map { missing[it] },
                    sourceLangHint = sourceLangHint
                )
                val fallbackToMlKit = mutableListOf<Int>()
                for (pos in edgeRemaining.indices) {
                    val idx = edgeRemaining[pos]
                    val orig = missing[idx]
                    val tr = onnxOut.getOrNull(pos)?.trim()
                    if (!tr.isNullOrBlank()) {
                        winningTier = onnxTier.ifBlank { "ONNX NMT" }
                        val finalLine = polishWithEmotionAndGenre(
                            text = applyExtendedIdiomPolish(tr, genre),
                            genre = genre,
                            emotionTag = missingEmotions[idx],
                            inferredMale = missingGenders[idx]
                        )
                        result[orig] = finalLine
                        putCache("${genre.name}\t$orig", finalLine)
                    } else {
                        fallbackToMlKit.add(idx)
                    }
                }
                fallbackToMlKit
            } else {
                edgeRemaining
            }

            // Tier 2: 100% Offline Google ML Kit On-Device Translation fallback.
            if (mlQueue.isNotEmpty() && allowOfflineFallback) {
                for (idx in mlQueue) {
                    val orig = missing[idx]
                    val locked = lockedItems[idx]
                    val detected = resolveMlKitLang(orig, sourceLangHint)
                    val mlOut = if (detected != null) {
                        translateWithMlKitOffline(locked.maskedText, detected)
                    } else null
                    val finalLine = if (!mlOut.isNullOrBlank()) {
                        winningTier = "ML Kit Offline"
                        polishWithEmotionAndGenre(
                            text = applyExtendedIdiomPolish(restoreEntityLock(mlOut, locked.tokens), genre),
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
                for (idx in mlQueue) {
                    result[missing[idx]] = missing[idx]
                }
            }
        }

        persistCacheIfDirty()
        onTranslateMeasured?.invoke(winningTier, ((System.nanoTime() - startedNs) / 1_000_000L).coerceAtLeast(0L), false)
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

    private fun emotionHumanLabel(rawTag: String): String =
        SubtitleGlossaryAndPolish.emotionHumanLabel(rawTag)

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
            sb.append("[#C] ").append(contextLines.joinToString(" ")).append('\n')
        }
        items.forEachIndexed { idx, it ->
            sb.append("[#").append(idx).append("] ").append(it.maskedText).append('\n')
        }
        val prompt = sb.toString().trim()
        val translatedMap = runCatching {
            baseTranslator.translateLinesToVietnamese(listOf(prompt), forceLatin = true)
        }.getOrNull() ?: return null
        val joinedOut = translatedMap[normalizeInput(prompt)] ?: translatedMap.values.firstOrNull() ?: return null
        if (joinedOut.isBlank()) return null

        return parseNumberedBatchOutput(joinedOut, items.size)
    }

    private fun tryLanCinemaTranslateBatch(
        lanBaseUrl: String,
        lines: List<String>,
        emotions: List<String>,
        contextLines: List<String>,
        movieContext: SubtitleMovieContext,
        genre: SubtitleGenreProfile
    ): List<String>? {
        val origin = runCatching {
            val u = java.net.URI(lanBaseUrl.trim())
            val scheme = u.scheme ?: return@runCatching ""
            val host = u.host ?: return@runCatching ""
            val portPart = if (u.port > 0 && u.port != 80 && u.port != 443) ":${u.port}" else ""
            "$scheme://$host$portPart"
        }.getOrDefault("")
        if (origin.isBlank()) return null
        val payload = JSONObject()
            .put("lines", JSONArray(lines))
            .put("context", JSONArray(contextLines))
            .put("emotions", JSONArray(emotions))
            .put("genre", genre.name)
            .put("movie", movieContext.title.take(60))
            .toString()
        val req = Request.Builder()
            .url("$origin/v1/translate")
            .header("Content-Type", "application/json")
            .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()
        return runCatching {
            llmHttp.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    lanCooldownUntilMs = System.currentTimeMillis() + 30_000L
                    return@use null
                }
                val arr = JSONObject(resp.body?.string().orEmpty()).optJSONArray("translations")
                    ?: return@use null
                if (arr.length() != lines.size) return@use null
                List(arr.length()) { i -> arr.optString(i).trim() }.takeIf { it.all { s -> s.isNotEmpty() } }
            }
        }.getOrElse {
            lanCooldownUntilMs = System.currentTimeMillis() + 30_000L
            null
        }
    }

    private fun tryEdgeFreeTranslate(texts: List<String>): List<String>? {
        if (texts.isEmpty()) return null
        val now = System.currentTimeMillis()
        val token = if (cachedEdgeJwt.isNotBlank() && now < cachedEdgeJwtExpiryMs) {
            cachedEdgeJwt
        } else {
            val authReq = Request.Builder()
                .url("https://edge.microsoft.com/translate/auth")
                .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Edg/131.0.0.0")
                .build()
            val fetched = runCatching {
                llmHttp.newCall(authReq).execute().use { resp ->
                    if (!resp.isSuccessful) return@use ""
                    resp.body?.string().orEmpty().trim()
                }
            }.getOrDefault("")
            if (fetched.length < 32) {
                edgeCooldownUntilMs = now + 30_000L
                return null
            }
            cachedEdgeJwt = fetched
            cachedEdgeJwtExpiryMs = now + 7 * 60_000L
            fetched
        }

        val bodyArr = JSONArray()
        texts.forEach { bodyArr.put(JSONObject().put("Text", it)) }
        val req = Request.Builder()
            .url("https://api-edge.cognitive.microsofttranslator.com/translate?api-version=3.0&to=vi")
            .header("Authorization", "Bearer $token")
            .header("Content-Type", "application/json")
            .post(bodyArr.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()
        return runCatching {
            llmHttp.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    if (resp.code == 401 || resp.code == 403 || resp.code == 429) {
                        cachedEdgeJwt = ""
                        cachedEdgeJwtExpiryMs = 0L
                        edgeCooldownUntilMs = System.currentTimeMillis() + 30_000L
                    }
                    return@use null
                }
                val arr = JSONArray(resp.body?.string().orEmpty())
                if (arr.length() != texts.size) return@use null
                List(arr.length()) { i ->
                    arr.optJSONObject(i)
                        ?.optJSONArray("translations")
                        ?.optJSONObject(0)
                        ?.optString("text")
                        ?.trim()
                        .orEmpty()
                }
            }
        }.getOrNull()
    }

    private fun ensureGlossaryLoaded() {
        if (glossaryLoaded) return
        synchronized(cacheLock) {
            if (glossaryLoaded) return
            glossaryLoaded = true
            glossaryBank = SubtitleGlossaryAndPolish.loadGlossaryBank(context)
        }
    }

    private fun applyExtendedIdiomPolish(text: String, genre: SubtitleGenreProfile): String =
        SubtitleGlossaryAndPolish.applyExtendedIdiomPolish(text, genre, glossaryBank)

    internal fun resolveMlKitLang(text: String, hint: String): String? =
        resolveMlKitLang(text, hint, baseTranslator)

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

    private fun applyEntityLock(text: String, genre: SubtitleGenreProfile): LockedText =
        SubtitleGlossaryAndPolish.applyEntityLock(text, genre, glossaryBank)

    private fun restoreEntityLock(text: String, tokens: List<Pair<String, String>>): String =
        SubtitleGlossaryAndPolish.restoreEntityLock(text, tokens)

    private fun polishByGenre(text: String, genre: SubtitleGenreProfile): String =
        polishWithEmotionAndGenre(text, genre)

    private fun cleanCinemaPunctuation(text: String, emotionTag: String): String =
        SubtitleGlossaryAndPolish.cleanCinemaPunctuation(text, emotionTag)

    private fun normalizeInput(text: String): String =
        SubtitleGlossaryAndPolish.normalizeInput(text)

    private fun ensureCacheLoaded() {
        if (cacheLoaded) return
        synchronized(cacheLock) {
            if (cacheLoaded) return
            cacheLoaded = true
            runCatching {
                if (cacheFile.exists()) {
                    cacheFile.forEachLine(Charsets.UTF_8) { line ->
                        val parsed = parseCacheLine(line)
                        if (parsed != null) {
                            phraseCache[parsed.first] = parsed.second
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

    companion object {
        private const val MAX_CACHE_ENTRIES = 3_000

        internal fun resolveMlKitLang(
            text: String,
            hint: String,
            baseTranslator: VodVietnameseTranslator = VodVietnameseTranslator()
        ): String = SubtitleGlossaryAndPolish.resolveMlKitLang(text, hint, baseTranslator)

        internal fun lockAsciiPhrases(
            text: String,
            entries: List<Pair<String, String>>,
            existingTokens: MutableList<Pair<String, String>>,
            maxTotalTokens: Int = 10
        ): String = SubtitleGlossaryAndPolish.lockAsciiPhrases(text, entries, existingTokens, maxTotalTokens)

        internal fun parseCacheLine(line: String): Pair<String, String>? =
            SubtitleGlossaryAndPolish.parseCacheLine(line)

        internal fun inferLanguageCodeFromContext(movie: SubtitleMovieContext): String =
            SubtitleGlossaryAndPolish.inferLanguageCodeFromContext(movie)

        internal fun parseNumberedBatchOutput(raw: String, expectedCount: Int): List<String>? =
            SubtitleGlossaryAndPolish.parseNumberedBatchOutput(raw, expectedCount)

        internal fun polishWithEmotionAndGenre(
            text: String,
            genre: SubtitleGenreProfile,
            emotionTag: String = "",
            inferredMale: Boolean? = null
        ): String = SubtitleGlossaryAndPolish.polishWithEmotionAndGenre(text, genre, emotionTag, inferredMale)
    }
}
