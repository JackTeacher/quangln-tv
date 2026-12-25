package com.quangln.tv.core.vietsub

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.os.SystemClock
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.FloatBuffer
import java.nio.LongBuffer
import java.util.Base64
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.sin

/**
 * Pure-Kotlin + ONNX Runtime implementation of sherpa-onnx Whisper (Base/Small Int8, 99 languages).
 * Supports Thai, French, Spanish, Russian, German, Portuguese, Indonesian, Arabic, Hindi, etc. (0 API key).
 * Follows offline-whisper-model.cc + offline-whisper-greedy-search-decoder.cc exactly.
 */
class WhisperOnnxEngine(private val modelManager: VietsubModelManager) {
    private val lock = Any()

    @Volatile
    private var activePack: OnDeviceAsrPackId? = null
    private var env: OrtEnvironment? = null
    private var encSess: OrtSession? = null
    private var decSess: OrtSession? = null
    private var tokenBytes: List<ByteArray> = emptyList()
    private var lastUsedElapsedMs: Long = 0L

    private var nMels = 80
    private var nTextLayer = 6
    private var nTextCtx = 448
    private var nTextState = 512
    private var sotId = 50258
    private var eotId = 50257
    private var transcribeId = 50359
    private var noTimestampsId = 50363
    private var timestampBegin = 50364
    private var isMultilingual = true
    private var lang2Id: Map<String, Int> = emptyMap()
    private var id2Lang: Map<Int, String> = emptyMap()
    private var allLangIds: IntArray = IntArray(0)

    fun isPackAvailable(pack: OnDeviceAsrPackId): Boolean =
        (pack == OnDeviceAsrPackId.WHISPER_BASE || pack == OnDeviceAsrPackId.WHISPER_SMALL) &&
            modelManager.isPackReady(pack)

    fun unloadIfIdle(idleMs: Long = 75_000L) {
        val last = lastUsedElapsedMs
        if (last <= 0L || encSess == null) return
        if (SystemClock.elapsedRealtime() - last >= idleMs) {
            release()
        }
    }

    fun release() {
        synchronized(lock) {
            runCatching { encSess?.close() }
            runCatching { decSess?.close() }
            encSess = null
            decSess = null
            env = null
            activePack = null
            tokenBytes = emptyList()
        }
    }

    fun transcribePcm16(
        pcm16k: ShortArray,
        pack: OnDeviceAsrPackId = OnDeviceAsrPackId.WHISPER_BASE,
        langHint: String = "auto",
        computeAcousticPitch: Boolean = false
    ): Result<SenseVoiceTranscript> = runCatching {
        if (pcm16k.size < SAMPLE_RATE / 5) {
            return@runCatching SenseVoiceTranscript("", "", "", "", false, VoiceAcousticHint())
        }
        val durationMs = (pcm16k.size.toLong() * 1000L) / SAMPLE_RATE
        val acoustic = if (computeAcousticPitch) {
            YinPitchGenderEstimator.analyzeUtterance(pcm16k)
        } else {
            VoiceAcousticHint()
        }

        synchronized(lock) {
            ensureLoadedLocked(pack)
            val ortEnv = env ?: error("ONNX Runtime chưa sẵn sàng")
            val enc = encSess ?: error("Whisper encoder chưa sẵn sàng")
            val dec = decSess ?: error("Whisper decoder chưa sẵn sàng")
            lastUsedElapsedMs = SystemClock.elapsedRealtime()

            val encInName = enc.inputNames.first()
            val decInNames = dec.inputNames.toList()

            val (melTransposed, realFrames) = computeWhisperMel80(pcm16k, targetFrames = WHISPER_TARGET_FRAMES)
            val (crossK, crossKShape, crossV, crossVShape) = OnnxTensor.createTensor(
                ortEnv,
                FloatBuffer.wrap(melTransposed),
                longArrayOf(1L, nMels.toLong(), WHISPER_TARGET_FRAMES.toLong())
            ).use { melTensor ->
                enc.run(mapOf(encInName to melTensor)).use { encRes ->
                    val kPair = copyFloatTensor(encRes[0] as OnnxTensor)
                    val vPair = copyFloatTensor(encRes[1] as OnnxTensor)
                    Quad(kPair.first, kPair.second, vPair.first, vPair.second)
                }
            }

            val kvShape = longArrayOf(nTextLayer.toLong(), 1L, nTextCtx.toLong(), nTextState.toLong())
            val kvSize = (nTextLayer * nTextCtx * nTextState)

            // Language resolution: explicit hint or 1-step SOT language detection
            val normLang = normalizeLangCode(langHint)
            val resolvedLangId = when {
                !isMultilingual -> lang2Id["en"] ?: 50259
                normLang.isNotEmpty() && lang2Id.containsKey(normLang) -> lang2Id.getValue(normLang)
                else -> detectLanguageId(ortEnv, dec, decInNames, crossK, crossKShape, crossV, crossVShape, kvShape, kvSize)
            }
            val detectedLangCode = id2Lang[resolvedLangId].orEmpty().ifBlank { normLang.ifBlank { "auto" } }

            val initialTokens = if (isMultilingual) {
                longArrayOf(
                    sotId.toLong(),
                    resolvedLangId.toLong(),
                    transcribeId.toLong(),
                    noTimestampsId.toLong()
                )
            } else {
                longArrayOf(sotId.toLong(), noTimestampsId.toLong())
            }

            var selfK = FloatArray(kvSize)
            var selfV = FloatArray(kvSize)
            var offsetVal = 0L
            var nextTokenId: Int
            val predictedIds = mutableListOf<Int>()

            run {
                val (logits, outK, outV) = runDecoderStep(
                    ortEnv, dec, decInNames,
                    tokens = initialTokens,
                    selfK = selfK, selfV = selfV, kvShape = kvShape,
                    crossK = crossK, crossKShape = crossKShape,
                    crossV = crossV, crossVShape = crossVShape,
                    offset = offsetVal
                )
                selfK = outK.first
                selfV = outV.first
                nextTokenId = argmaxLastLogits(logits.first, logits.second)
                offsetVal = initialTokens.size.toLong()
            }

            val maxDecodeSteps = ((realFrames / 100.0) * 6.0).toInt().coerceIn(16, (nTextCtx / 2).coerceAtLeast(32))
            for (step in 0 until maxDecodeSteps) {
                if (nextTokenId == eotId || nextTokenId < 0) break
                if (nextTokenId < timestampBegin) {
                    predictedIds.add(nextTokenId)
                    if (hasGreedyRepetitionLoop(predictedIds)) {
                        trimRepeatedTail(predictedIds)
                        break
                    }
                }
                if (offsetVal >= nTextCtx - 1) break

                val (logits, outK, outV) = runDecoderStep(
                    ortEnv, dec, decInNames,
                    tokens = longArrayOf(nextTokenId.toLong()),
                    selfK = selfK, selfV = selfV, kvShape = kvShape,
                    crossK = crossK, crossKShape = crossKShape,
                    crossV = crossV, crossVShape = crossVShape,
                    offset = offsetVal
                )
                selfK = outK.first
                selfV = outV.first
                nextTokenId = argmaxLastLogits(logits.first, logits.second)
                offsetVal += 1L
            }

            val rawText = decodeWhisperTokenBytes(predictedIds, tokenBytes, eotId, timestampBegin)
            val cleanText = AsrHallucinationFilter.sanitize(rawText, durationMs, "")
            SenseVoiceTranscript(
                text = cleanText.orEmpty(),
                detectedLang = detectedLangCode,
                emotionTag = "",
                eventTag = "",
                isValidSpeech = !cleanText.isNullOrBlank(),
                acousticHint = acoustic
            )
        }
    }

    private fun detectLanguageId(
        ortEnv: OrtEnvironment,
        dec: OrtSession,
        decInNames: List<String>,
        crossK: FloatArray,
        crossKShape: LongArray,
        crossV: FloatArray,
        crossVShape: LongArray,
        kvShape: LongArray,
        kvSize: Int
    ): Int {
        if (allLangIds.isEmpty()) return lang2Id["en"] ?: 50259
        val (logits, _, _) = runDecoderStep(
            ortEnv, dec, decInNames,
            tokens = longArrayOf(sotId.toLong()),
            selfK = FloatArray(kvSize),
            selfV = FloatArray(kvSize),
            kvShape = kvShape,
            crossK = crossK, crossKShape = crossKShape,
            crossV = crossV, crossVShape = crossVShape,
            offset = 0L
        )
        val arr = logits.first
        var bestId = lang2Id["en"] ?: allLangIds[0]
        var bestScore = Float.NEGATIVE_INFINITY
        for (id in allLangIds) {
            if (id in arr.indices && arr[id] > bestScore) {
                bestScore = arr[id]
                bestId = id
            }
        }
        return bestId
    }

    private fun runDecoderStep(
        ortEnv: OrtEnvironment,
        dec: OrtSession,
        decInNames: List<String>,
        tokens: LongArray,
        selfK: FloatArray,
        selfV: FloatArray,
        kvShape: LongArray,
        crossK: FloatArray,
        crossKShape: LongArray,
        crossV: FloatArray,
        crossVShape: LongArray,
        offset: Long
    ): Triple<Pair<FloatArray, LongArray>, Pair<FloatArray, LongArray>, Pair<FloatArray, LongArray>> {
        OnnxTensor.createTensor(ortEnv, LongBuffer.wrap(tokens), longArrayOf(1L, tokens.size.toLong())).use { tokT ->
            OnnxTensor.createTensor(ortEnv, FloatBuffer.wrap(selfK), kvShape).use { skT ->
                OnnxTensor.createTensor(ortEnv, FloatBuffer.wrap(selfV), kvShape).use { svT ->
                    OnnxTensor.createTensor(ortEnv, FloatBuffer.wrap(crossK), crossKShape).use { ckT ->
                        OnnxTensor.createTensor(ortEnv, FloatBuffer.wrap(crossV), crossVShape).use { cvT ->
                            OnnxTensor.createTensor(ortEnv, LongBuffer.wrap(longArrayOf(offset)), longArrayOf(1L)).use { offT ->
                                val inputs = linkedMapOf(
                                    decInNames[0] to tokT,
                                    decInNames[1] to skT,
                                    decInNames[2] to svT,
                                    decInNames[3] to ckT,
                                    decInNames[4] to cvT,
                                    decInNames[5] to offT
                                )
                                dec.run(inputs).use { res ->
                                    return Triple(
                                        copyFloatTensor(res[0] as OnnxTensor),
                                        copyFloatTensor(res[1] as OnnxTensor),
                                        copyFloatTensor(res[2] as OnnxTensor)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun ensureLoadedLocked(pack: OnDeviceAsrPackId) {
        if (activePack == pack && encSess != null) return
        release()
        if (!isPackAvailable(pack)) {
            error("Chưa tải gói ${pack.displayName} (~${pack.sizeMb} MB)")
        }
        val prefix = if (pack == OnDeviceAsrPackId.WHISPER_SMALL) "small" else "base"
        val dir = modelManager.packDir(pack)
        val tokList = loadBase64TokensFile(File(dir, "$prefix-tokens.txt"))
        if (tokList.isEmpty()) error("Tệp tokens Whisper-$prefix không hợp lệ")

        val ortEnv = OrtEnvironment.getEnvironment()
        val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(2)
        val threads = if (modelManager.state.value.isLowRamDevice) 2 else (cores / 2).coerceIn(2, 4)
        val opts = OrtSession.SessionOptions().apply {
            setIntraOpNumThreads(threads)
            setInterOpNumThreads(1)
            setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
        }

        val enc = ortEnv.createSession(File(dir, "$prefix-encoder.int8.onnx").absolutePath, opts)
        val dec = ortEnv.createSession(File(dir, "$prefix-decoder.int8.onnx").absolutePath, opts)
        val meta = enc.metadata.customMetadata

        nMels = meta["n_mels"]?.toIntOrNull() ?: 80
        nTextLayer = meta["n_text_layer"]?.toIntOrNull() ?: 6
        nTextCtx = meta["n_text_ctx"]?.toIntOrNull() ?: 448
        nTextState = meta["n_text_state"]?.toIntOrNull() ?: 512
        sotId = meta["sot"]?.toIntOrNull() ?: 50258
        eotId = meta["eot"]?.toIntOrNull() ?: 50257
        transcribeId = meta["transcribe"]?.toIntOrNull() ?: 50359
        noTimestampsId = meta["no_timestamps"]?.toIntOrNull() ?: 50363
        timestampBegin = noTimestampsId + 1
        isMultilingual = meta["is_multilingual"] != "0"

        val langIdsList = parseCsvInts(meta["all_language_tokens"])
        val langCodesList = meta["all_language_codes"]
            ?.split(',')
            ?.map { it.trim().lowercase(Locale.ROOT) }
            ?.filter { it.isNotEmpty() }
            .orEmpty()
        if (langIdsList.size == langCodesList.size && langIdsList.isNotEmpty()) {
            val l2i = LinkedHashMap<String, Int>(langIdsList.size)
            val i2l = LinkedHashMap<Int, String>(langIdsList.size)
            for (i in langIdsList.indices) {
                l2i[langCodesList[i]] = langIdsList[i]
                i2l[langIdsList[i]] = langCodesList[i]
            }
            lang2Id = l2i
            id2Lang = i2l
            allLangIds = langIdsList.toIntArray()
        }

        tokenBytes = tokList
        env = ortEnv
        encSess = enc
        decSess = dec
        activePack = pack
    }

    private fun copyFloatTensor(tensor: OnnxTensor): Pair<FloatArray, LongArray> {
        val shape = tensor.info.shape.clone()
        val fb = tensor.floatBuffer
        val pos = fb.position()
        val out = FloatArray(fb.remaining())
        fb.get(out)
        fb.position(pos)
        return out to shape
    }

    private fun argmaxLastLogits(arr: FloatArray, shape: LongArray): Int {
        val vocab = shape.lastOrNull()?.toInt() ?: return eotId
        val seq = if (shape.size >= 3) shape[1].toInt().coerceAtLeast(1) else 1
        val offset = (seq - 1) * vocab
        if (offset + vocab > arr.size) return eotId
        var bestId = eotId
        var bestVal = Float.NEGATIVE_INFINITY
        for (v in 0 until vocab) {
            val valV = arr[offset + v]
            if (valV > bestVal) {
                bestVal = valV
                bestId = v
            }
        }
        return bestId
    }

    private fun parseCsvInts(raw: String?): List<Int> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split(',').mapNotNull { it.trim().toIntOrNull() }
    }

    private fun normalizeLangCode(hint: String): String {
        val low = hint.trim().lowercase(Locale.ROOT)
        return when {
            low.isEmpty() || low == "auto" -> ""
            low == "yue" -> "zh"
            low.contains('-') -> low.substringBefore('-')
            else -> low
        }
    }

    private fun loadBase64TokensFile(file: File): List<ByteArray> {
        if (!file.exists()) return emptyList()
        val decoder = Base64.getDecoder()
        val entries = mutableListOf<Pair<Int, ByteArray>>()
        file.forEachLine(Charsets.UTF_8) { line ->
            val trimmed = line.trimEnd('\r', '\n')
            if (trimmed.isEmpty()) return@forEachLine
            val space = trimmed.lastIndexOf(' ')
            if (space <= 0) return@forEachLine
            val b64 = trimmed.substring(0, space)
            val id = trimmed.substring(space + 1).trim().toIntOrNull() ?: return@forEachLine
            val bytes = runCatching { decoder.decode(b64) }.getOrDefault(ByteArray(0))
            entries.add(id to bytes)
        }
        if (entries.isEmpty()) return emptyList()
        val maxId = entries.maxOf { it.first }
        val table = MutableList(maxId + 1) { ByteArray(0) }
        entries.forEach { (id, bytes) -> if (id in table.indices) table[id] = bytes }
        return table
    }

    private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

    companion object {
        private const val SAMPLE_RATE = PcmWavCodec.SAMPLE_RATE_16K
        private const val N_FFT = 400
        private const val HOP_LENGTH = 160
        private const val N_MELS = 80
        private const val NUM_FREQ_BINS = N_FFT / 2 + 1 // 201
        private const val WHISPER_TARGET_FRAMES = 3000
        private val MULTI_SPACE_REGEX = Regex("\\s+")

        private const val BLUESTEIN_M = 1024

        private val HANN_WINDOW: FloatArray by lazy {
            FloatArray(N_FFT) { n ->
                (0.5 * (1.0 - cos(2.0 * PI * n / N_FFT))).toFloat()
            }
        }

        private val CHIRP_RE: FloatArray by lazy {
            FloatArray(N_FFT) { n ->
                cos(PI * n * n / N_FFT).toFloat()
            }
        }

        private val CHIRP_IM: FloatArray by lazy {
            FloatArray(N_FFT) { n ->
                sin(PI * n * n / N_FFT).toFloat()
            }
        }

        private val BLUESTEIN_KERNEL_FFT: Pair<FloatArray, FloatArray> by lazy {
            val bRe = FloatArray(BLUESTEIN_M)
            val bIm = FloatArray(BLUESTEIN_M)
            bRe[0] = 1f
            for (n in 1 until N_FFT) {
                val c = CHIRP_RE[n]
                val s = CHIRP_IM[n]
                bRe[n] = c
                bIm[n] = s
                bRe[BLUESTEIN_M - n] = c
                bIm[BLUESTEIN_M - n] = s
            }
            FftMath.fftInPlace(bRe, bIm, inverse = false)
            bRe to bIm
        }

        // Exact Slaney-scale 80-Mel filterbank matching OpenAI Whisper / librosa
        private val WHISPER_MEL_FILTERS: Array<FloatArray> by lazy {
            val fMin = 0.0
            val fMax = 8000.0
            fun hzToMel(f: Double): Double {
                val fSp = 200.0 / 3.0
                val minLogHz = 1000.0
                val minLogMel = minLogHz / fSp
                val logStep = kotlin.math.ln(6.4) / 27.0
                return if (f >= minLogHz) minLogMel + kotlin.math.ln(f / minLogHz) / logStep else f / fSp
            }
            fun melToHz(m: Double): Double {
                val fSp = 200.0 / 3.0
                val minLogHz = 1000.0
                val minLogMel = minLogHz / fSp
                val logStep = kotlin.math.ln(6.4) / 27.0
                return if (m >= minLogMel) minLogHz * kotlin.math.exp(logStep * (m - minLogMel)) else fSp * m
            }
            val melLow = hzToMel(fMin)
            val melHigh = hzToMel(fMax)
            val melPts = DoubleArray(N_MELS + 2) { i ->
                melToHz(melLow + (melHigh - melLow) * i / (N_MELS + 1))
            }
            val binHz = SAMPLE_RATE.toDouble() / N_FFT
            Array(N_MELS) { m ->
                val fLeft = melPts[m]
                val fCenter = melPts[m + 1]
                val fRight = melPts[m + 2]
                val enorm = 2.0 / (fRight - fLeft)
                FloatArray(NUM_FREQ_BINS) { k ->
                    val freq = k * binHz
                    val up = (freq - fLeft) / (fCenter - fLeft)
                    val down = (fRight - freq) / (fRight - fCenter)
                    (minOf(up, down).coerceAtLeast(0.0) * enorm).toFloat()
                }
            }
        }

        /**
         * Computes Whisper's exact log-Mel spectrogram transposed to `[1, 80, targetFrames]`.
         * Returns `(melTransposed, realNumFrames)`.
         */
        internal fun computeWhisperMel80(
            pcm16k: ShortArray,
            targetFrames: Int = WHISPER_TARGET_FRAMES
        ): Pair<FloatArray, Int> {
            val maxSamples = minOf(pcm16k.size, SAMPLE_RATE * 29)
            val realFrames = (maxSamples / HOP_LENGTH).coerceIn(1, targetFrames)
            val pad = N_FFT / 2
            val padded = FloatArray(maxSamples + 2 * pad)
            for (i in 0 until maxSamples) {
                padded[pad + i] = pcm16k[i] / 32768f
            }
            // Reflect padding at start and end
            for (i in 0 until pad) {
                val srcLeft = (pad - i).coerceIn(0, maxSamples - 1)
                padded[i] = pcm16k[srcLeft] / 32768f
                val srcRight = (maxSamples - 2 - i).coerceIn(0, maxSamples - 1)
                padded[pad + maxSamples + i] = pcm16k[srcRight] / 32768f
            }

            val melFrameMajor = FloatArray(realFrames * N_MELS)
            val power = FloatArray(NUM_FREQ_BINS)
            val aRe = FloatArray(BLUESTEIN_M)
            val aIm = FloatArray(BLUESTEIN_M)
            val (kbRe, kbIm) = BLUESTEIN_KERNEL_FFT
            var maxLogMel = Float.NEGATIVE_INFINITY

            for (f in 0 until realFrames) {
                val base = f * HOP_LENGTH
                aRe.fill(0f)
                aIm.fill(0f)
                for (n in 0 until N_FFT) {
                    val w = padded[base + n] * HANN_WINDOW[n]
                    aRe[n] = w * CHIRP_RE[n]
                    aIm[n] = -w * CHIRP_IM[n]
                }
                FftMath.fftInPlace(aRe, aIm, inverse = false)
                for (i in 0 until BLUESTEIN_M) {
                    val ar = aRe[i]
                    val ai = aIm[i]
                    val br = kbRe[i]
                    val bi = kbIm[i]
                    aRe[i] = ar * br - ai * bi
                    aIm[i] = ar * bi + ai * br
                }
                FftMath.fftInPlace(aRe, aIm, inverse = true)
                for (k in 0 until NUM_FREQ_BINS) {
                    val c = CHIRP_RE[k]
                    val s = CHIRP_IM[k]
                    val re = aRe[k] * c + aIm[k] * s
                    val im = aIm[k] * c - aRe[k] * s
                    power[k] = re * re + im * im
                }
                val fOff = f * N_MELS
                for (m in 0 until N_MELS) {
                    val weights = WHISPER_MEL_FILTERS[m]
                    var e = 0f
                    for (k in 0 until NUM_FREQ_BINS) {
                        e += weights[k] * power[k]
                    }
                    val logE = log10(max(e.toDouble(), 1e-10)).toFloat()
                    melFrameMajor[fOff + m] = logE
                    if (logE > maxLogMel) maxLogMel = logE
                }
            }

            // Clamp >= max - 8.0, pad silent tail with normalized floor (NOT 0.0f!), scale (x + 4.0) / 4.0
            val floorVal = maxLogMel - 8.0f
            val padNormalized = (floorVal + 4.0f) / 4.0f
            val transposed = FloatArray(N_MELS * targetFrames) { padNormalized }
            for (f in 0 until realFrames) {
                val fOff = f * N_MELS
                for (m in 0 until N_MELS) {
                    val clamped = max(melFrameMajor[fOff + m], floorVal)
                    transposed[m * targetFrames + f] = (clamped + 4.0f) / 4.0f
                }
            }
            return transposed to realFrames
        }

        /**
         * Detects degenerate greedy decoding loops (4x 1-token, 3x 2-token, or 3x 3-token repeats).
         */
        internal fun hasGreedyRepetitionLoop(tokens: List<Int>): Boolean {
            val n = tokens.size
            if (n >= 4 && tokens[n - 1] == tokens[n - 2] && tokens[n - 2] == tokens[n - 3] && tokens[n - 3] == tokens[n - 4]) {
                return true
            }
            if (n >= 6 &&
                tokens[n - 1] == tokens[n - 3] && tokens[n - 3] == tokens[n - 5] &&
                tokens[n - 2] == tokens[n - 4] && tokens[n - 4] == tokens[n - 6]
            ) {
                return true
            }
            if (n >= 9) {
                var ok = true
                for (i in 0 until 3) {
                    if (tokens[n - 1 - i] != tokens[n - 4 - i] || tokens[n - 4 - i] != tokens[n - 7 - i]) {
                        ok = false
                        break
                    }
                }
                if (ok) return true
            }
            return false
        }

        /**
         * Trims repeated trailing token units, leaving at most 1 copy of the repeating unit.
         */
        internal fun trimRepeatedTail(tokens: MutableList<Int>) {
            val n = tokens.size
            if (n >= 9) {
                var match3 = true
                for (i in 0 until 3) {
                    if (tokens[n - 1 - i] != tokens[n - 4 - i] || tokens[n - 4 - i] != tokens[n - 7 - i]) {
                        match3 = false
                        break
                    }
                }
                if (match3) {
                    repeat(6) { tokens.removeAt(tokens.lastIndex) }
                    return
                }
            }
            if (n >= 6 &&
                tokens[n - 1] == tokens[n - 3] && tokens[n - 3] == tokens[n - 5] &&
                tokens[n - 2] == tokens[n - 4] && tokens[n - 4] == tokens[n - 6]
            ) {
                repeat(4) { tokens.removeAt(tokens.lastIndex) }
                return
            }
            if (n >= 4 && tokens[n - 1] == tokens[n - 2] && tokens[n - 2] == tokens[n - 3] && tokens[n - 3] == tokens[n - 4]) {
                repeat(3) { tokens.removeAt(tokens.lastIndex) }
            }
        }

        /**
         * Concatenates raw UTF-8 bytes from byte-level BPE tokens ONCE before decoding,
         * preventing split multi-byte characters (Vietnamese/Thai/Chinese/Russian) from corrupting.
         */
        internal fun decodeWhisperTokenBytes(
            ids: List<Int>,
            tokenBytes: List<ByteArray>,
            eotId: Int,
            timestampBegin: Int
        ): String {
            if (ids.isEmpty() || tokenBytes.isEmpty()) return ""
            val out = ByteArrayOutputStream(ids.size * 4)
            for (id in ids) {
                if (id == eotId || id >= timestampBegin) break
                if (id in tokenBytes.indices) {
                    val bytes = tokenBytes[id]
                    if (bytes.isNotEmpty()) out.write(bytes)
                }
            }
            return String(out.toByteArray(), Charsets.UTF_8)
                .replace(MULTI_SPACE_REGEX, " ")
                .trim()
        }
    }
}
