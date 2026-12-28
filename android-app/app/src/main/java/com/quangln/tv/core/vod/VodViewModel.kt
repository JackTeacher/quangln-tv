package com.quangln.tv.core.vod

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

const val FOLLOWING_GRID_PAGE_SIZE = 16

data class VodSocialFeedState(
    val discoverModels: List<VodFollowedModel> = emptyList(),
    val discoverModelsLoading: Boolean = false,
    val discoverModelsPage: Int = 0,
    val discoverModelsHasMore: Boolean = false,
    val discoverModelsLoadingMore: Boolean = false,
    val followingFeedItems: List<VodItem> = emptyList(),
    val followingFeedLoading: Boolean = false,
    val followingFeedError: String? = null,
    val followingFeedPage: Int = 0,
    val followingFeedTotalPages: Int = 1,
    val followingFeedTotalItems: Int = 0,
    val followingSelectedModelName: String? = null,
    val followingFeedHasMore: Boolean = false,
    val followingFeedNextUrl: String? = null,
    val followingFeedLoadingMore: Boolean = false,
    val followingUsingDirectWebFeed: Boolean = false,
    val followingLastScannedPage: Int = 1,
    val followingFeedLastHtmlHash: Int? = null,
    val followingScanningBatch: Boolean = false,
    val webFollowSyncing: Boolean = false,
    val webFollowLoggedIn: Boolean = false,
    val webFollowStatusNote: String? = null,
    val discoveredFollowingUrl: String? = null,
    val modelSearchQuery: String = "",
    val modelSearchResults: List<VodFollowedModel> = emptyList(),
    val modelSearchLoading: Boolean = false,
    val modelSearchError: String? = null,
    val generalSearchMatchedModels: List<VodFollowedModel> = emptyList()
)

data class VodUiState(
    val activeSourceId: String = "",
    val activeSourceName: String = "",
    val sourceMode: VodSourceMode = VodSourceMode.CUSTOM_MACCMS,
    val customApiUrl: String = "",
    val kidsOnly: Boolean = false,
    val hideAdultContent: Boolean = true,
    val categories: List<VodCategory> = listOf(VodCategory("all", "Tất cả", "")),
    val selectedCategoryId: String = "all",
    val countries: List<VodCountryFilter> = DEFAULT_VOD_COUNTRIES,
    val selectedCountrySlug: String = "all",
    val selectedYear: String = "all",
    val keyword: String = "",
    val items: List<VodItem> = emptyList(),
    val page: Int = 0,
    val pageCount: Int = 1,
    val total: Int = 0,
    val loading: Boolean = false,
    val loadingMore: Boolean = false,
    val error: String? = null,
    val detail: VodItem? = null,
    val detailLoading: Boolean = false,
    val detailError: String? = null,
    val healthMap: Map<String, VodSourceHealth> = emptyMap(),
    val isCheckingHealth: Boolean = false,
    val urlProbeResult: VodUrlProbeResult? = null,
    val isProbingUrl: Boolean = false,
    val isMultiSourceResult: Boolean = false,
    val detailSourceName: String = "",
    val detailAlternatives: List<VodDetailAlternative> = emptyList(),
    val searchingAlternatives: Boolean = false,
    val failoverNotice: String? = null,
    val repoPreview: VodRepoPreview? = null,
    val isLoadingRepo: Boolean = false,
    val repoError: String? = null,
    val resolvingEpisodeVideoId: String? = null,
    val resolvingEpisodeLabel: String = "",
    val resolvedEpisodeStreams: List<VodEpisode> = emptyList(),
    val resolvedEpisodeError: String? = null,
    val stremioConfigureUrl: String? = null,
    val stremioSubtitles: List<VodSubtitleTrackOption> = emptyList(),
    val detailPreview: VodVideoPreviewResult? = null,
    val detailPreviewLoading: Boolean = false,
    val isWebSpaMode: Boolean = false,
    val resolvingWebSpa: Boolean = false,
    val isHtmlNativeSource: Boolean = false,
    val sessionVerificationUrl: String? = null,
    val activeTagFilter: String? = null,
    val activeModelFilter: VodFollowedModel? = null,
    val activeWebsiteFilter: String? = null,
    val availableWebsites: List<String> = DEFAULT_LCR_WEBSITES,
    val social: VodSocialFeedState = VodSocialFeedState(),
    val videoLibraryFilter: VideoLibraryFilterState = VideoLibraryFilterState(),
    val stripchatFilter: StripchatFilterState = StripchatFilterState(),
    val pimpBunnyFilter: PimpBunnyFilterState = PimpBunnyFilterState(),
    val capabilityFilter: VodCapabilityFilter = VodCapabilityFilter()
) {

    val discoverModels: List<VodFollowedModel> get() = social.discoverModels
    val discoverModelsLoading: Boolean get() = social.discoverModelsLoading
    val discoverModelsPage: Int get() = social.discoverModelsPage
    val discoverModelsHasMore: Boolean get() = social.discoverModelsHasMore
    val discoverModelsLoadingMore: Boolean get() = social.discoverModelsLoadingMore
    val followingFeedItems: List<VodItem> get() = social.followingFeedItems
    val followingFeedLoading: Boolean get() = social.followingFeedLoading
    val followingFeedError: String? get() = social.followingFeedError
    val followingFeedPage: Int get() = social.followingFeedPage
    val followingFeedTotalPages: Int get() = social.followingFeedTotalPages
    val followingFeedTotalItems: Int get() = social.followingFeedTotalItems
    val followingSelectedModelName: String? get() = social.followingSelectedModelName
    val followingFeedHasMore: Boolean get() = social.followingFeedHasMore
    val followingFeedNextUrl: String? get() = social.followingFeedNextUrl
    val followingFeedLoadingMore: Boolean get() = social.followingFeedLoadingMore
    val followingUsingDirectWebFeed: Boolean get() = social.followingUsingDirectWebFeed
    val followingLastScannedPage: Int get() = social.followingLastScannedPage
    val followingFeedLastHtmlHash: Int? get() = social.followingFeedLastHtmlHash
    val followingScanningBatch: Boolean get() = social.followingScanningBatch
    val webFollowSyncing: Boolean get() = social.webFollowSyncing
    val webFollowLoggedIn: Boolean get() = social.webFollowLoggedIn
    val webFollowStatusNote: String? get() = social.webFollowStatusNote
    val discoveredFollowingUrl: String? get() = social.discoveredFollowingUrl
    val modelSearchQuery: String get() = social.modelSearchQuery
    val modelSearchResults: List<VodFollowedModel> get() = social.modelSearchResults
    val modelSearchLoading: Boolean get() = social.modelSearchLoading
    val modelSearchError: String? get() = social.modelSearchError
    val generalSearchMatchedModels: List<VodFollowedModel> get() = social.generalSearchMatchedModels

    val canLoadMore: Boolean
        get() = !isMultiSourceResult && !loading && !loadingMore && page in 1 until pageCount

    val hasActiveFilters: Boolean
        get() = selectedCountrySlug != "all" ||
            selectedYear != "all" ||
            videoLibraryFilter.hasActiveExtraFilters ||
            stripchatFilter.hasActiveExtraFilters ||
            pimpBunnyFilter.hasActiveExtraFilters ||
            capabilityFilter.hasAnyActive

    val selectedCountryLabel: String
        get() = countries.firstOrNull { it.slug == selectedCountrySlug }?.shortLabel ?: "Tất cả"

    val activeSourceLabel: String
        get() = activeSourceName.ifBlank {
            customApiUrl.substringAfter("://").substringBefore("/").ifBlank { "Chưa có nguồn API" }
        }
}

class VodViewModel(
    private val repository: VodRepository = VodRepository(),
    private val translator: VodVietnameseTranslator = VodVietnameseTranslator()
) : ViewModel() {

    private val _state = MutableStateFlow(VodUiState())
    val state: StateFlow<VodUiState> = _state.asStateFlow()

    private var listJob: Job? = null
    private var detailJob: Job? = null
    private var catJob: Job? = null
    private var countryJob: Job? = null
    private var catTranslateJob: Job? = null
    private var listTranslateJob: Job? = null
    private var detailTranslateJob: Job? = null
    private var healthJob: Job? = null
    private var probeJob: Job? = null
    private var repoJob: Job? = null
    private var modelSearchJob: Job? = null
    private var videoLibFacetJob: Job? = null
    private var videoLibActorSearchJob: Job? = null
    private var stripchatFilterJob: Job? = null
    private var pbModelsJob: Job? = null
    private var pbTagsJob: Job? = null
    private var pbModelCatsJob: Job? = null
    private var pbModelSearchJob: Job? = null
    private var discoverModelsJob: Job? = null
    private var followingFeedJob: Job? = null
    private val followingWebPageCache = LinkedHashMap<Int, FollowingFeedPage>()
    private var followingClientAllItems: List<VodItem> = emptyList()
    private var followingFeedRequestSeq = 0
    private var altSearchJob: Job? = null
    private var episodeResolveJob: Job? = null
    private var stremioSubJob: Job? = null
    private var previewJob: Job? = null
    private var lastPreviewKey: String = ""
    private var initialized = false
    private var detailRequestSeq = 0L

    private var allKnownSources: List<VodApiSource> = emptyList()
    private var autoFailoverEnabled: Boolean = true
    private var multiSourceSearchEnabled: Boolean = true
    private var hideAdultEnabled: Boolean = true
    private val seenTranslatedItems = LinkedHashMap<String, VodItem>()

    var onAutoFailoverSourceSelected: ((VodApiSource) -> Unit)? = null

    fun syncSource(
        activeSource: VodApiSource?,
        allSources: List<VodApiSource> = emptyList(),
        kidsOnly: Boolean = false,
        hideAdultContent: Boolean = true,
        autoFailover: Boolean = true,
        multiSourceSearch: Boolean = true
    ) {
        allKnownSources = allSources
        autoFailoverEnabled = autoFailover
        multiSourceSearchEnabled = multiSourceSearch
        hideAdultEnabled = hideAdultContent || kidsOnly

        val cleanCustomUrl = activeSource?.baseUrl?.trim().orEmpty()
        val hasValidUrl = cleanCustomUrl.startsWith("http://") || cleanCustomUrl.startsWith("https://")
        val effectiveHide = hideAdultContent || kidsOnly
        val targetSource = if (kidsOnly || activeSource == null || !hasValidUrl) null else activeSource
        val targetId = targetSource?.id.orEmpty()
        val targetUrl = targetSource?.baseUrl.orEmpty()

        val prev = _state.value
        if (prev.hideAdultContent != effectiveHide) {
            seenTranslatedItems.clear()
        }
        val changed = !initialized ||
            prev.activeSourceId != targetId ||
            prev.customApiUrl != targetUrl ||
            prev.kidsOnly != kidsOnly ||
            prev.hideAdultContent != effectiveHide

        if (!changed) return
        initialized = true

        catJob?.cancel()
        countryJob?.cancel()
        catTranslateJob?.cancel()
        listJob?.cancel()
        listTranslateJob?.cancel()
        detailJob?.cancel()
        detailTranslateJob?.cancel()
        modelSearchJob?.cancel()
        discoverModelsJob?.cancel()
        followingFeedJob?.cancel()
        followingWebPageCache.clear()
        followingClientAllItems = emptyList()
        altSearchJob?.cancel()
        episodeResolveJob?.cancel()
        stremioSubJob?.cancel()
        previewJob?.cancel()
        lastPreviewKey = ""
        followingFeedRequestSeq++

        val defaultCategories = listOf(VodCategory("all", "Tất cả", ""))

        if (targetSource == null) {
            _state.value = prev.copy(
                activeSourceId = "",
                activeSourceName = "",
                sourceMode = VodSourceMode.CUSTOM_MACCMS,
                customApiUrl = "",
                kidsOnly = kidsOnly,
                hideAdultContent = effectiveHide,
                categories = defaultCategories,
                selectedCategoryId = "all",
                countries = DEFAULT_VOD_COUNTRIES,
                selectedCountrySlug = "all",
                selectedYear = "all",
                keyword = "",
                items = emptyList(),
                page = 0,
                pageCount = 1,
                total = 0,
                loading = false,
                loadingMore = false,
                error = null,
                detail = null,
                detailLoading = false,
                detailError = null,
                detailPreview = null,
                detailPreviewLoading = false,
                isMultiSourceResult = false,
                detailAlternatives = emptyList(),
                searchingAlternatives = false,
                activeWebsiteFilter = null,
                availableWebsites = DEFAULT_LCR_WEBSITES,
                social = prev.social.copy(
                    discoverModels = emptyList(),
                    discoverModelsLoading = false,
                    discoverModelsPage = 0,
                    discoverModelsHasMore = false,
                    discoverModelsLoadingMore = false,
                    followingFeedItems = emptyList(),
                    followingFeedLoading = false,
                    followingFeedError = null,
                    followingFeedPage = 0,
                    followingFeedTotalPages = 1,
                    followingFeedTotalItems = 0,
                    followingSelectedModelName = null,
                    followingFeedHasMore = false,
                    followingFeedNextUrl = null,
                    followingFeedLoadingMore = false,
                    followingUsingDirectWebFeed = false,
                    followingLastScannedPage = 1,
                    followingFeedLastHtmlHash = null,
                    followingScanningBatch = false,
                    webFollowSyncing = false,
                    webFollowLoggedIn = false,
                    webFollowStatusNote = null,
                    discoveredFollowingUrl = null,
                    modelSearchQuery = "",
                    modelSearchResults = emptyList(),
                    modelSearchLoading = false,
                    modelSearchError = null,
                    generalSearchMatchedModels = emptyList()
                )
            )
            return
        }

        val isSpa = repository.isWebSpaSource(targetSource)
        val isHtmlNative = repository.isHtmlNativeSource(targetSource)
        val isVideoLib = repository.isVideoLibrarySource(targetSource)
        val isStripchat = repository.isStripchatSource(targetSource)
        val isPimpBunny = repository.isPimpBunnySource(targetSource)
        videoLibFacetJob?.cancel()
        videoLibActorSearchJob?.cancel()
        stripchatFilterJob?.cancel()
        pbModelsJob?.cancel()
        pbModelCatsJob?.cancel()
        pbTagsJob?.cancel()
        pbModelSearchJob?.cancel()
        _state.value = prev.copy(
            activeSourceId = targetSource.id,
            activeSourceName = targetSource.name,
            sourceMode = VodSourceMode.CUSTOM_MACCMS,
            customApiUrl = targetSource.baseUrl,
            kidsOnly = kidsOnly,
            hideAdultContent = effectiveHide,
            categories = defaultCategories,
            selectedCategoryId = if (isHtmlNative) "Featured" else "all",
            countries = DEFAULT_VOD_COUNTRIES,
            selectedCountrySlug = "all",
            selectedYear = "all",
            keyword = "",
            items = emptyList(),
            page = 0,
            pageCount = 1,
            total = 0,
            loading = false,
            loadingMore = false,
            error = null,
            detail = null,
            detailLoading = false,
            detailError = null,
            detailPreview = null,
            detailPreviewLoading = false,
            isMultiSourceResult = false,
            detailAlternatives = emptyList(),
            searchingAlternatives = false,
            isWebSpaMode = isSpa,
            resolvingWebSpa = false,
            isHtmlNativeSource = isHtmlNative,
            sessionVerificationUrl = null,
            activeTagFilter = null,
            activeModelFilter = null,
            activeWebsiteFilter = null,
            availableWebsites = DEFAULT_LCR_WEBSITES,
            videoLibraryFilter = VideoLibraryFilterState(enabled = isVideoLib),
            stripchatFilter = StripchatFilterState(enabled = isStripchat),
            pimpBunnyFilter = PimpBunnyFilterState(enabled = isPimpBunny),
            capabilityFilter = VodCapabilityFilter(),
            social = prev.social.copy(
                discoverModels = emptyList(),
                discoverModelsLoading = false,
                discoverModelsPage = 0,
                discoverModelsHasMore = false,
                discoverModelsLoadingMore = false,
                followingFeedItems = emptyList(),
                followingFeedLoading = false,
                followingFeedError = null,
                followingFeedPage = 0,
                followingFeedTotalPages = 1,
                followingFeedTotalItems = 0,
                followingSelectedModelName = null,
                followingFeedHasMore = false,
                followingFeedNextUrl = null,
                followingFeedLoadingMore = false,
                followingUsingDirectWebFeed = false,
                followingLastScannedPage = 1,
                followingFeedLastHtmlHash = null,
                followingScanningBatch = false,
                webFollowSyncing = false,
                webFollowLoggedIn = false,
                webFollowStatusNote = null,
                discoveredFollowingUrl = null,
                modelSearchQuery = "",
                modelSearchResults = emptyList(),
                modelSearchLoading = false,
                modelSearchError = null,
                generalSearchMatchedModels = emptyList()
            )
        )
        if (isSpa) return

        catJob = viewModelScope.launch {
            repository.fetchCustomCategories(targetSource.baseUrl).onSuccess { cats ->
                if (cats.size > 1 && _state.value.activeSourceId == targetSource.id) {
                    val localized = translator.localizeCategoriesInstant(cats)
                    val instantCats = filterAdultCategories(localized)
                    _state.value = _state.value.copy(categories = instantCats)
                    launchCategoryTranslation(targetSource.id, instantCats)
                }
            }
        }
        countryJob = viewModelScope.launch {
            repository.fetchCustomCountries(targetSource.baseUrl).onSuccess { list ->
                if (list.isNotEmpty() && _state.value.activeSourceId == targetSource.id) {
                    _state.update { it.copy(countries = list) }
                }
            }
        }
        if (isVideoLib) {
            loadVideoLibraryFacets(targetSource.id, targetSource.baseUrl)
        }
        if (isStripchat) {
            loadStripchatFilterGroups(targetSource.id, targetSource.baseUrl, "girls")
        }
        if (isPimpBunny) {
            loadPimpBunnyPopularTags(targetSource.id, targetSource.baseUrl)
            loadPimpBunnyModelCategoryGroups(targetSource.id, targetSource.baseUrl, forceRefresh = false)
            loadPimpBunnyModels(VodPimpBunnyModelType.VERIFIED)
        }
        refresh()
    }

    fun dismissFailoverNotice() {
        _state.update { it.copy(failoverNotice = null) }
    }

    fun checkAllSourcesHealth(sources: List<VodApiSource>) {
        if (sources.isEmpty()) return
        healthJob?.cancel()
        _state.update { st ->
            val checkingMap = st.healthMap.toMutableMap()
            sources.forEach { src ->
                checkingMap[src.id] = (checkingMap[src.id] ?: VodSourceHealth(src.id))
                    .copy(status = VodHealthStatus.CHECKING)
            }
            st.copy(isCheckingHealth = true, healthMap = checkingMap)
        }
        healthJob = viewModelScope.launch {
            coroutineScope {
                sources.map { src ->
                    async {
                        val h = repository.probeSource(src)
                        _state.update { st -> st.copy(healthMap = st.healthMap + (src.id to h)) }
                    }
                }.awaitAll()
            }
            _state.update { it.copy(isCheckingHealth = false) }
        }
    }

    fun checkSingleSourceHealth(source: VodApiSource) {
        _state.update { st ->
            val cur = st.healthMap[source.id] ?: VodSourceHealth(source.id)
            st.copy(healthMap = st.healthMap + (source.id to cur.copy(status = VodHealthStatus.CHECKING)))
        }
        viewModelScope.launch {
            val h = repository.probeSource(source)
            _state.update { st -> st.copy(healthMap = st.healthMap + (source.id to h)) }
        }
    }

    fun probeCandidateUrl(rawUrl: String) {
        probeJob?.cancel()
        val trimmed = rawUrl.trim()
        if (!trimmed.startsWith("http://") && !trimmed.startsWith("https://")) {
            _state.update { it.copy(isProbingUrl = false, urlProbeResult = null) }
            return
        }
        _state.update { it.copy(isProbingUrl = true) }
        probeJob = viewModelScope.launch {
            delay(350)
            val res = repository.probeUrl(trimmed)
            _state.update { it.copy(isProbingUrl = false, urlProbeResult = res) }
        }
    }

    fun clearUrlProbe() {
        probeJob?.cancel()
        _state.update { it.copy(isProbingUrl = false, urlProbeResult = null) }
    }

    fun loadRepoPreview(repoUrl: String) {
        val clean = repoUrl.trim()
        if (!clean.startsWith("http://") && !clean.startsWith("https://")) {
            _state.update {
                it.copy(
                    isLoadingRepo = false,
                    repoPreview = null,
                    repoError = "URL Repo phải bắt đầu bằng http:// hoặc https://"
                )
            }
            return
        }
        repoJob?.cancel()
        _state.update { it.copy(isLoadingRepo = true, repoError = null, repoPreview = null) }
        repoJob = viewModelScope.launch {
            repository.fetchVodRepoPreview(clean).fold(
                onSuccess = { preview ->
                    _state.update {
                        it.copy(isLoadingRepo = false, repoPreview = preview, repoError = null)
                    }
                },
                onFailure = { err ->
                    _state.update {
                        it.copy(
                            isLoadingRepo = false,
                            repoPreview = null,
                            repoError = err.message ?: "Không đọc được file Repo JSON"
                        )
                    }
                }
            )
        }
    }

    fun clearRepoPreview() {
        repoJob?.cancel()
        _state.update { it.copy(isLoadingRepo = false, repoPreview = null, repoError = null) }
    }

    fun detectProtocolLabel(rawUrl: String): String = repository.detectProtocolLabelSync(rawUrl)

    fun refresh() {
        listJob?.cancel()
        listTranslateJob?.cancel()
        val s = _state.value
        if (s.kidsOnly || s.customApiUrl.isBlank()) {
            _state.value = s.copy(
                loading = false,
                loadingMore = false,
                items = emptyList(),
                error = null,
                social = s.social.copy(
                    generalSearchMatchedModels = emptyList()
                )
            )
            return
        }

        val enabledSources = allKnownSources.filter {
            it.enabled && (!hideAdultEnabled || !VodAdultContentFilter.isAdultSource(it))
        }
        val useMultiSearch = !s.isHtmlNativeSource && s.keyword.isNotBlank() && multiSourceSearchEnabled && !s.kidsOnly && enabledSources.size > 1

        _state.value = s.copy(
            loading = true,
            loadingMore = false,
            error = null,
            isMultiSourceResult = useMultiSearch,
            social = s.social.copy(
                generalSearchMatchedModels = emptyList()
            )
        )

        if (useMultiSearch) {
            executeMultiSourceSearch(s, enabledSources)
            return
        }

        if (s.keyword.isNotBlank()) {
            executeSingleSourceSearch(s)
            return
        }

        if (s.selectedCategoryId == VOD_SCANNED_QUAY_LEN_CATEGORY_ID) {
            executeScannedQuayLenCategory(s)
            return
        }

        if (s.isHtmlNativeSource && s.selectedCategoryId == VOD_LCR_MODELS_CATEGORY_ID &&
            s.activeModelFilter == null && s.activeTagFilter.isNullOrBlank() && s.activeWebsiteFilter.isNullOrBlank()
        ) {
            _state.update { it.copy(loading = false, error = null) }
            loadDiscoverModels(page = 1)
            return
        }

        val effectiveCategoryId = when {
            s.activeModelFilter != null -> {
                val m = s.activeModelFilter
                val path = if (m.modelId.isNotBlank() && m.slug.isNotBlank()) "${m.modelId}/${m.slug}" else m.modelId.ifBlank { m.slug }
                "$VOD_LCR_MODEL_PREFIX$path"
            }
            !s.activeTagFilter.isNullOrBlank() -> "$VOD_LCR_TAG_PREFIX${s.activeTagFilter}"
            !s.activeWebsiteFilter.isNullOrBlank() -> "$VOD_LCR_WEBSITE_PREFIX${s.activeWebsiteFilter}"
            else -> s.selectedCategoryId
        }

        listJob = viewModelScope.launch {
            val startedMs = System.currentTimeMillis()
            val result = repository.fetchCustomList(
                baseUrl = s.customApiUrl,
                page = 1,
                categoryId = effectiveCategoryId,
                keyword = s.keyword,
                countrySlug = s.selectedCountrySlug,
                yearFilter = s.selectedYear,
                videoLibraryFilter = s.videoLibraryFilter,
                stripchatFilter = s.stripchatFilter,
                pimpBunnyFilter = s.pimpBunnyFilter
            )
            val ping = (System.currentTimeMillis() - startedMs).toInt().coerceAtLeast(1)

            result.onSuccess { page ->
                if (_state.value.activeSourceId != s.activeSourceId ||
                    _state.value.selectedCategoryId != s.selectedCategoryId ||
                    _state.value.selectedCountrySlug != s.selectedCountrySlug ||
                    _state.value.selectedYear != s.selectedYear ||
                    _state.value.keyword != s.keyword ||
                    _state.value.videoLibraryFilter.only4k != s.videoLibraryFilter.only4k ||
                    _state.value.videoLibraryFilter.sort != s.videoLibraryFilter.sort ||
                    _state.value.videoLibraryFilter.selectedActorSlug != s.videoLibraryFilter.selectedActorSlug ||
                    _state.value.videoLibraryFilter.selectedChannelSlug != s.videoLibraryFilter.selectedChannelSlug ||
                    _state.value.videoLibraryFilter.selectedNetworkSlug != s.videoLibraryFilter.selectedNetworkSlug ||
                    _state.value.stripchatFilter.primaryTag != s.stripchatFilter.primaryTag ||
                    _state.value.stripchatFilter.selectedTagSlug != s.stripchatFilter.selectedTagSlug ||
                    _state.value.stripchatFilter.onlyHd != s.stripchatFilter.onlyHd ||
                    _state.value.stripchatFilter.onlyPublic != s.stripchatFilter.onlyPublic ||
                    _state.value.stripchatFilter.sort != s.stripchatFilter.sort ||
                    _state.value.pimpBunnyFilter.sort != s.pimpBunnyFilter.sort ||
                    _state.value.pimpBunnyFilter.duration != s.pimpBunnyFilter.duration ||
                    _state.value.pimpBunnyFilter.selectedModelPath != s.pimpBunnyFilter.selectedModelPath ||
                    _state.value.pimpBunnyFilter.selectedTagSlug != s.pimpBunnyFilter.selectedTagSlug ||
                    _state.value.pimpBunnyFilter.selectedModelCategorySlugs != s.pimpBunnyFilter.selectedModelCategorySlugs ||
                    _state.value.pimpBunnyFilter.modelSort != s.pimpBunnyFilter.modelSort ||
                    _state.value.activeModelFilter?.key != s.activeModelFilter?.key ||
                    _state.value.activeTagFilter != s.activeTagFilter ||
                    _state.value.activeWebsiteFilter != s.activeWebsiteFilter
                ) return@onSuccess
                val rawInstantItems = page.items.map { raw ->
                    translator.localizeItemInstant(raw).copy(
                        sourceId = s.activeSourceId,
                        sourceName = s.activeSourceName,
                        sourceBaseUrl = s.customApiUrl
                    )
                }
                val instantItems = filterItemsByCountryAndYear(filterAdultItems(rawInstantItems), s)
                rememberTranslatedItems(instantItems)
                val shouldUpdateCats = page.dynamicCategories.size > 1 && _state.value.categories.size <= 1
                val baseCats = if (shouldUpdateCats) {
                    filterAdultCategories(translator.localizeCategoriesInstant(page.dynamicCategories))
                } else {
                    _state.value.categories
                }
                val updatedCats = maybeAppendScannedQuayLenCategory(baseCats, instantItems)
                val isEmptyDefaultHome = s.keyword.isBlank() &&
                    s.selectedCategoryId == "all" &&
                    page.items.isEmpty() &&
                    page.total == 0 &&
                    updatedCats.size <= 1
                val nextHealthMap = if (!isEmptyDefaultHome) {
                    val updatedHealth = VodSourceHealth(
                        sourceId = s.activeSourceId,
                        status = if (ping <= 950) VodHealthStatus.ALIVE else VodHealthStatus.SLOW,
                        pingMs = ping,
                        protocolLabel = repository.detectProtocolLabelSync(s.customApiUrl).ifBlank { "MacCMS" },
                        totalItems = page.total.coerceAtLeast(page.items.size),
                        categoryCount = updatedCats.size,
                        checkedAtMs = System.currentTimeMillis()
                    )
                    _state.value.healthMap + (s.activeSourceId to updatedHealth)
                } else {
                    _state.value.healthMap
                }
                val mergedWebsites = if (s.isHtmlNativeSource) {
                    val existingLower = _state.value.availableWebsites.mapTo(HashSet()) { it.lowercase() }
                    val extras = instantItems.mapNotNull { it.siteName.trim().takeIf(String::isNotBlank) }
                        .filter { existingLower.add(it.lowercase()) }
                    if (extras.isEmpty()) _state.value.availableWebsites else _state.value.availableWebsites + extras
                } else {
                    _state.value.availableWebsites
                }
                _state.value = _state.value.copy(
                    categories = updatedCats,
                    items = instantItems,
                    page = page.page,
                    pageCount = page.pageCount,
                    total = page.total,
                    loading = false,
                    error = null,
                    sessionVerificationUrl = null,
                    availableWebsites = mergedWebsites,
                    healthMap = nextHealthMap
                )
                if (!s.isHtmlNativeSource) {
                    if (shouldUpdateCats || updatedCats.any { translator.detectForeignScriptLang(it.name) != null }) {
                        launchCategoryTranslation(s.activeSourceId, updatedCats)
                    }
                    launchItemListTranslation(s.activeSourceId, s.selectedCategoryId, s.selectedCountrySlug, s.selectedYear, s.keyword, instantItems)
                }
            }.onFailure { err ->
                if (err is LiveCamRipsSessionRequiredException) {
                    _state.update {
                        it.copy(
                            loading = false,
                            error = null,
                            sessionVerificationUrl = err.targetUrl
                        )
                    }
                    return@launch
                }
                if (err is PimpBunnySessionRequiredException) {
                    _state.update {
                        it.copy(
                            loading = false,
                            error = err.message,
                            sessionVerificationUrl = err.targetUrl
                        )
                    }
                    return@launch
                }
                val failedHealth = VodSourceHealth(
                    sourceId = s.activeSourceId,
                    status = VodHealthStatus.ERROR,
                    pingMs = -1,
                    protocolLabel = repository.detectProtocolLabelSync(s.customApiUrl).ifBlank { "API" },
                    errorMessage = err.message ?: "Lỗi kết nối",
                    checkedAtMs = System.currentTimeMillis()
                )
                _state.update { it.copy(healthMap = it.healthMap + (s.activeSourceId to failedHealth)) }

                // Auto-Failover to priority backup source when browsing fails (never failover into WEB_SPA)
                if (autoFailoverEnabled && !s.isHtmlNativeSource && s.keyword.isBlank() && !s.kidsOnly) {
                    val candidates = enabledSources.filter { it.id != s.activeSourceId && !repository.isWebSpaSource(it) }
                    for (cand in candidates) {
                        val fbStart = System.currentTimeMillis()
                        val fbRes = repository.fetchCustomList(cand.baseUrl, 1, "all", "")
                        val fbPing = (System.currentTimeMillis() - fbStart).toInt().coerceAtLeast(1)
                        val fbPage = fbRes.getOrNull()
                        if (fbPage != null && fbPage.items.isNotEmpty()) {
                            val fbItems = filterAdultItems(
                                fbPage.items.map { raw ->
                                    translator.localizeItemInstant(raw).copy(
                                        sourceId = cand.id,
                                        sourceName = cand.name,
                                        sourceBaseUrl = cand.baseUrl
                                    )
                                }
                            )
                            val fbCats = if (fbPage.dynamicCategories.size > 1) {
                                filterAdultCategories(translator.localizeCategoriesInstant(fbPage.dynamicCategories))
                            } else {
                                listOf(VodCategory("all", "Tất cả", ""))
                            }
                            val fbHealth = VodSourceHealth(
                                sourceId = cand.id,
                                status = if (fbPing <= 950) VodHealthStatus.ALIVE else VodHealthStatus.SLOW,
                                pingMs = fbPing,
                                protocolLabel = repository.detectProtocolLabelSync(cand.baseUrl).ifBlank { "API" },
                                totalItems = fbPage.total.coerceAtLeast(fbItems.size),
                                categoryCount = fbCats.size,
                                checkedAtMs = System.currentTimeMillis()
                            )
                            _state.value = _state.value.copy(
                                activeSourceId = cand.id,
                                activeSourceName = cand.name,
                                sourceMode = cand.resolvedMode,
                                customApiUrl = cand.baseUrl,
                                categories = fbCats,
                                selectedCategoryId = fbCats.firstOrNull()?.id ?: "all",
                                items = fbItems,
                                page = fbPage.page,
                                pageCount = fbPage.pageCount,
                                total = fbPage.total,
                                loading = false,
                                error = null,
                                healthMap = _state.value.healthMap + (cand.id to fbHealth),
                                failoverNotice = "Nguồn ${s.activeSourceName} lỗi → đã tự chuyển sang ${cand.name}"
                            )
                            onAutoFailoverSourceSelected?.invoke(cand)
                            launchCategoryTranslation(cand.id, fbCats)
                            launchItemListTranslation(cand.id, _state.value.selectedCategoryId, "all", "all", "", fbItems)
                            return@launch
                        }
                    }
                }

                _state.value = _state.value.copy(
                    loading = false,
                    error = err.message ?: "Không tải được danh sách phim"
                )
            }
        }
    }

    fun loadMore() {
        val s = _state.value
        if (!s.canLoadMore || s.customApiUrl.isBlank()) return

        val effectiveCategoryId = when {
            s.activeModelFilter != null -> {
                val m = s.activeModelFilter
                val path = if (m.modelId.isNotBlank() && m.slug.isNotBlank()) "${m.modelId}/${m.slug}" else m.modelId.ifBlank { m.slug }
                "$VOD_LCR_MODEL_PREFIX$path"
            }
            !s.activeTagFilter.isNullOrBlank() -> "$VOD_LCR_TAG_PREFIX${s.activeTagFilter}"
            !s.activeWebsiteFilter.isNullOrBlank() -> "$VOD_LCR_WEBSITE_PREFIX${s.activeWebsiteFilter}"
            else -> s.selectedCategoryId
        }
        _state.value = s.copy(loadingMore = true)
        listJob = viewModelScope.launch {
            val result = repository.fetchCustomList(
                baseUrl = s.customApiUrl,
                page = s.page + 1,
                categoryId = effectiveCategoryId,
                keyword = s.keyword,
                countrySlug = s.selectedCountrySlug,
                yearFilter = s.selectedYear,
                videoLibraryFilter = s.videoLibraryFilter,
                stripchatFilter = s.stripchatFilter,
                pimpBunnyFilter = s.pimpBunnyFilter
            )
            result.onSuccess { page ->
                if (_state.value.activeSourceId != s.activeSourceId ||
                    _state.value.selectedCountrySlug != s.selectedCountrySlug ||
                    _state.value.selectedYear != s.selectedYear ||
                    _state.value.keyword != s.keyword ||
                    _state.value.videoLibraryFilter.only4k != s.videoLibraryFilter.only4k ||
                    _state.value.videoLibraryFilter.sort != s.videoLibraryFilter.sort ||
                    _state.value.videoLibraryFilter.selectedActorSlug != s.videoLibraryFilter.selectedActorSlug ||
                    _state.value.videoLibraryFilter.selectedChannelSlug != s.videoLibraryFilter.selectedChannelSlug ||
                    _state.value.videoLibraryFilter.selectedNetworkSlug != s.videoLibraryFilter.selectedNetworkSlug ||
                    _state.value.stripchatFilter.primaryTag != s.stripchatFilter.primaryTag ||
                    _state.value.stripchatFilter.selectedTagSlug != s.stripchatFilter.selectedTagSlug ||
                    _state.value.stripchatFilter.onlyHd != s.stripchatFilter.onlyHd ||
                    _state.value.stripchatFilter.onlyPublic != s.stripchatFilter.onlyPublic ||
                    _state.value.stripchatFilter.sort != s.stripchatFilter.sort ||
                    _state.value.pimpBunnyFilter.sort != s.pimpBunnyFilter.sort ||
                    _state.value.pimpBunnyFilter.duration != s.pimpBunnyFilter.duration ||
                    _state.value.pimpBunnyFilter.selectedModelPath != s.pimpBunnyFilter.selectedModelPath ||
                    _state.value.pimpBunnyFilter.selectedTagSlug != s.pimpBunnyFilter.selectedTagSlug ||
                    _state.value.pimpBunnyFilter.selectedModelCategorySlugs != s.pimpBunnyFilter.selectedModelCategorySlugs ||
                    _state.value.pimpBunnyFilter.modelSort != s.pimpBunnyFilter.modelSort ||
                    _state.value.activeModelFilter?.key != s.activeModelFilter?.key ||
                    _state.value.activeTagFilter != s.activeTagFilter ||
                    _state.value.activeWebsiteFilter != s.activeWebsiteFilter
                ) return@onSuccess
                val instantPageItems = filterItemsByCountryAndYear(
                    filterAdultItems(
                        page.items.map { raw ->
                            translator.localizeItemInstant(raw).copy(
                                sourceId = s.activeSourceId,
                                sourceName = s.activeSourceName,
                                sourceBaseUrl = s.customApiUrl
                            )
                        }
                    ),
                    s
                )
                val merged = (_state.value.items + instantPageItems).distinctBy { it.id }
                rememberTranslatedItems(instantPageItems)
                val updatedCats = maybeAppendScannedQuayLenCategory(_state.value.categories, merged)
                _state.value = _state.value.copy(
                    categories = updatedCats,
                    items = merged,
                    page = page.page,
                    pageCount = page.pageCount,
                    total = page.total,
                    loadingMore = false
                )
                if (!s.isHtmlNativeSource) {
                    launchItemListTranslation(s.activeSourceId, s.selectedCategoryId, s.selectedCountrySlug, s.selectedYear, s.keyword, instantPageItems)
                }
            }.onFailure { err ->
                when (err) {
                    is LiveCamRipsSessionRequiredException -> {
                        _state.update { it.copy(loadingMore = false, sessionVerificationUrl = err.targetUrl) }
                    }
                    is PimpBunnySessionRequiredException -> {
                        _state.update { it.copy(loadingMore = false, sessionVerificationUrl = err.targetUrl) }
                    }
                    else -> {
                        _state.value = _state.value.copy(loadingMore = false)
                    }
                }
            }
        }
    }

    fun goToPage(targetPage: Int) {
        val s = _state.value
        if (s.isMultiSourceResult || s.customApiUrl.isBlank() || s.loading || s.loadingMore) return
        val maxAllowed = maxOf(s.pageCount, s.page + 1).coerceAtLeast(1)
        val safePage = targetPage.coerceIn(1, maxAllowed)
        if (safePage == s.page && s.items.isNotEmpty()) return

        listJob?.cancel()
        val effectiveCategoryId = when {
            s.activeModelFilter != null -> {
                val m = s.activeModelFilter
                val path = if (m.modelId.isNotBlank() && m.slug.isNotBlank()) "${m.modelId}/${m.slug}" else m.modelId.ifBlank { m.slug }
                "$VOD_LCR_MODEL_PREFIX$path"
            }
            !s.activeTagFilter.isNullOrBlank() -> "$VOD_LCR_TAG_PREFIX${s.activeTagFilter}"
            !s.activeWebsiteFilter.isNullOrBlank() -> "$VOD_LCR_WEBSITE_PREFIX${s.activeWebsiteFilter}"
            else -> s.selectedCategoryId
        }
        _state.value = s.copy(loading = true, error = null)
        listJob = viewModelScope.launch {
            val result = repository.fetchCustomList(
                baseUrl = s.customApiUrl,
                page = safePage,
                categoryId = effectiveCategoryId,
                keyword = s.keyword,
                countrySlug = s.selectedCountrySlug,
                yearFilter = s.selectedYear,
                videoLibraryFilter = s.videoLibraryFilter,
                stripchatFilter = s.stripchatFilter,
                pimpBunnyFilter = s.pimpBunnyFilter
            )
            result.onSuccess { page ->
                if (_state.value.activeSourceId != s.activeSourceId ||
                    _state.value.selectedCategoryId != s.selectedCategoryId ||
                    _state.value.selectedCountrySlug != s.selectedCountrySlug ||
                    _state.value.selectedYear != s.selectedYear ||
                    _state.value.keyword != s.keyword ||
                    _state.value.videoLibraryFilter.only4k != s.videoLibraryFilter.only4k ||
                    _state.value.videoLibraryFilter.sort != s.videoLibraryFilter.sort ||
                    _state.value.videoLibraryFilter.selectedActorSlug != s.videoLibraryFilter.selectedActorSlug ||
                    _state.value.videoLibraryFilter.selectedChannelSlug != s.videoLibraryFilter.selectedChannelSlug ||
                    _state.value.videoLibraryFilter.selectedNetworkSlug != s.videoLibraryFilter.selectedNetworkSlug ||
                    _state.value.stripchatFilter.primaryTag != s.stripchatFilter.primaryTag ||
                    _state.value.stripchatFilter.selectedTagSlug != s.stripchatFilter.selectedTagSlug ||
                    _state.value.stripchatFilter.onlyHd != s.stripchatFilter.onlyHd ||
                    _state.value.stripchatFilter.onlyPublic != s.stripchatFilter.onlyPublic ||
                    _state.value.stripchatFilter.sort != s.stripchatFilter.sort ||
                    _state.value.pimpBunnyFilter.sort != s.pimpBunnyFilter.sort ||
                    _state.value.pimpBunnyFilter.duration != s.pimpBunnyFilter.duration ||
                    _state.value.pimpBunnyFilter.selectedModelPath != s.pimpBunnyFilter.selectedModelPath ||
                    _state.value.pimpBunnyFilter.selectedTagSlug != s.pimpBunnyFilter.selectedTagSlug ||
                    _state.value.pimpBunnyFilter.selectedModelCategorySlugs != s.pimpBunnyFilter.selectedModelCategorySlugs ||
                    _state.value.pimpBunnyFilter.modelSort != s.pimpBunnyFilter.modelSort ||
                    _state.value.activeModelFilter?.key != s.activeModelFilter?.key ||
                    _state.value.activeTagFilter != s.activeTagFilter ||
                    _state.value.activeWebsiteFilter != s.activeWebsiteFilter
                ) return@onSuccess
                val rawInstantItems = page.items.map { raw ->
                    translator.localizeItemInstant(raw).copy(
                        sourceId = s.activeSourceId,
                        sourceName = s.activeSourceName,
                        sourceBaseUrl = s.customApiUrl
                    )
                }
                val instantItems = filterItemsByCountryAndYear(filterAdultItems(rawInstantItems), s)
                rememberTranslatedItems(instantItems)
                val updatedCats = maybeAppendScannedQuayLenCategory(_state.value.categories, instantItems)
                _state.value = _state.value.copy(
                    categories = updatedCats,
                    items = instantItems,
                    page = page.page,
                    pageCount = maxOf(page.pageCount, page.page),
                    total = page.total,
                    loading = false,
                    error = null,
                    sessionVerificationUrl = null
                )
                if (!s.isHtmlNativeSource) {
                    launchItemListTranslation(s.activeSourceId, s.selectedCategoryId, s.selectedCountrySlug, s.selectedYear, s.keyword, instantItems)
                }
            }.onFailure { err ->
                when (err) {
                    is LiveCamRipsSessionRequiredException -> {
                        _state.update { it.copy(loading = false, error = null, sessionVerificationUrl = err.targetUrl) }
                    }
                    is PimpBunnySessionRequiredException -> {
                        _state.update { it.copy(loading = false, error = err.message, sessionVerificationUrl = err.targetUrl) }
                    }
                    else -> {
                        _state.value = _state.value.copy(
                            loading = false,
                            error = err.message ?: "Không tải được trang $safePage"
                        )
                    }
                }
            }
        }
    }

    fun selectCategory(categoryId: String) {
        val cur = _state.value
        if (cur.selectedCategoryId == categoryId &&
            cur.activeTagFilter == null &&
            cur.activeModelFilter == null &&
            cur.activeWebsiteFilter == null &&
            cur.keyword.isBlank() &&
            cur.pimpBunnyFilter.selectedModelPath.isBlank() &&
            cur.pimpBunnyFilter.selectedTagSlug.isBlank()
        ) return
        val nextPb = if (cur.pimpBunnyFilter.enabled) {
            cur.pimpBunnyFilter.copy(
                selectedModelPath = "",
                selectedModelName = "",
                selectedTagSlug = "",
                selectedTagLabel = ""
            )
        } else cur.pimpBunnyFilter
        val nextStripchat = if (cur.stripchatFilter.enabled) {
            if (categoryId.startsWith(VodStripchatAdapter.TAG_PREFIX)) {
                val slug = VodStripchatAdapter.parseTagFromCategoryId(categoryId).orEmpty()
                val lbl = cur.categories.firstOrNull { it.id == categoryId }?.name ?: slug
                cur.stripchatFilter.copy(
                    primaryTag = VodStripchatAdapter.resolvePrimaryTag(categoryId, cur.stripchatFilter),
                    selectedTagSlug = slug,
                    selectedTagLabel = lbl
                )
            } else {
                val newPrimary = VodStripchatAdapter.resolvePrimaryTag(categoryId, cur.stripchatFilter)
                if (newPrimary != cur.stripchatFilter.primaryTag) {
                    loadStripchatFilterGroups(cur.activeSourceId, cur.customApiUrl, newPrimary)
                }
                cur.stripchatFilter.copy(
                    primaryTag = newPrimary,
                    selectedTagSlug = "",
                    selectedTagLabel = ""
                )
            }
        } else {
            cur.stripchatFilter
        }
        _state.value = cur.copy(
            selectedCategoryId = categoryId,
            activeTagFilter = null,
            activeModelFilter = null,
            activeWebsiteFilter = null,
            keyword = "",
            items = emptyList(),
            page = 0,
            stripchatFilter = nextStripchat,
            pimpBunnyFilter = nextPb
        )
        refresh()
    }

    fun onSessionVerified() {
        _state.update { it.copy(sessionVerificationUrl = null, error = null) }
        refresh()
    }

    fun selectTagFilter(tag: String) {
        val clean = tag.trim().lowercase()
        if (clean.isBlank()) return
        if (_state.value.stripchatFilter.enabled) {
            selectStripchatTag(clean, tag.trim())
            return
        }
        if (_state.value.pimpBunnyFilter.enabled) {
            selectPimpBunnyTag(clean, tag.trim())
            return
        }
        if (_state.value.videoLibraryFilter.enabled) {
            val slug = VodVideoLibraryAdapter.slugifyFacet(clean)
            if (slug.isBlank()) return
            _state.update {
                it.copy(
                    selectedCategoryId = "${VodVideoLibraryAdapter.TAG_CATEGORY_PREFIX}$slug",
                    keyword = "",
                    detail = null,
                    items = emptyList(),
                    page = 0,
                    error = null
                )
            }
            refresh()
            return
        }
        _state.update {
            it.copy(
                activeTagFilter = clean,
                activeModelFilter = null,
                activeWebsiteFilter = null,
                keyword = "",
                detail = null,
                items = emptyList(),
                page = 0,
                error = null
            )
        }
        refresh()
    }

    fun clearTagFilter() {
        if (_state.value.activeTagFilter == null) return
        _state.update { it.copy(activeTagFilter = null, items = emptyList(), page = 0) }
        refresh()
    }

    fun selectWebsiteFilter(website: String?) {
        val clean = website?.trim()?.takeIf { it.isNotBlank() && !it.equals("all", ignoreCase = true) }
        val cur = _state.value.activeWebsiteFilter
        if (clean == null || clean.equals(cur, ignoreCase = true)) {
            if (cur == null) return
            _state.update {
                it.copy(
                    activeWebsiteFilter = null,
                    items = emptyList(),
                    page = 0,
                    error = null
                )
            }
            refresh()
            return
        }
        _state.update {
            it.copy(
                activeWebsiteFilter = clean,
                activeTagFilter = null,
                activeModelFilter = null,
                keyword = "",
                detail = null,
                items = emptyList(),
                page = 0,
                error = null,
                social = it.social.copy(
                    generalSearchMatchedModels = emptyList()
                )
            )
        }
        refresh()
    }

    fun clearWebsiteFilter() {
        if (_state.value.activeWebsiteFilter == null) return
        _state.update { it.copy(activeWebsiteFilter = null, items = emptyList(), page = 0, error = null) }
        refresh()
    }

    fun openModelProfile(model: VodFollowedModel) {
        val s = _state.value
        if (s.pimpBunnyFilter.enabled) {
            val cleanSlug = model.slug.ifBlank { model.displayName }.trim()
            if (cleanSlug.isEmpty()) return
            val path = model.category.takeIf { it.startsWith("/") && ("models/" in it || "onlyfans-creators/" in it) }
                ?: "/models/$cleanSlug/"
            selectPimpBunnyModel(path, model.displayName.ifBlank { cleanSlug })
            return
        }
        if (s.stripchatFilter.enabled) {
            val cleanSlug = model.slug.ifBlank { model.displayName }.trim()
            if (cleanSlug.isEmpty()) return
            val origin = VodStripchatAdapter.normalizeSiteRoot(s.customApiUrl)
            openDetail(
                VodItem(
                    id = "${VodStripchatAdapter.ITEM_ID_PREFIX}$cleanSlug",
                    sourceMode = VodSourceMode.CUSTOM_MACCMS,
                    title = cleanSlug,
                    posterUrl = model.avatarUrl,
                    categoryName = "Đang phát trực tiếp",
                    siteName = "Stripchat",
                    referer = "$origin/$cleanSlug",
                    modelId = model.modelId,
                    modelSlug = cleanSlug,
                    sourceId = s.activeSourceId,
                    sourceName = s.activeSourceName,
                    sourceBaseUrl = s.customApiUrl
                )
            )
            return
        }
        _state.update {
            it.copy(
                activeModelFilter = model,
                activeTagFilter = null,
                activeWebsiteFilter = null,
                keyword = "",
                detail = null,
                items = emptyList(),
                page = 0,
                error = null,
                social = it.social.copy(
                    generalSearchMatchedModels = emptyList()
                )
            )
        }
        refresh()
    }

    fun clearModelProfile() {
        if (_state.value.activeModelFilter == null) return
        _state.update { it.copy(activeModelFilter = null, items = emptyList(), page = 0) }
        refresh()
    }

    fun loadDiscoverModels(page: Int = 1) {
        val s = _state.value
        if (!s.isHtmlNativeSource || s.customApiUrl.isBlank()) return
        val safePage = page.coerceAtLeast(1)
        discoverModelsJob?.cancel()
        _state.update {
            it.copy(
                social = it.social.copy(
                    discoverModelsLoading = safePage <= 1,
                    discoverModelsLoadingMore = safePage > 1
                )
            )
        }
        discoverModelsJob = viewModelScope.launch {
            repository.fetchLiveCamRipsModelsPage(s.customApiUrl, safePage).fold(
                onSuccess = { res ->
                    if (_state.value.activeSourceId != s.activeSourceId || _state.value.customApiUrl != s.customApiUrl) {
                        return@fold
                    }
                    val stamped = res.models.map {
                        it.copy(sourceId = s.activeSourceId, sourceBaseUrl = s.customApiUrl)
                    }
                    _state.update { cur ->
                        val merged = if (safePage <= 1) {
                            stamped
                        } else {
                            (cur.discoverModels + stamped).distinctBy { it.key }
                        }
                        val addedNew = merged.size > cur.discoverModels.size
                        cur.copy(
                            sessionVerificationUrl = null,
                            social = cur.social.copy(
                                discoverModels = merged,
                                discoverModelsPage = res.page,
                                discoverModelsHasMore = res.hasMore && (safePage <= 1 || addedNew),
                                discoverModelsLoading = false,
                                discoverModelsLoadingMore = false
                            )
                        )
                    }
                },
                onFailure = { err ->
                    if (_state.value.activeSourceId != s.activeSourceId || _state.value.customApiUrl != s.customApiUrl) {
                        return@fold
                    }
                    if (err is LiveCamRipsSessionRequiredException) {
                        _state.update {
                            it.copy(
                                sessionVerificationUrl = err.targetUrl,
                                social = it.social.copy(
                                    discoverModelsLoading = false,
                                    discoverModelsLoadingMore = false
                                )
                            )
                        }
                    } else {
                        _state.update {
                            it.copy(
                                social = it.social.copy(
                                    discoverModelsLoading = false,
                                    discoverModelsLoadingMore = false
                                )
                            )
                        }
                    }
                }
            )
        }
    }

    fun loadMoreDiscoverModels() {
        val s = _state.value
        if (!s.isHtmlNativeSource || s.customApiUrl.isBlank() ||
            s.discoverModelsLoading || s.discoverModelsLoadingMore || !s.discoverModelsHasMore
        ) return
        loadDiscoverModels(page = (s.discoverModelsPage + 1).coerceAtLeast(2))
    }

    fun loadFollowingFeed(
        models: List<VodFollowedModel>,
        filterModelId: String? = null,
        savedWebFollowingUrl: String = "",
        originFilter: String = "all",
        onModelsDiscovered: ((sourceId: String, sourceBaseUrl: String, models: List<VodFollowedModel>) -> Unit)? = null
    ) {
        val s = _state.value
        if (s.pimpBunnyFilter.enabled && s.customApiUrl.isNotBlank()) {
            followingFeedJob?.cancel()
            val reqSeq = ++followingFeedRequestSeq
            val activeSection = s.pimpBunnyFilter.selectedAccountTab
            _state.update {
                it.copy(
                    social = it.social.copy(
                        followingFeedLoading = true,
                        followingFeedLoadingMore = false,
                        followingFeedError = null,
                        followingSelectedModelName = null,
                        followingFeedHasMore = false,
                        followingUsingDirectWebFeed = false
                    )
                )
            }
            followingFeedJob = viewModelScope.launch {
                repository.fetchPimpBunnyAccountFeed(s.customApiUrl, activeSection, models).fold(
                    onSuccess = { items ->
                        if (reqSeq == followingFeedRequestSeq && _state.value.activeSourceId == s.activeSourceId) {
                            val stamped = items.map {
                                it.copy(
                                    sourceId = s.activeSourceId,
                                    sourceName = s.activeSourceName,
                                    sourceBaseUrl = s.customApiUrl
                                )
                            }
                            _state.update {
                                it.copy(
                                    social = it.social.copy(
                                        followingFeedItems = stamped,
                                        followingFeedLoading = false,
                                        followingFeedError = null,
                                        followingFeedPage = 1,
                                        followingFeedTotalPages = 1,
                                        followingFeedTotalItems = stamped.size
                                    )
                                )
                            }
                        }
                    },
                    onFailure = { err ->
                        if (reqSeq == followingFeedRequestSeq && _state.value.activeSourceId == s.activeSourceId) {
                            _state.update {
                                it.copy(
                                    social = it.social.copy(
                                        followingFeedLoading = false,
                                        followingFeedError = err.message ?: "Không tải được dữ liệu tài khoản PimpBunny"
                                    )
                                )
                            }
                        }
                    }
                )
            }
            return
        }
        if (s.stripchatFilter.enabled && s.customApiUrl.isNotBlank()) {
            followingFeedJob?.cancel()
            val reqSeq = ++followingFeedRequestSeq
            _state.update {
                it.copy(
                    social = it.social.copy(
                        followingFeedLoading = true,
                        followingFeedLoadingMore = false,
                        followingFeedError = null,
                        followingSelectedModelName = null,
                        followingFeedHasMore = false,
                        followingUsingDirectWebFeed = false
                    )
                )
            }
            followingFeedJob = viewModelScope.launch {
                repository.fetchStripchatFollowingFeed(s.customApiUrl, models).fold(
                    onSuccess = { items ->
                        if (reqSeq == followingFeedRequestSeq && _state.value.activeSourceId == s.activeSourceId) {
                            val stamped = items.map {
                                it.copy(
                                    sourceId = s.activeSourceId,
                                    sourceName = s.activeSourceName,
                                    sourceBaseUrl = s.customApiUrl
                                )
                            }
                            _state.update {
                                it.copy(
                                    social = it.social.copy(
                                        followingFeedItems = stamped,
                                        followingFeedLoading = false,
                                        followingFeedError = null,
                                        followingFeedPage = 1,
                                        followingFeedTotalPages = 1,
                                        followingFeedTotalItems = stamped.size
                                    )
                                )
                            }
                        }
                    },
                    onFailure = { err ->
                        if (reqSeq == followingFeedRequestSeq && _state.value.activeSourceId == s.activeSourceId) {
                            _state.update {
                                it.copy(
                                    social = it.social.copy(
                                        followingFeedLoading = false,
                                        followingFeedError = err.message ?: "Không tải được danh sách Live đang theo dõi"
                                    )
                                )
                            }
                        }
                    }
                )
            }
            return
        }
        if (!s.isHtmlNativeSource || s.customApiUrl.isBlank()) return
        followingFeedJob?.cancel()
        followingWebPageCache.clear()
        followingClientAllItems = emptyList()
        val reqSeq = ++followingFeedRequestSeq

        val validDiscovered = s.discoveredFollowingUrl?.takeIf { VodLiveCamRipsAdapter.isFollowingPageUrl(it) }
        val validSaved = savedWebFollowingUrl.takeIf { VodLiveCamRipsAdapter.isFollowingPageUrl(it) }
        val effectiveFollowingUrl = validDiscovered ?: validSaved

        // Branch A: Specific followed model selected → crawl ALL videos of that model (up to 25 pages)
        if (!filterModelId.isNullOrBlank()) {
            val targetModel = models.firstOrNull {
                it.key == filterModelId || (it.modelId.isNotBlank() && it.modelId == filterModelId) || it.slug == filterModelId
            }
            if (targetModel == null) {
                _state.update {
                    it.copy(
                        social = it.social.copy(
                            followingFeedItems = emptyList(),
                            followingFeedLoading = false,
                            followingFeedLoadingMore = false,
                            followingFeedError = null,
                            followingFeedPage = 0,
                            followingFeedTotalPages = 1,
                            followingFeedTotalItems = 0,
                            followingSelectedModelName = null,
                            followingFeedHasMore = false,
                            followingFeedNextUrl = null,
                            followingFeedLastHtmlHash = null,
                            followingUsingDirectWebFeed = false
                        )
                    )
                }
                return
            }
            _state.update {
                it.copy(
                    social = it.social.copy(
                        followingFeedItems = emptyList(),
                        followingFeedLoading = true,
                        followingFeedLoadingMore = false,
                        followingFeedError = null,
                        followingFeedPage = 1,
                        followingFeedTotalPages = 1,
                        followingFeedTotalItems = 0,
                        followingSelectedModelName = targetModel.displayName,
                        followingFeedHasMore = false,
                        followingFeedNextUrl = null,
                        followingFeedLastHtmlHash = null,
                        followingUsingDirectWebFeed = false
                    )
                )
            }
            followingFeedJob = viewModelScope.launch {
                val accumulated = ArrayList<VodItem>()
                val seenIds = HashSet<String>()
                var nextUrl: String? = null
                var prevHash: Int? = null
                val maxPages = 25
                for (pageNum in 1..maxPages) {
                    val result = repository.fetchLiveCamRipsModelVideosPage(
                        baseUrl = s.customApiUrl,
                        model = targetModel,
                        page = pageNum,
                        nextPageUrl = nextUrl,
                        previousHtmlHash = prevHash
                    )
                    if (reqSeq != followingFeedRequestSeq ||
                        _state.value.activeSourceId != s.activeSourceId ||
                        _state.value.customApiUrl != s.customApiUrl
                    ) return@launch
                    val res = result.getOrNull()
                    if (res == null) {
                        val err = result.exceptionOrNull()
                        if (pageNum == 1) {
                            if (err is LiveCamRipsSessionRequiredException) {
                                _state.update {
                                    it.copy(
                                        sessionVerificationUrl = err.targetUrl,
                                        social = it.social.copy(
                                            followingFeedLoading = false,
                                            followingFeedLoadingMore = false,
                                            followingFeedError = err.message
                                        )
                                    )
                                }
                            } else {
                                _state.update {
                                    it.copy(
                                        social = it.social.copy(
                                            followingFeedLoading = false,
                                            followingFeedLoadingMore = false,
                                            followingFeedError = err?.message ?: "Không tải được video của ${targetModel.displayName}"
                                        )
                                    )
                                }
                            }
                            return@launch
                        }
                        break
                    }
                    var addedCount = 0
                    res.items.forEach { raw ->
                        if (seenIds.add(raw.id)) {
                            accumulated += raw.copy(
                                sourceId = s.activeSourceId,
                                sourceName = s.activeSourceName,
                                sourceBaseUrl = s.customApiUrl
                            )
                            addedCount++
                        }
                    }
                    if (pageNum > 1 && addedCount == 0) break
                    followingClientAllItems = accumulated.toList()
                    val totalPages = ((accumulated.size + FOLLOWING_GRID_PAGE_SIZE - 1) / FOLLOWING_GRID_PAGE_SIZE).coerceAtLeast(1)
                    val curPage = _state.value.followingFeedPage.coerceIn(1, totalPages)
                    val slice = followingClientAllItems
                        .drop((curPage - 1) * FOLLOWING_GRID_PAGE_SIZE)
                        .take(FOLLOWING_GRID_PAGE_SIZE)
                    val morePagesToCrawl = res.hasMore && pageNum < maxPages
                    _state.update {
                        it.copy(
                            sessionVerificationUrl = null,
                            social = it.social.copy(
                                followingFeedItems = slice,
                                followingFeedLoading = false,
                                followingFeedLoadingMore = morePagesToCrawl,
                                followingFeedError = null,
                                followingFeedPage = curPage,
                                followingFeedTotalPages = totalPages,
                                followingFeedTotalItems = accumulated.size,
                                followingFeedHasMore = curPage < totalPages
                            )
                        )
                    }
                    prevHash = res.htmlHash
                    nextUrl = res.nextPageUrl
                    if (!res.hasMore) break
                }
                if (reqSeq == followingFeedRequestSeq &&
                    _state.value.activeSourceId == s.activeSourceId &&
                    _state.value.customApiUrl == s.customApiUrl
                ) {
                    _state.update { it.copy(
                        social = it.social.copy(
                            followingFeedLoading = false,
                            followingFeedLoadingMore = false
                        )
                    ) }
                }
            }
            return
        }

        // Branch B: Direct Web Following Feed (page-based 16/page with cache)
        val useDirectWebFeed = originFilter != "local" && !effectiveFollowingUrl.isNullOrBlank()
        if (useDirectWebFeed) {
            _state.update {
                it.copy(
                    social = it.social.copy(
                        followingFeedLoading = true,
                        followingFeedLoadingMore = false,
                        followingFeedError = null,
                        followingFeedPage = 1,
                        followingFeedTotalPages = 1,
                        followingFeedTotalItems = 0,
                        followingSelectedModelName = null,
                        followingFeedHasMore = false,
                        followingFeedNextUrl = null,
                        followingFeedLastHtmlHash = null,
                        followingUsingDirectWebFeed = true,
                        discoveredFollowingUrl = effectiveFollowingUrl
                    )
                )
            }
            loadDirectWebFollowingPage(
                reqSeq = reqSeq,
                sourceId = s.activeSourceId,
                sourceName = s.activeSourceName,
                baseUrl = s.customApiUrl,
                followingUrl = effectiveFollowingUrl!!,
                page = 1,
                nextPageUrl = null,
                onModelsDiscovered = onModelsDiscovered
            )
            return
        }

        // Branch C: Local-only models
        if (models.isEmpty()) {
            _state.update {
                it.copy(
                    social = it.social.copy(
                        followingFeedItems = emptyList(),
                        followingFeedLoading = false,
                        followingFeedLoadingMore = false,
                        followingFeedError = null,
                        followingFeedPage = 0,
                        followingFeedTotalPages = 1,
                        followingFeedTotalItems = 0,
                        followingSelectedModelName = null,
                        followingFeedHasMore = false,
                        followingFeedNextUrl = null,
                        followingFeedLastHtmlHash = null,
                        followingUsingDirectWebFeed = false
                    )
                )
            }
            return
        }
        _state.update {
            it.copy(
                social = it.social.copy(
                    followingFeedLoading = true,
                    followingFeedLoadingMore = false,
                    followingFeedError = null,
                    followingUsingDirectWebFeed = false,
                    followingSelectedModelName = null,
                    followingFeedTotalPages = 1,
                    followingFeedTotalItems = 0,
                    followingFeedHasMore = false,
                    followingFeedNextUrl = null,
                    followingFeedLastHtmlHash = null
                )
            )
        }
        followingFeedJob = viewModelScope.launch {
            repository.fetchLiveCamRipsFollowingFeed(s.customApiUrl, models, null).fold(
                onSuccess = { items ->
                    if (reqSeq == followingFeedRequestSeq && _state.value.activeSourceId == s.activeSourceId && _state.value.customApiUrl == s.customApiUrl) {
                        val stamped = items.map {
                            it.copy(sourceId = s.activeSourceId, sourceName = s.activeSourceName, sourceBaseUrl = s.customApiUrl)
                        }
                        followingClientAllItems = stamped
                        val totalPages = ((stamped.size + FOLLOWING_GRID_PAGE_SIZE - 1) / FOLLOWING_GRID_PAGE_SIZE).coerceAtLeast(1)
                        val slice = stamped.take(FOLLOWING_GRID_PAGE_SIZE)
                        _state.update {
                            it.copy(
                                sessionVerificationUrl = null,
                                social = it.social.copy(
                                    followingFeedItems = slice,
                                    followingFeedLoading = false,
                                    followingFeedError = null,
                                    followingFeedPage = 1,
                                    followingFeedTotalPages = totalPages,
                                    followingFeedTotalItems = stamped.size,
                                    followingFeedHasMore = totalPages > 1,
                                    followingFeedNextUrl = null,
                                    followingFeedLastHtmlHash = null
                                )
                            )
                        }
                    }
                },
                onFailure = { err ->
                    if (reqSeq == followingFeedRequestSeq && _state.value.activeSourceId == s.activeSourceId && _state.value.customApiUrl == s.customApiUrl) {
                        if (err is LiveCamRipsSessionRequiredException) {
                            _state.update {
                                it.copy(
                                    sessionVerificationUrl = err.targetUrl,
                                    social = it.social.copy(
                                        followingFeedLoading = false,
                                        followingFeedError = err.message
                                    )
                                )
                            }
                        } else {
                            _state.update {
                                it.copy(
                                    social = it.social.copy(
                                        followingFeedLoading = false,
                                        followingFeedError = err.message ?: "Không tải được feed đang theo dõi"
                                    )
                                )
                            }
                        }
                    }
                }
            )
        }
    }

    private fun loadDirectWebFollowingPage(
        reqSeq: Int,
        sourceId: String,
        sourceName: String,
        baseUrl: String,
        followingUrl: String,
        page: Int,
        nextPageUrl: String?,
        onModelsDiscovered: ((sourceId: String, sourceBaseUrl: String, models: List<VodFollowedModel>) -> Unit)? = null
    ) {
        val safePage = page.coerceAtLeast(1)
        val cached = followingWebPageCache[safePage]
        if (cached != null) {
            val stamped = cached.items.map {
                it.copy(sourceId = sourceId, sourceName = sourceName, sourceBaseUrl = baseUrl)
            }
            _state.update { cur ->
                val canPaginate = cached.hasMore && stamped.isNotEmpty()
                val nextTotal = maxOf(cur.followingFeedTotalPages, if (canPaginate) safePage + 1 else safePage)
                cur.copy(
                    sessionVerificationUrl = null,
                    social = cur.social.copy(
                        followingFeedItems = stamped,
                        followingFeedLoading = false,
                        followingFeedLoadingMore = false,
                        followingFeedError = null,
                        followingFeedPage = safePage,
                        followingFeedTotalPages = nextTotal,
                        followingFeedTotalItems = stamped.size,
                        followingFeedHasMore = canPaginate,
                        followingFeedNextUrl = if (canPaginate) cached.nextPageUrl else null,
                        followingFeedLastHtmlHash = cached.htmlHash,
                        discoveredFollowingUrl = cached.resolvedFollowingUrl ?: cur.discoveredFollowingUrl
                    )
                )
            }
            return
        }
        followingFeedJob = viewModelScope.launch {
            repository.fetchLiveCamRipsWebFollowingPage(
                baseUrl = baseUrl,
                followingUrl = followingUrl,
                page = safePage,
                nextPageUrl = nextPageUrl,
                previousHtmlHash = null
            ).fold(
                onSuccess = { feedPage ->
                    if (reqSeq == followingFeedRequestSeq && _state.value.activeSourceId == sourceId && _state.value.customApiUrl == baseUrl) {
                        val stamped = feedPage.items.map {
                            it.copy(sourceId = sourceId, sourceName = sourceName, sourceBaseUrl = baseUrl)
                        }
                        if (stamped.isNotEmpty()) {
                            followingWebPageCache[safePage] = feedPage
                            if (feedPage.discoveredModels.isNotEmpty()) {
                                onModelsDiscovered?.invoke(sourceId, baseUrl, feedPage.discoveredModels)
                            }
                        }
                        _state.update { cur ->
                            if (stamped.isEmpty() && safePage > 1) {
                                cur.copy(
                                    social = cur.social.copy(
                                        followingFeedLoading = false,
                                        followingFeedLoadingMore = false,
                                        followingFeedHasMore = false,
                                        followingFeedTotalPages = (safePage - 1).coerceAtLeast(1)
                                    )
                                )
                            } else {
                                val canPaginate = feedPage.hasMore && stamped.isNotEmpty()
                                val nextTotal = if (safePage == 1) {
                                    if (canPaginate) 2 else 1
                                } else {
                                    maxOf(cur.followingFeedTotalPages, if (canPaginate) safePage + 1 else safePage)
                                }
                                cur.copy(
                                    sessionVerificationUrl = null,
                                    social = cur.social.copy(
                                        followingFeedItems = stamped,
                                        followingFeedLoading = false,
                                        followingFeedLoadingMore = false,
                                        followingFeedError = null,
                                        followingFeedPage = feedPage.page,
                                        followingFeedTotalPages = nextTotal,
                                        followingFeedTotalItems = stamped.size,
                                        followingFeedHasMore = canPaginate,
                                        followingFeedNextUrl = if (canPaginate) feedPage.nextPageUrl else null,
                                        followingFeedLastHtmlHash = feedPage.htmlHash,
                                        followingUsingDirectWebFeed = true,
                                        discoveredFollowingUrl = feedPage.resolvedFollowingUrl ?: cur.discoveredFollowingUrl,
                                        followingLastScannedPage = maxOf(cur.followingLastScannedPage, feedPage.page),
                                        webFollowLoggedIn = true
                                    )
                                )
                            }
                        }
                    }
                },
                onFailure = { err ->
                    if (reqSeq == followingFeedRequestSeq && _state.value.activeSourceId == sourceId && _state.value.customApiUrl == baseUrl) {
                        if (err is LiveCamRipsSessionRequiredException) {
                            _state.update {
                                it.copy(
                                    sessionVerificationUrl = err.targetUrl,
                                    social = it.social.copy(
                                        followingFeedLoading = false,
                                        followingFeedLoadingMore = false,
                                        followingFeedError = err.message
                                    )
                                )
                            }
                        } else {
                            _state.update {
                                it.copy(
                                    social = it.social.copy(
                                        followingFeedLoading = false,
                                        followingFeedLoadingMore = false,
                                        followingFeedError = if (safePage == 1) (err.message ?: "Không tải được feed đang theo dõi") else it.followingFeedError
                                    )
                                )
                            }
                        }
                    }
                }
            )
        }
    }

    fun selectFollowingFeedPage(
        page: Int,
        savedWebFollowingUrl: String = "",
        onModelsDiscovered: ((sourceId: String, sourceBaseUrl: String, models: List<VodFollowedModel>) -> Unit)? = null
    ) {
        val s = _state.value
        if (!s.isHtmlNativeSource) return
        val safePage = page.coerceAtLeast(1)
        if (!s.followingUsingDirectWebFeed) {
            if (followingClientAllItems.isEmpty()) return
            val totalPages = ((followingClientAllItems.size + FOLLOWING_GRID_PAGE_SIZE - 1) / FOLLOWING_GRID_PAGE_SIZE).coerceAtLeast(1)
            val clamped = safePage.coerceIn(1, totalPages)
            val slice = followingClientAllItems
                .drop((clamped - 1) * FOLLOWING_GRID_PAGE_SIZE)
                .take(FOLLOWING_GRID_PAGE_SIZE)
            _state.update {
                it.copy(
                    social = it.social.copy(
                        followingFeedItems = slice,
                        followingFeedPage = clamped,
                        followingFeedTotalPages = totalPages,
                        followingFeedTotalItems = followingClientAllItems.size,
                        followingFeedHasMore = clamped < totalPages
                    )
                )
            }
            return
        }
        val validDiscovered = s.discoveredFollowingUrl?.takeIf { VodLiveCamRipsAdapter.isFollowingPageUrl(it) }
        val validSaved = savedWebFollowingUrl.takeIf { VodLiveCamRipsAdapter.isFollowingPageUrl(it) }
        val effectiveFollowingUrl = validDiscovered ?: validSaved ?: return
        if (safePage == s.followingFeedPage && followingWebPageCache.containsKey(safePage)) return
        val reqSeq = followingFeedRequestSeq
        if (!followingWebPageCache.containsKey(safePage)) {
            followingFeedJob?.cancel()
            _state.update { it.copy(
                social = it.social.copy(
                    followingFeedLoadingMore = true
                )
            ) }
        }
        loadDirectWebFollowingPage(
            reqSeq = reqSeq,
            sourceId = s.activeSourceId,
            sourceName = s.activeSourceName,
            baseUrl = s.customApiUrl,
            followingUrl = effectiveFollowingUrl,
            page = safePage,
            nextPageUrl = if (safePage == s.followingFeedPage + 1) s.followingFeedNextUrl else null,
            onModelsDiscovered = onModelsDiscovered
        )
    }

    fun loadMoreFollowingFeed(
        savedWebFollowingUrl: String = "",
        onModelsDiscovered: ((sourceId: String, sourceBaseUrl: String, models: List<VodFollowedModel>) -> Unit)? = null
    ) {
        val s = _state.value
        if (!s.isHtmlNativeSource || !s.followingUsingDirectWebFeed || s.followingFeedLoadingMore || !s.followingFeedHasMore) return
        selectFollowingFeedPage(
            page = (s.followingFeedPage + 1).coerceAtLeast(2),
            savedWebFollowingUrl = savedWebFollowingUrl,
            onModelsDiscovered = onModelsDiscovered
        )
    }

    fun scanMoreFollowingModels(
        savedWebFollowingUrl: String = "",
        batchSize: Int = 5,
        onModelsDiscovered: (sourceId: String, sourceBaseUrl: String, models: List<VodFollowedModel>) -> Unit
    ) {
        val s = _state.value
        if (!s.isHtmlNativeSource || s.followingScanningBatch) return
        val effectiveFollowingUrl = s.discoveredFollowingUrl?.takeIf { it.isNotBlank() }
            ?: savedWebFollowingUrl.takeIf { it.isNotBlank() }
            ?: return
        val startPage = (s.followingLastScannedPage + 1).coerceAtLeast(2)
        _state.update { it.copy(
            social = it.social.copy(
                followingScanningBatch = true
            )
        ) }
        viewModelScope.launch {
            repository.scanLiveCamRipsFollowingBatch(
                baseUrl = s.customApiUrl,
                followingUrl = effectiveFollowingUrl,
                startPage = startPage,
                batchSize = batchSize
            ).fold(
                onSuccess = { (models, lastPage) ->
                    if (_state.value.activeSourceId != s.activeSourceId || _state.value.customApiUrl != s.customApiUrl) {
                        return@fold
                    }
                    if (models.isNotEmpty()) {
                        onModelsDiscovered(s.activeSourceId, s.customApiUrl, models)
                    }
                    _state.update {
                        it.copy(
                            sessionVerificationUrl = null,
                            social = it.social.copy(
                                followingScanningBatch = false,
                                followingLastScannedPage = maxOf(it.followingLastScannedPage, lastPage),
                                webFollowStatusNote = if (models.isNotEmpty()) {
                                "Đã quét tới trang $lastPage (+${models.size} model gặp)."
                            } else {
                                "Đã quét tới trang $lastPage (hết trang)."
                            }
                            )
                        )
                    }
                },
                onFailure = { err ->
                    if (_state.value.activeSourceId != s.activeSourceId || _state.value.customApiUrl != s.customApiUrl) {
                        return@fold
                    }
                    if (err is LiveCamRipsSessionRequiredException) {
                        _state.update { it.copy(
                            sessionVerificationUrl = err.targetUrl,
                            social = it.social.copy(
                                followingScanningBatch = false
                            )
                        ) }
                    } else {
                        _state.update { it.copy(
                            social = it.social.copy(
                                followingScanningBatch = false
                            )
                        ) }
                    }
                }
            )
        }
    }

    fun syncWebFollowedModels(
        customFollowingUrl: String? = null,
        capturedHtml: String? = null,
        capturedPageUrl: String? = null,
        onFollowingUrlFound: ((String) -> Unit)? = null,
        onMerged: (sourceId: String, sourceBaseUrl: String, models: List<VodFollowedModel>) -> Unit
    ) {
        val s = _state.value
        if (s.pimpBunnyFilter.enabled && s.customApiUrl.isNotBlank() && !s.webFollowSyncing) {
            _state.update { it.copy(
                social = it.social.copy(
                    webFollowSyncing = true,
                    webFollowStatusNote = null
                )
            ) }
            viewModelScope.launch {
                val res = repository.syncPimpBunnyAccount(
                    baseUrl = s.customApiUrl,
                    capturedHtml = capturedHtml,
                    capturedPageUrl = capturedPageUrl
                )
                if (_state.value.activeSourceId != s.activeSourceId || _state.value.customApiUrl != s.customApiUrl) {
                    return@launch
                }
                if (res.loggedIn && res.subscribedModels.isNotEmpty()) {
                    onMerged(s.activeSourceId, s.customApiUrl, res.subscribedModels)
                }
                val stampedVideos = res.subscriptionVideos.map {
                    it.copy(
                        sourceId = s.activeSourceId,
                        sourceName = s.activeSourceName,
                        sourceBaseUrl = s.customApiUrl
                    )
                }
                _state.update { cur ->
                    cur.copy(
                        pimpBunnyFilter = cur.pimpBunnyFilter.copy(
                            accountUsername = res.username.ifBlank { cur.pimpBunnyFilter.accountUsername },
                            accountUserId = res.userId.ifBlank { cur.pimpBunnyFilter.accountUserId },
                            accountPlaylists = if (res.playlists.isNotEmpty()) res.playlists else cur.pimpBunnyFilter.accountPlaylists
                        ),
                        social = cur.social.copy(
                            webFollowSyncing = false,
                            webFollowLoggedIn = res.loggedIn,
                            webFollowStatusNote = res.message,
                            followingFeedItems = if (stampedVideos.isNotEmpty()) stampedVideos else cur.followingFeedItems,
                            followingFeedTotalItems = if (stampedVideos.isNotEmpty()) stampedVideos.size else cur.followingFeedTotalItems
                        )
                    )
                }
            }
            return
        }
        if (s.stripchatFilter.enabled && s.customApiUrl.isNotBlank() && !s.webFollowSyncing) {
            _state.update { it.copy(
                social = it.social.copy(
                    webFollowSyncing = true,
                    webFollowStatusNote = null
                )
            ) }
            viewModelScope.launch {
                val res = repository.syncStripchatWebFollowing(
                    baseUrl = s.customApiUrl,
                    capturedHtml = capturedHtml,
                    capturedPageUrl = capturedPageUrl
                )
                if (_state.value.activeSourceId != s.activeSourceId || _state.value.customApiUrl != s.customApiUrl) {
                    return@launch
                }
                res.discoveredFollowingUrl?.takeIf { it.isNotBlank() }?.let { foundUrl ->
                    onFollowingUrlFound?.invoke(foundUrl)
                }
                if (res.loggedIn && res.models.isNotEmpty()) {
                    onMerged(s.activeSourceId, s.customApiUrl, res.models)
                }
                val parsedAcct = Regex("@([a-zA-Z0-9._-]+)").find(res.message)?.groupValues?.getOrNull(1).orEmpty()
                _state.update { cur ->
                    cur.copy(
                        stripchatFilter = if (parsedAcct.isNotBlank()) {
                            cur.stripchatFilter.copy(accountUsername = parsedAcct)
                        } else {
                            cur.stripchatFilter
                        },
                        social = cur.social.copy(
                            webFollowSyncing = false,
                            webFollowLoggedIn = res.loggedIn,
                            webFollowStatusNote = res.message,
                            discoveredFollowingUrl = res.discoveredFollowingUrl ?: cur.discoveredFollowingUrl
                        )
                    )
                }
            }
            return
        }
        if (!s.isHtmlNativeSource || s.customApiUrl.isBlank() || s.webFollowSyncing) return
        _state.update { it.copy(
            social = it.social.copy(
                webFollowSyncing = true,
                webFollowStatusNote = null
            )
        ) }
        viewModelScope.launch {
            val res = repository.syncLiveCamRipsWebFollowing(
                baseUrl = s.customApiUrl,
                customFollowingUrl = customFollowingUrl ?: s.discoveredFollowingUrl,
                capturedHtml = capturedHtml,
                capturedPageUrl = capturedPageUrl
            )
            if (_state.value.activeSourceId != s.activeSourceId || _state.value.customApiUrl != s.customApiUrl) {
                return@launch
            }
            if (res.sessionRequiredUrl != null) {
                _state.update {
                    it.copy(
                        sessionVerificationUrl = res.sessionRequiredUrl,
                        social = it.social.copy(
                            webFollowSyncing = false,
                            webFollowLoggedIn = res.loggedIn,
                            webFollowStatusNote = res.message,
                            discoveredFollowingUrl = res.discoveredFollowingUrl ?: it.discoveredFollowingUrl
                        )
                    )
                }
                return@launch
            }
            res.discoveredFollowingUrl?.takeIf { it.isNotBlank() }?.let { foundUrl ->
                onFollowingUrlFound?.invoke(foundUrl)
            }
            if (res.loggedIn && res.models.isNotEmpty()) {
                followingWebPageCache.clear()
                onMerged(s.activeSourceId, s.customApiUrl, res.models)
            }
            _state.update {
                it.copy(
                    social = it.social.copy(
                        webFollowSyncing = false,
                        webFollowLoggedIn = res.loggedIn,
                        webFollowStatusNote = res.message,
                        discoveredFollowingUrl = res.discoveredFollowingUrl ?: it.discoveredFollowingUrl
                    )
                )
            }
        }
    }

    fun searchModelsByName(query: String) {
        val s = _state.value
        val clean = query.trim()
        if (!s.isHtmlNativeSource || s.customApiUrl.isBlank()) return
        if (clean.isEmpty()) {
            clearModelSearch()
            return
        }
        modelSearchJob?.cancel()
        _state.update {
            it.copy(
                social = it.social.copy(
                    modelSearchQuery = clean,
                    modelSearchResults = emptyList(),
                    modelSearchLoading = true,
                    modelSearchError = null
                )
            )
        }
        modelSearchJob = viewModelScope.launch {
            val result = repository.searchLiveCamRipsModels(s.customApiUrl, clean)
            if (_state.value.activeSourceId != s.activeSourceId ||
                _state.value.customApiUrl != s.customApiUrl ||
                _state.value.modelSearchQuery != clean
            ) return@launch
            result.fold(
                onSuccess = { models ->
                    val stamped = models.map {
                        it.copy(sourceId = s.activeSourceId, sourceBaseUrl = s.customApiUrl)
                    }
                    _state.update {
                        it.copy(
                            sessionVerificationUrl = null,
                            social = it.social.copy(
                                modelSearchResults = stamped,
                                modelSearchLoading = false,
                                modelSearchError = if (stamped.isEmpty()) "Không tìm thấy model \"$clean\"" else null
                            )
                        )
                    }
                },
                onFailure = { err ->
                    if (err is LiveCamRipsSessionRequiredException) {
                        _state.update {
                            it.copy(
                                sessionVerificationUrl = err.targetUrl,
                                social = it.social.copy(
                                    modelSearchLoading = false,
                                    modelSearchError = err.message
                                )
                            )
                        }
                    } else {
                        _state.update {
                            it.copy(
                                social = it.social.copy(
                                    modelSearchLoading = false,
                                    modelSearchError = err.message ?: "Không tìm được model \"$clean\""
                                )
                            )
                        }
                    }
                }
            )
        }
    }

    fun clearModelSearch() {
        modelSearchJob?.cancel()
        _state.update {
            it.copy(
                social = it.social.copy(
                    modelSearchQuery = "",
                    modelSearchResults = emptyList(),
                    modelSearchLoading = false,
                    modelSearchError = null
                )
            )
        }
    }

    fun clearGeneralSearchMatchedModels() {
        _state.update { it.copy(
            social = it.social.copy(
                generalSearchMatchedModels = emptyList()
            )
        ) }
    }

    fun syncWebFollowAction(model: VodFollowedModel, follow: Boolean) {
        val s = _state.value
        if (s.pimpBunnyFilter.enabled && s.webFollowLoggedIn && s.customApiUrl.isNotBlank() && model.modelId.isNotBlank()) {
            viewModelScope.launch {
                repository.togglePimpBunnyWebSubscribe(s.customApiUrl, model.modelId, follow)
            }
            return
        }
        if (!s.isHtmlNativeSource || !s.webFollowLoggedIn || s.customApiUrl.isBlank()) return
        if (model.modelId.isBlank()) return
        viewModelScope.launch {
            repository.toggleLiveCamRipsWebFollow(s.customApiUrl, model.modelId, model.slug, follow)
        }
    }

    fun selectCountry(countrySlug: String) {
        val next = countrySlug.trim().ifBlank { "all" }
        if (_state.value.selectedCountrySlug == next) return
        _state.value = _state.value.copy(
            selectedCountrySlug = next,
            items = emptyList(),
            page = 0
        )
        refresh()
    }

    fun selectYear(year: String) {
        val next = year.trim().ifBlank { "all" }
        if (_state.value.selectedYear == next) return
        _state.value = _state.value.copy(
            selectedYear = next,
            items = emptyList(),
            page = 0
        )
        refresh()
    }

    fun applyFilters(categoryId: String, countrySlug: String, year: String) {
        val nextCat = categoryId.trim().ifBlank { "all" }
        val nextCountry = countrySlug.trim().ifBlank { "all" }
        val nextYear = year.trim().ifBlank { "all" }
        val cur = _state.value
        if (cur.selectedCategoryId == nextCat &&
            cur.selectedCountrySlug == nextCountry &&
            cur.selectedYear == nextYear
        ) return
        _state.value = cur.copy(
            selectedCategoryId = nextCat,
            selectedCountrySlug = nextCountry,
            selectedYear = nextYear,
            items = emptyList(),
            page = 0
        )
        refresh()
    }

    fun resetFilters() {
        val cur = _state.value
        if (!cur.hasActiveFilters) return
        val needServerReload = cur.selectedCountrySlug != "all" ||
            cur.selectedYear != "all" ||
            cur.videoLibraryFilter.hasActiveExtraFilters ||
            cur.stripchatFilter.hasActiveExtraFilters ||
            cur.pimpBunnyFilter.hasActiveExtraFilters
        _state.value = cur.copy(
            selectedCountrySlug = "all",
            selectedYear = "all",
            videoLibraryFilter = cur.videoLibraryFilter.clearSelections(),
            stripchatFilter = cur.stripchatFilter.clearSelections(),
            pimpBunnyFilter = cur.pimpBunnyFilter.clearSelections(),
            capabilityFilter = VodCapabilityFilter(),
            items = if (needServerReload) emptyList() else cur.items,
            page = if (needServerReload) 0 else cur.page
        )
        if (needServerReload) {
            refresh()
        }
    }

    fun updateCapabilityFilter(next: VodCapabilityFilter) {
        if (_state.value.capabilityFilter == next) return
        _state.update { it.copy(capabilityFilter = next) }
    }

    fun toggleCapability(flag: String) {
        _state.update { it.copy(capabilityFilter = it.capabilityFilter.toggle(flag)) }
    }

    fun buildCurrentPinnedShelf(customLabel: String = ""): VodPinnedFilterShelf {
        val cur = _state.value
        val catLabel = cur.categories.firstOrNull { it.id == cur.selectedCategoryId }?.name.orEmpty()
        val countryLabel = if (cur.selectedCountrySlug == "all") "" else cur.selectedCountryLabel
        val extras = buildList {
            if (cur.pimpBunnyFilter.enabled && cur.pimpBunnyFilter.selectedModelCategorySlugs.isNotEmpty()) {
                add("${cur.pimpBunnyFilter.selectedModelCategorySlugs.size} tiêu chí")
            }
            if (cur.pimpBunnyFilter.enabled && cur.pimpBunnyFilter.duration != VodPimpBunnyDuration.ANY) {
                add(cur.pimpBunnyFilter.duration.label)
            }
            if (cur.videoLibraryFilter.enabled && cur.videoLibraryFilter.sort != VodVideoLibrarySort.LATEST) {
                add(cur.videoLibraryFilter.sort.label)
            }
        }
        val label = customLabel.trim().ifBlank {
            VodTasteEngine.buildDefaultShelfLabel(catLabel, countryLabel, cur.selectedYear, cur.capabilityFilter, extras)
        }
        return VodPinnedFilterShelf(
            id = "shelf_${System.currentTimeMillis()}_${cur.selectedCategoryId.hashCode()}",
            label = label,
            sourceId = cur.activeSourceId,
            sourceName = cur.activeSourceName,
            categoryId = cur.selectedCategoryId,
            categoryLabel = if (cur.selectedCategoryId == "all") "" else catLabel,
            countrySlug = cur.selectedCountrySlug,
            countryLabel = countryLabel,
            year = cur.selectedYear,
            only4k = cur.capabilityFilter.only4k,
            exoOnly = cur.capabilityFilter.exoOnly,
            vietsubOnly = cur.capabilityFilter.vietsubOnly,
            hideWatched = cur.capabilityFilter.hideWatched,
            pbSortId = if (cur.pimpBunnyFilter.enabled) cur.pimpBunnyFilter.sort.id else "",
            pbDurationId = if (cur.pimpBunnyFilter.enabled) cur.pimpBunnyFilter.duration.id else "",
            pbModelCatSlugs = if (cur.pimpBunnyFilter.enabled) cur.pimpBunnyFilter.selectedModelCategorySlugs else emptyList(),
            pbModelCatLabels = if (cur.pimpBunnyFilter.enabled) cur.pimpBunnyFilter.selectedModelCategoryLabels else emptyMap(),
            vlSortId = if (cur.videoLibraryFilter.enabled) cur.videoLibraryFilter.sort.id else "",
            createdAtMs = System.currentTimeMillis()
        )
    }

    fun applyPinnedFilterShelf(shelf: VodPinnedFilterShelf) {
        val cur = _state.value
        val nextPb = if (cur.pimpBunnyFilter.enabled) {
            cur.pimpBunnyFilter.copy(
                sort = VodPimpBunnySort.entries.firstOrNull { it.id == shelf.pbSortId } ?: VodPimpBunnySort.LATEST,
                duration = VodPimpBunnyDuration.entries.firstOrNull { it.id == shelf.pbDurationId } ?: VodPimpBunnyDuration.ANY,
                selectedModelCategorySlugs = shelf.pbModelCatSlugs,
                selectedModelCategoryLabels = shelf.pbModelCatLabels
            )
        } else cur.pimpBunnyFilter
        val nextVl = if (cur.videoLibraryFilter.enabled) {
            cur.videoLibraryFilter.copy(
                only4k = shelf.only4k,
                sort = VodVideoLibrarySort.entries.firstOrNull { it.id == shelf.vlSortId } ?: VodVideoLibrarySort.LATEST
            )
        } else cur.videoLibraryFilter
        val nextCat = shelf.categoryId.ifBlank { "all" }
        val nextCountry = shelf.countrySlug.ifBlank { "all" }
        val nextYear = shelf.year.ifBlank { "all" }
        val serverChanged = cur.selectedCategoryId != nextCat ||
            cur.selectedCountrySlug != nextCountry ||
            cur.selectedYear != nextYear ||
            cur.keyword.isNotBlank() ||
            cur.activeTagFilter != null ||
            cur.activeModelFilter != null ||
            nextPb != cur.pimpBunnyFilter ||
            nextVl != cur.videoLibraryFilter
        _state.value = cur.copy(
            selectedCategoryId = nextCat,
            selectedCountrySlug = nextCountry,
            selectedYear = nextYear,
            keyword = "",
            activeTagFilter = null,
            activeModelFilter = null,
            activeWebsiteFilter = null,
            capabilityFilter = shelf.toCapabilityFilter(),
            pimpBunnyFilter = nextPb,
            videoLibraryFilter = nextVl,
            items = if (serverChanged) emptyList() else cur.items,
            page = if (serverChanged) 0 else cur.page
        )
        if (serverChanged) {
            refresh()
        }
    }

    private fun loadPimpBunnyPopularTags(sourceId: String, baseUrl: String) {
        pbTagsJob?.cancel()
        pbTagsJob = viewModelScope.launch {
            val tags = repository.fetchPimpBunnyPopularTags(baseUrl)
            _state.update { cur ->
                if (cur.activeSourceId != sourceId || !cur.pimpBunnyFilter.enabled) cur
                else cur.copy(pimpBunnyFilter = cur.pimpBunnyFilter.copy(popularTags = tags))
            }
        }
    }

    fun loadPimpBunnyModelCategoryGroups(
        sourceId: String = _state.value.activeSourceId,
        baseUrl: String = _state.value.customApiUrl,
        forceRefresh: Boolean = false
    ) {
        if (baseUrl.isBlank() || !_state.value.pimpBunnyFilter.enabled) return
        pbModelCatsJob?.cancel()
        _state.update {
            it.copy(pimpBunnyFilter = it.pimpBunnyFilter.copy(modelCategoryGroupsLoading = true))
        }
        pbModelCatsJob = viewModelScope.launch {
            val res = repository.fetchPimpBunnyModelCategoryGroups(baseUrl, forceRefresh)
            _state.update { cur ->
                if (cur.activeSourceId != sourceId || !cur.pimpBunnyFilter.enabled) cur
                else cur.copy(
                    pimpBunnyFilter = cur.pimpBunnyFilter.copy(
                        modelCategoryGroups = res.groups,
                        modelCategoryGroupsLoading = false,
                        modelCategoryGroupsLiveLoaded = res.fromLive
                    )
                )
            }
        }
    }

    fun loadPimpBunnyModels(
        modelType: VodPimpBunnyModelType = _state.value.pimpBunnyFilter.modelType,
        page: Int = 1,
        categorySlugs: List<String> = _state.value.pimpBunnyFilter.selectedModelCategorySlugs,
        modelSort: VodPimpBunnyModelSort = _state.value.pimpBunnyFilter.modelSort
    ) {
        val cur = _state.value
        if (!cur.pimpBunnyFilter.enabled || cur.customApiUrl.isBlank()) return
        val safePage = page.coerceAtLeast(1)
        val cleanSlugs = categorySlugs
            .map { it.trim().lowercase() }
            .filter { it.isNotBlank() }
            .distinct()
            .take(VodPimpBunnyAdapter.MAX_MODEL_CATEGORIES)
        pbModelsJob?.cancel()
        _state.update {
            it.copy(
                pimpBunnyFilter = it.pimpBunnyFilter.copy(
                    modelType = modelType,
                    modelSort = modelSort,
                    modelsPage = safePage,
                    modelsLoading = true
                )
            )
        }
        val srcId = cur.activeSourceId
        val srcUrl = cur.customApiUrl
        pbModelsJob = viewModelScope.launch {
            val modelsPage = repository.fetchPimpBunnyModelsPage(srcUrl, modelType, safePage, cleanSlugs, modelSort)
            _state.update { st ->
                if (st.activeSourceId != srcId || !st.pimpBunnyFilter.enabled) st
                else st.copy(
                    pimpBunnyFilter = st.pimpBunnyFilter.copy(
                        models = modelsPage.models,
                        modelsPage = modelsPage.page,
                        modelsPageCount = maxOf(modelsPage.pageCount, modelsPage.page),
                        modelsLoading = false
                    )
                )
            }
        }
    }

    fun selectPimpBunnyModelsPage(page: Int) {
        val cur = _state.value
        if (!cur.pimpBunnyFilter.enabled) return
        val safePage = page.coerceAtLeast(1)
        loadPimpBunnyModels(
            modelType = cur.pimpBunnyFilter.modelType,
            page = safePage,
            categorySlugs = cur.pimpBunnyFilter.selectedModelCategorySlugs,
            modelSort = cur.pimpBunnyFilter.modelSort
        )
    }

    fun searchPimpBunnyModels(query: String) {
        val cur = _state.value
        if (!cur.pimpBunnyFilter.enabled || cur.customApiUrl.isBlank()) return
        val q = query.trim()
        pbModelSearchJob?.cancel()
        _state.update {
            it.copy(
                pimpBunnyFilter = it.pimpBunnyFilter.copy(
                    modelSearchQuery = query,
                    modelSearching = q.length >= 2,
                    modelSearchResults = if (q.isEmpty()) emptyList() else it.pimpBunnyFilter.modelSearchResults
                )
            )
        }
        if (q.length < 2) return
        val srcId = cur.activeSourceId
        val srcUrl = cur.customApiUrl
        pbModelSearchJob = viewModelScope.launch {
            delay(320L)
            val list = repository.searchPimpBunnyModels(srcUrl, q)
            _state.update { st ->
                if (st.activeSourceId != srcId || st.pimpBunnyFilter.modelSearchQuery.trim() != q) st
                else st.copy(pimpBunnyFilter = st.pimpBunnyFilter.copy(modelSearchResults = list, modelSearching = false))
            }
        }
    }

    fun selectPimpBunnySort(sort: VodPimpBunnySort) {
        val cur = _state.value
        if (!cur.pimpBunnyFilter.enabled || cur.pimpBunnyFilter.sort == sort) return
        _state.value = cur.copy(pimpBunnyFilter = cur.pimpBunnyFilter.copy(sort = sort), items = emptyList(), page = 0)
        refresh()
    }

    fun selectPimpBunnyDuration(duration: VodPimpBunnyDuration) {
        val cur = _state.value
        if (!cur.pimpBunnyFilter.enabled || cur.pimpBunnyFilter.duration == duration) return
        _state.value = cur.copy(pimpBunnyFilter = cur.pimpBunnyFilter.copy(duration = duration), items = emptyList(), page = 0)
        refresh()
    }

    fun selectPimpBunnyModel(modelPath: String, modelName: String) {
        val cur = _state.value
        if (!cur.pimpBunnyFilter.enabled || modelPath.isBlank()) return
        _state.value = cur.copy(
            pimpBunnyFilter = cur.pimpBunnyFilter.copy(
                selectedModelPath = modelPath.trim(),
                selectedModelName = modelName.trim().ifBlank { modelPath.trim('/').substringAfterLast('/') },
                selectedTagSlug = "",
                selectedTagLabel = ""
            ),
            keyword = "",
            detail = null,
            items = emptyList(),
            page = 0,
            error = null
        )
        refresh()
    }

    fun selectPimpBunnyTag(slug: String, label: String) {
        val cur = _state.value
        if (!cur.pimpBunnyFilter.enabled || slug.isBlank()) return
        _state.value = cur.copy(
            pimpBunnyFilter = cur.pimpBunnyFilter.copy(
                selectedTagSlug = slug.trim().lowercase(),
                selectedTagLabel = label.trim().ifBlank { slug.trim() },
                selectedModelPath = "",
                selectedModelName = ""
            ),
            keyword = "",
            detail = null,
            items = emptyList(),
            page = 0,
            error = null
        )
        refresh()
    }

    fun clearPimpBunnyExtraFilter(kind: String) {
        val cur = _state.value
        val pb = cur.pimpBunnyFilter
        val next = when {
            kind == "model" -> pb.copy(selectedModelPath = "", selectedModelName = "")
            kind == "tag" -> pb.copy(selectedTagSlug = "", selectedTagLabel = "")
            kind == "duration" -> pb.copy(duration = VodPimpBunnyDuration.ANY)
            kind == "model_categories" -> pb.copy(
                selectedModelCategorySlugs = emptyList(),
                selectedModelCategoryLabels = emptyMap(),
                modelsPage = 1
            )
            kind.startsWith("model_category:") -> {
                val slug = kind.removePrefix("model_category:").trim().lowercase()
                pb.copy(
                    selectedModelCategorySlugs = pb.selectedModelCategorySlugs.filterNot { it == slug },
                    selectedModelCategoryLabels = pb.selectedModelCategoryLabels - slug,
                    modelsPage = 1
                )
            }
            else -> pb.clearSelections()
        }
        if (next == pb) return
        _state.value = cur.copy(pimpBunnyFilter = next, items = emptyList(), page = 0)
        if (next.selectedModelCategorySlugs != pb.selectedModelCategorySlugs) {
            loadPimpBunnyModels(
                modelType = next.modelType,
                page = 1,
                categorySlugs = next.selectedModelCategorySlugs,
                modelSort = next.modelSort
            )
        }
        refresh()
    }

    fun applyPimpBunnyFilters(
        categoryId: String,
        sort: VodPimpBunnySort,
        duration: VodPimpBunnyDuration,
        modelPath: String,
        modelName: String,
        tagSlug: String,
        tagLabel: String,
        modelCategorySlugs: List<String> = emptyList(),
        modelCategoryLabels: Map<String, String> = emptyMap(),
        modelSort: VodPimpBunnyModelSort = _state.value.pimpBunnyFilter.modelSort
    ) {
        val cur = _state.value
        if (!cur.pimpBunnyFilter.enabled) return
        val prevSlugs = cur.pimpBunnyFilter.selectedModelCategorySlugs
        val cleanSlugs = modelCategorySlugs
            .map { it.trim().lowercase() }
            .filter { it.isNotBlank() }
            .distinct()
            .take(VodPimpBunnyAdapter.MAX_MODEL_CATEGORIES)
        val cleanLabels = modelCategoryLabels.filterKeys { it in cleanSlugs }
        _state.value = cur.copy(
            selectedCategoryId = categoryId.trim().ifBlank { "all" },
            pimpBunnyFilter = cur.pimpBunnyFilter.copy(
                sort = sort,
                duration = duration,
                selectedModelPath = modelPath.trim(),
                selectedModelName = modelName.trim(),
                selectedTagSlug = tagSlug.trim().lowercase(),
                selectedTagLabel = tagLabel.trim(),
                selectedModelCategorySlugs = cleanSlugs,
                selectedModelCategoryLabels = cleanLabels,
                modelSort = modelSort,
                modelsPage = if (cleanSlugs != prevSlugs) 1 else cur.pimpBunnyFilter.modelsPage
            ),
            keyword = "",
            items = emptyList(),
            page = 0,
            error = null
        )
        if (cleanSlugs != prevSlugs) {
            loadPimpBunnyModels(
                modelType = cur.pimpBunnyFilter.modelType,
                page = 1,
                categorySlugs = cleanSlugs,
                modelSort = modelSort
            )
        }
        refresh()
    }

    fun selectPimpBunnyAccountTab(tab: String, models: List<VodFollowedModel>) {
        val cur = _state.value
        if (!cur.pimpBunnyFilter.enabled) return
        _state.value = cur.copy(pimpBunnyFilter = cur.pimpBunnyFilter.copy(selectedAccountTab = tab))
        loadFollowingFeed(models = models)
    }

    private fun loadStripchatFilterGroups(sourceId: String, baseUrl: String, primaryTag: String) {
        stripchatFilterJob?.cancel()
        _state.update { it.copy(stripchatFilter = it.stripchatFilter.copy(loadingFilters = true)) }
        stripchatFilterJob = viewModelScope.launch {
            val groups = repository.fetchStripchatFilterGroups(baseUrl, primaryTag)
            _state.update { cur ->
                if (cur.activeSourceId != sourceId || !cur.stripchatFilter.enabled) cur
                else cur.copy(
                    stripchatFilter = cur.stripchatFilter.copy(
                        tagGroups = groups,
                        loadingFilters = false
                    )
                )
            }
        }
    }

    fun selectStripchatTag(slug: String, label: String) {
        val cur = _state.value
        if (!cur.stripchatFilter.enabled) return
        val cleanSlug = slug.trim().lowercase()
        _state.value = cur.copy(
            stripchatFilter = cur.stripchatFilter.copy(
                selectedTagSlug = cleanSlug,
                selectedTagLabel = label.trim().ifBlank { cleanSlug }
            ),
            keyword = "",
            detail = null,
            items = emptyList(),
            page = 0,
            error = null
        )
        refresh()
    }

    fun clearStripchatTagFilter() {
        val cur = _state.value
        if (!cur.stripchatFilter.enabled || cur.stripchatFilter.selectedTagSlug.isBlank()) return
        _state.value = cur.copy(
            stripchatFilter = cur.stripchatFilter.copy(selectedTagSlug = "", selectedTagLabel = ""),
            items = emptyList(),
            page = 0
        )
        refresh()
    }

    fun toggleStripchatOnlyHd() {
        val cur = _state.value
        if (!cur.stripchatFilter.enabled) return
        _state.value = cur.copy(
            stripchatFilter = cur.stripchatFilter.copy(onlyHd = !cur.stripchatFilter.onlyHd),
            items = emptyList(),
            page = 0
        )
        refresh()
    }

    fun toggleStripchatOnlyPublic() {
        val cur = _state.value
        if (!cur.stripchatFilter.enabled) return
        _state.value = cur.copy(
            stripchatFilter = cur.stripchatFilter.copy(onlyPublic = !cur.stripchatFilter.onlyPublic),
            items = emptyList(),
            page = 0
        )
        refresh()
    }

    fun selectStripchatSort(sort: VodStripchatSort) {
        val cur = _state.value
        if (!cur.stripchatFilter.enabled || cur.stripchatFilter.sort == sort) return
        _state.value = cur.copy(
            stripchatFilter = cur.stripchatFilter.copy(sort = sort),
            items = emptyList(),
            page = 0
        )
        refresh()
    }

    fun applyStripchatFilters(
        primaryTag: String,
        tagSlug: String,
        tagLabel: String,
        countrySlug: String,
        onlyHd: Boolean,
        onlyPublic: Boolean,
        sort: VodStripchatSort
    ) {
        val cur = _state.value
        if (!cur.stripchatFilter.enabled) return
        val normPrimary = VodStripchatAdapter.normalizePrimaryTag(primaryTag)
        val catId = when (normPrimary) {
            "couples" -> "sc:couples"
            "trans" -> "sc:trans"
            "men" -> "sc:men"
            else -> "all"
        }
        val prevPrimary = cur.stripchatFilter.primaryTag
        _state.value = cur.copy(
            selectedCategoryId = catId,
            selectedCountrySlug = countrySlug.trim().ifBlank { "all" },
            stripchatFilter = cur.stripchatFilter.copy(
                primaryTag = normPrimary,
                selectedTagSlug = tagSlug.trim().lowercase(),
                selectedTagLabel = tagLabel.trim(),
                onlyHd = onlyHd,
                onlyPublic = onlyPublic,
                sort = sort
            ),
            keyword = "",
            items = emptyList(),
            page = 0,
            error = null
        )
        if (normPrimary != prevPrimary) {
            loadStripchatFilterGroups(cur.activeSourceId, cur.customApiUrl, normPrimary)
        }
        refresh()
    }

    private fun loadVideoLibraryFacets(sourceId: String, baseUrl: String) {
        videoLibFacetJob?.cancel()
        _state.update { it.copy(videoLibraryFilter = it.videoLibraryFilter.copy(facetLoading = true)) }
        videoLibFacetJob = viewModelScope.launch {
            val (actors, channels, networks) = repository.fetchVideoLibraryFacets(baseUrl)
            _state.update { cur ->
                if (cur.activeSourceId != sourceId || !cur.videoLibraryFilter.enabled) cur
                else cur.copy(
                    videoLibraryFilter = cur.videoLibraryFilter.copy(
                        actors = actors,
                        channels = channels,
                        networks = networks,
                        facetLoading = false
                    )
                )
            }
        }
    }

    fun toggleVideoLibrary4k() {
        val cur = _state.value
        if (!cur.videoLibraryFilter.enabled) return
        _state.value = cur.copy(
            videoLibraryFilter = cur.videoLibraryFilter.copy(only4k = !cur.videoLibraryFilter.only4k),
            items = emptyList(),
            page = 0
        )
        refresh()
    }

    fun selectVideoLibrarySort(sort: VodVideoLibrarySort) {
        val cur = _state.value
        if (!cur.videoLibraryFilter.enabled || cur.videoLibraryFilter.sort == sort) return
        _state.value = cur.copy(
            videoLibraryFilter = cur.videoLibraryFilter.copy(sort = sort),
            items = emptyList(),
            page = 0
        )
        refresh()
    }

    fun selectVideoLibraryActor(slug: String, name: String) {
        val cleanName = name.trim()
        val cleanSlug = slug.trim().ifBlank { VodVideoLibraryAdapter.slugifyFacet(cleanName) }
        val cur = _state.value
        if (!cur.videoLibraryFilter.enabled || cleanSlug.isBlank()) return
        _state.value = cur.copy(
            videoLibraryFilter = cur.videoLibraryFilter.copy(
                selectedActorSlug = cleanSlug,
                selectedActorName = cleanName.ifBlank { cleanSlug },
                selectedChannelSlug = "",
                selectedChannelName = "",
                selectedNetworkSlug = "",
                selectedNetworkName = ""
            ),
            keyword = "",
            detail = null,
            items = emptyList(),
            page = 0,
            error = null
        )
        refresh()
    }

    fun selectVideoLibraryChannel(slug: String, name: String) {
        val cleanName = name.trim()
        val cleanSlug = slug.trim().ifBlank { VodVideoLibraryAdapter.slugifyFacet(cleanName) }
        val cur = _state.value
        if (!cur.videoLibraryFilter.enabled || cleanSlug.isBlank()) return
        _state.value = cur.copy(
            videoLibraryFilter = cur.videoLibraryFilter.copy(
                selectedActorSlug = "",
                selectedActorName = "",
                selectedChannelSlug = cleanSlug,
                selectedChannelName = cleanName.ifBlank { cleanSlug },
                selectedNetworkSlug = "",
                selectedNetworkName = ""
            ),
            keyword = "",
            detail = null,
            items = emptyList(),
            page = 0,
            error = null
        )
        refresh()
    }

    fun selectVideoLibraryNetwork(slug: String, name: String) {
        val cleanName = name.trim()
        val cleanSlug = slug.trim().ifBlank { VodVideoLibraryAdapter.slugifyFacet(cleanName) }
        val cur = _state.value
        if (!cur.videoLibraryFilter.enabled || cleanSlug.isBlank()) return
        _state.value = cur.copy(
            videoLibraryFilter = cur.videoLibraryFilter.copy(
                selectedActorSlug = "",
                selectedActorName = "",
                selectedChannelSlug = "",
                selectedChannelName = "",
                selectedNetworkSlug = cleanSlug,
                selectedNetworkName = cleanName.ifBlank { cleanSlug }
            ),
            keyword = "",
            detail = null,
            items = emptyList(),
            page = 0,
            error = null
        )
        refresh()
    }

    fun clearVideoLibraryExtraFilter(kind: String) {
        val cur = _state.value
        val vf = cur.videoLibraryFilter
        val next = when (kind) {
            "actor" -> vf.copy(selectedActorSlug = "", selectedActorName = "")
            "channel" -> vf.copy(selectedChannelSlug = "", selectedChannelName = "")
            "network" -> vf.copy(selectedNetworkSlug = "", selectedNetworkName = "")
            else -> vf.clearSelections()
        }
        if (next == vf) return
        _state.value = cur.copy(videoLibraryFilter = next, items = emptyList(), page = 0)
        refresh()
    }

    fun searchVideoLibraryActors(query: String) {
        val cur = _state.value
        if (!cur.videoLibraryFilter.enabled) return
        val q = query.trim()
        val localFiltered = if (q.isEmpty()) {
            emptyList()
        } else {
            cur.videoLibraryFilter.actors.filter {
                it.name.contains(q, ignoreCase = true) || it.slug.contains(q, ignoreCase = true)
            }
        }
        videoLibActorSearchJob?.cancel()
        _state.update {
            it.copy(
                videoLibraryFilter = it.videoLibraryFilter.copy(
                    actorSearchQuery = query,
                    actorSearchResults = localFiltered,
                    actorSearching = q.length >= 2
                )
            )
        }
        if (q.length < 2) return
        val srcId = cur.activeSourceId
        val srcUrl = cur.customApiUrl
        videoLibActorSearchJob = viewModelScope.launch {
            delay(320L)
            val remote = repository.searchVideoLibraryActors(srcUrl, q)
            _state.update { st ->
                if (st.activeSourceId != srcId || st.videoLibraryFilter.actorSearchQuery.trim() != q) {
                    st
                } else {
                    val merged = (remote + st.videoLibraryFilter.actorSearchResults).distinctBy { it.slug }
                    st.copy(
                        videoLibraryFilter = st.videoLibraryFilter.copy(
                            actorSearchResults = merged,
                            actorSearching = false
                        )
                    )
                }
            }
        }
    }

    fun applyVideoLibraryFilters(
        categoryId: String,
        countrySlug: String,
        year: String,
        only4k: Boolean,
        sort: VodVideoLibrarySort,
        actorSlug: String,
        actorName: String,
        channelSlug: String,
        channelName: String,
        networkSlug: String,
        networkName: String
    ) {
        val cur = _state.value
        _state.value = cur.copy(
            selectedCategoryId = categoryId.trim().ifBlank { "all" },
            selectedCountrySlug = countrySlug.trim().ifBlank { "all" },
            selectedYear = year.trim().ifBlank { "all" },
            videoLibraryFilter = cur.videoLibraryFilter.copy(
                only4k = only4k,
                sort = sort,
                selectedActorSlug = actorSlug.trim(),
                selectedActorName = actorName.trim(),
                selectedChannelSlug = channelSlug.trim(),
                selectedChannelName = channelName.trim(),
                selectedNetworkSlug = networkSlug.trim(),
                selectedNetworkName = networkName.trim()
            ),
            items = emptyList(),
            page = 0
        )
        refresh()
    }

    fun submitSearch(query: String) {
        val q = query.trim()
        _state.value = _state.value.copy(keyword = q, activeWebsiteFilter = null, items = emptyList(), page = 0)
        refresh()
    }

    fun clearSearch() {
        if (_state.value.keyword.isEmpty()) return
        _state.value = _state.value.copy(keyword = "", items = emptyList(), page = 0)
        refresh()
    }

    fun openDetail(item: VodItem) {
        detailJob?.cancel()
        detailTranslateJob?.cancel()
        altSearchJob?.cancel()
        episodeResolveJob?.cancel()
        stremioSubJob?.cancel()
        previewJob?.cancel()
        lastPreviewKey = ""
        val s = _state.value
        val reqId = ++detailRequestSeq
        val effectiveSourceId = item.sourceId.ifBlank { s.activeSourceId }
        val effectiveSourceName = item.sourceName.ifBlank { s.activeSourceName }
        val effectiveBaseUrl = item.sourceBaseUrl.ifBlank { s.customApiUrl }
        val translateLatin = !translator.isPagePredominantlyVietnamese(s.items)
        val instantItem = translator.localizeItemInstant(item).copy(
            sourceId = effectiveSourceId,
            sourceName = effectiveSourceName,
            sourceBaseUrl = effectiveBaseUrl
        )
        if (hideAdultEnabled && VodAdultContentFilter.isAdultItem(instantItem)) {
            _state.value = s.copy(
                detail = instantItem.copy(episodes = emptyList()),
                detailSourceName = effectiveSourceName,
                detailLoading = false,
                detailError = "Nội dung 18+ đang được ẩn trong Cài đặt",
                resolvingEpisodeVideoId = null,
                resolvingEpisodeLabel = "",
                resolvedEpisodeStreams = emptyList(),
                resolvedEpisodeError = null,
                stremioConfigureUrl = null,
                stremioSubtitles = emptyList(),
                detailPreview = null,
                detailPreviewLoading = false
            )
            return
        }
        val seededAlts = mapItemsToAlternatives(instantItem.altSources, effectiveSourceId)
        val needsResolve = instantItem.episodes.isEmpty()

        _state.value = s.copy(
            detail = instantItem,
            detailSourceName = effectiveSourceName,
            detailLoading = needsResolve,
            detailError = null,
            detailAlternatives = seededAlts,
            searchingAlternatives = false,
            resolvingEpisodeVideoId = null,
            resolvingEpisodeLabel = "",
            resolvedEpisodeStreams = emptyList(),
            resolvedEpisodeError = null,
            stremioConfigureUrl = null,
            stremioSubtitles = emptyList(),
            detailPreview = null,
            detailPreviewLoading = false
        )

        if (seededAlts.isEmpty() && !s.kidsOnly && !s.isHtmlNativeSource) {
            launchBackgroundAlternativeSearch(reqId, instantItem, effectiveSourceId)
        }

        if (!needsResolve) {
            if (!s.isHtmlNativeSource) {
                launchDetailTranslation(reqId, instantItem, translateLatin)
            }
            return
        }

        detailJob = viewModelScope.launch {
            val enabledExtras = allKnownSources.filter {
                it.enabled && (!hideAdultEnabled || !VodAdultContentFilter.isAdultSource(it))
            }
            val result = repository.fetchCustomDetail(effectiveBaseUrl, instantItem, enabledExtras)
            result.onSuccess { full ->
                if (detailRequestSeq != reqId) return@onSuccess
                val instantFull = translator.localizeItemInstant(full).let { f ->
                    val preservedTitle = if (!translator.hasVietnameseDiacritics(f.title) && translator.hasVietnameseDiacritics(instantItem.title)) {
                        instantItem.title
                    } else {
                        f.title
                    }
                    f.copy(
                        title = preservedTitle,
                        sourceId = effectiveSourceId,
                        sourceName = effectiveSourceName,
                        sourceBaseUrl = effectiveBaseUrl,
                        altSources = instantItem.altSources
                    )
                }
                _state.value = _state.value.copy(
                    detail = instantFull,
                    detailLoading = false,
                    detailError = if (instantFull.episodes.isEmpty()) "Phim chưa có nguồn phát khả dụng" else null
                )
                val firstEp = instantFull.episodes.firstOrNull()
                if (firstEp != null && !firstEp.isLazyStremio && firstEp.stremioVideoId.isNotBlank()) {
                    fetchStremioSubtitlesForVideo(reqId, effectiveBaseUrl, firstEp.stremioMetaType, firstEp.stremioVideoId)
                }
                if (!s.isHtmlNativeSource) {
                    launchDetailTranslation(reqId, instantFull, translateLatin)
                }
            }.onFailure { err ->
                if (detailRequestSeq != reqId) return@onFailure
                when (err) {
                    is LiveCamRipsSessionRequiredException -> {
                        _state.value = _state.value.copy(
                            detailLoading = false,
                            detailError = err.message,
                            sessionVerificationUrl = err.targetUrl,
                            stremioConfigureUrl = null
                        )
                    }
                    is PimpBunnySessionRequiredException -> {
                        _state.value = _state.value.copy(
                            detailLoading = false,
                            detailError = err.message,
                            sessionVerificationUrl = err.targetUrl,
                            stremioConfigureUrl = null
                        )
                    }
                    is StremioConfigRequiredException -> {
                        _state.value = _state.value.copy(
                            detailLoading = false,
                            detailError = err.message,
                            stremioConfigureUrl = err.configureUrl
                        )
                    }
                    else -> {
                        _state.value = _state.value.copy(
                            detailLoading = false,
                            detailError = err.message ?: "Không tải được chi tiết phim",
                            stremioConfigureUrl = null
                        )
                    }
                }
            }
        }
    }

    fun resolveStremioEpisode(
        episode: VodEpisode,
        onReadyToPlay: (VodEpisode, List<VodEpisode>) -> Unit
    ) {
        val currentDetail = _state.value.detail ?: return
        val effectiveBaseUrl = currentDetail.sourceBaseUrl.ifBlank { _state.value.customApiUrl }
        val reqId = detailRequestSeq

        if (!episode.isLazyStremio) {
            if (episode.stremioVideoId.isNotBlank()) {
                fetchStremioSubtitlesForVideo(reqId, effectiveBaseUrl, episode.stremioMetaType, episode.stremioVideoId)
            }
            onReadyToPlay(episode, _state.value.resolvedEpisodeStreams.ifEmpty { listOf(episode) })
            return
        }

        episodeResolveJob?.cancel()
        _state.update {
            it.copy(
                resolvingEpisodeVideoId = episode.stremioVideoId,
                resolvingEpisodeLabel = episode.label,
                resolvedEpisodeStreams = emptyList(),
                resolvedEpisodeError = null,
                stremioConfigureUrl = null,
                stremioSubtitles = emptyList()
            )
        }
        val enabledExtras = allKnownSources.filter {
            it.enabled && (!hideAdultEnabled || !VodAdultContentFilter.isAdultSource(it))
        }
        val metaType = episode.stremioMetaType.ifBlank { "series" }
        fetchStremioSubtitlesForVideo(reqId, effectiveBaseUrl, metaType, episode.stremioVideoId)

        episodeResolveJob = viewModelScope.launch {
            val res = repository.fetchStremioStreamsAcrossAddons(
                primaryBaseUrl = effectiveBaseUrl,
                extraSources = enabledExtras,
                metaType = metaType,
                videoId = episode.stremioVideoId,
                episodeLabel = episode.label
            )
            if (detailRequestSeq != reqId) return@launch
            if (res.episodes.isNotEmpty()) {
                _state.update {
                    it.copy(
                        resolvingEpisodeVideoId = null,
                        resolvedEpisodeStreams = res.episodes,
                        resolvedEpisodeError = null,
                        stremioConfigureUrl = null
                    )
                }
                val best = res.episodes.firstOrNull { !it.isEmbed } ?: res.episodes.first()
                onReadyToPlay(best, res.episodes)
            } else {
                _state.update {
                    it.copy(
                        resolvingEpisodeVideoId = null,
                        resolvedEpisodeStreams = emptyList(),
                        resolvedEpisodeError = res.diagnosticMessage ?: "Chưa tìm thấy nguồn phát cho ${episode.label}",
                        stremioConfigureUrl = res.configureUrl
                    )
                }
            }
        }
    }

    fun onStremioAddonConfigured(sourceId: String, oldBaseUrl: String, newManifestUrl: String) {
        val cleanNew = newManifestUrl.trim()
        if (cleanNew.isBlank()) return
        repository.invalidateStremioManifestCache(oldBaseUrl)
        repository.invalidateStremioManifestCache(cleanNew)
        allKnownSources = allKnownSources.map {
            if (it.id == sourceId) it.copy(baseUrl = cleanNew) else it
        }
        _state.update { cur ->
            cur.copy(
                customApiUrl = if (cur.activeSourceId == sourceId) cleanNew else cur.customApiUrl,
                stremioConfigureUrl = null,
                detailError = null,
                resolvedEpisodeError = null
            )
        }
        val currentDetail = _state.value.detail ?: return
        openDetail(
            currentDetail.copy(
                sourceBaseUrl = if (currentDetail.sourceId == sourceId || currentDetail.sourceBaseUrl.isBlank()) cleanNew else currentDetail.sourceBaseUrl,
                referer = if (currentDetail.sourceId == sourceId || currentDetail.sourceBaseUrl.isBlank()) cleanNew else currentDetail.referer,
                episodes = emptyList()
            )
        )
    }

    private fun fetchStremioSubtitlesForVideo(
        reqId: Long,
        baseUrl: String,
        metaType: String,
        videoId: String
    ) {
        if (videoId.isBlank()) return
        stremioSubJob?.cancel()
        val enabledExtras = allKnownSources.filter {
            it.enabled && (!hideAdultEnabled || !VodAdultContentFilter.isAdultSource(it))
        }
        stremioSubJob = viewModelScope.launch {
            val tracks = repository.fetchStremioSubtitlesAcrossAddons(
                primaryBaseUrl = baseUrl,
                extraSources = enabledExtras,
                metaType = metaType.ifBlank { "movie" },
                videoId = videoId
            )
            if (detailRequestSeq == reqId && tracks.isNotEmpty()) {
                _state.update { it.copy(stremioSubtitles = tracks) }
            }
        }
    }

    fun switchDetailToAlternative(alt: VodDetailAlternative) {
        val current = _state.value.detail ?: return
        val combinedAlts = (listOf(current) + _state.value.detailAlternatives.map { it.item })
            .filterNot { it.sourceId == alt.source.id && it.id == alt.item.id }
            .distinctBy { "${it.sourceId}_${it.id}" }
        val nextItem = alt.item.copy(
            sourceId = alt.source.id,
            sourceName = alt.source.name,
            sourceBaseUrl = alt.source.baseUrl,
            altSources = combinedAlts
        )
        openDetail(nextItem)
    }

    fun openWebSpaDetail(
        source: VodApiSource,
        detailUrl: String,
        onResolved: (VodItem, VodEpisode) -> Unit
    ) {
        if (_state.value.resolvingWebSpa) return
        _state.update { it.copy(resolvingWebSpa = true) }
        viewModelScope.launch {
            val item = runCatching { repository.resolveWebSpaDetail(source, detailUrl) }.getOrNull()
            _state.update { it.copy(resolvingWebSpa = false) }
            val firstEp = item?.episodes?.firstOrNull()
            if (item != null && firstEp != null) {
                onResolved(item, firstEp)
            }
        }
    }

    fun showResolvedDetail(item: VodItem, sourceName: String) {
        detailRequestSeq++
        detailJob?.cancel()
        detailTranslateJob?.cancel()
        altSearchJob?.cancel()
        episodeResolveJob?.cancel()
        stremioSubJob?.cancel()
        previewJob?.cancel()
        lastPreviewKey = ""
        _state.update {
            it.copy(
                detail = item,
                detailLoading = false,
                detailError = null,
                detailSourceName = sourceName,
                detailAlternatives = emptyList(),
                searchingAlternatives = false,
                resolvingEpisodeVideoId = null,
                resolvingEpisodeLabel = "",
                resolvedEpisodeStreams = emptyList(),
                resolvedEpisodeError = null,
                stremioConfigureUrl = null,
                stremioSubtitles = emptyList(),
                detailPreview = null,
                detailPreviewLoading = false
            )
        }
    }

    fun closeDetail() {
        detailRequestSeq++
        detailJob?.cancel()
        detailTranslateJob?.cancel()
        altSearchJob?.cancel()
        episodeResolveJob?.cancel()
        stremioSubJob?.cancel()
        previewJob?.cancel()
        lastPreviewKey = ""
        _state.value = _state.value.copy(
            detail = null,
            detailLoading = false,
            detailError = null,
            detailAlternatives = emptyList(),
            searchingAlternatives = false,
            resolvingEpisodeVideoId = null,
            resolvingEpisodeLabel = "",
            resolvedEpisodeStreams = emptyList(),
            resolvedEpisodeError = null,
            stremioConfigureUrl = null,
            stremioSubtitles = emptyList(),
            detailPreview = null,
            detailPreviewLoading = false
        )
    }

    fun loadDetailPreview(
        context: android.content.Context,
        item: VodItem,
        episode: VodEpisode
    ) {
        if (episode.url.isBlank() || episode.isLazyStremio) return
        val key = "${item.id}|${episode.url}"
        if (key == lastPreviewKey) return
        lastPreviewKey = key
        previewJob?.cancel()
        val reqId = detailRequestSeq
        _state.update { it.copy(detailPreview = null, detailPreviewLoading = true) }
        val appContext = context.applicationContext
        previewJob = viewModelScope.launch {
            val res = runCatching {
                VodVideoPreviewEngine(appContext).resolvePreview(item, episode)
            }.getOrNull()
            if (detailRequestSeq != reqId || _state.value.detail?.id != item.id) return@launch
            _state.update {
                it.copy(
                    detailPreview = res?.takeIf { r -> r.hasPreview },
                    detailPreviewLoading = false
                )
            }
        }
    }

    private fun launchBackgroundAlternativeSearch(
        reqId: Long,
        targetItem: VodItem,
        currentSourceId: String
    ) {
        val queryTitle = targetItem.title.substringBefore(" - ").substringBefore("(").trim()
        if (queryTitle.length < 2) return
        val otherSources = allKnownSources
            .filter { it.enabled && it.id != currentSourceId && !repository.isWebSpaSource(it) }
            .take(3)
        if (otherSources.isEmpty()) return

        _state.update { it.copy(searchingAlternatives = true) }
        val normTarget = normalizeVodTitleKey(queryTitle)
        altSearchJob = viewModelScope.launch {
            val found = coroutineScope {
                otherSources.map { src ->
                    async {
                        val list = withTimeoutOrNull(5_500L) {
                            repository.searchInSource(src, queryTitle, false).getOrNull()
                        }.orEmpty()
                        val match = list.firstOrNull { normalizeVodTitleKey(it.title) == normTarget }
                            ?: list.firstOrNull {
                                val k = normalizeVodTitleKey(it.title)
                                k.isNotEmpty() && (k in normTarget || normTarget in k)
                            }
                        match?.let { m ->
                            VodDetailAlternative(
                                source = src,
                                item = translator.localizeItemInstant(m),
                                pingMs = _state.value.healthMap[src.id]?.pingMs ?: -1
                            )
                        }
                    }
                }.awaitAll().filterNotNull()
            }
            if (detailRequestSeq == reqId) {
                _state.update { it.copy(detailAlternatives = found, searchingAlternatives = false) }
            }
        }
    }

    private fun mapItemsToAlternatives(alts: List<VodItem>, excludeSourceId: String): List<VodDetailAlternative> {
        if (alts.isEmpty()) return emptyList()
        val healthSnapshot = _state.value.healthMap
        return alts.filter { it.sourceId.isNotBlank() && it.sourceId != excludeSourceId }
            .distinctBy { it.sourceId }
            .mapNotNull { alt ->
                val src = allKnownSources.firstOrNull { it.id == alt.sourceId } ?: VodApiSource(
                    id = alt.sourceId,
                    name = alt.sourceName.ifBlank { "API khác" },
                    baseUrl = alt.sourceBaseUrl
                )
                VodDetailAlternative(
                    source = src,
                    item = alt,
                    pingMs = healthSnapshot[src.id]?.pingMs ?: -1
                )
            }
    }

    private fun mergeAndDedupeSearchItems(items: List<VodItem>): List<VodItem> {
        if (items.isEmpty()) return emptyList()
        val buckets = LinkedHashMap<String, MutableList<VodItem>>()
        for (it in items) {
            val key = normalizeVodTitleKey(it.title).ifBlank { "${it.sourceId}_${it.id}" }
            buckets.getOrPut(key) { mutableListOf() }.add(it)
        }
        return buckets.values.map { group ->
            val primary = group.first()
            val alts = group.drop(1).distinctBy { it.sourceId }
            primary.copy(altSources = alts)
        }
    }

    private fun filterAdultItems(items: List<VodItem>): List<VodItem> =
        if (hideAdultEnabled) items.filterNot { VodAdultContentFilter.isAdultItem(it) } else items

    private fun filterAdultCategories(categories: List<VodCategory>): List<VodCategory> =
        if (hideAdultEnabled) categories.filterNot { VodAdultContentFilter.isAdultCategory(it) } else categories

    private fun executeSingleSourceSearch(s: VodUiState) {
        if (s.isHtmlNativeSource) {
            listJob = viewModelScope.launch {
                val result = repository.fetchCustomList(
                    baseUrl = s.customApiUrl,
                    page = 1,
                    categoryId = "all",
                    keyword = s.keyword,
                    countrySlug = s.selectedCountrySlug,
                    yearFilter = s.selectedYear
                )
                if (_state.value.activeSourceId != s.activeSourceId || _state.value.keyword != s.keyword) {
                    return@launch
                }
                result.onSuccess { res ->
                    val stamped = res.items.map { raw ->
                        raw.copy(
                            sourceId = s.activeSourceId,
                            sourceName = s.activeSourceName,
                            sourceBaseUrl = s.customApiUrl
                        )
                    }
                    val finalItems = filterAdultItems(stamped)
                    val matchedModels = finalItems
                        .mapNotNull { it.toFollowedModel(followedLocal = false, followedWeb = false) }
                        .distinctBy { it.key }
                        .take(12)
                    _state.update {
                        it.copy(
                            items = finalItems,
                            page = res.page,
                            pageCount = res.pageCount,
                            total = res.total,
                            sessionVerificationUrl = null,
                            loading = false,
                            error = if (finalItems.isEmpty()) "Không tìm thấy video/model \"${s.keyword}\"" else null,
                            social = it.social.copy(
                                generalSearchMatchedModels = matchedModels
                            )
                        )
                    }
                }.onFailure { err ->
                    if (err is LiveCamRipsSessionRequiredException) {
                        _state.update {
                            it.copy(
                                loading = false,
                                error = null,
                                sessionVerificationUrl = err.targetUrl
                            )
                        }
                    } else {
                        _state.update {
                            it.copy(
                                loading = false,
                                error = err.message ?: "Không tìm thấy kết quả cho \"${s.keyword}\""
                            )
                        }
                    }
                }
            }
            return
        }
        listJob = viewModelScope.launch {
            val localMatches = findLocalTranslatedMatches(s.keyword, setOf(s.activeSourceId))
            val targetLang = repository.inferSourceSearchTargetLang(s.customApiUrl)
            val proto = repository.resolveCachedOrInferredProtocol(s.customApiUrl)

            val candidateQueries = LinkedHashSet<String>()
            candidateQueries.add(s.keyword.trim())
            val isEnglishProto = proto == CustomVodProtocol.STREMIO_ADDON ||
                proto == CustomVodProtocol.VIDEO_LIBRARY_REST ||
                proto == CustomVodProtocol.PORNHUB_HTML ||
                proto == CustomVodProtocol.STRIPCHAT_LIVE ||
                proto == CustomVodProtocol.PIMPBUNNY_ASTRO
            if (proto == CustomVodProtocol.MACCMS || isEnglishProto) {
                translator.translateSearchQuery(s.keyword, targetLang)?.let { candidateQueries.add(it) }
                translator.findOriginalKeywordsForTranslatedQuery(s.keyword, 2).forEach { candidateQueries.add(it) }
            }

            val remoteResults = fetchSearchCandidates(s, candidateQueries.toList().take(3))
            var combined = (remoteResults + localMatches).distinctBy { it.id }

            if (combined.isEmpty() && proto != CustomVodProtocol.MACCMS && !isEnglishProto) {
                val fallbackQueries = LinkedHashSet<String>()
                translator.translateSearchQuery(s.keyword, "en")?.let { fallbackQueries.add(it) }
                translator.findOriginalKeywordsForTranslatedQuery(s.keyword, 1).forEach { fallbackQueries.add(it) }
                val extra = fetchSearchCandidates(s, fallbackQueries.toList().take(2))
                combined = (combined + extra).distinctBy { it.id }
            }

            val finalItems = filterItemsByCountryAndYear(filterAdultItems(combined), s)
            if (_state.value.activeSourceId != s.activeSourceId ||
                _state.value.keyword != s.keyword ||
                _state.value.selectedCountrySlug != s.selectedCountrySlug ||
                _state.value.selectedYear != s.selectedYear
            ) return@launch

            rememberTranslatedItems(finalItems)
            val updatedCats = maybeAppendScannedQuayLenCategory(_state.value.categories, finalItems)
            val matchedModels = if (s.isHtmlNativeSource) {
                finalItems.mapNotNull { it.toFollowedModel(followedLocal = false, followedWeb = false) }
                    .distinctBy { it.key }
                    .take(12)
            } else {
                emptyList()
            }
            _state.value = _state.value.copy(
                categories = updatedCats,
                items = finalItems,
                page = 1,
                pageCount = 1,
                total = finalItems.size,
                loading = false,
                error = if (finalItems.isEmpty()) "Không tìm thấy phim \"${s.keyword}\" (tiếng Việt & tên gốc)" else null,
                social = _state.value.social.copy(
                    generalSearchMatchedModels = matchedModels
                )
            )
            launchItemListTranslation(s.activeSourceId, s.selectedCategoryId, s.selectedCountrySlug, s.selectedYear, s.keyword, finalItems)
        }
    }

    private suspend fun fetchSearchCandidates(s: VodUiState, queries: List<String>): List<VodItem> {
        if (queries.isEmpty()) return emptyList()
        return coroutineScope {
            queries.map { q ->
                async {
                    withTimeoutOrNull(8_500L) {
                        repository.fetchCustomList(
                            baseUrl = s.customApiUrl,
                            page = 1,
                            categoryId = "all",
                            keyword = q,
                            countrySlug = s.selectedCountrySlug,
                            yearFilter = s.selectedYear,
                            videoLibraryFilter = s.videoLibraryFilter,
                            stripchatFilter = s.stripchatFilter,
                            pimpBunnyFilter = s.pimpBunnyFilter
                        ).getOrNull()
                    }?.items.orEmpty().map { raw ->
                        translator.localizeItemInstant(raw).copy(
                            sourceId = s.activeSourceId,
                            sourceName = s.activeSourceName,
                            sourceBaseUrl = s.customApiUrl
                        )
                    }
                }
            }.awaitAll().flatten()
        }
    }

    private fun executeMultiSourceSearch(s: VodUiState, enabledSources: List<VodApiSource>) {
        listJob = viewModelScope.launch {
            val topSources = enabledSources.take(5)
            val enabledIds = topSources.mapTo(HashSet()) { it.id }
            val localMatches = findLocalTranslatedMatches(s.keyword, enabledIds)

            val needZh = topSources.any {
                repository.resolveCachedOrInferredProtocol(it.baseUrl) == CustomVodProtocol.MACCMS
            }
            val needEn = topSources.any { src ->
                val p = repository.resolveCachedOrInferredProtocol(src.baseUrl)
                p == CustomVodProtocol.STREMIO_ADDON ||
                    p == CustomVodProtocol.VIDEO_LIBRARY_REST ||
                    p == CustomVodProtocol.PORNHUB_HTML ||
                    p == CustomVodProtocol.STRIPCHAT_LIVE ||
                    p == CustomVodProtocol.PIMPBUNNY_ASTRO
            }
            val zhQuery = if (needZh) translator.translateSearchQuery(s.keyword, "zh-CN") else null
            val enQuery = if (needEn) translator.translateSearchQuery(s.keyword, "en") else null

            val perSourceLists = coroutineScope {
                topSources.map { src ->
                    async {
                        val proto = repository.resolveCachedOrInferredProtocol(src.baseUrl)
                        val queries = LinkedHashSet<String>()
                        queries.add(s.keyword.trim())
                        when (proto) {
                            CustomVodProtocol.MACCMS -> zhQuery?.let { queries.add(it) }
                            CustomVodProtocol.STREMIO_ADDON,
                            CustomVodProtocol.VIDEO_LIBRARY_REST,
                            CustomVodProtocol.PORNHUB_HTML,
                            CustomVodProtocol.STRIPCHAT_LIVE,
                            CustomVodProtocol.PIMPBUNNY_ASTRO -> enQuery?.let { queries.add(it) }
                            else -> Unit
                        }
                        queries.take(2).flatMap { q ->
                            withTimeoutOrNull(8_500L) {
                                repository.searchInSource(src, q, s.kidsOnly).getOrNull()
                            }.orEmpty().map { translator.localizeItemInstant(it) }
                        }
                    }
                }.awaitAll()
            }
            val merged = filterItemsByCountryAndYear(
                filterAdultItems(mergeAndDedupeSearchItems(perSourceLists.flatten() + localMatches)),
                s
            )
            if (_state.value.keyword != s.keyword) return@launch
            rememberTranslatedItems(merged)
            val updatedCats = maybeAppendScannedQuayLenCategory(_state.value.categories, merged)
            _state.value = _state.value.copy(
                categories = updatedCats,
                items = merged,
                page = 1,
                pageCount = 1,
                total = merged.size,
                loading = false,
                error = if (merged.isEmpty()) "Không tìm thấy phim \"${s.keyword}\" ở các nguồn đang bật" else null,
                social = _state.value.social.copy(
                    generalSearchMatchedModels = emptyList()
                )
            )
            launchItemListTranslation(s.activeSourceId, s.selectedCategoryId, s.selectedCountrySlug, s.selectedYear, s.keyword, merged)
        }
    }

    private fun executeScannedQuayLenCategory(s: VodUiState) {
        if (hideAdultEnabled) {
            _state.value = s.copy(loading = false, items = emptyList(), total = 0, error = "Nội dung 18+ đang được ẩn trong Cài đặt")
            return
        }
        listJob = viewModelScope.launch {
            val proto = repository.resolveCachedOrInferredProtocol(s.customApiUrl)
            val queries = when (proto) {
                CustomVodProtocol.MACCMS -> listOf("偷拍", "quay lén")
                CustomVodProtocol.STREMIO_ADDON,
                CustomVodProtocol.VIDEO_LIBRARY_REST,
                CustomVodProtocol.PORNHUB_HTML,
                CustomVodProtocol.STRIPCHAT_LIVE,
                CustomVodProtocol.PIMPBUNNY_ASTRO -> listOf("hidden cam", "voyeur")
                else -> listOf("quay lén", "偷拍")
            }
            val localScanned = synchronized(seenTranslatedItems) {
                seenTranslatedItems.values.filter { item ->
                    item.sourceId == s.activeSourceId && isQuayLenItem(item)
                }
            }
            val remote = fetchSearchCandidates(s, queries)
            val merged = filterItemsByCountryAndYear(
                filterAdultItems((remote + localScanned).distinctBy { it.id }),
                s
            )
            if (_state.value.activeSourceId != s.activeSourceId ||
                _state.value.selectedCategoryId != VOD_SCANNED_QUAY_LEN_CATEGORY_ID
            ) return@launch
            rememberTranslatedItems(merged)
            _state.value = _state.value.copy(
                items = merged,
                page = 1,
                pageCount = 1,
                total = merged.size,
                loading = false,
                error = if (merged.isEmpty()) "Chưa có phim thuộc danh mục Quay lén ở nguồn này" else null
            )
            launchItemListTranslation(s.activeSourceId, s.selectedCategoryId, s.selectedCountrySlug, s.selectedYear, s.keyword, merged)
        }
    }

    private fun rememberTranslatedItems(items: List<VodItem>) {
        if (items.isEmpty()) return
        synchronized(seenTranslatedItems) {
            for (item in items) {
                if (hideAdultEnabled && VodAdultContentFilter.isAdultItem(item)) continue
                val key = "${item.sourceId}|${item.id}"
                seenTranslatedItems.remove(key)
                seenTranslatedItems[key] = item
            }
            while (seenTranslatedItems.size > 600) {
                val oldestKey = seenTranslatedItems.entries.firstOrNull()?.key ?: break
                seenTranslatedItems.remove(oldestKey)
            }
        }
    }

    private fun findLocalTranslatedMatches(query: String, sourceIds: Set<String>): List<VodItem> {
        val foldedQ = VodVietnameseTranslator.foldForSearch(query)
        if (foldedQ.length < 2) return emptyList()
        val snapshot = synchronized(seenTranslatedItems) { seenTranslatedItems.values.toList() }
        return snapshot.filter { item ->
            if (sourceIds.isNotEmpty() && item.sourceId !in sourceIds) return@filter false
            if (hideAdultEnabled && VodAdultContentFilter.isAdultItem(item)) return@filter false
            val hay = VodVietnameseTranslator.foldForSearch(
                "${item.title} ${item.originalTitle} ${item.categoryName} ${item.area}"
            )
            foldedQ in hay
        }
    }

    private fun isQuayLenItem(item: VodItem): Boolean =
        VodVietnameseTranslator.isQuayLenText(item.title) ||
            VodVietnameseTranslator.isQuayLenText(item.originalTitle) ||
            VodVietnameseTranslator.isQuayLenText(item.categoryName) ||
            VodVietnameseTranslator.isQuayLenText(item.remarks)

    private fun maybeAppendScannedQuayLenCategory(
        currentCats: List<VodCategory>,
        items: List<VodItem>
    ): List<VodCategory> {
        if (hideAdultEnabled) return currentCats
        if (currentCats.any { it.id == VOD_SCANNED_QUAY_LEN_CATEGORY_ID || VodVietnameseTranslator.isQuayLenText(it.name) }) {
            return currentCats
        }
        val found = items.any { isQuayLenItem(it) } ||
            synchronized(seenTranslatedItems) { seenTranslatedItems.values.any { it.sourceId == _state.value.activeSourceId && isQuayLenItem(it) } }
        return if (found) {
            currentCats + VodCategory(
                id = VOD_SCANNED_QUAY_LEN_CATEGORY_ID,
                name = "Quay lén",
                queryFilter = "quay lén"
            )
        } else {
            currentCats
        }
    }

    private fun filterItemsByCountryAndYear(items: List<VodItem>, state: VodUiState): List<VodItem> {
        if (!state.hasActiveFilters || items.isEmpty()) return items
        val proto = if (state.isMultiSourceResult) null else repository.resolveCachedOrInferredProtocol(state.customApiUrl)
        val needYearFilter = state.selectedYear != "all" && proto != CustomVodProtocol.KKPHIM_REST &&
            !(proto == CustomVodProtocol.NGUONC_REST && state.selectedCountrySlug == "all" && state.selectedCategoryId == "all" && state.keyword.isBlank())
        val needCountryFilter = state.selectedCountrySlug != "all" &&
            (state.isMultiSourceResult ||
                (proto != CustomVodProtocol.KKPHIM_REST &&
                    proto != CustomVodProtocol.NGUONC_REST &&
                    proto != CustomVodProtocol.VIDEO_LIBRARY_REST &&
                    proto != CustomVodProtocol.STRIPCHAT_LIVE))
        if (!needYearFilter && !needCountryFilter) return items

        val countryFilter = state.countries.firstOrNull { it.slug == state.selectedCountrySlug }
        val needles = if (needCountryFilter && countryFilter != null) {
            (countryFilter.aliases + listOf(countryFilter.label, countryFilter.slug.replace('-', ' ')))
                .map { it.trim().lowercase() }
                .filter { it.isNotEmpty() }
                .distinct()
        } else {
            emptyList()
        }

        return items.filter { item ->
            val yearOk = !needYearFilter || item.year.isBlank() || item.year.contains(state.selectedYear)
            val countryOk = if (needCountryFilter && needles.isNotEmpty()) {
                val hay = "${item.area} ${item.categoryName}".lowercase()
                hay.isBlank() || needles.any { it in hay }
            } else {
                true
            }
            yearOk && countryOk
        }
    }

    private fun launchCategoryTranslation(sourceId: String, rawCats: List<VodCategory>) {
        catTranslateJob?.cancel()
        catTranslateJob = viewModelScope.launch {
            val viCats = filterAdultCategories(translator.translateCategories(rawCats))
            val cur = _state.value
            if (cur.activeSourceId == sourceId) {
                val mergedCats = if (!hideAdultEnabled && cur.categories.any { it.id == VOD_SCANNED_QUAY_LEN_CATEGORY_ID } &&
                    viCats.none { it.id == VOD_SCANNED_QUAY_LEN_CATEGORY_ID || VodVietnameseTranslator.isQuayLenText(it.name) }
                ) {
                    viCats + VodCategory(id = VOD_SCANNED_QUAY_LEN_CATEGORY_ID, name = "Quay lén", queryFilter = "quay lén")
                } else {
                    viCats
                }
                val stillValidSelected = cur.selectedCategoryId == "all" ||
                    cur.selectedCategoryId == VOD_SCANNED_QUAY_LEN_CATEGORY_ID ||
                    mergedCats.any { it.id == cur.selectedCategoryId }
                _state.value = cur.copy(
                    categories = mergedCats,
                    selectedCategoryId = if (stillValidSelected) cur.selectedCategoryId else "all"
                )
            }
        }
    }

    private fun launchItemListTranslation(
        sourceId: String,
        categoryId: String,
        countrySlug: String,
        yearFilter: String,
        keyword: String,
        batchItems: List<VodItem>
    ) {
        if (batchItems.isEmpty()) return
        val translateLatin = !translator.isPagePredominantlyVietnamese(_state.value.items.ifEmpty { batchItems })
        listTranslateJob?.cancel()
        listTranslateJob = viewModelScope.launch {
            val translated = translator.translateItems(batchItems, translateLatin)
            val cur = _state.value
            if (cur.activeSourceId != sourceId ||
                cur.selectedCategoryId != categoryId ||
                cur.selectedCountrySlug != countrySlug ||
                cur.selectedYear != yearFilter ||
                cur.keyword != keyword
            ) {
                return@launch
            }
            val mapById = translated.associateBy { it.id }
            val updatedList = filterItemsByCountryAndYear(
                filterAdultItems(cur.items.map { mapById[it.id] ?: it }),
                cur
            )
            val curDetail = cur.detail
            val updatedDetail = if (curDetail != null) {
                val match = mapById[curDetail.id]
                if (match != null) {
                    curDetail.copy(
                        title = match.title.ifBlank { curDetail.title },
                        area = match.area.ifBlank { curDetail.area },
                        categoryName = match.categoryName.ifBlank { curDetail.categoryName },
                        remarks = match.remarks.ifBlank { curDetail.remarks }
                    )
                } else {
                    curDetail
                }
            } else {
                null
            }
            rememberTranslatedItems(updatedList)
            val updatedCats = maybeAppendScannedQuayLenCategory(cur.categories, updatedList)
            _state.value = cur.copy(categories = updatedCats, items = updatedList, detail = updatedDetail)
        }
    }

    private fun launchDetailTranslation(reqId: Long, target: VodItem, translateLatin: Boolean) {
        detailTranslateJob?.cancel()
        detailTranslateJob = viewModelScope.launch {
            val translated = translator.translateDetail(target, translateLatin)
            val cur = _state.value
            if (detailRequestSeq == reqId && cur.detail?.id == target.id) {
                if (hideAdultEnabled && VodAdultContentFilter.isAdultItem(translated)) {
                    _state.value = cur.copy(
                        detail = translated.copy(episodes = emptyList(), altSources = emptyList()),
                        detailLoading = false,
                        detailError = "Nội dung 18+ đang được ẩn trong Cài đặt"
                    )
                } else {
                    _state.value = cur.copy(detail = translated.copy(altSources = target.altSources))
                }
            }
        }
    }
}
