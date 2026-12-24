package com.quangln.tv.core.vietsub

import com.quangln.tv.core.vod.VodSubtitleCue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

class ZeroApiVietsubMathTest {

    @Test
    fun `kotlinSubSync recovers positive and negative offsets`() {
        val totalMs = 90_000L
        val step = KotlinSubSync.STEP_MS
        val n = (totalMs / step).toInt()
        val audio = FloatArray(n)

        // Create pseudo-dialogue bursts inside audio timeline
        val trueRanges = listOf(
            6_000L to 8_800L,
            13_200L to 15_900L,
            21_500L to 24_100L,
            30_000L to 33_400L,
            40_200L to 42_600L,
            48_000L to 51_500L,
            58_700L to 61_900L,
            69_000L to 72_200L,
            78_400L to 81_000L
        )
        for ((s, e) in trueRanges) {
            val i0 = (s / step).toInt()
            val i1 = (e / step).toInt().coerceAtMost(n - 1)
            for (i in i0..i1) audio[i] = 0.95f
        }

        // Case 1: subtitles appear 3400ms early -> expected offset +3400ms
        val earlyCues = trueRanges.mapIndexed { idx, (s, e) ->
            VodSubtitleCue(idx, s - 3_400L, e - 3_400L, "line $idx")
        }
        val resPos = KotlinSubSync.estimateOffset(audio, earlyCues)
        assertTrue("Expected confident positive sync, got $resPos", resPos.confident)
        assertTrue("Expected +3400ms (±80ms), got ${resPos.offsetMs}", abs(resPos.offsetMs - 3_400L) <= 80L)

        // Case 2: subtitles appear 5200ms late -> expected offset -5200ms
        val lateCues = trueRanges.mapIndexed { idx, (s, e) ->
            VodSubtitleCue(idx, s + 5_200L, e + 5_200L, "line $idx")
        }
        val resNeg = KotlinSubSync.estimateOffset(audio, lateCues)
        assertTrue("Expected confident negative sync, got $resNeg", resNeg.confident)
        assertTrue("Expected -5200ms (±80ms), got ${resNeg.offsetMs}", abs(resNeg.offsetMs - (-5_200L)) <= 80L)
    }

    @Test
    fun `subtitleCinemaFormatter wraps balanced 2 lines at punctuation or conjunction`() {
        val sample = "Chúng ta phải rời khỏi nơi này ngay lập tức, trước khi trời tối hẳn."
        val formatted = SubtitleCinemaFormatter.formatCueText(sample, maxLineChars = 42)
        val lines = formatted.split('\n')
        assertEquals(2, lines.size)
        assertTrue("First line should break neatly after comma: '${lines[0]}'", lines[0].endsWith(","))
        assertTrue("Lines should be reasonably balanced: ${lines.map { it.length }}", abs(lines[0].length - lines[1].length) <= 22)
    }

    @Test
    fun `yinPitchGenderEstimator detects male 120Hz and female 220Hz`() {
        val sampleRate = 16_000
        val samples = 16_000 // 1s
        val maleWave = ShortArray(samples) { n ->
            (sin(2.0 * PI * 120.0 * n / sampleRate) * 14_000.0).toInt().toShort()
        }
        val femaleWave = ShortArray(samples) { n ->
            (sin(2.0 * PI * 220.0 * n / sampleRate) * 14_000.0).toInt().toShort()
        }

        val maleHint = YinPitchGenderEstimator.analyzeUtterance(maleWave)
        val femaleHint = YinPitchGenderEstimator.analyzeUtterance(femaleWave)
        assertEquals(true, maleHint.inferredMale)
        assertEquals(false, femaleHint.inferredMale)
        assertTrue("Male F0 expected ~120Hz, got ${maleHint.medianF0Hz}", abs(maleHint.medianF0Hz - 120f) < 6f)
        assertTrue("Female F0 expected ~220Hz, got ${femaleHint.medianF0Hz}", abs(femaleHint.medianF0Hz - 220f) < 8f)
    }

    @Test
    fun `senseVoice applyLfr matches sherpa-onnx edge padding`() {
        // 4 frames, dim=2: [1,1], [2,2], [3,3], [4,4]
        val input = floatArrayOf(
            1f, 1f,
            2f, 2f,
            3f, 3f,
            4f, 4f
        )
        // windowSize=3 (leftContext=1), windowShift=2 -> outputFrames = 1 + (4-1)/2 = 2
        // Frame 0 (center=0): [f0, f0, f1] = [1,1, 1,1, 2,2]
        // Frame 1 (center=2): [f1, f2, f3] = [2,2, 3,3, 4,4]
        val out = SenseVoiceOnnxEngine.applyLfr(input, inputDim = 2, windowSize = 3, windowShift = 2)
        val expected = floatArrayOf(
            1f, 1f, 1f, 1f, 2f, 2f,
            2f, 2f, 3f, 3f, 4f, 4f
        )
        assertEquals(expected.size, out.size)
        for (i in expected.indices) {
            assertEquals(expected[i], out[i], 1e-5f)
        }
    }

    @Test
    fun `asrHallucinationFilter blocks boilerplate and repetition but keeps real speech`() {
        assertNull(AsrHallucinationFilter.sanitize("Thank you for watching!", 2_500L, "<|Speech|>"))
        assertNull(AsrHallucinationFilter.sanitize("请不吝点赞订阅转发", 2_000L, "<|Speech|>"))
        assertNull(AsrHallucinationFilter.sanitize("uh uh uh uh uh uh uh uh", 3_000L, "<|Speech|>"))
        assertNull(AsrHallucinationFilter.sanitize("嗯", 2_000L, "<|BGM|>"))
        assertNotNull(AsrHallucinationFilter.sanitize("We need to leave before dawn.", 2_500L, "<|Speech|>"))
    }

    @Test
    fun `vietsubModelManager initializes without NPE and refreshes state safely`() {
        val tempDir = java.nio.file.Files.createTempDirectory("vietsub_mgr_test").toFile()
        try {
            val manager = VietsubModelManager(
                rootDirProvider = { tempDir },
                totalRamMbProvider = { 2048L }
            )
            val initial = manager.state.value
            assertEquals(false, initial.vadReady)
            assertEquals(false, initial.senseVoiceReady)
            assertEquals(true, initial.isLowRamDevice)
            assertEquals(2048L, initial.ramTotalMb)
            assertEquals(false, initial.downloading)

            manager.refreshState()
            val refreshed = manager.state.value
            assertEquals(false, refreshed.vadReady)
            assertEquals(false, refreshed.senseVoiceReady)
            assertEquals(true, refreshed.isLowRamDevice)
            assertEquals(2048L, refreshed.ramTotalMb)
            assertEquals(false, refreshed.downloading)

            manager.release()
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
