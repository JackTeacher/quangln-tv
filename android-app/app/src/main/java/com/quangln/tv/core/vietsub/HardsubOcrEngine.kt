package com.quangln.tv.core.vietsub

import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import com.google.mlkit.vision.text.japanese.JapaneseTextRecognizerOptions
import com.google.mlkit.vision.text.korean.KoreanTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.quangln.tv.core.vod.NormalizedRect
import com.quangln.tv.core.vod.VodSubtitleCue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.abs

/**
 * Offline Hardsub OCR Engine for burned-in movie subtitles (Chinese, Japanese, Korean, English/Latin).
 * Uses:
 *  1) Bottom-band ROI crop (y=72%..96%, width<=640px)
 *  2) 16x4 block stroke-signature diff (skips ~80% unchanged frames)
 *  3) White/yellow bright core + dark-outline stroke mask to clean dynamic backgrounds
 *  4) Temporal Levenshtein clustering to produce stable VodSubtitleCue timestamps
 */
class HardsubOcrEngine {
    private val recognizers = mutableMapOf<String, TextRecognizer>()
    private val lock = Any()

    suspend fun extractCuesFromLocalFile(
        videoFile: File,
        windowStartMs: Long,
        windowDurationMs: Long,
        langHint: String = "auto",
        sampleStepMs: Long = 500L
    ): List<VodSubtitleCue> = withContext(Dispatchers.Default) {
        if (!videoFile.exists() || videoFile.length() < 4096L) return@withContext emptyList()
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(videoFile.absolutePath)
            runSamplingLoop(retriever, windowStartMs, windowDurationMs, langHint, sampleStepMs)
        } catch (_: Throwable) {
            emptyList()
        } finally {
            runCatching { retriever.release() }
        }
    }

    suspend fun extractCuesFromUrl(
        streamUrl: String,
        headers: Map<String, String>,
        windowStartMs: Long,
        windowDurationMs: Long,
        langHint: String = "auto",
        sampleStepMs: Long = 600L
    ): List<VodSubtitleCue> = withContext(Dispatchers.IO) {
        if (streamUrl.isBlank()) return@withContext emptyList()
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(streamUrl, headers)
            runSamplingLoop(retriever, windowStartMs, windowDurationMs, langHint, sampleStepMs)
        } catch (_: Throwable) {
            emptyList()
        } finally {
            runCatching { retriever.release() }
        }
    }

    fun release() {
        synchronized(lock) {
            recognizers.values.forEach { runCatching { it.close() } }
            recognizers.clear()
        }
    }

    private data class OcrSample(
        val timestampMs: Long,
        val text: String,
        val box: NormalizedRect?
    )

    private suspend fun runSamplingLoop(
        retriever: MediaMetadataRetriever,
        windowStartMs: Long,
        windowDurationMs: Long,
        langHint: String,
        sampleStepMs: Long
    ): List<VodSubtitleCue> {
        val recognizer = getRecognizer(langHint)
        val rawSamples = mutableListOf<OcrSample>()
        var prevSig: FloatArray? = null
        var lastRecognizedText = ""
        var lastBox: NormalizedRect? = null
        val maxSamples = ((windowDurationMs / sampleStepMs).toInt()).coerceIn(4, 72)

        for (i in 0 until maxSamples) {
            val localMs = i * sampleStepMs
            val frame = runCatching {
                retriever.getFrameAtTime(localMs * 1_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            }.getOrNull() ?: continue

            var roi: Bitmap? = null
            var masked: Bitmap? = null
            try {
                roi = cropBottomRoi(frame)
                val maskPair = buildStrokeMaskAndSignature(roi)
                masked = maskPair.first
                val sig = maskPair.second
                val activeStrokeDensity = sig.sum() / sig.size.toFloat()

                // No visible bright subtitle strokes -> close active cue cleanly.
                if (activeStrokeDensity < 0.008f) {
                    lastRecognizedText = ""
                    lastBox = null
                    prevSig = sig
                    continue
                }

                // Skip ML Kit OCR when block signature barely changed (~80% CPU savings).
                val diff = prevSig?.let { signatureDiff(it, sig) } ?: 1f
                if (diff < 0.045f && lastRecognizedText.isNotEmpty()) {
                    rawSamples.add(OcrSample(windowStartMs + localMs, lastRecognizedText, lastBox))
                    prevSig = sig
                    continue
                }
                prevSig = sig

                val ocrResult = runOcrWithBox(recognizer, masked).let { primary ->
                    if (primary.first.isNotBlank()) primary else runOcrWithBox(recognizer, roi)
                }
                val clean = sanitizeOcrLine(ocrResult.first)
                lastRecognizedText = clean
                lastBox = ocrResult.second
                if (clean.isNotEmpty()) {
                    rawSamples.add(OcrSample(windowStartMs + localMs, clean, ocrResult.second))
                }
            } finally {
                if (masked != null && !masked.isRecycled) masked.recycle()
                if (roi != null && roi !== frame && !roi.isRecycled) roi.recycle()
                if (!frame.isRecycled) frame.recycle()
            }
        }
        return clusterTemporalSamples(rawSamples, sampleStepMs)
    }

    private fun cropBottomRoi(src: Bitmap): Bitmap {
        val w = src.width
        val h = src.height
        val x = (w * 0.06f).toInt().coerceIn(0, (w - 1).coerceAtLeast(0))
        val y = (h * 0.72f).toInt().coerceIn(0, (h - 1).coerceAtLeast(0))
        val cropW = (w * 0.88f).toInt().coerceIn(1, w - x)
        val cropH = (h * 0.24f).toInt().coerceIn(1, h - y)
        val cropped = Bitmap.createBitmap(src, x, y, cropW, cropH)
        if (cropW <= 640) return cropped
        val targetH = ((cropH * 640f) / cropW).toInt().coerceAtLeast(48)
        val scaled = Bitmap.createScaledBitmap(cropped, 640, targetH, true)
        if (scaled !== cropped) cropped.recycle()
        return scaled
    }

    /**
     * Produces a high-contrast black-text-on-white bitmap retaining only bright white/yellow subtitle pixels
     * surrounded by a dark outline/shadow, plus a 16x4 density signature vector for change detection.
     */
    private fun buildStrokeMaskAndSignature(roi: Bitmap): Pair<Bitmap, FloatArray> {
        val w = roi.width
        val h = roi.height
        val pixels = IntArray(w * h)
        roi.getPixels(pixels, 0, w, 0, 0, w, h)

        val luma = ByteArray(w * h)
        val candidate = BooleanArray(w * h)
        for (i in pixels.indices) {
            val c = pixels[i]
            val r = (c ushr 16) and 0xFF
            val g = (c ushr 8) and 0xFF
            val b = c and 0xFF
            val y = (77 * r + 150 * g + 29 * b) ushr 8
            luma[i] = y.toByte()
            val maxC = maxOf(r, g, b)
            val minC = minOf(r, g, b)
            val chroma = maxC - minC
            val isWhiteSub = y >= 202 && chroma <= 52
            val isYellowSub = r >= 195 && g >= 175 && b <= 125
            candidate[i] = isWhiteSub || isYellowSub
        }

        val outPixels = IntArray(w * h)
        val gridW = 16
        val gridH = 4
        val blockHits = IntArray(gridW * gridH)
        val blockTotals = IntArray(gridW * gridH)
        val white = 0xFFFFFFFF.toInt()
        val black = 0xFF000000.toInt()

        for (y in 0 until h) {
            val gy = (y * gridH) / h
            for (x in 0 until w) {
                val idx = y * w + x
                val gx = (x * gridW) / w
                val bIdx = gy * gridW + gx
                blockTotals[bIdx]++

                var keep = false
                if (candidate[idx]) {
                    // Check for dark outline/shadow within radius 2-3 px.
                    val y0 = (y - 3).coerceAtLeast(0)
                    val y1 = (y + 3).coerceAtMost(h - 1)
                    val x0 = (x - 3).coerceAtLeast(0)
                    val x1 = (x + 3).coerceAtMost(w - 1)
                    loop@ for (ny in y0..y1 step 2) {
                        val row = ny * w
                        for (nx in x0..x1 step 2) {
                            if ((luma[row + nx].toInt() and 0xFF) < 78) {
                                keep = true
                                break@loop
                            }
                        }
                    }
                }
                if (keep) {
                    outPixels[idx] = black
                    blockHits[bIdx]++
                } else {
                    outPixels[idx] = white
                }
            }
        }

        val sig = FloatArray(gridW * gridH) { i ->
            if (blockTotals[i] > 0) blockHits[i].toFloat() / blockTotals[i] else 0f
        }
        val maskBmp = Bitmap.createBitmap(outPixels, w, h, Bitmap.Config.ARGB_8888)
        return maskBmp to sig
    }

    private fun signatureDiff(a: FloatArray, b: FloatArray): Float {
        if (a.size != b.size || a.isEmpty()) return 1f
        var sum = 0f
        for (i in a.indices) {
            sum += abs(a[i] - b[i])
        }
        return sum / a.size.toFloat()
    }

    private fun getRecognizer(langHint: String): TextRecognizer = synchronized(lock) {
        val key = when (langHint.trim().lowercase(Locale.US)) {
            "ja" -> "ja"
            "ko" -> "ko"
            "en", "fr", "es", "ru", "latin" -> "latin"
            else -> "zh" // Chinese recognizer covers CJK + embedded Latin cleanly.
        }
        recognizers.getOrPut(key) {
            when (key) {
                "ja" -> TextRecognition.getClient(JapaneseTextRecognizerOptions.Builder().build())
                "ko" -> TextRecognition.getClient(KoreanTextRecognizerOptions.Builder().build())
                "latin" -> TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
                else -> TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
            }
        }
    }

    private suspend fun runOcrWithBox(recognizer: TextRecognizer, bmp: Bitmap): Pair<String, NormalizedRect?> {
        val image = InputImage.fromBitmap(bmp, 0)
        val roiW = bmp.width.coerceAtLeast(1).toFloat()
        val roiH = bmp.height.coerceAtLeast(1).toFloat()
        return suspendCancellableCoroutine { cont ->
            val task: Task<Text> = recognizer.process(image)
            task.addOnSuccessListener { result ->
                if (!cont.isActive) return@addOnSuccessListener
                val text = result.text.orEmpty()
                var minL = Float.MAX_VALUE
                var minT = Float.MAX_VALUE
                var maxR = 0f
                var maxB = 0f
                for (block in result.textBlocks) {
                    val bb = block.boundingBox ?: continue
                    minL = minOf(minL, bb.left.toFloat())
                    minT = minOf(minT, bb.top.toFloat())
                    maxR = maxOf(maxR, bb.right.toFloat())
                    maxB = maxOf(maxB, bb.bottom.toFloat())
                }
                // Map ROI box (x=0.06..0.94, y=0.72..0.96) back to normalized [0..1] full video frame.
                val normBox = if (minL < maxR && minT < maxB) {
                    NormalizedRect(
                        left = (0.06f + (minL / roiW) * 0.88f).coerceIn(0f, 1f),
                        top = (0.72f + (minT / roiH) * 0.24f).coerceIn(0f, 1f),
                        right = (0.06f + (maxR / roiW) * 0.88f).coerceIn(0f, 1f),
                        bottom = (0.72f + (maxB / roiH) * 0.24f).coerceIn(0f, 1f)
                    )
                } else null
                cont.resume(text to normBox)
            }.addOnFailureListener {
                if (cont.isActive) cont.resume("" to null)
            }
        }
    }

    private fun sanitizeOcrLine(raw: String): String {
        val joined = raw.replace("\r", " ")
            .replace("\n", " ")
            .replace(MULTI_SPACE_REGEX, " ")
            .trim()
        if (joined.length < 2) return ""
        val alnumOrCjk = joined.count { it.isLetterOrDigit() || it.code in 0x3040..0x9FFF || it.code in 0xAC00..0xD7AF }
        return if (alnumOrCjk * 2 >= joined.length) joined else ""
    }

    private fun clusterTemporalSamples(
        samples: List<OcrSample>,
        sampleStepMs: Long
    ): List<VodSubtitleCue> {
        if (samples.isEmpty()) return emptyList()
        val clusters = mutableListOf<MutableList<OcrSample>>()
        for (sample in samples) {
            val prevCluster = clusters.lastOrNull()
            val last = prevCluster?.lastOrNull()
            if (prevCluster != null && last != null &&
                sample.timestampMs - last.timestampMs <= sampleStepMs * 2 &&
                normalizedSimilarity(last.text, sample.text) >= 0.78f
            ) {
                prevCluster.add(sample)
            } else {
                clusters.add(mutableListOf(sample))
            }
        }

        return clusters.mapIndexedNotNull { idx, group ->
            val bestText = group.groupingBy { it.text }.eachCount()
                .maxWithOrNull(compareBy<Map.Entry<String, Int>> { it.value }.thenBy { it.key.length })
                ?.key
                ?.trim()
                .orEmpty()
            val unionBox = group.mapNotNull { it.box }.takeIf { it.isNotEmpty() }?.let { boxes ->
                NormalizedRect(
                    left = boxes.minOf { it.left },
                    top = boxes.minOf { it.top },
                    right = boxes.maxOf { it.right },
                    bottom = boxes.maxOf { it.bottom }
                )
            }
            if (bestText.isBlank()) null
            else VodSubtitleCue(
                index = idx,
                startMs = group.first().timestampMs,
                endMs = maxOf(group.last().timestampMs + sampleStepMs, group.first().timestampMs + 1_100L),
                rawText = bestText,
                hardsubBox = unionBox
            )
        }
    }

    private fun normalizedSimilarity(a: String, b: String): Float {
        if (a == b) return 1f
        if (a.isEmpty() || b.isEmpty()) return 0f
        val maxLen = maxOf(a.length, b.length)
        val dist = levenshtein(a.lowercase(Locale.ROOT), b.lowercase(Locale.ROOT))
        return (1f - dist.toFloat() / maxLen.toFloat()).coerceIn(0f, 1f)
    }

    private fun levenshtein(a: String, b: String): Int {
        val m = a.length
        val n = b.length
        if (m == 0) return n
        if (n == 0) return m
        val prev = IntArray(n + 1) { it }
        val cur = IntArray(n + 1)
        for (i in 1..m) {
            cur[0] = i
            val ca = a[i - 1]
            for (j in 1..n) {
                val cost = if (ca == b[j - 1]) 0 else 1
                cur[j] = minOf(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + cost)
            }
            System.arraycopy(cur, 0, prev, 0, n + 1)
        }
        return prev[n]
    }

    companion object {
        private val MULTI_SPACE_REGEX = Regex("\\s+")

        /**
         * Drops static OCR watermarks/banners that persist >= 8s while Silero VAD sees almost no speech.
         */
        internal fun filterStaticWatermarkCues(
            cues: List<VodSubtitleCue>,
            audioActivity20ms: FloatArray?,
            windowStartMs: Long = 0L
        ): List<VodSubtitleCue> {
            if (audioActivity20ms == null || audioActivity20ms.isEmpty() || cues.isEmpty()) return cues
            return cues.filter { cue ->
                val dur = cue.endMs - cue.startMs
                if (dur < 8_000L) return@filter true
                val sIdx = (((cue.startMs - windowStartMs).coerceAtLeast(0L)) / KotlinSubSync.STEP_MS).toInt()
                val eIdx = (((cue.endMs - windowStartMs).coerceAtLeast(0L)) / KotlinSubSync.STEP_MS).toInt()
                if (sIdx >= audioActivity20ms.size) return@filter true
                val from = sIdx.coerceIn(0, audioActivity20ms.lastIndex)
                val to = eIdx.coerceIn(from, audioActivity20ms.lastIndex)
                var sum = 0f
                var count = 0
                for (i in from..to) {
                    sum += audioActivity20ms[i]
                    count++
                }
                val avgSpeech = if (count > 0) sum / count else 1f
                avgSpeech >= 0.12f
            }.mapIndexed { idx, cue -> cue.copy(index = idx) }
        }
    }
}
