package com.quangln.tv.core.vod

import com.quangln.tv.core.player.StripchatMouflonDecryptor
import com.quangln.tv.ui.shared.detectSniffedStreamType
import com.quangln.tv.ui.shared.isBlockedAdHost
import com.quangln.tv.ui.shared.isBlockedAdRequest
import com.quangln.tv.ui.shared.isSameTargetSiteFamily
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

    @Test
    fun stripchatWebViewDoesNotBlockOwnTargetDomainButBlocksPopupOnOtherSites() {
        assertTrue(isSameTargetSiteFamily("https://vi.stripchat.global/api/front/v2/models", "stripchat.global"))
        assertTrue(isSameTargetSiteFamily("https://edge-hls.doppiocdn.media/hls/123/master/123_auto.m3u8", "stripchat.global"))
        assertTrue(isSameTargetSiteFamily("https://static-proxy.strpst.com/thumbs/1.webp", "stripchat.com"))
        assertFalse(isSameTargetSiteFamily("https://stripchat.com/pop", "phimmoi.net"))

        assertFalse(isBlockedAdHost("https://vi.stripchat.global/lalisa", allowedRootDomain = "stripchat.global"))
        assertFalse(isBlockedAdRequest("https://vi.stripchat.global/api/front/v2/models", allowedRootDomain = "stripchat.global"))
        assertFalse(isBlockedAdRequest("https://edge-hls.doppiocdn.media/hls/1/master/1_auto.m3u8", allowedRootDomain = "stripchat.global"))

        // Still block Stripchat/Chaturbate popups on unrelated movie sites
        assertTrue(isBlockedAdHost("https://vi.stripchat.global/pop", allowedRootDomain = "phimmoi.net"))
        assertTrue(isBlockedAdRequest("https://stripchat.com/banner.js", allowedRootDomain = "phimmoi.net"))
        assertTrue(isBlockedAdHost("https://chaturbate.com/in/?tour=1", allowedRootDomain = "phimmoi.net"))
        assertFalse(isBlockedAdHost("https://chaturbate.com/room1", allowedRootDomain = "chaturbate.com"))
    }

    @Test
    fun stripchatHlsVariantParserAlwaysPicksHighestQualityNonBlurred() {
        val master = """
            #EXTM3U
            #EXT-X-STREAM-INF:BANDWIDTH=300000,RESOLUTION=284x160,NAME="160p_blurred"
            160p_blurred.m3u8
            #EXT-X-STREAM-INF:BANDWIDTH=600000,RESOLUTION=426x240,NAME="240p"
            https://media-hls.doppiocdn.media/b-hls-02/123/123_240p.m3u8
            #EXT-X-STREAM-INF:BANDWIDTH=1500000,RESOLUTION=854x480,NAME="480p"
            https://media-hls.doppiocdn.media/b-hls-02/123/123_480p.m3u8
            #EXT-X-STREAM-INF:BANDWIDTH=5200000,RESOLUTION=1920x1080,NAME="1080p"
            https://media-hls.doppiocdn.media/b-hls-02/123/123_1080p.m3u8
            #EXT-X-STREAM-INF:BANDWIDTH=2800000,RESOLUTION=1280x720,NAME="720p"
            https://media-hls.doppiocdn.media/b-hls-02/123/123_720p.m3u8
        """.trimIndent()
        val variants = VodStripchatAdapter.parseHlsVariantsSortedByQuality(
            master,
            "https://edge-hls.doppiocdn.media/hls/123/master/123_auto.m3u8"
        )
        assertEquals(4, variants.size)
        assertEquals("1080p", variants[0].label)
        assertEquals("720p", variants[1].label)
        assertEquals("480p", variants[2].label)
        assertEquals("240p", variants[3].label)
        assertTrue(variants.none { it.label.contains("blurred", ignoreCase = true) })
    }

    @Test
    fun stripchatMouflonObfuscatedAndAdvertDetection() {
        val clean = "#EXTM3U\n#EXTINF:2.0,\nhttps://media-hls.doppiocdn.media/seg_001.ts\n"
        val advert = "#EXTM3U\n#EXT-X-MOUFLON-ADVERT\n#EXTINF:12.0,\nhttps://media-hls.doppiocdn.media/cpa/v4/ad.ts\n"
        val obfuscated = """
            #EXTM3U
            #EXT-X-MOUFLON:FILE:abc123def456==
            #EXTINF:2.0,
            media.mp4
        """.trimIndent()
        assertFalse(VodStripchatAdapter.isAdvertPlaylist(clean))
        assertFalse(VodStripchatAdapter.isObfuscatedMouflonPlaylist(clean))
        assertTrue(VodStripchatAdapter.isAdvertPlaylist(advert))
        assertTrue(VodStripchatAdapter.isObfuscatedMouflonPlaylist(obfuscated))
    }

    @Test
    fun stripchatCamApiAndDynamicFilterGroupsParsing() {
        val camJson = """
            {
              "user": {
                "user": {
                  "id": 281065915,
                  "username": "lalisa-damdang",
                  "status": "public",
                  "isLive": true,
                  "country": "vn",
                  "tags": ["vietnamese", "hd", "asian"],
                  "avatarUrl": "/av/281065915.webp"
                }
              },
              "cam": {
                "isCamAvailable": true,
                "streamName": "281065915",
                "viewersCount": 611,
                "viewServers": {"flashphoner-hls": "b-hls-05"}
              }
            }
        """.trimIndent()
        val meta = VodStripchatAdapter.parseCamApiJson(camJson)
        assertNotNull(meta)
        assertEquals("281065915", meta!!.streamName)
        assertEquals("b-hls-05", meta.flashphonerHlsHost)
        assertTrue(meta.isLive)
        assertEquals(611, meta.viewersCount)
        assertEquals("vn", meta.country)
        assertTrue(meta.tags.contains("vietnamese"))

        val dynamicCfg = """
            {
              "tagGroups": [
                {
                  "id": "region",
                  "title": "Khu vực",
                  "tags": [
                    {"slug": "vietnamese", "label": "Việt Nam", "count": 42},
                    {"slug": "japanese", "label": "Nhật Bản", "count": 88}
                  ]
                }
              ]
            }
        """.trimIndent()
        val groups = VodStripchatAdapter.parseSiteFilterGroupsJson(dynamicCfg)
        assertEquals(1, groups.size)
        assertEquals("region", groups[0].id)
        assertEquals(2, groups[0].tags.size)
        assertEquals("vietnamese", groups[0].tags[0].slug)
        assertEquals(42, groups[0].tags[0].count)

        val ssrHtml = """
            <script>window.__PRELOADED_STATE__ = {"tagGroups":[{"id":"age","title":"Độ tuổi","tags":[{"slug":"teen","name":"Teen 18+"}]}]};</script>
        """.trimIndent()
        val htmlGroups = VodStripchatAdapter.parseSiteFilterGroupsFromHtml(ssrHtml)
        assertEquals(1, htmlGroups.size)
        assertEquals("age", htmlGroups[0].id)
    }

    @Test
    fun stripchatFavoritesAccountSyncParsesJsonStateAndHtml() {
        val origin = "https://vi.stripchat.global"

        // 1. JSON API payload
        val jsonPayload = """
            {
              "currentUser": {"username": "quangln"},
              "favorites": [
                {"id": 101, "username": "modelOne", "isLive": true, "avatarUrl": "/av/1.webp"},
                {"id": 102, "username": "modelTwo", "isLive": false, "avatarUrl": "https://static-proxy.strpst.com/av/2.webp"}
              ]
            }
        """.trimIndent()
        val (acct1, models1) = VodStripchatAdapter.parseFavoritesPayload(jsonPayload, origin)
        assertEquals("quangln", acct1)
        assertEquals(2, models1.size)
        assertEquals("sc:modelone", models1[0].key)
        assertTrue(models1[0].followedWeb)
        assertFalse(models1[0].followedLocal)
        assertEquals("Stripchat", models1[0].site)

        // 2. Slim marker injected by WebView JS
        val markerPayload = """
            <!--QLN_SC_STATE:{"user":{"user":{"username":"vipuser"}},"favorites":{"models":[{"id":202,"username":"AliceCam","isLive":true}]}}-->
            <html></html>
        """.trimIndent()
        val (acct2, models2) = VodStripchatAdapter.parseFavoritesPayload(markerPayload, origin)
        assertEquals("vipuser", acct2)
        assertEquals(1, models2.size)
        assertEquals("sc:alicecam", models2[0].key)

        // 3. Rendered DOM HTML fallback
        val htmlPayload = """
            <div>
              <a href="/girls">Girls</a>
              <a href="/favorites">Favs</a>
              <a href="/luna_star"><img src="https://static-proxy.strpst.com/thumbs/luna.webp" /></a>
            </div>
        """.trimIndent()
        val (_, models3) = VodStripchatAdapter.parseFavoritesPayload(htmlPayload, origin)
        assertEquals(1, models3.size)
        assertEquals("sc:luna_star", models3[0].key)

        // Separate Stripchat vs LiveCamRips followed lists cleanly
        val lcrModel = VodFollowedModel(key = "lcr:99", modelId = "99", slug = "lcr_one", displayName = "lcr_one", sourceId = "src_lcr")
        val combined = listOf(models1[0], lcrModel)
        assertEquals(1, combined.filterForStripchatSource("src_sc").size)
        assertEquals(1, combined.filterForLiveCamRipsSource().size)
        assertEquals("sc:modelone", combined.filterForStripchatSource("src_sc")[0].key)
        assertEquals("lcr:99", combined.filterForLiveCamRipsSource()[0].key)
    }

    @Test
    fun pimpBunnyUrlDetectionAndServerFilterUrlBuilder() {
        assertTrue(VodPimpBunnyAdapter.isPimpBunnyUrl("https://pimpbunny.com"))
        assertTrue(VodPimpBunnyAdapter.isPimpBunnyUrl("https://www.pimpbunny.com/categories/4k/"))
        assertFalse(VodPimpBunnyAdapter.isPimpBunnyUrl("https://pornapi.sbs"))
        assertEquals("https://pimpbunny.com", VodPimpBunnyAdapter.normalizeSiteRoot("https://pimpbunny.com/videos/"))
        assertTrue(VodAdultContentFilter.isAdultUrl("https://pimpbunny.com"))
        assertEquals("Direct MP4", VodRepository().detectProtocolLabelSync("https://pimpbunny.com"))

        val filter = PimpBunnyFilterState(
            enabled = true,
            sort = VodPimpBunnySort.MOST_VIEWED,
            duration = VodPimpBunnyDuration.MIN_10_30
        )
        assertEquals(
            "https://pimpbunny.com/categories/4k/2/?sort_by=video_viewed&duration=10%3B30",
            VodPimpBunnyAdapter.buildListUrl("https://pimpbunny.com", 2, "pbcat:4k", "", filter)
        )
        assertEquals(
            "https://pimpbunny.com/search/asian%20cosplay/?sort_by=rating",
            VodPimpBunnyAdapter.buildListUrl("https://pimpbunny.com", 1, "all", "asian cosplay", PimpBunnyFilterState(enabled = true, sort = VodPimpBunnySort.TOP_RATED))
        )
        assertEquals(
            "https://pimpbunny.com/models/sweetiefox/2/",
            VodPimpBunnyAdapter.buildListUrl("https://pimpbunny.com", 2, "all", "", PimpBunnyFilterState(enabled = true, selectedModelPath = "/models/sweetiefox/"))
        )
    }

    @Test
    fun pimpBunnyAstroCategoriesVideoCardsAndModelsParsing() {
        val catHtml = """
            <astro-island component-url="/_astro/index.D2whiKb4.js" props="{&quot;href&quot;:[0,&quot;/categories/&quot;],&quot;items&quot;:[1,[[0,{&quot;id&quot;:[0,966],&quot;name&quot;:[0,&quot;4K&quot;],&quot;slug&quot;:[0,&quot;4k&quot;],&quot;total&quot;:[0,6427]}],[0,{&quot;id&quot;:[0,183],&quot;name&quot;:[0,&quot;Blowjob&quot;],&quot;slug&quot;:[0,&quot;blowjob&quot;],&quot;total&quot;:[0,36194]}]]]}"></astro-island>
        """.trimIndent()
        val cats = VodPimpBunnyAdapter.parseCategoriesFromHtml(catHtml)
        assertEquals(3, cats.size)
        assertEquals("all", cats[0].id)
        assertEquals("pbcat:4k", cats[1].id)
        assertEquals("4K (6.4k)", cats[1].name)
        assertEquals("pbcat:blowjob", cats[2].id)

        val listHtml = """
            <div>
              <a class="_link_596rg_7 b6m-video" href="/videos/sample-clip-1/">
                <img src="https://pimpbunny.com/contents/1.jpg" alt="Sample &amp; Clip 1" />
                <div class="_duration_596rg_29 text-sm">16:17</div>
                <div data-preview-url="https://pimpbunny.com/get_video/prev.mp4"></div>
              </a>
              <div class="_info_596rg_58">
                <a href="/onlyfans-creators/alice-creator/">Alice Creator</a>
                <div class="_stats_596rg_92"><span>125K</span></div>
              </div>
              <a href="/videos/3069/">3069</a>
            </div>
        """.trimIndent()
        val page = VodPimpBunnyAdapter.parseVideoListHtml(listHtml, "https://pimpbunny.com", 1)
        assertEquals(1, page.items.size)
        assertEquals("pb_sample-clip-1", page.items[0].id)
        assertEquals("Sample & Clip 1", page.items[0].title)
        assertEquals("16:17 • 125K xem", page.items[0].remarks)
        assertEquals("Alice Creator", page.items[0].channelName)
        assertEquals(3069, page.pageCount)

        val modelsHtml = """
            <a href="/models/sweetiefox/"><img src="https://pimpbunny.com/contents/models/sf.jpg" alt="Sweetie Fox" /></a>
        """.trimIndent()
        val models = VodPimpBunnyAdapter.parseModelsListHtml(modelsHtml, "https://pimpbunny.com")
        assertEquals(1, models.size)
        assertEquals("pb:sweetiefox", models[0].key)
        assertEquals("Sweetie Fox", models[0].displayName)
        assertEquals("/models/sweetiefox/", models[0].category)
    }

    @Test
    fun pimpBunnyOpenPlayerMultiQualityDirectMp4HighestFirst() {
        val html = """
            <astro-island component-url="/_astro/OpenPlayer.js" props="{&quot;videoId&quot;:[0,614879],&quot;sources&quot;:[1,[[0,{&quot;name&quot;:[0,&quot;720p&quot;],&quot;quality&quot;:[0,null],&quot;src&quot;:[0,&quot;https://pimpbunny.com/get_video/a/720.mp4?t=1&quot;]}],[0,{&quot;name&quot;:[0,&quot;1440p&quot;],&quot;quality&quot;:[0,&quot;2k&quot;],&quot;src&quot;:[0,&quot;https://pimpbunny.com/get_video/a/1440.mp4?t=1&quot;]}],[0,{&quot;name&quot;:[0,&quot;1080p&quot;],&quot;quality&quot;:[0,&quot;hd&quot;],&quot;src&quot;:[0,&quot;https://pimpbunny.com/get_video/a/1080.mp4?t=1&quot;]}]]],&quot;thumbnails&quot;:[0,{&quot;url&quot;:[0,&quot;https://pimpbunny.com/contents/timelines/&quot;],&quot;count&quot;:[0,98]}]}"></astro-island>
        """.trimIndent()
        val eps = VodPimpBunnyAdapter.parseOpenPlayerSources(html, "https://pimpbunny.com")
        assertEquals(3, eps.size)
        assertEquals("1440p (MP4)", eps[0].label)
        assertEquals("1080p (MP4)", eps[1].label)
        assertEquals("720p (MP4)", eps[2].label)
        assertEquals("mp4", eps[0].streamType)
        assertEquals("https://pimpbunny.com/", eps[0].headers["Referer"])
    }

    @Test
    fun pimpBunnyAccountUserSubscriptionsAndPlaylistsParsing() {
        val html = """
            <astro-island component-url="/_astro/ActionButtons.js" props="{&quot;user&quot;:[0,{&quot;id&quot;:[0,98765],&quot;username&quot;:[0,&quot;jacktv&quot;]}]}"></astro-island>
            <a href="/my/playlists/favorites/">Favorites</a>
            <a href="/members/98765/playlists/watch-later/">Watch Later</a>
        """.trimIndent()
        val (uid, uname) = VodPimpBunnyAdapter.parseUserFromHtml(html)
        assertEquals("98765", uid)
        assertEquals("jacktv", uname)

        val pls = VodPimpBunnyAdapter.parsePlaylistsHtml(html, "https://pimpbunny.com")
        assertEquals(2, pls.size)
        assertEquals("favorites", pls[0].id)
        assertEquals("https://pimpbunny.com/my/playlists/favorites/", pls[0].url)
        assertEquals("watch-later", pls[1].id)

        val pbModel = VodFollowedModel(key = "pb:sweetiefox", modelId = "1", slug = "sweetiefox", displayName = "Sweetie Fox", sourceId = "src_pb")
        val scModel = VodFollowedModel(key = "sc:alice", modelId = "2", slug = "alice", displayName = "alice", sourceId = "src_sc")
        val all = listOf(pbModel, scModel)
        assertEquals(listOf("pb:sweetiefox"), all.filterForPimpBunnySource("src_pb").map { it.key })
        assertEquals(listOf("sc:alice"), all.filterForStripchatSource("src_sc").map { it.key })
        assertTrue(all.filterForLiveCamRipsSource().isEmpty())
    }

    private fun encodeMouflonTokenForTest(plain: String, pdkey: String): String {
        val hash = java.security.MessageDigest.getInstance("SHA-256")
            .digest(pdkey.toByteArray(Charsets.UTF_8))
        val plainBytes = plain.toByteArray(Charsets.UTF_8)
        val xored = ByteArray(plainBytes.size) { i ->
            (plainBytes[i].toInt() xor hash[i % hash.size].toInt()).toByte()
        }
        return java.util.Base64.getEncoder().encodeToString(xored).trimEnd('=')
    }

    @Test
    fun mouflonV1DecryptsFileTagAndRemovesTag() {
        val pkey = "Zokee2OhPh9kugh4"
        val pdkey = "Quean4cai9boJa5a"
        val realFile = "281065915_1735200000_0042.mp4"
        val enc = encodeMouflonTokenForTest(realFile, pdkey)
        val mediaPlaylist = """
            #EXTM3U
            #EXT-X-VERSION:6
            #EXT-X-MOUFLON:PSCH:v1:$pkey
            #EXT-X-MOUFLON:FILE:$enc
            #EXTINF:2.0,
            https://media-hls.doppiocdn.org/b-hls-05/281065915/media.mp4
        """.trimIndent()
        val tx = StripchatMouflonDecryptor.decryptMediaPlaylist(
            mediaBody = mediaPlaylist,
            requestUrl = "https://media-hls.doppiocdn.org/b-hls-05/281065915/281065915.m3u8",
            callFactory = null
        )
        assertTrue(tx is StripchatMouflonDecryptor.TransformResult.Rewritten)
        val body = (tx as StripchatMouflonDecryptor.TransformResult.Rewritten).body
        assertFalse(body.contains("#EXT-X-MOUFLON:FILE:"))
        assertFalse(body.contains("media.mp4"))
        assertTrue(body.contains("https://media-hls.doppiocdn.org/b-hls-05/281065915/$realFile"))
    }

    @Test
    fun mouflonV2DecryptsUriTagForSegmentsAndLlHlsParts() {
        val pkey = "Zokee2OhPh9kugh4"
        val pdkey = "Quean4cai9boJa5a"
        val secretPart = "seg42part"
        val encReversed = encodeMouflonTokenForTest(secretPart, pdkey).reversed()
        val fullEncryptedUri = "https://media-hls.doppiocdn.media/b-hls-07/12345/12345_${encReversed}_720p.mp4"
        val expectedRealUri = "https://media-hls.doppiocdn.media/b-hls-07/12345/12345_${secretPart}_720p.mp4"
        val mediaPlaylist = """
            #EXTM3U
            #EXT-X-VERSION:9
            #EXT-X-MOUFLON:URI:$fullEncryptedUri
            #EXT-X-PART:DURATION=0.5,URI="https://media-hls.doppiocdn.media/b-hls-07/12345/media.mp4"
            #EXT-X-MOUFLON:URI:$fullEncryptedUri
            #EXTINF:2.0,
            https://media-hls.doppiocdn.media/b-hls-07/12345/media.mp4
        """.trimIndent()
        val tx = StripchatMouflonDecryptor.decryptMediaPlaylist(
            mediaBody = mediaPlaylist,
            requestUrl = "https://media-hls.doppiocdn.media/b-hls-07/12345/12345_720p.m3u8?psch=v2&pkey=$pkey",
            callFactory = null
        )
        assertTrue(tx is StripchatMouflonDecryptor.TransformResult.Rewritten)
        val body = (tx as StripchatMouflonDecryptor.TransformResult.Rewritten).body
        assertFalse(body.contains("#EXT-X-MOUFLON:URI:"))
        assertFalse(body.contains("media.mp4"))
        assertTrue(body.contains("""#EXT-X-PART:DURATION=0.5,URI="$expectedRealUri""""))
        assertTrue(body.lines().any { it.trim() == expectedRealUri })
    }

    @Test
    fun mouflonMasterPlaylistAppendsSchemeParamsAndDropsBlurred() {
        val pkey = "Zokee2OhPh9kugh4"
        val master = """
            #EXTM3U
            #EXT-X-MOUFLON:PSCH:v2:$pkey
            #EXT-X-STREAM-INF:BANDWIDTH=4500000,RESOLUTION=1920x1080,NAME="1080p"
            https://media-hls.doppiocdn.org/b-hls-05/999/999_1080p.m3u8
            #EXT-X-STREAM-INF:BANDWIDTH=600000,RESOLUTION=640x360,NAME="360p_blurred"
            https://media-hls.doppiocdn.org/b-hls-05/999/999_360p_blurred.m3u8
            #EXT-X-STREAM-INF:BANDWIDTH=2000000,RESOLUTION=1280x720,NAME="720p"
            https://media-hls.doppiocdn.org/b-hls-05/999/999_720p.m3u8?playlistType=standard
        """.trimIndent()
        val tx = StripchatMouflonDecryptor.rewriteMasterPlaylist(
            masterBody = master,
            masterUrl = "https://edge-hls.doppiocdn.org/hls/999/master/999_auto.m3u8",
            callFactory = null
        )
        assertTrue(tx is StripchatMouflonDecryptor.TransformResult.Rewritten)
        val body = (tx as StripchatMouflonDecryptor.TransformResult.Rewritten).body
        assertFalse(body.contains("blurred"))
        assertTrue(body.contains("999_1080p.m3u8?psch=v2&pkey=$pkey"))
        assertTrue(body.contains("999_720p.m3u8?playlistType=standard&psch=v2&pkey=$pkey"))
    }

    @Test
    fun mouflonMissingKeyAndDecoyPlaylistSafety() {
        val unknownPkey = "UnknownPkey999999"
        val decoyOnly = """
            #EXTM3U
            #EXT-X-VERSION:6
            #EXTINF:6.0,
            https://media-hls.doppiocdn.org/b-hls-05/999/media.mp4
            #EXTINF:6.0,
            https://media-hls.doppiocdn.org/b-hls-05/999/media.mp4
        """.trimIndent()
        assertTrue(StripchatMouflonDecryptor.isDecoyOnlyPlaylist(decoyOnly))
        val decoyTx = StripchatMouflonDecryptor.decryptMediaPlaylist(
            mediaBody = decoyOnly,
            requestUrl = "https://media-hls.doppiocdn.org/b-hls-05/999/999.m3u8",
            callFactory = null
        )
        assertTrue(decoyTx is StripchatMouflonDecryptor.TransformResult.KeyMissing)

        val encryptedUnknown = """
            #EXTM3U
            #EXT-X-MOUFLON:PSCH:v2:$unknownPkey
            #EXT-X-MOUFLON:URI:https://media-hls.doppiocdn.org/b-hls-05/999/999_abcd_720p.mp4
            #EXTINF:2.0,
            https://media-hls.doppiocdn.org/b-hls-05/999/media.mp4
        """.trimIndent()
        val unknownTx = StripchatMouflonDecryptor.decryptMediaPlaylist(
            mediaBody = encryptedUnknown,
            requestUrl = "https://media-hls.doppiocdn.org/b-hls-05/999/999.m3u8",
            callFactory = null
        )
        assertTrue(unknownTx is StripchatMouflonDecryptor.TransformResult.KeyMissing)
        assertEquals(unknownPkey, (unknownTx as StripchatMouflonDecryptor.TransformResult.KeyMissing).pkey)
    }

    @Test
    fun mouflonJsExtractionUrlNormalizationAndSnifferFiltering() {
        val sampleJs = """var k=["abc123:secretVal99",'Foo.Bar:Val+2'];"""
        assertEquals("secretVal99", StripchatMouflonDecryptor.extractKeyFromDoppioJs(sampleJs, "abc123"))
        assertEquals("Val+2", StripchatMouflonDecryptor.extractKeyFromDoppioJs(sampleJs, "Foo.Bar"))
        assertNull(StripchatMouflonDecryptor.extractKeyFromDoppioJs(sampleJs, "missing"))

        val rawLlUrl = "https://media-hls.doppiocdn.org/b-hls-05/123/123_720p.m3u8?playlistType=lowLatency&_HLS_msn=10&_HLS_part=2&_HLS_skip=YES&psch=v2&pkey=Zokee2OhPh9kugh4"
        assertEquals(
            "https://media-hls.doppiocdn.org/b-hls-05/123/123_720p.m3u8?playlistType=standard&psch=v2&pkey=Zokee2OhPh9kugh4",
            StripchatMouflonDecryptor.normalizeSniffedUrl(rawLlUrl)
        )

        assertNull(detectSniffedStreamType("https://media-hls.doppiocdn.org/b-hls-05/123/media.mp4"))
        assertNull(detectSniffedStreamType("https://media-hls.doppiocdn.org/b-hls-05/123/123_init_720p.mp4"))
        assertNull(detectSniffedStreamType("https://media-hls.doppiocdn.org/b-hls-05/123/123_seg1.mp4"))
        assertEquals("hls", detectSniffedStreamType("https://edge-hls.doppiocdn.org/hls/123/master/123_auto.m3u8"))
        assertEquals("mp4", detectSniffedStreamType("https://cdn.example.com/videos/movie_1080p.mp4"))
    }

    @Test
    fun pimpBunnyNativeOverridesWebViewHintAndDetectsBunnyShield() {
        val repo = VodRepository()
        val pbWithWebViewHint = VodApiSource(
            id = "pb_src",
            name = "Pimpbunny",
            baseUrl = "https://pimpbunny.com",
            protocolHint = "webview"
        )
        assertFalse(repo.isWebSpaSource(pbWithWebViewHint))
        assertTrue(repo.isPimpBunnySource(pbWithWebViewHint))
        assertEquals(CustomVodProtocol.PIMPBUNNY_ASTRO, repo.resolveCachedOrInferredProtocol("https://pimpbunny.com"))

        // Bunny Shield detection
        assertTrue(VodPimpBunnyAdapter.isBunnyShieldChallenge(403, "true", ""))
        assertTrue(
            VodPimpBunnyAdapter.isBunnyShieldChallenge(
                403,
                "",
                "<html><head><title>Establishing a secure connection ...</title><script src=\"/.bunny-shield/assets/shield-challenge.js\"></script></head></html>"
            )
        )
        assertFalse(VodPimpBunnyAdapter.isBunnyShieldChallenge(200, "", "<html><body>Normal page</body></html>"))
        assertFalse(VodPimpBunnyAdapter.isBunnyShieldChallenge(403, "", "<html><body>Forbidden</body></html>"))

        // Fallback tags & male-models/onlyfans-creators parsing
        assertTrue(VodPimpBunnyAdapter.FALLBACK_POPULAR_TAGS.size >= 20)
        val mixedModelsHtml = """
            <a href="/male-models/johnny-sins/"><img src="https://pimpbunny.com/contents/m1.jpg" alt="Johnny Sins" /></a>
            <a href="/onlyfans-creators/alice-star/"><img src="https://pimpbunny.com/contents/m2.jpg" alt="Alice Star" /></a>
        """.trimIndent()
        val parsedModels = VodPimpBunnyAdapter.parseModelsListHtml(mixedModelsHtml, "https://pimpbunny.com")
        assertEquals(2, parsedModels.size)
        assertEquals("pb:johnny-sins", parsedModels[0].key)
        assertEquals("pb:alice-star", parsedModels[1].key)
    }

    @Test
    fun pimpBunnyModelCategoriesParsesStandardJsonAndAstroDevalue() {
        val standardJson = """
            {
              "items": [
                {
                  "id": "location",
                  "name": "LOCATION",
                  "total": 1261,
                  "categories": [
                    {"slug": "vietnamese", "name": "Vietnamese"},
                    {"slug": "japanese", "name": "Japanese"}
                  ]
                },
                {
                  "id": "appearance",
                  "name": "APPEARANCE",
                  "total": 49,
                  "categories": [
                    {"slug": "petite", "name": "Petite"}
                  ]
                },
                {
                  "id": "other",
                  "name": "OTHER",
                  "total": 60,
                  "categories": [
                    {"slug": "cosplay", "name": "Cosplay"}
                  ]
                }
              ]
            }
        """.trimIndent()
        val parsedStd = VodPimpBunnyAdapter.parseModelCategoryGroupsResponse(standardJson)
        assertEquals(3, parsedStd.size)
        assertEquals("location", parsedStd[0].id)
        assertEquals(1261, parsedStd[0].total)
        assertEquals("vietnamese", parsedStd[0].categories[0].slug)
        assertEquals("appearance", parsedStd[1].id)
        assertEquals(49, parsedStd[1].total)
        assertEquals("other", parsedStd[2].id)
        assertEquals(60, parsedStd[2].total)

        // Astro devalue flat-indexed JSON array
        val devalueJson = """
            [
              {"items":1},
              [2,8],
              {"id":3,"name":4,"total":5,"categories":6},
              "location",
              "LOCATION",
              1261,
              [7],
              {"slug":9,"name":10},
              {"id":11,"name":12,"total":13,"categories":14},
              "vietnamese",
              "Vietnamese",
              "appearance",
              "APPEARANCE",
              49,
              [15],
              {"slug":16,"name":17},
              "blonde",
              "Blonde"
            ]
        """.trimIndent()
        val parsedDevalue = VodPimpBunnyAdapter.parseModelCategoryGroupsResponse(devalueJson)
        assertEquals(2, parsedDevalue.size)
        assertEquals("location", parsedDevalue[0].id)
        assertEquals(1261, parsedDevalue[0].total)
        assertEquals("Vietnamese", parsedDevalue[0].categories[0].name)
        assertEquals("appearance", parsedDevalue[1].id)
        assertEquals(49, parsedDevalue[1].total)
        assertEquals("blonde", parsedDevalue[1].categories[0].slug)
    }

    @Test
    fun pimpBunnyBuildModelsUrlSupportsSingleMultiCategoriesSortAndPagination() {
        val origin = "https://pimpbunny.com"
        assertEquals(
            "$origin/onlyfans-creators/?sort_by=video_viewed_count",
            VodPimpBunnyAdapter.buildModelsUrl(
                origin,
                VodPimpBunnyModelType.ALL,
                page = 1,
                categorySlugs = emptyList(),
                modelSort = VodPimpBunnyModelSort.MOST_VIEWED
            )
        )
        assertEquals(
            "$origin/onlyfans-creators/3/?sort_by=video_viewed_count",
            VodPimpBunnyAdapter.buildModelsUrl(
                origin,
                VodPimpBunnyModelType.ALL,
                page = 3,
                categorySlugs = emptyList(),
                modelSort = VodPimpBunnyModelSort.MOST_VIEWED
            )
        )
        assertEquals(
            "$origin/onlyfans-creators/category/vietnamese/?sort_by=video_viewed_count",
            VodPimpBunnyAdapter.buildModelsUrl(
                origin,
                VodPimpBunnyModelType.VERIFIED,
                page = 1,
                categorySlugs = listOf("vietnamese"),
                modelSort = VodPimpBunnyModelSort.MOST_VIEWED
            )
        )
        assertEquals(
            "$origin/onlyfans-creators/category/vietnamese/2/?sort_by=video_viewed_count",
            VodPimpBunnyAdapter.buildModelsUrl(
                origin,
                VodPimpBunnyModelType.VERIFIED,
                page = 2,
                categorySlugs = listOf("vietnamese"),
                modelSort = VodPimpBunnyModelSort.MOST_VIEWED
            )
        )
        assertEquals(
            "$origin/onlyfans-creators/4/?categories=vietnamese,petite,cosplay&sort_by=video_viewed_count",
            VodPimpBunnyAdapter.buildModelsUrl(
                origin,
                VodPimpBunnyModelType.VERIFIED,
                page = 4,
                categorySlugs = listOf("vietnamese", "petite", "cosplay"),
                modelSort = VodPimpBunnyModelSort.MOST_VIEWED
            )
        )
        // Caps at 5 categories max (matching website contract)
        assertEquals(
            "$origin/onlyfans-creators/?categories=c1,c2,c3,c4,c5",
            VodPimpBunnyAdapter.buildModelsUrl(
                origin,
                VodPimpBunnyModelType.ALL,
                page = 1,
                categorySlugs = listOf("c1", "c2", "c3", "c4", "c5", "c6", "c7"),
                modelSort = VodPimpBunnyModelSort.DEFAULT
            )
        )
    }

    @Test
    fun pimpBunnyModelsAndVideosPaginationExtraction() {
        val videosHtml = """
            <a href="/videos/12/">12</a>
            <a href="/videos/sample/?page=9">9</a>
        """.trimIndent()
        assertEquals(12, VodPimpBunnyAdapter.extractMaxPage(videosHtml, currentPage = 1, itemCount = 10))

        val modelsHtml = """
            <a href="/onlyfans-creators/alice-star/"><img src="https://pimpbunny.com/a.jpg" alt="Alice Star" /></a>
            <a href="/onlyfans-creators/7/?sort_by=video_viewed_count">7</a>
        """.trimIndent()
        val mp = VodPimpBunnyAdapter.parseModelsPageHtml(modelsHtml, "https://pimpbunny.com", page = 2)
        assertEquals(1, mp.models.size)
        assertEquals(2, mp.page)
        assertEquals(7, mp.pageCount)

        val maleHtml = """
            <a href="/male-models/johnny/"><img src="https://pimpbunny.com/j.jpg" alt="Johnny" /></a>
            <a href="/male-models/5/">5</a>
        """.trimIndent()
        val malePage = VodPimpBunnyAdapter.parseModelsPageHtml(maleHtml, "https://pimpbunny.com", page = 1)
        assertEquals(5, malePage.pageCount)
    }
}
