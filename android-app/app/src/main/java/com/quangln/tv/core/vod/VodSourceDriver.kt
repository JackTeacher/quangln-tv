package com.quangln.tv.core.vod

internal data class VodListFilterContext(
    val videoLibrary: VideoLibraryFilterState = VideoLibraryFilterState(),
    val stripchat: StripchatFilterState = StripchatFilterState(),
    val pimpBunny: PimpBunnyFilterState = PimpBunnyFilterState()
)

/**
 * Unified contract for native VOD source drivers. Adding a new site protocol requires implementing
 * a single driver and registering it in [VodDriverRegistry] rather than editing every `when` branch.
 */
internal interface VodSourceDriver {
    val protocol: CustomVodProtocol
    val protocolLabel: String
    val isAdultByDefault: Boolean
    val supportsServerCountrySync: Boolean
    val searchTargetLang: String

    fun matchesUrl(rawUrl: String): Boolean
    fun fetchCategories(baseUrl: String): List<VodCategory>
    fun fetchCountries(baseUrl: String): List<VodCountryFilter> = DEFAULT_VOD_COUNTRIES
    fun fetchList(
        baseUrl: String,
        page: Int,
        categoryId: String?,
        keyword: String,
        countrySlug: String,
        filters: VodListFilterContext
    ): VodPage
    fun fetchDetail(baseUrl: String, item: VodItem): VodItem
}

internal class VodDriverRegistry(
    liveCamRips: VodLiveCamRipsAdapter,
    videoLibrary: VodVideoLibraryAdapter,
    pornhub: VodPornhubAdapter,
    stripchat: VodStripchatAdapter,
    pimpBunny: VodPimpBunnyAdapter
) {
    val drivers: List<VodSourceDriver> = listOf(
        object : VodSourceDriver {
            override val protocol = CustomVodProtocol.LIVECAMRIPS_HTML
            override val protocolLabel = "HTML Native"
            override val isAdultByDefault = true
            override val supportsServerCountrySync = false
            override val searchTargetLang = "en"
            override fun matchesUrl(rawUrl: String) = VodLiveCamRipsAdapter.isLiveCamRipsUrl(rawUrl)
            override fun fetchCategories(baseUrl: String) = liveCamRips.categories()
            override fun fetchList(
                baseUrl: String,
                page: Int,
                categoryId: String?,
                keyword: String,
                countrySlug: String,
                filters: VodListFilterContext
            ) = liveCamRips.fetchList(baseUrl, page, categoryId, keyword)
            override fun fetchDetail(baseUrl: String, item: VodItem) = liveCamRips.fetchDetail(baseUrl, item)
        },
        object : VodSourceDriver {
            override val protocol = CustomVodProtocol.VIDEO_LIBRARY_REST
            override val protocolLabel = "VideoAPI"
            override val isAdultByDefault = true
            override val supportsServerCountrySync = true
            override val searchTargetLang = "en"
            override fun matchesUrl(rawUrl: String) = VodVideoLibraryAdapter.isVideoLibraryUrl(rawUrl)
            override fun fetchCategories(baseUrl: String) = videoLibrary.fetchCategories(baseUrl)
            override fun fetchCountries(baseUrl: String) = VodVideoLibraryAdapter.VIDEO_LIBRARY_COUNTRIES
            override fun fetchList(
                baseUrl: String,
                page: Int,
                categoryId: String?,
                keyword: String,
                countrySlug: String,
                filters: VodListFilterContext
            ) = videoLibrary.fetchList(baseUrl, page, categoryId, keyword, countrySlug, filters.videoLibrary)
            override fun fetchDetail(baseUrl: String, item: VodItem) = videoLibrary.fetchDetail(baseUrl, item)
        },
        object : VodSourceDriver {
            override val protocol = CustomVodProtocol.PORNHUB_HTML
            override val protocolLabel = "Direct HLS"
            override val isAdultByDefault = true
            override val supportsServerCountrySync = false
            override val searchTargetLang = "en"
            override fun matchesUrl(rawUrl: String) = VodPornhubAdapter.isPornhubUrl(rawUrl)
            override fun fetchCategories(baseUrl: String) = pornhub.fetchCategories(baseUrl)
            override fun fetchList(
                baseUrl: String,
                page: Int,
                categoryId: String?,
                keyword: String,
                countrySlug: String,
                filters: VodListFilterContext
            ) = pornhub.fetchList(baseUrl, page, categoryId, keyword)
            override fun fetchDetail(baseUrl: String, item: VodItem) = pornhub.fetchDetail(baseUrl, item)
        },
        object : VodSourceDriver {
            override val protocol = CustomVodProtocol.STRIPCHAT_LIVE
            override val protocolLabel = "Live Cam"
            override val isAdultByDefault = true
            override val supportsServerCountrySync = true
            override val searchTargetLang = "en"
            override fun matchesUrl(rawUrl: String) = VodStripchatAdapter.isStripchatUrl(rawUrl)
            override fun fetchCategories(baseUrl: String) = stripchat.fetchCategories(baseUrl)
            override fun fetchCountries(baseUrl: String) = VodStripchatAdapter.STRIPCHAT_COUNTRIES
            override fun fetchList(
                baseUrl: String,
                page: Int,
                categoryId: String?,
                keyword: String,
                countrySlug: String,
                filters: VodListFilterContext
            ) = stripchat.fetchList(baseUrl, page, categoryId, keyword, countrySlug, filters.stripchat)
            override fun fetchDetail(baseUrl: String, item: VodItem) = stripchat.fetchDetail(baseUrl, item)
        },
        object : VodSourceDriver {
            override val protocol = CustomVodProtocol.PIMPBUNNY_ASTRO
            override val protocolLabel = "Direct MP4"
            override val isAdultByDefault = true
            override val supportsServerCountrySync = false
            override val searchTargetLang = "en"
            override fun matchesUrl(rawUrl: String) = VodPimpBunnyAdapter.isPimpBunnyUrl(rawUrl)
            override fun fetchCategories(baseUrl: String) = pimpBunny.fetchCategories(baseUrl)
            override fun fetchList(
                baseUrl: String,
                page: Int,
                categoryId: String?,
                keyword: String,
                countrySlug: String,
                filters: VodListFilterContext
            ) = pimpBunny.fetchList(baseUrl, page, categoryId, keyword, filters.pimpBunny)
            override fun fetchDetail(baseUrl: String, item: VodItem) = pimpBunny.fetchDetail(baseUrl, item)
        }
    )

    private val byProtocol: Map<CustomVodProtocol, VodSourceDriver> = drivers.associateBy { it.protocol }

    fun findByUrl(rawUrl: String): VodSourceDriver? = drivers.firstOrNull { it.matchesUrl(rawUrl) }

    fun findByProtocol(protocol: CustomVodProtocol): VodSourceDriver? = byProtocol[protocol]

    fun isNativeUrl(rawUrl: String): Boolean = findByUrl(rawUrl) != null
}
