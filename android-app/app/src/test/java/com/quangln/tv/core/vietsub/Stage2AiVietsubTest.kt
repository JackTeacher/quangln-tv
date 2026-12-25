package com.quangln.tv.core.vietsub

import com.quangln.tv.core.vod.NormalizedRect
import com.quangln.tv.core.vod.VodSubtitleCue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

class Stage2AiVietsubTest {

    @Test
    fun audioTimeStretcherCompressesOverlongClipsWithoutClipping() {
        val sr = 22_050
        val input = ShortArray(sr * 2) { i ->
            (sin(2.0 * PI * 220.0 * i / sr) * 18_000.0).toInt().toShort()
        }
        val stretched = AudioTimeStretcher.stretchPcm16(input, sr, speedRatio = 1.25f)
        val expected = (input.size / 1.25f).toInt()
        assertTrue(
            "Expected length near $expected, got ${stretched.size}",
            abs(stretched.size - expected) < expected * 0.08
        )
        assertTrue("Expected finite non-silent output", stretched.maxOf { abs(it.toInt()) } > 5_000)

        // fitPcmToSlot leaves short clips untouched and compresses overlong clips
        val shortFit = AudioTimeStretcher.fitPcmToSlot(input, sr, allowedSlotMs = 2_500L)
        assertEquals(input.size, shortFit.size)
        val tightFit = AudioTimeStretcher.fitPcmToSlot(input, sr, allowedSlotMs = 1_550L)
        assertTrue("Expected tightFit (${tightFit.size}) < input (${input.size})", tightFit.size < input.size - 3_000)
    }

    @Test
    fun multiAnchorSubSyncDetectsConstantFpsDriftAndMidMovieCut() {
        // 1) Dialogue-dense anchor picker skips silent intro (0..120s)
        val cues = mutableListOf<VodSubtitleCue>()
        var idx = 0
        for (sec in 180..360 step 4) {
            cues.add(VodSubtitleCue(idx++, sec * 1_000L, (sec + 3) * 1_000L, "Hello $idx"))
        }
        for (sec in 1_600..1_780 step 4) {
            cues.add(VodSubtitleCue(idx++, sec * 1_000L, (sec + 3) * 1_000L, "Mid $idx"))
        }
        for (sec in 2_900..3_080 step 4) {
            cues.add(VodSubtitleCue(idx++, sec * 1_000L, (sec + 3) * 1_000L, "Late $idx"))
        }
        val windows = KotlinSubSync.pickDialogueDenseWindows(cues, totalDurationMs = 3_600_000L)
        assertTrue("Expected 3 dialogue-dense anchors, got $windows", windows.size >= 2)
        assertTrue("Expected first anchor to skip silent intro (0..120s), got ${windows.first()}", windows.first() >= 150_000L)

        // 2) CONSTANT shift
        val constFit = KotlinSubSync.fitMultiAnchorSync(
            listOf(
                SubSyncAnchor(300_000L, 1_400L, 5.1f),
                SubSyncAnchor(1_800_000L, 1_520L, 4.8f),
                SubSyncAnchor(3_000_000L, 1_360L, 5.3f)
            )
        )
        assertTrue(constFit.confident)
        assertEquals("CONSTANT", constFit.mode)
        assertEquals(1_400L, constFit.medianOffsetMs)

        // 3) FPS_DRIFT (e.g., ~+4% drift across 50 min)
        val fpsFit = KotlinSubSync.fitMultiAnchorSync(
            listOf(
                SubSyncAnchor(0L, 0L, 5.0f),
                SubSyncAnchor(1_500_000L, 60_000L, 5.0f),
                SubSyncAnchor(3_000_000L, 120_000L, 5.0f)
            )
        )
        assertTrue(fpsFit.confident)
        assertEquals("FPS_DRIFT", fpsFit.mode)
        val aligned = KotlinSubSync.applyPiecewiseSyncToCues(
            listOf(VodSubtitleCue(0, 1_500_000L, 1_503_000L, "A")),
            fpsFit
        )
        assertTrue(abs(aligned[0].startMs - 1_560_000L) < 1_000L)

        // 4) PIECEWISE_CUT (mid-episode ad splice jump)
        val cutFit = KotlinSubSync.fitMultiAnchorSync(
            listOf(
                SubSyncAnchor(300_000L, 500L, 5.0f),
                SubSyncAnchor(1_800_000L, -11_200L, 5.0f),
                SubSyncAnchor(3_000_000L, -11_000L, 5.0f)
            )
        )
        assertTrue(cutFit.confident)
        assertEquals("PIECEWISE_CUT", cutFit.mode)
        val cutAligned = KotlinSubSync.applyPiecewiseSyncToCues(
            listOf(
                VodSubtitleCue(0, 200_000L, 203_000L, "Early"),
                VodSubtitleCue(1, 2_500_000L, 2_503_000L, "Late")
            ),
            cutFit
        )
        assertEquals(200_500L, cutAligned[0].startMs)
        assertTrue(cutAligned[1].startMs < 2_495_000L)
    }

    @Test
    fun hardsubStaticWatermarkFilterRemovesSilentBannersOnly() {
        val box = NormalizedRect(0.1f, 0.8f, 0.9f, 0.9f)
        val cues = listOf(
            VodSubtitleCue(0, 0L, 12_000L, "CHANNEL LOGO", hardsubBox = box),
            VodSubtitleCue(1, 1_000L, 4_000L, "Spoken line", hardsubBox = box)
        )
        val activity = FloatArray(700) { 0.02f } // virtually silent
        val filtered = HardsubOcrEngine.filterStaticWatermarkCues(cues, activity)
        assertEquals(1, filtered.size)
        assertEquals("Spoken line", filtered[0].rawText)

        val spokenActivity = FloatArray(700) { 0.85f }
        assertEquals(2, HardsubOcrEngine.filterStaticWatermarkCues(cues, spokenActivity).size)
    }

    @Test
    fun onlineSpeakerCasterSeparatesSameGenderSpeakersAndCapsAtFive() {
        val caster = OnlineSpeakerCaster(maxClusters = 5)
        val installed = setOf("cake_5voices", "nghi_deepman", "nghi_minhquang")
        val dim = 16

        fun unitBasis(index: Int): FloatArray = FloatArray(dim) { if (it == index) 1f else 0f }

        val s1a = caster.assignSpeaker(unitBasis(0), true, 120f, 1_000L, SubtitleGenreProfile.MODERN_DRAMA, installed, true)
        val s2 = caster.assignSpeaker(unitBasis(1), true, 128f, 3_000L, SubtitleGenreProfile.MODERN_DRAMA, installed, true)
        val s1b = caster.assignSpeaker(
            FloatArray(dim) { if (it == 0) 0.95f else if (it == 2) 0.1f else 0f },
            true, 122f, 5_000L, SubtitleGenreProfile.MODERN_DRAMA, installed, true
        )

        assertEquals(1, s1a.clusterId)
        assertEquals(2, s2.clusterId)
        assertEquals(1, s1b.clusterId)
        assertNotNull(s1a.voiceId)
        assertNotNull(s2.voiceId)
        assertNotEquals("Expected 2 male speakers to get distinct voices", s1a.voiceId, s2.voiceId)

        // Cap at maxClusters = 5 even with 8 orthogonal speakers
        for (k in 2 until 8) {
            caster.assignSpeaker(unitBasis(k), true, 125f, 10_000L + k * 2_000L, SubtitleGenreProfile.MODERN_DRAMA, installed, true)
        }
        assertEquals(5, caster.clusterCount())
    }

    @Test
    fun unigramTokenizerViterbiEncodesAndDecodesCleanly() {
        val vocab = arrayOf("</s>", "<unk>", "▁", "▁hello", "he", "llo", "▁world", ">>vie<<", "<pad>")
        val map = HashMap<String, Pair<Int, Float>>()
        vocab.forEachIndexed { idx, p ->
            val score = when (p) {
                "▁hello" -> -1.0f
                "▁world" -> -1.2f
                "he", "llo" -> -5.0f
                else -> -3.0f
            }
            map[p] = idx to score
        }
        val tok = UnigramSentencePieceTokenizer(vocab, map, maxPieceLen = 8, unkId = 1, eosId = 0L, padId = 8L, decoderStartId = 8L)
        val ids = tok.encode("hello world")
        assertEquals(listOf(3L, 6L, 0L), ids.toList())
        assertEquals("hello world", tok.decode(listOf(8, 7, 3, 6, 0)))
    }

    @Test
    fun multilingualMarianRoutePlannerHandlesAllVerifiedLanguagesSafely() {
        val enOnly = setOf(OnDeviceTranslatePackId.OPUS_EN_VI.id)
        assertEquals(listOf(OnDeviceTranslatePackId.OPUS_EN_VI), OnDeviceMarianTranslator.selectRouteFor("Hello there", "en", enOnly))
        assertTrue(OnDeviceMarianTranslator.selectRouteFor("你好", "zh", enOnly).isEmpty())

        val enPlusMul = enOnly + OnDeviceTranslatePackId.OPUS_MUL_EN.id
        assertEquals(
            listOf(OnDeviceTranslatePackId.OPUS_MUL_EN, OnDeviceTranslatePackId.OPUS_EN_VI),
            OnDeviceMarianTranslator.selectRouteFor("我们必须离开", "zh", enPlusMul)
        )
        assertEquals(
            listOf(OnDeviceTranslatePackId.OPUS_MUL_EN, OnDeviceTranslatePackId.OPUS_EN_VI),
            OnDeviceMarianTranslator.selectRouteFor("今すぐ出発", "ja", enPlusMul)
        )
        assertEquals(
            listOf(OnDeviceTranslatePackId.OPUS_MUL_EN, OnDeviceTranslatePackId.OPUS_EN_VI),
            OnDeviceMarianTranslator.selectRouteFor("Nous devons partir", "fr", enPlusMul)
        )
        // Korean MUST NOT use broken OPUS_MUL_EN path (verified live -> music notes).
        assertTrue(OnDeviceMarianTranslator.selectRouteFor("지금 떠나야 해요", "ko", enPlusMul).isEmpty())

        val full = enPlusMul + setOf(
            OnDeviceTranslatePackId.OPUS_ZH_EN.id,
            OnDeviceTranslatePackId.OPUS_KO_EN.id,
            OnDeviceTranslatePackId.OPUS_JA_EN.id
        )
        assertEquals(
            listOf(OnDeviceTranslatePackId.OPUS_ZH_EN, OnDeviceTranslatePackId.OPUS_EN_VI),
            OnDeviceMarianTranslator.selectRouteFor("我们走吧", "auto", full)
        )
        assertEquals(
            listOf(OnDeviceTranslatePackId.OPUS_KO_EN, OnDeviceTranslatePackId.OPUS_EN_VI),
            OnDeviceMarianTranslator.selectRouteFor("지금 가요", "auto", full)
        )
        // Japanese prefers OPUS_MUL_EN over OPUS_JA_EN even when both are installed (verified live).
        assertEquals(
            listOf(OnDeviceTranslatePackId.OPUS_MUL_EN, OnDeviceTranslatePackId.OPUS_EN_VI),
            OnDeviceMarianTranslator.selectRouteFor("今すぐ行こう", "auto", full)
        )
    }

    @Test
    fun allStage2ModelArtifactsHaveValidSizeThresholds() {
        val mgr = VietsubModelManager(
            rootDirProvider = { File(System.getProperty("java.io.tmpdir"), "quangln_s2_test") },
            totalRamMbProvider = { 4_096L }
        )
        val sp = mgr.speakerArtifact()
        assertTrue(sp.minBytes in 1L..sp.expectedBytes)
        assertTrue(sp.urls.isNotEmpty() && sp.urls.all { it.startsWith("https://") })

        for (pack in OnDeviceTranslatePackId.entries) {
            val arts = mgr.translatePackArtifacts(pack)
            assertEquals(4, arts.size)
            for (art in arts) {
                assertTrue("Invalid minBytes for ${pack.id}/${art.label}", art.minBytes in 1L..art.expectedBytes)
                assertTrue("Invalid URL for ${pack.id}/${art.label}", art.urls.all { it.startsWith("https://") })
            }
        }
        assertFalse(mgr.state.value.speakerDiarizationReady)
        assertFalse(mgr.state.value.offlineNeuralMultilingualReady)
    }
}
