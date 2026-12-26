package com.quangln.tv.core.network

import com.quangln.tv.core.data.UserProfile
import com.quangln.tv.core.vod.CustomVodProtocol
import com.quangln.tv.core.vod.VodApiSource
import com.quangln.tv.core.vod.VodEpisode
import com.quangln.tv.core.vod.VodItem
import com.quangln.tv.core.vod.VodRepository
import com.quangln.tv.core.vod.VodSourceMode
import com.quangln.tv.core.vod.VodWatchProgress
import com.quangln.tv.core.vod.VodWatchProgressRules
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Stage1And2FeaturesTest {

    @Test
    fun secureDohBypassAndJsonParsing() {
        assertTrue(AppSecureDns.shouldBypassDoh("localhost"))
        assertTrue(AppSecureDns.shouldBypassDoh("192.168.1.10"))
        assertTrue(AppSecureDns.shouldBypassDoh("1.1.1.1"))
        assertTrue(AppSecureDns.shouldBypassDoh("cloudflare-dns.com"))
        assertTrue(AppSecureDns.shouldBypassDoh("dns.google"))
        assertTrue(AppSecureDns.shouldBypassDoh("mybox.local"))
        assertFalse(AppSecureDns.shouldBypassDoh("pimpbunny.com"))
        assertFalse(AppSecureDns.shouldBypassDoh("vi.stripchat.global"))

        val dnsJson = """
            {"Status":0,"Answer":[
              {"name":"example.com","type":5,"TTL":120,"data":"cdn.example.com."},
              {"name":"cdn.example.com","type":1,"TTL":10,"data":"104.21.1.2"},
              {"name":"cdn.example.com","type":28,"TTL":900,"data":"2606:4700::1"}
            ]}
        """.trimIndent()
        val (ips, ttl) = AppSecureDns.parseDnsJsonAddresses(dnsJson)
        assertEquals(listOf("104.21.1.2", "2606:4700::1"), ips)
        // Minimum TTL 10s must be clamped up to 30s
        assertEquals(30, ttl)
    }

    @Test
    fun vodWatchProgressRulesAndUpNextFiltering() {
        val seriesItem = VodItem(id = "ep_show_1", sourceMode = VodSourceMode.CUSTOM_MACCMS, title = "Series A", posterUrl = "")
        val liveCamItem = VodItem(id = "sc_alice", sourceMode = VodSourceMode.CUSTOM_MACCMS, title = "alice", posterUrl = "")

        assertTrue(VodWatchProgressRules.shouldSkipRecording(liveCamItem, 120_000L))
        assertTrue(VodWatchProgressRules.shouldSkipRecording(seriesItem, 0L))
        assertFalse(VodWatchProgressRules.shouldSkipRecording(seriesItem, 180_000L))

        val tooShort = VodWatchProgress(
            key = "k1", itemId = "1", title = "A", positionMs = 5_000L, durationMs = 100_000L, updatedAtMs = 1L
        )
        assertTrue(VodWatchProgressRules.upsertProgress(emptyList(), tooShort).isEmpty())

        val resumable = tooShort.copy(positionMs = 40_000L, updatedAtMs = 2L)
        val saved = VodWatchProgressRules.upsertProgress(emptyList(), resumable)
        assertEquals(1, saved.size)
        assertEquals(0.4f, saved[0].progressFraction, 0.01f)

        val completed = resumable.copy(positionMs = 95_000L, updatedAtMs = 3L)
        assertTrue(VodWatchProgressRules.upsertProgress(saved, completed).isEmpty())

        // Cap at 30 items
        var many = emptyList<VodWatchProgress>()
        for (i in 1..40) {
            many = VodWatchProgressRules.upsertProgress(
                many,
                VodWatchProgress(
                    key = "k$i", itemId = "$i", title = "Movie $i",
                    positionMs = 30_000L, durationMs = 100_000L, updatedAtMs = i.toLong()
                )
            )
        }
        assertEquals(VodWatchProgressRules.MAX_HISTORY_ITEMS, many.size)
        assertEquals("k40", many.first().key)

        // Series Up Next succeeds
        val seriesEps = listOf(
            VodEpisode("Tập 1", "https://cdn.example/ep1.m3u8", "hls"),
            VodEpisode("Tập 2", "https://cdn.example/ep2.m3u8", "hls"),
            VodEpisode("Tập 3", "https://cdn.example/ep3.m3u8", "hls")
        )
        val next = VodWatchProgressRules.computeUpNextEpisode(seriesEps, "https://cdn.example/ep1.m3u8")
        assertNotNull(next)
        assertEquals(1, next!!.first)
        assertEquals("Tập 2", next.second.label)

        // Single-video quality mirrors must NOT trigger Up Next
        val mirrorEps = listOf(
            VodEpisode("1440p (MP4)", "https://cdn.example/1440.mp4", "mp4"),
            VodEpisode("1080p (MP4)", "https://cdn.example/1080.mp4", "mp4"),
            VodEpisode("WebView (Dự phòng)", "https://cdn.example/video", "embed")
        )
        assertNull(VodWatchProgressRules.computeUpNextEpisode(mirrorEps, "https://cdn.example/1440.mp4"))
    }

    @Test
    fun vodDriverRegistryCoversAllFiveNativeSources() {
        val repo = VodRepository()
        val cases = listOf(
            "https://livecamrips.to" to (CustomVodProtocol.LIVECAMRIPS_HTML to "HTML Native"),
            "https://pornapi.sbs" to (CustomVodProtocol.VIDEO_LIBRARY_REST to "VideoAPI"),
            "https://www.pornhub.com" to (CustomVodProtocol.PORNHUB_HTML to "Direct HLS"),
            "https://vi.stripchat.global" to (CustomVodProtocol.STRIPCHAT_LIVE to "Live Cam"),
            "https://pimpbunny.com" to (CustomVodProtocol.PIMPBUNNY_ASTRO to "Direct MP4")
        )
        for ((url, expected) in cases) {
            val src = VodApiSource(id = url, name = "test", baseUrl = url, protocolHint = "webview")
            assertFalse("Must override webview hint for $url", repo.isWebSpaSource(src))
            assertEquals(expected.first, repo.resolveCachedOrInferredProtocol(url))
            assertEquals(expected.second, repo.detectProtocolLabelSync(url))
        }
    }

    @Test
    fun cloudSyncCryptoPbkdf2AesGcmAndEcdhTvPairing() {
        val salt = CloudSyncCrypto.generateSaltB64(16)
        val keys1 = CloudSyncCrypto.deriveKeys("StrongPass!23", salt)
        val keys2 = CloudSyncCrypto.deriveKeys("StrongPass!23", salt)
        val wrong = CloudSyncCrypto.deriveKeys("OtherPass!99", salt)

        assertEquals(keys1.authVerifierB64, keys2.authVerifierB64)
        assertArrayEquals(keys1.e2eeKeyBytes, keys2.e2eeKeyBytes)
        assertNotEquals(keys1.authVerifierB64, CloudSyncCrypto.encodeKey(keys1.e2eeKeyBytes))
        assertNotEquals(keys1.authVerifierB64, wrong.authVerifierB64)

        // AES-256-GCM round-trip
        val secretJson = """{"profiles":["Quang"],"vodSources":["kkphim"]}"""
        val encrypted = CloudSyncCrypto.encryptAesGcm(secretJson, keys1.e2eeKeyBytes)
        assertFalse(encrypted.ciphertextB64.contains("Quang"))
        assertEquals(secretJson, CloudSyncCrypto.decryptAesGcm(encrypted, keys1.e2eeKeyBytes))
        val wrongKeyFailed = runCatching { CloudSyncCrypto.decryptAesGcm(encrypted, wrong.e2eeKeyBytes) }.isFailure
        assertTrue(wrongKeyFailed)

        // Ephemeral ECDH P-256 key wrapping for TV QR login
        val tvKeyPair = CloudSyncCrypto.generateEcKeyPair()
        val tvPubB64 = CloudSyncCrypto.exportPublicKeyB64(tvKeyPair)
        val wrapped = CloudSyncCrypto.wrapE2eeKeyForTv(keys1.e2eeKeyBytes, tvPubB64)
        val recovered = CloudSyncCrypto.unwrapE2eeKeyOnTv(tvKeyPair.private, wrapped)
        assertArrayEquals(keys1.e2eeKeyBytes, recovered)

        // QR URI round-trip + manual 6-char code parsing
        val qrUri = CloudSyncCrypto.buildTvPairingQrUri(DEFAULT_CLOUD_SYNC_URL, "ab12cd")
        val parsedQr = CloudSyncCrypto.parseTvPairingInput(qrUri)
        assertNotNull(parsedQr)
        assertEquals("AB12CD", parsedQr!!.userCode)
        assertEquals(DEFAULT_CLOUD_SYNC_URL, parsedQr.serverUrl)

        val parsedManual = CloudSyncCrypto.parseTvPairingInput("9k7m2p")
        assertNotNull(parsedManual)
        assertEquals("9K7M2P", parsedManual!!.userCode)
        assertNull(parsedManual.serverUrl)
    }

    @Test
    fun cloudIdentifierNormalizationPhoneAndEmail() {
        assertEquals(CloudIdentifierKind.PHONE to "+84912345678", CloudIdentifierUtils.normalizeIdentifier("0912345678"))
        assertEquals(CloudIdentifierKind.PHONE to "+84912345678", CloudIdentifierUtils.normalizeIdentifier("0912 345 678"))
        assertEquals(CloudIdentifierKind.PHONE to "+84912345678", CloudIdentifierUtils.normalizeIdentifier("84912345678"))
        assertEquals(CloudIdentifierKind.PHONE to "+84912345678", CloudIdentifierUtils.normalizeIdentifier("+84912345678"))
        assertEquals(CloudIdentifierKind.EMAIL to "quangln@gmail.com", CloudIdentifierUtils.normalizeIdentifier("  QuangLN@Gmail.COM "))
        assertEquals(CloudIdentifierKind.UNKNOWN to "", CloudIdentifierUtils.normalizeIdentifier("abc"))
        assertEquals(CloudIdentifierKind.UNKNOWN to "", CloudIdentifierUtils.normalizeIdentifier("1234"))
        assertEquals("+84 912 345 678", CloudIdentifierUtils.formatDisplayIdentifier("+84912345678"))
        assertEquals("quangln@gmail.com", CloudIdentifierUtils.formatDisplayIdentifier("quangln@gmail.com"))
        assertEquals("Google", CloudIdentifierUtils.providerBadgeLabel("google", "a@gmail.com"))
        assertEquals("SĐT", CloudIdentifierUtils.providerBadgeLabel("phone", "+84912345678"))
        assertEquals("Email", CloudIdentifierUtils.providerBadgeLabel("password", "a@gmail.com"))
    }

    @Test
    fun cloudProfileTwoWayMergeHandlesEditsAndDeletes() {
        val localDad = UserProfile(
            id = "p_dad", name = "Bố (cũ)", favoriteIds = listOf("vtv1"),
            vodWatchHistory = listOf(
                VodWatchProgress(key = "m1", itemId = "1", title = "Phim 1", positionMs = 30_000L, durationMs = 100_000L, updatedAtMs = 10L)
            ),
            updatedAtMs = 100L
        )
        val remoteDad = UserProfile(
            id = "p_dad", name = "Bố (mới)", favoriteIds = listOf("vtv3"),
            vodWatchHistory = listOf(
                VodWatchProgress(key = "m2", itemId = "2", title = "Phim 2", positionMs = 45_000L, durationMs = 100_000L, updatedAtMs = 20L)
            ),
            updatedAtMs = 200L
        )
        val localKid = UserProfile(
            id = "p_kid", name = "Bé Na", isKids = true, mode = "kids",
            bedtimeEnabled = true, bedtimeStartHHmm = "21:00", updatedAtMs = 150L
        )
        val remoteDeletedProfile = UserProfile(id = "p_old", name = "Khách cũ", updatedAtMs = 50L)

        val (merged, deleted) = CloudSyncMergeUtils.mergeProfiles(
            localProfiles = listOf(localDad, localKid),
            localDeletedIds = setOf("p_old"),
            remoteProfiles = listOf(remoteDad, remoteDeletedProfile),
            remoteDeletedIds = emptySet()
        )
        assertEquals(2, merged.size)
        assertTrue(deleted.contains("p_old"))
        val dad = merged.first { it.id == "p_dad" }
        assertEquals("Bố (mới)", dad.name)
        assertEquals(listOf("vtv1", "vtv3"), dad.favoriteIds)
        assertEquals(2, dad.vodWatchHistory.size)

        // Never leave profile list completely empty
        val (fallbackMerged, fallbackDeleted) = CloudSyncMergeUtils.mergeProfiles(
            localProfiles = listOf(localKid),
            localDeletedIds = setOf("p_kid"),
            remoteProfiles = emptyList(),
            remoteDeletedIds = emptySet()
        )
        assertEquals(1, fallbackMerged.size)
        assertFalse(fallbackDeleted.contains("p_kid"))
    }
}
