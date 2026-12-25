package com.quangln.tv.core.vietsub

import com.quangln.tv.core.vod.VodSubtitleCue
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Shared iterative Radix-2 Cooley-Tukey FFT/IFFT used by both SenseVoice Mel-Fbank and KotlinSubSync.
 */
object FftMath {
    fun nextPowerOfTwo(n: Int): Int {
        var p = 1
        while (p < n) p = p shl 1
        return p
    }

    fun fftInPlace(re: FloatArray, im: FloatArray, inverse: Boolean) {
        val n = re.size
        require(n == im.size && n > 0 && (n and (n - 1)) == 0) {
            "FFT length must be a positive power of two (got $n)"
        }

        // Bit-reversal permutation
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while ((j and bit) != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tr = re[i]
                re[i] = re[j]
                re[j] = tr
                val ti = im[i]
                im[i] = im[j]
                im[j] = ti
            }
        }

        val sign = if (inverse) 1.0 else -1.0
        var len = 2
        while (len <= n) {
            val half = len shr 1
            val angleStep = sign * 2.0 * PI / len
            val wStepRe = cos(angleStep)
            val wStepIm = sin(angleStep)

            var i = 0
            while (i < n) {
                var wRe = 1.0
                var wIm = 0.0
                for (k in 0 until half) {
                    val uIdx = i + k
                    val vIdx = uIdx + half
                    val vRe = re[vIdx].toDouble()
                    val vIm = im[vIdx].toDouble()
                    val tRe = (wRe * vRe - wIm * vIm).toFloat()
                    val tIm = (wRe * vIm + wIm * vRe).toFloat()
                    val uRe = re[uIdx]
                    val uIm = im[uIdx]
                    re[uIdx] = uRe + tRe
                    im[uIdx] = uIm + tIm
                    re[vIdx] = uRe - tRe
                    im[vIdx] = uIm - tIm

                    val nextWRe = wRe * wStepRe - wIm * wStepIm
                    wIm = wRe * wStepIm + wIm * wStepRe
                    wRe = nextWRe
                }
                i += len
            }
            len = len shl 1
        }

        if (inverse) {
            val invN = 1f / n.toFloat()
            for (i in 0 until n) {
                re[i] *= invN
                im[i] *= invN
            }
        }
    }
}

/**
 * Cinema-grade subtitle line balancing, minimum duration/gap enforcement, and micro-cue merging.
 */
object SubtitleCinemaFormatter {
    private val SOFT_BREAK_BEFORE = setOf(
        "nhưng", "vì", "nên", "rằng", "nếu", "mà", "khi", "để", "hoặc", "rồi", "và", "tuy", "dù", "hay", "bởi"
    )
    private val BAD_SPLIT_AFTER = setOf(
        "không", "chẳng", "chưa", "đang", "sẽ", "đã", "rất", "quá", "một", "hai", "ba", "bốn", "năm",
        "người", "sư", "tông", "đại", "tiểu", "công", "thái", "vị", "của", "trong", "ngoài"
    )
    private val MULTI_SPACE_REGEX = Regex("\\s+")

    fun formatCueText(raw: String, maxLineChars: Int = 42): String {
        val clean = raw.replace("\r", " ")
            .replace("\n", " ")
            .replace(MULTI_SPACE_REGEX, " ")
            .trim()
        if (clean.length <= maxLineChars || ' ' !in clean) return clean

        val words = clean.split(' ')
        if (words.size < 2) return clean

        var bestSplit = -1
        var bestCost = Float.MAX_VALUE
        var leftLen = 0

        for (i in 0 until words.lastIndex) {
            val w = words[i]
            val next = words[i + 1]
            leftLen += w.length + if (i == 0) 0 else 1
            val rightLen = clean.length - leftLen - 1

            var penalty = abs(leftLen - rightLen).toFloat()
            if (leftLen > maxLineChars + 4) penalty += (leftLen - (maxLineChars + 4)) * 3.0f
            else if (leftLen > maxLineChars) penalty += (leftLen - maxLineChars) * 0.6f
            if (rightLen > maxLineChars + 4) penalty += (rightLen - (maxLineChars + 4)) * 3.0f
            else if (rightLen > maxLineChars) penalty += (rightLen - maxLineChars) * 0.6f

            val lastChar = w.last()
            if (lastChar == ',' || lastChar == '.' || lastChar == '?' || lastChar == '!' || lastChar == ';' || lastChar == '—') {
                penalty -= 28f
            } else if (next.lowercase() in SOFT_BREAK_BEFORE) {
                penalty -= 14f
            }
            if (w.lowercase() in BAD_SPLIT_AFTER) {
                penalty += 24f
            }
            if (i == 0 || i == words.lastIndex - 1) {
                penalty += 14f
            }

            if (penalty < bestCost) {
                bestCost = penalty
                bestSplit = i
            }
        }

        if (bestSplit !in 0 until words.lastIndex) return clean
        val line1 = words.subList(0, bestSplit + 1).joinToString(" ")
        val line2 = words.subList(bestSplit + 1, words.size).joinToString(" ")
        return "$line1\n$line2"
    }

    fun polishTimeline(cues: List<VodSubtitleCue>, maxLineChars: Int = 42): List<VodSubtitleCue> {
        if (cues.isEmpty()) return cues
        val sorted = cues.sortedBy { it.startMs }

        // 1. Merge very short adjacent cues belonging to the same speaker.
        val merged = mutableListOf<VodSubtitleCue>()
        for (cue in sorted) {
            val prev = merged.lastOrNull()
            val prevDur = if (prev != null) prev.endMs - prev.startMs else Long.MAX_VALUE
            val curDur = cue.endMs - cue.startMs
            val gap = if (prev != null) cue.startMs - prev.endMs else Long.MAX_VALUE
            val sameSpeaker = prev != null && (prev.inferredMale == null || cue.inferredMale == null || prev.inferredMale == cue.inferredMale)
            val prevText = prev?.displayText.orEmpty().replace('\n', ' ').trim()
            val curText = cue.displayText.replace('\n', ' ').trim()

            if (prev != null && sameSpeaker && gap in 0L..180L &&
                (prevDur < 850L || curDur < 850L) &&
                prevText.length + curText.length + 1 <= 74 &&
                !prevText.endsWith('.') && !prevText.endsWith('?') && !prevText.endsWith('!')
            ) {
                val combinedRaw = "${prev.rawText.trim()} ${cue.rawText.trim()}".trim()
                val combinedVi = if (prev.translatedText != null || cue.translatedText != null) {
                    "$prevText $curText".trim()
                } else null
                merged[merged.lastIndex] = prev.copy(
                    endMs = maxOf(prev.endMs, cue.endMs),
                    rawText = combinedRaw,
                    translatedText = combinedVi
                )
            } else {
                merged.add(cue)
            }
        }

        // 2. Enforce minimum duration (1.1s), minimum gap (80ms), and balanced 2-line wrapping.
        val polished = ArrayList<VodSubtitleCue>(merged.size)
        for (i in merged.indices) {
            val cue = merged[i]
            val nextStart = merged.getOrNull(i + 1)?.startMs
            val minEnd = cue.startMs + MIN_CUE_DURATION_MS
            val maxAllowedEnd = if (nextStart != null) (nextStart - MIN_GAP_MS).coerceAtLeast(cue.startMs + 450L) else Long.MAX_VALUE
            val finalEnd = maxOf(cue.endMs, minEnd).coerceAtMost(maxAllowedEnd)
            val wrappedVi = cue.translatedText?.let { formatCueText(it, maxLineChars) }
            polished.add(
                cue.copy(
                    index = i,
                    endMs = finalEnd.coerceAtLeast(cue.startMs + 450L),
                    translatedText = wrappedVi
                )
            )
        }
        return polished
    }

    private const val MIN_CUE_DURATION_MS = 1_100L
    private const val MIN_GAP_MS = 80L
}

data class SubSyncResult(
    val offsetMs: Long,
    val fpsScale: Float,
    val zScore: Float,
    val confident: Boolean
)

data class SubSyncAnchor(
    val centerMs: Long,
    val offsetMs: Long,
    val zScore: Float
)

data class PiecewiseSubSyncResult(
    val anchors: List<SubSyncAnchor>,
    val mode: String, // "CONSTANT" | "FPS_DRIFT" | "PIECEWISE_CUT"
    val medianOffsetMs: Long,
    val slope: Float,
    val interceptMs: Long,
    val confident: Boolean
)

/**
 * Pure-math ffsubsync-style subtitle auto-aligner using FFT cross-correlation over a 20ms speech activity grid.
 * Supports both single-window alignment and Multi-Anchor Piecewise Sync 2.0 (FPS drift + mid-movie cuts).
 * Zero API key, runs in <1 second on Android phones and TV Boxes.
 */
object KotlinSubSync {
    const val STEP_MS = 20L

    /**
     * Picks up to [maxAnchors] dialogue-dense window starts across Early (5-28%), Mid (38-62%),
     * and Late (68-90%) bands so silent intros and end credits never starve Auto-Sync.
     */
    fun pickDialogueDenseWindows(
        cues: List<VodSubtitleCue>,
        totalDurationMs: Long,
        windowMs: Long = 55_000L,
        maxAnchors: Int = 3
    ): List<Long> {
        if (cues.isEmpty()) return emptyList()
        val effectiveTotal = maxOf(totalDurationMs, cues.maxOf { it.endMs })
        if (effectiveTotal <= windowMs * 2) return listOf(0L)

        val bands = listOf(
            0.05 to 0.28,
            0.38 to 0.62,
            0.68 to 0.90
        ).take(maxAnchors.coerceIn(1, 3))

        val picked = mutableListOf<Long>()
        val maxStart = (effectiveTotal - windowMs).coerceAtLeast(0L)
        for ((loFrac, hiFrac) in bands) {
            val bandStart = (effectiveTotal * loFrac).toLong().coerceIn(0L, maxStart)
            val bandEnd = (effectiveTotal * hiFrac).toLong().coerceIn(bandStart, maxStart)
            var bestStart = bandStart
            var bestDialogueMs = -1L
            val step = (windowMs / 3).coerceAtLeast(10_000L)
            var s = bandStart
            while (s <= bandEnd) {
                val e = s + windowMs
                var overlapMs = 0L
                for (c in cues) {
                    if (c.endMs <= s) continue
                    if (c.startMs >= e) break
                    overlapMs += (minOf(c.endMs, e) - maxOf(c.startMs, s)).coerceAtLeast(0L)
                }
                if (overlapMs > bestDialogueMs) {
                    bestDialogueMs = overlapMs
                    bestStart = s
                }
                s += step
            }
            if (bestDialogueMs > 2_000L && picked.none { abs(it - bestStart) < windowMs / 2 }) {
                picked.add(bestStart)
            }
        }
        return picked.ifEmpty { listOf(0L) }.sorted()
    }

    /**
     * Combines multiple FFT anchors to distinguish CONSTANT shift, FPS drift (23.976<->25),
     * and mid-episode scene cuts / ad splices.
     */
    fun fitMultiAnchorSync(anchors: List<SubSyncAnchor>): PiecewiseSubSyncResult {
        val valid = anchors.filter { it.zScore >= MULTI_ANCHOR_Z_SCORE }.sortedBy { it.centerMs }
        if (valid.isEmpty()) {
            return PiecewiseSubSyncResult(emptyList(), "CONSTANT", 0L, 0f, 0L, confident = false)
        }
        val sortedOffsets = valid.map { it.offsetMs }.sorted()
        val median = if (sortedOffsets.size % 2 == 1) {
            sortedOffsets[sortedOffsets.size / 2]
        } else {
            (sortedOffsets[sortedOffsets.size / 2 - 1] + sortedOffsets[sortedOffsets.size / 2]) / 2L
        }
        if (valid.size == 1) {
            return PiecewiseSubSyncResult(valid, "CONSTANT", median, 0f, median, confident = valid[0].zScore >= CONFIDENT_Z_SCORE)
        }

        val maxMedianResidual = valid.maxOf { abs(it.offsetMs - median) }
        if (maxMedianResidual <= 350L) {
            return PiecewiseSubSyncResult(valid, "CONSTANT", median, 0f, median, confident = true)
        }

        val first = valid.first()
        val last = valid.last()
        val dt = (last.centerMs - first.centerMs).coerceAtLeast(1L).toDouble()
        val slopeD = (last.offsetMs - first.offsetMs).toDouble() / dt
        val interceptD = first.offsetMs.toDouble() - slopeD * first.centerMs.toDouble()
        val maxLinearResidual = valid.maxOf { a ->
            abs(a.offsetMs.toDouble() - (slopeD * a.centerMs.toDouble() + interceptD))
        }

        return if (maxLinearResidual <= 400.0 && abs(slopeD) in 0.002..0.06) {
            PiecewiseSubSyncResult(
                anchors = valid,
                mode = "FPS_DRIFT",
                medianOffsetMs = median,
                slope = slopeD.toFloat(),
                interceptMs = interceptD.toLong(),
                confident = true
            )
        } else {
            PiecewiseSubSyncResult(
                anchors = valid,
                mode = "PIECEWISE_CUT",
                medianOffsetMs = median,
                slope = 0f,
                interceptMs = median,
                confident = true
            )
        }
    }

    fun applyPiecewiseSyncToCues(
        cues: List<VodSubtitleCue>,
        result: PiecewiseSubSyncResult
    ): List<VodSubtitleCue> {
        if (cues.isEmpty() || !result.confident || result.anchors.isEmpty()) return cues
        val sortedAnchors = result.anchors.sortedBy { it.centerMs }

        fun offsetAt(timeMs: Long): Long = when (result.mode) {
            "FPS_DRIFT" -> (result.slope.toDouble() * timeMs.toDouble() + result.interceptMs.toDouble()).toLong()
            "PIECEWISE_CUT" -> {
                if (timeMs <= sortedAnchors.first().centerMs) {
                    sortedAnchors.first().offsetMs
                } else if (timeMs >= sortedAnchors.last().centerMs) {
                    sortedAnchors.last().offsetMs
                } else {
                    var chosen = sortedAnchors.first().offsetMs
                    for (i in 0 until sortedAnchors.lastIndex) {
                        val a = sortedAnchors[i]
                        val b = sortedAnchors[i + 1]
                        if (timeMs in a.centerMs..b.centerMs) {
                            val diff = abs(b.offsetMs - a.offsetMs)
                            chosen = if (diff > 1_200L) {
                                // Step switch near midpoint for hard cuts / commercial splices
                                if (timeMs - a.centerMs < b.centerMs - timeMs) a.offsetMs else b.offsetMs
                            } else {
                                val frac = (timeMs - a.centerMs).toDouble() / (b.centerMs - a.centerMs).coerceAtLeast(1L).toDouble()
                                (a.offsetMs + (b.offsetMs - a.offsetMs) * frac).toLong()
                            }
                            break
                        }
                    }
                    chosen
                }
            }
            else -> result.medianOffsetMs
        }

        return cues.mapIndexed { idx, cue ->
            val shift = offsetAt(cue.startMs)
            val safeStart = (cue.startMs + shift).coerceAtLeast(0L)
            val dur = (cue.endMs - cue.startMs).coerceAtLeast(500L)
            cue.copy(index = idx, startMs = safeStart, endMs = safeStart + dur)
        }
    }

    fun estimateOffset(
        audioActivity20ms: FloatArray,
        cues: List<VodSubtitleCue>,
        maxOffsetMs: Long = 30_000L
    ): SubSyncResult {
        if (audioActivity20ms.size < 250 || cues.isEmpty()) {
            return SubSyncResult(0L, 1.0f, 0f, false)
        }
        val scales = listOf(1.0f, 23.976f / 25.0f, 25.0f / 23.976f)
        var best = SubSyncResult(0L, 1.0f, 0f, false)

        for (scale in scales) {
            val candidate = correlateForScale(audioActivity20ms, cues, scale, maxOffsetMs)
            // Prefer fpsScale=1.0 unless drift ratio beats it by >= 15%.
            val adjustedScore = if (scale == 1.0f) candidate.zScore else candidate.zScore * 0.87f
            val bestAdjusted = if (best.fpsScale == 1.0f) best.zScore else best.zScore * 0.87f
            if (adjustedScore > bestAdjusted) {
                best = candidate
            }
        }
        return best.copy(confident = best.zScore >= CONFIDENT_Z_SCORE)
    }

    fun applySyncToCues(cues: List<VodSubtitleCue>, result: SubSyncResult): List<VodSubtitleCue> {
        if (cues.isEmpty()) return cues
        return cues.mapIndexed { idx, cue ->
            val scaledStart = (cue.startMs * result.fpsScale).toLong() + result.offsetMs
            val scaledEnd = (cue.endMs * result.fpsScale).toLong() + result.offsetMs
            val safeStart = scaledStart.coerceAtLeast(0L)
            val safeEnd = scaledEnd.coerceAtLeast(safeStart + 500L)
            cue.copy(index = idx, startMs = safeStart, endMs = safeEnd)
        }
    }

    private fun correlateForScale(
        audio: FloatArray,
        cues: List<VodSubtitleCue>,
        fpsScale: Float,
        maxOffsetMs: Long
    ): SubSyncResult {
        val n = audio.size
        val sub = FloatArray(n)
        for (cue in cues) {
            val sMs = (cue.startMs * fpsScale).toLong()
            val eMs = (cue.endMs * fpsScale).toLong()
            val sIdx = (sMs / STEP_MS).toInt()
            val eIdx = (eMs / STEP_MS).toInt()
            if (eIdx < 0 || sIdx >= n) continue
            val from = sIdx.coerceIn(0, n - 1)
            val to = eIdx.coerceIn(from, n - 1)
            for (k in from..to) {
                sub[k] = 1f
            }
        }

        // Zero-mean normalize both timelines
        var audioMean = 0.0
        var subMean = 0.0
        for (i in 0 until n) {
            audioMean += audio[i]
            subMean += sub[i]
        }
        audioMean /= n
        subMean /= n

        val fftLen = FftMath.nextPowerOfTwo(n * 2)
        val aRe = FloatArray(fftLen)
        val aIm = FloatArray(fftLen)
        val sRe = FloatArray(fftLen)
        val sIm = FloatArray(fftLen)
        for (i in 0 until n) {
            aRe[i] = (audio[i] - audioMean).toFloat()
            sRe[i] = (sub[i] - subMean).toFloat()
        }

        FftMath.fftInPlace(aRe, aIm, inverse = false)
        FftMath.fftInPlace(sRe, sIm, inverse = false)

        // Cross-spectrum: A * conj(S) -> positive lag means audio occurs later than sub (shift sub +lag).
        for (i in 0 until fftLen) {
            val ar = aRe[i]
            val ai = aIm[i]
            val sr = sRe[i]
            val si = sIm[i]
            aRe[i] = ar * sr + ai * si
            aIm[i] = ai * sr - ar * si
        }
        FftMath.fftInPlace(aRe, aIm, inverse = true)

        val maxLag = (maxOffsetMs / STEP_MS).toInt().coerceIn(10, n - 1)
        var peakVal = Float.NEGATIVE_INFINITY
        var peakLag = 0
        var sum = 0.0
        var sumSq = 0.0
        var count = 0

        for (lag in -maxLag..maxLag) {
            val idx = if (lag >= 0) lag else fftLen + lag
            val v = aRe[idx]
            sum += v
            sumSq += v.toDouble() * v.toDouble()
            count++
            if (v > peakVal) {
                peakVal = v
                peakLag = lag
            }
        }
        if (count <= 1) return SubSyncResult(0L, fpsScale, 0f, false)
        val mean = sum / count
        val variance = (sumSq / count - mean * mean).coerceAtLeast(1e-9)
        val std = sqrt(variance)
        val z = ((peakVal - mean) / std).toFloat()
        return SubSyncResult(
            offsetMs = peakLag * STEP_MS,
            fpsScale = fpsScale,
            zScore = z,
            confident = z >= CONFIDENT_Z_SCORE
        )
    }

    private const val CONFIDENT_Z_SCORE = 3.2f
    private const val MULTI_ANCHOR_Z_SCORE = 3.0f
}
