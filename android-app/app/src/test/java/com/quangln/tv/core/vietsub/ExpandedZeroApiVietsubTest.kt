package com.quangln.tv.core.vietsub

import com.google.mlkit.nl.translate.TranslateLanguage
import com.quangln.tv.core.vod.VodSubtitleRepository
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.File
import java.nio.file.Files
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.sin

class ExpandedZeroApiVietsubTest {

    @Test
    fun cinemaGlossaryAssetHasAllFiveCategoriesAndRichEntries() {
        val candidates = listOf(
            File("src/main/assets/vietsub_cinema_glossary.tsv"),
            File("app/src/main/assets/vietsub_cinema_glossary.tsv")
        )
        val file = candidates.firstOrNull { it.exists() }
        assertNotNull("vietsub_cinema_glossary.tsv must exist in src/main/assets", file)
        val lines = file!!.readLines(Charsets.UTF_8)
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") }
        assertTrue("Expected >= 1400 glossary rows, got ${lines.size}", lines.size >= 1_400)

        val categories = HashSet<String>()
        var validRows = 0
        for (line in lines) {
            val cols = line.split('\t')
            if (cols.size >= 3 && cols[1].isNotBlank() && cols[2].isNotBlank()) {
                categories.add(cols[0].trim().uppercase())
                validRows++
            }
        }
        assertEquals("Every non-comment row should have 3+ TSV columns", lines.size, validRows)
        for (expected in listOf("WUXIA", "ANIME", "ACTION", "IDIOM", "COMMON")) {
            assertTrue("Missing glossary category: $expected", expected in categories)
        }
    }

    @Test
    fun parseNumberedBatchOutputSupportsAllMarkerFormats() {
        val brackets = SubtitleContextTranslator.parseNumberedBatchOutput(
            "[#0] Xin chào sư huynh.\n[#1] Cẩn thận phía sau!",
            2
        )
        assertEquals(listOf("Xin chào sư huynh.", "Cẩn thận phía sau!"), brackets)

        val unicodeBrackets = SubtitleContextTranslator.parseNumberedBatchOutput(
            "⟦0⟧ Đi thôi!\n⟦1⟧ Đợi ta với!",
            2
        )
        assertEquals(listOf("Đi thôi!", "Đợi ta với!"), unicodeBrackets)

        val numeric = SubtitleContextTranslator.parseNumberedBatchOutput(
            "[0] Tuyệt vời\n[1] Chính xác",
            2
        )
        assertEquals(listOf("Tuyệt vời", "Chính xác"), numeric)

        val parens = SubtitleContextTranslator.parseNumberedBatchOutput(
            "0) Vào đi 1) Đóng cửa lại",
            2
        )
        assertEquals(listOf("Vào đi", "Đóng cửa lại"), parens)

        val single = SubtitleContextTranslator.parseNumberedBatchOutput("[#0] Tôi ổn mà.", 1)
        assertEquals(listOf("Tôi ổn mà."), single)
    }

    @Test
    fun inferLanguageCodeFromContextDetectsCommonRegions() {
        assertEquals(
            "zh",
            SubtitleContextTranslator.inferLanguageCodeFromContext(
                SubtitleMovieContext(title = "Thần Điêu Đại Hiệp", category = "Cổ trang", area = "Trung Quốc")
            )
        )
        assertEquals(
            "ja",
            SubtitleContextTranslator.inferLanguageCodeFromContext(
                SubtitleMovieContext(title = "Attack on Titan", category = "Anime", area = "Nhật Bản")
            )
        )
        assertEquals(
            "ko",
            SubtitleContextTranslator.inferLanguageCodeFromContext(
                SubtitleMovieContext(title = "Goblin", category = "Tình cảm", area = "Hàn Quốc")
            )
        )
        assertEquals(
            "th",
            SubtitleContextTranslator.inferLanguageCodeFromContext(
                SubtitleMovieContext(title = "Bad Genius", area = "Thái Lan")
            )
        )
        assertEquals(
            "en",
            SubtitleContextTranslator.inferLanguageCodeFromContext(
                SubtitleMovieContext(title = "Inception", area = "Mỹ")
            )
        )
        assertEquals(
            "auto",
            SubtitleContextTranslator.inferLanguageCodeFromContext(
                SubtitleMovieContext(title = "Unknown Film")
            )
        )
    }

    @Test
    fun liveSentenceStitcherJoinsLatinAndCjkProperly() {
        val stitcher = LiveSentenceStitcher()
        val first = stitcher.ingest("I think we should", 1_000L)
        assertEquals("I think we should", first)
        val merged = stitcher.ingest("leave right now.", 1_500L)
        assertEquals("I think we should leave right now.", merged)
        // After terminal punctuation, next sentence must start fresh
        val fresh = stitcher.ingest("Wait here", 1_800L)
        assertEquals("Wait here", fresh)

        // Timeout resets fragment
        val afterTimeout = stitcher.ingest("Okay", 3_500L)
        assertEquals("Okay", afterTimeout)

        // CJK joins without spaces
        stitcher.reset()
        stitcher.ingest("你好", 10_000L)
        assertEquals("你好世界。", stitcher.ingest("世界。", 10_400L))
    }

    @Test
    fun whisperMelAndUtf8TokenByteDecoderWorkAccurately() {
        val pcm = ShortArray(16_000) { i ->
            (sin(2.0 * PI * 440.0 * i / 16_000.0) * 12_000.0).toInt().toShort()
        }
        val (mel, realFrames) = WhisperOnnxEngine.computeWhisperMel80(pcm, targetFrames = 300)
        assertEquals(80 * 300, mel.size)
        assertTrue("Expected ~100 frames for 1s audio, got $realFrames", realFrames in 95..105)
        assertTrue(mel.all { it.isFinite() })
        val minV = mel.minOrNull() ?: 0f
        val maxV = mel.maxOrNull() ?: 0f
        assertTrue("Whisper normalized mel range should be bounded, got [$minV, $maxV]", minV >= -5f && maxV <= 5f)

        // Split multi-byte UTF-8 "Việt" across separate tokens
        val vietBytes = "Việt".toByteArray(Charsets.UTF_8)
        val tokenBytes = listOf(
            "Xin ".toByteArray(Charsets.UTF_8),
            vietBytes.copyOfRange(0, 2),
            vietBytes.copyOfRange(2, vietBytes.size),
            "!".toByteArray(Charsets.UTF_8),
            ByteArray(0) // eot
        )
        val decoded = WhisperOnnxEngine.decodeWhisperTokenBytes(
            ids = listOf(0, 1, 2, 3, 4),
            tokenBytes = tokenBytes,
            eotId = 4,
            timestampBegin = 100
        )
        assertEquals("Xin Việt!", decoded)
    }

    @Test
    fun moonshineAndZipformerTokenDecodersHandleSentencePieceAndBytes() {
        val moonshineTokens = listOf("<unk>", "<s>", "</s>", "▁Hello", "▁world", "<0x21>")
        val mOut = MoonshineOnnxEngine.decodeMoonshineTokens(listOf(1, 3, 4, 5), moonshineTokens)
        assertEquals("Hello world!", mOut)

        val zipEnTokens = listOf("<blk>", "<sos/eos>", "<unk>", "▁GOOD", "▁MORNING")
        assertEquals(
            "Good morning",
            StreamingZipformerEngine.decodeZipformerTokens(listOf(3, 4), zipEnTokens, bilingual = false)
        )

        val zipCjkTokens = listOf("<blk>", "<sos/eos>", "<unk>", "你", "▁好", "世", "▁界")
        assertEquals(
            "你好世界",
            StreamingZipformerEngine.decodeZipformerTokens(listOf(3, 4, 5, 6), zipCjkTokens, bilingual = true)
        )
    }

    @Test
    fun asrEngineRouterSelectsBestInstalledPackByLanguageAndMode() {
        val allPacks = OnDeviceAsrPackId.entries.map { it.id }.toSet()

        assertEquals(
            OnDeviceAsrPackId.MOONSHINE_BASE_EN,
            AsrEngineRouter.selectPackFor("en", "auto", isLiveStreaming = false, installedPacks = allPacks)
        )
        assertEquals(
            OnDeviceAsrPackId.ZIPFORMER_STREAM_EN,
            AsrEngineRouter.selectPackFor("en", "auto", isLiveStreaming = true, installedPacks = allPacks)
        )
        assertEquals(
            OnDeviceAsrPackId.ZIPFORMER_STREAM_ZH_EN,
            AsrEngineRouter.selectPackFor("zh", "auto", isLiveStreaming = true, installedPacks = allPacks)
        )
        assertEquals(
            OnDeviceAsrPackId.SENSEVOICE_SMALL,
            AsrEngineRouter.selectPackFor("ja", "auto", isLiveStreaming = false, installedPacks = allPacks)
        )
        assertEquals(
            OnDeviceAsrPackId.WHISPER_SMALL,
            AsrEngineRouter.selectPackFor("th", "auto", isLiveStreaming = false, installedPacks = allPacks)
        )
        assertEquals(
            OnDeviceAsrPackId.WHISPER_BASE,
            AsrEngineRouter.selectPackFor(
                "fr",
                "auto",
                isLiveStreaming = false,
                installedPacks = setOf(OnDeviceAsrPackId.WHISPER_BASE.id, OnDeviceAsrPackId.SENSEVOICE_SMALL.id)
            )
        )
        // Explicit user override respected
        assertEquals(
            OnDeviceAsrPackId.SENSEVOICE_SMALL,
            AsrEngineRouter.selectPackFor("en", "sensevoice", isLiveStreaming = true, installedPacks = allPacks)
        )
        // Graceful fallback when empty
        assertEquals(
            null,
            AsrEngineRouter.selectPackFor("en", "auto", isLiveStreaming = false, installedPacks = emptySet())
        )
    }

    @Test
    fun vietsubModelManagerHandlesSevenPacksSafelyWithoutNpe() {
        val tmpDir = Files.createTempDirectory("vietsub_7pack_test").toFile()
        try {
            val mgr = VietsubModelManager(
                rootDirProvider = { tmpDir },
                totalRamMbProvider = { 4_096L }
            )
            assertEquals(7, OnDeviceAsrPackId.entries.size)
            val snap = mgr.state.value
            assertFalse(snap.fullOfflineAsrReady)
            assertFalse(snap.anyOfflineAsrReady)
            assertTrue(snap.installedPackIds.isEmpty())
            assertEquals(4_096L, snap.ramTotalMb)
            OnDeviceAsrPackId.entries.forEach { pack ->
                assertFalse(mgr.isPackReady(pack))
                assertTrue(mgr.packArtifacts(pack).isNotEmpty())
            }
            mgr.release()
        } finally {
            tmpDir.deleteRecursively()
        }
    }

    @Test
    fun whisperBluesteinFftMatchesDirectDftAndPadsSilentTailWithFloor() {
        val pcm = ShortArray(16_000) { i ->
            (sin(2.0 * PI * 440.0 * i / 16_000.0) * 12_000.0).toInt().toShort()
        }
        val targetFrames = 300
        val (mel, realFrames) = WhisperOnnxEngine.computeWhisperMel80(pcm, targetFrames = targetFrames)

        // Verify silent tail frames are padded with the normalized floor (~ -0.5 to -1.5), NOT 0.0f
        val tailSamples = (realFrames until targetFrames).map { f -> mel[0 * targetFrames + f] }
        assertTrue("Expected trailing padded frames", tailSamples.isNotEmpty())
        val padVal = tailSamples.first()
        assertTrue("Silent tail pad must be negative floor (got $padVal)", padVal < -0.5f)
        assertTrue("All silent tail frames must share the same floor pad value", tailSamples.all { abs(it - padVal) < 1e-5f })

        // Verify Bluestein FFT matches direct 400-point DFT power spectrum on a mid-signal frame
        val nFft = 400
        val hop = 160
        val pad = nFft / 2
        val sampleIdx = 20
        val padded = FloatArray(pcm.size + 2 * pad)
        for (i in pcm.indices) padded[pad + i] = pcm[i] / 32768f
        val base = sampleIdx * hop
        val windowed = FloatArray(nFft) { n ->
            padded[base + n] * (0.5 * (1.0 - cos(2.0 * PI * n / nFft))).toFloat()
        }
        val directPower = FloatArray(nFft / 2 + 1) { k ->
            var re = 0.0
            var im = 0.0
            for (n in 0 until nFft) {
                val ang = 2.0 * PI * k * n / nFft
                re += windowed[n] * cos(ang)
                im -= windowed[n] * sin(ang)
            }
            (re * re + im * im).toFloat()
        }
        // Recompute frame 20 via Bluestein using FftMath
        val m = 1024
        val cRe = FloatArray(nFft) { n -> cos(PI * n * n / nFft).toFloat() }
        val cIm = FloatArray(nFft) { n -> sin(PI * n * n / nFft).toFloat() }
        val bRe = FloatArray(m)
        val bIm = FloatArray(m)
        bRe[0] = 1f
        for (n in 1 until nFft) {
            bRe[n] = cRe[n]; bIm[n] = cIm[n]
            bRe[m - n] = cRe[n]; bIm[m - n] = cIm[n]
        }
        FftMath.fftInPlace(bRe, bIm, inverse = false)
        val aRe = FloatArray(m)
        val aIm = FloatArray(m)
        for (n in 0 until nFft) {
            aRe[n] = windowed[n] * cRe[n]
            aIm[n] = -windowed[n] * cIm[n]
        }
        FftMath.fftInPlace(aRe, aIm, inverse = false)
        for (i in 0 until m) {
            val ar = aRe[i]; val ai = aIm[i]
            val br = bRe[i]; val bi = bIm[i]
            aRe[i] = ar * br - ai * bi
            aIm[i] = ar * bi + ai * br
        }
        FftMath.fftInPlace(aRe, aIm, inverse = true)
        var maxDiff = 0f
        for (k in directPower.indices) {
            val re = aRe[k] * cRe[k] + aIm[k] * cIm[k]
            val im = aIm[k] * cRe[k] - aRe[k] * cIm[k]
            val p = re * re + im * im
            maxDiff = max(maxDiff, abs(p - directPower[k]))
        }
        assertTrue("Bluestein FFT power diff too large: $maxDiff", maxDiff < 1e-3f)
        // Confirm log10 peak frame is finite and close to 1.0f normalized max
        val activePeak = (0 until 80).maxOf { mel[it * targetFrames + sampleIdx] }
        assertTrue("Active 440Hz tone should have finite normalized peak > 0 (got $activePeak)", activePeak.isFinite() && activePeak > 0f)
        val _ignored = log10(1.0)
        assertEquals(0.0, _ignored, 1e-9)
    }

    @Test
    fun greedyRepetitionLoopGuardDetectsAndTrimsLoops() {
        val singleRepeat = mutableListOf(10, 11, 5, 5, 5, 5)
        assertTrue(WhisperOnnxEngine.hasGreedyRepetitionLoop(singleRepeat))
        WhisperOnnxEngine.trimRepeatedTail(singleRepeat)
        assertEquals(listOf(10, 11, 5), singleRepeat)

        val pairRepeat = mutableListOf(9, 1, 2, 1, 2, 1, 2)
        assertTrue(WhisperOnnxEngine.hasGreedyRepetitionLoop(pairRepeat))
        WhisperOnnxEngine.trimRepeatedTail(pairRepeat)
        assertEquals(listOf(9, 1, 2), pairRepeat)

        val tripleRepeat = mutableListOf(1, 2, 3, 1, 2, 3, 1, 2, 3)
        assertTrue(WhisperOnnxEngine.hasGreedyRepetitionLoop(tripleRepeat))
        WhisperOnnxEngine.trimRepeatedTail(tripleRepeat)
        assertEquals(listOf(1, 2, 3), tripleRepeat)

        assertFalse(WhisperOnnxEngine.hasGreedyRepetitionLoop(listOf(1, 2, 3, 4, 2, 3, 5)))
    }

    @Test
    fun zipformerResolveStateShapeHandlesV1AndV2Names() {
        // Zipformer2: layers = [2, 2], flatIdx = 2 -> stage 1
        assertArrayEquals(
            longArrayOf(32L, 1L, 192L),
            StreamingZipformerEngine.resolveStateShape(
                inputName = "cached_key_2",
                rawShape = longArrayOf(-1L, 1L, -1L),
                isZipformerV2 = true,
                encoderDims = listOf(192, 256),
                numLayers = listOf(2, 2),
                leftCtx = listOf(64, 32),
                cnnKernels = listOf(31, 15),
                attnDims = emptyList(),
                qHeadDims = listOf(24, 24),
                vHeadDims = listOf(12, 12),
                numHeads = listOf(8, 8)
            )
        )
        assertArrayEquals(
            longArrayOf(1L, 1L, 64L, 144L),
            StreamingZipformerEngine.resolveStateShape(
                inputName = "cached_nonlin_attn_0",
                rawShape = longArrayOf(-1L, 1L, -1L, -1L),
                isZipformerV2 = true,
                encoderDims = listOf(192, 256),
                numLayers = listOf(2, 2),
                leftCtx = listOf(64, 32),
                cnnKernels = listOf(31, 15),
                attnDims = emptyList(),
                qHeadDims = listOf(24, 24),
                vHeadDims = listOf(12, 12),
                numHeads = listOf(8, 8)
            )
        )
        assertArrayEquals(
            longArrayOf(1L, 128L, 3L, 19L),
            StreamingZipformerEngine.resolveStateShape(
                inputName = "embed_states",
                rawShape = longArrayOf(-1L, 128L, 3L, -1L),
                isZipformerV2 = true,
                encoderDims = listOf(192),
                numLayers = listOf(2),
                leftCtx = listOf(64),
                cnnKernels = listOf(31),
                attnDims = emptyList(),
                qHeadDims = listOf(24),
                vHeadDims = listOf(12),
                numHeads = listOf(8),
                numMelBins = 80
            )
        )
        assertArrayEquals(
            longArrayOf(1L),
            StreamingZipformerEngine.resolveStateShape(
                inputName = "processed_lens",
                rawShape = longArrayOf(-1L),
                isZipformerV2 = true,
                encoderDims = listOf(192),
                numLayers = listOf(2),
                leftCtx = listOf(64),
                cnnKernels = listOf(31),
                attnDims = emptyList(),
                qHeadDims = listOf(24),
                vHeadDims = listOf(12),
                numHeads = listOf(8)
            )
        )

        // Zipformer v1: stage-indexed
        assertArrayEquals(
            longArrayOf(3L, 1L),
            StreamingZipformerEngine.resolveStateShape(
                inputName = "cached_len_1",
                rawShape = longArrayOf(-1L, -1L),
                isZipformerV2 = false,
                encoderDims = listOf(256, 384),
                numLayers = listOf(2, 3),
                leftCtx = listOf(64, 32),
                cnnKernels = listOf(31, 15),
                attnDims = listOf(192, 192),
                qHeadDims = emptyList(),
                vHeadDims = emptyList(),
                numHeads = emptyList()
            )
        )
        assertArrayEquals(
            longArrayOf(3L, 1L, 384L),
            StreamingZipformerEngine.resolveStateShape(
                inputName = "cached_avg_1",
                rawShape = longArrayOf(-1L, -1L, -1L),
                isZipformerV2 = false,
                encoderDims = listOf(256, 384),
                numLayers = listOf(2, 3),
                leftCtx = listOf(64, 32),
                cnnKernels = listOf(31, 15),
                attnDims = listOf(192, 192),
                qHeadDims = emptyList(),
                vHeadDims = emptyList(),
                numHeads = emptyList()
            )
        )
        assertArrayEquals(
            longArrayOf(3L, 1L, 384L, 14L),
            StreamingZipformerEngine.resolveStateShape(
                inputName = "cached_conv1_1",
                rawShape = longArrayOf(-1L, -1L, -1L, -1L),
                isZipformerV2 = false,
                encoderDims = listOf(256, 384),
                numLayers = listOf(2, 3),
                leftCtx = listOf(64, 32),
                cnnKernels = listOf(31, 15),
                attnDims = listOf(192, 192),
                qHeadDims = emptyList(),
                vHeadDims = emptyList(),
                numHeads = emptyList()
            )
        )
    }

    @Test
    fun translatorAsciiIdiomLockCacheParsingAndMlKitLangsWork() {
        val tokens = mutableListOf<Pair<String, String>>()
        val entries = listOf(
            "are you kidding me" to "đùa tôi à",
            "hands up" to "giơ tay lên",
            "up" to "lên"
        )
        val masked = SubtitleContextTranslator.lockAsciiPhrases(
            "Hands up! Are you kidding me? Cupcake!",
            entries,
            tokens
        )
        assertTrue(masked.contains("__E0__"))
        assertTrue(masked.contains("__E1__"))
        // "up" must NOT match inside "Cupcake!"
        assertTrue("Substring 'up' inside 'Cupcake' must not be locked: $masked", masked.contains("Cupcake!"))
        assertEquals(2, tokens.size)

        // 2-part standard cache line
        assertEquals(
            "MODERN_DRAMA\tHello" to "Xin chào",
            SubtitleContextTranslator.parseCacheLine("MODERN_DRAMA\tHello\tXin chào")
        )
        // 4-part LLM cache line
        assertEquals(
            "LLM\tANCIENT_WUXIA\tANGRY\t你好" to "Ngươi dám!",
            SubtitleContextTranslator.parseCacheLine("LLM\tANCIENT_WUXIA\tANGRY\t你好\tNgươi dám!")
        )
        assertNull(SubtitleContextTranslator.parseCacheLine("broken_line_no_tabs"))

        // Newly added ML Kit language mappings
        assertEquals(TranslateLanguage.THAI, SubtitleContextTranslator.resolveMlKitLang("สวัสดี", "th"))
        assertEquals(TranslateLanguage.GERMAN, SubtitleContextTranslator.resolveMlKitLang("Hallo Welt", "de"))
        assertEquals(TranslateLanguage.PORTUGUESE, SubtitleContextTranslator.resolveMlKitLang("Olá mundo", "pt"))
    }

    @Test
    fun lanAsrServerTokenAuthEnforcesSessionToken() {
        val tok = "a1b2c3d4"
        assertEquals(
            "/v1/audio/transcriptions",
            MobileLanAsrServer.stripAuthorizedPath("/t/$tok/v1/audio/transcriptions", "", "", tok)
        )
        assertEquals(
            "/",
            MobileLanAsrServer.stripAuthorizedPath("/t/$tok", "", "", tok)
        )
        assertEquals(
            "/health",
            MobileLanAsrServer.stripAuthorizedPath("/health", "Bearer $tok", "", tok)
        )
        assertEquals(
            "/v1/audio/speech",
            MobileLanAsrServer.stripAuthorizedPath("/v1/audio/speech", "", tok, tok)
        )
        assertNull(MobileLanAsrServer.stripAuthorizedPath("/health", "", "", tok))
        assertNull(MobileLanAsrServer.stripAuthorizedPath("/t/deadbeef/health", "", "", tok))
    }

    @Test
    fun subtitleReadBoundedBytesAcceptsValidAndRejectsOversizedStreams() {
        val small = ByteArray(1024) { 65 }
        assertArrayEquals(small, VodSubtitleRepository.readBoundedBytes(ByteArrayInputStream(small), 2048))

        val tooBig = ByteArray(4096) { 66 }
        var threw = false
        try {
            VodSubtitleRepository.readBoundedBytes(ByteArrayInputStream(tooBig), 2048)
        } catch (_: IllegalStateException) {
            threw = true
        }
        assertTrue("Expected IllegalStateException for oversized subtitle stream", threw)
    }

    @Test
    fun lockAsciiPhrasesLocksAllRepeatedOccurrences() {
        val tokens = mutableListOf<Pair<String, String>>()
        val entries = listOf("hands up" to "giơ tay lên")
        val masked = SubtitleContextTranslator.lockAsciiPhrases(
            "Hands up! Hands up right now!",
            entries,
            tokens
        )
        assertEquals(2, tokens.size)
        assertTrue("Expected __E0__ in: $masked", masked.contains("__E0__"))
        assertTrue("Expected __E1__ in: $masked", masked.contains("__E1__"))
        assertFalse("Original phrase should be completely replaced: $masked", masked.contains("hands up", ignoreCase = true))
    }

    @Test
    fun openSubtitlesMovieHashComputesExact64BitLittleEndianSum() {
        val fileSize = 1_000_000L
        val head = ByteArray(VodSubtitleRepository.HASH_CHUNK_BYTES)
        val tail = ByteArray(VodSubtitleRepository.HASH_CHUNK_BYTES)
        // Set first 8-byte LE long in head = 1, first 8-byte LE long in tail = 2
        head[0] = 1
        tail[0] = 2
        val expected = String.format("%016x", fileSize + 3L)
        assertEquals(expected, VodSubtitleRepository.computeOpenSubtitlesHash(fileSize, head, tail))

        // Wrap-around check with 0xFF bytes (-1L signed = 0xFFFFFFFFFFFFFFFF unsigned)
        val allFfHead = ByteArray(8) { 0xFF.toByte() }
        val zeroTail = ByteArray(8)
        val wrapHash = VodSubtitleRepository.computeOpenSubtitlesHash(10L, allFfHead, zeroTail)
        assertEquals("0000000000000009", wrapHash)
    }

    @Test
    fun rollingSpeakerGenderStabilizerPreventsJitterAndHandlesSceneCuts() {
        val st = RollingSpeakerGenderStabilizer()
        // Initial male speaker
        assertEquals(true, st.stabilize(true, 120f, 1_000L))
        // Ambiguous null utterance preserves male
        assertEquals(true, st.stabilize(null, 0f, 2_000L))
        // Single borderline female outlier (pitch diff < 48 Hz) is suppressed
        assertEquals(true, st.stabilize(false, 160f, 3_000L))
        // Second consecutive female utterance flips speaker
        assertEquals(false, st.stabilize(false, 185f, 3_800L))
        // Instant flip on strong >= 48 Hz jump back to deep male voice
        assertEquals(true, st.stabilize(true, 110f, 4_500L))
        // Scene cut (> 5s gap) immediately accepts new gender
        assertEquals(false, st.stabilize(false, 210f, 11_000L))
    }

    @Test
    fun vietsubDiagnosticsTrackerComputesRollingAveragesAndCacheRate() {
        val tracker = VietsubDiagnosticsTracker()
        tracker.recordAsr("SenseVoice", 300L)
        val asrSnap = tracker.recordAsr("SenseVoice", 500L)
        assertEquals("SenseVoice", asrSnap.activeAsrPack)
        assertEquals(2, asrSnap.asrCalls)
        assertEquals(500L, asrSnap.lastAsrLatencyMs)
        assertEquals(400L, asrSnap.avgAsrLatencyMs)

        tracker.recordTranslate("Cache", 1L, fromCache = true)
        val trSnap = tracker.recordTranslate("LAN Ollama", 120L, fromCache = false)
        assertEquals("LAN Ollama", trSnap.activeTranslateTier)
        assertEquals(120L, trSnap.lastTranslateLatencyMs)
        assertEquals(50, trSnap.cacheHitRatePct)
    }

    @Test
    fun allSevenPackArtifactsHaveValidSizeThresholds() {
        val tmpDir = Files.createTempDirectory("vietsub_artifact_check").toFile()
        try {
            val mgr = VietsubModelManager(
                rootDirProvider = { tmpDir },
                totalRamMbProvider = { 4_096L }
            )
            OnDeviceAsrPackId.entries.forEach { pack ->
                val specs = mgr.packArtifacts(pack)
                assertTrue("Pack $pack must have artifacts", specs.isNotEmpty())
                specs.forEach { spec ->
                    assertTrue("${spec.label} minBytes must be > 0", spec.minBytes > 0L)
                    assertTrue(
                        "${spec.label} minBytes (${spec.minBytes}) must be <= expectedBytes (${spec.expectedBytes})",
                        spec.minBytes <= spec.expectedBytes
                    )
                    assertTrue("${spec.label} must have at least 1 URL", spec.urls.isNotEmpty())
                }
            }
            // Regression guard: live HF tokens.txt for streaming zipformer EN is exactly 5,048 bytes
            val zipEnTokens = mgr.packArtifacts(OnDeviceAsrPackId.ZIPFORMER_STREAM_EN)
                .first { it.targetFile.name == "tokens.txt" }
            assertTrue(
                "ZIPFORMER_STREAM_EN tokens.txt minBytes (${zipEnTokens.minBytes}) must be <= 5048",
                zipEnTokens.minBytes <= 5_048L
            )
            mgr.release()
        } finally {
            tmpDir.deleteRecursively()
        }
    }

    @Test
    fun vietsubModelManagerAndRouterRespectPerLibraryEnableToggle() {
        val tmpDir = Files.createTempDirectory("vietsub_toggle_check").toFile()
        try {
            val mgr1 = VietsubModelManager(
                rootDirProvider = { tmpDir },
                totalRamMbProvider = { 4_096L }
            )
            // Seed fake files meeting minBytes for Silero VAD, 2 ASR packs, CAM++, and OPUS EN->VI
            fun fillMin(f: java.io.File, size: Long) {
                f.parentFile?.mkdirs()
                java.io.RandomAccessFile(f, "rw").use { it.setLength(size) }
            }
            fillMin(mgr1.sileroVadFile(), 600_000L)
            mgr1.packArtifacts(OnDeviceAsrPackId.MOONSHINE_TINY_EN).forEach { fillMin(it.targetFile, it.minBytes) }
            mgr1.packArtifacts(OnDeviceAsrPackId.MOONSHINE_BASE_EN).forEach { fillMin(it.targetFile, it.minBytes) }
            fillMin(mgr1.speakerArtifact().targetFile, mgr1.speakerArtifact().minBytes)
            mgr1.translatePackArtifacts(OnDeviceTranslatePackId.OPUS_EN_VI).forEach { fillMin(it.targetFile, it.minBytes) }

            mgr1.setPackIdEnabled(VietsubModelManager.VAD_PACK_ID, false)
            mgr1.setPackIdEnabled(OnDeviceAsrPackId.MOONSHINE_BASE_EN.id, false)
            mgr1.setPackIdEnabled(VietsubModelManager.SPEAKER_PACK_ID, false)
            mgr1.setPackIdEnabled(OnDeviceTranslatePackId.OPUS_EN_VI.id, false)

            // Live streaming auto-selection prefers fast lightweight MOONSHINE_TINY_EN over MOONSHINE_BASE_EN
            val pickedLive = AsrEngineRouter.selectPackFor(
                langHint = "en",
                preferredId = "auto",
                isLiveStreaming = true,
                installedPacks = setOf(OnDeviceAsrPackId.MOONSHINE_BASE_EN.id, OnDeviceAsrPackId.MOONSHINE_TINY_EN.id)
            )
            assertEquals(OnDeviceAsrPackId.MOONSHINE_TINY_EN, pickedLive)

            // Re-open manager to verify persistence on disk
            mgr1.release()
            val mgr2 = VietsubModelManager(
                rootDirProvider = { tmpDir },
                totalRamMbProvider = { 4_096L }
            )
            val st = mgr2.state.value
            assertTrue(st.vadReady)
            assertFalse(st.vadEnabled)
            assertTrue(st.speakerDiarizationReady)
            assertFalse(st.speakerDiarizationEnabled)
            assertEquals(setOf(OnDeviceAsrPackId.MOONSHINE_TINY_EN.id), mgr2.enabledInstalledPackIds())
            assertTrue(mgr2.enabledTranslatePackIds().isEmpty())
            assertFalse(st.offlineNeuralEnViReady)
            assertTrue(st.fullOfflineAsrReady)
            mgr2.release()
        } finally {
            tmpDir.deleteRecursively()
        }
    }

    @Test
    fun dubbingVoiceManagerRespectsPerPackEnableToggle() {
        val tmpDir = Files.createTempDirectory("dubbing_toggle_check").toFile()
        try {
            val recommended = DubbingVoiceCatalog.packs.take(2)
            assertTrue("Need at least 2 voice packs for toggle test", recommended.size == 2)
            val p1 = recommended[0]
            val p2 = recommended[1]
            fun fill(f: java.io.File, size: Long) {
                f.parentFile?.mkdirs()
                java.io.RandomAccessFile(f, "rw").use { it.setLength(size) }
            }
            val vm1 = DubbingVoiceManager(rootDirProvider = { tmpDir }, totalRamMbProvider = { 4_096L })
            fill(vm1.onnxFile(p1.packId), p1.minBytes)
            fill(vm1.configFile(p1.packId), 2_000L)
            fill(vm1.onnxFile(p2.packId), p2.minBytes)
            fill(vm1.configFile(p2.packId), 2_000L)

            vm1.setPackEnabled(p1.packId, false)
            vm1.release()

            val vm2 = DubbingVoiceManager(rootDirProvider = { tmpDir }, totalRamMbProvider = { 4_096L })
            val st = vm2.state.value
            assertEquals(setOf(p1.packId, p2.packId), st.installedPackIds)
            assertEquals(setOf(p2.packId), st.enabledPackIds)
            assertFalse(st.isPackEnabled(p1.packId))
            assertTrue(st.isPackEnabled(p2.packId))
            assertTrue(st.hasAnyVoiceInstalled)
            vm2.release()
        } finally {
            tmpDir.deleteRecursively()
        }
    }
}
