package com.quangln.tv.core.vietsub

import ai.onnxruntime.OnnxJavaType
import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import ai.onnxruntime.TensorInfo
import android.os.SystemClock
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.FloatBuffer
import java.nio.IntBuffer
import java.nio.LongBuffer

/**
 * Pure-Kotlin + ONNX Runtime implementation of sherpa-onnx Moonshine (Tiny/Base EN Int8).
 * Follows offline-moonshine-model.cc + offline-moonshine-greedy-search-decoder.cc exactly.
 * Optimized for fast, noise-robust English movie/Hollywood dialogue (0 API key).
 */
class MoonshineOnnxEngine(private val modelManager: VietsubModelManager) {
    private val lock = Any()

    @Volatile
    private var activePack: OnDeviceAsrPackId? = null
    private var env: OrtEnvironment? = null
    private var preSess: OrtSession? = null
    private var encSess: OrtSession? = null
    private var uncachedSess: OrtSession? = null
    private var cachedSess: OrtSession? = null
    private var tokens: List<String> = emptyList()
    private var lastUsedElapsedMs: Long = 0L

    fun isPackAvailable(pack: OnDeviceAsrPackId): Boolean =
        (pack == OnDeviceAsrPackId.MOONSHINE_TINY_EN || pack == OnDeviceAsrPackId.MOONSHINE_BASE_EN) &&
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
            runCatching { preSess?.close() }
            runCatching { encSess?.close() }
            runCatching { uncachedSess?.close() }
            runCatching { cachedSess?.close() }
            preSess = null
            encSess = null
            uncachedSess = null
            cachedSess = null
            env = null
            activePack = null
            tokens = emptyList()
        }
    }

    fun transcribePcm16(
        pcm16k: ShortArray,
        pack: OnDeviceAsrPackId = OnDeviceAsrPackId.MOONSHINE_TINY_EN,
        computeAcousticPitch: Boolean = false
    ): Result<SenseVoiceTranscript> = runCatching {
        if (pcm16k.size < SAMPLE_RATE / 5) {
            return@runCatching SenseVoiceTranscript("", "en", "", "", false, VoiceAcousticHint())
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
            val pre = preSess ?: error("Moonshine preprocess chưa sẵn sàng")
            val enc = encSess ?: error("Moonshine encoder chưa sẵn sàng")
            val uncached = uncachedSess ?: error("Moonshine uncached decoder chưa sẵn sàng")
            val cached = cachedSess ?: error("Moonshine cached decoder chưa sẵn sàng")
            lastUsedElapsedMs = SystemClock.elapsedRealtime()

            // Limit to 30s per utterance for bounded latency/memory
            val maxSamples = SAMPLE_RATE * 30
            val useLen = minOf(pcm16k.size, maxSamples)
            val audioFloats = FloatArray(useLen) { i -> pcm16k[i] / 32768f }

            val preInName = pre.inputNames.first()
            val encInNames = enc.inputNames.toList()
            val uncachedInNames = uncached.inputNames.toList()
            val cachedInNames = cached.inputNames.toList()

            // 1. Preprocessor: audio [1, N] -> features [1, F, D]
            val (featBuf, featShape) = OnnxTensor.createTensor(
                ortEnv,
                FloatBuffer.wrap(audioFloats),
                longArrayOf(1L, useLen.toLong())
            ).use { audioTensor ->
                pre.run(mapOf(preInName to audioTensor)).use { preRes ->
                    copyFloatTensor(preRes[0] as OnnxTensor)
                }
            }
            val featFrames = featShape.getOrNull(1)?.toInt()?.coerceAtLeast(1) ?: 1

            // 2. Encoder: (features, features_len) -> encoder_out [1, T, H]
            val (encBuf, encShape) = OnnxTensor.createTensor(
                ortEnv,
                FloatBuffer.wrap(featBuf),
                featShape
            ).use { featTensor ->
                createIntOrLongScalarTensor(ortEnv, enc, encInNames[1], featFrames).use { lenTensor ->
                    val inputs = linkedMapOf(
                        encInNames[0] to featTensor,
                        encInNames[1] to lenTensor
                    )
                    enc.run(inputs).use { encRes ->
                        copyFloatTensor(encRes[0] as OnnxTensor)
                    }
                }
            }

            val encFrames = encShape.getOrNull(1)?.toInt()?.coerceAtLeast(1) ?: 1
            val maxLen = (encFrames * 384.0 / 16000.0 * 6.0).toInt().coerceIn(10, 160)

            val decodedIds = mutableListOf<Int>()
            val sos = 1
            val eos = 2
            var seqLen = 1

            // 3. Step 0: uncached decoder -> logits + initial KV states
            var stepStates: List<Pair<FloatArray, LongArray>>
            var nextTokenId: Int

            OnnxTensor.createTensor(ortEnv, FloatBuffer.wrap(encBuf), encShape).use { encTensor ->
                createToken2DTensor(ortEnv, uncached, uncachedInNames[0], sos).use { tokTensor ->
                    createIntOrLongScalarTensor(ortEnv, uncached, uncachedInNames[2], seqLen).use { seqTensor ->
                        val inputs = linkedMapOf<String, OnnxTensor>(
                            uncachedInNames[0] to tokTensor,
                            uncachedInNames[1] to encTensor,
                            uncachedInNames[2] to seqTensor
                        )
                        uncached.run(inputs).use { res ->
                            nextTokenId = argmaxLastLogits(res[0] as OnnxTensor)
                            stepStates = (1 until res.size()).map { idx ->
                                copyFloatTensor(res[idx] as OnnxTensor)
                            }
                        }
                    }
                }
            }

            // 4. Autoregressive cached decoding loop
            for (step in 0 until maxLen) {
                if (nextTokenId == eos || nextTokenId <= 0) break
                decodedIds.add(nextTokenId)
                if (WhisperOnnxEngine.hasGreedyRepetitionLoop(decodedIds)) {
                    WhisperOnnxEngine.trimRepeatedTail(decodedIds)
                    break
                }
                seqLen += 1

                val ownedStateTensors = mutableListOf<OnnxTensor>()
                try {
                    val encTensor = OnnxTensor.createTensor(ortEnv, FloatBuffer.wrap(encBuf), encShape)
                    val tokTensor = createToken2DTensor(ortEnv, cached, cachedInNames[0], nextTokenId)
                    val seqTensor = createIntOrLongScalarTensor(ortEnv, cached, cachedInNames[2], seqLen)
                    ownedStateTensors.add(encTensor)
                    ownedStateTensors.add(tokTensor)
                    ownedStateTensors.add(seqTensor)

                    val inputs = linkedMapOf(
                        cachedInNames[0] to tokTensor,
                        cachedInNames[1] to encTensor,
                        cachedInNames[2] to seqTensor
                    )
                    for (sIdx in stepStates.indices) {
                        val nameIdx = 3 + sIdx
                        if (nameIdx >= cachedInNames.size) break
                        val (sArr, sShape) = stepStates[sIdx]
                        val st = OnnxTensor.createTensor(ortEnv, FloatBuffer.wrap(sArr), sShape)
                        ownedStateTensors.add(st)
                        inputs[cachedInNames[nameIdx]] = st
                    }

                    cached.run(inputs).use { res ->
                        nextTokenId = argmaxLastLogits(res[0] as OnnxTensor)
                        stepStates = (1 until res.size()).map { idx ->
                            copyFloatTensor(res[idx] as OnnxTensor)
                        }
                    }
                } finally {
                    ownedStateTensors.forEach { runCatching { it.close() } }
                }
            }

            val rawText = decodeMoonshineTokens(decodedIds, tokens)
            val cleanText = AsrHallucinationFilter.sanitize(rawText, durationMs, "")
            SenseVoiceTranscript(
                text = cleanText.orEmpty(),
                detectedLang = "en",
                emotionTag = "",
                eventTag = "",
                isValidSpeech = !cleanText.isNullOrBlank(),
                acousticHint = acoustic
            )
        }
    }

    private fun ensureLoadedLocked(pack: OnDeviceAsrPackId) {
        if (activePack == pack && encSess != null) return
        release()
        if (!isPackAvailable(pack)) {
            error("Chưa tải gói ${pack.displayName} (~${pack.sizeMb} MB)")
        }
        val dir = modelManager.packDir(pack)
        val tokList = loadTokensFile(File(dir, "tokens.txt"))
        if (tokList.isEmpty()) error("Tệp tokens.txt của ${pack.shortLabel} không hợp lệ")

        val ortEnv = OrtEnvironment.getEnvironment()
        val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(2)
        val threads = if (modelManager.state.value.isLowRamDevice) 2 else (cores / 2).coerceIn(2, 4)
        val opts = OrtSession.SessionOptions().apply {
            setIntraOpNumThreads(threads)
            setInterOpNumThreads(1)
            setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
        }

        preSess = ortEnv.createSession(File(dir, "preprocess.onnx").absolutePath, opts)
        encSess = ortEnv.createSession(File(dir, "encode.int8.onnx").absolutePath, opts)
        uncachedSess = ortEnv.createSession(File(dir, "uncached_decode.int8.onnx").absolutePath, opts)
        cachedSess = ortEnv.createSession(File(dir, "cached_decode.int8.onnx").absolutePath, opts)
        tokens = tokList
        env = ortEnv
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

    private fun argmaxLastLogits(logitsTensor: OnnxTensor): Int {
        val shape = logitsTensor.info.shape
        val vocab = shape.lastOrNull()?.toInt() ?: return 2
        val seq = if (shape.size >= 3) shape[1].toInt().coerceAtLeast(1) else 1
        val fb = logitsTensor.floatBuffer
        val offset = (seq - 1) * vocab
        if (offset + vocab > fb.remaining()) return 2
        var bestId = 2
        var bestVal = Float.NEGATIVE_INFINITY
        for (v in 0 until vocab) {
            val valV = fb.get(offset + v)
            if (valV > bestVal) {
                bestVal = valV
                bestId = v
            }
        }
        return bestId
    }

    private fun createToken2DTensor(
        ortEnv: OrtEnvironment,
        sess: OrtSession,
        inputName: String,
        tokenId: Int
    ): OnnxTensor {
        val ti = sess.inputInfo[inputName]?.info as? TensorInfo
        val shape = longArrayOf(1L, 1L)
        return if (ti?.type == OnnxJavaType.INT32) {
            OnnxTensor.createTensor(ortEnv, IntBuffer.wrap(intArrayOf(tokenId)), shape)
        } else {
            OnnxTensor.createTensor(ortEnv, LongBuffer.wrap(longArrayOf(tokenId.toLong())), shape)
        }
    }

    private fun createIntOrLongScalarTensor(
        ortEnv: OrtEnvironment,
        sess: OrtSession,
        inputName: String,
        value: Int
    ): OnnxTensor {
        val ti = sess.inputInfo[inputName]?.info as? TensorInfo
        val shape = longArrayOf(1L)
        return if (ti?.type == OnnxJavaType.INT64) {
            OnnxTensor.createTensor(ortEnv, LongBuffer.wrap(longArrayOf(value.toLong())), shape)
        } else {
            OnnxTensor.createTensor(ortEnv, IntBuffer.wrap(intArrayOf(value)), shape)
        }
    }

    private fun loadTokensFile(file: File): List<String> {
        if (!file.exists()) return emptyList()
        val entries = mutableListOf<Pair<Int, String>>()
        file.forEachLine(Charsets.UTF_8) { line ->
            val trimmed = line.trimEnd('\r', '\n')
            if (trimmed.isEmpty()) return@forEachLine
            val sep = trimmed.lastIndexOfAny(charArrayOf('\t', ' '))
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

    companion object {
        private const val SAMPLE_RATE = PcmWavCodec.SAMPLE_RATE_16K
        private val BYTE_TOKEN_REGEX = Regex("^<0x([0-9A-Fa-f]{2})>$")
        private val MULTI_SPACE_REGEX = Regex("\\s+")

        /**
         * Decodes SentencePiece tokens (including `▁` word boundaries and `<0xHH>` raw UTF-8 byte tokens).
         */
        internal fun decodeMoonshineTokens(ids: List<Int>, tokens: List<String>): String {
            if (ids.isEmpty() || tokens.isEmpty()) return ""
            val outBytes = ByteArrayOutputStream(ids.size * 4)
            for (id in ids) {
                if (id <= 2 || id !in tokens.indices) continue
                val tok = tokens[id]
                if (tok == "<unk>" || tok == "<s>" || tok == "</s>") continue
                val bm = BYTE_TOKEN_REGEX.matchEntire(tok)
                if (bm != null) {
                    val b = bm.groupValues[1].toInt(16) and 0xFF
                    outBytes.write(b)
                } else {
                    val clean = tok.replace('\u2581', ' ')
                    outBytes.write(clean.toByteArray(Charsets.UTF_8))
                }
            }
            return String(outBytes.toByteArray(), Charsets.UTF_8)
                .replace(MULTI_SPACE_REGEX, " ")
                .trim()
        }
    }
}
