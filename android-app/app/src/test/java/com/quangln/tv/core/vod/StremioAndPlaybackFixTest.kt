package com.quangln.tv.core.vod

import com.quangln.tv.core.player.VodStreamHttpUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StremioAndPlaybackFixTest {

    @Test
    fun sanitizeHttpStreamUrl_encodesSpacesAndUnicodeWithoutDoubleEncoding() {
        assertEquals(
            "https://cdn.example.com/videos/Ming%20Minqq/clip%201.m3u8?token=abc%201",
            VodStreamHttpUtils.sanitizeHttpStreamUrl("  https://cdn.example.com/videos/Ming Minqq/clip 1.m3u8?token=abc%201  ")
        )
        assertEquals(
            "https://cdn.example.com/stream/master.m3u8",
            VodStreamHttpUtils.sanitizeHttpStreamUrl("//cdn.example.com/stream/master.m3u8")
        )
        assertEquals(
            "https://cdn.example.com/phim/H%E1%BB%93ng%20Nga.mp4",
            VodStreamHttpUtils.sanitizeHttpStreamUrl("https://cdn.example.com/phim/Hồng Nga.mp4")
        )
    }

    @Test
    fun sanitizeStreamHeaders_deduplicatesStripsForbiddenAndExtractsUa() {
        val (ua, cleaned) = VodStreamHttpUtils.sanitizeStreamHeaders(
            linkedMapOf(
                "user-agent" to "CustomUA/1.0",
                "User-Agent" to "CustomUA/2.0",
                "Host" to "evil.example",
                "Connection" to "keep-alive",
                "Content-Length" to "123",
                "Transfer-Encoding" to "chunked",
                "Accept-Encoding" to "gzip",
                "Range" to "bytes=0-10",
                "referer" to "https://old.example/",
                "Referer" to "https://new.example/",
                "Origin" to "https://new.example",
                "Cookie" to "sid=xyz",
                "Blank" to "   "
            )
        )
        assertEquals("CustomUA/2.0", ua)
        assertEquals(3, cleaned.size)
        assertEquals("https://new.example/", cleaned["Referer"])
        assertEquals("https://new.example", cleaned["Origin"])
        assertEquals("sid=xyz", cleaned["Cookie"])
        assertFalse(cleaned.keys.any { it.equals("Host", ignoreCase = true) })
        assertFalse(cleaned.keys.any { it.equals("Range", ignoreCase = true) })
        assertFalse(cleaned.keys.any { it.equals("Connection", ignoreCase = true) })
        assertFalse(cleaned.keys.any { it.equals("Content-Length", ignoreCase = true) })
        assertFalse(cleaned.keys.any { it.equals("Transfer-Encoding", ignoreCase = true) })
        assertFalse(cleaned.keys.any { it.equals("Accept-Encoding", ignoreCase = true) })
    }

    @Test
    fun formatReadablePlaybackError_mapsCommonHttpCodes() {
        assertEquals(
            "Lỗi HTTP 403 (bị chặn truy cập / hotlink)",
            VodStreamHttpUtils.formatReadablePlaybackError("ERROR_CODE_IO_BAD_HTTP_STATUS", 403)
        )
        assertEquals(
            "Lỗi HTTP 401 (cần xác thực / token hết hạn)",
            VodStreamHttpUtils.formatReadablePlaybackError("ERROR_CODE_IO_BAD_HTTP_STATUS", 401)
        )
        assertEquals(
            "Lỗi HTTP 404 (link phát đã hết hạn)",
            VodStreamHttpUtils.formatReadablePlaybackError("ERROR_CODE_IO_BAD_HTTP_STATUS", 404)
        )
        assertEquals(
            "Lỗi HTTP 429 (server giới hạn tốc độ)",
            VodStreamHttpUtils.formatReadablePlaybackError("ERROR_CODE_IO_BAD_HTTP_STATUS", 429)
        )
        assertEquals(
            "Lỗi máy chủ HTTP 502",
            VodStreamHttpUtils.formatReadablePlaybackError("ERROR_CODE_IO_BAD_HTTP_STATUS", 502)
        )
        assertEquals(
            "Lỗi phát (ERROR_CODE_IO_BAD_HTTP_STATUS)",
            VodStreamHttpUtils.formatReadablePlaybackError("ERROR_CODE_IO_BAD_HTTP_STATUS", 0)
        )
    }

    @Test
    fun formatStremioVideoLabel_avoidsSpecialLabelForSingleOrUnseasonedVideos() {
        assertEquals(
            "Full",
            VodRepository.formatStremioVideoLabel(
                season = 0,
                episodeNumber = 1,
                rawTitle = "Ming Minqq",
                movieTitle = "Ming Minqq",
                metaType = "movie",
                totalVideos = 1,
                hasAnySeason = false
            )
        )
        assertEquals(
            "Clip 1080p",
            VodRepository.formatStremioVideoLabel(
                season = 0,
                episodeNumber = 1,
                rawTitle = "Clip 1080p",
                movieTitle = "Ming Minqq",
                metaType = "movie",
                totalVideos = 1,
                hasAnySeason = false
            )
        )
        assertEquals(
            "Video 2",
            VodRepository.formatStremioVideoLabel(
                season = 0,
                episodeNumber = 2,
                rawTitle = "",
                movieTitle = "Collection",
                metaType = "movie",
                totalVideos = 3,
                hasAnySeason = false
            )
        )
        assertEquals(
            "Tập 2",
            VodRepository.formatStremioVideoLabel(
                season = 0,
                episodeNumber = 2,
                rawTitle = "",
                movieTitle = "Drama",
                metaType = "series",
                totalVideos = 5,
                hasAnySeason = false
            )
        )
        assertEquals(
            "S1E3",
            VodRepository.formatStremioVideoLabel(
                season = 1,
                episodeNumber = 3,
                rawTitle = "Pilot",
                movieTitle = "Show",
                metaType = "series",
                totalVideos = 10,
                hasAnySeason = true
            )
        )
        assertEquals(
            "Đặc biệt 1",
            VodRepository.formatStremioVideoLabel(
                season = 0,
                episodeNumber = 1,
                rawTitle = "OVA",
                movieTitle = "Show",
                metaType = "series",
                totalVideos = 10,
                hasAnySeason = true
            )
        )
    }

    @Test
    fun extractConfiguredStremioManifestUrl_handlesStremioSchemeInputsAndBareManifest() {
        assertFalse(VodRepository.hasStremioConfigPathSegment("https://bxstream.fun"))
        assertTrue(VodRepository.hasStremioConfigPathSegment("https://bxstream.fun/user-token-123"))

        assertEquals(
            "https://bxstream.fun/configure",
            VodRepository.buildStremioConfigureUrl("https://bxstream.fun/manifest.json")
        )

        // Bare unconfigured manifest must be rejected
        assertNull(
            VodRepository.extractConfiguredStremioManifestUrl(
                currentUrl = "https://bxstream.fun/configure",
                pageHtml = """<a href="stremio://bxstream.fun/manifest.json">Install</a><input value="https://bxstream.fun/manifest.json">""",
                expectedHost = "bxstream.fun"
            )
        )

        // Configured stremio:// link should be extracted and converted to https://
        assertEquals(
            "https://bxstream.fun/abc123token/manifest.json",
            VodRepository.extractConfiguredStremioManifestUrl(
                currentUrl = "https://bxstream.fun/configure",
                pageHtml = """<a href="stremio://bxstream.fun/abc123token/manifest.json">Install</a>""",
                expectedHost = "bxstream.fun"
            )
        )

        // Input value prepended by JS_CAPTURE_DOM_AND_INPUTS on same host wins over unrelated host
        assertEquals(
            "https://bxstream.fun/mycfg99/manifest.json",
            VodRepository.extractConfiguredStremioManifestUrl(
                currentUrl = "https://bxstream.fun/configure",
                pageHtml = """https://other.example/foo/manifest.json
https://bxstream.fun/mycfg99/manifest.json
<html></html>""",
                expectedHost = "bxstream.fun"
            )
        )
    }
}
