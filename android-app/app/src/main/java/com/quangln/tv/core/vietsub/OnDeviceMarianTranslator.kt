package com.quangln.tv.core.vietsub

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import ai.onnxruntime.TensorInfo
import android.os.SystemClock
import org.json.JSONObject
import java.io.File
import java.nio.FloatBuffer
import java.nio.LongBuffer
import java.util.Locale

/**
 * Pure-Kotlin Viterbi SentencePiece Unigram tokenizer reading HuggingFace `tokenizer.json` + `config.json`.
 * Zero native `libsentencepiece.so` dependency.
 */
internal class UnigramSentencePieceTokenizer(
    private val pieces: Array<String>,
    private val pieceToIdScore: HashMap<String, Pair<Int, Float>>,
    private val maxPieceLen: Int,
    val unkId: Int,
    val eosId: Long,
    val padId: Long,
    val decoderStartId: Long
) {
    fun encode(text: String, maxSourceTokens: Int = 160): LongArray {
        val norm = text.trim().replace(MULTI_SPACE_REGEX, " ")
        if (norm.isEmpty()) return longArrayOf(eosId)

        val s = "\u2581" + norm.replace(" ", "\u2581")
        val n = s.length
        val best = DoubleArray(n + 1) { NEG_INF }
        val prev = IntArray(n + 1) { -1 }
        val tokAt = IntArray(n + 1) { unkId }
        best[0] = 0.0

        for (i in 0 until n) {
            if (best[i] <= NEG_INF * 0.5) continue
            val lim = minOf(n, i + maxPieceLen)
            var matchedAny = false
            for (j in (i + 1)..lim) {
                val hit = pieceToIdScore[s.substring(i, j)]
                if (hit != null) {
                    matchedAny = true
                    val cand = best[i] + hit.second
                    if (cand > best[j]) {
                        best[j] = cand
                        prev[j] = i
                        tokAt[j] = hit.first
                    }
                }
            }
            if (!matchedAny) {
                val cand = best[i] - 25.0
                if (cand > best[i + 1]) {
                    best[i + 1] = cand
                    prev[i + 1] = i
                    tokAt[i + 1] = unkId
                }
            }
        }

        val rev = ArrayList<Long>(minOf(n, maxSourceTokens))
        var cur = n
        while (cur > 0) {
            rev.add(tokAt[cur].toLong())
            cur = prev[cur]
        }
        rev.reverse()
        val limit = (maxSourceTokens - 1).coerceAtLeast(1)
        val trimmedLen = minOf(rev.size, limit)
        val out = LongArray(trimmedLen + 1)
        for (i in 0 until trimmedLen) out[i] = rev[i]
        out[trimmedLen] = eosId
        return out
    }

    fun decode(tokenIds: List<Int>): String {
        val sb = StringBuilder(tokenIds.size * 4)
        for (tid in tokenIds) {
            if (tid.toLong() == eosId || tid.toLong() == padId || tid == unkId) continue
            if (tid !in pieces.indices) continue
            val p = pieces[tid]
            if (p.startsWith(">>") && p.endsWith("<<")) continue
            sb.append(p)
        }
        return sb.toString()
            .replace('\u2581', ' ')
            .replace(MULTI_SPACE_REGEX, " ")
            .trim()
    }

    companion object {
        private const val NEG_INF = -1e18
        private val MULTI_SPACE_REGEX = Regex("\\s+")

        fun fromFiles(tokenizerFile: File, configFile: File): UnigramSentencePieceTokenizer {
            val tokJson = JSONObject(tokenizerFile.readText(Charsets.UTF_8))
            val cfgJson = JSONObject(configFile.readText(Charsets.UTF_8))
            val model = tokJson.getJSONObject("model")
            val vocabArr = model.getJSONArray("vocab")
            val pieces = Array(vocabArr.length()) { "" }
            val map = HashMap<String, Pair<Int, Float>>(vocabArr.length() * 2)
            var maxLen = 1
            for (i in 0 until vocabArr.length()) {
                val pair = vocabArr.getJSONArray(i)
                val piece = pair.getString(0)
                val score = pair.getDouble(1).toFloat()
                pieces[i] = piece
                val existing = map[piece]
                if (existing == null || score > existing.second) {
                    map[piece] = i to score
                }
                if (piece.length > maxLen) maxLen = piece.length
            }
            val unkId = model.optInt("unk_id", 2)
            val eosId = cfgJson.optLong("eos_token_id", 0L)
            val padId = cfgJson.optLong("pad_token_id", (pieces.size - 1).toLong())
            val decStart = cfgJson.optLong("decoder_start_token_id", padId)
            return UnigramSentencePieceTokenizer(pieces, map, maxLen, unkId, eosId, padId, decStart)
        }
    }
}

private class LoadedMarianSession(
    val pack: OnDeviceTranslatePackId,
    val env: OrtEnvironment,
    val encoder: OrtSession,
    val decoder: OrtSession,
    val tokenizer: UnigramSentencePieceTokenizer,
    val pastInputSpecs: List<Pair<String, IntArray>>, // name -> [numHeads, headDim]
    val presentOutputNames: List<String>,
    var lastUsedMs: Long
) {
    fun close() {
        runCatching { encoder.close() }
        runCatching { decoder.close() }
    }
}

/**
 * Multilingual 100+ language -> Vietnamese on-device neural translation engine reusing
 * `onnxruntime-android:1.20.0` (+0 KB APK native bloat) with Xenova OPUS-MT INT8 models:
 *  - Direct EN -> VI (`opus-mt-en-vi`, 101 MB)
 *  - Pivot ZH/KO/JA/100+ -> EN -> VI (`opus-mt-mul-en`, `opus-mt-zh-en`, `opus-mt-ko-en`, `opus-mt-jap-en`)
 *
 * Notice: Entity-lock placeholders (`__E0__`) must NOT be fed into MarianMT (verified live to corrupt
 * into `_BAR_`); apply glossary/idiom polish *after* neural decoding instead.
 */
class OnDeviceMarianTranslator(
    private val modelManager: VietsubModelManager
) {
    private val lock = Any()
    private val loaded = LinkedHashMap<OnDeviceTranslatePackId, LoadedMarianSession>(3, 0.75f, true)

    val hasAnyVietnameseRoute: Boolean
        get() = modelManager.isPackIdEnabled(OnDeviceTranslatePackId.OPUS_EN_VI.id) &&
            modelManager.isTranslatePackReady(OnDeviceTranslatePackId.OPUS_EN_VI)

    val hasMultilingualRoute: Boolean
        get() = hasAnyVietnameseRoute && OnDeviceTranslatePackId.entries.any {
            it != OnDeviceTranslatePackId.OPUS_EN_VI &&
                modelManager.isPackIdEnabled(it.id) &&
                modelManager.isTranslatePackReady(it)
        }

    fun translateBatchToVietnamese(
        lines: List<String>,
        sourceLangHint: String
    ): Pair<List<String?>, String> {
        if (lines.isEmpty() || !hasAnyVietnameseRoute) {
            return List(lines.size) { null } to ""
        }
        val installed = modelManager.enabledTranslatePackIds()
        val results = arrayOfNulls<String>(lines.size)
        val routeGroups = LinkedHashMap<List<OnDeviceTranslatePackId>, MutableList<Int>>()

        lines.forEachIndexed { idx, line ->
            val route = selectRouteFor(line, sourceLangHint, installed)
            if (route.isNotEmpty()) {
                routeGroups.getOrPut(route) { mutableListOf() }.add(idx)
            }
        }
        if (routeGroups.isEmpty()) return results.toList() to ""

        var usedMultilingual = false
        for ((route, indices) in routeGroups) {
            val batchTexts = indices.map { lines[it] }
            val translated = if (route.size == 1) {
                runSinglePackBatch(route[0], batchTexts)
            } else {
                usedMultilingual = true
                // Low-RAM pivot: run ALL lines through hop1 first, then ALL English outputs through EN->VI.
                val englishTexts = runSinglePackBatch(route[0], batchTexts)
                val nonEmptyIdx = englishTexts.indices.filter { !englishTexts[it].isNullOrBlank() }
                val finalOut = MutableList<String?>(batchTexts.size) { null }
                if (nonEmptyIdx.isNotEmpty()) {
                    val viTexts = runSinglePackBatch(route[1], nonEmptyIdx.map { englishTexts[it]!! })
                    nonEmptyIdx.forEachIndexed { pos, origPos ->
                        finalOut[origPos] = viTexts.getOrNull(pos)
                    }
                }
                finalOut
            }
            indices.forEachIndexed { pos, origIdx ->
                results[origIdx] = translated.getOrNull(pos)?.takeIf { it.isNotBlank() }
            }
        }
        val label = if (usedMultilingual) "ONNX Đa ngữ→VI" else "ONNX EN→VI"
        return results.toList() to label
    }

    fun unloadIfIdle(idleMs: Long = 75_000L) {
        val now = SystemClock.elapsedRealtime()
        synchronized(lock) {
            val it = loaded.entries.iterator()
            while (it.hasNext()) {
                val e = it.next()
                if (now - e.value.lastUsedMs >= idleMs) {
                    e.value.close()
                    it.remove()
                }
            }
        }
    }

    fun evictPack(pack: OnDeviceTranslatePackId) {
        synchronized(lock) {
            loaded.remove(pack)?.close()
        }
    }

    fun release() {
        synchronized(lock) {
            loaded.values.forEach { it.close() }
            loaded.clear()
        }
    }

    private fun runSinglePackBatch(pack: OnDeviceTranslatePackId, texts: List<String>): List<String?> {
        return synchronized(lock) {
            val sess = ensureLoadedLocked(pack) ?: return@synchronized List(texts.size) { null }
            sess.lastUsedMs = SystemClock.elapsedRealtime()
            texts.map { text ->
                runCatching { translateSingle(sess, text) }.getOrNull()
            }
        }
    }

    private fun ensureLoadedLocked(pack: OnDeviceTranslatePackId): LoadedMarianSession? {
        loaded[pack]?.let {
            it.lastUsedMs = SystemClock.elapsedRealtime()
            return it
        }
        if (!modelManager.isTranslatePackReady(pack)) return null

        val isLowRam = modelManager.state.value.ramTotalMb in 1L..3_200L
        val maxSessions = if (isLowRam) 1 else 2
        while (loaded.size >= maxSessions) {
            val oldest = loaded.keys.firstOrNull() ?: break
            loaded.remove(oldest)?.close()
        }

        return runCatching {
            val dir = modelManager.translatePackDir(pack)
            val tok = UnigramSentencePieceTokenizer.fromFiles(
                tokenizerFile = File(dir, "tokenizer.json"),
                configFile = File(dir, "config.json")
            )
            val env = OrtEnvironment.getEnvironment()
            val threads = if (isLowRam) 2 else (Runtime.getRuntime().availableProcessors() / 2).coerceIn(2, 4)
            val opts = OrtSession.SessionOptions().apply {
                setIntraOpNumThreads(threads)
                setInterOpNumThreads(1)
                setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
            }
            val enc = env.createSession(File(dir, "encoder_model_int8.onnx").absolutePath, opts)
            val dec = env.createSession(File(dir, "decoder_model_merged_int8.onnx").absolutePath, opts)

            val pastSpecs = dec.inputInfo.entries
                .filter { it.key.startsWith("past_key_values.") }
                .map { (name, info) ->
                    val shape = (info.info as? TensorInfo)?.shape
                    val numHeads = shape?.getOrNull(1)?.toInt()?.takeIf { it > 0 } ?: 8
                    val headDim = shape?.getOrNull(3)?.toInt()?.takeIf { it > 0 } ?: 64
                    name to intArrayOf(numHeads, headDim)
                }
            val presentNames = dec.outputNames.filter { it.startsWith("present.") }.toList()

            LoadedMarianSession(
                pack = pack,
                env = env,
                encoder = enc,
                decoder = dec,
                tokenizer = tok,
                pastInputSpecs = pastSpecs,
                presentOutputNames = presentNames,
                lastUsedMs = SystemClock.elapsedRealtime()
            ).also { loaded[pack] = it }
        }.getOrNull()
    }

    private fun translateSingle(sess: LoadedMarianSession, rawText: String): String {
        val clean = rawText.trim()
        if (clean.isEmpty()) return ""
        val srcIds = sess.tokenizer.encode(clean)
        val encLen = srcIds.size.toLong()
        val encMaskArr = LongArray(srcIds.size) { 1L }

        var encHiddenData: FloatArray? = null
        var encHiddenShape: LongArray? = null
        OnnxTensor.createTensor(sess.env, LongBuffer.wrap(srcIds), longArrayOf(1L, encLen)).use { idT ->
            OnnxTensor.createTensor(sess.env, LongBuffer.wrap(encMaskArr), longArrayOf(1L, encLen)).use { maskT ->
                sess.encoder.run(mapOf("input_ids" to idT, "attention_mask" to maskT)).use { res ->
                    val hiddenT = res[0] as? OnnxTensor ?: return ""
                    encHiddenShape = hiddenT.info.shape
                    val fb = hiddenT.floatBuffer
                    encHiddenData = FloatArray(fb.remaining()) { fb.get(it) }
                }
            }
        }
        val hiddenData = encHiddenData ?: return ""
        val hiddenShape = encHiddenShape ?: return ""

        val pastData = HashMap<String, Pair<FloatArray, LongArray>>(sess.pastInputSpecs.size)
        for ((name, hd) in sess.pastInputSpecs) {
            pastData[name] = FloatArray(0) to longArrayOf(1L, hd[0].toLong(), 0L, hd[1].toLong())
        }
        val encKvCache = HashMap<String, Pair<FloatArray, LongArray>>()
        val generated = mutableListOf<Int>()
        var nextTok = sess.tokenizer.decoderStartId
        val maxSteps = (srcIds.size * 2 + 16).coerceIn(24, 108)
        val padIdInt = sess.tokenizer.padId.toInt()

        for (step in 0 until maxSteps) {
            val tensorsToClose = ArrayList<OnnxTensor>(sess.pastInputSpecs.size + 4)
            try {
                val idT = OnnxTensor.createTensor(sess.env, LongBuffer.wrap(longArrayOf(nextTok)), longArrayOf(1L, 1L))
                val maskT = OnnxTensor.createTensor(sess.env, LongBuffer.wrap(encMaskArr), longArrayOf(1L, encLen))
                val hidT = OnnxTensor.createTensor(sess.env, FloatBuffer.wrap(hiddenData), hiddenShape)
                val branchT = OnnxTensor.createTensor(sess.env, booleanArrayOf(step > 0))
                tensorsToClose.add(idT)
                tensorsToClose.add(maskT)
                tensorsToClose.add(hidT)
                tensorsToClose.add(branchT)

                val feed = HashMap<String, OnnxTensor>(sess.pastInputSpecs.size + 4)
                feed["input_ids"] = idT
                feed["encoder_attention_mask"] = maskT
                feed["encoder_hidden_states"] = hidT
                feed["use_cache_branch"] = branchT
                for ((name, _) in sess.pastInputSpecs) {
                    val (arr, shape) = pastData[name]!!
                    val kvT = OnnxTensor.createTensor(sess.env, FloatBuffer.wrap(arr), shape)
                    tensorsToClose.add(kvT)
                    feed[name] = kvT
                }

                sess.decoder.run(feed).use { res ->
                    val logitsT = res.get("logits").orElse(null) as? OnnxTensor ?: return ""
                    val fb = logitsT.floatBuffer
                    val vocabSize = logitsT.info.shape.last().toInt()
                    val offset = fb.remaining() - vocabSize
                    var bestId = 0
                    var bestLogit = Float.NEGATIVE_INFINITY
                    for (v in 0 until vocabSize) {
                        if (v == padIdInt) continue
                        val lv = fb.get(offset + v)
                        if (lv > bestLogit) {
                            bestLogit = lv
                            bestId = v
                        }
                    }
                    if (bestId.toLong() == sess.tokenizer.eosId) return@translateSingle sess.tokenizer.decode(generated)
                    generated.add(bestId)
                    if (WhisperOnnxEngine.hasGreedyRepetitionLoop(generated)) {
                        WhisperOnnxEngine.trimRepeatedTail(generated)
                        return@translateSingle sess.tokenizer.decode(generated)
                    }
                    nextTok = bestId.toLong()

                    for (pname in sess.presentOutputNames) {
                        val kvName = pname.replace("present.", "past_key_values.")
                        if (step > 0 && ".encoder." in pname) {
                            encKvCache[kvName]?.let { pastData[kvName] = it }
                            continue
                        }
                        val outKv = res.get(pname).orElse(null) as? OnnxTensor ?: continue
                        val kvFb = outKv.floatBuffer
                        val copy = FloatArray(kvFb.remaining()) { kvFb.get(it) }
                        val pair = copy to outKv.info.shape
                        if (step == 0 && ".encoder." in pname) {
                            encKvCache[kvName] = pair
                        }
                        pastData[kvName] = pair
                    }
                }
            } finally {
                tensorsToClose.forEach { runCatching { it.close() } }
            }
        }
        return sess.tokenizer.decode(generated)
    }

    companion object {
        /**
         * Pure-Kotlin multilingual routing planner verified against live HuggingFace ONNX behavior:
         * - English uses single-hop `OPUS_EN_VI`.
         * - Chinese / Japanese prefer dedicated pack (`OPUS_ZH_EN` / `OPUS_JA_EN`), falling back to `OPUS_MUL_EN`.
         * - Korean MUST use `OPUS_KO_EN` (verified live that `OPUS_MUL_EN` collapses Hangul to music notes).
         * - Other languages (French, Spanish, Russian, German, Thai, etc.) route through `OPUS_MUL_EN -> OPUS_EN_VI`.
         */
        internal fun selectRouteFor(
            text: String,
            sourceLangHint: String,
            installedIds: Set<String>
        ): List<OnDeviceTranslatePackId> {
            val enVi = OnDeviceTranslatePackId.OPUS_EN_VI
            if (enVi.id !in installedIds) return emptyList()

            val lang = resolveLanguageCode(text, sourceLangHint)
            return when (lang) {
                "en" -> listOf(enVi)
                "zh", "yue" -> when {
                    OnDeviceTranslatePackId.OPUS_ZH_EN.id in installedIds ->
                        listOf(OnDeviceTranslatePackId.OPUS_ZH_EN, enVi)
                    OnDeviceTranslatePackId.OPUS_MUL_EN.id in installedIds ->
                        listOf(OnDeviceTranslatePackId.OPUS_MUL_EN, enVi)
                    else -> emptyList()
                }
                "ja" -> when {
                    // Verified live: opus-mt-mul-en translates modern Japanese film dialogue far more naturally than Bible-heavy opus-mt-jap-en.
                    OnDeviceTranslatePackId.OPUS_MUL_EN.id in installedIds ->
                        listOf(OnDeviceTranslatePackId.OPUS_MUL_EN, enVi)
                    OnDeviceTranslatePackId.OPUS_JA_EN.id in installedIds ->
                        listOf(OnDeviceTranslatePackId.OPUS_JA_EN, enVi)
                    else -> emptyList()
                }
                "ko" -> if (OnDeviceTranslatePackId.OPUS_KO_EN.id in installedIds) {
                    listOf(OnDeviceTranslatePackId.OPUS_KO_EN, enVi)
                } else {
                    emptyList() // Fall back to ML Kit Offline instead of broken mul-en Hangul path.
                }
                else -> if (OnDeviceTranslatePackId.OPUS_MUL_EN.id in installedIds) {
                    listOf(OnDeviceTranslatePackId.OPUS_MUL_EN, enVi)
                } else {
                    emptyList()
                }
            }
        }

        internal fun resolveLanguageCode(text: String, hint: String): String {
            val h = hint.trim().lowercase(Locale.US).substringBefore('-')
            if (h in setOf("en", "zh", "yue", "ja", "ko", "th", "fr", "es", "de", "ru", "pt")) {
                return h
            }
            var hasHangul = false
            var hasKana = false
            var hasHan = false
            var hasThai = false
            var hasCyrillic = false
            for (ch in text) {
                val c = ch.code
                when {
                    c in 0xAC00..0xD7AF || c in 0x3130..0x318F -> hasHangul = true
                    c in 0x3040..0x30FF -> hasKana = true
                    c in 0x4E00..0x9FFF -> hasHan = true
                    c in 0x0E00..0x0E7F -> hasThai = true
                    c in 0x0400..0x04FF -> hasCyrillic = true
                }
            }
            return when {
                hasHangul -> "ko"
                hasKana -> "ja"
                hasHan -> "zh"
                hasThai -> "th"
                hasCyrillic -> "ru"
                else -> "en"
            }
        }
    }
}
