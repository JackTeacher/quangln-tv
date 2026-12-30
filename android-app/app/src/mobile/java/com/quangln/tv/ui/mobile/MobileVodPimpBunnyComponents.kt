package com.quangln.tv.ui.mobile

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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardDoubleArrowLeft
import androidx.compose.material.icons.rounded.KeyboardDoubleArrowRight
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.quangln.tv.core.vod.PimpBunnyFilterState
import com.quangln.tv.core.vod.VodCapabilityFilter
import com.quangln.tv.core.vod.VodCategory
import com.quangln.tv.core.vod.VodFollowedModel
import com.quangln.tv.core.vod.VodItem
import com.quangln.tv.core.vod.VodPimpBunnyAdapter
import com.quangln.tv.core.vod.VodPimpBunnyDuration
import com.quangln.tv.core.vod.VodPimpBunnyModelCategoryGroup
import com.quangln.tv.core.vod.VodPimpBunnyModelSort
import com.quangln.tv.core.vod.VodPimpBunnyModelType
import com.quangln.tv.core.vod.VodPimpBunnySort
import com.quangln.tv.core.vod.VodPinnedFilterShelf
import com.quangln.tv.core.vod.VodTasteEngine
import com.quangln.tv.ui.theme.LocalQuanglnColors
import java.util.Locale

@Composable
internal fun MobileVodPimpBunnyQuickBar(
    filterState: PimpBunnyFilterState,
    webLoggedIn: Boolean,
    webSyncing: Boolean,
    accent: Color,
    onOpenLoginSync: () -> Unit,
    onOpenFilterModal: () -> Unit,
    onSelectSort: (VodPimpBunnySort) -> Unit,
    onSelectDuration: (VodPimpBunnyDuration) -> Unit,
    onClearModel: () -> Unit,
    onClearTag: () -> Unit,
    onClearModelCategories: () -> Unit = {}
) {
    val colors = LocalQuanglnColors.current
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 2.dp, bottom = 4.dp),
        contentPadding = PaddingValues(horizontal = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        item(key = "pb_login_sync") {
            val label = when {
                webSyncing -> "Đang đồng bộ..."
                webLoggedIn && filterState.accountUsername.isNotBlank() -> "✓ @${filterState.accountUsername}"
                webLoggedIn && filterState.accountUserId.isNotBlank() -> "✓ TK #${filterState.accountUserId}"
                webLoggedIn -> "✓ Đã đăng nhập"
                else -> "Đăng nhập & Đồng bộ"
            }
            Surface(
                onClick = onOpenLoginSync,
                color = if (webLoggedIn) Color(0xFF14532D) else accent.copy(alpha = 0.2f),
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, if (webLoggedIn) Color(0xFF22C55E) else accent)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (webSyncing) {
                        CircularProgressIndicator(color = accent, strokeWidth = 2.dp, modifier = Modifier.size(13.dp))
                    } else {
                        Icon(
                            imageVector = if (webLoggedIn) Icons.Rounded.Sync else Icons.Rounded.AccountCircle,
                            contentDescription = null,
                            tint = if (webLoggedIn) Color(0xFF86EFAC) else accent,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Text(
                        text = label,
                        color = if (webLoggedIn) Color(0xFFDCFCE7) else Color.White,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
        }
        item(key = "pb_filters_btn") {
            val count = listOf(
                filterState.sort != VodPimpBunnySort.LATEST,
                filterState.duration != VodPimpBunnyDuration.ANY,
                filterState.selectedModelPath.isNotBlank(),
                filterState.selectedTagSlug.isNotBlank(),
                filterState.selectedModelCategorySlugs.isNotEmpty()
            ).count { it }
            Surface(
                onClick = onOpenFilterModal,
                color = if (count > 0) accent.copy(alpha = 0.2f) else colors.surface800,
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, if (count > 0) accent else colors.borderSubtle)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        Icons.Rounded.Tune,
                        contentDescription = null,
                        tint = if (count > 0) accent else colors.textSecondary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = if (count > 0) "Bộ lọc ($count)" else "Bộ lọc / Model",
                        color = if (count > 0) accent else colors.textPrimary,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
        items(VodPimpBunnySort.entries, key = { "pb_sort_${it.id}" }) { sort ->
            MobilePbChip(sort.label, filterState.sort == sort, accent) { onSelectSort(sort) }
        }
        items(VodPimpBunnyDuration.entries.drop(1), key = { "pb_dur_${it.id}" }) { dur ->
            val selected = filterState.duration == dur
            MobilePbChip(dur.label, selected, accent) {
                onSelectDuration(if (selected) VodPimpBunnyDuration.ANY else dur)
            }
        }
        if (filterState.selectedModelCategorySlugs.isNotEmpty()) {
            item(key = "pb_active_mcats") {
                val slugs = filterState.selectedModelCategorySlugs
                val pillLabel = if (slugs.size == 1) {
                    "✦ ${filterState.selectedModelCategoryLabels[slugs[0]] ?: slugs[0]}"
                } else {
                    "✦ Lọc Creator (${slugs.size})"
                }
                MobilePbClearPill(pillLabel, accent, onClearModelCategories)
            }
        }
        if (filterState.selectedModelPath.isNotBlank()) {
            item(key = "pb_active_model") {
                MobilePbClearPill("★ ${filterState.selectedModelName.ifBlank { "Model" }}", accent, onClearModel)
            }
        }
        if (filterState.selectedTagSlug.isNotBlank()) {
            item(key = "pb_active_tag") {
                MobilePbClearPill("#${filterState.selectedTagLabel.ifBlank { filterState.selectedTagSlug }}", accent, onClearTag)
            }
        }
    }
}

@Composable
private fun MobilePbChip(
    label: String,
    selected: Boolean,
    accent: Color,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    Surface(
        onClick = onClick,
        enabled = enabled,
        color = if (selected) accent else colors.surface800,
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(1.dp, if (selected) accent else colors.borderSubtle)
    ) {
        Text(
            text = label,
            color = when {
                selected -> colors.onAccent
                enabled -> colors.textSecondary
                else -> colors.textSecondary.copy(alpha = 0.45f)
            },
            fontSize = 11.5.sp,
            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun MobilePbClearPill(label: String, accent: Color, onClear: () -> Unit) {
    Surface(
        onClick = onClear,
        color = accent.copy(alpha = 0.22f),
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(1.dp, accent)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(label, color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            Icon(Icons.Rounded.Close, contentDescription = "Bỏ lọc", tint = Color.White, modifier = Modifier.size(13.dp))
        }
    }
}

private fun pbGroupDisplayLabel(group: VodPimpBunnyModelCategoryGroup): String {
    val base = when (group.id.lowercase(Locale.US)) {
        "location" -> "Địa điểm"
        "appearance" -> "Ngoại hình"
        "other" -> "Khác"
        else -> group.name
    }
    val count = if (group.total > 0) group.total else group.categories.size
    return if (count > 0) "$base ($count)" else base
}

@Composable
internal fun MobileVodPimpBunnyFilterModal(
    categories: List<VodCategory>,
    selectedCategoryId: String,
    filterState: PimpBunnyFilterState,
    accent: Color,
    onSelectModelType: (VodPimpBunnyModelType) -> Unit,
    onSearchModelQueryChange: (String) -> Unit,
    onReloadModelCategories: () -> Unit = {},
    onLoadModelsWithCategories: (List<String>, VodPimpBunnyModelSort) -> Unit = { _, _ -> },
    onSelectModelsPage: (Int) -> Unit = {},
    capabilityFilter: VodCapabilityFilter = VodCapabilityFilter(),
    sourceId: String = "",
    sourceName: String = "",
    onApplyCapability: (VodCapabilityFilter) -> Unit = {},
    onPinShelf: ((VodPinnedFilterShelf) -> Unit)? = null,
    onApply: (
        categoryId: String,
        sort: VodPimpBunnySort,
        duration: VodPimpBunnyDuration,
        modelPath: String,
        modelName: String,
        tagSlug: String,
        tagLabel: String,
        modelCategorySlugs: List<String>,
        modelCategoryLabels: Map<String, String>,
        modelSort: VodPimpBunnyModelSort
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
    var tempCap by remember(capabilityFilter) { mutableStateOf(capabilityFilter) }

    LaunchedEffect(Unit) {
        if (filterState.models.isEmpty() && !filterState.modelsLoading) {
            onSelectModelType(filterState.modelType)
        }
        if (filterState.modelCategoryGroups.isEmpty() && !filterState.modelCategoryGroupsLoading) {
            onReloadModelCategories()
        }
    }

    val maxDialogHeight = (LocalConfiguration.current.screenHeightDp * 0.80f).dp.coerceIn(360.dp, 680.dp)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Surface(
            color = colors.surface900,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, colors.borderSubtle),
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(vertical = 12.dp)
                .heightIn(max = maxDialogHeight)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                MobilePbFilterHeader(onDismiss = onDismiss)
                Spacer(Modifier.height(10.dp))
                Column(
                    modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    MobilePbSortAndDurationSection(
                        tempSort = tempSort,
                        tempDur = tempDur,
                        accent = accent,
                        onSortChange = { tempSort = it },
                        onDurationChange = { tempDur = it }
                    )
                    Text("Chất lượng & Trình phát", color = colors.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    MobileCapabilityToggleGrid(
                        filter = tempCap,
                        accent = accent,
                        onToggle = { flag -> tempCap = tempCap.toggle(flag) }
                    )
                    MobilePbCategoriesSection(
                        categories = categories,
                        selectedCategoryId = tempCat,
                        accent = accent,
                        onSelectCategory = { cid ->
                            tempCat = cid
                            tempTagSlug = ""
                            tempTagLabel = ""
                            tempModelPath = ""
                            tempModelName = ""
                        }
                    )
                    MobilePbModelCategoryTabsSection(
                        groups = filterState.modelCategoryGroups,
                        loading = filterState.modelCategoryGroupsLoading,
                        fromLive = filterState.modelCategoryGroupsLiveLoaded,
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
                        onPreviewModels = {
                            tempModelPath = ""
                            tempModelName = ""
                            tempTagSlug = ""
                            tempTagLabel = ""
                            onLoadModelsWithCategories(tempModelCatSlugs, tempModelSort)
                        }
                    )
                    MobilePbModelDirectorySection(
                        filterState = filterState,
                        tempModelPath = tempModelPath,
                        tempModelName = tempModelName,
                        tempModelSort = tempModelSort,
                        accent = accent,
                        onSelectModelType = onSelectModelType,
                        onSelectModelSort = { ms ->
                            tempModelSort = ms
                            onLoadModelsWithCategories(tempModelCatSlugs, ms)
                        },
                        onSearchModelQueryChange = onSearchModelQueryChange,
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
                    MobilePbPopularTagsSection(
                        popularTags = filterState.popularTags,
                        selectedTagSlug = tempTagSlug,
                        accent = accent,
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
                Spacer(Modifier.height(12.dp))
                MobilePbFilterFooter(
                    accent = accent,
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
                        tempCap = VodCapabilityFilter()
                    },
                    onPinShelf = onPinShelf?.let { pinFn ->
                        {
                            val catName = categories.firstOrNull { it.id == tempCat }?.name.orEmpty()
                            val extras = buildList {
                                if (tempModelCatSlugs.isNotEmpty()) add("${tempModelCatSlugs.size} tiêu chí")
                                if (tempDur != VodPimpBunnyDuration.ANY) add(tempDur.label)
                            }
                            pinFn(
                                VodPinnedFilterShelf(
                                    id = "shelf_${System.currentTimeMillis()}_${tempCat.hashCode()}",
                                    label = VodTasteEngine.buildDefaultShelfLabel(catName, "", "all", tempCap, extras),
                                    sourceId = sourceId,
                                    sourceName = sourceName,
                                    categoryId = tempCat,
                                    categoryLabel = if (tempCat == "all") "" else catName,
                                    only4k = tempCap.only4k,
                                    exoOnly = tempCap.exoOnly,
                                    vietsubOnly = tempCap.vietsubOnly,
                                    hideWatched = tempCap.hideWatched,
                                    pbSortId = tempSort.id,
                                    pbDurationId = tempDur.id,
                                    pbModelCatSlugs = tempModelCatSlugs,
                                    pbModelCatLabels = tempModelCatLabels,
                                    createdAtMs = System.currentTimeMillis()
                                )
                            )
                        }
                    },
                    onDismiss = onDismiss,
                    onApply = {
                        onApplyCapability(tempCap)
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
            }
        }
    }
}

@Composable
private fun MobilePbFilterHeader(onDismiss: () -> Unit) {
    val colors = LocalQuanglnColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text("Bộ lọc đầy đủ", color = colors.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
            Text(
                "Địa điểm, Ngoại hình, Khác, Chuyên mục, Model & Tag",
                color = colors.textSecondary,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Surface(onClick = onDismiss, color = colors.surface800, shape = CircleShape, modifier = Modifier.size(32.dp)) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Close, contentDescription = "Đóng", tint = colors.textPrimary, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MobilePbSortAndDurationSection(
    tempSort: VodPimpBunnySort,
    tempDur: VodPimpBunnyDuration,
    accent: Color,
    onSortChange: (VodPimpBunnySort) -> Unit,
    onDurationChange: (VodPimpBunnyDuration) -> Unit
) {
    val colors = LocalQuanglnColors.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Sắp xếp video", color = colors.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            VodPimpBunnySort.entries.forEach { s ->
                MobilePbChip(s.label, tempSort == s, accent) { onSortChange(s) }
            }
        }
        Text("Thời lượng video", color = colors.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            VodPimpBunnyDuration.entries.forEach { d ->
                MobilePbChip(d.label, tempDur == d, accent) { onDurationChange(d) }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MobilePbCategoriesSection(
    categories: List<VodCategory>,
    selectedCategoryId: String,
    accent: Color,
    onSelectCategory: (String) -> Unit
) {
    val colors = LocalQuanglnColors.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Chuyên mục (${(categories.size - 1).coerceAtLeast(0)})", color = colors.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            categories.forEach { c ->
                MobilePbChip(c.name, selectedCategoryId == c.id, accent) { onSelectCategory(c.id) }
            }
        }
    }
}

@Composable
private fun MobilePbModelCategoryTabsSection(
    groups: List<VodPimpBunnyModelCategoryGroup>,
    loading: Boolean,
    fromLive: Boolean,
    selectedSlugs: List<String>,
    selectedLabels: Map<String, String>,
    accent: Color,
    onToggleSlug: (String, String) -> Unit,
    onClearAll: () -> Unit,
    onReload: () -> Unit,
    onPreviewModels: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    val effectiveGroups = if (groups.isNotEmpty()) groups else VodPimpBunnyAdapter.FALLBACK_MODEL_CATEGORY_GROUPS
    var activeGroupId by remember(effectiveGroups) {
        mutableStateOf(effectiveGroups.firstOrNull()?.id ?: "location")
    }
    var searchText by remember { mutableStateOf("") }
    val activeGroup = effectiveGroups.firstOrNull { it.id == activeGroupId } ?: effectiveGroups.first()
    var selectedLetter by remember(activeGroup.id) { mutableStateOf("ALL") }
    val showAlphaBar = activeGroup.categories.size > 40
    val alphaOptions = remember { listOf("ALL", "#") + ('A'..'Z').map { it.toString() } }
    val filteredOptions = remember(activeGroup, searchText, selectedLetter) {
        val q = searchText.trim().lowercase(Locale.US)
        activeGroup.categories.filter { opt ->
            val matchQ = q.isEmpty() || opt.name.lowercase(Locale.US).contains(q) || opt.slug.contains(q)
            val matchL = !showAlphaBar || selectedLetter == "ALL" || run {
                val first = opt.name.trim().firstOrNull()?.uppercaseChar() ?: ' '
                if (selectedLetter == "#") !first.isLetter() else first.toString() == selectedLetter
            }
            matchQ && matchL
        }
    }
    val optionRows = remember(filteredOptions) { filteredOptions.chunked(2) }
    val limitReached = selectedSlugs.size >= VodPimpBunnyAdapter.MAX_MODEL_CATEGORIES

    Surface(
        color = colors.surface800.copy(alpha = 0.55f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, if (selectedSlugs.isNotEmpty()) accent.copy(alpha = 0.55f) else colors.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(11.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Lọc Creator (${selectedSlugs.size}/${VodPimpBunnyAdapter.MAX_MODEL_CATEGORIES})",
                        color = colors.textPrimary,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (fromLive) "Dữ liệu trực tiếp từ web" else "Danh sách nhanh (bấm Tải web để lấy đủ)",
                        color = if (fromLive) Color(0xFF86EFAC) else colors.textSecondary,
                        fontSize = 10.sp
                    )
                }
                if (loading) {
                    CircularProgressIndicator(color = accent, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                }
                Surface(
                    onClick = onReload,
                    enabled = !loading,
                    color = colors.surface900,
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, colors.borderSubtle)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Tải web", tint = accent, modifier = Modifier.size(13.dp))
                        Text("Tải web", color = colors.textPrimary, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(effectiveGroups, key = { "pb_mgrp_${it.id}" }) { grp ->
                    MobilePbChip(pbGroupDisplayLabel(grp), grp.id == activeGroup.id, accent) {
                        activeGroupId = grp.id
                        searchText = ""
                    }
                }
            }

            OutlinedTextField(
                value = searchText,
                onValueChange = { searchText = it },
                singleLine = true,
                placeholder = { Text("Tìm trong ${pbGroupDisplayLabel(activeGroup)}...", fontSize = 11.5.sp, color = colors.textSecondary) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp)) },
                trailingIcon = {
                    if (searchText.isNotEmpty()) {
                        Surface(onClick = { searchText = "" }, color = Color.Transparent) {
                            Icon(Icons.Rounded.Close, contentDescription = "Xóa", tint = colors.textSecondary, modifier = Modifier.size(15.dp))
                        }
                    }
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accent,
                    unfocusedBorderColor = colors.borderSubtle,
                    focusedTextColor = colors.textPrimary,
                    unfocusedTextColor = colors.textPrimary,
                    cursorColor = accent
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            )

            if (showAlphaBar) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(alphaOptions, key = { "pb_az_$it" }) { ch ->
                        val active = selectedLetter == ch
                        Surface(
                            onClick = { selectedLetter = ch },
                            color = if (active) accent else colors.surface900,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, if (active) accent else colors.borderSubtle)
                        ) {
                            Text(
                                text = if (ch == "ALL") "Tất cả" else ch,
                                color = if (active) colors.onAccent else colors.textSecondary,
                                fontSize = 10.sp,
                                fontWeight = if (active) FontWeight.ExtraBold else FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            if (selectedSlugs.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    items(selectedSlugs, key = { "pb_selcat_$it" }) { slug ->
                        MobilePbClearPill(selectedLabels[slug] ?: slug, accent) {
                            onToggleSlug(slug, selectedLabels[slug] ?: slug)
                        }
                    }
                    item(key = "pb_selcat_clear") {
                        TextButton(onClick = onClearAll, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)) {
                            Text("Xóa chọn", color = colors.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            if (optionRows.isEmpty()) {
                Text(
                    "Không tìm thấy mục nào khớp \"$searchText\".",
                    color = colors.textSecondary,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 205.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    items(optionRows, key = { row -> "pb_optrow_${activeGroup.id}_${row.joinToString("_") { it.slug }}" }) { row ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            row.forEach { opt ->
                                val checked = opt.slug in selectedSlugs
                                val disabled = limitReached && !checked
                                MobilePbCheckboxCell(
                                    label = opt.name,
                                    checked = checked,
                                    disabled = disabled,
                                    accent = accent,
                                    modifier = Modifier.weight(1f),
                                    onClick = { if (!disabled) onToggleSlug(opt.slug, opt.name) }
                                )
                            }
                            if (row.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }

            Button(
                onClick = onPreviewModels,
                colors = ButtonDefaults.buttonColors(containerColor = accent.copy(alpha = 0.22f)),
                border = BorderStroke(1.dp, accent),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(vertical = 8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (selectedSlugs.isNotEmpty()) "Xem Model khớp (${selectedSlugs.size} tiêu chí)" else "Cập nhật danh sách Model bên dưới",
                    color = Color.White,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun MobilePbCheckboxCell(
    label: String,
    checked: Boolean,
    disabled: Boolean,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    Surface(
        onClick = onClick,
        enabled = !disabled,
        color = if (checked) accent.copy(alpha = 0.2f) else colors.surface900,
        shape = RoundedCornerShape(9.dp),
        border = BorderStroke(1.dp, if (checked) accent else colors.borderSubtle),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = if (checked) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                contentDescription = null,
                tint = when {
                    checked -> accent
                    disabled -> colors.textSecondary.copy(alpha = 0.35f)
                    else -> colors.textSecondary
                },
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                color = when {
                    checked -> Color.White
                    disabled -> colors.textSecondary.copy(alpha = 0.45f)
                    else -> colors.textPrimary
                },
                fontSize = 11.sp,
                fontWeight = if (checked) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MobilePbModelDirectorySection(
    filterState: PimpBunnyFilterState,
    tempModelPath: String,
    tempModelName: String,
    tempModelSort: VodPimpBunnyModelSort,
    accent: Color,
    onSelectModelType: (VodPimpBunnyModelType) -> Unit,
    onSelectModelSort: (VodPimpBunnyModelSort) -> Unit,
    onSearchModelQueryChange: (String) -> Unit,
    onSelectModel: (String, String) -> Unit,
    onSelectModelsPage: (Int) -> Unit
) {
    val colors = LocalQuanglnColors.current
    val isSearching = filterState.modelSearchQuery.trim().length >= 2
    val shownModels = if (isSearching) filterState.modelSearchResults else filterState.models

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (tempModelPath.isNotBlank()) "Model: $tempModelName" else "Model / Creator",
                color = colors.textPrimary,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            if (filterState.modelsLoading || filterState.modelSearching) {
                CircularProgressIndicator(color = accent, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            VodPimpBunnyModelType.entries.forEach { mt ->
                MobilePbChip(mt.label, filterState.modelType == mt, accent) { onSelectModelType(mt) }
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            VodPimpBunnyModelSort.entries.forEach { ms ->
                MobilePbChip(ms.label, tempModelSort == ms, accent) { onSelectModelSort(ms) }
            }
        }
        OutlinedTextField(
            value = filterState.modelSearchQuery,
            onValueChange = onSearchModelQueryChange,
            singleLine = true,
            placeholder = { Text("Tìm tên Model / Creator...", fontSize = 12.sp, color = colors.textSecondary) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp)) },
            trailingIcon = {
                if (filterState.modelSearchQuery.isNotEmpty()) {
                    Surface(onClick = { onSearchModelQueryChange("") }, color = Color.Transparent) {
                        Icon(Icons.Rounded.Close, contentDescription = "Xóa", tint = colors.textSecondary, modifier = Modifier.size(16.dp))
                    }
                }
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = accent,
                unfocusedBorderColor = colors.borderSubtle,
                focusedTextColor = colors.textPrimary,
                unfocusedTextColor = colors.textPrimary,
                cursorColor = accent
            ),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().height(50.dp)
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            item(key = "pb_m_all") {
                MobilePbChip("Tất cả", tempModelPath.isBlank(), accent) { onSelectModel("", "") }
            }
            items(shownModels.take(40), key = { "pb_m_${it.key}" }) { m ->
                val path = m.category.ifBlank { "/models/${m.slug}/" }
                MobilePbChip(m.displayName, tempModelPath == path, accent) { onSelectModel(path, m.displayName) }
            }
        }
        if (!isSearching && filterState.modelsPageCount > 1) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val canPrev = filterState.modelsPage > 1 && !filterState.modelsLoading
                val canNext = filterState.modelsPage < filterState.modelsPageCount && !filterState.modelsLoading
                Surface(
                    onClick = { if (canPrev) onSelectModelsPage(filterState.modelsPage - 1) },
                    enabled = canPrev,
                    color = colors.surface800,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, colors.borderSubtle)
                ) {
                    Text(
                        "‹ Trước",
                        color = if (canPrev) colors.textPrimary else colors.textSecondary.copy(alpha = 0.4f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
                Text(
                    text = "  Trang ${filterState.modelsPage} / ${filterState.modelsPageCount}  ",
                    color = colors.textSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Surface(
                    onClick = { if (canNext) onSelectModelsPage(filterState.modelsPage + 1) },
                    enabled = canNext,
                    color = colors.surface800,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, colors.borderSubtle)
                ) {
                    Text(
                        "Sau ›",
                        color = if (canNext) colors.textPrimary else colors.textSecondary.copy(alpha = 0.4f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MobilePbPopularTagsSection(
    popularTags: List<com.quangln.tv.core.vod.VodFacetOption>,
    selectedTagSlug: String,
    accent: Color,
    onToggleTag: (String, String) -> Unit
) {
    if (popularTags.isEmpty()) return
    val colors = LocalQuanglnColors.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Tag phổ biến", color = colors.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            popularTags.take(40).forEach { t ->
                MobilePbChip(t.name, selectedTagSlug == t.slug, accent) { onToggleTag(t.slug, t.name) }
            }
        }
    }
}

@Composable
private fun MobilePbFilterFooter(
    accent: Color,
    onReset: () -> Unit,
    onPinShelf: (() -> Unit)? = null,
    onDismiss: () -> Unit,
    onApply: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TextButton(onClick = onReset, contentPadding = PaddingValues(horizontal = 6.dp)) {
            Text("Đặt lại", color = colors.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
        if (onPinShelf != null) {
            OutlinedButton(
                onClick = onPinShelf,
                border = BorderStroke(1.dp, accent.copy(alpha = 0.65f)),
                contentPadding = PaddingValues(horizontal = 9.dp, vertical = 6.dp),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(Icons.Rounded.PushPin, contentDescription = null, tint = accent, modifier = Modifier.size(13.dp))
                Spacer(Modifier.width(3.dp))
                Text("Ghim", color = accent, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.weight(1f))
        OutlinedButton(onClick = onDismiss, shape = RoundedCornerShape(10.dp), contentPadding = PaddingValues(horizontal = 12.dp)) {
            Text("Hủy", color = colors.textPrimary, fontSize = 12.sp)
        }
        Button(
            onClick = onApply,
            colors = ButtonDefaults.buttonColors(containerColor = accent),
            shape = RoundedCornerShape(10.dp),
            contentPadding = PaddingValues(horizontal = 14.dp)
        ) {
            Text("Áp dụng", color = colors.onAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
internal fun MobileVodPimpBunnyMatchedModelsStrip(
    models: List<VodFollowedModel>,
    selectedLabels: List<String>,
    accent: Color,
    onSelectModel: (VodFollowedModel) -> Unit,
    onClearFilter: () -> Unit
) {
    if (models.isEmpty()) return
    val colors = LocalQuanglnColors.current
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Creator khớp: ${selectedLabels.joinToString(", ").ifBlank { "Đã lọc" }}",
                color = colors.textPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onClearFilter, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)) {
                Text("Bỏ lọc", color = accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(models.take(24), key = { "pb_matched_${it.key}" }) { m ->
                Surface(
                    onClick = { onSelectModel(m) },
                    color = colors.surface800,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, colors.borderSubtle)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (m.avatarUrl.isNotBlank()) {
                            AsyncImage(
                                model = m.avatarUrl,
                                contentDescription = m.displayName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(26.dp).clip(CircleShape)
                            )
                        }
                        Text(m.displayName, color = colors.textPrimary, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
internal fun MobileVodPaginationBar(
    currentPage: Int,
    pageCount: Int,
    itemCount: Int,
    loading: Boolean,
    accent: Color,
    onSelectPage: (Int) -> Unit
) {
    val safeCount = maxOf(pageCount, currentPage).coerceAtLeast(1)
    if (safeCount <= 1 && currentPage <= 1) return
    val colors = LocalQuanglnColors.current
    var showJumpDialog by remember { mutableStateOf(false) }
    var jumpInput by remember(currentPage) { mutableStateOf(currentPage.toString()) }
    val isWide = LocalConfiguration.current.screenWidthDp >= 520
    val maxWindow = if (isWide) 5 else 3
    val half = maxWindow / 2

    val startPage = (currentPage - half).coerceAtLeast(1)
    val endPage = (startPage + maxWindow - 1).coerceAtMost(safeCount)
    val adjustedStart = (endPage - maxWindow + 1).coerceAtLeast(1)
    val pages = (adjustedStart..endPage).toList()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MobilePageIconButton(Icons.Rounded.KeyboardDoubleArrowLeft, "Trang đầu", currentPage > 1 && !loading) { onSelectPage(1) }
            MobilePageIconButton(Icons.Rounded.ChevronLeft, "Trang trước", currentPage > 1 && !loading) { onSelectPage(currentPage - 1) }
            pages.forEach { p ->
                val active = p == currentPage
                Surface(
                    onClick = { if (!loading && !active) onSelectPage(p) },
                    enabled = !loading,
                    color = if (active) accent else colors.surface900,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, if (active) accent else colors.borderSubtle),
                    modifier = Modifier
                        .height(36.dp)
                        .widthIn(min = 36.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 9.dp)
                    ) {
                        Text(
                            text = "$p",
                            color = if (active) colors.onAccent else colors.textPrimary,
                            fontSize = 12.sp,
                            fontWeight = if (active) FontWeight.ExtraBold else FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
            MobilePageIconButton(Icons.Rounded.ChevronRight, "Trang sau", currentPage < safeCount && !loading) { onSelectPage(currentPage + 1) }
            MobilePageIconButton(Icons.Rounded.KeyboardDoubleArrowRight, "Trang cuối", currentPage < safeCount && !loading) { onSelectPage(safeCount) }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (loading) {
                CircularProgressIndicator(color = accent, strokeWidth = 2.dp, modifier = Modifier.size(13.dp))
            }
            Text(
                text = "Trang $currentPage / $safeCount • $itemCount phim",
                color = colors.textSecondary,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                softWrap = false
            )
            if (safeCount > maxWindow) {
                Surface(
                    onClick = {
                        jumpInput = currentPage.toString()
                        showJumpDialog = true
                    },
                    color = colors.surface800,
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, colors.borderSubtle)
                ) {
                    Text(
                        text = "Đi tới trang...",
                        color = accent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }

    if (showJumpDialog) {
        AlertDialog(
            onDismissRequest = { showJumpDialog = false },
            containerColor = colors.surface900,
            title = {
                Text("Chuyển nhanh tới trang", color = colors.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            },
            text = {
                OutlinedTextField(
                    value = jumpInput,
                    onValueChange = { txt -> jumpInput = txt.filter(Char::isDigit).take(5) },
                    singleLine = true,
                    label = { Text("Số trang (1 – $safeCount)", fontSize = 12.sp) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accent,
                        unfocusedBorderColor = colors.borderSubtle,
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary,
                        cursorColor = accent
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val target = jumpInput.toIntOrNull()?.coerceIn(1, safeCount)
                        showJumpDialog = false
                        if (target != null && target != currentPage) onSelectPage(target)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = accent)
                ) {
                    Text("Đi tới", color = colors.onAccent, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showJumpDialog = false }) {
                    Text("Hủy", color = colors.textSecondary)
                }
            }
        )
    }
}

@Composable
private fun MobilePageIconButton(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    Surface(
        onClick = onClick,
        enabled = enabled,
        color = colors.surface900,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, if (enabled) colors.borderSubtle else colors.borderSubtle.copy(alpha = 0.35f)),
        modifier = Modifier.size(36.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (enabled) colors.textPrimary else colors.textSecondary.copy(alpha = 0.35f),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
internal fun MobileVodPimpBunnyAccountPanel(
    followedModels: List<VodFollowedModel>,
    feedItems: List<VodItem>,
    filterState: PimpBunnyFilterState,
    webLoggedIn: Boolean,
    webSyncing: Boolean,
    webStatusNote: String?,
    feedLoading: Boolean,
    feedError: String?,
    isTablet: Boolean,
    accent: Color,
    onOpenWebLogin: () -> Unit,
    onResyncWeb: () -> Unit,
    onSelectAccountTab: (String) -> Unit,
    onOpenModelVideos: (VodFollowedModel) -> Unit,
    onRefreshFeed: () -> Unit,
    onOpenVideoDetail: (VodItem) -> Unit
) {
    val colors = LocalQuanglnColors.current
    val cols = if (isTablet) 3 else 2
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            color = colors.surface900,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, if (webLoggedIn) Color(0xFF22C55E).copy(alpha = 0.55f) else colors.borderSubtle),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(
                        imageVector = if (webLoggedIn) Icons.Rounded.Sync else Icons.Rounded.AccountCircle,
                        contentDescription = null,
                        tint = if (webLoggedIn) Color(0xFF22C55E) else accent,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = if (webLoggedIn) {
                            "Đã kết nối tài khoản${if (filterState.accountUsername.isNotBlank()) " @${filterState.accountUsername}" else if (filterState.accountUserId.isNotBlank()) " #${filterState.accountUserId}" else ""}"
                        } else {
                            "Đồng bộ dữ liệu từ tài khoản Web"
                        },
                        color = colors.textPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (!webStatusNote.isNullOrBlank()) {
                    Text(webStatusNote, color = colors.textSecondary, fontSize = 11.5.sp, lineHeight = 16.sp)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = onOpenWebLogin,
                        colors = ButtonDefaults.buttonColors(containerColor = accent),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (webLoggedIn) "Mở Web / Đổi TK" else "Đăng nhập Web", color = colors.onAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onResyncWeb,
                        enabled = !webSyncing,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        if (webSyncing) {
                            CircularProgressIndicator(color = accent, strokeWidth = 2.dp, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(6.dp))
                        } else {
                            Icon(Icons.Rounded.Sync, contentDescription = null, tint = accent, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(5.dp))
                        }
                        Text("Đồng bộ lại", color = colors.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                }
            }
        }

        if (followedModels.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                items(followedModels, key = { "pb_sub_${it.key}" }) { m ->
                    Surface(
                        onClick = { onOpenModelVideos(m) },
                        color = colors.surface800,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, colors.borderSubtle)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (m.avatarUrl.isNotBlank()) {
                                AsyncImage(
                                    model = m.avatarUrl,
                                    contentDescription = m.displayName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(28.dp).clip(CircleShape)
                                )
                            }
                            Text(m.displayName, color = colors.textPrimary, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                }
            }
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
            item(key = "pb_tab_subs") {
                MobilePbChip("Đăng ký (${followedModels.size})", filterState.selectedAccountTab == "subscriptions", accent) {
                    onSelectAccountTab("subscriptions")
                }
            }
            items(filterState.accountPlaylists, key = { "pb_pl_${it.id}" }) { pl ->
                val tabKey = "playlist:${pl.url}"
                MobilePbChip(pl.title, filterState.selectedAccountTab == tabKey, accent) {
                    onSelectAccountTab(tabKey)
                }
            }
            item(key = "pb_tab_ref") {
                Surface(onClick = onRefreshFeed, color = colors.surface800, shape = CircleShape, modifier = Modifier.size(30.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Làm mới", tint = colors.textPrimary, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        when {
            feedLoading -> Box(modifier = Modifier.fillMaxWidth().height(180.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = accent)
            }
            !feedError.isNullOrBlank() -> Surface(
                color = colors.surface900,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, colors.warning.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(feedError, color = colors.warning, fontSize = 12.sp, modifier = Modifier.padding(14.dp))
            }
            feedItems.isEmpty() -> Surface(
                color = colors.surface900,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, colors.borderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Chưa có video nào. Hãy đăng nhập Web rồi bấm \"✓ Đồng bộ\" để kéo Subscriptions & Playlist về ứng dụng.",
                    color = colors.textSecondary,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(16.dp)
                )
            }
            else -> feedItems.chunked(cols).forEach { row ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    row.forEach { item ->
                        MobilePbVideoCard(item, accent, Modifier.weight(1f)) { onOpenVideoDetail(item) }
                    }
                    repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun MobilePbVideoCard(item: VodItem, accent: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val colors = LocalQuanglnColors.current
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
    Surface(
        onClick = onClick,
        color = colors.surface900,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, colors.borderSubtle),
        modifier = modifier
    ) {
        Column {
            Box(modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f).background(Color(0xFF0F172A))) {
                if (req != null) {
                    AsyncImage(model = req, contentDescription = item.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                }
                Box(modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color(0x99020617)))))
                if (item.remarks.isNotBlank()) {
                    Text(
                        text = item.remarks,
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp)
                    )
                }
            }
            Text(
                text = item.title,
                color = colors.textPrimary,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
            )
        }
    }
}
