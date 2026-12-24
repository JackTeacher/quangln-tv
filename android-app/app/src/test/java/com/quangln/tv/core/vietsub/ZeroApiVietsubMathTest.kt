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

    @Test
    fun `subtitleContextTranslator parses numbered multi-line and single-line LLM output`() {
        val multi = "⟦0⟧ Đùa tôi à?\n⟦1⟧ Chuyện quái gì đang xảy ra vậy!"
        val parsedMulti = SubtitleContextTranslator.parseNumberedBatchOutput(multi, expectedCount = 2)
        assertNotNull(parsedMulti)
        assertEquals(listOf("Đùa tôi à?", "Chuyện quái gì đang xảy ra vậy!"), parsedMulti)

        val single = "⟦0⟧ Chúng ta phải rời đi ngay!"
        val parsedSingle = SubtitleContextTranslator.parseNumberedBatchOutput(single, expectedCount = 1)
        assertEquals(listOf("Chúng ta phải rời đi ngay!"), parsedSingle)

        val bracketed = "[0] Cẩn thận phía sau!\n[1] Đi thôi!"
        val parsedBracket = SubtitleContextTranslator.parseNumberedBatchOutput(bracketed, expectedCount = 2)
        assertEquals(listOf("Cẩn thận phía sau!", "Đi thôi!"), parsedBracket)

        assertNull(SubtitleContextTranslator.parseNumberedBatchOutput("không đúng định dạng", expectedCount = 2))
    }

    @Test
    fun `subtitleContextTranslator polishes idioms and emotions while keeping documentary neutral`() {
        val angryLine = SubtitleContextTranslator.polishWithEmotionAndGenre(
            text = "Bạn đang đùa tôi à",
            genre = SubtitleGenreProfile.MODERN_DRAMA,
            emotionTag = "<|ANGRY|>"
        )
        assertEquals("Đùa tôi à!", angryLine)

        val wuxiaLine = SubtitleContextTranslator.polishWithEmotionAndGenre(
            text = "Xin hỏi bạn là ai",
            genre = SubtitleGenreProfile.ANCIENT_WUXIA,
            emotionTag = "<|NEUTRAL|>"
        )
        assertTrue("Expected Wuxia phrasing, got '$wuxiaLine'", wuxiaLine.contains("các hạ") || wuxiaLine.contains("ngươi"))

        val docLine = SubtitleContextTranslator.polishWithEmotionAndGenre(
            text = "Bạn đang đùa tôi à",
            genre = SubtitleGenreProfile.DOCUMENTARY,
            emotionTag = "<|NEUTRAL|>"
        )
        assertEquals("Bạn đang đùa tôi à", docLine)
    }

    @Test
    fun `liveAudioTapProcessor findBestEnergyValleySplit picks quiet dip in tail`() {
        val total = 16_000 // 1s
        val samples = ShortArray(total) { 12_000 } // Loud speech throughout
        // Insert a quiet valley between 12_800 and 13_440 (2 frames of 320 samples)
        for (i in 12_800 until 13_440) {
            samples[i] = 10
        }
        val split = com.quangln.tv.core.player.LiveAudioTapProcessor.findBestEnergyValleySplit(
            samples = samples,
            count = total,
            searchTailSamples = 5_120,
            stepSamples = 320
        )
        assertTrue("Expected split inside quiet valley [12800..13440], got $split", split in 12_800..13_440)
    }

    @Test
    fun `vietnameseEspeakLexicon loads exact tones normalizes numbers and builds piper ids`() {
        val candidates = listOf(
            java.io.File("src/main/assets/vi_espeak_lexicon.tsv"),
            java.io.File("app/src/main/assets/vi_espeak_lexicon.tsv")
        )
        val lexFile = candidates.firstOrNull { it.exists() }
            ?: error("Could not locate vi_espeak_lexicon.tsv")
        val phonemizer = lexFile.inputStream().use { VietnameseEspeakPhonemizer.fromStream(it) }
        assertTrue("Expected >= 6000 lexicon entries, got ${phonemizer.size}", phonemizer.size >= 6_000)

        assertEquals("mˈaːɜ", phonemizer.lookupWord("má"))
        assertEquals("ɗˈy2ŋ", phonemizer.lookupWord("đừng"))
        assertEquals("wˈaɪfaɪ", phonemizer.lookupWord("wifi"))

        val norm = VietnameseTextNormalizer.normalizeForSpeech("Lúc 14:30, giảm 100% giá 25000 đồng!")
        assertTrue("Expected time normalized, got '$norm'", norm.contains("mười bốn giờ ba mươi"))
        assertTrue("Expected percent normalized, got '$norm'", norm.contains("một trăm phần trăm"))
        assertTrue("Expected currency normalized, got '$norm'", norm.contains("hai mươi lăm nghìn đồng"))

        val idMap = mapOf("_" to 0, "^" to 1, "$" to 2, "m" to 25, "ˈ" to 120, "a" to 14, "ː" to 122, "ɜ" to 62)
        val ids = phonemizer.toPiperPhonemeIds("mˈaːɜ", idMap)
        assertEquals(1L, ids.first())
        assertEquals(2L, ids.last())
        assertEquals(0L, ids[1])
        assertTrue("Expected interleaved PAD zeros", ids.size == 13)
    }

    @Test
    fun `dubbingVoiceManager initializes safely and catalog has unique ids`() {
        val packIds = DubbingVoiceCatalog.packs.map { it.packId }
        assertEquals(packIds.size, packIds.distinct().size)
        val speakerIds = DubbingVoiceCatalog.allSpeakers().map { it.voiceId }
        assertEquals(speakerIds.size, speakerIds.distinct().size)
        assertTrue("Expected >= 15 curated speakers, got ${speakerIds.size}", speakerIds.size >= 15)

        val tempDir = java.nio.file.Files.createTempDirectory("dub_voice_test").toFile()
        try {
            val mgr = DubbingVoiceManager(rootDirProvider = { tempDir }, totalRamMbProvider = { 2048L })
            assertEquals(true, mgr.isLowRamDevice)
            assertEquals(false, mgr.state.value.hasAnyVoiceInstalled)
            mgr.refreshState()
            assertEquals(0, mgr.state.value.installedPackIds.size)
            mgr.release()
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun `piperEmotionDirector differentiates emotions genres and casts installed voices`() {
        val sad = VietnamesePiperTtsEngine.computeEmotionScales(
            cleanedText = "Đừng rời đi",
            emotionTag = "<|SAD|>",
            genre = SubtitleGenreProfile.MODERN_DRAMA
        )
        val angry = VietnamesePiperTtsEngine.computeEmotionScales(
            cleanedText = "Dừng lại ngay!",
            emotionTag = "<|ANGRY|>",
            genre = SubtitleGenreProfile.ACTION_CRIME
        )
        val wuxia = VietnamesePiperTtsEngine.computeEmotionScales(
            cleanedText = "Tại hạ xin hỏi một câu",
            emotionTag = "<|NEUTRAL|>",
            genre = SubtitleGenreProfile.ANCIENT_WUXIA
        )
        assertTrue("SAD should be slower than ANGRY: ${sad.lengthScale} vs ${angry.lengthScale}", sad.lengthScale > angry.lengthScale)
        assertTrue("ANGRY should have higher expressiveness noiseScale than SAD", angry.noiseScale > sad.noiseScale)
        assertTrue("WUXIA should be steadier than ANGRY", wuxia.lengthScale > angry.lengthScale)

        val installed = setOf("cake_5voices", "vn_tramvang", "nghi_minhkhang")
        val wuxiaMale = VietnamesePiperTtsEngine.resolveSpeaker("auto", "auto", wantMale = true, SubtitleGenreProfile.ANCIENT_WUXIA, true, installed)
        assertEquals("vn_tramvang", wuxiaMale?.voiceId)
        val comedyMale = VietnamesePiperTtsEngine.resolveSpeaker("auto", "auto", wantMale = true, SubtitleGenreProfile.ANIME_SCHOOL, true, installed)
        assertEquals("nghi_minhkhang", comedyMale?.voiceId)
        val dramaFemale = VietnamesePiperTtsEngine.resolveSpeaker("auto", "auto", wantMale = false, SubtitleGenreProfile.MODERN_DRAMA, true, installed)
        assertEquals("cake_ngoclan", dramaFemale?.voiceId)
    }
}
