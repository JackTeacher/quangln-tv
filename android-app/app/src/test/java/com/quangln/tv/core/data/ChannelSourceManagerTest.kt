package com.quangln.tv.core.data

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChannelSourceManagerTest {

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    @Test
    fun parsePlaylistStampsSourceIdAndAdult18OnAllChannels() {
        val m3u = """
            #EXTM3U
            #EXTINF:-1 tvg-id="c1" group-title="Movie",Channel One
            https://cdn.example.com/one.m3u8
            #EXTINF:-1 tvg-id="c2" group-title="Entertainment",Channel Two
            https://cdn.example.com/two.m3u8
        """.trimIndent()

        val channels = M3uParser.parsePlaylist(
            content = m3u,
            defaultGroup = "Cá nhân",
            ispTag = "fpt",
            sourceId = "csrc_1001",
            isAdult18Plus = true
        )

        assertEquals(2, channels.size)
        channels.forEach { ch ->
            assertEquals("csrc_1001", ch.sourceId)
            assertEquals("18+", ch.ageRating)
            assertTrue(ch.isAdult18Plus)
            assertTrue(ch.isMatureOrAdult)
            assertEquals("18+", ch.ageBadgeLabel)
            assertTrue(ch.id.startsWith("csrc_1001_"))
            assertTrue(ch.streams.first().ispTags.contains("fpt"))
        }
    }

    @Test
    fun singleCustomChannelRespectsAdult18Flag() {
        val adult = M3uParser.createSingleCustomChannel(
            name = "Late Night",
            rawUrl = "https://cdn.example.com/late.m3u8",
            group = "Cá nhân",
            isAdult18Plus = true
        )
        val normal = M3uParser.createSingleCustomChannel(
            name = "News",
            rawUrl = "https://cdn.example.com/news.m3u8",
            group = "Tin tức",
            isAdult18Plus = false
        )

        assertTrue(adult.isAdult18Plus)
        assertEquals("18+", adult.ageBadgeLabel)
        assertFalse(normal.isAdult18Plus)
        assertFalse(normal.isMatureOrAdult)
        assertEquals("", normal.ageBadgeLabel)
    }

    @Test
    fun parseRawUrlLinesFallbackStampsAdult18AndSourceId() {
        val raw = """
            # comment line
            https://cdn.example.com/streams/alpha.m3u8
            https://cdn.example.com/streams/beta.m3u8
            https://cdn.example.com/streams/alpha.m3u8
        """.trimIndent()

        val channels = M3uParser.parseRawUrlLines(
            content = raw,
            defaultGroup = "Cá nhân",
            sourceId = "cfile_9",
            isAdult18Plus = true
        )

        assertEquals(2, channels.size)
        assertTrue(channels.all { it.isAdult18Plus && it.sourceId == "cfile_9" })
    }

    @Test
    fun customChannelSourceAndLegacyPayloadJsonRoundtrip() {
        val src = CustomChannelSource(
            id = "cfile_1",
            name = "Danh sách riêng",
            kind = "file",
            fileName = "private.m3u",
            ispTag = "vnpt",
            isAdult18Plus = true,
            enabled = true,
            channelCount = 12,
            updatedAtMs = 999_000L
        )
        val payload = CompanionSyncPayload(
            favoriteIds = listOf("vtv1"),
            customChannelSources = listOf(src)
        )
        val encoded = json.encodeToString(CompanionSyncPayload.serializer(), payload)
        val decoded = json.decodeFromString(CompanionSyncPayload.serializer(), encoded)
        assertEquals(1, decoded.customChannelSources.size)
        assertTrue(decoded.customChannelSources.first().isAdult18Plus)
        assertEquals("file", decoded.customChannelSources.first().kind)

        val legacy = """{"favoriteIds":["vtv1"],"customChannels":[{"id":"x","name":"Old","streams":[]}]}"""
        val decodedLegacy = json.decodeFromString(CompanionSyncPayload.serializer(), legacy)
        assertTrue(decodedLegacy.customChannelSources.isEmpty())
        assertEquals("", decodedLegacy.customChannels.first().sourceId)
    }

    @Test
    fun filterVisibleCustomChannelsHidesDisabledSourceAndLegacyOrphans() {
        val srcA = CustomChannelSource(id = "csrc_1111222233334444", name = "Source A", enabled = false)
        val srcB = CustomChannelSource(id = "csrc_9999888877776666", name = "Source B", enabled = true)
        val chA = Channel(
            id = "csrc_11112222333_ch1",
            name = "A One",
            sourceId = srcA.id,
            streams = listOf(StreamSource(url = "https://a.example.com/1.m3u8"))
        )
        val chAPrefixOnly = Channel(
            id = "${srcA.id.take(16)}_prefixed",
            name = "A Prefix",
            sourceId = "",
            streams = listOf(StreamSource(url = "https://a.example.com/prefix.m3u8"))
        )
        val chALegacyOrphan = Channel(
            id = "legacy_dup_a",
            name = "A Legacy Orphan",
            sourceId = "",
            streams = listOf(StreamSource(url = "https://a.example.com/1.m3u8"))
        )
        val chSharedLegacy = Channel(
            id = "legacy_shared",
            name = "Shared Legacy",
            sourceId = "",
            streams = listOf(StreamSource(url = "https://shared.example.com/live.m3u8"))
        )
        val chADisabledShared = Channel(
            id = "csrc_11112222333_shared",
            name = "A Shared",
            sourceId = srcA.id,
            streams = listOf(StreamSource(url = "https://shared.example.com/live.m3u8"))
        )
        val chBShared = Channel(
            id = "csrc_99998888777_shared",
            name = "B Shared",
            sourceId = srcB.id,
            streams = listOf(StreamSource(url = "https://shared.example.com/live.m3u8"))
        )
        val chStandalone = Channel(
            id = "custom_single_1",
            name = "Single",
            sourceId = "",
            streams = listOf(StreamSource(url = "https://single.example.com/s.m3u8"))
        )

        val visible = M3uParser.filterVisibleCustomChannels(
            customChannels = listOf(chA, chAPrefixOnly, chALegacyOrphan, chADisabledShared, chSharedLegacy, chBShared, chStandalone),
            sources = listOf(srcA, srcB)
        )
        val visibleIds = visible.map { it.id }.toSet()

        assertFalse(chA.id in visibleIds)
        assertFalse(chAPrefixOnly.id in visibleIds)
        assertFalse(chALegacyOrphan.id in visibleIds)
        assertFalse(chADisabledShared.id in visibleIds)
        assertTrue(chSharedLegacy.id in visibleIds)
        assertTrue(chBShared.id in visibleIds)
        assertTrue(chStandalone.id in visibleIds)
    }

    @Test
    fun filterVisibleCustomChannelsRestoresEnabledSourceAndStampsAdult18() {
        val src = CustomChannelSource(
            id = "cfile_555",
            name = "Private",
            kind = "file",
            isAdult18Plus = true,
            enabled = true
        )
        val ch = Channel(
            id = "cfile_555_one",
            name = "One",
            sourceId = src.id,
            ageRating = "",
            streams = listOf(StreamSource(url = "https://p.example.com/1.m3u8"))
        )

        val hidden = M3uParser.filterVisibleCustomChannels(listOf(ch), listOf(src.copy(enabled = false)))
        assertTrue(hidden.isEmpty())

        val visible = M3uParser.filterVisibleCustomChannels(listOf(ch), listOf(src))
        assertEquals(1, visible.size)
        assertTrue(visible.first().isAdult18Plus)
        assertEquals("18+", visible.first().ageRating)
    }

    @Test
    fun belongsToChannelSourceMatchesExactIdAndPrefixFallback() {
        val srcId = "csrc_abcdef1234567890"
        val exact = Channel(id = "custom_1", name = "Exact", sourceId = srcId)
        val prefixed = Channel(id = "${srcId.take(16)}_ch2", name = "Prefixed", sourceId = "")
        val other = Channel(id = "custom_2", name = "Other", sourceId = "csrc_other")

        assertTrue(M3uParser.belongsToChannelSource(exact, srcId))
        assertTrue(M3uParser.belongsToChannelSource(prefixed, srcId))
        assertFalse(M3uParser.belongsToChannelSource(other, srcId))
        assertFalse(M3uParser.belongsToChannelSource(exact, ""))
    }
}
