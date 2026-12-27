package com.quangln.tv.core.vietsub

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.os.SystemClock
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sqrt

data class SpeakerCluster(
    val id: Int,
    val centroid: FloatArray,
    val sampleCount: Int,
    val inferredMale: Boolean?,
    val medianF0Hz: Float,
    val lastSeenMs: Long,
    val assignedVoiceId: String?
)

data class SpeakerAssignment(
    val clusterId: Int?,
    val voiceId: String?,
    val label: String
)

/**
 * Pure-Kotlin online speaker clustering & distinct voice casting (max 5 characters/episode).
 * Uses cosine similarity over L2-normalized 192-dim CAM++ embeddings with gender guard and
 * temporal hysteresis, preferring voices within already-installed multi-speaker packs.
 */
class OnlineSpeakerCaster(
    private val maxClusters: Int = 5
) {
    private val lock = Any()
    private val clusters = mutableListOf<SpeakerCluster>()
    private var lastClusterId: Int? = null
    private var lastTimestampMs: Long = -1L

    fun reset() {
        synchronized(lock) {
            clusters.clear()
            lastClusterId = null
            lastTimestampMs = -1L
        }
    }

    fun clusterCount(): Int = synchronized(lock) { clusters.size }

    fun voiceForCluster(clusterId: Int?): String? {
        if (clusterId == null) return null
        return synchronized(lock) {
            clusters.firstOrNull { it.id == clusterId }?.assignedVoiceId
        }
    }

    fun assignSpeaker(
        embedding: FloatArray?,
        inferredMale: Boolean?,
        medianF0Hz: Float,
        timestampMs: Long,
        genre: SubtitleGenreProfile,
        installedPackIds: Set<String>,
        autoDirectorEnabled: Boolean
    ): SpeakerAssignment {
        if (embedding == null || embedding.isEmpty()) {
            return SpeakerAssignment(null, null, "")
        }
        val normEmb = l2Normalize(embedding)
        synchronized(lock) {
            var bestIdx = -1
            var bestSim = -1f
            for (i in clusters.indices) {
                val c = clusters[i]
                // Guard against merging opposite-gender voices with large F0 gap.
                val genderClash = (c.inferredMale != null && inferredMale != null && c.inferredMale != inferredMale) &&
                    (c.medianF0Hz > 0f && medianF0Hz > 0f && abs(c.medianF0Hz - medianF0Hz) >= 55f)
                if (genderClash) continue
                val sim = cosine(normEmb, c.centroid)
                if (sim > bestSim) {
                    bestSim = sim
                    bestIdx = i
                }
            }

            if (bestIdx >= 0 && bestSim >= MATCH_THRESHOLD) {
                val cur = clusters[bestIdx]
                val blended = FloatArray(cur.centroid.size) { d ->
                    cur.centroid[d] * 0.85f + normEmb[d] * 0.15f
                }
                val updated = cur.copy(
                    centroid = l2Normalize(blended),
                    sampleCount = cur.sampleCount + 1,
                    inferredMale = cur.inferredMale ?: inferredMale,
                    medianF0Hz = if (cur.medianF0Hz > 0f && medianF0Hz > 0f) {
                        cur.medianF0Hz * 0.8f + medianF0Hz * 0.2f
                    } else if (cur.medianF0Hz > 0f) cur.medianF0Hz else medianF0Hz,
                    lastSeenMs = timestampMs
                )
                clusters[bestIdx] = updated
                lastClusterId = updated.id
                lastTimestampMs = timestampMs
                return SpeakerAssignment(updated.id, updated.assignedVoiceId, "Nhân vật ${updated.id}")
            }

            // Temporal hysteresis avoids flicker on ambiguous short utterances.
            if (bestIdx >= 0 && bestSim >= HYSTERESIS_THRESHOLD && lastClusterId != null &&
                lastTimestampMs >= 0L && (timestampMs - lastTimestampMs) in 0L..1_800L
            ) {
                val prev = clusters.firstOrNull { it.id == lastClusterId }
                if (prev != null) {
                    lastTimestampMs = timestampMs
                    return SpeakerAssignment(prev.id, prev.assignedVoiceId, "Nhân vật ${prev.id}")
                }
            }

            if (clusters.size < maxClusters) {
                val nextId = clusters.size + 1
                val voiceId = pickDistinctVoice(
                    wantMale = inferredMale ?: false,
                    genre = genre,
                    installedPackIds = installedPackIds,
                    autoDirectorEnabled = autoDirectorEnabled
                )
                val created = SpeakerCluster(
                    id = nextId,
                    centroid = normEmb,
                    sampleCount = 1,
                    inferredMale = inferredMale,
                    medianF0Hz = medianF0Hz,
                    lastSeenMs = timestampMs,
                    assignedVoiceId = voiceId
                )
                clusters.add(created)
                lastClusterId = created.id
                lastTimestampMs = timestampMs
                return SpeakerAssignment(created.id, created.assignedVoiceId, "Nhân vật ${created.id}")
            }

            val fallback = if (bestIdx >= 0) clusters[bestIdx] else clusters.last()
            lastClusterId = fallback.id
            lastTimestampMs = timestampMs
            return SpeakerAssignment(fallback.id, fallback.assignedVoiceId, "Nhân vật ${fallback.id}")
        }
    }

    private fun pickDistinctVoice(
        wantMale: Boolean,
        genre: SubtitleGenreProfile,
        installedPackIds: Set<String>,
        autoDirectorEnabled: Boolean
    ): String? {
        if (installedPackIds.isEmpty()) return null
        val used = clusters.mapNotNull { it.assignedVoiceId }.toSet()
        val sameGender = DubbingVoiceCatalog.allSpeakers()
            .filter { it.packId in installedPackIds && it.isMale == wantMale }
        if (sameGender.isEmpty()) {
            return DubbingVoiceCatalog.allSpeakers().firstOrNull { it.packId in installedPackIds }?.voiceId
        }
        val unused = sameGender.filterNot { it.voiceId in used }
        val pool = unused.ifEmpty { sameGender }

        // Prefer speakers from a pack already used by an existing cluster to save ONNX RAM.
        val usedPacks = clusters.mapNotNull { cl ->
            cl.assignedVoiceId?.let { vid -> DubbingVoiceCatalog.findSpeaker(vid)?.packId }
        }.toSet()
        pool.firstOrNull { it.packId in usedPacks }?.let { return it.voiceId }

        if (autoDirectorEnabled) {
            val preferred = VietnamesePiperTtsEngine.resolveSpeaker(
                preferredVoiceId = "auto",
                preferredMaleVoiceId = "auto",
                wantMale = wantMale,
                genre = genre,
                autoDirectorEnabled = true,
                installedPackIds = installedPackIds
            )
            if (preferred != null && preferred.voiceId in pool.map { it.voiceId }) {
                return preferred.voiceId
            }
        }
        return pool.first().voiceId
    }

    companion object {
        const val MATCH_THRESHOLD = 0.62f
        const val HYSTERESIS_THRESHOLD = 0.48f

        fun cosine(a: FloatArray, b: FloatArray): Float {
            val n = minOf(a.size, b.size)
            if (n == 0) return 0f
            var dot = 0f
            var na = 0f
            var nb = 0f
            for (i in 0 until n) {
                dot += a[i] * b[i]
                na += a[i] * a[i]
                nb += b[i] * b[i]
            }
            val denom = sqrt(na * nb)
            return if (denom > 1e-8f) dot / denom else 0f
        }

        fun l2Normalize(vec: FloatArray): FloatArray {
            var sumSq = 0f
            for (v in vec) sumSq += v * v
            val norm = sqrt(sumSq).coerceAtLeast(1e-8f)
            return FloatArray(vec.size) { vec[it] / norm }
        }
    }
}

/**
 * On-device 3D-Speaker CAM++ ONNX speaker embedding extractor (27 MB, 192-dim output).
 * Contract verified against live HuggingFace model:
 *   input : `x` [1, T, 80] FLOAT (Kaldi 80-dim Mel Fbank, Povey window, 20..7600Hz, global-mean CMN)
 *   output: `embedding` [1, 192] FLOAT
 */
class SpeakerDiarizationEngine(
    private val modelManager: VietsubModelManager
) {
    private val sessionLock = Any()
    private var env: OrtEnvironment? = null
    private var session: OrtSession? = null
    private var inputName: String = "x"
    private var lastUsedMs: Long = 0L

    val isAvailable: Boolean
        get() = modelManager.isPackIdEnabled(VietsubModelManager.SPEAKER_PACK_ID) &&
            modelManager.isSpeakerPackReady() && !isDeviceTooLowRam()

    private fun isDeviceTooLowRam(): Boolean {
        val ram = modelManager.state.value.ramTotalMb
        return ram in 1L..2_199L
    }

    fun extractEmbedding(pcm16k: ShortArray): FloatArray? {
        if (pcm16k.size < MIN_SAMPLES || !isAvailable) return null
        return runCatching {
            val fbank = computeKaldiFbank80Cmn(pcm16k)
            val frames = fbank.size / NUM_MELS
            if (frames < 20) return@runCatching null

            synchronized(sessionLock) {
                val sess = ensureSessionLocked() ?: return@runCatching null
                val ortEnv = env ?: return@runCatching null
                lastUsedMs = SystemClock.elapsedRealtime()
                OnnxTensor.createTensor(
                    ortEnv,
                    FloatBuffer.wrap(fbank),
                    longArrayOf(1L, frames.toLong(), NUM_MELS.toLong())
                ).use { tensor ->
                    sess.run(mapOf(inputName to tensor)).use { res ->
                        val outTensor = res[0] as? OnnxTensor ?: return@use null
                        val fb = outTensor.floatBuffer
                        val dim = fb.remaining()
                        if (dim <= 0) return@use null
                        val raw = FloatArray(dim) { fb.get(it) }
                        OnlineSpeakerCaster.l2Normalize(raw)
                    }
                }
            }
        }.getOrNull()
    }

    fun unloadIfIdle(idleMs: Long = 120_000L) {
        synchronized(sessionLock) {
            if (session != null && SystemClock.elapsedRealtime() - lastUsedMs >= idleMs) {
                runCatching { session?.close() }
                session = null
            }
        }
    }

    fun release() {
        synchronized(sessionLock) {
            runCatching { session?.close() }
            session = null
            env = null
        }
    }

    private fun ensureSessionLocked(): OrtSession? {
        session?.let { return it }
        val file = modelManager.speakerModelFile()
        if (!file.exists()) return null
        val ortEnv = OrtEnvironment.getEnvironment()
        val opts = OrtSession.SessionOptions().apply {
            setIntraOpNumThreads(2)
            setInterOpNumThreads(1)
            setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
        }
        val created = ortEnv.createSession(file.absolutePath, opts)
        inputName = created.inputNames.firstOrNull() ?: "x"
        env = ortEnv
        session = created
        return created
    }

    companion object {
        private const val SAMPLE_RATE = 16_000
        private const val NUM_MELS = 80
        private const val FRAME_LEN = 400
        private const val FRAME_SHIFT = 160
        private const val FFT_SIZE = 512
        private const val MIN_SAMPLES = 14_400 // >= 0.9s for stable speaker identity

        private val poveyWindow: FloatArray by lazy {
            FloatArray(FRAME_LEN) { i ->
                (0.5 - 0.5 * cos(2.0 * PI * i / (FRAME_LEN - 1))).pow(0.85).toFloat()
            }
        }

        private val melFilterBank: Array<FloatArray> by lazy {
            val powerLen = FFT_SIZE / 2 + 1
            val melLow = 1127.0 * ln(1.0 + 20.0 / 700.0)
            val melHigh = 1127.0 * ln(1.0 + 7600.0 / 700.0)
            val melDelta = (melHigh - melLow) / (NUM_MELS + 1)
            val binW = SAMPLE_RATE.toDouble() / FFT_SIZE.toDouble()
            Array(NUM_MELS) { b ->
                val l = melLow + b * melDelta
                val c = melLow + (b + 1) * melDelta
                val r = melLow + (b + 2) * melDelta
                FloatArray(powerLen) { k ->
                    val mel = 1127.0 * ln(1.0 + (k * binW) / 700.0)
                    maxOf(0.0, minOf((mel - l) / (c - l), (r - mel) / (r - c))).toFloat()
                }
            }
        }

        internal fun computeKaldiFbank80Cmn(pcm16k: ShortArray): FloatArray {
            if (pcm16k.size < FRAME_LEN) return FloatArray(0)
            val numFrames = 1 + (pcm16k.size - FRAME_LEN) / FRAME_SHIFT
            val flat = FloatArray(numFrames * NUM_MELS)
            val meanPerBin = DoubleArray(NUM_MELS)
            val re = FloatArray(FFT_SIZE)
            val im = FloatArray(FFT_SIZE)
            val seg = FloatArray(FRAME_LEN)
            val powerLen = FFT_SIZE / 2 + 1
            val power = FloatArray(powerLen)

            for (f in 0 until numFrames) {
                val base = f * FRAME_SHIFT
                var dc = 0.0
                for (i in 0 until FRAME_LEN) {
                    val v = pcm16k[base + i].toFloat() / 32768f
                    seg[i] = v
                    dc += v
                }
                val dcMean = (dc / FRAME_LEN).toFloat()
                var prev = seg[0] - dcMean
                re[0] = (prev * (1f - 0.97f)) * poveyWindow[0]
                im[0] = 0f
                for (i in 1 until FRAME_LEN) {
                    val cur = seg[i] - dcMean
                    re[i] = (cur - 0.97f * prev) * poveyWindow[i]
                    im[i] = 0f
                    prev = cur
                }
                for (i in FRAME_LEN until FFT_SIZE) {
                    re[i] = 0f
                    im[i] = 0f
                }
                FftMath.fftInPlace(re, im, inverse = false)
                for (k in 0 until powerLen) {
                    power[k] = re[k] * re[k] + im[k] * im[k]
                }
                val rowOff = f * NUM_MELS
                for (m in 0 until NUM_MELS) {
                    val filt = melFilterBank[m]
                    var e = 0f
                    for (k in 0 until powerLen) {
                        e += filt[k] * power[k]
                    }
                    val logE = ln(maxOf(e, 1.1920929e-7f).toDouble()).toFloat()
                    flat[rowOff + m] = logE
                    meanPerBin[m] += logE.toDouble()
                }
            }
            for (m in 0 until NUM_MELS) {
                val binMean = (meanPerBin[m] / numFrames).toFloat()
                for (f in 0 until numFrames) {
                    flat[f * NUM_MELS + m] -= binMean
                }
            }
            return flat
        }
    }
}
