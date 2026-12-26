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
    fun pornhubMobileAndAnchorFallbacksAndArrayQuality() {
        // Tier 2: mobile layout without pcVideoListItem
        val mobileHtml = """
            <div class="videoListItem">
              <div data-video-vkey="phmob99">
                <img alt="Mobile Test Clip" src="data:image/gif;base64,R0lGODlh" data-src="https://di.phncdn.com/videos/mob99.jpg" />
                <a href="/view_video.php?viewkey=phmob99">Mobile Test Clip</a>
                <span class="videoDuration">08:15</span>
              </div>
            </div>
        """.trimIndent()
        val p2 = VodPornhubAdapter.parseListHtml(mobileHtml, "https://www.pornhub.com", 1)
        assertEquals(1, p2.items.size)
        assertEquals("ph_phmob99", p2.items[0].id)
        assertEquals("Mobile Test Clip", p2.items[0].title)
        assertEquals("https://di.phncdn.com/videos/mob99.jpg", p2.items[0].posterUrl)
        assertEquals("08:15", p2.items[0].remarks)

        // Tier 3: anchor-only layout without data-video-vkey
        val anchorHtml = """
            <div class="card">
              <a href="/view_video.php?viewkey=phanc77" title="Anchor Only Title">
                <img data-image="https://ei.phncdn.com/videos/anc77.jpg" />
              </a>
            </div>
        """.trimIndent()
        val p3 = VodPornhubAdapter.parseListHtml(anchorHtml, "https://www.pornhub.com", 1)
        assertEquals(1, p3.items.size)
        assertEquals("ph_phanc77", p3.items[0].id)
        assertEquals("Anchor Only Title", p3.items[0].title)
        assertEquals("https://ei.phncdn.com/videos/anc77.jpg", p3.items[0].posterUrl)

        // Assignment syntax + quality as JSON array + get_media extraction
        val jsHtml = """
            <script>
            var mediaDefinitions = [
              {"format":"mp4","quality":[1080,720],"videoUrl":"https://cdn.phncdn.com/vid.mp4?t=1"},
              {"format":"mp4","quality":[720,480],"videoUrl":"https://www.pornhub.com/video/get_media?s=xyz"}
            ];
            </script>
        """.trimIndent()
        val eps = VodPornhubAdapter.extractDirectEpisodesFromHtml(jsHtml, "https://www.pornhub.com")
        assertEquals(1, eps.size)
        assertEquals("1080p (MP4)", eps[0].label)
        assertEquals(
            "https://www.pornhub.com/video/get_media?s=xyz",
            VodPornhubAdapter.extractGetMediaUrl(jsHtml)
        )
    }

    @Test
    fun repositoryProtocolAndAdultFilterMatchBothSources() {
        val repo = VodRepository()
        assertEquals("VideoAPI", repo.detectProtocolLabelSync("https://pornapi.sbs"))
        assertEquals("VideoAPI", repo.detectProtocolLabelSync("https://pornapi.sbs/wp-json/video-library/v1"))
        assertEquals("Direct HLS", repo.detectProtocolLabelSync("https://www.pornhub.com"))
        assertEquals("Live Cam", repo.detectProtocolLabelSync("https://stripchat.com"))
        assertTrue(VodAdultContentFilter.isAdultUrl("https://pornapi.sbs"))
        assertTrue(VodAdultContentFilter.isAdultUrl("https://www.pornhub.com"))
        assertTrue(VodAdultContentFilter.isAdultUrl("https://stripchat.com"))
    }

    @Test
    fun stripchatParsingLockedRoomsAdvertAndStateExtraction() {
        assertTrue(VodStripchatAdapter.isStripchatUrl("https://stripchat.com"))
        assertTrue(VodStripchatAdapter.isStripchatUrl("https://vi.stripchat.com/girls/vietnamese"))
        assertTrue(VodStripchatAdapter.isStripchatUrl("https://stripchat.global"))
        assertFalse(VodStripchatAdapter.isStripchatUrl("https://phimapi.com"))
        assertEquals("https://stripchat.com", VodStripchatAdapter.normalizeSiteRoot("https://stripchat.com/girls/asian"))

        // Blocks JSON: dedup + locked room + relative thumb normalization
        val blocksJson = """
            {
              "blocks": [
                {
                  "models": [
                    {
                      "id": 281065915,
                      "username": "j31354",
                      "status": "public",
                      "isLive": true,
                      "viewersCount": 420,
                      "country": "vn",
                      "previewUrlThumbSmall": "/thumbs/281065915.webp",
                      "presets": ["480p", "240p"]
                    },
                    {
                      "id": 259766185,
                      "username": "cookie522",
                      "status": "private",
                      "isLive": true,
                      "viewersCount": 12,
                      "avatarUrl": "https://static-proxy.strpst.com/av/cookie.webp",
                      "presets": ["160p_blurred"]
                    }
                  ]
                },
                {
                  "models": [
                    {"id": 281065915, "username": "j31354", "status": "public", "isLive": true}
                  ]
                }
              ]
            }
        """.trimIndent()
        val blocksPage = VodStripchatAdapter.parseBlocksJson(blocksJson, "https://stripchat.com")
        assertEquals(2, blocksPage.items.size)
        assertEquals("sc_j31354", blocksPage.items[0].id)
        assertEquals("j31354", blocksPage.items[0].title)
        assertEquals("https://static-proxy.strpst.com/thumbs/281065915.webp", blocksPage.items[0].posterUrl)
        assertEquals("VN", blocksPage.items[0].area)
        assertTrue(blocksPage.items[0].remarks.contains("LIVE"))
        assertTrue(blocksPage.items[0].remarks.contains("480p"))
        assertTrue(blocksPage.items[1].title.startsWith(VodStripchatAdapter.LOCK_PREFIX))
        assertTrue(blocksPage.items[1].remarks.contains(VodStripchatAdapter.LOCK_PREFIX))

        // Search JSON: live rooms sorted ahead of offline
        val searchJson = """
            {
              "groups": {
                "username": {
                  "models": [
                    {"id": 1, "username": "offUser", "status": "off", "isLive": false},
                    {"id": 2, "username": "liveUser", "status": "public", "isLive": true}
                  ]
                }
              }
            }
        """.trimIndent()
        val searchPage = VodStripchatAdapter.parseSearchJson(searchJson, "https://stripchat.com")
        assertEquals(2, searchPage.items.size)
        assertEquals("sc_liveUser", searchPage.items[0].id)
        assertEquals("sc_offUser", searchPage.items[1].id)

        // Preloaded state extraction with escaped quotes + tag page models
        val ssrHtml = """
            <script>window.__PRELOADED_STATE__ = {"tagPage":{"models":[{"id":237391228,"username":"vnGirl","status":"public","isLive":true,"note":"hi } \"ok\""}]}};</script>
        """.trimIndent()
        val tagPage = VodStripchatAdapter.parseTagPageHtml(ssrHtml, "https://stripchat.com")
        assertEquals(1, tagPage.items.size)
        assertEquals("sc_vnGirl", tagPage.items[0].id)

        // Advert detection & first HTTP URL helper
        val master = "#EXTM3U\n#EXT-X-MOUFLON:PSCH:v2:abc\nhttps://media-hls.doppiocdn.media/b-hls-02/123/123_480p.m3u8\n"
        assertEquals(
            "https://media-hls.doppiocdn.media/b-hls-02/123/123_480p.m3u8",
            VodStripchatAdapter.firstHttpUrl(master)
        )
        assertTrue(VodStripchatAdapter.isAdvertPlaylist("#EXTM3U\n#EXT-X-MOUFLON-ADVERT\nseg.ts\n"))
        assertFalse(VodStripchatAdapter.isAdvertPlaylist("#EXTM3U\n#EXTINF:2.0,\nseg.ts\n"))
    }

    @Test
    fun videoLibraryCountryTagAndFacetUrlBuilderAndParser() {
        assertEquals("vietnamese", VodVideoLibraryAdapter.resolveCountryTagSlug("viet-nam"))
        assertEquals("japanese", VodVideoLibraryAdapter.resolveCountryTagSlug("japanese"))
        assertEquals("american", VodVideoLibraryAdapter.resolveCountryTagSlug("au-my"))
        assertNull(VodVideoLibraryAdapter.resolveCountryTagSlug("all"))
        assertEquals("alice-smith", VodVideoLibraryAdapter.slugifyFacet("Alice Smith!"))

        val filter = VideoLibraryFilterState(
            enabled = true,
            only4k = true,
            sort = VodVideoLibrarySort.MOST_VIEWED,
            selectedActorSlug = "alice-smith",
            selectedActorName = "Alice Smith",
            selectedChannelSlug = "studio-one",
            selectedNetworkSlug = "net-alpha"
        )
        val url = VodVideoLibraryAdapter.buildVideosUrl(
            origin = "https://pornapi.sbs",
            page = 2,
            categoryId = "vltag:brunette",
            keyword = "",
            countrySlug = "nhat-ban",
            filter = filter
        )
        assertTrue(url.contains("page=2"))
        assertTrue(url.contains("orderby=views"))
        assertTrue(url.contains("order=desc"))
        assertTrue(url.contains("tag=brunette%2Cjapanese%2C4k"))
        assertTrue(url.contains("actor=alice-smith"))
        assertTrue(url.contains("channel=studio-one"))
        assertTrue(url.contains("network=net-alpha"))

        val facetsJson = """
            {
              "items": [
                {"name": "Alice Smith", "slug": "alice-smith", "video_count": 120},
                {"name": "Bob Studio", "video_count": 45}
              ]
            }
        """.trimIndent()
        val facets = VodVideoLibraryAdapter.parseFacetOptionsJson(facetsJson)
        assertEquals(2, facets.size)
        assertEquals("alice-smith", facets[0].slug)
        assertEquals(120, facets[0].count)
        assertEquals("bob-studio", facets[1].slug)
        assertEquals(45, facets[1].count)

        val itemJson = """
            {
              "items": [
                {
                  "id": 999,
                  "title": "Facet Item",
                  "channel": {"name": "Top Studio"},
                  "actors": [{"name": "Alice"}, "Bob"],
                  "tags": ["4K", "Asian"]
                }
              ],
              "pagination": {"page": 1, "total_pages": 1, "total": 1}
            }
        """.trimIndent()
        val item = VodVideoLibraryAdapter.parseListJson(itemJson, "https://pornapi.sbs", 1).items.first()
        assertEquals("Top Studio", item.channelName)
        assertEquals(listOf("Alice", "Bob"), item.actors)
    }
}
