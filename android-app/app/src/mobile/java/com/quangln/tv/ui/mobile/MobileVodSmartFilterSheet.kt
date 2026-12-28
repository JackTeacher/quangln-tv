package com.quangln.tv.ui.mobile

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.quangln.tv.core.vod.DEFAULT_VOD_YEARS
import com.quangln.tv.core.vod.VideoLibraryFilterState
import com.quangln.tv.core.vod.VodCapabilityFilter
import com.quangln.tv.core.vod.VodCategory
import com.quangln.tv.core.vod.VodCountryFilter
import com.quangln.tv.core.vod.VodPimpBunnyDuration
import com.quangln.tv.core.vod.VodPimpBunnySort
import com.quangln.tv.core.vod.VodPinnedFilterShelf
import com.quangln.tv.core.vod.VodStripchatSort
import com.quangln.tv.core.vod.VodTasteEngine
import com.quangln.tv.core.vod.VodUiState
import com.quangln.tv.core.vod.VodVideoLibrarySort
import com.quangln.tv.core.vod.VodViewModel
import com.quangln.tv.ui.theme.LocalQuanglnColors
import java.util.Locale

@Composable
internal fun MobileVodPrecisionFilterBar(
    state: VodUiState,
    vodViewModel: VodViewModel,
    favoritesOnly: Boolean,
    followingOnly: Boolean,
    favoritesCount: Int,
    followingCount: Int,
    showFollowingTab: Boolean,
    accent: Color,
    onSelectExplore: () -> Unit,
    onSelectFavorites: () -> Unit,
    onSelectFollowing: () -> Unit,
    onOpenFullFilter: () -> Unit,
    onOpenWebSync: () -> Unit,
    onPinCurrentFilter: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    var openFacet by remember(state.activeSourceId, favoritesOnly, followingOnly) { mutableStateOf<String?>(null) }

    val activeFilterCount = remember(
        state.selectedCountrySlug,
        state.selectedYear,
        state.capabilityFilter,
        state.videoLibraryFilter,
        state.stripchatFilter,
        state.pimpBunnyFilter
    ) {
        var c = 0
        if (state.selectedCountrySlug != "all") c++
        if (state.selectedYear != "all") c++
        c += state.capabilityFilter.activeCount
        if (state.videoLibraryFilter.enabled) {
            if (state.videoLibraryFilter.only4k) c++
            if (state.videoLibraryFilter.sort != VodVideoLibrarySort.LATEST) c++
            if (state.videoLibraryFilter.selectedActorSlug.isNotBlank()) c++
            if (state.videoLibraryFilter.selectedChannelSlug.isNotBlank()) c++
            if (state.videoLibraryFilter.selectedNetworkSlug.isNotBlank()) c++
        }
        if (state.stripchatFilter.enabled) {
            if (state.stripchatFilter.selectedTagSlug.isNotBlank()) c++
            if (state.stripchatFilter.onlyHd) c++
            if (state.stripchatFilter.onlyPublic) c++
            if (state.stripchatFilter.sort != VodStripchatSort.POPULAR) c++
        }
        if (state.pimpBunnyFilter.enabled) {
            if (state.pimpBunnyFilter.sort != VodPimpBunnySort.LATEST) c++
            if (state.pimpBunnyFilter.duration != VodPimpBunnyDuration.ANY) c++
            if (state.pimpBunnyFilter.selectedModelPath.isNotBlank()) c++
            if (state.pimpBunnyFilter.selectedTagSlug.isNotBlank()) c++
            c += state.pimpBunnyFilter.selectedModelCategorySlugs.size
        }
        c
    }

    val selectedCatLabel = remember(state.categories, state.selectedCategoryId) {
        state.categories.firstOrNull { it.id == state.selectedCategoryId }?.name ?: "Tất cả"
    }

    Surface(
        color = colors.surface900.copy(alpha = 0.92f),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Row 1: Segmented mode tabs + Filter Trigger
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    color = colors.background950.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.06f)),
                    modifier = Modifier.weight(1f)
                ) {
                    LazyRow(
                        modifier = Modifier.padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        item(key = "seg_explore") {
                            PrecisionSegmentTab(
                                label = "Khám phá",
                                icon = Icons.Rounded.Movie,
                                selected = !favoritesOnly && !followingOnly,
                                accent = accent,
                                onClick = {
                                    openFacet = null
                                    onSelectExplore()
                                }
                            )
                        }
                        item(key = "seg_fav") {
                            PrecisionSegmentTab(
                                label = "Thích ($favoritesCount)",
                                icon = Icons.Rounded.Favorite,
                                selected = favoritesOnly,
                                accent = Color(0xFFFB7185),
                                onClick = {
                                    openFacet = null
                                    onSelectFavorites()
                                }
                            )
                        }
                        if (showFollowingTab) {
                            item(key = "seg_follow") {
                                PrecisionSegmentTab(
                                    label = "Theo dõi ($followingCount)",
                                    icon = Icons.Rounded.People,
                                    selected = followingOnly,
                                    accent = accent,
                                    onClick = {
                                        openFacet = null
                                        onSelectFollowing()
                                    }
                                )
                            }
                        }
                    }
                }

                if (!favoritesOnly && !followingOnly && !state.isHtmlNativeSource) {
                    Surface(
                        onClick = {
                            openFacet = null
                            onOpenFullFilter()
                        },
                        color = if (activeFilterCount > 0) accent.copy(alpha = 0.18f) else colors.surface800,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            1.dp,
                            if (activeFilterCount > 0) accent.copy(alpha = 0.75f) else Color.White.copy(alpha = 0.12f)
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = "Bộ lọc",
                                tint = if (activeFilterCount > 0) accent else colors.textPrimary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = if (activeFilterCount > 0) "Lọc ($activeFilterCount)" else "Bộ lọc",
                                color = if (activeFilterCount > 0) accent else colors.textPrimary,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Row 2: Adaptive 1-Row Facet Strip
            if (!favoritesOnly && !followingOnly) {
                if (state.isHtmlNativeSource) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        items(state.categories, key = { "lcr_cat_${it.id}" }) { cat ->
                            val selected = cat.id == state.selectedCategoryId
                            PrecisionFacetChip(
                                label = cat.name,
                                icon = null,
                                active = selected,
                                expanded = false,
                                accent = accent,
                                showChevron = false,
                                onClick = { vodViewModel.selectCategory(cat.id) }
                            )
                        }
                    }
                } else {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (state.pimpBunnyFilter.enabled) {
                            val pb = state.pimpBunnyFilter
                            item(key = "pb_sync") {
                                PrecisionFacetChip(
                                    label = when {
                                        state.webFollowSyncing -> "Đang đồng bộ"
                                        state.webFollowLoggedIn -> pb.accountUsername.ifBlank { "Đã kết nối" }
                                        else -> "Đồng bộ web"
                                    },
                                    icon = if (state.webFollowLoggedIn) Icons.Rounded.AccountCircle else Icons.Rounded.Sync,
                                    active = state.webFollowLoggedIn,
                                    expanded = false,
                                    accent = Color(0xFF34D399),
                                    showChevron = false,
                                    onClick = onOpenWebSync
                                )
                            }
                            item(key = "pb_cat") {
                                PrecisionFacetChip(
                                    label = if (state.selectedCategoryId == "all") "Chuyên mục" else selectedCatLabel.take(14),
                                    icon = Icons.Rounded.Category,
                                    active = state.selectedCategoryId != "all",
                                    expanded = openFacet == "cat",
                                    accent = accent,
                                    onClick = { openFacet = if (openFacet == "cat") null else "cat" }
                                )
                            }
                            item(key = "pb_sort") {
                                PrecisionFacetChip(
                                    label = pb.sort.label,
                                    icon = Icons.AutoMirrored.Rounded.Sort,
                                    active = pb.sort != VodPimpBunnySort.LATEST,
                                    expanded = openFacet == "pb_sort",
                                    accent = accent,
                                    onClick = { openFacet = if (openFacet == "pb_sort") null else "pb_sort" }
                                )
                            }
                            item(key = "pb_dur") {
                                PrecisionFacetChip(
                                    label = if (pb.duration == VodPimpBunnyDuration.ANY) "Thời lượng" else pb.duration.label,
                                    icon = Icons.Rounded.Timer,
                                    active = pb.duration != VodPimpBunnyDuration.ANY,
                                    expanded = openFacet == "pb_dur",
                                    accent = accent,
                                    onClick = { openFacet = if (openFacet == "pb_dur") null else "pb_dur" }
                                )
                            }
                            item(key = "pb_cap") {
                                PrecisionFacetChip(
                                    label = if (state.capabilityFilter.hasAnyActive) "Chất lượng (${state.capabilityFilter.activeCount})" else "Chất lượng",
                                    icon = Icons.Rounded.HighQuality,
                                    active = state.capabilityFilter.hasAnyActive,
                                    expanded = openFacet == "cap",
                                    accent = accent,
                                    onClick = { openFacet = if (openFacet == "cap") null else "cap" }
                                )
                            }
                            item(key = "pb_loc") {
                                val selCount = pb.selectedModelCategorySlugs.size
                                PrecisionFacetChip(
                                    label = if (selCount > 0) "Creator ($selCount)" else "Địa điểm & Ngoại hình",
                                    icon = Icons.Rounded.Public,
                                    active = selCount > 0,
                                    expanded = false,
                                    accent = accent,
                                    onClick = {
                                        openFacet = null
                                        onOpenFullFilter()
                                    }
                                )
                            }
                        } else if (state.stripchatFilter.enabled) {
                            val sc = state.stripchatFilter
                            item(key = "sc_sync") {
                                PrecisionFacetChip(
                                    label = when {
                                        state.webFollowSyncing -> "Đang đồng bộ"
                                        state.webFollowLoggedIn -> sc.accountUsername.ifBlank { "Đã kết nối" }
                                        else -> "Đồng bộ web"
                                    },
                                    icon = if (state.webFollowLoggedIn) Icons.Rounded.AccountCircle else Icons.Rounded.Sync,
                                    active = state.webFollowLoggedIn,
                                    expanded = false,
                                    accent = Color(0xFF34D399),
                                    showChevron = false,
                                    onClick = onOpenWebSync
                                )
                            }
                            item(key = "sc_cat") {
                                PrecisionFacetChip(
                                    label = if (state.selectedCategoryId == "all") "Nhóm" else selectedCatLabel.take(14),
                                    icon = Icons.Rounded.Category,
                                    active = state.selectedCategoryId != "all",
                                    expanded = openFacet == "cat",
                                    accent = accent,
                                    onClick = { openFacet = if (openFacet == "cat") null else "cat" }
                                )
                            }
                            item(key = "sc_country") {
                                PrecisionFacetChip(
                                    label = if (state.selectedCountrySlug == "all") "Quốc gia" else state.selectedCountryLabel,
                                    icon = Icons.Rounded.Public,
                                    active = state.selectedCountrySlug != "all",
                                    expanded = openFacet == "country",
                                    accent = accent,
                                    onClick = { openFacet = if (openFacet == "country") null else "country" }
                                )
                            }
                            item(key = "sc_sort") {
                                PrecisionFacetChip(
                                    label = sc.sort.label,
                                    icon = Icons.AutoMirrored.Rounded.Sort,
                                    active = sc.sort != VodStripchatSort.POPULAR,
                                    expanded = openFacet == "sc_sort",
                                    accent = accent,
                                    onClick = { openFacet = if (openFacet == "sc_sort") null else "sc_sort" }
                                )
                            }
                            item(key = "sc_hd") {
                                PrecisionFacetChip(
                                    label = "Chỉ HD",
                                    icon = Icons.Rounded.HighQuality,
                                    active = sc.onlyHd,
                                    expanded = false,
                                    accent = accent,
                                    showChevron = false,
                                    onClick = { vodViewModel.toggleStripchatOnlyHd() }
                                )
                            }
                            item(key = "sc_pub") {
                                PrecisionFacetChip(
                                    label = "Ẩn khóa",
                                    icon = Icons.Rounded.VisibilityOff,
                                    active = sc.onlyPublic,
                                    expanded = false,
                                    accent = accent,
                                    showChevron = false,
                                    onClick = { vodViewModel.toggleStripchatOnlyPublic() }
                                )
                            }
                        } else {
                            item(key = "std_cat") {
                                PrecisionFacetChip(
                                    label = if (state.selectedCategoryId == "all") "Thể loại" else selectedCatLabel.take(14),
                                    icon = Icons.Rounded.Category,
                                    active = state.selectedCategoryId != "all",
                                    expanded = openFacet == "cat",
                                    accent = accent,
                                    onClick = { openFacet = if (openFacet == "cat") null else "cat" }
                                )
                            }
                            item(key = "std_country") {
                                PrecisionFacetChip(
                                    label = if (state.selectedCountrySlug == "all") "Quốc gia" else state.selectedCountryLabel,
                                    icon = Icons.Rounded.Public,
                                    active = state.selectedCountrySlug != "all",
                                    expanded = openFacet == "country",
                                    accent = accent,
                                    onClick = { openFacet = if (openFacet == "country") null else "country" }
                                )
                            }
                            item(key = "std_year") {
                                PrecisionFacetChip(
                                    label = if (state.selectedYear == "all") "Năm" else state.selectedYear,
                                    icon = Icons.Rounded.DateRange,
                                    active = state.selectedYear != "all",
                                    expanded = openFacet == "year",
                                    accent = accent,
                                    onClick = { openFacet = if (openFacet == "year") null else "year" }
                                )
                            }
                            item(key = "std_cap") {
                                PrecisionFacetChip(
                                    label = if (state.capabilityFilter.hasAnyActive) "Chất lượng (${state.capabilityFilter.activeCount})" else "Chất lượng",
                                    icon = Icons.Rounded.HighQuality,
                                    active = state.capabilityFilter.hasAnyActive,
                                    expanded = openFacet == "cap",
                                    accent = accent,
                                    onClick = { openFacet = if (openFacet == "cap") null else "cap" }
                                )
                            }
                            if (state.videoLibraryFilter.enabled) {
                                item(key = "vl_sort") {
                                    PrecisionFacetChip(
                                        label = state.videoLibraryFilter.sort.label,
                                        icon = Icons.AutoMirrored.Rounded.Sort,
                                        active = state.videoLibraryFilter.sort != VodVideoLibrarySort.LATEST,
                                        expanded = openFacet == "vl_sort",
                                        accent = accent,
                                        onClick = { openFacet = if (openFacet == "vl_sort") null else "vl_sort" }
                                    )
                                }
                            }
                        }
                    }
                }

                // Inline Quick-Select Popover
                AnimatedVisibility(
                    visible = openFacet != null,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    PrecisionInlinePopover(
                        openFacet = openFacet.orEmpty(),
                        state = state,
                        accent = accent,
                        vodViewModel = vodViewModel,
                        onClose = { openFacet = null }
                    )
                }

                // Row 3: Active Filter Tokens + Pin Shelf + Reset
                if (activeFilterCount > 0 || state.selectedCategoryId != "all") {
                    MobileVodActiveFilterTokensRow(
                        state = state,
                        selectedCatLabel = selectedCatLabel,
                        activeFilterCount = activeFilterCount,
                        accent = accent,
                        vodViewModel = vodViewModel,
                        onPinCurrentFilter = onPinCurrentFilter
                    )
                }
            }
        }
    }
}

@Composable
private fun PrecisionSegmentTab(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    Surface(
        onClick = onClick,
        color = if (selected) accent.copy(alpha = 0.22f) else Color.Transparent,
        shape = RoundedCornerShape(9.dp),
        border = if (selected) BorderStroke(1.dp, accent.copy(alpha = 0.6f)) else null
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) accent else colors.textSecondary,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = label,
                color = if (selected) Color.White else colors.textSecondary,
                fontSize = 11.2.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun PrecisionFacetChip(
    label: String,
    icon: ImageVector?,
    active: Boolean,
    expanded: Boolean,
    accent: Color,
    showChevron: Boolean = true,
    onClick: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    Surface(
        onClick = onClick,
        color = when {
            expanded -> accent.copy(alpha = 0.26f)
            active -> accent.copy(alpha = 0.16f)
            else -> colors.surface800.copy(alpha = 0.72f)
        },
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(
            1.dp,
            when {
                expanded || active -> accent.copy(alpha = 0.78f)
                else -> Color.White.copy(alpha = 0.09f)
            }
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (active || expanded) accent else colors.textSecondary,
                    modifier = Modifier.size(13.dp)
                )
            }
            Text(
                text = label,
                color = if (active || expanded) Color.White else colors.textPrimary,
                fontSize = 11.2.sp,
                fontWeight = if (active || expanded) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                softWrap = false
            )
            if (showChevron) {
                Icon(
                    imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                    contentDescription = null,
                    tint = if (active || expanded) accent else colors.textSecondary,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PrecisionInlinePopover(
    openFacet: String,
    state: VodUiState,
    accent: Color,
    vodViewModel: VodViewModel,
    onClose: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    var quickQuery by remember(openFacet) { mutableStateOf("") }

    Surface(
        color = colors.background950.copy(alpha = 0.94f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.30f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp)
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val needSearch = (openFacet == "cat" && state.categories.size > 10) ||
                (openFacet == "country" && state.countries.size > 10)
            if (needSearch) {
                OutlinedTextField(
                    value = quickQuery,
                    onValueChange = { quickQuery = it },
                    singleLine = true,
                    placeholder = { Text("Lọc nhanh...", fontSize = 11.5.sp, color = colors.textSecondary) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = accent, modifier = Modifier.size(15.dp)) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accent,
                        unfocusedBorderColor = colors.borderSubtle,
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary,
                        cursorColor = accent
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                )
            }
            val q = quickQuery.trim().lowercase(Locale.US)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                when (openFacet) {
                    "cat" -> {
                        val list = if (q.isEmpty()) state.categories else state.categories.filter { it.name.lowercase(Locale.US).contains(q) }
                        list.take(36).forEach { cat ->
                            PrecisionOptionChip(cat.name, cat.id == state.selectedCategoryId, accent) {
                                vodViewModel.selectCategory(cat.id)
                                onClose()
                            }
                        }
                    }
                    "country" -> {
                        val list = if (q.isEmpty()) state.countries else state.countries.filter { it.label.lowercase(Locale.US).contains(q) }
                        list.forEach { c ->
                            PrecisionOptionChip(c.shortLabel, c.slug == state.selectedCountrySlug, accent) {
                                vodViewModel.selectCountry(c.slug)
                                onClose()
                            }
                        }
                    }
                    "year" -> {
                        DEFAULT_VOD_YEARS.forEach { yr ->
                            PrecisionOptionChip(if (yr == "all") "Tất cả" else yr, yr == state.selectedYear, accent) {
                                vodViewModel.selectYear(yr)
                                onClose()
                            }
                        }
                    }
                    "cap" -> {
                        val cap = state.capabilityFilter
                        PrecisionOptionChip("Chỉ 4K / 1440p", cap.only4k, accent) { vodViewModel.toggleCapability("4k") }
                        PrecisionOptionChip("Phát ExoPlayer", cap.exoOnly, accent) { vodViewModel.toggleCapability("exo") }
                        PrecisionOptionChip("Có Vietsub", cap.vietsubOnly, accent) { vodViewModel.toggleCapability("vietsub") }
                        PrecisionOptionChip("Ẩn đã xem", cap.hideWatched, accent) { vodViewModel.toggleCapability("hide_watched") }
                    }
                    "pb_sort" -> {
                        VodPimpBunnySort.entries.forEach { s ->
                            PrecisionOptionChip(s.label, s == state.pimpBunnyFilter.sort, accent) {
                                vodViewModel.selectPimpBunnySort(s)
                                onClose()
                            }
                        }
                    }
                    "pb_dur" -> {
                        VodPimpBunnyDuration.entries.forEach { d ->
                            PrecisionOptionChip(d.label, d == state.pimpBunnyFilter.duration, accent) {
                                vodViewModel.selectPimpBunnyDuration(d)
                                onClose()
                            }
                        }
                    }
                    "sc_sort" -> {
                        VodStripchatSort.entries.forEach { s ->
                            PrecisionOptionChip(s.label, s == state.stripchatFilter.sort, accent) {
                                vodViewModel.selectStripchatSort(s)
                                onClose()
                            }
                        }
                    }
                    "vl_sort" -> {
                        VodVideoLibrarySort.entries.forEach { s ->
                            PrecisionOptionChip(s.label, s == state.videoLibraryFilter.sort, accent) {
                                vodViewModel.selectVideoLibrarySort(s)
                                onClose()
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PrecisionOptionChip(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    Surface(
        onClick = onClick,
        color = if (selected) accent else colors.surface800,
        shape = RoundedCornerShape(9.dp),
        border = BorderStroke(1.dp, if (selected) accent else Color.White.copy(alpha = 0.08f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (selected) {
                Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.onAccent, modifier = Modifier.size(12.dp))
            }
            Text(
                text = label,
                color = if (selected) colors.onAccent else colors.textPrimary,
                fontSize = 11.2.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun MobileVodActiveFilterTokensRow(
    state: VodUiState,
    selectedCatLabel: String,
    activeFilterCount: Int,
    accent: Color,
    vodViewModel: VodViewModel,
    onPinCurrentFilter: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    LazyRow(
        contentPadding = PaddingValues(horizontal = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (state.selectedCategoryId != "all") {
            item(key = "tok_cat") {
                RemovableFilterToken(selectedCatLabel.take(18), accent) { vodViewModel.selectCategory("all") }
            }
        }
        if (state.selectedCountrySlug != "all") {
            item(key = "tok_country") {
                RemovableFilterToken(state.selectedCountryLabel, accent) { vodViewModel.selectCountry("all") }
            }
        }
        if (state.selectedYear != "all") {
            item(key = "tok_year") {
                RemovableFilterToken("Năm ${state.selectedYear}", accent) { vodViewModel.selectYear("all") }
            }
        }
        if (state.capabilityFilter.only4k) {
            item(key = "tok_4k") { RemovableFilterToken("4K / HD+", accent) { vodViewModel.toggleCapability("4k") } }
        }
        if (state.capabilityFilter.exoOnly) {
            item(key = "tok_exo") { RemovableFilterToken("ExoPlayer", accent) { vodViewModel.toggleCapability("exo") } }
        }
        if (state.capabilityFilter.vietsubOnly) {
            item(key = "tok_sub") { RemovableFilterToken("Vietsub", accent) { vodViewModel.toggleCapability("vietsub") } }
        }
        if (state.capabilityFilter.hideWatched) {
            item(key = "tok_unw") { RemovableFilterToken("Ẩn đã xem", accent) { vodViewModel.toggleCapability("hide_watched") } }
        }
        if (state.pimpBunnyFilter.enabled) {
            val pb = state.pimpBunnyFilter
            if (pb.selectedModelPath.isNotBlank()) {
                item(key = "tok_pb_m") {
                    RemovableFilterToken(pb.selectedModelName.ifBlank { "Model" }, accent) {
                        vodViewModel.clearPimpBunnyExtraFilter("model")
                    }
                }
            }
            if (pb.selectedTagSlug.isNotBlank()) {
                item(key = "tok_pb_t") {
                    RemovableFilterToken("#${pb.selectedTagLabel.ifBlank { pb.selectedTagSlug }}", accent) {
                        vodViewModel.clearPimpBunnyExtraFilter("tag")
                    }
                }
            }
            if (pb.selectedModelCategorySlugs.isNotEmpty()) {
                item(key = "tok_pb_mc") {
                    RemovableFilterToken("${pb.selectedModelCategorySlugs.size} tiêu chí Creator", accent) {
                        vodViewModel.clearPimpBunnyExtraFilter("model_categories")
                    }
                }
            }
        }
        if (state.videoLibraryFilter.enabled) {
            val vl = state.videoLibraryFilter
            if (vl.selectedActorSlug.isNotBlank()) {
                item(key = "tok_vl_a") {
                    RemovableFilterToken(vl.selectedActorName.ifBlank { "Model" }, accent) {
                        vodViewModel.clearVideoLibraryExtraFilter("actor")
                    }
                }
            }
            if (vl.selectedChannelSlug.isNotBlank()) {
                item(key = "tok_vl_c") {
                    RemovableFilterToken(vl.selectedChannelName.ifBlank { "Kênh" }, accent) {
                        vodViewModel.clearVideoLibraryExtraFilter("channel")
                    }
                }
            }
            if (vl.selectedNetworkSlug.isNotBlank()) {
                item(key = "tok_vl_n") {
                    RemovableFilterToken(vl.selectedNetworkName.ifBlank { "Mạng" }, accent) {
                        vodViewModel.clearVideoLibraryExtraFilter("network")
                    }
                }
            }
        }
        if (state.stripchatFilter.enabled && state.stripchatFilter.selectedTagSlug.isNotBlank()) {
            item(key = "tok_sc_t") {
                RemovableFilterToken(state.stripchatFilter.selectedTagLabel.ifBlank { state.stripchatFilter.selectedTagSlug }, accent) {
                    vodViewModel.clearStripchatTagFilter()
                }
            }
        }
        item(key = "tok_pin") {
            Surface(
                onClick = onPinCurrentFilter,
                color = accent.copy(alpha = 0.14f),
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.65f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Rounded.PushPin, contentDescription = "Ghim kệ", tint = accent, modifier = Modifier.size(12.dp))
                    Text("Ghim kệ", color = accent, fontSize = 10.8.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        if (activeFilterCount > 0) {
            item(key = "tok_reset") {
                TextButton(
                    onClick = { vodViewModel.resetFilters() },
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                ) {
                    Text("Đặt lại", color = colors.textSecondary, fontSize = 10.8.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun RemovableFilterToken(
    label: String,
    accent: Color,
    onRemove: () -> Unit
) {
    Surface(
        onClick = onRemove,
        color = accent.copy(alpha = 0.20f),
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.65f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(label, color = Color.White, fontSize = 10.8.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            Icon(Icons.Rounded.Close, contentDescription = "Xóa", tint = Color.White, modifier = Modifier.size(12.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MobileVodProFilterSheet(
    categories: List<VodCategory>,
    countries: List<VodCountryFilter>,
    selectedCategoryId: String,
    selectedCountrySlug: String,
    selectedYear: String,
    capabilityFilter: VodCapabilityFilter,
    matchedCount: Int,
    totalLoaded: Int,
    sourceId: String,
    sourceName: String,
    accent: Color,
    videoLibraryFilter: VideoLibraryFilterState? = null,
    onSearchActorQueryChange: (String) -> Unit = {},
    onApplyCapability: (VodCapabilityFilter) -> Unit,
    onPinShelf: (VodPinnedFilterShelf) -> Unit,
    onApplyVideoLibrary: ((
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
    ) -> Unit)? = null,
    onApply: (categoryId: String, countrySlug: String, year: String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    var tempCat by remember(selectedCategoryId) { mutableStateOf(selectedCategoryId) }
    var tempCountry by remember(selectedCountrySlug) { mutableStateOf(selectedCountrySlug) }
    var tempYear by remember(selectedYear) { mutableStateOf(selectedYear) }
    var tempCap by remember(capabilityFilter) { mutableStateOf(capabilityFilter) }
    var searchQuery by remember { mutableStateOf("") }

    var expandCountry by remember { mutableStateOf(true) }
    var expandYear by remember { mutableStateOf(true) }
    var expandCategory by remember { mutableStateOf(true) }

    var tempOnly4k by remember(videoLibraryFilter?.only4k) { mutableStateOf(videoLibraryFilter?.only4k == true) }
    var tempSort by remember(videoLibraryFilter?.sort) { mutableStateOf(videoLibraryFilter?.sort ?: VodVideoLibrarySort.LATEST) }
    var tempActorSlug by remember(videoLibraryFilter?.selectedActorSlug) { mutableStateOf(videoLibraryFilter?.selectedActorSlug.orEmpty()) }
    var tempActorName by remember(videoLibraryFilter?.selectedActorName) { mutableStateOf(videoLibraryFilter?.selectedActorName.orEmpty()) }
    var tempChannelSlug by remember(videoLibraryFilter?.selectedChannelSlug) { mutableStateOf(videoLibraryFilter?.selectedChannelSlug.orEmpty()) }
    var tempChannelName by remember(videoLibraryFilter?.selectedChannelName) { mutableStateOf(videoLibraryFilter?.selectedChannelName.orEmpty()) }
    var tempNetworkSlug by remember(videoLibraryFilter?.selectedNetworkSlug) { mutableStateOf(videoLibraryFilter?.selectedNetworkSlug.orEmpty()) }
    var tempNetworkName by remember(videoLibraryFilter?.selectedNetworkName) { mutableStateOf(videoLibraryFilter?.selectedNetworkName.orEmpty()) }

    val q = searchQuery.trim().lowercase(Locale.US)
    val filteredCountries = remember(countries, q) {
        if (q.isEmpty()) countries else countries.filter { it.label.lowercase(Locale.US).contains(q) }
    }
    val filteredYears = remember(q) {
        if (q.isEmpty()) DEFAULT_VOD_YEARS else DEFAULT_VOD_YEARS.filter { it == "all" || it.contains(q) }
    }
    val filteredCategories = remember(categories, q) {
        if (q.isEmpty()) categories else categories.filter { it.name.lowercase(Locale.US).contains(q) }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.62f)),
            contentAlignment = Alignment.BottomCenter
        ) {
            Surface(
                color = colors.surface900,
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 690.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.FilterList, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                            Column {
                                Text(
                                    text = "Bộ lọc chuyên sâu",
                                    color = colors.textPrimary,
                                    fontSize = 16.5.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = "Khớp $matchedCount/$totalLoaded phim trên trang hiện tại",
                                    color = colors.textSecondary,
                                    fontSize = 11.sp
                                )
                            }
                        }
                        TextButton(
                            onClick = {
                                tempCat = "all"
                                tempCountry = "all"
                                tempYear = "all"
                                tempCap = VodCapabilityFilter()
                                tempOnly4k = false
                                tempSort = VodVideoLibrarySort.LATEST
                                tempActorSlug = ""; tempActorName = ""
                                tempChannelSlug = ""; tempChannelName = ""
                                tempNetworkSlug = ""; tempNetworkName = ""
                            }
                        ) {
                            Text("Đặt lại", color = accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Rounded.Close, contentDescription = "Đóng", tint = colors.textSecondary)
                        }
                    }

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        placeholder = { Text("Tìm quốc gia, năm hoặc thể loại...", fontSize = 12.sp, color = colors.textSecondary) },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp)) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }, modifier = Modifier.size(28.dp)) {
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
                        modifier = Modifier.fillMaxWidth()
                    )

                    HorizontalDivider(color = Color.White.copy(alpha = 0.07f))

                    Column(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Chất lượng & Trình phát",
                            color = colors.textPrimary,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                        MobileCapabilityToggleGrid(
                            filter = tempCap,
                            accent = accent,
                            onToggle = { flag -> tempCap = tempCap.toggle(flag) }
                        )

                        if (videoLibraryFilter?.enabled == true) {
                            MobileVodVideoLibraryFilterSections(
                                filterState = videoLibraryFilter,
                                tempOnly4k = tempOnly4k,
                                tempSort = tempSort,
                                tempActorSlug = tempActorSlug,
                                tempActorName = tempActorName,
                                tempChannelSlug = tempChannelSlug,
                                tempChannelName = tempChannelName,
                                tempNetworkSlug = tempNetworkSlug,
                                tempNetworkName = tempNetworkName,
                                accent = accent,
                                onToggle4k = { tempOnly4k = !tempOnly4k },
                                onSelectSort = { tempSort = it },
                                onSearchActorQueryChange = onSearchActorQueryChange,
                                onPickActor = { slug, name ->
                                    tempActorSlug = slug; tempActorName = name
                                    if (slug.isNotBlank()) {
                                        tempChannelSlug = ""; tempChannelName = ""
                                        tempNetworkSlug = ""; tempNetworkName = ""
                                    }
                                },
                                onPickChannel = { slug, name ->
                                    tempChannelSlug = slug; tempChannelName = name
                                    if (slug.isNotBlank()) {
                                        tempActorSlug = ""; tempActorName = ""
                                        tempNetworkSlug = ""; tempNetworkName = ""
                                    }
                                },
                                onPickNetwork = { slug, name ->
                                    tempNetworkSlug = slug; tempNetworkName = name
                                    if (slug.isNotBlank()) {
                                        tempActorSlug = ""; tempActorName = ""
                                        tempChannelSlug = ""; tempChannelName = ""
                                    }
                                }
                            )
                        }

                        FilterAccordionSection(
                            title = "Quốc gia",
                            icon = Icons.Rounded.Public,
                            activeValue = countries.firstOrNull { it.slug == tempCountry }?.shortLabel ?: "Tất cả",
                            isActive = tempCountry != "all",
                            expanded = expandCountry,
                            accent = accent,
                            onToggle = { expandCountry = !expandCountry }
                        ) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                                verticalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                filteredCountries.forEach { c ->
                                    PrecisionOptionChip(c.label, tempCountry == c.slug, accent) { tempCountry = c.slug }
                                }
                            }
                        }

                        FilterAccordionSection(
                            title = "Năm phát hành",
                            icon = Icons.Rounded.DateRange,
                            activeValue = if (tempYear == "all") "Tất cả" else tempYear,
                            isActive = tempYear != "all",
                            expanded = expandYear,
                            accent = accent,
                            onToggle = { expandYear = !expandYear }
                        ) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                                verticalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                filteredYears.forEach { yr ->
                                    PrecisionOptionChip(if (yr == "all") "Tất cả" else yr, tempYear == yr, accent) { tempYear = yr }
                                }
                            }
                        }

                        FilterAccordionSection(
                            title = "Danh mục & Thể loại",
                            icon = Icons.Rounded.Category,
                            activeValue = categories.firstOrNull { it.id == tempCat }?.name ?: "Tất cả",
                            isActive = tempCat != "all",
                            expanded = expandCategory,
                            accent = accent,
                            onToggle = { expandCategory = !expandCategory }
                        ) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                                verticalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                filteredCategories.forEach { cat ->
                                    PrecisionOptionChip(cat.name, tempCat == cat.id, accent) { tempCat = cat.id }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = {
                                val catName = categories.firstOrNull { it.id == tempCat }?.name.orEmpty()
                                val countryName = if (tempCountry == "all") "" else countries.firstOrNull { it.slug == tempCountry }?.shortLabel.orEmpty()
                                val label = VodTasteEngine.buildDefaultShelfLabel(catName, countryName, tempYear, tempCap)
                                onPinShelf(
                                    VodPinnedFilterShelf(
                                        id = "shelf_${System.currentTimeMillis()}_${tempCat.hashCode()}",
                                        label = label,
                                        sourceId = sourceId,
                                        sourceName = sourceName,
                                        categoryId = tempCat,
                                        categoryLabel = if (tempCat == "all") "" else catName,
                                        countrySlug = tempCountry,
                                        countryLabel = countryName,
                                        year = tempYear,
                                        only4k = tempCap.only4k || tempOnly4k,
                                        exoOnly = tempCap.exoOnly,
                                        vietsubOnly = tempCap.vietsubOnly,
                                        hideWatched = tempCap.hideWatched,
                                        vlSortId = if (videoLibraryFilter?.enabled == true) tempSort.id else "",
                                        createdAtMs = System.currentTimeMillis()
                                    )
                                )
                            },
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.65f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.height(46.dp)
                        ) {
                            Icon(Icons.Rounded.PushPin, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Ghim kệ", color = accent, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                        }

                        Button(
                            onClick = {
                                onApplyCapability(tempCap)
                                if (videoLibraryFilter?.enabled == true && onApplyVideoLibrary != null) {
                                    onApplyVideoLibrary(
                                        tempCat, tempCountry, tempYear,
                                        tempOnly4k, tempSort,
                                        tempActorSlug, tempActorName,
                                        tempChannelSlug, tempChannelName,
                                        tempNetworkSlug, tempNetworkName
                                    )
                                } else {
                                    onApply(tempCat, tempCountry, tempYear)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = colors.onAccent),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                        ) {
                            Text("Áp dụng bộ lọc", fontWeight = FontWeight.ExtraBold, fontSize = 13.5.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun MobileCapabilityToggleGrid(
    filter: VodCapabilityFilter,
    accent: Color,
    onToggle: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            CapabilityToggleCard(
                label = "Chỉ 4K / 1440p",
                icon = Icons.Rounded.HighQuality,
                checked = filter.only4k,
                accent = accent,
                modifier = Modifier.weight(1f),
                onClick = { onToggle("4k") }
            )
            CapabilityToggleCard(
                label = "Phát ExoPlayer",
                icon = Icons.Rounded.PlayCircle,
                checked = filter.exoOnly,
                accent = accent,
                modifier = Modifier.weight(1f),
                onClick = { onToggle("exo") }
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            CapabilityToggleCard(
                label = "Có Vietsub",
                icon = Icons.Rounded.Subtitles,
                checked = filter.vietsubOnly,
                accent = accent,
                modifier = Modifier.weight(1f),
                onClick = { onToggle("vietsub") }
            )
            CapabilityToggleCard(
                label = "Ẩn đã xem",
                icon = Icons.Rounded.VisibilityOff,
                checked = filter.hideWatched,
                accent = accent,
                modifier = Modifier.weight(1f),
                onClick = { onToggle("hide_watched") }
            )
        }
    }
}

@Composable
private fun CapabilityToggleCard(
    label: String,
    icon: ImageVector,
    checked: Boolean,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    Surface(
        onClick = onClick,
        color = if (checked) accent.copy(alpha = 0.20f) else colors.surface800.copy(alpha = 0.85f),
        shape = RoundedCornerShape(11.dp),
        border = BorderStroke(1.dp, if (checked) accent else Color.White.copy(alpha = 0.08f)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (checked) accent else colors.textSecondary,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                color = if (checked) Color.White else colors.textPrimary,
                fontSize = 11.4.sp,
                fontWeight = if (checked) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (checked) {
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .background(accent, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.onAccent, modifier = Modifier.size(11.dp))
                }
            }
        }
    }
}

@Composable
private fun FilterAccordionSection(
    title: String,
    icon: ImageVector,
    activeValue: String,
    isActive: Boolean,
    expanded: Boolean,
    accent: Color,
    onToggle: () -> Unit,
    content: @Composable () -> Unit
) {
    val colors = LocalQuanglnColors.current
    Surface(
        color = colors.surface800.copy(alpha = 0.45f),
        shape = RoundedCornerShape(13.dp),
        border = BorderStroke(1.dp, if (isActive) accent.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.07f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(11.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Surface(onClick = onToggle, color = Color.Transparent, modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Icon(icon, contentDescription = null, tint = if (isActive) accent else colors.textSecondary, modifier = Modifier.size(16.dp))
                    Text(
                        text = title,
                        color = colors.textPrimary,
                        fontSize = 12.8.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        color = if (isActive) accent.copy(alpha = 0.18f) else colors.surface900,
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = activeValue.take(18),
                            color = if (isActive) accent else colors.textSecondary,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    Icon(
                        imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                        contentDescription = null,
                        tint = colors.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            AnimatedVisibility(visible = expanded) {
                content()
            }
        }
    }
}
