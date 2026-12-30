package com.quangln.tv.core.vod

import com.quangln.tv.core.data.UserProfile
import com.quangln.tv.core.network.CloudSyncMergeUtils
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VodTasteAndFilterTest {

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private fun sampleItem(
        id: String,
        title: String,
        category: String = "",
        area: String = "",
        year: String = "2025",
        remarks: String = "FHD Vietsub",
        poster: String = "https://img.example/$id.jpg",
        episodes: List<VodEpisode> = listOf(VodEpisode("Full", "https://cdn.example/$id.m3u8", "hls")),
        actors: List<String> = emptyList(),
        tags: List<String> = emptyList()
    ) = VodItem(
        id = id,
        sourceMode = VodSourceMode.CUSTOM_MACCMS,
        title = title,
        posterUrl = poster,
        year = year,
        area = area,
        categoryName = category,
        remarks = remarks,
        episodes = episodes,
        actors = actors,
        tags = tags
    )

    @Test
    fun tasteScoringRanksMatchingGenreAndCountryAboveUnrelated() {
        val favorites = listOf(
            VodFavorite(
                key = "f1",
                itemId = "fav1",
                title = "Mật vụ",
                categoryName = "Hình sự, Hành động",
                area = "Hàn Quốc",
                addedAtMs = 1_000L
            )
        )
        val matching = sampleItem("m1", "Điệp viên Seoul", category = "Hình sự", area = "Hàn Quốc", remarks = "4K Vietsub")
        val unrelated = sampleItem("u1", "Vườn hoa mùa xuân", category = "Tình cảm", area = "Pháp", year = "2018", remarks = "HD")

        val ranked = VodTasteEngine.recommendForProfile(
            catalog = listOf(unrelated, matching),
            favorites = favorites,
            watchHistory = emptyList(),
            limit = 5
        )

        assertEquals("m1", ranked.first().item.id)
        assertTrue(ranked.first().scorePercent in 68..99)
        assertTrue(ranked.first().reason.contains("Hợp gu"))
        assertTrue(ranked.first().reason.contains("%"))
    }

    @Test
    fun watchedPenaltyDemotesCompletedItem() {
        val favorites = listOf(
            VodFavorite(key = "f1", itemId = "fav1", title = "A", categoryName = "Hành động", area = "Mỹ")
        )
        val watchedItem = sampleItem("w1", "Phim đã xem", category = "Hành động", area = "Mỹ", remarks = "4K Vietsub")
        val freshItem = sampleItem("n1", "Phim chưa xem", category = "Hành động", area = "Mỹ", remarks = "FHD Vietsub")
        val history = listOf(
            VodWatchProgress(
                key = VodWatchProgressRules.progressKey(watchedItem),
                itemId = "w1",
                title = "Phim đã xem",
                categoryName = "Hành động",
                positionMs = 92_000L,
                durationMs = 100_000L,
                updatedAtMs = 5_000L
            )
        )

        val ranked = VodTasteEngine.recommendForProfile(listOf(watchedItem, freshItem), favorites, history, limit = 5)
        assertEquals("n1", ranked.first().item.id)
        assertEquals("Đã xem", ranked.last().reason)
    }

    @Test
    fun coldStartReturnsRankedPicksWithCleanLabels() {
        val oldSd = sampleItem("old", "Phim cũ", year = "2012", remarks = "CAM", poster = "")
        val new4k = sampleItem("new", "Bom tấn 2026", year = "2026", remarks = "4K Vietsub")

        val ranked = VodTasteEngine.recommendForProfile(
            catalog = listOf(oldSd, new4k),
            favorites = emptyList(),
            watchHistory = emptyList(),
            limit = 2
        )
        assertEquals(2, ranked.size)
        assertEquals("new", ranked.first().item.id)
        assertTrue(ranked.first().reason.contains("4K"))
    }

    @Test
    fun decisionMatrixRespectsThreeAxes() {
        val shortCalm = sampleItem("s1", "Clip thư giãn", category = "Tài liệu", remarks = "18:45 4K Vietsub")
        val movieIntense = sampleItem("m1", "Hành động nghẹt thở", category = "Hành động, Hình sự", remarks = "112 phút 4K Vietsub")
        val seriesCalm = sampleItem(
            "e1",
            "Gia đình ấm áp",
            category = "Tình cảm, Gia đình",
            remarks = "Tập 12/16 Vietsub",
            episodes = listOf(
                VodEpisode("Tập 1", "https://cdn.example/1.m3u8", "hls"),
                VodEpisode("Tập 2", "https://cdn.example/2.m3u8", "hls")
            )
        )

        val topMovie = VodTasteEngine.rankDecisionMatrix(
            catalog = listOf(shortCalm, seriesCalm, movieIntense),
            watchHistory = emptyList(),
            timeBucket = VodDecisionTimeBucket.MOVIE,
            pace = VodDecisionPace.INTENSE,
            pref = VodDecisionPref.ONLY_4K,
            limit = 3
        )
        assertEquals("m1", topMovie.first().item.id)

        val topSeries = VodTasteEngine.rankDecisionMatrix(
            catalog = listOf(shortCalm, movieIntense, seriesCalm),
            watchHistory = emptyList(),
            timeBucket = VodDecisionTimeBucket.SERIES,
            pace = VodDecisionPace.CALM,
            pref = VodDecisionPref.VIETSUB,
            limit = 3
        )
        assertEquals("e1", topSeries.first().item.id)

        val topShort = VodTasteEngine.rankDecisionMatrix(
            catalog = listOf(movieIntense, seriesCalm, shortCalm),
            watchHistory = emptyList(),
            timeBucket = VodDecisionTimeBucket.SHORT,
            pace = VodDecisionPace.CALM,
            pref = VodDecisionPref.ONLY_4K,
            limit = 3
        )
        assertEquals("s1", topShort.first().item.id)
    }

    @Test
    fun capabilityFilterFiltersAllFourFlagsAccurately() {
        val allInOne = sampleItem("a1", "Full 4K Sub", remarks = "4K Vietsub", episodes = listOf(VodEpisode("Full", "https://x/a1.m3u8", "hls")))
        val embedOnly = sampleItem("e1", "Web Only", remarks = "4K Vietsub", episodes = listOf(VodEpisode("Web", "https://x/e1", "embed")))
        val noSub = sampleItem("n1", "Raw 4K", remarks = "4K Raw", episodes = listOf(VodEpisode("Full", "https://x/n1.m3u8", "hls")))
        val fhdOnly = sampleItem("f1", "FHD Sub", remarks = "1080p Vietsub", episodes = listOf(VodEpisode("Full", "https://x/f1.m3u8", "hls")))
        val history = listOf(
            VodWatchProgress(
                key = VodWatchProgressRules.progressKey(allInOne),
                itemId = "a1",
                title = allInOne.title,
                positionMs = 95_000L,
                durationMs = 100_000L
            )
        )
        val pool = listOf(allInOne, embedOnly, noSub, fhdOnly)

        assertEquals(listOf("a1", "e1", "n1"), VodTasteEngine.applyCapabilityFilter(pool, VodCapabilityFilter(only4k = true)).map { it.id })
        assertEquals(listOf("a1", "n1", "f1"), VodTasteEngine.applyCapabilityFilter(pool, VodCapabilityFilter(exoOnly = true)).map { it.id })
        assertEquals(listOf("a1", "e1", "f1"), VodTasteEngine.applyCapabilityFilter(pool, VodCapabilityFilter(vietsubOnly = true)).map { it.id })
        assertEquals(listOf("a1"), VodTasteEngine.applyCapabilityFilter(pool, VodCapabilityFilter(only4k = true, exoOnly = true, vietsubOnly = true)).map { it.id })
        assertTrue(
            VodTasteEngine.applyCapabilityFilter(
                pool,
                VodCapabilityFilter(only4k = true, exoOnly = true, vietsubOnly = true, hideWatched = true),
                history
            ).isEmpty()
        )
    }

    @Test
    fun bentoCollectionsAndPortraitEntitiesDerivedFromCatalog() {
        val cats = listOf(
            VodCategory("all", "Tất cả"),
            VodCategory("action", "Hành động"),
            VodCategory("drama", "Tâm lý"),
            VodCategory("anime", "Anime")
        )
        val items = listOf(
            sampleItem("i1", "Phim 1", category = "Hành động", actors = listOf("Lee Min Ho"), tags = listOf("4K", "Spy")),
            sampleItem("i2", "Phim 2", category = "Hành động", actors = listOf("Song Kang")),
            sampleItem("i3", "Phim 3", category = "Tâm lý")
        )
        val bento = VodTasteEngine.buildBentoCollections(cats, items, limit = 5)
        assertEquals(3, bento.size)
        assertEquals("action", bento.first().categoryId)
        assertEquals(2, bento.first().itemCount)

        val entities = VodTasteEngine.extractPortraitEntities(items, emptyList(), limit = 8)
        assertTrue(entities.any { it.name == "Lee Min Ho" && it.kind == "actor" })
        assertTrue(entities.any { it.name == "Song Kang" && it.kind == "actor" })
    }

    @Test
    fun pinnedShelfAndLegacyUserProfileJsonRoundtrip() {
        val shelf = VodPinnedFilterShelf(
            id = "shelf_1",
            label = "Hàn Quốc • 2025 • 4K",
            sourceId = "src1",
            sourceName = "KKPhim",
            categoryId = "hanh-dong",
            categoryLabel = "Hành động",
            countrySlug = "han-quoc",
            countryLabel = "Hàn Quốc",
            year = "2025",
            only4k = true,
            vietsubOnly = true,
            createdAtMs = 123_456L
        )
        val profile = UserProfile(id = "p1", name = "Bố", vodPinnedShelves = listOf(shelf))
        val encoded = json.encodeToString(UserProfile.serializer(), profile)
        val decoded = json.decodeFromString(UserProfile.serializer(), encoded)
        assertEquals(1, decoded.vodPinnedShelves.size)
        assertEquals("shelf_1", decoded.vodPinnedShelves.first().id)
        assertTrue(decoded.vodPinnedShelves.first().toCapabilityFilter().only4k)
        assertFalse(decoded.vodPinnedShelves.first().toCapabilityFilter().exoOnly)

        val legacyJson = """{"id":"p_old","name":"Cũ","isKids":false}"""
        val legacyProfile = json.decodeFromString(UserProfile.serializer(), legacyJson)
        assertTrue(legacyProfile.vodPinnedShelves.isEmpty())
    }

    @Test
    fun cloudSyncMergeProfilesPreservesPinnedShelvesFromBothDevices() {
        val localShelf = VodPinnedFilterShelf(id = "local_1", label = "Kệ máy điện thoại", createdAtMs = 2000L)
        val remoteShelf = VodPinnedFilterShelf(id = "remote_1", label = "Kệ Android TV", createdAtMs = 3000L)
        val local = listOf(UserProfile(id = "p1", name = "Gia đình", vodPinnedShelves = listOf(localShelf), updatedAtMs = 100L))
        val remote = listOf(UserProfile(id = "p1", name = "Gia đình", vodPinnedShelves = listOf(remoteShelf), updatedAtMs = 150L))

        val (merged, _) = CloudSyncMergeUtils.mergeProfiles(local, emptySet(), remote, emptySet())
        val shelves = merged.first().vodPinnedShelves
        assertEquals(listOf("remote_1", "local_1"), shelves.map { it.id })
    }

    @Test
    fun visibleWatchHistoryForSourceIsolatesStrictlyBySourceId() {
        val history = listOf(
            VodWatchProgress(
                key = "src_a:1",
                itemId = "1",
                sourceId = "src_a",
                sourceName = "Caiji",
                sourceBaseUrl = "https://caiji.example/api",
                title = "Phim nguồn A",
                positionMs = 120_000L,
                durationMs = 1_200_000L,
                updatedAtMs = 3000L
            ),
            VodWatchProgress(
                key = "src_b:2",
                itemId = "2",
                sourceId = "src_b",
                sourceName = "Nguon Khac",
                sourceBaseUrl = "https://other.example/api",
                title = "Phim nguồn B",
                positionMs = 90_000L,
                durationMs = 900_000L,
                updatedAtMs = 4000L
            )
        )

        val forA = VodWatchProgressRules.visibleWatchHistoryForSource(
            list = history,
            allowAdultContent = true,
            activeSourceId = "src_a",
            activeSourceBaseUrl = "https://caiji.example/api",
            activeSourceName = "Caiji"
        )
        assertEquals(listOf("1"), forA.map { it.itemId })

        val forB = VodWatchProgressRules.visibleWatchHistoryForSource(
            list = history,
            allowAdultContent = true,
            activeSourceId = "src_b",
            activeSourceBaseUrl = "https://other.example/api",
            activeSourceName = "Nguon Khac"
        )
        assertEquals(listOf("2"), forB.map { it.itemId })

        val forC = VodWatchProgressRules.visibleWatchHistoryForSource(
            list = history,
            allowAdultContent = true,
            activeSourceId = "src_c",
            activeSourceBaseUrl = "https://third.example/api",
            activeSourceName = "Nguon C"
        )
        assertTrue(forC.isEmpty())
    }

    @Test
    fun visibleWatchHistoryForSourceLegacyFallbackAndBlankActiveSource() {
        val legacyByHost = VodWatchProgress(
            key = "legacy_host:1",
            itemId = "1",
            sourceId = "",
            sourceName = "Tên cũ",
            sourceBaseUrl = "https://www.caiji.example/provide/vod/",
            title = "Phim legacy host",
            positionMs = 60_000L,
            durationMs = 600_000L,
            updatedAtMs = 2000L
        )
        val legacyByName = VodWatchProgress(
            key = "legacy_name:2",
            itemId = "2",
            sourceId = "",
            sourceName = "Caiji",
            sourceBaseUrl = "",
            title = "Phim legacy name",
            positionMs = 60_000L,
            durationMs = 600_000L,
            updatedAtMs = 1500L
        )
        val mismatchedHost = VodWatchProgress(
            key = "legacy_other:3",
            itemId = "3",
            sourceId = "",
            sourceName = "Caiji",
            sourceBaseUrl = "https://completely-different.example/api",
            title = "Phim khác host",
            positionMs = 60_000L,
            durationMs = 600_000L,
            updatedAtMs = 2500L
        )
        val all = listOf(legacyByHost, legacyByName, mismatchedHost)

        val matched = VodWatchProgressRules.visibleWatchHistoryForSource(
            list = all,
            allowAdultContent = true,
            activeSourceId = "src_caiji",
            activeSourceBaseUrl = "https://caiji.example/list",
            activeSourceName = "Caiji"
        )
        assertEquals(listOf("1", "2"), matched.map { it.itemId })

        val blankActive = VodWatchProgressRules.visibleWatchHistoryForSource(
            list = all,
            allowAdultContent = true,
            activeSourceId = "",
            activeSourceBaseUrl = "",
            activeSourceName = ""
        )
        assertTrue(blankActive.isEmpty())
    }

    @Test
    fun extractPortraitEntitiesWithoutFollowedModelsUsesOnlyCurrentSourceItems() {
        val plainItems = listOf(
            sampleItem("p1", "Phim không tag không diễn viên", category = "Phim lẻ")
        )
        assertTrue(VodTasteEngine.extractPortraitEntities(plainItems, emptyList(), limit = 12).isEmpty())

        val sourceItems = listOf(
            sampleItem("s1", "Phim nguồn hiện tại", actors = listOf("Châu Tinh Trì"), tags = listOf("Hài"))
        )
        val entities = VodTasteEngine.extractPortraitEntities(sourceItems, emptyList(), limit = 12)
        assertTrue(entities.any { it.name == "Châu Tinh Trì" && it.kind == "actor" })
        assertTrue(entities.any { it.name == "Hài" && it.kind == "tag" })
        assertFalse(entities.any { it.kind == "model" })
    }
}
