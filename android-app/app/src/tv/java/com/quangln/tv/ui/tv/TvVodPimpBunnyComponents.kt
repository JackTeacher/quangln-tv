package com.quangln.tv.ui.tv

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface as M3Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Surface as TvSurface
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.quangln.tv.core.vod.PimpBunnyFilterState
import com.quangln.tv.core.vod.VodCategory
import com.quangln.tv.core.vod.VodFacetOption
import com.quangln.tv.core.vod.VodFollowedModel
import com.quangln.tv.core.vod.VodItem
import com.quangln.tv.core.vod.VodPimpBunnyAdapter
import com.quangln.tv.core.vod.VodPimpBunnyDuration
import com.quangln.tv.core.vod.VodPimpBunnyModelCategoryGroup
import com.quangln.tv.core.vod.VodPimpBunnyModelSort
import com.quangln.tv.core.vod.VodPimpBunnyModelType
import com.quangln.tv.core.vod.VodPimpBunnySort
import com.quangln.tv.core.vod.VodViewModel
import com.quangln.tv.ui.theme.LocalQuanglnColors
import java.util.Locale

private fun tvPbGroupLabel(group: VodPimpBunnyModelCategoryGroup): String {
    val base = when (group.id.lowercase(Locale.US)) {
        "location" -> "Địa điểm"
        "appearance" -> "Ngoại hình"
        "other" -> "Khác"
        else -> group.name
    }
    val total = if (group.total > 0) group.total else group.categories.size
    return if (total > 0) "$base ($total)" else base
}

@Composable
internal fun TvVodPimpBunnyFilterRibbon(
    filterState: PimpBunnyFilterState,
    webLoggedIn: Boolean,
    webSyncing: Boolean,
    vodViewModel: VodViewModel,
    onOpenLoginSync: () -> Unit,
    onOpenFilterDialog: () -> Unit
) {
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        item(key = "tv_pb_login") {
            val lbl = when {
                webSyncing -> "Đang đồng bộ..."
                webLoggedIn && filterState.accountUsername.isNotBlank() -> "✓ @${filterState.accountUsername}"
                webLoggedIn && filterState.accountUserId.isNotBlank() -> "✓ TK #${filterState.accountUserId}"
                webLoggedIn -> "✓ Đã đăng nhập"
                else -> "Đăng nhập & Đồng bộ"
            }
            TvFocusButton(label = lbl, selected = webLoggedIn, onClick = onOpenLoginSync)
        }
        item(key = "tv_pb_filter") {
            val count = listOf(
                filterState.sort != VodPimpBunnySort.LATEST,
                filterState.duration != VodPimpBunnyDuration.ANY,
                filterState.selectedModelPath.isNotBlank(),
                filterState.selectedTagSlug.isNotBlank(),
                filterState.selectedModelCategorySlugs.isNotEmpty()
            ).count { it }
            TvFocusButton(
                label = if (count > 0) "Bộ lọc / Model ($count)" else "Bộ lọc / Model",
                selected = count > 0,
                onClick = onOpenFilterDialog
            )
        }
        items(VodPimpBunnySort.entries, key = { "tv_pb_sort_${it.id}" }) { sort ->
            TvFocusButton(label = sort.label, selected = filterState.sort == sort, onClick = { vodViewModel.selectPimpBunnySort(sort) })
        }
        items(VodPimpBunnyDuration.entries.drop(1), key = { "tv_pb_dur_${it.id}" }) { dur ->
            val sel = filterState.duration == dur
            TvFocusButton(label = dur.label, selected = sel, onClick = {
                vodViewModel.selectPimpBunnyDuration(if (sel) VodPimpBunnyDuration.ANY else dur)
            })
        }
        if (filterState.selectedModelCategorySlugs.isNotEmpty()) {
            item(key = "tv_pb_mcat_clr") {
                TvFocusButton(
                    label = "✦ Lọc Creator (${filterState.selectedModelCategorySlugs.size}) ×",
                    selected = true,
                    onClick = { vodViewModel.clearPimpBunnyExtraFilter("model_categories") }
                )
            }
        }
        if (filterState.selectedModelPath.isNotBlank()) {
            item(key = "tv_pb_model_clr") {
                TvFocusButton(label = "★ ${filterState.selectedModelName} ×", selected = true, onClick = { vodViewModel.clearPimpBunnyExtraFilter("model") })
            }
        }
        if (filterState.selectedTagSlug.isNotBlank()) {
            item(key = "tv_pb_tag_clr") {
                TvFocusButton(label = "#${filterState.selectedTagLabel} ×", selected = true, onClick = { vodViewModel.clearPimpBunnyExtraFilter("tag") })
            }
        }
    }
}

@Composable
internal fun TvVodPaginationBar(
    currentPage: Int,
    pageCount: Int,
    loading: Boolean,
    onSelectPage: (Int) -> Unit
) {
    val safeCount = maxOf(pageCount, currentPage).coerceAtLeast(1)
    if (safeCount <= 1 && currentPage <= 1) return
    val colors = LocalQuanglnColors.current
    val startPage = (currentPage - 2).coerceAtLeast(1)
    val endPage = (startPage + 4).coerceAtMost(safeCount)
    val adjustedStart = (endPage - 4).coerceAtLeast(1)
    val pages = (adjustedStart..endPage).toList()

    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (currentPage > 1 && !loading) {
                TvFocusButton(label = "‹ Trang trước", onClick = { onSelectPage(currentPage - 1) })
            }
            if (adjustedStart > 1 && !loading) {
                TvFocusButton(label = "1", onClick = { onSelectPage(1) })
            }
            pages.forEach { p ->
                val active = p == currentPage
                TvFocusButton(
                    label = "$p",
                    selected = active,
                    onClick = { if (!loading && !active) onSelectPage(p) }
                )
            }
            if (currentPage < safeCount && !loading) {
                TvFocusButton(label = "Trang sau ›", onClick = { onSelectPage(currentPage + 1) })
            }
            if (endPage < safeCount && !loading) {
                TvFocusButton(label = "Cuối ($safeCount)", onClick = { onSelectPage(safeCount) })
            }
        }
        Text(
            text = if (loading) "Đang tải trang..." else "Trang $currentPage / $safeCount",
            color = colors.textSecondary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
internal fun TvVodPimpBunnyFilterDialog(
    categories: List<VodCategory>,
    selectedCategoryId: String,
    filterState: PimpBunnyFilterState,
    accent: Color,
    onSelectModelType: (VodPimpBunnyModelType) -> Unit,
    onOpenModelSearchKeyboard: () -> Unit,
    onReloadModelCategories: () -> Unit = {},
    onLoadModelsWithCategories: (List<String>, VodPimpBunnyModelSort) -> Unit = { _, _ -> },
    onSelectModelsPage: (Int) -> Unit = {},
    onApply: (
        String,
        VodPimpBunnySort,
        VodPimpBunnyDuration,
        String,
        String,
        String,
        String,
        List<String>,
        Map<String, String>,
        VodPimpBunnyModelSort
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    var tempCat by remember(selectedCategoryId) { mutableStateOf(selectedCategoryId) }
    var tempSort by remember(filterState.sort) { mutableStateOf(filterState.sort) }
    var tempDur by remember(filterState.duration) { mutableStateOf(filterState.duration) }
    var tempModelPath by remember(filterState.selectedModelPath) { mutableStateOf(filterState.selectedModelPath) }
    var tempModelName by remember(filterState.selectedModelName) { mutableStateOf(filterState.selectedModelName) }
    var tempTagSlug by remember(filterState.selectedTagSlug) { mutableStateOf(filterState.selectedTagSlug) }
    var tempTagLabel by remember(filterState.selectedTagLabel) { mutableStateOf(filterState.selectedTagLabel) }
    var tempModelCatSlugs by remember(filterState.selectedModelCategorySlugs) { mutableStateOf(filterState.selectedModelCategorySlugs) }
    var tempModelCatLabels by remember(filterState.selectedModelCategoryLabels) { mutableStateOf(filterState.selectedModelCategoryLabels) }
    var tempModelSort by remember(filterState.modelSort) { mutableStateOf(filterState.modelSort) }

    LaunchedEffect(Unit) {
        if (filterState.models.isEmpty() && !filterState.modelsLoading) {
            onSelectModelType(filterState.modelType)
        }
        if (filterState.modelCategoryGroups.isEmpty() && !filterState.modelCategoryGroupsLoading) {
            onReloadModelCategories()
        }
    }

    Box(
        modifier = Modifier.fillMaxSize().background(Color(0xD9020617)),
        contentAlignment = Alignment.Center
    ) {
        M3Surface(
            color = colors.surface900,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
            modifier = Modifier.fillMaxWidth(0.88f).heightIn(max = 600.dp)
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                TvPbFilterHeader(
                    onReset = {
                        tempCat = "all"
                        tempSort = VodPimpBunnySort.LATEST
                        tempDur = VodPimpBunnyDuration.ANY
                        tempModelPath = ""
                        tempModelName = ""
                        tempTagSlug = ""
                        tempTagLabel = ""
                        tempModelCatSlugs = emptyList()
                        tempModelCatLabels = emptyMap()
                        tempModelSort = VodPimpBunnyModelSort.MOST_VIEWED
                    },
                    onDismiss = onDismiss,
                    onApply = {
                        onApply(
                            tempCat,
                            tempSort,
                            tempDur,
                            tempModelPath,
                            tempModelName,
                            tempTagSlug,
                            tempTagLabel,
                            tempModelCatSlugs,
                            tempModelCatLabels,
                            tempModelSort
                        )
                        onDismiss()
                    }
                )
                Spacer(Modifier.height(12.dp))
                Column(
                    modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    TvPbSortAndCategoriesSection(
                        categories = categories,
                        tempCat = tempCat,
                        tempSort = tempSort,
                        tempDur = tempDur,
                        onSelectSort = { tempSort = it },
                        onSelectDur = { tempDur = it },
                        onSelectCat = { cId ->
                            tempCat = cId
                            tempTagSlug = ""
                            tempTagLabel = ""
                            tempModelPath = ""
                            tempModelName = ""
                        }
                    )
                    TvPbModelCategoryTabsSection(
                        groups = filterState.modelCategoryGroups,
                        loading = filterState.modelCategoryGroupsLoading,
                        selectedSlugs = tempModelCatSlugs,
                        selectedLabels = tempModelCatLabels,
                        accent = accent,
                        onToggleSlug = { slug, label ->
                            if (slug in tempModelCatSlugs) {
                                tempModelCatSlugs = tempModelCatSlugs.filterNot { it == slug }
                                tempModelCatLabels = tempModelCatLabels - slug
                            } else if (tempModelCatSlugs.size < VodPimpBunnyAdapter.MAX_MODEL_CATEGORIES) {
                                tempModelCatSlugs = tempModelCatSlugs + slug
                                tempModelCatLabels = tempModelCatLabels + (slug to label)
                            }
                        },
                        onClearAll = {
                            tempModelCatSlugs = emptyList()
                            tempModelCatLabels = emptyMap()
                        },
                        onReload = onReloadModelCategories,
                        onFilterModels = {
                            tempModelPath = ""
                            tempModelName = ""
                            tempTagSlug = ""
                            tempTagLabel = ""
                            onLoadModelsWithCategories(tempModelCatSlugs, tempModelSort)
                        }
                    )
                    TvPbModelDirectorySection(
                        filterState = filterState,
                        tempModelPath = tempModelPath,
                        tempModelSort = tempModelSort,
                        onSelectModelType = onSelectModelType,
                        onSelectModelSort = { ms ->
                            tempModelSort = ms
                            onLoadModelsWithCategories(tempModelCatSlugs, ms)
                        },
                        onOpenModelSearchKeyboard = onOpenModelSearchKeyboard,
                        onSelectModel = { path, name ->
                            tempModelPath = path
                            tempModelName = name
                            if (path.isNotBlank()) {
                                tempTagSlug = ""
                                tempTagLabel = ""
                            }
                        },
                        onSelectModelsPage = onSelectModelsPage
                    )
                    TvPbPopularTagsSection(
                        popularTags = filterState.popularTags,
                        selectedTagSlug = tempTagSlug,
                        onToggleTag = { slug, label ->
                            if (tempTagSlug == slug) {
                                tempTagSlug = ""
                                tempTagLabel = ""
                            } else {
                                tempTagSlug = slug
                                tempTagLabel = label
                                tempModelPath = ""
                                tempModelName = ""
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun TvPbFilterHeader(
    onReset: () -> Unit,
    onDismiss: () -> Unit,
    onApply: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text("Bộ lọc đầy đủ (D-Pad)", color = colors.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
            Text(
                "Địa điểm, Ngoại hình, Khác, Chuyên mục, Model & Tag từ trang web",
                color = colors.textSecondary,
                fontSize = 12.sp
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TvFocusButton(label = "Đặt lại", onClick = onReset)
            TvFocusButton(label = "Hủy", onClick = onDismiss)
            TvFocusButton(label = "Áp dụng", selected = true, onClick = onApply)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TvPbSortAndCategoriesSection(
    categories: List<VodCategory>,
    tempCat: String,
    tempSort: VodPimpBunnySort,
    tempDur: VodPimpBunnyDuration,
    onSelectSort: (VodPimpBunnySort) -> Unit,
    onSelectDur: (VodPimpBunnyDuration) -> Unit,
    onSelectCat: (String) -> Unit
) {
    val colors = LocalQuanglnColors.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Sắp xếp & Thời lượng", color = colors.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            VodPimpBunnySort.entries.forEach { s ->
                TvFocusButton(s.label, selected = tempSort == s, onClick = { onSelectSort(s) })
            }
            VodPimpBunnyDuration.entries.forEach { d ->
                TvFocusButton(d.label, selected = tempDur == d, onClick = { onSelectDur(d) })
            }
        }
        Text("Chuyên mục", color = colors.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            categories.forEach { c ->
                TvFocusButton(c.name, selected = tempCat == c.id, onClick = { onSelectCat(c.id) })
            }
        }
    }
}

@Composable
private fun TvPbModelCategoryTabsSection(
    groups: List<VodPimpBunnyModelCategoryGroup>,
    loading: Boolean,
    selectedSlugs: List<String>,
    selectedLabels: Map<String, String>,
    accent: Color,
    onToggleSlug: (String, String) -> Unit,
    onClearAll: () -> Unit,
    onReload: () -> Unit,
    onFilterModels: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    val effectiveGroups = if (groups.isNotEmpty()) groups else VodPimpBunnyAdapter.FALLBACK_MODEL_CATEGORY_GROUPS
    var activeGroupId by remember(effectiveGroups) {
        mutableStateOf(effectiveGroups.firstOrNull()?.id ?: "location")
    }
    val activeGroup = effectiveGroups.firstOrNull { it.id == activeGroupId } ?: effectiveGroups.first()
    val limitReached = selectedSlugs.size >= VodPimpBunnyAdapter.MAX_MODEL_CATEGORIES

    M3Surface(
        color = colors.surface800.copy(alpha = 0.55f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, if (selectedSlugs.isNotEmpty()) accent.copy(alpha = 0.55f) else colors.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Lọc Creator (${selectedSlugs.size}/${VodPimpBunnyAdapter.MAX_MODEL_CATEGORIES})",
                    color = colors.textPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
                effectiveGroups.forEach { grp ->
                    TvFocusButton(
                        label = tvPbGroupLabel(grp),
                        selected = grp.id == activeGroup.id,
                        onClick = { activeGroupId = grp.id }
                    )
                }
                if (loading) {
                    CircularProgressIndicator(color = accent, strokeWidth = 2.dp, modifier = Modifier.height(18.dp))
                }
                TvFocusButton(label = "↻ Tải web", onClick = onReload)
                if (selectedSlugs.isNotEmpty()) {
                    TvFocusButton(label = "Xóa chọn", onClick = onClearAll)
                }
                TvFocusButton(
                    label = if (selectedSlugs.isNotEmpty()) "Lọc Model (${selectedSlugs.size})" else "Lọc Model",
                    selected = selectedSlugs.isNotEmpty(),
                    onClick = onFilterModels
                )
            }
            if (selectedSlugs.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(selectedSlugs, key = { "tv_pb_selcat_$it" }) { slug ->
                        val lbl = selectedLabels[slug] ?: slug
                        TvFocusButton(label = "✓ $lbl ×", selected = true, onClick = { onToggleSlug(slug, lbl) })
                    }
                }
            }
            val rows = remember(activeGroup) { activeGroup.categories.take(120).chunked(2) }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(rows, key = { col -> "tv_pb_col_${activeGroup.id}_${col.joinToString("_") { it.slug }}" }) { col ->
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        col.forEach { opt ->
                            val checked = opt.slug in selectedSlugs
                            val disabled = limitReached && !checked
                            val txt = if (checked) "✓ ${opt.name}" else opt.name
                            TvFocusButton(
                                label = txt,
                                selected = checked,
                                onClick = { if (!disabled) onToggleSlug(opt.slug, opt.name) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TvPbModelDirectorySection(
    filterState: PimpBunnyFilterState,
    tempModelPath: String,
    tempModelSort: VodPimpBunnyModelSort,
    onSelectModelType: (VodPimpBunnyModelType) -> Unit,
    onSelectModelSort: (VodPimpBunnyModelSort) -> Unit,
    onOpenModelSearchKeyboard: () -> Unit,
    onSelectModel: (String, String) -> Unit,
    onSelectModelsPage: (Int) -> Unit
) {
    val colors = LocalQuanglnColors.current
    val isSearching = filterState.modelSearchQuery.trim().length >= 2
    val shownModels = if (isSearching) filterState.modelSearchResults else filterState.models

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Model / Creator", color = colors.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            TvFocusButton(label = "Tìm Model...", onClick = onOpenModelSearchKeyboard)
            VodPimpBunnyModelType.entries.forEach { mt ->
                TvFocusButton(mt.label, selected = filterState.modelType == mt, onClick = { onSelectModelType(mt) })
            }
            VodPimpBunnyModelSort.entries.forEach { ms ->
                TvFocusButton(ms.label, selected = tempModelSort == ms, onClick = { onSelectModelSort(ms) })
            }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item(key = "tv_pb_m_all") {
                TvFocusButton("Tất cả", selected = tempModelPath.isBlank(), onClick = { onSelectModel("", "") })
            }
            items(shownModels.take(30), key = { "tv_pb_m_${it.key}" }) { m ->
                val path = m.category.ifBlank { "/models/${m.slug}/" }
                TvFocusButton(m.displayName, selected = tempModelPath == path, onClick = { onSelectModel(path, m.displayName) })
            }
        }
        if (!isSearching && filterState.modelsPageCount > 1) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (filterState.modelsPage > 1 && !filterState.modelsLoading) {
                    TvFocusButton("‹ Trước", onClick = { onSelectModelsPage(filterState.modelsPage - 1) })
                }
                Text(
                    text = "Trang Model ${filterState.modelsPage} / ${filterState.modelsPageCount}",
                    color = colors.textSecondary,
                    fontSize = 12.sp
                )
                if (filterState.modelsPage < filterState.modelsPageCount && !filterState.modelsLoading) {
                    TvFocusButton("Sau ›", onClick = { onSelectModelsPage(filterState.modelsPage + 1) })
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TvPbPopularTagsSection(
    popularTags: List<VodFacetOption>,
    selectedTagSlug: String,
    onToggleTag: (String, String) -> Unit
) {
    if (popularTags.isEmpty()) return
    val colors = LocalQuanglnColors.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Tag phổ biến", color = colors.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            popularTags.take(30).forEach { t ->
                TvFocusButton(t.name, selected = selectedTagSlug == t.slug, onClick = { onToggleTag(t.slug, t.name) })
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
internal fun TvVodPimpBunnyAccountPanel(
    followedModels: List<VodFollowedModel>,
    feedItems: List<VodItem>,
    filterState: PimpBunnyFilterState,
    webLoggedIn: Boolean,
    webSyncing: Boolean,
    webStatusNote: String?,
    feedLoading: Boolean,
    feedError: String?,
    accent: Color,
    onOpenWebLogin: () -> Unit,
    onResyncWeb: () -> Unit,
    onSelectAccountTab: (String) -> Unit,
    onOpenModelVideos: (VodFollowedModel) -> Unit,
    onRefreshFeed: () -> Unit,
    onOpenVideoDetail: (VodItem) -> Unit
) {
    val colors = LocalQuanglnColors.current
    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        M3Surface(
            color = colors.surface900,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, if (webLoggedIn) Color(0xFF22C55E).copy(alpha = 0.55f) else colors.borderSubtle),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = if (webLoggedIn) {
                            "Tài khoản đã đồng bộ${if (filterState.accountUsername.isNotBlank()) " @${filterState.accountUsername}" else if (filterState.accountUserId.isNotBlank()) " #${filterState.accountUserId}" else ""}"
                        } else {
                            "Đồng bộ Subscriptions & Playlist từ tài khoản Web"
                        },
                        color = colors.textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = webStatusNote ?: "${followedModels.size} model • ${filterState.accountPlaylists.size} playlist",
                        color = colors.textSecondary,
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                TvFocusButton(label = if (webLoggedIn) "Mở Web" else "Đăng nhập Web", selected = !webLoggedIn, onClick = onOpenWebLogin)
                TvFocusButton(label = if (webSyncing) "Đang đồng bộ..." else "↻ Đồng bộ", onClick = onResyncWeb)
                TvFocusButton(label = "↻", onClick = onRefreshFeed)
            }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item(key = "tv_pb_acc_subs") {
                TvFocusButton("Đăng ký (${followedModels.size})", selected = filterState.selectedAccountTab == "subscriptions", onClick = {
                    onSelectAccountTab("subscriptions")
                })
            }
            items(filterState.accountPlaylists, key = { "tv_pb_pl_${it.id}" }) { pl ->
                val tabKey = "playlist:${pl.url}"
                TvFocusButton(pl.title, selected = filterState.selectedAccountTab == tabKey, onClick = {
                    onSelectAccountTab(tabKey)
                })
            }
            items(followedModels.take(12), key = { "tv_pb_m_${it.key}" }) { m ->
                TvFocusButton("★ ${m.displayName}", onClick = { onOpenModelVideos(m) })
            }
        }
        when {
            feedLoading -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = accent)
            }
            !feedError.isNullOrBlank() -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(feedError, color = colors.warning, fontSize = 13.sp)
            }
            feedItems.isEmpty() -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Chưa có video. Bấm \"Đăng nhập Web\" → đăng nhập → \"✓ Đồng bộ\".", color = colors.textSecondary, fontSize = 13.sp)
            }
            else -> LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(feedItems, key = { "tv_pb_feed_${it.id}" }) { item ->
                    val context = LocalContext.current
                    val req = remember(item.posterUrl, item.referer, context) {
                        if (item.posterUrl.isNotBlank()) {
                            ImageRequest.Builder(context)
                                .data(item.posterUrl)
                                .apply { if (item.referer.isNotBlank()) addHeader("Referer", item.referer) }
                                .crossfade(true)
                                .build()
                        } else null
                    }
                    TvSurface(
                        onClick = { onOpenVideoDetail(item) },
                        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(12.dp)),
                        colors = ClickableSurfaceDefaults.colors(containerColor = colors.surface900, focusedContainerColor = colors.surface800),
                        border = ClickableSurfaceDefaults.border(focusedBorder = Border(BorderStroke(2.dp, accent), shape = RoundedCornerShape(12.dp))),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            Box(modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f).background(Color(0xFF0F172A))) {
                                if (req != null) {
                                    AsyncImage(model = req, contentDescription = item.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                }
                                Box(modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xAA020617)))))
                                if (item.remarks.isNotBlank()) {
                                    Text(item.remarks, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp))
                                }
                            }
                            Text(
                                text = item.title,
                                color = colors.textPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun TvVodActiveAccountFollowingPanel(
    state: com.quangln.tv.core.vod.VodUiState,
    activeSource: com.quangln.tv.core.vod.VodApiSource?,
    visibleFollowedModels: List<VodFollowedModel>,
    accent: Color,
    vodViewModel: VodViewModel,
    onOpenWebSession: (url: String, mode: String) -> Unit,
    onResyncWeb: () -> Unit,
    onOpenModelProfile: (VodFollowedModel) -> Unit,
    onOpenDetail: (VodItem) -> Unit
) {
    if (state.pimpBunnyFilter.enabled) {
        TvVodPimpBunnyAccountPanel(
            followedModels = visibleFollowedModels,
            feedItems = state.followingFeedItems,
            filterState = state.pimpBunnyFilter,
            webLoggedIn = state.webFollowLoggedIn,
            webSyncing = state.webFollowSyncing,
            webStatusNote = state.webFollowStatusNote,
            feedLoading = state.followingFeedLoading,
            feedError = state.followingFeedError,
            accent = accent,
            onOpenWebLogin = {
                val origin = com.quangln.tv.core.vod.VodPimpBunnyAdapter.normalizeSiteRoot(activeSource?.baseUrl.orEmpty())
                onOpenWebSession("$origin/?login", "pb_login_sync")
            },
            onResyncWeb = onResyncWeb,
            onSelectAccountTab = { tab -> vodViewModel.selectPimpBunnyAccountTab(tab, visibleFollowedModels) },
            onOpenModelVideos = onOpenModelProfile,
            onRefreshFeed = { vodViewModel.loadFollowingFeed(models = visibleFollowedModels) },
            onOpenVideoDetail = onOpenDetail
        )
    } else if (state.stripchatFilter.enabled) {
        TvVodStripchatFollowingPanel(
            followedModels = visibleFollowedModels,
            feedItems = state.followingFeedItems,
            accountUsername = state.stripchatFilter.accountUsername,
            webLoggedIn = state.webFollowLoggedIn,
            webSyncing = state.webFollowSyncing,
            webStatusNote = state.webFollowStatusNote,
            feedLoading = state.followingFeedLoading,
            feedError = state.followingFeedError,
            accent = accent,
            onOpenWebLogin = {
                val origin = com.quangln.tv.core.vod.VodStripchatAdapter.normalizeSiteRoot(activeSource?.baseUrl.orEmpty())
                onOpenWebSession("$origin/favorites", "sc_login_sync")
            },
            onResyncWeb = onResyncWeb,
            onRefreshFeed = { vodViewModel.loadFollowingFeed(models = visibleFollowedModels) },
            onOpenLiveRoom = onOpenDetail
        )
    }
}

@Composable
internal fun TvVodExtraSourceFilterRibbons(
    state: com.quangln.tv.core.vod.VodUiState,
    activeSource: com.quangln.tv.core.vod.VodApiSource?,
    accent: Color,
    vodViewModel: VodViewModel,
    onOpenWebSession: (url: String, mode: String) -> Unit,
    onToggleVl4k: () -> Unit,
    onSelectVlSort: (com.quangln.tv.core.vod.VodVideoLibrarySort) -> Unit,
    onOpenVlFacetPicker: (String) -> Unit,
    onClearVlFacet: (String) -> Unit
) {
    if (state.pimpBunnyFilter.enabled && activeSource != null) {
        TvVodPimpBunnyFilterRibbon(
            filterState = state.pimpBunnyFilter,
            webLoggedIn = state.webFollowLoggedIn,
            webSyncing = state.webFollowSyncing,
            vodViewModel = vodViewModel,
            onOpenLoginSync = {
                val origin = com.quangln.tv.core.vod.VodPimpBunnyAdapter.normalizeSiteRoot(activeSource.baseUrl)
                onOpenWebSession("$origin/?login", "pb_login_sync")
            },
            onOpenFilterDialog = { onOpenVlFacetPicker("pb_filter") }
        )
    }
    if (state.stripchatFilter.enabled && activeSource != null) {
        TvVodStripchatFilterRibbon(
            filterState = state.stripchatFilter,
            webLoggedIn = state.webFollowLoggedIn,
            webSyncing = state.webFollowSyncing,
            accent = accent,
            vodViewModel = vodViewModel,
            onOpenLoginSync = {
                val origin = com.quangln.tv.core.vod.VodStripchatAdapter.normalizeSiteRoot(activeSource.baseUrl)
                onOpenWebSession("$origin/favorites", "sc_login_sync")
            },
            onOpenFilterDialog = { onOpenVlFacetPicker("sc_filter") }
        )
    }
    if (state.videoLibraryFilter.enabled) {
        TvVodVideoLibraryFilterRibbon(
            filterState = state.videoLibraryFilter,
            accent = accent,
            onToggle4k = onToggleVl4k,
            onSelectSort = onSelectVlSort,
            onOpenFacetPicker = onOpenVlFacetPicker,
            onClearFacet = onClearVlFacet
        )
    }
}
