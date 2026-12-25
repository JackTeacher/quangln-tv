package com.quangln.tv.core.vod

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DirectSourcesAdapterTest {

    @Test
    fun videoLibraryUrlDetectionAndNormalization() {
        assertTrue(VodVideoLibraryAdapter.isVideoLibraryUrl("https://pornapi.sbs"))
        assertTrue(VodVideoLibraryAdapter.isVideoLibraryUrl("https://pornapi.sbs/wp-json/video-library/v1"))
        assertTrue(VodVideoLibraryAdapter.isVideoLibraryUrl("https://example.org/wp-json/video-library/v1/videos"))
        assertFalse(VodVideoLibraryAdapter.isVideoLibraryUrl("https://phimapi.com"))
        assertFalse(VodVideoLibraryAdapter.isVideoLibraryUrl("https://www.pornhub.com"))

        assertEquals(
            "https://pornapi.sbs",
            VodVideoLibraryAdapter.normalizeSiteRoot("https://pornapi.sbs/wp-json/video-library/v1/")
        )
        assertEquals(
            "https://example.org:8443",
            VodVideoLibraryAdapter.normalizeSiteRoot("https://example.org:8443/wp-json/video-library/v1")
        )
    }

    @Test
    fun videoLibraryListAndRefreshAndStreamParsing() {
        val listJson = """
            {
              "items": [
                {
                  "id": 129127,
                  "title": "Sample 4K Clip",
                  "description": "Short clip",
                  "embed_url": "https://pornapi.sbs/?vl_embed=129127",
                  "duration_formatted": "00:29:29",
                  "release_date": "2026-12-25T06:01:32Z",
                  "tags": ["1080p", "Brunette", "4K", "Extra"],
                  "channel": null,
                  "actors": [{"name": "Alice"}],
                  "poster": {"local_url": "https://pornapi.sbs/wp-content/uploads/p1.webp"},
                  "preview": {"url": "https://veporn.com/uploads/thumb.jpg", "type": "mp4"},
                  "has_4k": true
                }
              ],
              "pagination": {"page": 1, "per_page": 24, "total": 165038, "total_pages": 6877}
            }
        """.trimIndent()

        val page = VodVideoLibraryAdapter.parseListJson(listJson, "https://pornapi.sbs", 1)
        assertEquals(1, page.items.size)
        assertEquals(165038, page.total)
        assertEquals(6877, page.pageCount)
        val item = page.items.first()
        assertEquals("vl_129127", item.id)
        assertEquals("2026", item.year)
        assertEquals("00:29:29 • 4K", item.remarks)
        assertEquals("1080p • Brunette • 4K", item.categoryName)
        assertEquals("https://pornapi.sbs/wp-content/uploads/p1.webp", item.posterUrl)
        assertEquals("https://veporn.com/uploads/thumb.jpg", item.previewStoryboardUrl)
        assertTrue(item.description.contains("Alice"))

        val embedHtml = """<script>var CFG={"refresh":{"auto":"https:\/\/pornapi.sbs\/?vl_stream=129127\u0026q=auto\u0026t=abc\u0026fmt=json"}};</script>"""
        assertEquals(
            "https://pornapi.sbs/?vl_stream=129127&q=auto&t=abc&fmt=json",
            VodVideoLibraryAdapter.extractRefreshUrl(embedHtml)
        )
        assertNull(VodVideoLibraryAdapter.extractRefreshUrl("<html>no refresh</html>"))

        val streamJson = """
            {
              "sources": [
                {"u": "https://cdn.veporn.com/v/480.mp4", "d": "480p", "w": 854, "t": "mp4"},
                {"u": "https://cdn.veporn.com/v/1080.mp4", "d": "1080p", "w": 1920, "t": "mp4"}
              ]
            }
        """.trimIndent()
        val eps = VodVideoLibraryAdapter.parseStreamEpisodes(streamJson, "https://pornapi.sbs")
        assertEquals(2, eps.size)
        assertEquals("https://cdn.veporn.com/v/1080.mp4", eps[0].url)
        assertEquals("mp4", eps[0].streamType)
        assertEquals("1080p", eps[0].label)
        assertEquals("https://pornapi.sbs/", eps[0].headers["Referer"])
        assertTrue(eps[0].skipDefaultReferer)
    }

    @Test
    fun pornhubUrlDetectionAndHtmlParsing() {
        assertTrue(VodPornhubAdapter.isPornhubUrl("https://www.pornhub.com"))
        assertTrue(VodPornhubAdapter.isPornhubUrl("https://pornhub.com/video"))
        assertTrue(VodPornhubAdapter.isPornhubUrl("https://www.pornhub.org"))
        assertFalse(VodPornhubAdapter.isPornhubUrl("https://pornapi.sbs"))
        assertEquals("https://www.pornhub.com", VodPornhubAdapter.normalizeSiteRoot("https://pornhub.com/video"))

        val catHtml = """
            <a href="/video?c=3"><strong>Amateur</strong> <span>583,199 Videos</span></a>
            <a href="/video?c=1"><span>Asian 77,941 Videos</span></a>
            <a href="/video?c=3">Amateur 583,199 Videos</a>
        """.trimIndent()
        val cats = VodPornhubAdapter.parseCategoriesHtml(catHtml)
        assertEquals("all", cats[0].id)
        assertEquals(VodPornhubAdapter.LATEST_CATEGORY_ID, cats[1].id)
        assertEquals("phcat:3", cats[2].id)
        assertEquals("Amateur", cats[2].name)
        assertEquals("phcat:1", cats[3].id)

        val listHtml = """
            <div class="wrapper">
            <li class="pcVideoListItem js-pop" data-video-vkey="ph12345">
              <a title="Tom &amp; Jerry Clip" href="/view_video.php?viewkey=ph12345">
                <img data-thumb_url="https://cdn.example.com/t1.jpg" />
              </a>
              <var class="duration">12:34</var>
            </li>
            </div>
        """.trimIndent()
        val page = VodPornhubAdapter.parseListHtml(listHtml, "https://www.pornhub.com", 1)
        assertEquals(1, page.items.size)
        assertEquals("ph_ph12345", page.items[0].id)
        assertEquals("Tom & Jerry Clip", page.items[0].title)
        assertEquals("https://cdn.example.com/t1.jpg", page.items[0].posterUrl)
        assertEquals("12:34", page.items[0].remarks)
        assertEquals(2, page.pageCount)
    }

    @Test
    fun pornhubNestedMediaDefinitionsSelectsHighestHls() {
        val html = """
            <script>
            var flashvars = {"mediaDefinitions":[
              {"format":"mp4","quality":"[720,480]","videoUrl":"https://www.pornhub.com/video/get_media?s=abc"},
              {"format":"hls","quality":"480","videoUrl":"https://ev-h.phncdn.com/hls/480/master.m3u8?validfrom=1"},
              {"format":"hls","quality":"1080","videoUrl":"https://ev-h.phncdn.com/hls/1080/master.m3u8?validfrom=1"},
              {"format":"hls","quality":"720","videoUrl":"https://ev-h.phncdn.com/hls/720/master.m3u8?validfrom=1"}
            ],"other":"value"};
            </script>
        """.trimIndent()

        val arr = VodPornhubAdapter.extractMediaDefinitionsArray(html)
        assertNotNull(arr)
        assertEquals(4, arr!!.size)

        val eps = VodPornhubAdapter.extractDirectEpisodesFromHtml(html, "https://www.pornhub.com")
        assertEquals(3, eps.size)
        assertEquals("1080p (HLS)", eps[0].label)
        assertEquals("hls", eps[0].streamType)
        assertTrue(eps[0].url.contains("/hls/1080/"))
        assertEquals("https://www.pornhub.com/", eps[0].headers["Referer"])
    }

    @Test
    fun repositoryProtocolAndAdultFilterMatchBothSources() {
        val repo = VodRepository()
        assertEquals("VideoAPI", repo.detectProtocolLabelSync("https://pornapi.sbs"))
        assertEquals("VideoAPI", repo.detectProtocolLabelSync("https://pornapi.sbs/wp-json/video-library/v1"))
        assertEquals("Direct HLS", repo.detectProtocolLabelSync("https://www.pornhub.com"))
        assertTrue(VodAdultContentFilter.isAdultUrl("https://pornapi.sbs"))
        assertTrue(VodAdultContentFilter.isAdultUrl("https://www.pornhub.com"))
    }
}
