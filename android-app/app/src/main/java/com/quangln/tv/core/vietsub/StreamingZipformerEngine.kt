package com.quangln.tv.core.vietsub

import ai.onnxruntime.OnnxJavaType
import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import ai.onnxruntime.TensorInfo
import android.os.SystemClock
import java.io.File
import java.nio.FloatBuffer
import java.nio.IntBuffer
import java.nio.LongBuffer
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.pow

data class StreamingAsrUpdate(
    val partialText: String,
    val committedText: String,
    val detectedLang: String
)

/**
 * Stateful streaming RNN-T Zipformer engine (supports BOTH zipformer v1 ZH-EN and zipformer2 v2 EN).
 * Delivers ~0.8-1.5s Live TV partial captions on-device with zero API key.
 */
class StreamingZipformerEngine(private val modelManager: VietsubModelManager) {
    private val lock = Any()

    @Volatile
    private var activePack: OnDeviceAsrPackId? = null
    private var env: OrtEnvironment? = null
    private var encSess: OrtSession? = null
    private var decSess: OrtSession? = null
    private var joinSess: OrtSession? = null
    private var tokens: List<String> = emptyList()
    private var lastUsedElapsedMs: Long = 0L

    private var encInNames: List<String> = emptyList()
    private var decInName: String = ""
    private var joinInNames: List<String> = emptyList()

    private var isZipformerV2 = false
    private var chunkT = 39
    private var chunkShiftFrames = 32
    private var contextSize = 2
    private var vocabSize = 500
    private var numMelBins = 80

    // Persistent encoder states (either FloatArray or LongArray depending on tensor type)
    private var encStates: MutableList<StateHolder> = mutableListOf()
    private var initStateTemplate: List<StateHolder> = emptyList()

    // Persistent RNN-T greedy decoder state
    private var hypTokens: MutableList<Long> = mutableListOf()
    private var cachedDecoderOut: FloatArray = FloatArray(0)
    private var cachedDecoderShape: LongArray = longArrayOf(1L, 512L)
    private var hasCachedDecoderOut = false
    private var trailingBlanks = 0

    // Streaming audio + feature buffers
    private var pcmRemainder = FloatArray(0)
    private val fbankFrames = ArrayList<FloatArray>(128)

    private val melFilters: Array<FloatArray> by lazy { buildKaldiMelFilterBank() }
    private val poveyWindow: FloatArray by lazy {
        FloatArray(FRAME_LEN) { n ->
            (0.5 - 0.5 * cos(2.0 * PI * n / (FRAME_LEN - 1))).pow(0.85).toFloat()
        }
    }

    fun isPackAvailable(pack: OnDeviceAsrPackId): Boolean =
        (pack == OnDeviceAsrPackId.ZIPFORMER_STREAM_EN || pack == OnDeviceAsrPackId.ZIPFORMER_STREAM_ZH_EN) &&
            modelManager.isPackReady(pack)

    fun resetStream() {
        synchronized(lock) {
            pcmRemainder = FloatArray(0)
            fbankFrames.clear()
            resetDecoderAndStatesLocked()
        }
    }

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
            runCatching { joinSess?.close() }
            encSess = null
            decSess = null
            joinSess = null
            env = null
            activePack = null
            tokens = emptyList()
            encStates.clear()
            initStateTemplate = emptyList()
            pcmRemainder = FloatArray(0)
            fbankFrames.clear()
            hypTokens.clear()
            hasCachedDecoderOut = false
        }
    }

    /**
     * Feeds a streaming chunk of vocal-enhanced 16kHz mono PCM16 into Zipformer and returns
     * updated partial text and/or a newly committed sentence upon endpoint detection.
     */
    fun acceptPcm16(
        pcm16k: ShortArray,
        pack: OnDeviceAsrPackId = OnDeviceAsrPackId.ZIPFORMER_STREAM_EN
    ): Result<StreamingAsrUpdate> = runCatching {
        synchronized(lock) {
            ensureLoadedLocked(pack)
            lastUsedElapsedMs = SystemClock.elapsedRealtime()
            val lang = if (pack == OnDeviceAsrPackId.ZIPFORMER_STREAM_ZH_EN) "zh" else "en"

            // Append new audio to remainder
            val newFloats = FloatArray(pcmRemainder.size + pcm16k.size)
            System.arraycopy(pcmRemainder, 0, newFloats, 0, pcmRemainder.size)
            for (i in pcm16k.indices) {
                newFloats[pcmRemainder.size + i] = pcm16k[i] / 32768f
            }

            // Compute complete Kaldi 80-Mel frames
            var pos = 0
            while (pos + FRAME_LEN <= newFloats.size) {
                fbankFrames.add(computeSingleFrameFbank(newFloats, pos))
                pos += FRAME_SHIFT
            }
            pcmRemainder = if (pos < newFloats.size) newFloats.copyOfRange(pos, newFloats.size) else FloatArray(0)

            var committed = ""
            while (fbankFrames.size >= chunkT) {
                val chunkFeats = FloatArray(chunkT * numMelBins)
                for (f in 0 until chunkT) {
                    System.arraycopy(fbankFrames[f], 0, chunkFeats, f * numMelBins, numMelBins)
                }
                // Advance sliding buffer by decode_chunk_len frames
                fbankFrames.subList(0, minOf(chunkShiftFrames, fbankFrames.size)).clear()

                runChunkLocked(chunkFeats)

                val emittedIds = hypTokens.drop(contextSize).map { it.toInt() }
                val textNow = decodeZipformerTokens(emittedIds, tokens, bilingual = pack == OnDeviceAsrPackId.ZIPFORMER_STREAM_ZH_EN)
                val shouldCommit = textNow.isNotEmpty() && (trailingBlanks >= ENDPOINT_BLANKS || textNow.length >= MAX_PARTIAL_CHARS)
                if (shouldCommit) {
                    committed = if (committed.isEmpty()) textNow else "$committed $textNow"
                    resetDecoderAndStatesLocked()
                }
            }

            val partialIds = hypTokens.drop(contextSize).map { it.toInt() }
            val partial = decodeZipformerTokens(partialIds, tokens, bilingual = pack == OnDeviceAsrPackId.ZIPFORMER_STREAM_ZH_EN)
            StreamingAsrUpdate(
                partialText = partial,
                committedText = committed,
                detectedLang = lang
            )
        }
    }

    /**
     * Convenience offline transcription path (for VOD windows or LAN server calls).
     */
    fun transcribePcm16(
        pcm16k: ShortArray,
        pack: OnDeviceAsrPackId = OnDeviceAsrPackId.ZIPFORMER_STREAM_EN
    ): Result<SenseVoiceTranscript> = runCatching {
        if (pcm16k.size < SAMPLE_RATE / 5) {
            return@runCatching SenseVoiceTranscript("", "", "", "", false, VoiceAcousticHint())
        }
        val durationMs = (pcm16k.size.toLong() * 1000L) / SAMPLE_RATE
        resetStream()
        // Append 0.65s silence tail so final chunk flushes cleanly
        val padded = ShortArray(pcm16k.size + (SAMPLE_RATE * 65) / 100)
        System.arraycopy(pcm16k, 0, padded, 0, pcm16k.size)
        val upd = acceptPcm16(padded, pack).getOrThrow()
        val combined = listOf(upd.committedText, upd.partialText).filter { it.isNotBlank() }.joinToString(" ").trim()
        val clean = AsrHallucinationFilter.sanitize(combined, durationMs, "")
        resetStream()
        SenseVoiceTranscript(
            text = clean.orEmpty(),
            detectedLang = upd.detectedLang,
            emotionTag = "",
            eventTag = "",
            isValidSpeech = !clean.isNullOrBlank(),
            acousticHint = VoiceAcousticHint()
        )
    }

    private fun runChunkLocked(chunkFeats: FloatArray) {
        val ortEnv = env ?: return
        val enc = encSess ?: return
        val dec = decSess ?: return
        val join = joinSess ?: return

        val ownedTensors = mutableListOf<OnnxTensor>()
        val (encOut, encOutShape) = try {
            val featT = OnnxTensor.createTensor(
                ortEnv,
                FloatBuffer.wrap(chunkFeats),
                longArrayOf(1L, chunkT.toLong(), numMelBins.toLong())
            )
            ownedTensors.add(featT)
            val inputs = LinkedHashMap<String, OnnxTensor>(encInNames.size)
            inputs[encInNames[0]] = featT
            for (i in encStates.indices) {
                val nameIdx = i + 1
                if (nameIdx >= encInNames.size) break
                val t = encStates[i].toTensor(ortEnv)
                ownedTensors.add(t)
                inputs[encInNames[nameIdx]] = t
            }
            enc.run(inputs).use { res ->
                val outPair = copyFloatTensor(res[0] as OnnxTensor)
                val nextStates = mutableListOf<StateHolder>()
                for (i in 1 until res.size()) {
                    nextStates.add(StateHolder.fromOnnxTensor(res[i] as OnnxTensor))
                }
                encStates = nextStates
                outPair
            }
        } finally {
            ownedTensors.forEach { runCatching { it.close() } }
        }

        val numEncFrames = encOutShape.getOrNull(1)?.toInt() ?: 0
        val encDim = encOutShape.getOrNull(2)?.toInt() ?: 0
        if (numEncFrames <= 0 || encDim <= 0) return

        if (!hasCachedDecoderOut) {
            runDecoderLocked(ortEnv, dec)
        }

        for (t in 0 until numEncFrames) {
            val frameSlice = encOut.copyOfRange(t * encDim, (t + 1) * encDim)
            val bestY = OnnxTensor.createTensor(ortEnv, FloatBuffer.wrap(frameSlice), longArrayOf(1L, encDim.toLong())).use { eT ->
                OnnxTensor.createTensor(ortEnv, FloatBuffer.wrap(cachedDecoderOut), cachedDecoderShape).use { dT ->
                    val inputs = linkedMapOf(
                        joinInNames[0] to eT,
                        joinInNames[1] to dT
                    )
                    join.run(inputs).use { res ->
                        argmax((res[0] as OnnxTensor).floatBuffer, vocabSize)
                    }
                }
            }
            if (bestY != 0 && bestY != 2) { // 0 = <blk>, 2 = <unk>
                hypTokens.add(bestY.toLong())
                trailingBlanks = 0
                runDecoderLocked(ortEnv, dec)
            } else {
                trailingBlanks++
            }
        }
    }

    private fun runDecoderLocked(ortEnv: OrtEnvironment, dec: OrtSession) {
        val ctx = LongArray(contextSize) { idx ->
            hypTokens[hypTokens.size - contextSize + idx]
        }
        val ti = dec.inputInfo[decInName]?.info as? TensorInfo
        val tensor = if (ti?.type == OnnxJavaType.INT32) {
            OnnxTensor.createTensor(
                ortEnv,
                IntBuffer.wrap(IntArray(contextSize) { ctx[it].toInt() }),
                longArrayOf(1L, contextSize.toLong())
            )
        } else {
            OnnxTensor.createTensor(ortEnv, LongBuffer.wrap(ctx), longArrayOf(1L, contextSize.toLong()))
        }
        tensor.use { inT ->
            dec.run(mapOf(decInName to inT)).use { res ->
                val (arr, shape) = copyFloatTensor(res[0] as OnnxTensor)
                cachedDecoderOut = arr
                cachedDecoderShape = shape
                hasCachedDecoderOut = true
            }
        }
    }

    private fun ensureLoadedLocked(pack: OnDeviceAsrPackId) {
        if (activePack == pack && encSess != null) return
        release()
        if (!isPackAvailable(pack)) {
            error("Chưa tải gói ${pack.displayName} (~${pack.sizeMb} MB)")
        }
        val dir = modelManager.packDir(pack)
        val encFile: File
        val decFile: File
        val joinFile: File
        if (pack == OnDeviceAsrPackId.ZIPFORMER_STREAM_EN) {
            encFile = File(dir, "encoder-epoch-99-avg-1-chunk-16-left-128.int8.onnx")
            decFile = File(dir, "decoder-epoch-99-avg-1-chunk-16-left-128.int8.onnx")
            joinFile = File(dir, "joiner-epoch-99-avg-1-chunk-16-left-128.int8.onnx")
        } else {
            encFile = File(dir, "encoder-epoch-99-avg-1.int8.onnx")
            decFile = File(dir, "decoder-epoch-99-avg-1.int8.onnx")
            joinFile = File(dir, "joiner-epoch-99-avg-1.int8.onnx")
        }
        val tokList = loadTokensFile(File(dir, "tokens.txt"))
        if (tokList.isEmpty()) error("Tệp tokens.txt của ${pack.shortLabel} không hợp lệ")

        val ortEnv = OrtEnvironment.getEnvironment()
        val opts = OrtSession.SessionOptions().apply {
            setIntraOpNumThreads(if (modelManager.state.value.isLowRamDevice) 2 else 3)
            setInterOpNumThreads(1)
            setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
        }
        val enc = ortEnv.createSession(encFile.absolutePath, opts)
        val dec = ortEnv.createSession(decFile.absolutePath, opts)
        val join = ortEnv.createSession(joinFile.absolutePath, opts)

        val encMeta = enc.metadata.customMetadata
        val decMeta = dec.metadata.customMetadata
        isZipformerV2 = encMeta["model_type"]?.equals("zipformer2", ignoreCase = true) == true
        chunkT = encMeta["T"]?.toIntOrNull()?.coerceAtLeast(16) ?: 39
        chunkShiftFrames = encMeta["decode_chunk_len"]?.toIntOrNull()?.coerceAtLeast(8) ?: 32
        contextSize = decMeta["context_size"]?.toIntOrNull()?.coerceAtLeast(1) ?: 2
        vocabSize = decMeta["vocab_size"]?.toIntOrNull()?.coerceAtLeast(10) ?: tokList.size

        encInNames = enc.inputNames.toList()
        decInName = dec.inputNames.first()
        joinInNames = join.inputNames.toList()

        // Dynamically initialize encoder state templates in exact encInNames order using TensorInfo + name rules.
        val template = mutableListOf<StateHolder>()
        val encoderDims = parseCsvInts(encMeta["encoder_dims"])
        val numLayers = parseCsvInts(encMeta["num_encoder_layers"])
        val leftCtx = parseCsvInts(encMeta["left_context_len"])
        val cnnKernels = parseCsvInts(encMeta["cnn_module_kernels"])
        val attnDims = parseCsvInts(encMeta["attention_dims"])
        val qHeadDims = parseCsvInts(encMeta["query_head_dims"])
        val vHeadDims = parseCsvInts(encMeta["value_head_dims"])
        val numHeads = parseCsvInts(encMeta["num_heads"])

        for (idx in 1 until encInNames.size) {
            val name = encInNames[idx]
            val ti = enc.inputInfo[name]?.info as? TensorInfo
            val shape = resolveStateShape(
                inputName = name,
                rawShape = ti?.shape,
                isZipformerV2 = isZipformerV2,
                encoderDims = encoderDims,
                numLayers = numLayers,
                leftCtx = leftCtx,
                cnnKernels = cnnKernels,
                attnDims = attnDims,
                qHeadDims = qHeadDims,
                vHeadDims = vHeadDims,
                numHeads = numHeads,
                numMelBins = numMelBins
            )
            val isInt64 = ti?.type == OnnxJavaType.INT64 || (ti == null && name.contains("len", ignoreCase = true))
            if (isInt64) {
                template.add(StateHolder.zerosLong(shape))
            } else {
                template.add(StateHolder.zerosFloat(shape))
            }
        }

        initStateTemplate = template
        tokens = tokList
        env = ortEnv
        encSess = enc
        decSess = dec
        joinSess = join
        activePack = pack
        pcmRemainder = FloatArray(0)
        fbankFrames.clear()
        resetDecoderAndStatesLocked()
    }

    private fun resetDecoderAndStatesLocked() {
        encStates = initStateTemplate.map { it.copyZero() }.toMutableList()
        hypTokens = MutableList(contextSize) { 0L }
        hasCachedDecoderOut = false
        trailingBlanks = 0
    }

    private fun computeSingleFrameFbank(samples: FloatArray, offset: Int): FloatArray {
        val re = FloatArray(FFT_SIZE)
        val im = FloatArray(FFT_SIZE)
        var mean = 0f
        for (n in 0 until FRAME_LEN) mean += samples[offset + n]
        mean /= FRAME_LEN.toFloat()

        var prev = samples[offset] - mean
        re[0] = (prev * (1f - PREEMPH)) * poveyWindow[0]
        for (n in 1 until FRAME_LEN) {
            val cur = samples[offset + n] - mean
            re[n] = (cur - PREEMPH * prev) * poveyWindow[n]
            prev = cur
        }
        FftMath.fftInPlace(re, im, inverse = false)
        val powerLen = FFT_SIZE / 2 + 1
        val power = FloatArray(powerLen) { k -> re[k] * re[k] + im[k] * im[k] }
        return FloatArray(numMelBins) { m ->
            val w = melFilters[m]
            var e = 0f
            for (k in 0 until powerLen) e += w[k] * power[k]
            ln(e.coerceAtLeast(1.1920929e-7f))
        }
    }

    private fun buildKaldiMelFilterBank(): Array<FloatArray> {
        val powerLen = FFT_SIZE / 2 + 1
        val melLow = 1127.0 * ln(1.0 + 20.0 / 700.0)
        val melHigh = 1127.0 * ln(1.0 + 8000.0 / 700.0)
        val melDelta = (melHigh - melLow) / (numMelBins + 1)
        val binWidth = SAMPLE_RATE.toDouble() / FFT_SIZE
        return Array(numMelBins) { b ->
            val l = melLow + b * melDelta
            val c = melLow + (b + 1) * melDelta
            val r = melLow + (b + 2) * melDelta
            FloatArray(powerLen) { k ->
                val mel = 1127.0 * ln(1.0 + (k * binWidth) / 700.0)
                minOf((mel - l) / (c - l), (r - mel) / (r - c)).coerceAtLeast(0.0).toFloat()
            }
        }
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

    private fun argmax(fb: FloatBuffer, size: Int): Int {
        val n = minOf(size, fb.remaining())
        var best = 0
        var bestVal = Float.NEGATIVE_INFINITY
        for (i in 0 until n) {
            val v = fb.get(i)
            if (v > bestVal) {
                bestVal = v
                best = i
            }
        }
        return best
    }

    private fun parseCsvInts(raw: String?): List<Int> =
        raw?.split(',')?.mapNotNull { it.trim().toIntOrNull() }.orEmpty()

    private fun loadTokensFile(file: File): List<String> {
        if (!file.exists()) return emptyList()
        val entries = mutableListOf<Pair<Int, String>>()
        file.forEachLine(Charsets.UTF_8) { line ->
            val trimmed = line.trimEnd('\r', '\n')
            if (trimmed.isEmpty()) return@forEachLine
            val sep = trimmed.lastIndexOf(' ')
            if (sep <= 0) return@forEachLine
            val tok = trimmed.substring(0, sep)
            val id = trimmed.substring(sep + 1).trim().toIntOrNull() ?: return@forEachLine
            entries.add(id to tok)
        }
        if (entries.isEmpty()) return emptyList()
        val maxId = entries.maxOf { it.first }
        val table = MutableList(maxId + 1) { "" }
        entries.forEach { (id, tok) -> if (id in table.indices) table[id] = tok }
        return table
    }

    private sealed class StateHolder {
        abstract fun toTensor(env: OrtEnvironment): OnnxTensor
        abstract fun copyZero(): StateHolder

        data class FloatState(val data: FloatArray, val shape: LongArray) : StateHolder() {
            override fun toTensor(env: OrtEnvironment): OnnxTensor =
                OnnxTensor.createTensor(env, FloatBuffer.wrap(data), shape)
            override fun copyZero(): StateHolder = FloatState(FloatArray(data.size), shape.clone())
        }

        data class LongState(val data: LongArray, val shape: LongArray) : StateHolder() {
            override fun toTensor(env: OrtEnvironment): OnnxTensor =
                OnnxTensor.createTensor(env, LongBuffer.wrap(data), shape)
            override fun copyZero(): StateHolder = LongState(LongArray(data.size), shape.clone())
        }

        companion object {
            fun zerosFloat(shape: LongArray): FloatState {
                val total = shape.fold(1L) { acc, d -> acc * d.coerceAtLeast(1L) }.toInt()
                return FloatState(FloatArray(total), shape)
            }
            fun zerosLong(shape: LongArray): LongState {
                val total = shape.fold(1L) { acc, d -> acc * d.coerceAtLeast(1L) }.toInt()
                return LongState(LongArray(total), shape)
            }
            fun fromOnnxTensor(tensor: OnnxTensor): StateHolder {
                val shape = tensor.info.shape.clone()
                return if (tensor.info.type == OnnxJavaType.INT64) {
                    val lb = tensor.longBuffer
                    val arr = LongArray(lb.remaining())
                    lb.get(arr)
                    LongState(arr, shape)
                } else {
                    val fb = tensor.floatBuffer
                    val arr = FloatArray(fb.remaining())
                    fb.get(arr)
                    FloatState(arr, shape)
                }
            }
        }
    }

    companion object {
        private const val SAMPLE_RATE = PcmWavCodec.SAMPLE_RATE_16K
        private const val FRAME_LEN = 400
        private const val FRAME_SHIFT = 160
        private const val FFT_SIZE = 512
        private const val PREEMPH = 0.97f
        private const val ENDPOINT_BLANKS = 18
        private const val MAX_PARTIAL_CHARS = 105
        private val MULTI_SPACE_REGEX = Regex("\\s+")
        private val CJK_SPACE_REGEX = Regex("([\\u4E00-\\u9FFF\\u3040-\\u30FF])\\s+([\\u4E00-\\u9FFF\\u3040-\\u30FF])")

        /**
         * Resolves initial Zipformer v1 / v2 encoder state tensor shapes by exact input name and metadata.
         * Falls back to `rawShape` only when static dimensions are already concrete.
         */
        internal fun resolveStateShape(
            inputName: String,
            rawShape: LongArray?,
            isZipformerV2: Boolean,
            encoderDims: List<Int>,
            numLayers: List<Int>,
            leftCtx: List<Int>,
            cnnKernels: List<Int>,
            attnDims: List<Int>,
            qHeadDims: List<Int>,
            vHeadDims: List<Int>,
            numHeads: List<Int>,
            numMelBins: Int = 80
        ): LongArray {
            if (rawShape != null && rawShape.isNotEmpty() && rawShape.all { it > 0L }) {
                return rawShape.clone()
            }
            val low = inputName.lowercase(Locale.ROOT)
            if (low == "embed_states" || low.startsWith("embed_states")) {
                val embedDim = (((numMelBins - 1) / 2) - 1) / 2
                return longArrayOf(1L, 128L, 3L, embedDim.coerceAtLeast(1).toLong())
            }
            if (low == "processed_lens" || low.startsWith("processed_lens")) {
                return longArrayOf(1L)
            }
            val flatIdx = low.substringAfterLast('_', "").toIntOrNull()
            if (flatIdx != null && encoderDims.isNotEmpty() && numLayers.size == encoderDims.size) {
                val stageIdx = if (isZipformerV2) {
                    var rem = flatIdx
                    var found = -1
                    for (s in numLayers.indices) {
                        if (rem < numLayers[s]) {
                            found = s
                            break
                        }
                        rem -= numLayers[s]
                    }
                    found
                } else {
                    flatIdx.takeIf { it in encoderDims.indices } ?: -1
                }
                if (stageIdx in encoderDims.indices) {
                    val encDim = encoderDims[stageIdx].toLong()
                    val layers = numLayers[stageIdx].toLong()
                    val lCtx = leftCtx.getOrElse(stageIdx) { 0 }.coerceAtLeast(1).toLong()
                    val cnnK = cnnKernels.getOrElse(stageIdx) { 31 }
                    if (isZipformerV2 && qHeadDims.size == encoderDims.size && vHeadDims.size == encoderDims.size && numHeads.size == encoderDims.size) {
                        val keyDim = (qHeadDims[stageIdx] * numHeads[stageIdx]).toLong()
                        val valDim = (vHeadDims[stageIdx] * numHeads[stageIdx]).toLong()
                        val nonlinDim = ((3 * encoderDims[stageIdx]) / 4).toLong()
                        val cnnPad = (cnnK / 2).coerceAtLeast(1).toLong()
                        when {
                            low.startsWith("cached_key_") -> return longArrayOf(lCtx, 1L, keyDim)
                            low.startsWith("cached_nonlin_attn_") -> return longArrayOf(1L, 1L, lCtx, nonlinDim)
                            low.startsWith("cached_val1_") || low.startsWith("cached_val2_") || low.startsWith("cached_val_") ->
                                return longArrayOf(lCtx, 1L, valDim)
                            low.startsWith("cached_conv1_") || low.startsWith("cached_conv2_") ->
                                return longArrayOf(1L, encDim, cnnPad)
                        }
                    } else if (!isZipformerV2 && attnDims.size == encoderDims.size) {
                        val attnD = attnDims[stageIdx].toLong()
                        val convPad = (cnnK - 1).coerceAtLeast(1).toLong()
                        when {
                            low.startsWith("cached_len_") -> return longArrayOf(layers, 1L)
                            low.startsWith("cached_avg_") -> return longArrayOf(layers, 1L, encDim)
                            low.startsWith("cached_key_") -> return longArrayOf(layers, lCtx, 1L, attnD)
                            low.startsWith("cached_val_") || low.startsWith("cached_val2_") ->
                                return longArrayOf(layers, lCtx, 1L, (attnD / 2L).coerceAtLeast(1L))
                            low.startsWith("cached_conv1_") || low.startsWith("cached_conv2_") ->
                                return longArrayOf(layers, 1L, encDim, convPad)
                        }
                    }
                }
            }
            return if (rawShape != null && rawShape.isNotEmpty()) {
                LongArray(rawShape.size) { d -> rawShape[d].coerceAtLeast(1L) }
            } else {
                longArrayOf(1L)
            }
        }

        /**
         * Decodes Zipformer RNN-T SentencePiece tokens cleanly, fixing ALL-CAPS English output
         * and stripping stray spaces between CJK characters.
         */
        internal fun decodeZipformerTokens(
            ids: List<Int>,
            tokens: List<String>,
            bilingual: Boolean = false
        ): String {
            if (ids.isEmpty() || tokens.isEmpty()) return ""
            var raw = buildString {
                for (id in ids) {
                    if (id <= 2 || id !in tokens.indices) continue
                    val tok = tokens[id]
                    if (tok == "<blk>" || tok == "<sos/eos>" || tok == "<unk>") continue
                    append(tok)
                }
            }.replace('\u2581', ' ').replace(MULTI_SPACE_REGEX, " ").trim()
            if (raw.isEmpty()) return ""
            raw = CJK_SPACE_REGEX.replace(raw, "$1$2")
            raw = CJK_SPACE_REGEX.replace(raw, "$1$2")
            val latinLetters = raw.filter { it in 'a'..'z' || it in 'A'..'Z' }
            if (!bilingual && latinLetters.length >= 3 && latinLetters.all { it.isUpperCase() }) {
                raw = raw.lowercase(Locale.ROOT).replaceFirstChar { it.uppercaseChar() }
            } else if (latinLetters.length >= 4 && latinLetters.all { it.isUpperCase() }) {
                raw = raw.lowercase(Locale.ROOT)
            }
            return raw.trim()
        }
    }
}
