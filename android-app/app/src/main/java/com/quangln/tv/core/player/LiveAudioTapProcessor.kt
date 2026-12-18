package com.quangln.tv.core.player

import android.os.SystemClock
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sqrt

/**
 * Pass-through Media3 AudioProcessor that taps decoded PCM audio internally (no microphone)
 * and runs a lightweight Adaptive Energy VAD to emit clean 16kHz Mono 16-bit WAV speech chunks.
 */
@UnstableApi
class LiveAudioTapProcessor : BaseAudioProcessor() {

    @Volatile
    private var captureEnabled: Boolean = false

    @Volatile
    private var maxChunkMs: Long = 3_800L

    @Volatile
    private var onSpeechLevel: ((Float) -> Unit)? = null

    @Volatile
    private var onWavChunkReady: ((ByteArray, Long) -> Unit)? = null

    private var inSampleRate: Int = 48_000
    private var inChannelCount: Int = 2
    private var inEncoding: Int = C.ENCODING_PCM_16BIT
    private var resamplePhase: Double = 0.0

    private val lock = Any()
    private val frameBuf = ShortArray(FRAME_SAMPLES)
    private var frameFill = 0

    // 300ms pre-roll ring (15 frames of 20ms)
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
        onWavChunkReady: (ByteArray, Long) -> Unit
    ) {
        val clampedMax = maxChunkMs.coerceIn(2_400L, 5_500L)
        val wasEnabled = this.captureEnabled
        this.maxChunkMs = clampedMax
        this.onSpeechLevel = onSpeechLevel
        this.onWavChunkReady = onWavChunkReady
        this.captureEnabled = enabled
        if (!enabled && wasEnabled) {
            resetCaptureBuffer()
        }
    }

    fun resetCaptureBuffer() {
        synchronized(lock) {
            frameFill = 0
            resamplePhase = 0.0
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

                var acc = 0f
                for (ch in 0 until inChannelCount) {
                    val sampleOffset = base + ch * bytesPerSample
                    val norm = if (inEncoding == C.ENCODING_PCM_FLOAT) {
                        buf.getFloat(sampleOffset).coerceIn(-1f, 1f) * 32767f
                    } else {
                        buf.getShort(sampleOffset).toFloat()
                    }
                    acc += norm
                }
                val monoShort = (acc / inChannelCount.toFloat())
                    .toInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                    .toShort()

                frameBuf[frameFill++] = monoShort
                if (frameFill >= FRAME_SAMPLES) {
                    processVadFrame(frameBuf.copyOf())
                    frameFill = 0
                }
            }
        }
    }

    private fun processVadFrame(frame: ShortArray) {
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
        val isVoiceFrame = rms >= speechThreshold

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
            val totalDurationMs = (utteranceCount.toLong() * 1_000L) / TARGET_SAMPLE_RATE
            val emitCount = utteranceCount
            val pcmSnapshot = utteranceSamples.copyOfRange(0, emitCount)

            if (maxWindowReached && !endpointReached) {
                // Keep 260ms overlap tail so continuous fast news speech doesn't cut words at boundaries
                val tailCount = OVERLAP_TAIL_SAMPLES.coerceAtMost(emitCount)
                if (tailCount > 0) {
                    System.arraycopy(utteranceSamples, emitCount - tailCount, utteranceSamples, 0, tailCount)
                }
                utteranceCount = tailCount
                speechMs = (tailCount.toLong() * 1_000L) / TARGET_SAMPLE_RATE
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

    private fun encodeWav16kMono(samples: ShortArray): ByteArray {
        val dataSize = samples.size * 2
        val out = ByteArrayOutputStream(44 + dataSize)
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        header.put("RIFF".toByteArray(Charsets.US_ASCII))
        header.putInt(36 + dataSize)
        header.put("WAVE".toByteArray(Charsets.US_ASCII))
        header.put("fmt ".toByteArray(Charsets.US_ASCII))
        header.putInt(16) // PCM fmt chunk size
        header.putShort(1) // PCM uncompressed
        header.putShort(1) // Mono
        header.putInt(TARGET_SAMPLE_RATE)
        header.putInt(TARGET_SAMPLE_RATE * 2)
        header.putShort(2) // Block align
        header.putShort(16) // Bits per sample
        header.put("data".toByteArray(Charsets.US_ASCII))
        header.putInt(dataSize)
        out.write(header.array())

        val pcmBuf = ByteBuffer.allocate(dataSize).order(ByteOrder.LITTLE_ENDIAN)
        for (s in samples) {
            pcmBuf.putShort(s)
        }
        out.write(pcmBuf.array())
        return out.toByteArray()
    }

    companion object {
        private const val TARGET_SAMPLE_RATE = 16_000
        private const val FRAME_DURATION_MS = 20L
        private const val FRAME_SAMPLES = 320 // 20ms @ 16kHz
        private const val PRE_ROLL_FRAMES = 14 // ~280ms pre-roll
        private const val OVERLAP_TAIL_SAMPLES = 4_160 // 260ms
        private const val MIN_SPEECH_TO_FLUSH_MS = 1_050L
        private const val ENDPOINT_SILENCE_MS = 420L
        private const val MIN_EMIT_WAV_MS = 700L
        private const val MAX_BUFFER_SAMPLES = 16_000 * 6
    }
}
