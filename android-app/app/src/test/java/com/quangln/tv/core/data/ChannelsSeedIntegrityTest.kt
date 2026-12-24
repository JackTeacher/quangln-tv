package com.quangln.tv.core.data

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ChannelsSeedIntegrityTest {

    @Test
    fun `channels_seed json deserializes cleanly into PlaylistPayload`() {
        val candidates = listOf(
            File("src/main/assets/channels_seed.json"),
            File("app/src/main/assets/channels_seed.json")
        )
        val seedFile = candidates.firstOrNull { it.exists() }
            ?: error("Could not locate channels_seed.json from ${File(".").absolutePath}")

        val json = Json { ignoreUnknownKeys = true; isLenient = true }
        val payload = json.decodeFromString<PlaylistPayload>(seedFile.readText(Charsets.UTF_8))

        assertTrue("Expected > 1000 channels, got ${payload.channels.size}", payload.channels.size > 1000)
        assertEquals(payload.channelCount, payload.channels.size)

        val ids = HashSet<String>(payload.channels.size * 2)
        for (ch in payload.channels) {
            assertTrue("Duplicate channel id: ${ch.id}", ids.add(ch.id))
            assertTrue("Channel ${ch.id} has no streams", ch.streams.isNotEmpty())
            for (st in ch.streams) {
                assertTrue("Empty stream url in ${ch.id}", st.url.isNotBlank())
                assertFalse("MPD stream should not be in HLS seed: ${st.url}", st.url.lowercase().contains(".mpd"))
                st.headers.values.forEach { v ->
                    assertFalse("Dirty EXTVLCOPT header in ${ch.id}: $v", v.startsWith("#EXTVLCOPT"))
                }
            }
        }
        val matureCount = payload.channels.count { it.isMature16Plus }
        assertTrue("Expected 16+ channels >= 50, got $matureCount", matureCount >= 50)

        val withLogo = payload.channels.count {
            it.logo.startsWith("http://") || it.logo.startsWith("https://")
        }
        assertTrue("Expected >= 1145 channels with logo, got $withLogo", withLogo >= 1145)
        val brokenLoveNature = payload.channels.count {
            it.logo.contains("tv.lovenature.com", ignoreCase = true)
        }
        assertEquals("Expected 0 broken tv.lovenature.com logos", 0, brokenLoveNature)
    }
}
