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
import java.text.Normalizer
import java.util.Locale

data class VodUiState(
    val activeSourceId: String = "",
    val activeSourceName: String = "",
    val sourceMode: VodSourceMode = VodSourceMode.CUSTOM_MACCMS,
    val customApiUrl: String = "",
    val kidsOnly: Boolean = false,
    val hideAdultContent: Boolean = true,
    val categories: List<VodCategory> = listOf(VodCategory("all", "Tất cả", "")),
    val selectedCategoryId: String = "all",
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
    val repoError: String? = null
) {
    val canLoadMore: Boolean
        get() = !isMultiSourceResult && !loading && !loadingMore && page in 1 until pageCount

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
    private var catTranslateJob: Job? = null
    private var listTranslateJob: Job? = null
    private var detailTranslateJob: Job? = null
    private var healthJob: Job? = null
    private var probeJob: Job? = null
    private var repoJob: Job? = null
    private var altSearchJob: Job? = null
    private var initialized = false
    private var detailRequestSeq = 0L

    private var allKnownSources: List<VodApiSource> = emptyList()
    private var autoFailoverEnabled: Boolean = true
    private var multiSourceSearchEnabled: Boolean = true
    private var hideAdultEnabled: Boolean = true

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
        val changed = !initialized ||
            prev.activeSourceId != targetId ||
            prev.customApiUrl != targetUrl ||
            prev.kidsOnly != kidsOnly ||
            prev.hideAdultContent != effectiveHide

        if (!changed) return
        initialized = true

        catJob?.cancel()
        catTranslateJob?.cancel()
        listJob?.cancel()
        listTranslateJob?.cancel()
        detailJob?.cancel()
        detailTranslateJob?.cancel()
        altSearchJob?.cancel()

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
                isMultiSourceResult = false,
                detailAlternatives = emptyList(),
                searchingAlternatives = false
            )
            return
        }

        _state.value = prev.copy(
            activeSourceId = targetSource.id,
            activeSourceName = targetSource.name,
            sourceMode = VodSourceMode.CUSTOM_MACCMS,
            customApiUrl = targetSource.baseUrl,
            kidsOnly = kidsOnly,
            hideAdultContent = effectiveHide,
            categories = defaultCategories,
            selectedCategoryId = "all",
            keyword = "",
            items = emptyList(),
            page = 0,
            pageCount = 1,
            total = 0,
            error = null,
            detail = null,
            detailLoading = false,
            detailError = null,
            isMultiSourceResult = false,
            detailAlternatives = emptyList(),
            searchingAlternatives = false
        )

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
            _state.value = s.copy(loading = false, loadingMore = false, items = emptyList(), error = null)
            return
        }

        val enabledSources = allKnownSources.filter {
            it.enabled && (!hideAdultEnabled || !VodAdultContentFilter.isAdultSource(it))
        }
        val useMultiSearch = s.keyword.isNotBlank() && multiSourceSearchEnabled && !s.kidsOnly && enabledSources.size > 1

        _state.value = s.copy(
            loading = true,
            loadingMore = false,
            error = null,
            isMultiSourceResult = useMultiSearch
        )

        if (useMultiSearch) {
            listJob = viewModelScope.launch {
                val perSourceLists = coroutineScope {
                    enabledSources.take(5).map { src ->
                        async {
                            withTimeoutOrNull(8_500L) {
                                repository.searchInSource(src, s.keyword, s.kidsOnly).getOrNull()
                            }.orEmpty().map { translator.localizeItemInstant(it) }
                        }
                    }.awaitAll()
                }
                val merged = filterAdultItems(mergeAndDedupeSearchItems(perSourceLists.flatten()))
                if (_state.value.keyword != s.keyword) return@launch
                _state.value = _state.value.copy(
                    items = merged,
                    page = 1,
                    pageCount = 1,
                    total = merged.size,
                    loading = false,
                    error = if (merged.isEmpty()) "Không tìm thấy phim \"${s.keyword}\" ở các nguồn đang bật" else null
                )
                launchItemListTranslation(s.activeSourceId, s.selectedCategoryId, s.keyword, merged)
            }
            return
        }

        listJob = viewModelScope.launch {
            val startedMs = System.currentTimeMillis()
            val result = repository.fetchCustomList(s.customApiUrl, 1, s.selectedCategoryId, s.keyword)
            val ping = (System.currentTimeMillis() - startedMs).toInt().coerceAtLeast(1)

            result.onSuccess { page ->
                if (_state.value.activeSourceId != s.activeSourceId) return@onSuccess
                val rawInstantItems = page.items.map { raw ->
                    translator.localizeItemInstant(raw).copy(
                        sourceId = s.activeSourceId,
                        sourceName = s.activeSourceName,
                        sourceBaseUrl = s.customApiUrl
                    )
                }
                val instantItems = filterAdultItems(rawInstantItems)
                val shouldUpdateCats = page.dynamicCategories.size > 1 && _state.value.categories.size <= 1
                val updatedCats = if (shouldUpdateCats) {
                    filterAdultCategories(translator.localizeCategoriesInstant(page.dynamicCategories))
                } else {
                    _state.value.categories
                }
                val updatedHealth = VodSourceHealth(
                    sourceId = s.activeSourceId,
                    status = if (ping <= 950) VodHealthStatus.ALIVE else VodHealthStatus.SLOW,
                    pingMs = ping,
                    protocolLabel = repository.detectProtocolLabelSync(s.customApiUrl).ifBlank { "MacCMS" },
                    totalItems = page.total.coerceAtLeast(page.items.size),
                    categoryCount = updatedCats.size,
                    checkedAtMs = System.currentTimeMillis()
                )
                _state.value = _state.value.copy(
                    categories = updatedCats,
                    items = instantItems,
                    page = page.page,
                    pageCount = page.pageCount,
                    total = page.total,
                    loading = false,
                    error = null,
                    healthMap = _state.value.healthMap + (s.activeSourceId to updatedHealth)
                )
                if (shouldUpdateCats || updatedCats.any { translator.detectForeignScriptLang(it.name) != null }) {
                    launchCategoryTranslation(s.activeSourceId, updatedCats)
                }
                launchItemListTranslation(s.activeSourceId, s.selectedCategoryId, s.keyword, instantItems)
            }.onFailure { err ->
                val failedHealth = VodSourceHealth(
                    sourceId = s.activeSourceId,
                    status = VodHealthStatus.ERROR,
                    pingMs = -1,
                    protocolLabel = repository.detectProtocolLabelSync(s.customApiUrl).ifBlank { "API" },
                    errorMessage = err.message ?: "Lỗi kết nối",
                    checkedAtMs = System.currentTimeMillis()
                )
                _state.update { it.copy(healthMap = it.healthMap + (s.activeSourceId to failedHealth)) }

                // Auto-Failover to priority backup source when browsing fails
                if (autoFailoverEnabled && s.keyword.isBlank() && !s.kidsOnly) {
                    val candidates = enabledSources.filter { it.id != s.activeSourceId }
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
                            launchItemListTranslation(cand.id, _state.value.selectedCategoryId, "", fbItems)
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

        _state.value = s.copy(loadingMore = true)
        listJob = viewModelScope.launch {
            val result = repository.fetchCustomList(s.customApiUrl, s.page + 1, s.selectedCategoryId, s.keyword)
            result.onSuccess { page ->
                if (_state.value.activeSourceId != s.activeSourceId) return@onSuccess
                val instantPageItems = filterAdultItems(
                    page.items.map { raw ->
                        translator.localizeItemInstant(raw).copy(
                            sourceId = s.activeSourceId,
                            sourceName = s.activeSourceName,
                            sourceBaseUrl = s.customApiUrl
                        )
                    }
                )
                val merged = (_state.value.items + instantPageItems).distinctBy { it.id }
                _state.value = _state.value.copy(
                    items = merged,
                    page = page.page,
                    pageCount = page.pageCount,
                    total = page.total,
                    loadingMore = false
                )
                launchItemListTranslation(s.activeSourceId, s.selectedCategoryId, s.keyword, instantPageItems)
            }.onFailure {
                _state.value = _state.value.copy(loadingMore = false)
            }
        }
    }

    fun selectCategory(categoryId: String) {
        if (_state.value.selectedCategoryId == categoryId) return
        _state.value = _state.value.copy(
            selectedCategoryId = categoryId,
            items = emptyList(),
            page = 0
        )
        refresh()
    }

    fun submitSearch(query: String) {
        val q = query.trim()
        _state.value = _state.value.copy(keyword = q, items = emptyList(), page = 0)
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
                detailError = "Nội dung 18+ đang được ẩn trong Cài đặt"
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
            searchingAlternatives = false
        )

        if (seededAlts.isEmpty() && !s.kidsOnly) {
            launchBackgroundAlternativeSearch(reqId, instantItem, effectiveSourceId)
        }

        if (!needsResolve) {
            launchDetailTranslation(reqId, instantItem, translateLatin)
            return
        }

        detailJob = viewModelScope.launch {
            val result = repository.fetchCustomDetail(effectiveBaseUrl, instantItem)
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
                launchDetailTranslation(reqId, instantFull, translateLatin)
            }.onFailure { err ->
                if (detailRequestSeq != reqId) return@onFailure
                _state.value = _state.value.copy(
                    detailLoading = false,
                    detailError = err.message ?: "Không tải được chi tiết phim"
                )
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

    fun closeDetail() {
        detailRequestSeq++
        detailJob?.cancel()
        detailTranslateJob?.cancel()
        altSearchJob?.cancel()
        _state.value = _state.value.copy(
            detail = null,
            detailLoading = false,
            detailError = null,
            detailAlternatives = emptyList(),
            searchingAlternatives = false
        )
    }

    private fun launchBackgroundAlternativeSearch(
        reqId: Long,
        targetItem: VodItem,
        currentSourceId: String
    ) {
        val queryTitle = targetItem.title.substringBefore(" - ").substringBefore("(").trim()
        if (queryTitle.length < 2) return
        val otherSources = allKnownSources
            .filter { it.enabled && it.id != currentSourceId }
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

    private fun normalizeVodTitleKey(raw: String): String {
        val noParens = raw.replace(Regex("\\([^)]*\\)|\\[[^\\]]*\\]"), " ").trim()
        val decomposed = Normalizer.normalize(noParens, Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .replace('đ', 'd')
            .replace('Đ', 'd')
            .lowercase(Locale.US)
        return decomposed.replace(Regex("[^a-z0-9]"), "")
    }

    private fun filterAdultItems(items: List<VodItem>): List<VodItem> =
        if (hideAdultEnabled) items.filterNot { VodAdultContentFilter.isAdultItem(it) } else items

    private fun filterAdultCategories(categories: List<VodCategory>): List<VodCategory> =
        if (hideAdultEnabled) categories.filterNot { VodAdultContentFilter.isAdultCategory(it) } else categories

    private fun launchCategoryTranslation(sourceId: String, rawCats: List<VodCategory>) {
        catTranslateJob?.cancel()
        catTranslateJob = viewModelScope.launch {
            val viCats = filterAdultCategories(translator.translateCategories(rawCats))
            val cur = _state.value
            if (cur.activeSourceId == sourceId) {
                val stillValidSelected = cur.selectedCategoryId == "all" || viCats.any { it.id == cur.selectedCategoryId }
                _state.value = cur.copy(
                    categories = viCats,
                    selectedCategoryId = if (stillValidSelected) cur.selectedCategoryId else "all"
                )
            }
        }
    }

    private fun launchItemListTranslation(
        sourceId: String,
        categoryId: String,
        keyword: String,
        batchItems: List<VodItem>
    ) {
        if (batchItems.isEmpty()) return
        val translateLatin = !translator.isPagePredominantlyVietnamese(_state.value.items.ifEmpty { batchItems })
        listTranslateJob?.cancel()
        listTranslateJob = viewModelScope.launch {
            val translated = translator.translateItems(batchItems, translateLatin)
            val cur = _state.value
            if (cur.activeSourceId != sourceId || cur.selectedCategoryId != categoryId || cur.keyword != keyword) {
                return@launch
            }
            val mapById = translated.associateBy { it.id }
            val updatedList = filterAdultItems(cur.items.map { mapById[it.id] ?: it })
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
            _state.value = cur.copy(items = updatedList, detail = updatedDetail)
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
