package com.quangln.tv.core.vietsub

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

data class VoiceAcousticHint(
    val medianF0Hz: Float = 0f,
    val inferredMale: Boolean? = null,
    val speechRateRatio: Float = 0f
)

object PcmWavCodec {
    const val SAMPLE_RATE_16K = 16_000

    fun decodeWav16kMonoToShortArray(wavBytes: ByteArray): ShortArray {
        if (wavBytes.size < 44) return ShortArray(0)
        val buf = ByteBuffer.wrap(wavBytes).order(ByteOrder.LITTLE_ENDIAN)
        var dataOffset = 44
        var dataSize = wavBytes.size - 44

        // Parse RIFF/WAVE subchunks dynamically so extra LIST/INFO chunks never break decoding.
        val isRiff = wavBytes[0] == 'R'.code.toByte() &&
            wavBytes[1] == 'I'.code.toByte() &&
            wavBytes[2] == 'F'.code.toByte() &&
            wavBytes[3] == 'F'.code.toByte()
        if (isRiff && wavBytes.size >= 12) {
            var pos = 12
            while (pos + 8 <= wavBytes.size) {
                val id0 = wavBytes[pos].toInt() and 0xFF
                val id1 = wavBytes[pos + 1].toInt() and 0xFF
                val id2 = wavBytes[pos + 2].toInt() and 0xFF
                val id3 = wavBytes[pos + 3].toInt() and 0xFF
                val chunkSize = buf.getInt(pos + 4).coerceAtLeast(0)
                if (id0 == 'd'.code && id1 == 'a'.code && id2 == 't'.code && id3 == 'a'.code) {
                    dataOffset = pos + 8
                    dataSize = chunkSize.coerceAtMost(wavBytes.size - dataOffset)
                    break
                }
                val step = 8 + chunkSize + (chunkSize and 1)
                if (step <= 8) break
                pos += step
            }
        }

        val sampleCount = (dataSize / 2).coerceAtLeast(0)
        if (sampleCount == 0 || dataOffset + sampleCount * 2 > wavBytes.size) return ShortArray(0)
        val out = ShortArray(sampleCount)
        var readPos = dataOffset
        for (i in 0 until sampleCount) {
            out[i] = buf.getShort(readPos)
            readPos += 2
        }
        return out
    }

    fun encodeShortArrayToWav16kMono(samples: ShortArray): ByteArray {
        val dataSize = samples.size * 2
        val out = ByteArrayOutputStream(44 + dataSize)
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        header.put("RIFF".toByteArray(Charsets.US_ASCII))
        header.putInt(36 + dataSize)
        header.put("WAVE".toByteArray(Charsets.US_ASCII))
        header.put("fmt ".toByteArray(Charsets.US_ASCII))
        header.putInt(16)
        header.putShort(1)
        header.putShort(1)
        header.putInt(SAMPLE_RATE_16K)
        header.putInt(SAMPLE_RATE_16K * 2)
        header.putShort(2)
        header.putShort(16)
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
}

private class BiquadFilter(
    private val b0: Float,
    private val b1: Float,
    private val b2: Float,
    private val a1: Float,
    private val a2: Float
) {
    private var z1 = 0f
    private var z2 = 0f

    fun process(x: Float): Float {
        val y = b0 * x + z1
        z1 = b1 * x - a1 * y + z2
        z2 = b2 * x - a2 * y
        return y
    }

    fun reset() {
        z1 = 0f
        z2 = 0f
    }

    companion object {
        fun highPass(sampleRate: Float, cutoffHz: Float, q: Float = 0.7071f): BiquadFilter {
            val w0 = (2.0 * PI * cutoffHz / sampleRate).toFloat()
            val cosW = cos(w0)
            val alpha = sin(w0) / (2f * q)
            val a0 = 1f + alpha
            return BiquadFilter(
                b0 = ((1f + cosW) * 0.5f) / a0,
                b1 = (-(1f + cosW)) / a0,
                b2 = ((1f + cosW) * 0.5f) / a0,
                a1 = (-2f * cosW) / a0,
                a2 = (1f - alpha) / a0
            )
        }

        fun lowPass(sampleRate: Float, cutoffHz: Float, q: Float = 0.7071f): BiquadFilter {
            val w0 = (2.0 * PI * cutoffHz / sampleRate).toFloat()
            val cosW = cos(w0)
            val alpha = sin(w0) / (2f * q)
            val a0 = 1f + alpha
            return BiquadFilter(
                b0 = ((1f - cosW) * 0.5f) / a0,
                b1 = (1f - cosW) / a0,
                b2 = ((1f - cosW) * 0.5f) / a0,
                a1 = (-2f * cosW) / a0,
                a2 = (1f - alpha) / a0
            )
        }
    }
}

/**
 * Lightweight DSP vocal frontend (Mid-Side center dialogue boost + 85Hz–7.4kHz speech bandpass + gentle AGC).
 * Reduces stereo music/SFX before Silero VAD and On-Device ASR at <1% CPU cost.
 */
class AudioVocalFrontend(sampleRate: Float = PcmWavCodec.SAMPLE_RATE_16K.toFloat()) {
    private val highPass = BiquadFilter.highPass(sampleRate, cutoffHz = 85f)
    private val lowPass = BiquadFilter.lowPass(sampleRate, cutoffHz = 7_400f)

    private var midEnergy = 1e-4f
    private var sideEnergy = 1e-4f
    private var agcGain = 1.0f

    fun reset() {
        highPass.reset()
        lowPass.reset()
        midEnergy = 1e-4f
        sideEnergy = 1e-4f
        agcGain = 1.0f
    }

    /**
     * Suppresses wide stereo background music while keeping center-panned dialogue intact.
     * Expects samples in [-32768f, 32767f].
     */
    fun mixStereoFrameToVocalMono(left: Float, right: Float): Float {
        val mid = (left + right) * 0.5f
        val side = (left - right) * 0.5f
        val m2 = mid * mid
        val s2 = side * side
        midEnergy = midEnergy * 0.992f + m2 * 0.008f
        sideEnergy = sideEnergy * 0.992f + s2 * 0.008f

        // Smooth Wiener-like center emphasis; never completely mutes hard-panned voices.
        val ratio = midEnergy / (midEnergy + 1.45f * sideEnergy + 1f)
        val centerGain = (0.55f + 0.65f * ratio).coerceIn(0.55f, 1.20f)
        return (mid * centerGain).coerceIn(-32768f, 32767f)
    }

    fun filterSpeechSample(sample: Float): Float {
        val bp = lowPass.process(highPass.process(sample))
        return bp.coerceIn(-32768f, 32767f)
    }

    /**
     * Applies bandpass filtering and gentle RMS AGC with tanh soft clipping for offline ASR chunks.
     */
    fun enhanceMonoPcm16(samples: ShortArray): ShortArray {
        if (samples.isEmpty()) return samples
        reset()
        val filtered = FloatArray(samples.size)
        var sumSq = 0.0
        for (i in samples.indices) {
            val y = filterSpeechSample(samples[i].toFloat())
            filtered[i] = y
            sumSq += (y * y).toDouble()
        }
        val rms = sqrt(sumSq / samples.size.toDouble()).toFloat()
        val targetRms = 2_800f
        val desiredGain = if (rms > 65f) {
            (targetRms / rms).coerceIn(0.65f, 4.2f)
        } else {
            1.0f
        }
        agcGain = desiredGain

        val out = ShortArray(samples.size)
        for (i in filtered.indices) {
            val boosted = (filtered[i] * agcGain) / 32768f
            val soft = tanh(boosted.toDouble()).toFloat()
            out[i] = (soft * 32767f).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }
}

/**
 * Pure-Kotlin YIN pitch estimator (zero ML dependency, <1ms per utterance) for acoustic Male/Female voice detection.
 */
object YinPitchGenderEstimator {
    private const val SAMPLE_RATE = PcmWavCodec.SAMPLE_RATE_16K
    private const val WINDOW_SIZE = 512
    private const val MIN_LAG = 53  // ~302 Hz upper bound
    private const val MAX_LAG = 200 // ~80 Hz lower bound
    private const val YIN_THRESHOLD = 0.16f

    fun analyzeUtterance(pcm16k: ShortArray): VoiceAcousticHint {
        if (pcm16k.size < WINDOW_SIZE + MAX_LAG + 2) return VoiceAcousticHint()

        // Measure overall speech density using 20ms (320-sample) RMS frames.
        val frameSize = 320
        val totalFrames = pcm16k.size / frameSize
        var voicedFrames = 0
        var maxRms = 0f
        val frameRms = FloatArray(totalFrames)
        for (f in 0 until totalFrames) {
            var sq = 0.0
            val base = f * frameSize
            for (i in 0 until frameSize) {
                val s = pcm16k[base + i].toDouble()
                sq += s * s
            }
            val r = sqrt(sq / frameSize).toFloat()
            frameRms[f] = r
            if (r > maxRms) maxRms = r
        }
        val voiceFloor = (maxRms * 0.22f).coerceAtLeast(240f)
        for (r in frameRms) {
            if (r >= voiceFloor) voicedFrames++
        }
        val speechRateRatio = if (totalFrames > 0) voicedFrames.toFloat() / totalFrames else 0f

        // Pick up to 6 highest-energy candidate windows for stable median F0 estimation.
        val step = 480
        val candidates = mutableListOf<Pair<Float, Int>>()
        var start = 0
        while (start + WINDOW_SIZE + MAX_LAG < pcm16k.size) {
            var sq = 0.0
            for (i in 0 until WINDOW_SIZE) {
                val s = pcm16k[start + i].toDouble()
                sq += s * s
            }
            val rms = sqrt(sq / WINDOW_SIZE).toFloat()
            if (rms >= voiceFloor) {
                candidates.add(rms to start)
            }
            start += step
        }
        if (candidates.isEmpty()) {
            return VoiceAcousticHint(speechRateRatio = speechRateRatio)
        }

        val topWindows = candidates.sortedByDescending { it.first }.take(6)
        val f0Values = mutableListOf<Float>()
        val diff = FloatArray(MAX_LAG + 1)
        val cmnd = FloatArray(MAX_LAG + 1)

        for ((_, winStart) in topWindows) {
            val f0 = estimateWindowF0(pcm16k, winStart, diff, cmnd)
            if (f0 in 72f..315f) {
                f0Values.add(f0)
            }
        }
        if (f0Values.isEmpty()) {
            return VoiceAcousticHint(speechRateRatio = speechRateRatio)
        }

        f0Values.sort()
        val mid = f0Values.size / 2
        val medianF0 = if (f0Values.size % 2 == 0) {
            (f0Values[mid - 1] + f0Values[mid]) * 0.5f
        } else {
            f0Values[mid]
        }
        val inferredMale = when {
            medianF0 in 78f..156f -> true
            medianF0 in 178f..305f -> false
            else -> null
        }
        return VoiceAcousticHint(
            medianF0Hz = medianF0,
            inferredMale = inferredMale,
            speechRateRatio = speechRateRatio
        )
    }

    private fun estimateWindowF0(
        pcm: ShortArray,
        offset: Int,
        diff: FloatArray,
        cmnd: FloatArray
    ): Float {
        diff[0] = 0f
        cmnd[0] = 1f
        var runningSum = 0f
        for (tau in 1..MAX_LAG) {
            var d = 0f
            for (j in 0 until WINDOW_SIZE) {
                val delta = (pcm[offset + j] - pcm[offset + j + tau]) / 32768f
                d += delta * delta
            }
            diff[tau] = d
            runningSum += d
            cmnd[tau] = if (runningSum > 1e-8f) d * tau / runningSum else 1f
        }

        var chosenTau = -1
        for (tau in MIN_LAG..MAX_LAG) {
            if (cmnd[tau] < YIN_THRESHOLD) {
                var t = tau
                while (t + 1 <= MAX_LAG && cmnd[t + 1] < cmnd[t]) {
                    t++
                }
                chosenTau = t
                break
            }
        }
        if (chosenTau < 0) {
            var minVal = Float.MAX_VALUE
            for (tau in MIN_LAG..MAX_LAG) {
                if (cmnd[tau] < minVal) {
                    minVal = cmnd[tau]
                    chosenTau = tau
                }
            }
            if (minVal > 0.35f) return -1f
        }

        // Parabolic interpolation around chosenTau for sub-sample frequency precision.
        val betterTau = if (chosenTau in (MIN_LAG + 1) until MAX_LAG) {
            val s0 = cmnd[chosenTau - 1]
            val s1 = cmnd[chosenTau]
            val s2 = cmnd[chosenTau + 1]
            val denom = 2f * (2f * s1 - s2 - s0)
            if (kotlin.math.abs(denom) > 1e-6f) {
                (chosenTau + (s2 - s0) / denom).coerceIn(MIN_LAG.toFloat(), MAX_LAG.toFloat())
            } else {
                chosenTau.toFloat()
            }
        } else {
            chosenTau.toFloat()
        }
        return SAMPLE_RATE.toFloat() / betterTau
    }
}

/**
 * Rolling speaker-gender stabilizer to prevent single-line voice jumping during dubbing
 * when a speaker shouts, whispers, or hits noisy BGM frames.
 */
class RollingSpeakerGenderStabilizer {
    private var currentMale: Boolean? = null
    private var lastTimestampMs: Long = 0L
    private var pendingFlipMale: Boolean? = null
    private var pendingFlipCount: Int = 0
    private val f0History = ArrayDeque<Float>(5)

    fun reset() {
        currentMale = null
        lastTimestampMs = 0L
        pendingFlipMale = null
        pendingFlipCount = 0
        f0History.clear()
    }

    fun stabilize(rawMale: Boolean?, f0Hz: Float, timestampMs: Long): Boolean? {
        if (lastTimestampMs > 0L && timestampMs - lastTimestampMs > SCENE_CUT_RESET_MS) {
            f0History.clear()
            pendingFlipMale = null
            pendingFlipCount = 0
            currentMale = rawMale
            if (f0Hz in VALID_F0_MIN..VALID_F0_MAX) recordF0(f0Hz)
            lastTimestampMs = timestampMs
            return currentMale
        }
        lastTimestampMs = timestampMs

        if (rawMale == null) {
            return currentMale
        }
        if (currentMale == null) {
            currentMale = rawMale
            if (f0Hz in VALID_F0_MIN..VALID_F0_MAX) recordF0(f0Hz)
            pendingFlipCount = 0
            pendingFlipMale = null
            return currentMale
        }
        if (rawMale == currentMale) {
            pendingFlipCount = 0
            pendingFlipMale = null
            if (f0Hz in VALID_F0_MIN..VALID_F0_MAX) recordF0(f0Hz)
            return currentMale
        }

        // Different gender detected: allow instant flip on strong pitch jump (>= 48 Hz)
        val avgF0 = if (f0History.isNotEmpty()) f0History.average().toFloat() else 0f
        if (f0Hz in VALID_F0_MIN..VALID_F0_MAX && avgF0 > 0f && kotlin.math.abs(f0Hz - avgF0) >= INSTANT_FLIP_HZ) {
            currentMale = rawMale
            f0History.clear()
            recordF0(f0Hz)
            pendingFlipMale = null
            pendingFlipCount = 0
            return currentMale
        }

        // Otherwise require 2 consecutive utterances agreeing before switching voices
        if (pendingFlipMale == rawMale) {
            pendingFlipCount++
        } else {
            pendingFlipMale = rawMale
            pendingFlipCount = 1
        }
        if (pendingFlipCount >= 2) {
            currentMale = rawMale
            f0History.clear()
            if (f0Hz in VALID_F0_MIN..VALID_F0_MAX) recordF0(f0Hz)
            pendingFlipMale = null
            pendingFlipCount = 0
        }
        return currentMale
    }

    private fun recordF0(hz: Float) {
        f0History.addLast(hz)
        while (f0History.size > 5) f0History.removeFirst()
    }

    companion object {
        private const val SCENE_CUT_RESET_MS = 5_000L
        private const val INSTANT_FLIP_HZ = 48f
        private const val VALID_F0_MIN = 72f
        private const val VALID_F0_MAX = 315f
    }
}
