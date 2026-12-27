package com.quangln.tv.core.vietsub

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import ai.onnxruntime.TensorInfo
import java.nio.FloatBuffer
import java.nio.LongBuffer
import kotlin.math.sqrt

data class VadUtteranceSegment(
    val startMs: Long,
    val endMs: Long,
    val pcm: ShortArray
)

/**
 * Silero VAD v5 ONNX wrapper with isolated batch segmentation (VOD look-ahead & FFT Auto-Sync)
 * and stateful streaming scoring (Live TV Audio-Tap). Falls back gracefully to energy VAD if model is not downloaded.
 */
class SileroVadEngine(private val modelManager: VietsubModelManager) {
    private val streamLock = Any()
    private val batchLock = Any()

    @Volatile
    private var session: OrtSession? = null
    private var env: OrtEnvironment? = null
    private var srIsScalar: Boolean = true
    private var expectsContext64: Boolean = true

    // Streaming recurrent state (Live TV / ExoPlayer Audio-Tap)
    private val streamState = FloatArray(STATE_SIZE)
    private val streamContext = FloatArray(CONTEXT_SIZE)

    val isModelAvailable: Boolean
        get() = modelManager.isPackIdEnabled(VietsubModelManager.VAD_PACK_ID) &&
            modelManager.sileroVadFile().let { it.exists() && it.length() >= 500_000L }

    private fun ensureSession(): OrtSession? {
        session?.let { return it }
        if (!isModelAvailable) return null
        return synchronized(this) {
            session?.let { return it }
            runCatching {
                val ortEnv = OrtEnvironment.getEnvironment()
                val opts = OrtSession.SessionOptions().apply {
                    setIntraOpNumThreads(1)
                    setInterOpNumThreads(1)
                    setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
                }
                val loaded = ortEnv.createSession(modelManager.sileroVadFile().absolutePath, opts)
                env = ortEnv
                val srShape = (loaded.inputInfo["sr"]?.info as? TensorInfo)?.shape
                srIsScalar = srShape == null || srShape.isEmpty()
                val inShape = (loaded.inputInfo["input"]?.info as? TensorInfo)?.shape
                expectsContext64 = inShape == null || inShape.size < 2 || inShape[1] != 512L
                session = loaded
                loaded
            }.getOrNull()
        }
    }

    fun resetStreamState() {
        synchronized(streamLock) {
            streamState.fill(0f)
            streamContext.fill(0f)
        }
    }

    /**
     * Scores a 512-sample (32ms @ 16kHz) frame for streaming speech probability in [0f, 1f].
     * Returns -1f if Silero VAD model is not installed or fails, so caller can fall back to RMS energy VAD.
     */
    fun scoreFrame512(pcm512: ShortArray): Float {
        if (pcm512.size < FRAME_SAMPLES) return -1f
        val sess = ensureSession() ?: return -1f
        val ortEnv = env ?: return -1f
        return synchronized(streamLock) {
            runFrameInference(ortEnv, sess, pcm512, 0, streamContext, streamState)
        }
    }

    /**
     * Splits a 16kHz mono PCM window into natural speech utterances with accurate start/end timestamps.
     * Uses Silero VAD v5 when downloaded, or adaptive energy VAD otherwise.
     */
    fun segmentUtterances(
        pcm16k: ShortArray,
        minSpeechMs: Long = 350L,
        minSilenceMs: Long = 380L,
        maxSpeechMs: Long = 11_500L,
        speechPadMs: Long = 220L
    ): List<VadUtteranceSegment> {
        if (pcm16k.size < FRAME_SAMPLES * 2) return emptyList()
        val probs = computeFrameProbabilities(pcm16k)
        val frameMs = 32L
        val totalFrames = probs.size
        if (totalFrames == 0) return emptyList()

        val startTh = 0.50f
        val endTh = 0.32f
        val minSpeechFrames = (minSpeechMs / frameMs).toInt().coerceAtLeast(3)
        val minSilenceFrames = (minSilenceMs / frameMs).toInt().coerceAtLeast(5)
        val maxSpeechFrames = (maxSpeechMs / frameMs).toInt().coerceAtLeast(80)
        val padSamples = ((speechPadMs * SAMPLE_RATE) / 1000L).toInt()

        val rawRanges = mutableListOf<Pair<Int, Int>>()
        var inSpeech = false
        var startIdx = 0
        var silenceCount = 0

        for (i in 0 until totalFrames) {
            val p = probs[i]
            if (!inSpeech) {
                if (p >= startTh) {
                    inSpeech = true
                    startIdx = i
                    silenceCount = 0
                }
            } else {
                if (p < endTh) {
                    silenceCount++
                    if (silenceCount >= minSilenceFrames) {
                        val endIdx = (i - silenceCount + 1).coerceAtLeast(startIdx + 1)
                        if (endIdx - startIdx >= minSpeechFrames) {
                            rawRanges.add(startIdx to endIdx)
                        }
                        inSpeech = false
                        silenceCount = 0
                    }
                } else {
                    silenceCount = 0
                }

                if (inSpeech && (i - startIdx) >= maxSpeechFrames) {
                    // Split overlong speech at the lowest-probability valley in the last ~2 seconds.
                    val searchFrom = (i - 64).coerceAtLeast(startIdx + minSpeechFrames)
                    var splitAt = i
                    var minProb = Float.MAX_VALUE
                    for (k in searchFrom..i) {
                        if (probs[k] < minProb) {
                            minProb = probs[k]
                            splitAt = k
                        }
                    }
                    rawRanges.add(startIdx to splitAt)
                    startIdx = splitAt
                    silenceCount = 0
                }
            }
        }
        if (inSpeech && (totalFrames - startIdx) >= minSpeechFrames) {
            rawRanges.add(startIdx to totalFrames)
        }

        val out = mutableListOf<VadUtteranceSegment>()
        for ((fStart, fEnd) in rawRanges) {
            val s0 = (fStart * FRAME_SAMPLES - padSamples).coerceAtLeast(0)
            val s1 = (fEnd * FRAME_SAMPLES + padSamples).coerceAtMost(pcm16k.size)
            if (s1 - s0 < SAMPLE_RATE / 4) continue
            out.add(
                VadUtteranceSegment(
                    startMs = (s0.toLong() * 1000L) / SAMPLE_RATE,
                    endMs = (s1.toLong() * 1000L) / SAMPLE_RATE,
                    pcm = pcm16k.copyOfRange(s0, s1)
                )
            )
        }
        return out
    }

    /**
     * Extracts a 20ms-step speech activity envelope in [0f, 1f] for FFT Auto-Sync (KotlinSubSync).
     */
    fun extractSpeechActivity20ms(pcm16k: ShortArray): FloatArray {
        val stepSamples = 320 // 20ms @ 16kHz
        val outLen = pcm16k.size / stepSamples
        if (outLen <= 0) return FloatArray(0)

        val frameProbs = computeFrameProbabilities(pcm16k)
        val env20ms = FloatArray(outLen)
        for (k in 0 until outLen) {
            val samplePos = k * stepSamples
            val fIdx = (samplePos / FRAME_SAMPLES).coerceIn(0, (frameProbs.size - 1).coerceAtLeast(0))
            env20ms[k] = if (frameProbs.isNotEmpty()) frameProbs[fIdx] else 0f
        }
        return env20ms
    }

    fun release() {
        synchronized(this) {
            runCatching { session?.close() }
            session = null
            env = null
        }
    }

    private fun computeFrameProbabilities(pcm16k: ShortArray): FloatArray {
        val totalFrames = pcm16k.size / FRAME_SAMPLES
        if (totalFrames <= 0) return FloatArray(0)
        val sess = ensureSession()
        val ortEnv = env
        if (sess != null && ortEnv != null) {
            return synchronized(batchLock) {
                val localCtx = FloatArray(CONTEXT_SIZE)
                val localState = FloatArray(STATE_SIZE)
                val probs = FloatArray(totalFrames)
                for (i in 0 until totalFrames) {
                    val p = runFrameInference(ortEnv, sess, pcm16k, i * FRAME_SAMPLES, localCtx, localState)
                    probs[i] = if (p >= 0f) p else 0f
                }
                probs
            }
        }
        return computeEnergyFallbackProbabilities(pcm16k, totalFrames)
    }

    private fun computeEnergyFallbackProbabilities(pcm16k: ShortArray, totalFrames: Int): FloatArray {
        val rmsList = FloatArray(totalFrames)
        var minRms = Float.MAX_VALUE
        var maxRms = 0f
        for (i in 0 until totalFrames) {
            val base = i * FRAME_SAMPLES
            var sq = 0.0
            for (j in 0 until FRAME_SAMPLES) {
                val s = pcm16k[base + j].toDouble()
                sq += s * s
            }
            val r = sqrt(sq / FRAME_SAMPLES).toFloat()
            rmsList[i] = r
            if (r < minRms) minRms = r
            if (r > maxRms) maxRms = r
        }
        val sorted = rmsList.copyOf().also { it.sort() }
        val noiseFloor = sorted[(totalFrames * 0.25f).toInt().coerceIn(0, totalFrames - 1)].coerceAtLeast(110f)
        val scale = (noiseFloor * 2.8f).coerceAtLeast(420f)
        return FloatArray(totalFrames) { idx ->
            val ratio = (rmsList[idx] - noiseFloor * 1.15f) / scale
            ratio.coerceIn(0f, 1f)
        }
    }

    private fun runFrameInference(
        ortEnv: OrtEnvironment,
        sess: OrtSession,
        pcm: ShortArray,
        offset: Int,
        ctx: FloatArray,
        state: FloatArray
    ): Float {
        return try {
            val inputArr = if (expectsContext64) {
                FloatArray(CONTEXT_SIZE + FRAME_SAMPLES).also { arr ->
                    System.arraycopy(ctx, 0, arr, 0, CONTEXT_SIZE)
                    for (i in 0 until FRAME_SAMPLES) {
                        arr[CONTEXT_SIZE + i] = pcm[offset + i] / 32768f
                    }
                    System.arraycopy(arr, FRAME_SAMPLES, ctx, 0, CONTEXT_SIZE)
                }
            } else {
                FloatArray(FRAME_SAMPLES) { i -> pcm[offset + i] / 32768f }
            }
            val inputShape = longArrayOf(1L, inputArr.size.toLong())
            val stateShape = longArrayOf(2L, 1L, 128L)
            val srShape = if (srIsScalar) longArrayOf() else longArrayOf(1L)

            OnnxTensor.createTensor(ortEnv, FloatBuffer.wrap(inputArr), inputShape).use { inTensor ->
                OnnxTensor.createTensor(ortEnv, FloatBuffer.wrap(state), stateShape).use { stateTensor ->
                    OnnxTensor.createTensor(ortEnv, LongBuffer.wrap(longArrayOf(SAMPLE_RATE.toLong())), srShape).use { srTensor ->
                        val inputs = mapOf(
                            "input" to inTensor,
                            "state" to stateTensor,
                            "sr" to srTensor
                        )
                        sess.run(inputs).use { result ->
                            val probTensor = result[0] as? OnnxTensor
                            val prob = probTensor?.floatBuffer?.let { fb ->
                                if (fb.remaining() > 0) fb.get(0) else 0f
                            } ?: 0f
                            val newStateTensor = result[1] as? OnnxTensor
                            newStateTensor?.floatBuffer?.let { fb ->
                                if (fb.remaining() >= STATE_SIZE) {
                                    fb.get(state, 0, STATE_SIZE)
                                }
                            }
                            prob.coerceIn(0f, 1f)
                        }
                    }
                }
            }
        } catch (_: Throwable) {
            -1f
        }
    }

    companion object {
        private const val SAMPLE_RATE = PcmWavCodec.SAMPLE_RATE_16K
        private const val FRAME_SAMPLES = 512 // 32ms @ 16kHz (Silero VAD v5 required size)
        private const val CONTEXT_SIZE = 64
        private const val STATE_SIZE = 2 * 1 * 128
    }
}
