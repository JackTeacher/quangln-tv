package com.quangln.tv.core.vod

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class VodUiState(
    val activeSourceId: String = BUILTIN_ARCHIVE_ID,
    val activeSourceName: String = BUILTIN_ARCHIVE_SOURCE.name,
    val sourceMode: VodSourceMode = VodSourceMode.ARCHIVE_ORG,
    val customApiUrl: String = "",
    val kidsOnly: Boolean = false,
    val categories: List<VodCategory> = ARCHIVE_VOD_CATEGORIES,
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
    val detailError: String? = null
) {
    val canLoadMore: Boolean
        get() = !loading && !loadingMore && page in 1 until pageCount

    val activeSourceLabel: String
        get() = when (sourceMode) {
            VodSourceMode.ARCHIVE_ORG -> "$activeSourceName • Miễn phí"
            VodSourceMode.CUSTOM_MACCMS -> activeSourceName.ifBlank {
                customApiUrl.substringAfter("://").substringBefore("/").ifBlank { "API tùy chỉnh" }
            }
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
    private var initialized = false

    fun syncSource(activeSource: VodApiSource, kidsOnly: Boolean) {
        val cleanCustomUrl = activeSource.baseUrl.trim()
        val hasValidUrl = cleanCustomUrl.startsWith("http://") || cleanCustomUrl.startsWith("https://")
        val targetSource = if (kidsOnly || activeSource.isBuiltIn || !hasValidUrl) {
            BUILTIN_ARCHIVE_SOURCE
        } else {
            activeSource
        }
        val targetMode = targetSource.resolvedMode

        val prev = _state.value
        val changed = !initialized ||
            prev.activeSourceId != targetSource.id ||
            prev.sourceMode != targetMode ||
            prev.customApiUrl != targetSource.baseUrl ||
            prev.kidsOnly != kidsOnly

        if (!changed) return
        initialized = true

        catJob?.cancel()
        catTranslateJob?.cancel()
        listJob?.cancel()
        listTranslateJob?.cancel()
        detailJob?.cancel()
        detailTranslateJob?.cancel()

        val targetCategories = if (targetMode == VodSourceMode.ARCHIVE_ORG) {
            if (kidsOnly) ARCHIVE_VOD_CATEGORIES.filter { it.kidsSafe } else ARCHIVE_VOD_CATEGORIES
        } else {
            listOf(VodCategory("all", "Tất cả", ""))
        }

        _state.value = prev.copy(
            activeSourceId = targetSource.id,
            activeSourceName = targetSource.name,
            sourceMode = targetMode,
            customApiUrl = targetSource.baseUrl,
            kidsOnly = kidsOnly,
            categories = targetCategories,
            selectedCategoryId = targetCategories.firstOrNull()?.id ?: "all",
            keyword = "",
            items = emptyList(),
            page = 0,
            pageCount = 1,
            total = 0,
            error = null,
            detail = null,
            detailLoading = false,
            detailError = null
        )

        if (targetMode == VodSourceMode.CUSTOM_MACCMS) {
            catJob = viewModelScope.launch {
                repository.fetchCustomCategories(targetSource.baseUrl).onSuccess { cats ->
                    if (cats.size > 1 && _state.value.activeSourceId == targetSource.id) {
                        val instantCats = translator.localizeCategoriesInstant(cats)
                        _state.value = _state.value.copy(categories = instantCats)
                        launchCategoryTranslation(targetSource.id, instantCats)
                    }
                }
            }
        }
        refresh()
    }

    fun refresh() {
        listJob?.cancel()
        listTranslateJob?.cancel()
        val s = _state.value
        val activeCat = s.categories.firstOrNull { it.id == s.selectedCategoryId }
            ?: s.categories.firstOrNull()
            ?: VodCategory("all", "Nổi bật", "collection:(feature_films)")

        _state.value = s.copy(loading = true, loadingMore = false, error = null)
        listJob = viewModelScope.launch {
            val result = when (s.sourceMode) {
                VodSourceMode.ARCHIVE_ORG ->
                    repository.fetchArchiveList(1, activeCat, s.keyword, s.kidsOnly)
                VodSourceMode.CUSTOM_MACCMS ->
                    repository.fetchCustomList(s.customApiUrl, 1, s.selectedCategoryId, s.keyword)
            }
            result.onSuccess { page ->
                if (_state.value.activeSourceId != s.activeSourceId) return@onSuccess
                val instantItems = page.items.map { translator.localizeItemInstant(it) }
                val shouldUpdateCats = page.dynamicCategories.size > 1 && _state.value.categories.size <= 1
                val updatedCats = if (shouldUpdateCats) {
                    translator.localizeCategoriesInstant(page.dynamicCategories)
                } else {
                    _state.value.categories
                }
                _state.value = _state.value.copy(
                    categories = updatedCats,
                    items = instantItems,
                    page = page.page,
                    pageCount = page.pageCount,
                    total = page.total,
                    loading = false,
                    error = null
                )
                if (shouldUpdateCats) {
                    launchCategoryTranslation(s.activeSourceId, updatedCats)
                }
                launchItemListTranslation(s.activeSourceId, s.selectedCategoryId, s.keyword, instantItems)
            }.onFailure { err ->
                _state.value = _state.value.copy(
                    loading = false,
                    error = err.message ?: "Không tải được danh sách phim"
                )
            }
        }
    }

    fun loadMore() {
        val s = _state.value
        if (!s.canLoadMore) return
        val activeCat = s.categories.firstOrNull { it.id == s.selectedCategoryId }
            ?: s.categories.firstOrNull()
            ?: VodCategory("all", "Nổi bật", "collection:(feature_films)")

        _state.value = s.copy(loadingMore = true)
        listJob = viewModelScope.launch {
            val result = when (s.sourceMode) {
                VodSourceMode.ARCHIVE_ORG ->
                    repository.fetchArchiveList(s.page + 1, activeCat, s.keyword, s.kidsOnly)
                VodSourceMode.CUSTOM_MACCMS ->
                    repository.fetchCustomList(s.customApiUrl, s.page + 1, s.selectedCategoryId, s.keyword)
            }
            result.onSuccess { page ->
                if (_state.value.activeSourceId != s.activeSourceId) return@onSuccess
                val instantPageItems = page.items.map { translator.localizeItemInstant(it) }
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
        val s = _state.value
        val sourceId = s.activeSourceId
        val translateLatin = !translator.isPagePredominantlyVietnamese(s.items)
        val instantItem = translator.localizeItemInstant(item)
        val needsResolve = instantItem.sourceMode == VodSourceMode.ARCHIVE_ORG || instantItem.episodes.isEmpty()

        _state.value = s.copy(
            detail = instantItem,
            detailLoading = needsResolve,
            detailError = null
        )

        if (!needsResolve) {
            launchDetailTranslation(sourceId, instantItem, translateLatin)
            return
        }

        detailJob = viewModelScope.launch {
            val result = when (instantItem.sourceMode) {
                VodSourceMode.ARCHIVE_ORG -> repository.fetchArchiveDetail(instantItem)
                VodSourceMode.CUSTOM_MACCMS -> repository.fetchCustomDetail(s.customApiUrl, instantItem)
            }
            result.onSuccess { full ->
                if (_state.value.activeSourceId != sourceId) return@onSuccess
                val instantFull = translator.localizeItemInstant(full).let { f ->
                    if (!translator.hasVietnameseDiacritics(f.title) && translator.hasVietnameseDiacritics(instantItem.title)) {
                        f.copy(title = instantItem.title)
                    } else {
                        f
                    }
                }
                _state.value = _state.value.copy(
                    detail = instantFull,
                    detailLoading = false,
                    detailError = if (instantFull.episodes.isEmpty()) "Phim chưa có nguồn phát khả dụng" else null
                )
                launchDetailTranslation(sourceId, instantFull, translateLatin)
            }.onFailure { err ->
                if (_state.value.activeSourceId != sourceId) return@onFailure
                _state.value = _state.value.copy(
                    detailLoading = false,
                    detailError = err.message ?: "Không tải được chi tiết phim"
                )
            }
        }
    }

    fun closeDetail() {
        detailJob?.cancel()
        detailTranslateJob?.cancel()
        _state.value = _state.value.copy(detail = null, detailLoading = false, detailError = null)
    }

    private fun launchCategoryTranslation(sourceId: String, rawCats: List<VodCategory>) {
        catTranslateJob?.cancel()
        catTranslateJob = viewModelScope.launch {
            val viCats = translator.translateCategories(rawCats)
            if (_state.value.activeSourceId == sourceId) {
                _state.value = _state.value.copy(categories = viCats)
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
            val updatedList = cur.items.map { mapById[it.id] ?: it }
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

    private fun launchDetailTranslation(sourceId: String, target: VodItem, translateLatin: Boolean) {
        detailTranslateJob?.cancel()
        detailTranslateJob = viewModelScope.launch {
            val translated = translator.translateDetail(target, translateLatin)
            val cur = _state.value
            if (cur.activeSourceId == sourceId && cur.detail?.id == target.id) {
                _state.value = cur.copy(detail = translated)
            }
        }
    }
}
