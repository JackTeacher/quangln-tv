package com.quangln.tv.core.vietsub

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import android.os.SystemClock
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.LongBuffer
import java.util.Locale
import kotlin.math.tanh

data class PiperEmotionScales(
    val noiseScale: Float,
    val lengthScale: Float,
    val noiseW: Float
)

data class PiperAudioResult(
    val pcm16: ShortArray,
    val sampleRate: Int,
    val speakerName: String,
    val voiceId: String
)

private class LoadedPiperSession(
    val packId: String,
    val session: OrtSession,
    val env: OrtEnvironment,
    val sampleRate: Int,
    val hasSidInput: Boolean,
    val phonemeIdMap: Map<String, Int>,
    var lastUsedMs: Long
)

/**
 * On-device Vietnamese Piper/VITS ONNX TTS engine reusing the app's existing onnxruntime-android
 * dependency (+0 MB APK native bloat) with precomputed espeak-ng IPA lexicon (~50 KB compressed),
 * Context-Emotion Director (direct neural VITS scales tensor), Smart Multi-Speaker Casting,
 * micro-pauses, soft-clipping limiter, and an LRU 12-clip PCM prefetch cache.
 */
class VietnamesePiperTtsEngine(
    private val context: Context,
    private val voiceManager: DubbingVoiceManager
) {
    private val sessionLock = Any()
    private val inferLock = Any()
    private val cacheLock = Any()

    private val loadedSessions = LinkedHashMap<String, LoadedPiperSession>(4, 0.75f, true)
    private val pcmCache = object : LinkedHashMap<String, PiperAudioResult>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, PiperAudioResult>?): Boolean =
            size > MAX_PCM_CACHE_ENTRIES
    }

    private val phonemizer: VietnameseEspeakPhonemizer by lazy {
        VietnameseEspeakPhonemizer.fromAssets(context)
    }

    val hasAnyInstalledVoice: Boolean
        get() = voiceManager.state.value.hasAnyVoiceInstalled

    fun prefetchPcm(
        rawText: String,
        preferredVoiceId: String = "auto",
        preferredMaleVoiceId: String = "auto",
        wantMale: Boolean = false,
        genre: SubtitleGenreProfile = SubtitleGenreProfile.MODERN_DRAMA,
        emotionTag: String = "",
        baseSpeechRate: Float = 1.0f,
        slotDurationMs: Long = 0L,
        prosodyEnabled: Boolean = true,
        autoDirectorEnabled: Boolean = true,
        forcedVoiceId: String? = null
    ) {
        if (!hasAnyInstalledVoice) return
        synthesizePcm(
            rawText = rawText,
            preferredVoiceId = preferredVoiceId,
            preferredMaleVoiceId = preferredMaleVoiceId,
            wantMale = wantMale,
            genre = genre,
            emotionTag = emotionTag,
            baseSpeechRate = baseSpeechRate,
            slotDurationMs = slotDurationMs,
            prosodyEnabled = prosodyEnabled,
            autoDirectorEnabled = autoDirectorEnabled,
            forcedVoiceId = forcedVoiceId
        )
    }

    fun synthesizeWav(
        rawText: String,
        preferredVoiceId: String = "auto",
        preferredMaleVoiceId: String = "auto",
        wantMale: Boolean = false,
        genre: SubtitleGenreProfile = SubtitleGenreProfile.MODERN_DRAMA,
        emotionTag: String = "",
        baseSpeechRate: Float = 1.0f,
        slotDurationMs: Long = 0L,
        prosodyEnabled: Boolean = true,
        autoDirectorEnabled: Boolean = true
    ): ByteArray? {
        val result = synthesizePcm(
            rawText = rawText,
            preferredVoiceId = preferredVoiceId,
            preferredMaleVoiceId = preferredMaleVoiceId,
            wantMale = wantMale,
            genre = genre,
            emotionTag = emotionTag,
            baseSpeechRate = baseSpeechRate,
            slotDurationMs = slotDurationMs,
            prosodyEnabled = prosodyEnabled,
            autoDirectorEnabled = autoDirectorEnabled
        ) ?: return null
        return encodePcm16ToWav(result.pcm16, result.sampleRate)
    }

    fun synthesizePcm(
        rawText: String,
        preferredVoiceId: String = "auto",
        preferredMaleVoiceId: String = "auto",
        wantMale: Boolean = false,
        genre: SubtitleGenreProfile = SubtitleGenreProfile.MODERN_DRAMA,
        emotionTag: String = "",
        baseSpeechRate: Float = 1.0f,
        slotDurationMs: Long = 0L,
        prosodyEnabled: Boolean = true,
        autoDirectorEnabled: Boolean = true,
        forcedVoiceId: String? = null
    ): PiperAudioResult? {
        val installedIds = voiceManager.state.value.installedPackIds
        if (installedIds.isEmpty()) return null

        val normalized = VietnameseTextNormalizer.normalizeForSpeech(rawText)
        if (normalized.isBlank()) return null

        val overrideId = forcedVoiceId?.trim()?.takeIf { it.isNotEmpty() }
        val speaker = resolveSpeaker(
            preferredVoiceId = overrideId ?: preferredVoiceId,
            preferredMaleVoiceId = overrideId ?: preferredMaleVoiceId,
            wantMale = wantMale,
            genre = genre,
            autoDirectorEnabled = autoDirectorEnabled,
            installedPackIds = installedIds
        ) ?: return null

        val scales = computeEmotionScales(
            cleanedText = normalized,
            emotionTag = emotionTag,
            genre = genre,
            baseSpeechRate = baseSpeechRate,
            slotDurationMs = slotDurationMs,
            prosodyEnabled = prosodyEnabled
        )

        val cacheKey = "${speaker.voiceId}|${"%.2f".format(scales.noiseScale)}|${"%.2f".format(scales.lengthScale)}|${slotDurationMs / 200L}|$normalized"
        synchronized(cacheLock) {
            pcmCache[cacheKey]?.let { return it }
        }

        val loaded = ensureSessionLoaded(speaker.packId) ?: return null
        val clauses = phonemizer.splitIntoClauses(normalized)
        if (clauses.isEmpty()) return null

        val mergedSamples = ArrayList<Short>(loaded.sampleRate * 3)
        synchronized(inferLock) {
            for ((idx, clause) in clauses.withIndex()) {
                val ipa = phonemizer.textToClauseIpa(clause.text)
                if (ipa.isBlank()) continue
                val ids = phonemizer.toPiperPhonemeIds(ipa, loaded.phonemeIdMap)
                if (ids.size < 3) continue
                val clausePcm = runClauseInference(loaded, ids, speaker.speakerId, scales) ?: continue
                for (s in clausePcm) {
                    mergedSamples.add(s)
                }
                if (idx < clauses.lastIndex && clause.pauseAfterMs > 0) {
                    val silenceCount = (loaded.sampleRate * clause.pauseAfterMs) / 1000
                    repeat(silenceCount) { mergedSamples.add(0) }
                }
            }
        }
        if (mergedSamples.isEmpty()) return null

        val rawOutPcm = ShortArray(mergedSamples.size) { mergedSamples[it] }
        val fittedPcm = AudioTimeStretcher.fitPcmToSlot(rawOutPcm, loaded.sampleRate, slotDurationMs)
        val result = PiperAudioResult(
            pcm16 = fittedPcm,
            sampleRate = loaded.sampleRate,
            speakerName = speaker.name,
            voiceId = speaker.voiceId
        )
        synchronized(cacheLock) {
            pcmCache[cacheKey] = result
        }
        return result
    }

    fun unloadIfIdle(idleMs: Long = 75_000L) {
        val now = SystemClock.elapsedRealtime()
        synchronized(sessionLock) {
            val it = loadedSessions.entries.iterator()
            while (it.hasNext()) {
                val entry = it.next()
                if (now - entry.value.lastUsedMs >= idleMs) {
                    runCatching { entry.value.session.close() }
                    it.remove()
                }
            }
        }
    }

    fun evictPack(packId: String) {
        synchronized(sessionLock) {
            loadedSessions.remove(packId)?.let { runCatching { it.session.close() } }
        }
        synchronized(cacheLock) {
            pcmCache.entries.removeAll { it.value.voiceId.startsWith(packId.substringBefore('_')) }
        }
    }

    fun release() {
        synchronized(sessionLock) {
            loadedSessions.values.forEach { runCatching { it.session.close() } }
            loadedSessions.clear()
        }
        synchronized(cacheLock) {
            pcmCache.clear()
        }
    }

    private fun ensureSessionLoaded(packId: String): LoadedPiperSession? {
        val now = SystemClock.elapsedRealtime()
        synchronized(sessionLock) {
            loadedSessions[packId]?.let {
                it.lastUsedMs = now
                return it
            }
            if (!voiceManager.isPackInstalled(packId)) return null

            val maxSessions = if (voiceManager.isLowRamDevice) 1 else 2
            while (loadedSessions.size >= maxSessions) {
                val oldestKey = loadedSessions.keys.firstOrNull() ?: break
                loadedSessions.remove(oldestKey)?.let { runCatching { it.session.close() } }
            }

            return runCatching {
                val cfgJson = JSONObject(voiceManager.configFile(packId).readText(Charsets.UTF_8))
                val sampleRate = cfgJson.optJSONObject("audio")?.optInt("sample_rate", 22_050) ?: 22_050
                val pmapObj = cfgJson.optJSONObject("phoneme_id_map") ?: error("Thiếu phoneme_id_map")
                val idMap = HashMap<String, Int>(pmapObj.length() + 8)
                val keys = pmapObj.keys()
                while (keys.hasNext()) {
                    val sym = keys.next()
                    val arr = pmapObj.optJSONArray(sym)
                    if (arr != null && arr.length() > 0) {
                        idMap[sym] = arr.optInt(0)
                    }
                }

                val ortEnv = OrtEnvironment.getEnvironment()
                val threads = if (voiceManager.isLowRamDevice) 2 else (Runtime.getRuntime().availableProcessors() / 2).coerceIn(2, 4)
                val opts = OrtSession.SessionOptions().apply {
                    setIntraOpNumThreads(threads)
                    setInterOpNumThreads(1)
                    setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
                }
                val session = ortEnv.createSession(voiceManager.onnxFile(packId).absolutePath, opts)
                val hasSid = "sid" in session.inputNames
                val loaded = LoadedPiperSession(
                    packId = packId,
                    session = session,
                    env = ortEnv,
                    sampleRate = sampleRate,
                    hasSidInput = hasSid,
                    phonemeIdMap = idMap,
                    lastUsedMs = now
                )
                loadedSessions[packId] = loaded
                loaded
            }.getOrNull()
        }
    }

    private fun runClauseInference(
        loaded: LoadedPiperSession,
        phonemeIds: LongArray,
        speakerId: Int,
        scales: PiperEmotionScales
    ): ShortArray? = runCatching {
        val lenArr = longArrayOf(phonemeIds.size.toLong())
        val scalesArr = floatArrayOf(scales.noiseScale, scales.lengthScale, scales.noiseW)
        val inputShape = longArrayOf(1L, phonemeIds.size.toLong())
        val lenShape = longArrayOf(1L)
        val scalesShape = longArrayOf(3L)

        OnnxTensor.createTensor(loaded.env, LongBuffer.wrap(phonemeIds), inputShape).use { inTensor ->
            OnnxTensor.createTensor(loaded.env, LongBuffer.wrap(lenArr), lenShape).use { lenTensor ->
                OnnxTensor.createTensor(loaded.env, FloatBuffer.wrap(scalesArr), scalesShape).use { scaleTensor ->
                    val sidTensor = if (loaded.hasSidInput) {
                        OnnxTensor.createTensor(loaded.env, LongBuffer.wrap(longArrayOf(speakerId.toLong())), longArrayOf(1L))
                    } else null
                    try {
                        val feed = HashMap<String, OnnxTensor>(4)
                        feed["input"] = inTensor
                        feed["input_lengths"] = lenTensor
                        feed["scales"] = scaleTensor
                        if (sidTensor != null) feed["sid"] = sidTensor

                        loaded.session.run(feed).use { res ->
                            val outTensor = res[0] as? OnnxTensor ?: return@use null
                            val fb = outTensor.floatBuffer
                            val count = fb.remaining()
                            val pcm = ShortArray(count)
                            for (i in 0 until count) {
                                // Gentle warmth headroom + soft-clipping limiter to avoid harshness on angry lines
                                val x = fb.get(i) * 1.04f
                                val limited = tanh(x.toDouble()).toFloat()
                                pcm[i] = (limited * 31_000f).toInt()
                                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                                    .toShort()
                            }
                            pcm
                        }
                    } finally {
                        sidTensor?.close()
                    }
                }
            }
        }
    }.getOrNull()

    companion object {
        private const val MAX_PCM_CACHE_ENTRIES = 12
        private val COMEDY_CUES = Regex("(?i)(?<!\\p{L})(ối giời|há há|buồn cười|hậu đậu|đùa|trúng giải|ăn mừng|trời đất)(?!\\p{L})")
        private val URGENT_CUES = Regex("(?i)(?<!\\p{L})(chạy mau|dừng lại|cẩn thận|nhanh lên|nguy hiểm|cứu|khẩn cấp|bao vây)(?!\\p{L})")

        /**
         * Context-Emotion Director: computes real VITS neural prosody scales
         * [noise_scale, length_scale, noise_w] from emotionTag, genre, punctuation, and slot duration.
         */
        internal fun computeEmotionScales(
            cleanedText: String,
            emotionTag: String = "",
            genre: SubtitleGenreProfile = SubtitleGenreProfile.MODERN_DRAMA,
            baseSpeechRate: Float = 1.0f,
            slotDurationMs: Long = 0L,
            prosodyEnabled: Boolean = true
        ): PiperEmotionScales {
            var ns = 0.667f
            var ls = 1.00f / baseSpeechRate.coerceIn(0.80f, 1.35f)
            var nw = 0.80f

            if (prosodyEnabled) {
                // Genre baseline
                when (genre) {
                    SubtitleGenreProfile.ANCIENT_WUXIA -> {
                        ns = 0.62f; ls *= 1.08f; nw = 0.72f
                    }
                    SubtitleGenreProfile.ANIME_SCHOOL -> {
                        ns = 0.84f; ls *= 0.92f; nw = 0.92f
                    }
                    SubtitleGenreProfile.ACTION_CRIME -> {
                        ns = 0.76f; ls *= 0.90f; nw = 0.88f
                    }
                    SubtitleGenreProfile.DOCUMENTARY -> {
                        ns = 0.65f; ls *= 1.00f; nw = 0.77f
                    }
                    SubtitleGenreProfile.MODERN_DRAMA -> {
                        ns = 0.70f; ls *= 1.00f; nw = 0.82f
                    }
                }

                // Dynamic emotion override from SenseVoice audio tag + text cues
                val emo = emotionTag.uppercase(Locale.ROOT)
                when {
                    "ANGRY" in emo -> {
                        ns = 0.85f; ls *= 0.88f; nw = 0.95f
                    }
                    "SAD" in emo || "FEAR" in emo -> {
                        ns = 0.55f; ls *= 1.12f; nw = 0.65f
                    }
                    "HAPPY" in emo || "SURPRISED" in emo -> {
                        ns = 0.86f; ls *= 0.93f; nw = 0.93f
                    }
                    COMEDY_CUES.containsMatchIn(cleanedText) -> {
                        ns = 0.90f; ls *= 0.91f; nw = 0.95f
                    }
                    URGENT_CUES.containsMatchIn(cleanedText) -> {
                        ns = 0.80f; ls *= 0.86f; nw = 0.92f
                    }
                    cleanedText.contains('!') -> {
                        ns = (ns + 0.10f).coerceAtMost(0.92f)
                        ls *= 0.93f
                        nw = (nw + 0.08f).coerceAtMost(0.96f)
                    }
                    cleanedText.contains('…') || cleanedText.contains("...") -> {
                        ns = (ns - 0.08f).coerceAtLeast(0.52f)
                        ls *= 1.08f
                        nw = (nw - 0.10f).coerceAtLeast(0.62f)
                    }
                }
            }

            // Auto-Fit length_scale so dubbing matches the subtitle slot without harsh cutoff
            val words = cleanedText.split(' ').count { it.isNotBlank() }.coerceAtLeast(1)
            val estMs = (words / 3.2f) * 1000f * ls
            if (slotDurationMs in 900L..12_000L && estMs > slotDurationMs * 0.94f) {
                val ratio = (slotDurationMs * 0.94f) / estMs
                ls *= ratio.coerceIn(0.76f, 1.0f)
            }

            return PiperEmotionScales(
                noiseScale = ns.coerceIn(0.48f, 0.96f),
                lengthScale = ls.coerceIn(0.80f, 1.22f),
                noiseW = nw.coerceIn(0.60f, 0.98f)
            )
        }

        /**
         * Smart Multi-Speaker Casting: selects the best installed voice matching gender & movie genre,
         * honoring explicit user overrides when present and installed.
         */
        fun resolveSpeaker(
            preferredVoiceId: String,
            preferredMaleVoiceId: String,
            wantMale: Boolean,
            genre: SubtitleGenreProfile,
            autoDirectorEnabled: Boolean,
            installedPackIds: Set<String>
        ): DubbingSpeakerOption? {
            if (installedPackIds.isEmpty()) return null
            val targetId = if (wantMale) preferredMaleVoiceId else preferredVoiceId
            if (targetId != "auto" && targetId.isNotBlank()) {
                DubbingVoiceCatalog.findSpeaker(targetId)?.let { sp ->
                    if (sp.packId in installedPackIds) return sp
                }
            }

            val available = DubbingVoiceCatalog.allSpeakers().filter { it.packId in installedPackIds }
            if (available.isEmpty()) return null

            if (autoDirectorEnabled) {
                val priority = when (genre) {
                    SubtitleGenreProfile.ANCIENT_WUXIA ->
                        if (wantMale) listOf("vn_tramvang", "nghi_deepman", "cake_quanghuy", "vn_diemdam")
                        else listOf("vn_altotram", "nghi_calmwoman", "cake_yennhi", "cake_ngoclan")
                    SubtitleGenreProfile.ACTION_CRIME ->
                        if (wantMale) listOf("nghi_deepman", "nghi_manhdung", "cake_quanghuy", "vn_diemdam")
                        else listOf("vn_altotram", "nghi_ngochuyen", "cake_ngoclan")
                    SubtitleGenreProfile.ANIME_SCHOOL ->
                        if (wantMale) listOf("nghi_minhkhang", "nghi_lacphi", "cake_quanghuy")
                        else listOf("nghi_maiphuong", "nghi_yan", "cake_minhanh", "cake_ngoclan")
                    SubtitleGenreProfile.DOCUMENTARY ->
                        if (wantMale) listOf("vn_diemdam", "nghi_minhquang", "cake_quanghuy")
                        else listOf("nghi_banmai", "cake_thuha", "nghi_ngochuyen")
                    SubtitleGenreProfile.MODERN_DRAMA ->
                        if (wantMale) listOf("cake_quanghuy", "vn_diemdam", "nghi_minhquang", "nghi_deepman", "nghi_minhkhang")
                        else listOf("cake_ngoclan", "nghi_ngochuyen", "nghi_calmwoman", "cake_yennhi", "vn_altotram")
                }
                for (id in priority) {
                    available.firstOrNull { it.voiceId == id }?.let { return it }
                }
            }

            return available.firstOrNull { it.isMale == wantMale } ?: available.first()
        }

        fun encodePcm16ToWav(pcm: ShortArray, sampleRate: Int): ByteArray {
            val dataSize = pcm.size * 2
            val out = ByteArrayOutputStream(44 + dataSize)
            val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
            header.put("RIFF".toByteArray(Charsets.US_ASCII))
            header.putInt(36 + dataSize)
            header.put("WAVE".toByteArray(Charsets.US_ASCII))
            header.put("fmt ".toByteArray(Charsets.US_ASCII))
            header.putInt(16)
            header.putShort(1)
            header.putShort(1)
            header.putInt(sampleRate)
            header.putInt(sampleRate * 2)
            header.putShort(2)
            header.putShort(16)
            header.put("data".toByteArray(Charsets.US_ASCII))
            header.putInt(dataSize)
            out.write(header.array())
            val body = ByteBuffer.allocate(dataSize).order(ByteOrder.LITTLE_ENDIAN)
            for (s in pcm) body.putShort(s)
            out.write(body.array())
            return out.toByteArray()
        }
    }
}
