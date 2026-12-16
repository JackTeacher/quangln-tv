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
    private val repository: VodRepository = VodRepository()
) : ViewModel() {

    private val _state = MutableStateFlow(VodUiState())
    val state: StateFlow<VodUiState> = _state.asStateFlow()

    private var listJob: Job? = null
    private var detailJob: Job? = null
    private var catJob: Job? = null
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

        catJob?.cancel()
        if (targetMode == VodSourceMode.CUSTOM_MACCMS) {
            catJob = viewModelScope.launch {
                repository.fetchCustomCategories(targetSource.baseUrl).onSuccess { cats ->
                    if (cats.size > 1 && _state.value.activeSourceId == targetSource.id) {
                        _state.value = _state.value.copy(categories = cats)
                    }
                }
            }
        }
        refresh()
    }

    fun refresh() {
        listJob?.cancel()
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
                val updatedCats = if (page.dynamicCategories.size > 1 && _state.value.categories.size <= 1) {
                    page.dynamicCategories
                } else {
                    _state.value.categories
                }
                _state.value = _state.value.copy(
                    categories = updatedCats,
                    items = page.items,
                    page = page.page,
                    pageCount = page.pageCount,
                    total = page.total,
                    loading = false,
                    error = null
                )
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
                val merged = (_state.value.items + page.items).distinctBy { it.id }
                _state.value = _state.value.copy(
                    items = merged,
                    page = page.page,
                    pageCount = page.pageCount,
                    total = page.total,
                    loadingMore = false
                )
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
        val needsResolve = item.sourceMode == VodSourceMode.ARCHIVE_ORG || item.episodes.isEmpty()
        _state.value = _state.value.copy(
            detail = item,
            detailLoading = needsResolve,
            detailError = null
        )
        if (!needsResolve) return

        val s = _state.value
        detailJob = viewModelScope.launch {
            val result = when (item.sourceMode) {
                VodSourceMode.ARCHIVE_ORG -> repository.fetchArchiveDetail(item)
                VodSourceMode.CUSTOM_MACCMS -> repository.fetchCustomDetail(s.customApiUrl, item)
            }
            result.onSuccess { full ->
                _state.value = _state.value.copy(
                    detail = full,
                    detailLoading = false,
                    detailError = if (full.episodes.isEmpty()) "Phim chưa có nguồn phát khả dụng" else null
                )
            }.onFailure { err ->
                _state.value = _state.value.copy(
                    detailLoading = false,
                    detailError = err.message ?: "Không tải được chi tiết phim"
                )
            }
        }
    }

    fun closeDetail() {
        detailJob?.cancel()
        _state.value = _state.value.copy(detail = null, detailLoading = false, detailError = null)
    }
}
