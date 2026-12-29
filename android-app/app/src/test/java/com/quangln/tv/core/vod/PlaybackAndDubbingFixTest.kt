package com.quangln.tv.core.vod

import com.quangln.tv.core.player.LiveTvVietsubController
import com.quangln.tv.core.player.VodStreamHttpUtils
import com.quangln.tv.ui.shared.detectSniffedStreamType
import com.quangln.tv.ui.shared.shouldReplaceSniffedStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackAndDubbingFixTest {

    @Test
    fun findDisguisedTsOffset_detectsFakePngHeaderBeforeMpegTs() {
        val offset = 128
        val buf = ByteArray(1024)
        // Fake PNG magic bytes
        buf[0] = 0x89.toByte()
        buf[1] = 'P'.code.toByte()
        buf[2] = 'N'.code.toByte()
        buf[3] = 'G'.code.toByte()
        // 3 consecutive MPEG-TS sync bytes (0x47 every 188 bytes)
        buf[offset] = 0x47.toByte()
        buf[offset + 188] = 0x47.toByte()
        buf[offset + 376] = 0x47.toByte()

        assertEquals(
            offset,
            VodStreamHttpUtils.findDisguisedTsOffset(buf, buf.size, "https://cdn.example.com/seg01.png", "image/png")
        )
        assertEquals(
            offset,
            VodStreamHttpUtils.findDisguisedTsOffset(buf, buf.size, "https://cdn.example.com/seg01.ts", "application/octet-stream")
        )
    }

    @Test
    fun findDisguisedTsOffset_ignoresCleanTsMp4AndPlaylists() {
        val cleanTs = ByteArray(600)
        cleanTs[0] = 0x47.toByte()
        cleanTs[188] = 0x47.toByte()
        cleanTs[376] = 0x47.toByte()
        assertEquals(
            0,
            VodStreamHttpUtils.findDisguisedTsOffset(cleanTs, cleanTs.size, "https://cdn.example.com/seg.ts", "video/mp2t")
        )

        val mp4 = ByteArray(600)
        mp4[4] = 'f'.code.toByte()
        mp4[5] = 't'.code.toByte()
        mp4[6] = 'y'.code.toByte()
        mp4[7] = 'p'.code.toByte()
        mp4[20] = 0x47.toByte()
        mp4[208] = 0x47.toByte()
        mp4[396] = 0x47.toByte()
        assertEquals(
            0,
            VodStreamHttpUtils.findDisguisedTsOffset(mp4, mp4.size, "https://cdn.example.com/video.mp4", "video/mp4")
        )

        val m3u8 = "#EXTM3U\n#EXT-X-VERSION:3\n".toByteArray(Charsets.UTF_8)
        assertEquals(
            0,
            VodStreamHttpUtils.findDisguisedTsOffset(m3u8, m3u8.size, "https://cdn.example.com/master.m3u8", "application/vnd.apple.mpegurl")
        )
    }

    @Test
    fun nextContainerSkipMs_progressesAndStopsAfterThreeAttempts() {
        assertEquals(6_000L, VodStreamHttpUtils.nextContainerSkipMs(0))
        assertEquals(12_000L, VodStreamHttpUtils.nextContainerSkipMs(1))
        assertEquals(20_000L, VodStreamHttpUtils.nextContainerSkipMs(2))
        assertNull(VodStreamHttpUtils.nextContainerSkipMs(3))
    }

    @Test
    fun decideHandover_queuesInsteadOfCuttingActiveSentence() {
        // Same cue key -> IGNORE
        assertEquals(
            DubbingHandoverAction.IGNORE,
            VodDubbingEngine.decideHandover(
                newCueKey = "cue_10_abc",
                newNormalizedText = "xin chào",
                activeCueKey = "cue_10_abc",
                currentNormalizedText = "xin chào",
                lastSpokenNormalizedText = "",
                lastSpokenAtMs = 0L,
                isCurrentlySpeaking = true,
                currentElapsedMs = 800L,
                currentRemainingMs = 2_000L,
                nowMs = 5_000L
            )
        )
        // Same normalized text even if key changed (Layer 3 -> Layer 1A handover) -> IGNORE
        assertEquals(
            DubbingHandoverAction.IGNORE,
            VodDubbingEngine.decideHandover(
                newCueKey = "cue_11_abc",
                newNormalizedText = "xin chào",
                activeCueKey = "cue_10_abc",
                currentNormalizedText = "xin chào",
                lastSpokenNormalizedText = "",
                lastSpokenAtMs = 0L,
                isCurrentlySpeaking = true,
                currentElapsedMs = 800L,
                currentRemainingMs = 2_000L,
                nowMs = 5_000L
            )
        )
        // Same text just finished < 2.5s ago -> IGNORE
        assertEquals(
            DubbingHandoverAction.IGNORE,
            VodDubbingEngine.decideHandover(
                newCueKey = "cue_11_abc",
                newNormalizedText = "xin chào",
                activeCueKey = "cue_10_abc",
                currentNormalizedText = "",
                lastSpokenNormalizedText = "xin chào",
                lastSpokenAtMs = 4_000L,
                isCurrentlySpeaking = false,
                currentElapsedMs = 0L,
                currentRemainingMs = 0L,
                nowMs = 5_500L
            )
        )
        // Different sentence while current is nearly done -> QUEUE_AFTER_CURRENT
        assertEquals(
            DubbingHandoverAction.QUEUE_AFTER_CURRENT,
            VodDubbingEngine.decideHandover(
                newCueKey = "cue_12_def",
                newNormalizedText = "tôi đang tới ngay",
                activeCueKey = "cue_10_abc",
                currentNormalizedText = "đừng lo lắng quá nhé",
                lastSpokenNormalizedText = "",
                lastSpokenAtMs = 0L,
                isCurrentlySpeaking = true,
                currentElapsedMs = 1_500L,
                currentRemainingMs = 1_800L,
                nowMs = 5_000L
            )
        )
        // Very stale long utterance (>3.5s elapsed AND >2.2s remaining) -> INTERRUPT_AND_PLAY
        assertEquals(
            DubbingHandoverAction.INTERRUPT_AND_PLAY,
            VodDubbingEngine.decideHandover(
                newCueKey = "cue_20_xyz",
                newNormalizedText = "chạy mau đi",
                activeCueKey = "cue_10_abc",
                currentNormalizedText = "một câu rất dài...",
                lastSpokenNormalizedText = "",
                lastSpokenAtMs = 0L,
                isCurrentlySpeaking = true,
                currentElapsedMs = 4_500L,
                currentRemainingMs = 3_500L,
                nowMs = 10_000L
            )
        )
        // Idle with new text -> PLAY_NOW
        assertEquals(
            DubbingHandoverAction.PLAY_NOW,
            VodDubbingEngine.decideHandover(
                newCueKey = "cue_30_ghi",
                newNormalizedText = "bắt đầu thôi",
                activeCueKey = "cue_10_abc",
                currentNormalizedText = "",
                lastSpokenNormalizedText = "câu cũ",
                lastSpokenAtMs = 1_000L,
                isCurrentlySpeaking = false,
                currentElapsedMs = 0L,
                currentRemainingMs = 0L,
                nowMs = 5_000L
            )
        )
    }

    @Test
    fun shouldDisplayPartial_blocksStaleUntranslatedAndRecentCommitCollisions() {
        // Valid fresh translated partial
        assertTrue(
            LiveTvVietsubController.shouldDisplayPartial(
                sameChannel = true,
                genAtStart = 5L,
                currentGen = 5L,
                nowMs = 10_000L,
                lastCommittedAtMs = 9_000L,
                rawPartial = "Equal to my love",
                translatedPartial = "Bằng tình yêu của tôi",
                needsTranslation = true
            )
        )
        // Stale generation (committed line published during translation)
        assertFalse(
            LiveTvVietsubController.shouldDisplayPartial(
                sameChannel = true,
                genAtStart = 5L,
                currentGen = 6L,
                nowMs = 10_000L,
                lastCommittedAtMs = 9_000L,
                rawPartial = "Equal to my love",
                translatedPartial = "Bằng tình yêu của tôi",
                needsTranslation = true
            )
        )
        // Within 450ms of committed sentence
        assertFalse(
            LiveTvVietsubController.shouldDisplayPartial(
                sameChannel = true,
                genAtStart = 6L,
                currentGen = 6L,
                nowMs = 9_300L,
                lastCommittedAtMs = 9_000L,
                rawPartial = "Hello",
                translatedPartial = "Xin chào",
                needsTranslation = true
            )
        )
        // Untranslated foreign fallback must not flash on screen
        assertFalse(
            LiveTvVietsubController.shouldDisplayPartial(
                sameChannel = true,
                genAtStart = 6L,
                currentGen = 6L,
                nowMs = 10_000L,
                lastCommittedAtMs = 9_000L,
                rawPartial = "Equal to my love",
                translatedPartial = "Equal to my love",
                needsTranslation = true
            )
        )
    }

    @Test
    fun inferStreamTypeFromBytes_detectsHlsBomMp4MkvTsAndFallback() {
        val hlsWithBom = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) +
            "\n#EXTM3U\n#EXT-X-VERSION:3".toByteArray(Charsets.US_ASCII)
        assertEquals(
            "hls",
            VodStreamHttpUtils.inferStreamTypeFromBytes(hlsWithBom, hlsWithBom.size, "application/octet-stream", "https://cdn.example.com/live/playlist")
        )

        val mp4Header = ByteArray(16).apply {
            this[4] = 'f'.code.toByte()
            this[5] = 't'.code.toByte()
            this[6] = 'y'.code.toByte()
            this[7] = 'p'.code.toByte()
        }
        assertEquals(
            "mp4",
            VodStreamHttpUtils.inferStreamTypeFromBytes(mp4Header, mp4Header.size, "application/octet-stream", "https://cdn.example.com/stream?id=1")
        )

        val mkvHeader = byteArrayOf(0x1A, 0x45, 0xDF.toByte(), 0xA3.toByte(), 0, 0, 0, 0)
        assertEquals(
            "mp4",
            VodStreamHttpUtils.inferStreamTypeFromBytes(mkvHeader, mkvHeader.size, "application/octet-stream", "https://cdn.example.com/stream?id=2")
        )

        val tsHeader = ByteArray(200).apply {
            this[0] = 0x47.toByte()
            this[188] = 0x47.toByte()
        }
        assertEquals(
            "mpegts",
            VodStreamHttpUtils.inferStreamTypeFromBytes(tsHeader, tsHeader.size, "application/octet-stream", "https://cdn.example.com/chunk")
        )

        assertEquals(
            "auto",
            VodStreamHttpUtils.inferStreamTypeFromBytes(ByteArray(0), 0, "application/octet-stream", "https://cdn.example.com/unknown")
        )
    }

    @Test
    fun isProgressiveExtension_matchesCommonContainersAndExcludesHls() {
        assertTrue(VodStreamHttpUtils.isProgressiveExtension("https://cdn.example.com/video.mp4?token=abc"))
        assertTrue(VodStreamHttpUtils.isProgressiveExtension("https://cdn.example.com/movie.MKV#t=10"))
        assertTrue(VodStreamHttpUtils.isProgressiveExtension("https://cdn.example.com/clip.webm"))
        assertTrue(VodStreamHttpUtils.isProgressiveExtension("https://cdn.example.com/file.mov"))
        assertFalse(VodStreamHttpUtils.isProgressiveExtension("https://cdn.example.com/master.m3u8?k=1"))
        assertFalse(VodStreamHttpUtils.isProgressiveExtension("https://cdn.example.com/seg.ts"))
    }

    @Test
    fun nextVodTransientRetryDelayMs_backsOffThreeTimesThenStops() {
        assertEquals(600L, VodStreamHttpUtils.nextVodTransientRetryDelayMs(0))
        assertEquals(1_500L, VodStreamHttpUtils.nextVodTransientRetryDelayMs(1))
        assertEquals(2_800L, VodStreamHttpUtils.nextVodTransientRetryDelayMs(2))
        assertNull(VodStreamHttpUtils.nextVodTransientRetryDelayMs(3))
    }

    @Test
    fun detectSniffedStreamType_acceptsPlaylistsAndDirectVideoAndRejectsStaticAssets() {
        assertEquals("hls", detectSniffedStreamType("https://cdn.example.com/v/master.m3u8?token=1"))
        assertEquals("hls", detectSniffedStreamType("https://cdn.example.com/v/index-v1-a1.m3u8"))
        assertEquals("hls", detectSniffedStreamType("https://cdn.example.com/hls2/01/00123/master.txt?t=abc"))
        assertEquals("mp4", detectSniffedStreamType("https://cdn.example.com/video/1080p.mp4"))

        assertNull(detectSniffedStreamType("https://cdn.example.com/seg01.ts?ref=master.m3u8"))
        assertNull(detectSniffedStreamType("https://cdn.example.com/thumb.jpg?m3u8=1"))
        assertNull(detectSniffedStreamType("https://cdn.example.com/ads/video.mp4"))
        assertNull(detectSniffedStreamType("https://cdn.example.com/media.mp4"))
        assertNull(detectSniffedStreamType("https://cdn.example.com/sub.vtt"))
    }

    @Test
    fun shouldReplaceSniffedStream_prefersHlsAndMasterPlaylistWithoutDowngrading() {
        // Upgrades mp4 -> hls
        assertTrue(
            shouldReplaceSniffedStream(
                currentUrl = "https://cdn.example.com/video.mp4",
                currentType = "mp4",
                candidateUrl = "https://cdn.example.com/index-v1-a1.m3u8",
                candidateType = "hls"
            )
        )
        // Upgrades variant HLS -> master HLS on generic embed hosts
        assertTrue(
            shouldReplaceSniffedStream(
                currentUrl = "https://cdn.example.com/v/index-v1-a1.m3u8",
                currentType = "hls",
                candidateUrl = "https://cdn.example.com/v/master.m3u8",
                candidateType = "hls"
            )
        )
        // Never downgrades master HLS -> variant HLS
        assertFalse(
            shouldReplaceSniffedStream(
                currentUrl = "https://cdn.example.com/v/master.m3u8",
                currentType = "hls",
                candidateUrl = "https://cdn.example.com/v/index-v1-a1.m3u8",
                candidateType = "hls"
            )
        )
        // Preserves doppiocdn non-blurred priority
        assertTrue(
            shouldReplaceSniffedStream(
                currentUrl = "https://edge.doppiocdn.net/hls/123/blurred_480p.m3u8",
                currentType = "hls",
                candidateUrl = "https://edge.doppiocdn.net/hls/123/master/123.m3u8?psch=v1&pkey=k1",
                candidateType = "hls"
            )
        )
    }

    @Test
    fun detectSniffedStreamType_supportsExtensionlessCdnVideoDomAndVideoHeaders() {
        assertEquals("mp4", detectSniffedStreamType("https://n1.mxcontent.net/v2/abc123?s=sig&e=1"))
        assertEquals("mp4", detectSniffedStreamType("https://n1.mxdcontent.net/v/abc123?t=1"))
        assertEquals("mp4", detectSniffedStreamType("https://tapecontent.net/get_video?id=xyz"))
        assertEquals("mp4", detectSniffedStreamType("https://cdn.example.com/stream/opaque-token-123", fromVideoDom = true))
        assertEquals("hls", detectSniffedStreamType("https://cdn.example.com/stream/play?type=x.m3u8", fromVideoDom = true))
        assertEquals(
            "mp4",
            detectSniffedStreamType(
                rawUrl = "https://cdn.example.com/stream/chunked-video-id",
                requestHeaders = mapOf("Sec-Fetch-Dest" to "video")
            )
        )
        assertEquals(
            "mp4",
            detectSniffedStreamType(
                rawUrl = "https://cdn.example.com/stream/byte-range-video",
                requestHeaders = mapOf("Range" to "bytes=0-")
            )
        )
        assertNull(
            detectSniffedStreamType(
                rawUrl = "https://cdn.example.com/seg01.ts",
                requestHeaders = mapOf("Range" to "bytes=0-")
            )
        )
        assertNull(
            detectSniffedStreamType(
                rawUrl = "https://cdn.example.com/thumb/preview.jpg",
                fromVideoDom = true
            )
        )
        assertNull(
            detectSniffedStreamType(
                rawUrl = "https://cdn.example.com/ads/preroll.mp4",
                fromVideoDom = true
            )
        )
    }

    @Test
    fun embedStreamExtractor_unpacksMixDropAndExtractsAbStreamUqloadAndVidara() {
        val packedMixDrop = """
            <script>
            eval(function(p,a,c,k,e,d){e=function(c){return c};return p}('0.1="//2.3.4/5/6.7?8=9&e=a";',11,11,'MDCore|wurl|n1sxu2vld|mxcontent|net|v2|clip99|mp4|s|tok|999'.split('|'),0,{}))
            </script>
        """.trimIndent()
        val unpacked = VodEmbedStreamExtractor.unpackDeanEdwards(packedMixDrop)
        assertEquals(1, unpacked.size)
        assertTrue(unpacked[0].contains("MDCore.wurl="))

        val mixRes = VodEmbedStreamExtractor.extractDirectFromHtml(
            html = packedMixDrop,
            finalUrl = "https://mixdroop.net/e/clip99",
            hostLabel = "MixDrop"
        )
        assertEquals("https://n1sxu2vld.mxcontent.net/v2/clip99.mp4?s=tok&e=999", mixRes?.url)
        assertEquals("mp4", mixRes?.streamType)
        assertEquals("MixDrop (Exo)", mixRes?.label)
        assertEquals("https://mixdroop.net/", mixRes?.headers?.get("Referer"))

        val abStreamHtml = """
            <script>sources: [{file:"https:\/\/happyams1.streambucket.xyz\/hls2\/01\/master.m3u8?t=abc&e=7200"}]</script>
        """.trimIndent()
        val abRes = VodEmbedStreamExtractor.extractDirectFromHtml(
            html = abStreamHtml,
            finalUrl = "https://abstream.to/embed-abc.html",
            hostLabel = "AbStream"
        )
        assertEquals("https://happyams1.streambucket.xyz/hls2/01/master.m3u8?t=abc&e=7200", abRes?.url)
        assertEquals("hls", abRes?.streamType)
        assertEquals("AbStream (Exo)", abRes?.label)

        val uqloadHtml = """
            <script>var player = new Clappr.Player({sources: ["https://m1.uqload.vc/v/video123.mp4"]});</script>
        """.trimIndent()
        val uqRes = VodEmbedStreamExtractor.extractDirectFromHtml(
            html = uqloadHtml,
            finalUrl = "https://uqload.vc/embed-xyz.html",
            hostLabel = "Uqload"
        )
        assertEquals("https://m1.uqload.vc/v/video123.mp4", uqRes?.url)
        assertEquals("mp4", uqRes?.streamType)
        assertEquals("Uqload (Exo)", uqRes?.label)

        val vidaraJson = """{"streaming_url":"https://s15.s1q2105.com/hls/abc/master.m3u8?token=xyz","filecode":"1be7"}"""
        val vidRes = VodEmbedStreamExtractor.parseVidaraStreamResponse(vidaraJson, "https://vidara.to")
        assertEquals("https://s15.s1q2105.com/hls/abc/master.m3u8?token=xyz", vidRes?.url)
        assertEquals("hls", vidRes?.streamType)
        assertEquals("Vidara (Exo)", vidRes?.label)
        assertEquals("https://vidara.to/", vidRes?.headers?.get("Referer"))
    }
}
