package com.quangln.tv.core.vod

import com.quangln.tv.core.data.Channel
import com.quangln.tv.core.data.StreamSource
import kotlinx.serialization.Serializable

enum class VodSourceMode(val id: String, val label: String) {
    CUSTOM_MACCMS("custom", "API phim (MacCMS / REST)");

    companion object {
        fun fromId(id: String): VodSourceMode = CUSTOM_MACCMS
    }
}

enum class CustomVodProtocol {
    MACCMS,
    KKPHIM_REST,
    NGUONC_REST,
    STREMIO_ADDON,
    WP_REST,
    WEB_SPA,
    LIVECAMRIPS_HTML,
    VIDEO_LIBRARY_REST,
    PORNHUB_HTML,
    STRIPCHAT_LIVE,
    PIMPBUNNY_ASTRO
}

enum class VodSourceGroup(
    val id: String,
    val label: String,
    val shortLabel: String,
    val isAdult: Boolean = false
) {
    VIETSUB("vietsub", "Phim Vietsub", "Vietsub"),
    ANIME("anime", "Anime & Hoạt hình", "Anime"),
    TVSHOW("tvshow", "TV Show & Tài liệu", "TV Show"),
    ADDON("addon", "Stremio Addon", "Addon"),
    CUSTOM("custom", "MacCMS / Tổng hợp", "MacCMS"),
    ADULT18("adult18", "Nội dung 18+", "18+", isAdult = true);

    companion object {
        fun inferForUrl(url: String): VodSourceGroup {
            val lower = url.trim().lowercase()
            return when {
                VodAdultContentFilter.isAdultUrl(lower) -> ADULT18
                "manifest.json" in lower || "stremio" in lower -> ADDON
                "phimapi.com" in lower || "nguonc" in lower || "ophim" in lower -> VIETSUB
                "anime" in lower || "hoathinh" in lower || "hoat-hinh" in lower -> ANIME
                "tvshow" in lower || "tv-show" in lower -> TVSHOW
                else -> CUSTOM
            }
        }

        fun fromId(id: String, fallbackUrl: String = ""): VodSourceGroup {
            val clean = id.trim()
            if (clean.isNotEmpty()) {
                entries.firstOrNull { it.id.equals(clean, ignoreCase = true) }?.let { return it }
            }
            return inferForUrl(fallbackUrl)
        }

        fun visibleGroups(isKids: Boolean): List<VodSourceGroup> =
            if (isKids) entries.filterNot { it.isAdult } else entries.toList()

        fun nextGroup(current: VodSourceGroup, isKids: Boolean): VodSourceGroup {
            val visible = visibleGroups(isKids)
            val idx = visible.indexOf(current)
            return if (idx < 0 || visible.isEmpty()) VIETSUB else visible[(idx + 1) % visible.size]
        }
    }
}

@Serializable
data class VodApiSource(
    val id: String,
    val name: String,
    val baseUrl: String,
    val modeId: String = VodSourceMode.CUSTOM_MACCMS.id,
    val enabled: Boolean = true,
    val groupId: String = "",
    val repoUrl: String = "",
    val protocolHint: String = "",
    val manualAdultOverride: Boolean? = null
) {
    val resolvedMode: VodSourceMode
        get() = VodSourceMode.CUSTOM_MACCMS

    val resolvedGroup: VodSourceGroup
        get() = VodSourceGroup.fromId(groupId, baseUrl)
}

@Serializable
data class VodRepoSubscription(
    val id: String,
    val name: String,
    val repoUrl: String,
    val sourceCount: Int = 0,
    val lastSyncedAtMs: Long = 0L
)

data class VodRepoSourceEntry(
    val name: String,
    val baseUrl: String,
    val groupId: String,
    val protocolLabel: String,
    val tags: List<String> = emptyList()
)

data class VodRepoPreview(
    val repoName: String,
    val repoUrl: String,
    val entries: List<VodRepoSourceEntry>
)

const val DEFAULT_SAMPLE_VOD_REPO_URL = "https://jackteacher.github.io/quangln-tv/vod_repo_sample.json"

enum class VodHealthStatus {
    UNKNOWN,
    CHECKING,
    ALIVE,
    SLOW,
    ERROR
}

data class VodSourceHealth(
    val sourceId: String,
    val status: VodHealthStatus = VodHealthStatus.UNKNOWN,
    val pingMs: Int = -1,
    val protocolLabel: String = "",
    val totalItems: Int = 0,
    val categoryCount: Int = 0,
    val errorMessage: String? = null,
    val checkedAtMs: Long = 0L,
    val isAdultSampled: Boolean = false
)

data class VodUrlProbeResult(
    val url: String,
    val ok: Boolean,
    val protocolLabel: String,
    val suggestedName: String,
    val pingMs: Int = -1,
    val totalItems: Int = 0,
    val categoryCount: Int = 0,
    val errorMessage: String? = null,
    val suggestedGroupId: String = VodSourceGroup.CUSTOM.id,
    val isRepoUrl: Boolean = false,
    val isAdultDetected: Boolean = false
)

data class VodPresetSource(
    val name: String,
    val baseUrl: String,
    val protocolLabel: String,
    val tags: List<String>,
    val groupId: String = VodSourceGroup.VIETSUB.id
)

val VOD_PRESET_SOURCES: List<VodPresetSource> = listOf(
    VodPresetSource("KKPhim", "https://phimapi.com", "KKPhim", listOf("Vietsub", "Thuyết minh", "FHD"), VodSourceGroup.VIETSUB.id),
    VodPresetSource("Nguồn C (NguonC)", "https://phim.nguonc.com/api", "NguonC", listOf("Vietsub", "4K", "Phim bộ"), VodSourceGroup.VIETSUB.id),
    VodPresetSource("OPhim", "https://ophim1.com", "OPhim", listOf("Vietsub", "FHD", "Đa server"), VodSourceGroup.VIETSUB.id)
)

data class VodDetailAlternative(
    val source: VodApiSource,
    val item: VodItem,
    val pingMs: Int = -1
)

const val VOD_SCANNED_QUAY_LEN_CATEGORY_ID = "scan:quay-len"
const val VOD_LCR_MODELS_CATEGORY_ID = "lcr:models"
const val VOD_LCR_TAG_PREFIX = "lcr:tag:"
const val VOD_LCR_MODEL_PREFIX = "lcr:model:"
const val VOD_LCR_WEBSITE_PREFIX = "lcr:website:"
val DEFAULT_LCR_WEBSITES: List<String> = listOf(
    "BongaCams",
    "Cam4",
    "Camsoda",
    "Chaturbate",
    "Stripchat"
)

@Serializable
data class VodFollowedModel(
    val key: String,
    val modelId: String,
    val slug: String,
    val displayName: String,
    val site: String = "",
    val category: String = "",
    val sourceId: String = "",
    val sourceBaseUrl: String = "",
    val avatarUrl: String = "",
    val followedLocal: Boolean = true,
    val followedWeb: Boolean = false,
    val followedAtMs: Long = 0L
) {
    val isActiveFollow: Boolean
        get() = followedLocal || followedWeb
}

fun List<VodFollowedModel>.visibleVodFollowedModels(allowAdultContent: Boolean): List<VodFollowedModel> =
    if (!allowAdultContent) {
        emptyList()
    } else {
        filter { it.isActiveFollow }.sortedByDescending { it.followedAtMs }
    }

fun List<VodFollowedModel>.filterForStripchatSource(sourceId: String): List<VodFollowedModel> =
    filter {
        it.key.startsWith("sc:") ||
            (sourceId.isNotBlank() && it.sourceId == sourceId && !it.key.startsWith("pb:")) ||
            VodStripchatAdapter.isStripchatUrl(it.sourceBaseUrl)
    }

fun List<VodFollowedModel>.filterForPimpBunnySource(sourceId: String): List<VodFollowedModel> =
    filter {
        it.key.startsWith("pb:") ||
            (sourceId.isNotBlank() && it.sourceId == sourceId) ||
            VodPimpBunnyAdapter.isPimpBunnyUrl(it.sourceBaseUrl)
    }

fun List<VodFollowedModel>.filterForLiveCamRipsSource(): List<VodFollowedModel> =
    filterNot {
        it.key.startsWith("sc:") ||
            it.key.startsWith("pb:") ||
            VodStripchatAdapter.isStripchatUrl(it.sourceBaseUrl) ||
            VodPimpBunnyAdapter.isPimpBunnyUrl(it.sourceBaseUrl)
    }

fun VodItem.toFollowedModel(
    followedLocal: Boolean = true,
    followedWeb: Boolean = false,
    nowMs: Long = System.currentTimeMillis()
): VodFollowedModel? {
    val cleanSlug = modelSlug.trim()
    val cleanId = modelId.trim()
    if (cleanSlug.isBlank() && cleanId.isBlank()) return null
    val isPimpBunny = id.startsWith(VodPimpBunnyAdapter.ITEM_ID_PREFIX) ||
        VodPimpBunnyAdapter.isPimpBunnyUrl(sourceBaseUrl) ||
        VodPimpBunnyAdapter.isPimpBunnyUrl(referer)
    val isStripchat = !isPimpBunny && (
        id.startsWith(VodStripchatAdapter.ITEM_ID_PREFIX) ||
            VodStripchatAdapter.isStripchatUrl(sourceBaseUrl) ||
            VodStripchatAdapter.isStripchatUrl(referer)
        )
    val resolvedKey = when {
        isPimpBunny -> "pb:${cleanSlug.ifBlank { cleanId }.lowercase()}"
        isStripchat -> "sc:${cleanSlug.ifBlank { cleanId }.lowercase()}"
        cleanId.isNotBlank() -> "lcr:$cleanId"
        else -> "slug:${cleanSlug.lowercase()}"
    }
    return VodFollowedModel(
        key = resolvedKey,
        modelId = cleanId,
        slug = cleanSlug.ifBlank { cleanId },
        displayName = cleanSlug.ifBlank { cleanId },
        site = when {
            isPimpBunny -> "PimpBunny"
            isStripchat -> siteName.ifBlank { "Stripchat" }
            else -> siteName.ifBlank { area }
        },
        category = categoryName,
        sourceId = sourceId,
        sourceBaseUrl = sourceBaseUrl,
        avatarUrl = posterUrl,
        followedLocal = followedLocal,
        followedWeb = followedWeb,
        followedAtMs = nowMs
    )
}

data class VodCategory(
    val id: String,
    val name: String,
    val queryFilter: String = "",
    val kidsSafe: Boolean = false
)

data class VodCountryFilter(
    val slug: String,
    val label: String,
    val shortLabel: String = label,
    val aliases: List<String> = emptyList()
)

val DEFAULT_VOD_COUNTRIES: List<VodCountryFilter> = listOf(
    VodCountryFilter("all", "Tất cả", "Tất cả"),
    VodCountryFilter(
        slug = "han-quoc",
        label = "Hàn Quốc",
        shortLabel = "Hàn Quốc",
        aliases = listOf("han quoc", "hàn quốc", "korea", "south korea", "kr", "韩国")
    ),
    VodCountryFilter(
        slug = "trung-quoc",
        label = "Trung Quốc",
        shortLabel = "Trung Quốc",
        aliases = listOf("trung quoc", "trung quốc", "china", "cn", "mainland", "中国", "大陆")
    ),
    VodCountryFilter(
        slug = "au-my",
        label = "Âu Mỹ",
        shortLabel = "Âu Mỹ",
        aliases = listOf("au my", "âu mỹ", "mỹ", "my", "hoa ky", "hoa kỳ", "usa", "us", "united states", "america", "anh", "uk", "canada", "úc", "uc", "pháp", "phap", "đức", "duc", "europe", "western", "欧美", "美国")
    ),
    VodCountryFilter(
        slug = "nhat-ban",
        label = "Nhật Bản",
        shortLabel = "Nhật Bản",
        aliases = listOf("nhat ban", "nhật bản", "japan", "jp", "anime", "日本")
    ),
    VodCountryFilter(
        slug = "viet-nam",
        label = "Việt Nam",
        shortLabel = "Việt Nam",
        aliases = listOf("viet nam", "việt nam", "vietnam", "vn", "越南")
    ),
    VodCountryFilter(
        slug = "thai-lan",
        label = "Thái Lan",
        shortLabel = "Thái Lan",
        aliases = listOf("thai lan", "thái lan", "thailand", "th", "泰国")
    ),
    VodCountryFilter(
        slug = "hong-kong",
        label = "Hồng Kông",
        shortLabel = "Hồng Kông",
        aliases = listOf("hong kong", "hồng kông", "hk", "香港")
    ),
    VodCountryFilter(
        slug = "dai-loan",
        label = "Đài Loan",
        shortLabel = "Đài Loan",
        aliases = listOf("dai loan", "đài loan", "taiwan", "tw", "台湾")
    ),
    VodCountryFilter(
        slug = "an-do",
        label = "Ấn Độ",
        shortLabel = "Ấn Độ",
        aliases = listOf("an do", "ấn độ", "india", "in", "印度")
    ),
    VodCountryFilter(
        slug = "anh",
        label = "Anh",
        shortLabel = "Anh",
        aliases = listOf("anh", "uk", "united kingdom", "britain", "england", "英国")
    ),
    VodCountryFilter(
        slug = "phap",
        label = "Pháp",
        shortLabel = "Pháp",
        aliases = listOf("phap", "pháp", "france", "fr", "法国")
    )
)

val DEFAULT_VOD_YEARS: List<String> = listOf(
    "all", "2026", "2025", "2024", "2023", "2022", "2021", "2020", "2019", "2018", "2015", "2010"
)

data class VodEpisode(
    val label: String,
    val url: String,
    val streamType: String = "hls",
    val headers: Map<String, String> = emptyMap(),
    val season: Int = 0,
    val episodeNumber: Int = 0,
    val stremioMetaType: String = "",
    val stremioVideoId: String = "",
    val skipDefaultReferer: Boolean = false
) {
    val isEmbed: Boolean
        get() = streamType == "embed"

    val isLazyStremio: Boolean
        get() = url.isBlank() && stremioVideoId.isNotBlank()
}

data class VodEmbedRequest(
    val item: VodItem,
    val episode: VodEpisode
)

data class VodItem(
    val id: String,
    val sourceMode: VodSourceMode,
    val title: String,
    val posterUrl: String,
    val year: String = "",
    val area: String = "",
    val categoryName: String = "",
    val remarks: String = "",
    val description: String = "",
    val episodes: List<VodEpisode> = emptyList(),
    val referer: String = "",
    val sourceId: String = "",
    val sourceName: String = "",
    val sourceBaseUrl: String = "",
    val altSources: List<VodItem> = emptyList(),
    val originalTitle: String = "",
    val modelId: String = "",
    val modelSlug: String = "",
    val siteName: String = "",
    val tags: List<String> = emptyList(),
    val detailRelatedItems: List<VodItem> = emptyList(),
    val previewStoryboardUrl: String = "",
    val actors: List<String> = emptyList(),
    val channelName: String = ""
) {
    val displayMeta: String
        get() = listOf(year, area, categoryName, remarks)
            .filter { it.isNotBlank() }
            .joinToString(" • ")

    fun toPlaybackChannel(episode: VodEpisode, overrideReferer: String? = null): Channel {
        val safeTitle = if (episodes.size > 1) "$title - ${episode.label}" else title
        val explicitReferer = overrideReferer?.takeIf { it.isNotBlank() }
        val effectiveReferer = explicitReferer ?: if (episode.skipDefaultReferer) "" else referer
        val mergedHeaders = LinkedHashMap<String, String>()
        episode.headers.forEach { (k, v) ->
            if (k.isBlank() || v.isBlank()) return@forEach
            if (explicitReferer != null && k.trim().equals("Referer", ignoreCase = true)) return@forEach
            mergedHeaders[k.trim()] = v.trim()
        }
        if (effectiveReferer.isNotBlank() &&
            mergedHeaders.keys.none { it.equals("Referer", ignoreCase = true) }
        ) {
            mergedHeaders["Referer"] = effectiveReferer
        }
        return Channel(
            id = "vod_${id.take(40)}",
            name = safeTitle,
            short = "VOD",
            group = "Kho Phim",
            quality = "HD",
            color = "#22D3EE",
            logo = posterUrl,
            catchup = false,
            streams = listOf(
                StreamSource(
                    type = episode.streamType,
                    label = episode.label,
                    url = episode.url,
                    headers = mergedHeaders
                )
            )
        )
    }
}

data class VodPage(
    val items: List<VodItem>,
    val page: Int,
    val pageCount: Int,
    val total: Int,
    val dynamicCategories: List<VodCategory> = emptyList()
)

data class VodFacetOption(
    val slug: String,
    val name: String,
    val count: Int = 0
)

enum class VodVideoLibrarySort(
    val id: String,
    val orderBy: String,
    val order: String,
    val label: String
) {
    LATEST("latest", "release_date", "desc", "Mới phát hành"),
    MOST_VIEWED("views", "views", "desc", "Xem nhiều"),
    LONGEST("duration", "duration", "desc", "Dài nhất"),
    UPDATED("updated", "updated", "desc", "Mới cập nhật")
}

data class VideoLibraryFilterState(
    val enabled: Boolean = false,
    val only4k: Boolean = false,
    val sort: VodVideoLibrarySort = VodVideoLibrarySort.LATEST,
    val selectedActorSlug: String = "",
    val selectedActorName: String = "",
    val selectedChannelSlug: String = "",
    val selectedChannelName: String = "",
    val selectedNetworkSlug: String = "",
    val selectedNetworkName: String = "",
    val actors: List<VodFacetOption> = emptyList(),
    val channels: List<VodFacetOption> = emptyList(),
    val networks: List<VodFacetOption> = emptyList(),
    val facetLoading: Boolean = false,
    val actorSearchQuery: String = "",
    val actorSearchResults: List<VodFacetOption> = emptyList(),
    val actorSearching: Boolean = false
) {
    val hasActiveExtraFilters: Boolean
        get() = only4k ||
            sort != VodVideoLibrarySort.LATEST ||
            selectedActorSlug.isNotBlank() ||
            selectedChannelSlug.isNotBlank() ||
            selectedNetworkSlug.isNotBlank()

    fun clearSelections(): VideoLibraryFilterState = copy(
        only4k = false,
        sort = VodVideoLibrarySort.LATEST,
        selectedActorSlug = "",
        selectedActorName = "",
        selectedChannelSlug = "",
        selectedChannelName = "",
        selectedNetworkSlug = "",
        selectedNetworkName = ""
    )
}

enum class VodStripchatSort(val id: String, val label: String, val apiSortBy: String) {
    POPULAR("popular", "Phổ biến", "stripRanking"),
    VIEWERS_DESC("viewers", "Đông người xem", "viewersCount"),
    NEW("new", "Mới lên sóng", "new"),
    HD_FIRST("hd", "Ưu tiên HD/4K", "hd")
}

data class VodStripchatTagOption(
    val slug: String,
    val label: String,
    val count: Int = 0
)

data class VodStripchatTagGroup(
    val id: String,
    val title: String,
    val tags: List<VodStripchatTagOption>
)

data class StripchatFilterState(
    val enabled: Boolean = false,
    val primaryTag: String = "girls",
    val selectedTagSlug: String = "",
    val selectedTagLabel: String = "",
    val onlyHd: Boolean = false,
    val onlyPublic: Boolean = false,
    val sort: VodStripchatSort = VodStripchatSort.POPULAR,
    val tagGroups: List<VodStripchatTagGroup> = emptyList(),
    val loadingFilters: Boolean = false,
    val accountUsername: String = ""
) {
    val hasActiveExtraFilters: Boolean
        get() = selectedTagSlug.isNotBlank() || onlyHd || onlyPublic || sort != VodStripchatSort.POPULAR

    fun clearSelections(): StripchatFilterState = copy(
        selectedTagSlug = "",
        selectedTagLabel = "",
        onlyHd = false,
        onlyPublic = false,
        sort = VodStripchatSort.POPULAR
    )
}

enum class VodPimpBunnySort(val id: String, val apiValue: String, val label: String) {
    LATEST("latest", "post_date", "Mới nhất"),
    MOST_VIEWED("views", "video_viewed", "Xem nhiều"),
    TOP_RATED("rating", "rating", "Đánh giá cao")
}

enum class VodPimpBunnyDuration(val id: String, val apiValue: String, val label: String) {
    ANY("any", "", "Mọi thời lượng"),
    UNDER_3("u3", ";3", "< 3 phút"),
    MIN_3_10("3_10", "3;10", "3–10 phút"),
    MIN_10_30("10_30", "10;30", "10–30 phút"),
    OVER_30("30p", "30;", "30+ phút")
}

enum class VodPimpBunnyModelType(val id: String, val path: String, val label: String) {
    VERIFIED("verified", "/models/", "Đã xác minh"),
    ALL("all", "/onlyfans-creators/", "Tất cả Model"),
    COLLAB("collab", "/models/?type=collab", "Mở Collab"),
    MALE("male", "/male-models/", "Model Nam")
}

enum class VodPimpBunnyModelSort(val id: String, val apiValue: String, val label: String) {
    MOST_VIEWED("views", "video_viewed_count", "Xem nhiều"),
    DEFAULT("default", "", "Mặc định"),
    POPULAR("popular", "avg_videos_popularity", "Phổ biến"),
    NEWEST("newest", "added_date", "Mới thêm")
}

data class VodPimpBunnyModelCategoryGroup(
    val id: String,
    val name: String,
    val total: Int,
    val categories: List<VodFacetOption>
)

data class VodPimpBunnyPlaylist(
    val id: String,
    val title: String,
    val url: String,
    val count: Int = 0
)

data class PimpBunnyFilterState(
    val enabled: Boolean = false,
    val sort: VodPimpBunnySort = VodPimpBunnySort.LATEST,
    val duration: VodPimpBunnyDuration = VodPimpBunnyDuration.ANY,
    val selectedModelPath: String = "",
    val selectedModelName: String = "",
    val selectedTagSlug: String = "",
    val selectedTagLabel: String = "",
    val modelType: VodPimpBunnyModelType = VodPimpBunnyModelType.VERIFIED,
    val modelSort: VodPimpBunnyModelSort = VodPimpBunnyModelSort.MOST_VIEWED,
    val modelCategoryGroups: List<VodPimpBunnyModelCategoryGroup> = emptyList(),
    val modelCategoryGroupsLoading: Boolean = false,
    val modelCategoryGroupsLiveLoaded: Boolean = false,
    val selectedModelCategorySlugs: List<String> = emptyList(),
    val selectedModelCategoryLabels: Map<String, String> = emptyMap(),
    val models: List<VodFollowedModel> = emptyList(),
    val modelsPage: Int = 1,
    val modelsPageCount: Int = 1,
    val modelsLoading: Boolean = false,
    val modelSearchQuery: String = "",
    val modelSearchResults: List<VodFollowedModel> = emptyList(),
    val modelSearching: Boolean = false,
    val popularTags: List<VodFacetOption> = emptyList(),
    val accountUsername: String = "",
    val accountUserId: String = "",
    val accountPlaylists: List<VodPimpBunnyPlaylist> = emptyList(),
    val selectedAccountTab: String = "subscriptions"
) {
    val hasActiveExtraFilters: Boolean
        get() = sort != VodPimpBunnySort.LATEST ||
            duration != VodPimpBunnyDuration.ANY ||
            selectedModelPath.isNotBlank() ||
            selectedTagSlug.isNotBlank() ||
            selectedModelCategorySlugs.isNotEmpty()

    fun clearSelections(): PimpBunnyFilterState = copy(
        sort = VodPimpBunnySort.LATEST,
        duration = VodPimpBunnyDuration.ANY,
        selectedModelPath = "",
        selectedModelName = "",
        selectedTagSlug = "",
        selectedTagLabel = "",
        selectedModelCategorySlugs = emptyList(),
        selectedModelCategoryLabels = emptyMap(),
        modelsPage = 1
    )
}
