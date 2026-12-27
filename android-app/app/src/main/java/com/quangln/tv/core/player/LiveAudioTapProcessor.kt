package com.quangln.tv.core.player

import android.os.SystemClock
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import com.quangln.tv.core.vietsub.AudioVocalFrontend
import com.quangln.tv.core.vietsub.PcmWavCodec
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sqrt

/**
 * Pass-through Media3 AudioProcessor that taps decoded PCM audio internally (no microphone),
 * applies lightweight Mid-Side Vocal Boost + speech bandpass DSP, and runs either Silero VAD v5
 * (512-sample frames @ 16kHz when supplied) or Adaptive Energy VAD to emit clean 16kHz Mono WAV chunks.
 */
@UnstableApi
class LiveAudioTapProcessor : BaseAudioProcessor() {

    @Volatile
    private var captureEnabled: Boolean = false

    @Volatile
    private var maxChunkMs: Long = 2_400L

    @Volatile
    private var vocalBoostEnabled: Boolean = true

    @Volatile
    private var vadScorer: ((ShortArray) -> Float)? = null

    @Volatile
    private var onSpeechLevel: ((Float) -> Unit)? = null

    @Volatile
    private var onWavChunkReady: ((ByteArray, Long) -> Unit)? = null

    @Volatile
    private var onStreamPcmFrame: ((ShortArray) -> Unit)? = null

    private val vocalFrontend = AudioVocalFrontend(TARGET_SAMPLE_RATE.toFloat())
    private var inSampleRate: Int = 48_000
    private var inChannelCount: Int = 2
    private var inEncoding: Int = C.ENCODING_PCM_16BIT
    private var resamplePhase: Double = 0.0

    private val lock = Any()
    private val frameBuf = ShortArray(FRAME_SAMPLES)
    private var frameFill = 0
    private val sileroFrameBuf = ShortArray(SILERO_FRAME_SAMPLES)
    private var sileroFrameFill = 0
    private val streamPcmBuf = ShortArray(STREAM_EMIT_SAMPLES)
    private var streamPcmFill = 0

    // ~280ms pre-roll ring (14 frames of 20ms)
    private val preRollRing = ArrayDeque<ShortArray>(PRE_ROLL_FRAMES)
    private val utteranceSamples = ShortArray(MAX_BUFFER_SAMPLES)
    private var utteranceCount = 0

    private var inSpeech = false
    private var speechMs = 0L
    private var silenceMs = 0L
    private var noiseFloor = 190f
    private var lastLevelReportMs = 0L

    fun configureCapture(
        enabled: Boolean,
        maxChunkMs: Long,
        onSpeechLevel: (Float) -> Unit,
        onWavChunkReady: (ByteArray, Long) -> Unit,
        vocalBoostEnabled: Boolean = true,
        vadScorer: ((ShortArray) -> Float)? = null,
        onStreamPcmFrame: ((ShortArray) -> Unit)? = null
    ) {
        val clampedMax = maxChunkMs.coerceIn(1_200L, 4_500L)
        val wasEnabled = this.captureEnabled
        this.maxChunkMs = clampedMax
        this.vocalBoostEnabled = vocalBoostEnabled
        this.vadScorer = vadScorer
        this.onSpeechLevel = onSpeechLevel
        this.onWavChunkReady = onWavChunkReady
        this.onStreamPcmFrame = onStreamPcmFrame
        this.captureEnabled = enabled
        if (!enabled && wasEnabled) {
            resetCaptureBuffer()
        }
    }

    fun resetCaptureBuffer() {
        synchronized(lock) {
            frameFill = 0
            sileroFrameFill = 0
            streamPcmFill = 0
            resamplePhase = 0.0
            vocalFrontend.reset()
            preRollRing.clear()
            utteranceCount = 0
            inSpeech = false
            speechMs = 0L
            silenceMs = 0L
            noiseFloor = 190f
        }
    }

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        val enc = inputAudioFormat.encoding
        if (enc != C.ENCODING_PCM_16BIT && enc != C.ENCODING_PCM_FLOAT) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        inSampleRate = inputAudioFormat.sampleRate.coerceAtLeast(8_000)
        inChannelCount = inputAudioFormat.channelCount.coerceAtLeast(1)
        inEncoding = enc
        resamplePhase = 0.0
        return inputAudioFormat
    }

    override fun onFlush() {
        resetCaptureBuffer()
    }

    override fun onReset() {
        resetCaptureBuffer()
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        val origPos = inputBuffer.position()
        val origLimit = inputBuffer.limit()

        if (captureEnabled && inSampleRate > 0 && inChannelCount > 0) {
            tapAndResample(inputBuffer.order(ByteOrder.LITTLE_ENDIAN), origPos, remaining)
        }

        inputBuffer.position(origPos)
        inputBuffer.limit(origLimit)
        val out = replaceOutputBuffer(remaining)
        out.put(inputBuffer)
        out.flip()
    }

    private fun tapAndResample(buf: ByteBuffer, startPos: Int, byteCount: Int) {
        val bytesPerSample = if (inEncoding == C.ENCODING_PCM_FLOAT) 4 else 2
        val frameStride = bytesPerSample * inChannelCount
        if (frameStride <= 0) return
        val numFrames = byteCount / frameStride
        if (numFrames <= 0) return

        val step = TARGET_SAMPLE_RATE.toDouble() / inSampleRate.toDouble()
        synchronized(lock) {
            for (i in 0 until numFrames) {
                val base = startPos + i * frameStride
                resamplePhase += step
                if (resamplePhase < 1.0) continue
                resamplePhase -= 1.0

                val rawMono = if (vocalBoostEnabled && inChannelCount >= 2) {
                    val left = readChannelSample(buf, base, 0, bytesPerSample)
                    val right = readChannelSample(buf, base, 1, bytesPerSample)
                    vocalFrontend.filterSpeechSample(vocalFrontend.mixStereoFrameToVocalMono(left, right))
                } else {
                    var acc = 0f
                    for (ch in 0 until inChannelCount) {
                        acc += readChannelSample(buf, base, ch, bytesPerSample)
                    }
                    val avg = acc / inChannelCount.toFloat()
                    if (vocalBoostEnabled) vocalFrontend.filterSpeechSample(avg) else avg
                }
                val monoShort = rawMono
                    .toInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                    .toShort()

                val streamCb = onStreamPcmFrame
                if (streamCb != null) {
                    streamPcmBuf[streamPcmFill++] = monoShort
                    if (streamPcmFill >= STREAM_EMIT_SAMPLES) {
                        streamCb(streamPcmBuf.copyOf())
                        streamPcmFill = 0
                    }
                }

                frameBuf[frameFill++] = monoShort
                if (frameFill >= FRAME_SAMPLES) {
                    val scorer = vadScorer
                    if (scorer != null) {
                        val frameCopy = frameBuf.copyOf()
                        val neuralVoice = scoreWithSileroOrFallback(frameCopy, scorer)
                        processVadFrame(frameCopy, neuralVoiceOverride = neuralVoice)
                    } else {
                        processVadFrame(frameBuf.copyOf(), neuralVoiceOverride = null)
                    }
                    frameFill = 0
                }
            }
        }
    }

    private fun readChannelSample(buf: ByteBuffer, base: Int, ch: Int, bytesPerSample: Int): Float {
        val sampleOffset = base + ch * bytesPerSample
        return if (inEncoding == C.ENCODING_PCM_FLOAT) {
            buf.getFloat(sampleOffset).coerceIn(-1f, 1f) * 32767f
        } else {
            buf.getShort(sampleOffset).toFloat()
        }
    }

    private var lastSileroProb: Float = -1f

    private fun scoreWithSileroOrFallback(frame20ms: ShortArray, scorer: (ShortArray) -> Float): Boolean? {
        var idx = 0
        while (idx < frame20ms.size) {
            val copy = (frame20ms.size - idx).coerceAtMost(SILERO_FRAME_SAMPLES - sileroFrameFill)
            System.arraycopy(frame20ms, idx, sileroFrameBuf, sileroFrameFill, copy)
            sileroFrameFill += copy
            idx += copy
            if (sileroFrameFill >= SILERO_FRAME_SAMPLES) {
                val p = scorer(sileroFrameBuf)
                lastSileroProb = p
                sileroFrameFill = 0
            }
        }
        val p = lastSileroProb
        if (p < 0f) return null
        return if (inSpeech) p >= 0.34f else p >= 0.52f
    }

    private fun processVadFrame(frame: ShortArray, neuralVoiceOverride: Boolean? = null) {
        var sumSq = 0.0
        for (s in frame) {
            val f = s.toDouble()
            sumSq += f * f
        }
        val rms = sqrt(sumSq / frame.size.toDouble()).toFloat()

        val now = SystemClock.elapsedRealtime()
        if (now - lastLevelReportMs >= 130L) {
            lastLevelReportMs = now
            val normLevel = (rms / 4_500f).coerceIn(0f, 1f)
            onSpeechLevel?.invoke(normLevel)
        }

        val speechThreshold = (noiseFloor * 2.15f).coerceAtLeast(360f)
        val isVoiceFrame = neuralVoiceOverride ?: (rms >= speechThreshold)

        if (!inSpeech) {
            noiseFloor = (noiseFloor * 0.94f + rms * 0.06f).coerceIn(110f, 1_100f)
            preRollRing.addLast(frame)
            while (preRollRing.size > PRE_ROLL_FRAMES) {
                preRollRing.removeFirst()
            }
            if (isVoiceFrame) {
                inSpeech = true
                speechMs = FRAME_DURATION_MS
                silenceMs = 0L
                utteranceCount = 0
                for (pre in preRollRing) {
                    appendFrame(pre)
                }
                preRollRing.clear()
                appendFrame(frame)
            }
            return
        }

        appendFrame(frame)
        if (isVoiceFrame) {
            speechMs += FRAME_DURATION_MS
            silenceMs = 0L
        } else {
            silenceMs += FRAME_DURATION_MS
        }

        val endpointReached = speechMs >= MIN_SPEECH_TO_FLUSH_MS && silenceMs >= ENDPOINT_SILENCE_MS
        val maxWindowReached = (speechMs + silenceMs) >= maxChunkMs
        val bufferFull = utteranceCount + FRAME_SAMPLES >= utteranceSamples.size

        if (endpointReached || maxWindowReached || bufferFull) {
            val emitCount = if (maxWindowReached && !endpointReached) {
                findBestEnergyValleySplit(utteranceSamples, utteranceCount)
            } else {
                utteranceCount
            }
            val totalDurationMs = (emitCount.toLong() * 1_000L) / TARGET_SAMPLE_RATE
            val pcmSnapshot = utteranceSamples.copyOfRange(0, emitCount)

            if (maxWindowReached && !endpointReached) {
                // Keep any unemitted tail after the valley plus 120ms overlap so continuous speech isn't chopped mid-word
                val overlapStart = (emitCount - OVERLAP_TAIL_SAMPLES).coerceAtLeast(0)
                val keepCount = (utteranceCount - overlapStart).coerceAtLeast(0)
                if (keepCount > 0) {
                    System.arraycopy(utteranceSamples, overlapStart, utteranceSamples, 0, keepCount)
                }
                utteranceCount = keepCount
                speechMs = (keepCount.toLong() * 1_000L) / TARGET_SAMPLE_RATE
                silenceMs = 0L
                inSpeech = true
            } else {
                utteranceCount = 0
                speechMs = 0L
                silenceMs = 0L
                inSpeech = false
            }

            if (totalDurationMs >= MIN_EMIT_WAV_MS) {
                val wav = encodeWav16kMono(pcmSnapshot)
                onWavChunkReady?.invoke(wav, totalDurationMs)
            }
        }
    }

    private fun appendFrame(frame: ShortArray) {
        val avail = utteranceSamples.size - utteranceCount
        if (avail <= 0) return
        val copyLen = frame.size.coerceAtMost(avail)
        System.arraycopy(frame, 0, utteranceSamples, utteranceCount, copyLen)
        utteranceCount += copyLen
    }

    private fun encodeWav16kMono(samples: ShortArray): ByteArray =
        PcmWavCodec.encodeShortArrayToWav16kMono(samples)

    companion object {
        private const val TARGET_SAMPLE_RATE = 16_000
        private const val FRAME_DURATION_MS = 20L
        private const val FRAME_SAMPLES = 320 // 20ms @ 16kHz
        private const val SILERO_FRAME_SAMPLES = 512 // 32ms @ 16kHz
        private const val STREAM_EMIT_SAMPLES = 3_840 // ~240ms @ 16kHz for Streaming Zipformer
        private const val PRE_ROLL_FRAMES = 10 // ~200ms pre-roll
        private const val OVERLAP_TAIL_SAMPLES = 1_920 // 120ms overlap after valley split
        private const val MIN_SPEECH_TO_FLUSH_MS = 420L
        private const val ENDPOINT_SILENCE_MS = 180L
        private const val MIN_EMIT_WAV_MS = 360L
        private const val MAX_BUFFER_SAMPLES = 16_000 * 6

        /**
         * Finds the quietest frame boundary inside the trailing search window so forced splits
         * happen at inter-word dips instead of slicing straight through a stressed vowel.
         */
        internal fun findBestEnergyValleySplit(
            samples: ShortArray,
            count: Int,
            searchTailSamples: Int = 5_120,
            stepSamples: Int = 320
        ): Int {
            val safeCount = count.coerceIn(0, samples.size)
            if (safeCount <= stepSamples * 2 || searchTailSamples <= stepSamples) return safeCount
            val startSearch = (safeCount - searchTailSamples).coerceAtLeast(stepSamples)
            var bestPos = safeCount
            var bestEnergy = Double.MAX_VALUE
            var pos = startSearch
            while (pos + stepSamples <= safeCount) {
                var sumSq = 0.0
                for (i in pos until (pos + stepSamples)) {
                    val v = samples[i].toDouble()
                    sumSq += v * v
                }
                if (sumSq < bestEnergy) {
                    bestEnergy = sumSq
                    bestPos = pos + (stepSamples / 2)
                }
                pos += stepSamples
            }
            return bestPos.coerceIn(startSearch, safeCount)
        }
    }
}
