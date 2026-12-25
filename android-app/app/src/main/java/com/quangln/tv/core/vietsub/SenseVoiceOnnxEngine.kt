package com.quangln.tv.core.vietsub

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.os.SystemClock
import java.io.File
import java.nio.FloatBuffer
import java.nio.IntBuffer
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln

data class SenseVoiceTranscript(
    val text: String,
    val detectedLang: String,
    val emotionTag: String,
    val eventTag: String,
    val isValidSpeech: Boolean,
    val acousticHint: VoiceAcousticHint
)

/**
 * 4-layer anti-hallucination gate for offline ASR (SenseVoice/Whisper).
 */
object AsrHallucinationFilter {
    private val BOILERPLATE_SUBSTRINGS = listOf(
        "thank you for watching",
        "thanks for watching",
        "subtitles by",
        "amara.org",
        "subscribe to",
        "请不吝点赞",
        "订阅转发",
        "明镜与点点",
        "字幕由",
        "ご視聴ありがとう",
        "チャンネル登録",
        "구독과 좋아요",
        "시청해 주셔서 감사"
    )
    private val WORD_SPLIT_REGEX = Regex("\\s+")
    private val CJK_REPEAT_REGEX = Regex("([\\u4E00-\\u9FFF\\u3040-\\u30FF\\uAC00-\\uD7AF]{2,6})\\1{2,}")

    fun sanitize(rawText: String, durationMs: Long, eventTag: String): String? {
        var text = rawText.trim()
        if (text.isEmpty()) return null
        val lower = text.lowercase(Locale.ROOT)
        if ((eventTag.equals("<|BGM|>", true) || eventTag.equals("<|NOSPEECH|>", true)) && text.length <= 4) {
            return null
        }
        if (BOILERPLATE_SUBSTRINGS.any { it in lower }) {
            return null
        }

        // Collapse 3+ consecutive CJK repetitions
        text = CJK_REPEAT_REGEX.replace(text, "$1")

        // Collapse 3+ consecutive word/bigram repetitions
        val words = text.split(WORD_SPLIT_REGEX).filter { it.isNotBlank() }
        if (words.size >= 6) {
            var repeatCount = 0
            for (i in 2 until words.size) {
                if (words[i].equals(words[i - 1], true) && words[i].equals(words[i - 2], true)) {
                    repeatCount++
                }
            }
            if (repeatCount >= 2) return null
        }

        // Density check: reject impossible character bursts for very short audio clips
        val durSec = (durationMs / 1000f).coerceAtLeast(0.45f)
        val hasCjk = text.any { it.code in 0x3040..0x9FFF || it.code in 0xAC00..0xD7AF }
        val maxAllowed = if (hasCjk) (durSec * 14f + 6f) else (durSec * 28f + 12f)
        if (text.length > maxAllowed) {
            return null
        }
        return text.trim().ifBlank { null }
    }
}

/**
 * Deduplicates overlapping suffix/prefix words across consecutive Live TV chunks.
 */
class StreamingTranscriptStabilizer {
    private var previousText: String = ""

    fun reset() {
        previousText = ""
    }

    fun deduplicateAndCommit(currentRaw: String): String {
        val current = currentRaw.trim()
        if (current.isEmpty()) return ""
        val prev = previousText
        if (prev.isEmpty()) {
            previousText = current
            return current
        }

        val prevWords = prev.split(' ').filter { it.isNotBlank() }
        val curWords = current.split(' ').filter { it.isNotBlank() }
        val maxOverlap = minOf(prevWords.size, curWords.size, 6)
        var matched = 0
        for (k in maxOverlap downTo 1) {
            val tail = prevWords.subList(prevWords.size - k, prevWords.size)
            val head = curWords.subList(0, k)
            if (tail.zip(head).all { (a, b) -> a.equals(b, ignoreCase = true) }) {
                matched = k
                break
            }
        }

        previousText = current
        return if (matched > 0 && matched < curWords.size) {
            curWords.subList(matched, curWords.size).joinToString(" ")
        } else if (matched == curWords.size) {
            ""
        } else {
            current
        }
    }
}

/**
 * Stitches short unpunctuated fragments across adjacent Live TV / VOD chunks
 * so translators receive complete clauses instead of cut mid-sentence halves.
 */
class LiveSentenceStitcher {
    private var pendingFragment: String = ""
    private var lastUpdateMs: Long = 0L

    fun reset() {
        pendingFragment = ""
        lastUpdateMs = 0L
    }

    fun ingest(rawText: String, nowElapsedMs: Long): String {
        val clean = rawText.trim()
        if (clean.isEmpty()) return ""
        val prev = pendingFragment
        val hasTerminal = clean.last() in TERMINAL_CHARS
        val isCjk = clean.any { it.code in 0x3040..0x9FFF || it.code in 0xAC00..0xD7AF }

        val merged = if (
            prev.isNotEmpty() &&
            nowElapsedMs - lastUpdateMs <= STITCH_WINDOW_MS &&
            prev.last() !in TERMINAL_CHARS &&
            prev.length + clean.length <= MAX_STITCHED_CHARS
        ) {
            val prevIsCjk = prev.last().code in 0x3040..0x9FFF || prev.last().code in 0xAC00..0xD7AF
            if (prevIsCjk && isCjk) prev + clean else "$prev $clean"
        } else {
            clean
        }

        lastUpdateMs = nowElapsedMs
        val shortLimit = if (isCjk) 8 else 28
        pendingFragment = if (!hasTerminal && merged.length <= shortLimit) merged else ""
        return merged
    }

    companion object {
        private const val STITCH_WINDOW_MS = 950L
        private const val MAX_STITCHED_CHARS = 120
        private val TERMINAL_CHARS = charArrayOf('.', '?', '!', '。', '？', '！', '…')
    }
}

/**
 * Exact pure-Kotlin + ONNX Runtime implementation of sherpa-onnx SenseVoice-Small Int8:
 *   PCM 16k -> Kaldi 80-Mel Hamming Fbank -> LFR (window=7, shift=6) -> CMVN -> ONNX -> CTC Greedy Decode.
 * Zero API key, extracts language + emotion (<|HAPPY|>/<|SAD|>/<|ANGRY|>) + acoustic event (<|BGM|>/<|Laughter|>).
 */
class SenseVoiceOnnxEngine(private val modelManager: VietsubModelManager) {
    private val inferLock = Any()

    @Volatile
    private var session: OrtSession? = null
    private var env: OrtEnvironment? = null
    private var tokens: List<String> = emptyList()
    private var negMean: FloatArray = FloatArray(0)
    private var invStddev: FloatArray = FloatArray(0)
    private var lfrWindowSize: Int = 7
    private var lfrWindowShift: Int = 6
    private var normalizeSamples: Boolean = false
    private var blankId: Int = 0
    private var withItnId: Int = 14
    private var langToId: Map<String, Int> = mapOf(
        "auto" to 0, "zh" to 3, "en" to 4, "yue" to 7, "ja" to 11, "ko" to 12
    )
    private var lastUsedElapsedMs: Long = 0L

    private val melFilters: Array<FloatArray> by lazy { buildKaldiMelFilterBank() }
    private val hammingWindow: FloatArray by lazy {
        FloatArray(FRAME_LEN) { n ->
            (0.54 - 0.46 * cos(2.0 * PI * n / (FRAME_LEN - 1))).toFloat()
        }
    }

    val isModelAvailable: Boolean
        get() = modelManager.state.value.senseVoiceReady || (
            modelManager.senseVoiceModelFile().let { it.exists() && it.length() >= 100_000_000L } &&
                modelManager.senseVoiceTokensFile().let { it.exists() && it.length() >= 100_000L }
            )

    fun unloadIfIdle(idleMs: Long = 90_000L) {
        val last = lastUsedElapsedMs
        if (last <= 0L || session == null) return
        if (SystemClock.elapsedRealtime() - last >= idleMs) {
            release()
        }
    }

    fun release() {
        synchronized(this) {
            runCatching { session?.close() }
            session = null
            env = null
        }
    }

    fun transcribePcm16(
        pcm16k: ShortArray,
        langHint: String = "auto",
        useItn: Boolean = true,
        computeAcousticPitch: Boolean = true
    ): Result<SenseVoiceTranscript> = runCatching {
        if (pcm16k.size < SAMPLE_RATE / 5) {
            return@runCatching SenseVoiceTranscript("", "", "", "", false, VoiceAcousticHint())
        }
        val sess = ensureLoaded() ?: error("Chưa tải gói AI Offline SenseVoice-Small (~228 MB)")
        val ortEnv = env ?: error("ONNX Runtime chưa sẵn sàng")
        lastUsedElapsedMs = SystemClock.elapsedRealtime()

        val durationMs = (pcm16k.size.toLong() * 1000L) / SAMPLE_RATE
        val acoustic = if (computeAcousticPitch) {
            YinPitchGenderEstimator.analyzeUtterance(pcm16k)
        } else {
            VoiceAcousticHint()
        }

        synchronized(inferLock) {
            val fbank = computeKaldiFbank80(pcm16k, normalizeSamples)
            val lfr = applyLfr(fbank, NUM_MEL_BINS, lfrWindowSize, lfrWindowShift)
            if (lfr.isEmpty()) {
                return@synchronized SenseVoiceTranscript("", "", "", "", false, acoustic)
            }
            val featDim = NUM_MEL_BINS * lfrWindowSize
            applyCmvn(lfr, negMean, invStddev)
            val numFrames = lfr.size / featDim

            val langKey = langHint.trim().lowercase(Locale.US).ifBlank { "auto" }
            val langId = langToId[langKey] ?: langToId["auto"] ?: 0
            val textNormId = if (useItn) withItnId else (withItnId + 1)

            val xShape = longArrayOf(1L, numFrames.toLong(), featDim.toLong())
            val oneShape = longArrayOf(1L)

            OnnxTensor.createTensor(ortEnv, FloatBuffer.wrap(lfr), xShape).use { xTensor ->
                OnnxTensor.createTensor(ortEnv, IntBuffer.wrap(intArrayOf(numFrames)), oneShape).use { xLenTensor ->
                    OnnxTensor.createTensor(ortEnv, IntBuffer.wrap(intArrayOf(langId)), oneShape).use { langTensor ->
                        OnnxTensor.createTensor(ortEnv, IntBuffer.wrap(intArrayOf(textNormId)), oneShape).use { tnTensor ->
                            val inputMap = mapOf(
                                "x" to xTensor,
                                "x_length" to xLenTensor,
                                "language" to langTensor,
                                "text_norm" to tnTensor
                            )
                            sess.run(inputMap).use { result ->
                                val outTensor = result[0] as? OnnxTensor
                                    ?: error("Output tensor rỗng từ SenseVoice")
                                val shape = outTensor.info.shape
                                val seqLen = shape.getOrNull(1)?.toInt() ?: (numFrames + 4)
                                val vocab = shape.getOrNull(2)?.toInt() ?: tokens.size
                                val fb = outTensor.floatBuffer
                                val decodedIds = ctcGreedyDecode(fb, seqLen, vocab, blankId)

                                val detectedLang = decodedIds.getOrNull(0)?.let(::tokenOf).orEmpty()
                                val emotionTag = decodedIds.getOrNull(1)?.let(::tokenOf).orEmpty()
                                val eventTag = decodedIds.getOrNull(2)?.let(::tokenOf).orEmpty()

                                val textStart = if (decodedIds.size >= 4) 4 else 0
                                val rawText = buildString {
                                    for (i in textStart until decodedIds.size) {
                                        append(tokenOf(decodedIds[i]))
                                    }
                                }.replace('\u2581', ' ').replace(MULTI_SPACE_REGEX, " ").trim()

                                val cleanText = AsrHallucinationFilter.sanitize(rawText, durationMs, eventTag)
                                SenseVoiceTranscript(
                                    text = cleanText.orEmpty(),
                                    detectedLang = detectedLang.trim('<', '|', '>'),
                                    emotionTag = emotionTag,
                                    eventTag = eventTag,
                                    isValidSpeech = !cleanText.isNullOrBlank(),
                                    acousticHint = acoustic
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    private fun tokenOf(id: Int): String = if (id in tokens.indices) tokens[id] else ""

    private fun ensureLoaded(): OrtSession? {
        session?.let { return it }
        if (!isModelAvailable) return null
        return synchronized(this) {
            session?.let { return it }
            val tokList = loadTokensFile(modelManager.senseVoiceTokensFile())
            if (tokList.isEmpty()) return@synchronized null

            val ortEnv = OrtEnvironment.getEnvironment()
            val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(2)
            val threads = if (modelManager.state.value.isLowRamDevice) 2 else (cores / 2).coerceIn(2, 4)
            val opts = OrtSession.SessionOptions().apply {
                setIntraOpNumThreads(threads)
                setInterOpNumThreads(1)
                setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
            }
            val loaded = ortEnv.createSession(modelManager.senseVoiceModelFile().absolutePath, opts)
            val meta = loaded.metadata.customMetadata

            lfrWindowSize = meta["lfr_window_size"]?.toIntOrNull()?.coerceAtLeast(1) ?: 7
            lfrWindowShift = meta["lfr_window_shift"]?.toIntOrNull()?.coerceAtLeast(1) ?: 6
            normalizeSamples = meta["normalize_samples"] == "1"
            blankId = meta["blank_id"]?.toIntOrNull() ?: 0
            withItnId = meta["with_itn"]?.toIntOrNull() ?: 14
            negMean = parseFloatList(meta["neg_mean"])
            invStddev = parseFloatList(meta["inv_stddev"])
            langToId = buildMap {
                put("auto", meta["lang_auto"]?.toIntOrNull() ?: 0)
                put("zh", meta["lang_zh"]?.toIntOrNull() ?: 3)
                put("en", meta["lang_en"]?.toIntOrNull() ?: 4)
                put("yue", meta["lang_yue"]?.toIntOrNull() ?: 7)
                put("ja", meta["lang_ja"]?.toIntOrNull() ?: 11)
                put("ko", meta["lang_ko"]?.toIntOrNull() ?: 12)
            }
            tokens = tokList
            env = ortEnv
            session = loaded
            loaded
        }
    }

    private fun loadTokensFile(file: File): List<String> {
        if (!file.exists()) return emptyList()
        val entries = mutableListOf<Pair<Int, String>>()
        file.forEachLine(Charsets.UTF_8) { line ->
            val trimmed = line.trimEnd('\r', '\n')
            if (trimmed.isEmpty()) return@forEachLine
            val lastSpace = trimmed.lastIndexOf(' ')
            if (lastSpace <= 0) return@forEachLine
            val tok = trimmed.substring(0, lastSpace)
            val id = trimmed.substring(lastSpace + 1).trim().toIntOrNull() ?: return@forEachLine
            entries.add(id to tok)
        }
        if (entries.isEmpty()) return emptyList()
        val maxId = entries.maxOf { it.first }
        val table = MutableList(maxId + 1) { "" }
        for ((id, tok) in entries) {
            if (id in table.indices) table[id] = tok
        }
        return table
    }

    private fun parseFloatList(raw: String?): FloatArray {
        if (raw.isNullOrBlank()) return FloatArray(0)
        return raw.split(',')
            .mapNotNull { it.trim().toFloatOrNull() }
            .toFloatArray()
    }

    private fun computeKaldiFbank80(pcm16k: ShortArray, normalize: Boolean): FloatArray {
        if (pcm16k.size < FRAME_LEN) return FloatArray(0)
        val numFrames = 1 + (pcm16k.size - FRAME_LEN) / FRAME_SHIFT
        val out = FloatArray(numFrames * NUM_MEL_BINS)
        val re = FloatArray(FFT_SIZE)
        val im = FloatArray(FFT_SIZE)
        val frame = FloatArray(FRAME_LEN)
        val scale = if (normalize) 1f / 32768f else 1f
        val powerLen = FFT_SIZE / 2 + 1
        val power = FloatArray(powerLen)

        for (f in 0 until numFrames) {
            val base = f * FRAME_SHIFT
            var mean = 0f
            for (n in 0 until FRAME_LEN) {
                val v = pcm16k[base + n] * scale
                frame[n] = v
                mean += v
            }
            mean /= FRAME_LEN.toFloat()

            // Remove DC offset, apply pre-emphasis (0.97) and Hamming window.
            var prev = frame[0] - mean
            re[0] = (prev * (1f - PREEMPH)) * hammingWindow[0]
            im[0] = 0f
            for (n in 1 until FRAME_LEN) {
                val cur = frame[n] - mean
                re[n] = (cur - PREEMPH * prev) * hammingWindow[n]
                im[n] = 0f
                prev = cur
            }
            for (n in FRAME_LEN until FFT_SIZE) {
                re[n] = 0f
                im[n] = 0f
            }

            FftMath.fftInPlace(re, im, inverse = false)
            for (k in 0 until powerLen) {
                val rk = re[k]
                val ik = im[k]
                power[k] = rk * rk + ik * ik
            }

            val outOffset = f * NUM_MEL_BINS
            for (m in 0 until NUM_MEL_BINS) {
                val weights = melFilters[m]
                var energy = 0f
                for (k in 0 until powerLen) {
                    energy += weights[k] * power[k]
                }
                out[outOffset + m] = ln(energy.coerceAtLeast(1.1920929e-7f))
            }
        }
        return out
    }

    private fun buildKaldiMelFilterBank(): Array<FloatArray> {
        val powerLen = FFT_SIZE / 2 + 1
        val melLow = 1127.0 * ln(1.0 + 20.0 / 700.0)
        val melHigh = 1127.0 * ln(1.0 + 8000.0 / 700.0)
        val melDelta = (melHigh - melLow) / (NUM_MEL_BINS + 1)
        val binFreqWidth = SAMPLE_RATE.toDouble() / FFT_SIZE

        return Array(NUM_MEL_BINS) { bin ->
            val leftMel = melLow + bin * melDelta
            val centerMel = melLow + (bin + 1) * melDelta
            val rightMel = melLow + (bin + 2) * melDelta
            FloatArray(powerLen) { k ->
                val freq = k * binFreqWidth
                val mel = 1127.0 * ln(1.0 + freq / 700.0)
                val upSlope = (mel - leftMel) / (centerMel - leftMel)
                val downSlope = (rightMel - mel) / (rightMel - centerMel)
                minOf(upSlope, downSlope).coerceAtLeast(0.0).toFloat()
            }
        }
    }

    private fun applyCmvn(feats: FloatArray, negMean: FloatArray, invStd: FloatArray) {
        if (negMean.isEmpty() || invStd.size != negMean.size) return
        val dim = negMean.size
        if (feats.size % dim != 0) return
        var i = 0
        while (i < feats.size) {
            for (d in 0 until dim) {
                feats[i + d] = (feats[i + d] + negMean[d]) * invStd[d]
            }
            i += dim
        }
    }

    private fun ctcGreedyDecode(fb: FloatBuffer, seqLen: Int, vocab: Int, blank: Int): List<Int> {
        if (seqLen <= 0 || vocab <= 0) return emptyList()
        val out = mutableListOf<Int>()
        var prevId = -1
        var rowOffset = 0
        val total = fb.remaining()
        for (t in 0 until seqLen) {
            if (rowOffset + vocab > total) break
            var bestId = 0
            var bestVal = Float.NEGATIVE_INFINITY
            for (v in 0 until vocab) {
                val valV = fb.get(rowOffset + v)
                if (valV > bestVal) {
                    bestVal = valV
                    bestId = v
                }
            }
            if (bestId != blank && bestId != prevId) {
                out.add(bestId)
            }
            prevId = bestId
            rowOffset += vocab
        }
        return out
    }

    companion object {
        private const val SAMPLE_RATE = PcmWavCodec.SAMPLE_RATE_16K
        private const val FRAME_LEN = 400 // 25ms
        private const val FRAME_SHIFT = 160 // 10ms
        private const val FFT_SIZE = 512
        private const val NUM_MEL_BINS = 80
        private const val PREEMPH = 0.97f
        private val MULTI_SPACE_REGEX = Regex("\\s+")

        /**
         * Exact match to sherpa-onnx/csrc/lfr.cc with edge-clamped left/right context padding.
         */
        fun applyLfr(input: FloatArray, inputDim: Int, windowSize: Int, windowShift: Int): FloatArray {
            if (input.isEmpty() || inputDim <= 0 || windowSize <= 0 || windowShift <= 0) return FloatArray(0)
            if (input.size % inputDim != 0) return FloatArray(0)
            val inputFrames = input.size / inputDim
            val outputFrames = 1 + (inputFrames - 1) / windowShift
            val outputDim = inputDim * windowSize
            val output = FloatArray(outputFrames * outputDim)
            val leftContext = (windowSize - 1) / 2

            var dstOffset = 0
            for (i in 0 until outputFrames) {
                val center = i * windowShift
                for (j in 0 until windowSize) {
                    val srcFrame = (center - leftContext + j).coerceIn(0, inputFrames - 1)
                    System.arraycopy(input, srcFrame * inputDim, output, dstOffset, inputDim)
                    dstOffset += inputDim
                }
            }
            return output
        }
    }
}
