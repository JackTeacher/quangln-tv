package com.quangln.tv.core.network

import com.quangln.tv.core.vietsub.SubtitleGenreProfile
import com.quangln.tv.core.vietsub.SubtitleGlossaryAndPolish
import com.quangln.tv.core.vietsub.SubtitleMovieContext
import com.quangln.tv.core.vod.VodStremioHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ArchitectureHealthTest {

    @Test
    fun pairingPinGenerationAndAuthorizationWork() {
        val pin = TvCompanionServer.generatePairingPin()
        assertEquals(6, pin.length)
        assertTrue(pin.all { it.isDigit() })

        assertTrue(TvCompanionServer.isAuthorizedPin(mapOf("x-quangln-pin" to "123456"), "", "123456"))
        assertTrue(TvCompanionServer.isAuthorizedPin(mapOf("authorization" to "Bearer 123456"), "", "123456"))
        assertTrue(TvCompanionServer.isAuthorizedPin(emptyMap(), "123456", "123456"))

        assertFalse(TvCompanionServer.isAuthorizedPin(emptyMap(), "", "123456"))
        assertFalse(TvCompanionServer.isAuthorizedPin(mapOf("x-quangln-pin" to "654321"), "", "123456"))
        assertFalse(TvCompanionServer.isAuthorizedPin(emptyMap(), "12345", "123456"))
    }

    @Test
    fun companionUrlPinExtractionAndNormalizationStayConsistent() {
        val qrUrl = "http://192.168.1.50:8788/?pin=482910#vod"
        assertEquals("482910", MobileCompanionClient.extractPairingPin(qrUrl))
        assertEquals("http://192.168.1.50:8788", MobileCompanionClient.normalizeTvBaseUrl(qrUrl))

        val multiQuery = "/api/remote?foo=1&pin=908172&bar=2"
        assertEquals("908172", MobileCompanionClient.extractPairingPin(multiQuery))
        assertEquals("", MobileCompanionClient.extractPairingPin("http://192.168.1.50:8788/#vod"))
        assertEquals("http://192.168.1.50:8788", MobileCompanionClient.normalizeTvBaseUrl("192.168.1.50"))
    }

    @Test
    fun smartStreamRouterLearnsHostReliabilityWithHttpWeightingAndDecay() {
        val router = SmartStreamRouter()
        val isp = IspProvider.VIETTEL
        val t0 = 1_000_000L
        val badUrl = "https://www.bad-cdn.example/live/ch1.m3u8"
        val badSiblingUrl = "https://bad-cdn.example/live/ch2.m3u8"
        val goodUrl = "https://fast-cdn.example/live/ch1.m3u8"

        assertEquals("bad-cdn.example", router.extractHost(badUrl))
        assertEquals(0.75, router.hostReliabilityScore(isp, badUrl, t0), 0.001)

        // Hard HTTP errors (403/429/503) decay host score more harshly than soft timeouts.
        router.recordFailure(isp, badUrl, httpCode = 403, nowMs = t0)
        val afterHard = router.hostReliabilityScore(isp, badSiblingUrl, t0)
        assertTrue("Expected host score < 0.50 after 403, got $afterHard", afterHard < 0.50)

        val ranked = router.rankMirrorUrls(listOf(badSiblingUrl, goodUrl), isp = isp, nowMs = t0)
        assertEquals(goodUrl, ranked.first())

        // After 20 minutes without traffic, host score decays back closer to neutral 0.75.
        val afterDecay = router.hostReliabilityScore(isp, badSiblingUrl, t0 + 1_200_000L)
        assertTrue("Expected decayed score > $afterHard, got $afterDecay", afterDecay > afterHard)

        // Soft errors require 4 consecutive failures before host cooldown; hard errors trigger at 3.
        val hardRouter = SmartStreamRouter()
        repeat(3) { hardRouter.recordFailure(isp, badUrl, httpCode = 429, nowMs = t0) }
        val beforeRecovery = hardRouter.hostReliabilityScore(isp, badSiblingUrl, t0 + 1_000L)
        val rankedCooling = hardRouter.rankMirrorUrls(listOf(badSiblingUrl, goodUrl), isp = isp, nowMs = t0 + 1_000L)
        assertEquals(goodUrl, rankedCooling.first())
        assertFalse(hardRouter.isStreamHealthOk(isp, badUrl, t0 + 1_000L))

        // Immediate recovery on success clears cooldown and lifts host EWMA strongly (0.125 -> ~0.387).
        hardRouter.recordSuccess(isp, badUrl, latencyMs = 220, nowMs = t0 + 2_000L)
        val recovered = hardRouter.hostReliabilityScore(isp, badSiblingUrl, t0 + 2_000L)
        assertTrue("Expected cooldown cleared after success", hardRouter.isStreamHealthOk(isp, badUrl, t0 + 2_000L))
        assertTrue("Expected recovery after success ($beforeRecovery -> $recovered)", recovered > beforeRecovery + 0.20)
    }

    @Test
    fun decomposedSubtitleAndStremioHelpersRemainAccurate() {
        val genre = SubtitleGlossaryAndPolish.detectGenreProfile(
            SubtitleMovieContext(title = "Thần Điêu Đại Hiệp", category = "Kiếm hiệp")
        )
        assertEquals(SubtitleGenreProfile.ANCIENT_WUXIA, genre)

        val tokens = mutableListOf<Pair<String, String>>()
        val masked = SubtitleGlossaryAndPolish.lockAsciiPhrases(
            "Hands up! Hands up!",
            listOf("hands up" to "giơ tay lên"),
            tokens
        )
        assertEquals(2, tokens.size)
        assertFalse(masked.contains("Hands up", ignoreCase = true))

        val parsedCache = SubtitleGlossaryAndPolish.parseCacheLine("LLM\tMODERN_DRAMA\tHAPPY\tHello\tChào bạn")
        assertEquals("LLM\tMODERN_DRAMA\tHAPPY\tHello" to "Chào bạn", parsedCache)

        val parsedBatch = SubtitleGlossaryAndPolish.parseNumberedBatchOutput("⟦0⟧ Chào ⟦1⟧ Tạm biệt", 2)
        assertEquals(listOf("Chào", "Tạm biệt"), parsedBatch)

        assertEquals(
            "https://addon.example.com/configure",
            VodStremioHelper.buildConfigureUrl("https://addon.example.com/manifest.json")
        )
        assertTrue(VodStremioHelper.hasConfigPathSegment("https://addon.example.com/abc123"))
        assertFalse(VodStremioHelper.hasConfigPathSegment("https://addon.example.com"))
        assertEquals(
            "Full",
            VodStremioHelper.formatVideoLabel(0, 1, "Movie", "Movie", "movie", 1, hasAnySeason = false)
        )
    }
}
