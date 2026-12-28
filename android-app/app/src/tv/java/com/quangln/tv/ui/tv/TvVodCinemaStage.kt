package com.quangln.tv.ui.tv

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.quangln.tv.core.vod.DEFAULT_VOD_YEARS
import com.quangln.tv.core.vod.VodApiSource
import com.quangln.tv.core.vod.VodCapabilityFilter
import com.quangln.tv.core.vod.VodCategory
import com.quangln.tv.core.vod.VodCountryFilter
import com.quangln.tv.core.vod.VodFavorite
import com.quangln.tv.core.vod.VodFollowedModel
import com.quangln.tv.core.vod.VodItem
import com.quangln.tv.core.vod.VodPinnedFilterShelf
import com.quangln.tv.core.vod.VodTasteEngine
import com.quangln.tv.core.vod.VodTasteMatch
import com.quangln.tv.core.vod.VodUiState
import com.quangln.tv.core.vod.VodVideoLibrarySort
import com.quangln.tv.core.vod.VodViewModel
import com.quangln.tv.core.vod.VodWatchProgress
import com.quangln.tv.core.vod.findMatchingFavorite
import com.quangln.tv.ui.theme.LocalQuanglnColors
import kotlinx.coroutines.delay

internal data class TvVodCinemaExtras(
    val pinnedShelves: List<VodPinnedFilterShelf> = emptyList(),
    val watchHistory: List<VodWatchProgress> = emptyList(),
    val followedModels: List<VodFollowedModel> = emptyList(),
    val onOpenFilterDrawer: () -> Unit = {},
    val onApplyPinnedShelf: (VodPinnedFilterShelf) -> Unit = {},
    val onRemovePinnedShelf: (String) -> Unit = {},
    val onPinCurrentFilter: () -> Unit = {},
    val onToggleCapability: (String) -> Unit = {}
)

@Composable
internal fun TvVodCollapsibleIconRail(
    categories: List<VodCategory>,
    selectedCategoryId: String,
    favoritesCount: Int,
    favoritesOnly: Boolean,
    showFollowingTab: Boolean,
    followingCount: Int,
    followingOnly: Boolean,
    activeFilterCount: Int,
    pinnedShelves: List<VodPinnedFilterShelf>,
    accent: Color,
    onSelectFavoritesOnly: (Boolean) -> Unit,
    onSelectFollowingOnly: (Boolean) -> Unit,
    onSelectCategory: (String) -> Unit,
    onOpenFilterDrawer: () -> Unit,
    onApplyPinnedShelf: (VodPinnedFilterShelf) -> Unit
) {
    val colors = LocalQuanglnColors.current
    var expanded by remember { mutableStateOf(true) }
    val railWidth by animateDpAsState(targetValue = if (expanded) 204.dp else 68.dp, label = "tv_rail_width")

    val hasExplicitGroups = remember(categories) {
        categories.any { it.id.startsWith("list:") || it.id.startsWith("genre:") }
    }
    val primaryCats = remember(categories, hasExplicitGroups) {
        if (hasExplicitGroups) categories.filter { it.id == "all" || it.id.startsWith("list:") }
        else categories.take(5)
    }
    val genreCats = remember(categories, primaryCats) {
        val ids = primaryCats.mapTo(HashSet()) { it.id }
        categories.filterNot { it.id in ids }
    }

    M3Surface(
        color = colors.surface900.copy(alpha = 0.86f),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.09f)),
        modifier = Modifier
            .width(railWidth)
            .fillMaxHeight()
    ) {
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            item(key = "rail_toggle") {
                TvRailActionItem(
                    icon = if (expanded) Icons.Rounded.ChevronLeft else Icons.Rounded.ChevronRight,
                    label = if (expanded) "Thu gọn" else "",
                    expanded = expanded,
                    selected = false,
                    accent = accent,
                    onClick = { expanded = !expanded }
                )
            }
            item(key = "rail_filter") {
                TvRailActionItem(
                    icon = Icons.Rounded.Tune,
                    label = if (activeFilterCount > 0) "Bộ lọc ($activeFilterCount)" else "Bộ lọc",
                    expanded = expanded,
                    selected = activeFilterCount > 0,
                    accent = accent,
                    onClick = onOpenFilterDrawer
                )
            }
            item(key = "rail_fav") {
                TvRailActionItem(
                    icon = Icons.Rounded.Favorite,
                    label = "Yêu thích ($favoritesCount)",
                    expanded = expanded,
                    selected = favoritesOnly,
                    accent = Color(0xFFFB7185),
                    onClick = { onSelectFavoritesOnly(true) }
                )
            }
            if (showFollowingTab) {
                item(key = "rail_follow") {
                    TvRailActionItem(
                        icon = Icons.Rounded.People,
                        label = "Theo dõi ($followingCount)",
                        expanded = expanded,
                        selected = followingOnly,
                        accent = accent,
                        onClick = { onSelectFollowingOnly(true) }
                    )
                }
            }
            if (expanded && pinnedShelves.isNotEmpty()) {
                item(key = "rail_sec_pin") {
                    RailSectionLabel("KỆ ĐÃ GHIM")
                }
                items(pinnedShelves.take(4), key = { "rail_pin_${it.id}" }) { shelf ->
                    TvRailActionItem(
                        icon = Icons.Rounded.PushPin,
                        label = shelf.label,
                        expanded = true,
                        selected = false,
                        accent = accent,
                        onClick = { onApplyPinnedShelf(shelf) }
                    )
                }
            }
            if (expanded) {
                item(key = "rail_sec_explore") {
                    RailSectionLabel("KHÁM PHÁ")
                }
            }
            items(primaryCats, key = { "rail_pri_${it.id}" }) { cat ->
                TvRailActionItem(
                    icon = Icons.Rounded.Movie,
                    label = cat.name,
                    expanded = expanded,
                    selected = !favoritesOnly && !followingOnly && cat.id == selectedCategoryId,
                    accent = accent,
                    onClick = { onSelectCategory(cat.id) }
                )
            }
            if (genreCats.isNotEmpty()) {
                if (expanded) {
                    item(key = "rail_sec_genres") {
                        RailSectionLabel("THỂ LOẠI")
                    }
                }
                items(genreCats, key = { "rail_gen_${it.id}" }) { cat ->
                    TvRailActionItem(
                        icon = Icons.Rounded.Category,
                        label = cat.name,
                        expanded = expanded,
                        selected = !favoritesOnly && !followingOnly && cat.id == selectedCategoryId,
                        accent = accent,
                        onClick = { onSelectCategory(cat.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun RailSectionLabel(text: String) {
    val colors = LocalQuanglnColors.current
    Text(
        text = text,
        color = colors.textSecondary.copy(alpha = 0.78f),
        fontSize = 9.5.sp,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = 0.8.sp,
        modifier = Modifier.padding(start = 6.dp, top = 6.dp, bottom = 2.dp)
    )
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun TvRailActionItem(
    icon: ImageVector,
    label: String,
    expanded: Boolean,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    var focused by remember { mutableStateOf(false) }
    val bg = when {
        focused -> accent
        selected -> accent.copy(alpha = 0.22f)
        else -> Color.Transparent
    }
    val fg = when {
        focused -> colors.onAccent
        selected -> accent
        else -> colors.textPrimary
    }
    TvSurface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .onFocusChanged { focused = it.isFocused },
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.04f),
        glow = rememberBrandFocusGlow(accent),
        border = ClickableSurfaceDefaults.border(
            border = Border(
                BorderStroke(1.dp, if (selected) accent.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.05f)),
                shape = RoundedCornerShape(10.dp)
            ),
            focusedBorder = Border(BorderStroke(2.dp, Color.White.copy(alpha = 0.9f)), shape = RoundedCornerShape(10.dp))
        ),
        colors = ClickableSurfaceDefaults.colors(containerColor = bg, focusedContainerColor = accent),
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(10.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = if (expanded) 10.dp else 0.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (expanded) Arrangement.spacedBy(8.dp) else Arrangement.Center
        ) {
            Icon(icon, contentDescription = label.ifBlank { null }, tint = fg, modifier = Modifier.size(18.dp))
            if (expanded && label.isNotBlank()) {
                Text(
                    text = label,
                    color = fg,
                    fontSize = 11.8.sp,
                    fontWeight = if (selected || focused) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
internal fun TvVodCatalogBrowsePane(
    state: VodUiState,
    activeSource: VodApiSource,
    profileFavorites: List<VodFavorite>,
    visibleFollowedModels: List<VodFollowedModel>,
    isKids: Boolean,
    focusedPosterItem: VodItem?,
    accent: Color,
    vodViewModel: VodViewModel,
    cinemaExtras: TvVodCinemaExtras,
    onOpenWebSession: (url: String, mode: String) -> Unit,
    onToggleVl4k: () -> Unit,
    onSelectVlSort: (VodVideoLibrarySort) -> Unit,
    onOpenVlFacetPicker: (String) -> Unit,
    onClearVlFacet: (String) -> Unit,
    onSelectCountry: (String) -> Unit,
    onOpenYearCombobox: () -> Unit,
    onResetFilters: () -> Unit,
    onToggleFavorite: (VodItem) -> Unit,
    onToggleFollowModel: (VodFollowedModel) -> Unit,
    onOpenModelProfile: (VodFollowedModel) -> Unit,
    onClearModelProfile: () -> Unit,
    onClearTagFilter: () -> Unit,
    onClearGeneralSearchModels: () -> Unit,
    onSelectWebsite: (String?) -> Unit,
    onOpenDetail: (VodItem) -> Unit,
    onFocusPoster: (VodItem) -> Unit,
    onOpenSourceManager: () -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onGoToPage: (Int) -> Unit
) {
    val colors = LocalQuanglnColors.current
    val displayItems = remember(state.items, state.capabilityFilter, cinemaExtras.watchHistory) {
        VodTasteEngine.applyCapabilityFilter(state.items, state.capabilityFilter, cinemaExtras.watchHistory)
    }
    val tasteMatches = remember(displayItems, profileFavorites, cinemaExtras.watchHistory, cinemaExtras.followedModels) {
        if (displayItems.size >= 4 && !state.isHtmlNativeSource) {
            VodTasteEngine.recommendForProfile(
                catalog = displayItems,
                favorites = profileFavorites,
                watchHistory = cinemaExtras.watchHistory,
                followedModels = cinemaExtras.followedModels,
                limit = 8
            )
        } else {
            emptyList()
        }
    }
    val heroItem = focusedPosterItem?.takeIf { cur -> displayItems.any { it.id == cur.id } } ?: displayItems.firstOrNull()
    val heroTasteBadge = remember(heroItem?.id, tasteMatches) {
        heroItem?.let { h -> tasteMatches.firstOrNull { it.item.id == h.id }?.reason }
    }
    val showSmartStrip = state.page <= 1 && state.keyword.isBlank() && !state.hasActiveFilters &&
        !state.isHtmlNativeSource && (tasteMatches.isNotEmpty() || cinemaExtras.pinnedShelves.isNotEmpty())

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (heroItem != null && state.detail == null && displayItems.isNotEmpty() && !state.isHtmlNativeSource) {
            TvVodAmbientHero(
                item = heroItem,
                activeSourceLabel = state.activeSourceLabel,
                isFavorite = profileFavorites.findMatchingFavorite(heroItem) != null,
                accent = accent,
                tasteBadge = heroTasteBadge,
                onOpenDetail = { onOpenDetail(heroItem) },
                onToggleFavorite = { onToggleFavorite(heroItem) }
            )
        }

        if (!state.isHtmlNativeSource) {
            TvVodCountryFilterRibbon(
                countries = state.countries,
                selectedCountrySlug = state.selectedCountrySlug,
                selectedYear = state.selectedYear,
                hasActiveFilters = state.hasActiveFilters,
                accent = accent,
                onSelectCountry = onSelectCountry,
                onOpenYearCombobox = onOpenYearCombobox,
                onResetFilters = onResetFilters
            )
            TvVodExtraSourceFilterRibbons(
                state = state,
                activeSource = activeSource,
                accent = accent,
                vodViewModel = vodViewModel,
                onOpenWebSession = onOpenWebSession,
                onToggleVl4k = onToggleVl4k,
                onSelectVlSort = onSelectVlSort,
                onOpenVlFacetPicker = onOpenVlFacetPicker,
                onClearVlFacet = onClearVlFacet
            )
            if (state.capabilityFilter.hasAnyActive || state.hasActiveFilters) {
                TvVodCapabilityCommandRow(
                    capabilityFilter = state.capabilityFilter,
                    hasActiveFilters = state.hasActiveFilters,
                    accent = accent,
                    onOpenDrawer = cinemaExtras.onOpenFilterDrawer,
                    onPinCurrentFilter = cinemaExtras.onPinCurrentFilter,
                    onToggleCapability = cinemaExtras.onToggleCapability
                )
            }
        } else if (state.activeModelFilter != null || state.activeTagFilter != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                state.activeModelFilter?.let { mf ->
                    val isFol = visibleFollowedModels.any { it.key == mf.key || (mf.modelId.isNotBlank() && it.modelId == mf.modelId) }
                    TvVodModelAvatar(model = mf, accent = accent, sizeDp = 30)
                    Text("Model: ${mf.displayName}", color = colors.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    TvFocusButton(
                        label = if (isFol) "Đang theo dõi" else "+ Theo dõi",
                        selected = isFol,
                        onClick = { onToggleFollowModel(mf) }
                    )
                    TvFocusButton(label = "Quay lại", onClick = onClearModelProfile)
                }
                state.activeTagFilter?.let { tf ->
                    Text("Tag: #$tf", color = colors.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    TvFocusButton(label = "Bỏ lọc", onClick = onClearTagFilter)
                }
            }
        } else if (state.keyword.isBlank()) {
            TvVodWebsiteFilterRibbon(
                websites = state.availableWebsites,
                selectedWebsite = state.activeWebsiteFilter,
                onSelectWebsite = onSelectWebsite
            )
        }

        if (state.isHtmlNativeSource && state.keyword.isNotBlank() && state.generalSearchMatchedModels.isNotEmpty()) {
            TvVodModelSearchResultsStrip(
                query = state.keyword,
                results = state.generalSearchMatchedModels,
                loading = false,
                error = null,
                followedModels = visibleFollowedModels,
                accent = accent,
                clearLabel = "Đóng",
                onOpenModelProfile = onOpenModelProfile,
                onToggleFollowModel = onToggleFollowModel,
                onClear = onClearGeneralSearchModels
            )
        }

        when {
            state.loading && state.items.isEmpty() -> {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator(color = accent)
                        Text("Đang tải kho phim...", color = colors.textSecondary, fontSize = 13.sp)
                    }
                }
            }
            state.error != null && state.items.isEmpty() -> {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(state.error.orEmpty(), color = colors.warning, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (state.hasActiveFilters) TvFocusButton(label = "Đặt lại bộ lọc", onClick = onResetFilters)
                            TvFocusButton(label = "Thử tải lại", onClick = onRefresh)
                            if (!isKids) TvFocusButton(label = "Nguồn API", onClick = onOpenSourceManager)
                        }
                    }
                }
            }
            displayItems.isEmpty() -> {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = if (state.hasActiveFilters) "Không có phim khớp bộ lọc" else "Không tìm thấy phim nào",
                            color = colors.textPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (state.hasActiveFilters) TvFocusButton(label = "Đặt lại bộ lọc", selected = true, onClick = onResetFilters)
                            TvFocusButton(label = "Tải lại", onClick = onRefresh)
                        }
                    }
                }
            }
            else -> {
                val gridState = rememberLazyGridState()
                var lastTvPage by remember(state.activeSourceId) { mutableStateOf(state.page) }
                LaunchedEffect(state.page, state.activeSourceId) {
                    if (state.page > 0 && lastTvPage > 0 && state.page != lastTvPage) {
                        gridState.scrollToItem(0)
                    }
                    lastTvPage = state.page
                }
                LazyVerticalGrid(
                    state = gridState,
                    columns = GridCells.Fixed(if (state.isHtmlNativeSource) 4 else 5),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(start = 4.dp, end = 4.dp, top = 4.dp, bottom = 18.dp),
                    modifier = Modifier.weight(1f).fillMaxWidth()
                ) {
                    if (showSmartStrip) {
                        item(span = { GridItemSpan(maxLineSpan) }, key = "tv_smart_discovery") {
                            TvVodSmartDiscoveryHeader(
                                pinnedShelves = cinemaExtras.pinnedShelves,
                                tasteMatches = tasteMatches,
                                accent = accent,
                                onApplyShelf = cinemaExtras.onApplyPinnedShelf,
                                onFocusMatch = onFocusPoster,
                                onSelectMatch = onOpenDetail
                            )
                        }
                    }
                    itemsIndexed(displayItems, key = { idx, item -> "${idx}_${item.id}" }) { _, item ->
                        if (state.isHtmlNativeSource) {
                            TvVodCamPosterCard(
                                item = item,
                                accent = accent,
                                onFocused = { onFocusPoster(item) },
                                onClick = { onOpenDetail(item) }
                            )
                        } else {
                            TvVodCinematicPosterCard(
                                item = item,
                                accent = accent,
                                isFavorite = profileFavorites.findMatchingFavorite(item) != null,
                                onFocused = { onFocusPoster(item) },
                                onClick = { onOpenDetail(item) }
                            )
                        }
                    }
                    if (!state.isMultiSourceResult && (state.pageCount > 1 || state.page > 1)) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            TvVodPaginationBar(
                                currentPage = state.page.coerceAtLeast(1),
                                pageCount = maxOf(state.pageCount, state.page),
                                loading = state.loading || state.loadingMore,
                                onSelectPage = onGoToPage
                            )
                        }
                    } else if (state.canLoadMore) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                TvFocusButton(
                                    label = if (state.loadingMore) "Đang tải thêm..." else "Tải thêm trang ${state.page + 1}",
                                    onClick = onLoadMore
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TvVodCapabilityCommandRow(
    capabilityFilter: VodCapabilityFilter,
    hasActiveFilters: Boolean,
    accent: Color,
    onOpenDrawer: () -> Unit,
    onPinCurrentFilter: () -> Unit,
    onToggleCapability: (String) -> Unit
) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
        item(key = "tv_cap_drawer") {
            TvFocusButton(label = "Ngăn bộ lọc", selected = true, onClick = onOpenDrawer)
        }
        if (capabilityFilter.only4k) {
            item(key = "tv_cap_4k") { TvFocusButton(label = "4K ×", selected = true, onClick = { onToggleCapability("4k") }) }
        }
        if (capabilityFilter.exoOnly) {
            item(key = "tv_cap_exo") { TvFocusButton(label = "ExoPlayer ×", selected = true, onClick = { onToggleCapability("exo") }) }
        }
        if (capabilityFilter.vietsubOnly) {
            item(key = "tv_cap_sub") { TvFocusButton(label = "Vietsub ×", selected = true, onClick = { onToggleCapability("vietsub") }) }
        }
        if (capabilityFilter.hideWatched) {
            item(key = "tv_cap_unw") { TvFocusButton(label = "Ẩn đã xem ×", selected = true, onClick = { onToggleCapability("hide_watched") }) }
        }
        if (hasActiveFilters) {
            item(key = "tv_cap_pin") { TvFocusButton(label = "Ghim kệ", onClick = onPinCurrentFilter) }
        }
    }
}

@Composable
private fun TvVodSmartDiscoveryHeader(
    pinnedShelves: List<VodPinnedFilterShelf>,
    tasteMatches: List<VodTasteMatch>,
    accent: Color,
    onApplyShelf: (VodPinnedFilterShelf) -> Unit,
    onFocusMatch: (VodItem) -> Unit,
    onSelectMatch: (VodItem) -> Unit
) {
    val colors = LocalQuanglnColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (pinnedShelves.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                item(key = "tv_pin_hdr") {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Rounded.PushPin, contentDescription = null, tint = accent, modifier = Modifier.size(14.dp))
                        Text("Kệ đã ghim:", color = colors.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
                items(pinnedShelves, key = { "tv_ps_${it.id}" }) { shelf ->
                    TvFocusButton(label = shelf.label, onClick = { onApplyShelf(shelf) })
                }
            }
        }
        if (tasteMatches.isNotEmpty()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = accent, modifier = Modifier.size(15.dp))
                Text(
                    text = "Gợi ý hợp gu trên máy",
                    color = colors.textPrimary,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                items(tasteMatches, key = { "tv_tm_${it.item.id}" }) { match ->
                    TvTasteMatchMiniCard(
                        match = match,
                        accent = accent,
                        onFocused = { onFocusMatch(match.item) },
                        onClick = { onSelectMatch(match.item) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun TvTasteMatchMiniCard(
    match: VodTasteMatch,
    accent: Color,
    onFocused: () -> Unit,
    onClick: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    val context = LocalContext.current
    val item = match.item
    TvSurface(
        onClick = onClick,
        modifier = Modifier
            .width(196.dp)
            .onFocusChanged { if (it.isFocused) onFocused() },
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.04f),
        glow = rememberBrandFocusGlow(accent),
        border = ClickableSurfaceDefaults.border(
            border = Border(BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)), shape = RoundedCornerShape(11.dp)),
            focusedBorder = Border(BorderStroke(2.dp, accent), shape = RoundedCornerShape(11.dp))
        ),
        colors = ClickableSurfaceDefaults.colors(containerColor = colors.surface900, focusedContainerColor = colors.surface800),
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(11.dp))
    ) {
        Row(
            modifier = Modifier.padding(7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(width = 40.dp, height = 56.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(colors.surface800)
            ) {
                if (item.posterUrl.isNotBlank()) {
                    val req = remember(item.posterUrl, item.referer, context) {
                        ImageRequest.Builder(context)
                            .data(item.posterUrl)
                            .apply { if (item.referer.isNotBlank()) addHeader("Referer", item.referer) }
                            .crossfade(true)
                            .build()
                    }
                    AsyncImage(model = req, contentDescription = item.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "${match.scorePercent}% hợp gu",
                    color = accent,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1
                )
                Text(
                    text = item.title,
                    color = colors.textPrimary,
                    fontSize = 11.2.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = match.reason,
                    color = colors.textSecondary,
                    fontSize = 9.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
internal fun TvVodRightFilterDrawer(
    countries: List<VodCountryFilter>,
    selectedCountrySlug: String,
    selectedYear: String,
    capabilityFilter: VodCapabilityFilter,
    pinnedShelves: List<VodPinnedFilterShelf>,
    accent: Color,
    onToggleCapability: (String) -> Unit,
    onSelectCountry: (String) -> Unit,
    onSelectYear: (String) -> Unit,
    onApplyPinnedShelf: (VodPinnedFilterShelf) -> Unit,
    onRemovePinnedShelf: (String) -> Unit,
    onPinCurrentFilter: () -> Unit,
    onResetFilters: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    val initialFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        delay(60)
        runCatching { initialFocus.requestFocus() }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.62f)),
        contentAlignment = Alignment.CenterEnd
    ) {
        M3Surface(
            color = colors.surface900,
            shape = RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp),
            border = BorderStroke(1.5.dp, accent.copy(alpha = 0.45f)),
            modifier = Modifier
                .width(380.dp)
                .fillMaxHeight()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Tune, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                        Text("Bộ lọc nhanh", color = colors.textPrimary, fontSize = 16.5.sp, fontWeight = FontWeight.ExtraBold)
                    }
                    TvFocusButton(label = "Đóng", onClick = onDismiss)
                }
                HorizontalDivider(color = Color.White.copy(alpha = 0.08f))

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item(key = "drw_cap_title") {
                        Text("Chất lượng & Phát", color = colors.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    }
                    item(key = "drw_cap_grid") {
                        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                TvDrawerCapButton(
                                    label = "Chỉ 4K / HD+",
                                    icon = Icons.Rounded.HighQuality,
                                    checked = capabilityFilter.only4k,
                                    accent = accent,
                                    modifier = Modifier.weight(1f).focusRequester(initialFocus),
                                    onClick = { onToggleCapability("4k") }
                                )
                                TvDrawerCapButton(
                                    label = "ExoPlayer",
                                    icon = Icons.Rounded.PlayCircle,
                                    checked = capabilityFilter.exoOnly,
                                    accent = accent,
                                    modifier = Modifier.weight(1f),
                                    onClick = { onToggleCapability("exo") }
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                TvDrawerCapButton(
                                    label = "Có Vietsub",
                                    icon = Icons.Rounded.Subtitles,
                                    checked = capabilityFilter.vietsubOnly,
                                    accent = accent,
                                    modifier = Modifier.weight(1f),
                                    onClick = { onToggleCapability("vietsub") }
                                )
                                TvDrawerCapButton(
                                    label = "Ẩn đã xem",
                                    icon = Icons.Rounded.VisibilityOff,
                                    checked = capabilityFilter.hideWatched,
                                    accent = accent,
                                    modifier = Modifier.weight(1f),
                                    onClick = { onToggleCapability("hide_watched") }
                                )
                            }
                        }
                    }

                    item(key = "drw_country_title") {
                        Text("Quốc gia", color = colors.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    }
                    item(key = "drw_country_rows") {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            countries.take(12).chunked(3).forEach { row ->
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    row.forEach { c ->
                                        TvFocusButton(
                                            label = c.shortLabel,
                                            selected = c.slug == selectedCountrySlug,
                                            modifier = Modifier.weight(1f),
                                            onClick = { onSelectCountry(c.slug) }
                                        )
                                    }
                                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                                }
                            }
                        }
                    }

                    item(key = "drw_year_title") {
                        Text("Năm phát hành", color = colors.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    }
                    item(key = "drw_year_rows") {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            DEFAULT_VOD_YEARS.chunked(4).forEach { row ->
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    row.forEach { yr ->
                                        TvFocusButton(
                                            label = if (yr == "all") "Tất cả" else yr,
                                            selected = yr == selectedYear,
                                            modifier = Modifier.weight(1f),
                                            onClick = { onSelectYear(yr) }
                                        )
                                    }
                                    repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                                }
                            }
                        }
                    }

                    item(key = "drw_pin_section") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Kệ đã ghim (${pinnedShelves.size})", color = colors.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                            TvFocusButton(label = "Ghim hiện tại", selected = true, onClick = onPinCurrentFilter)
                        }
                    }
                    items(pinnedShelves, key = { "drw_ps_${it.id}" }) { shelf ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TvFocusButton(
                                label = shelf.label,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    onApplyPinnedShelf(shelf)
                                    onDismiss()
                                }
                            )
                            TvFocusButton(label = "Xóa", onClick = { onRemovePinnedShelf(shelf.id) })
                        }
                    }
                }

                HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TvFocusButton(label = "Đặt lại", modifier = Modifier.weight(1f), onClick = onResetFilters)
                    TvFocusButton(label = "Áp dụng & Đóng", selected = true, modifier = Modifier.weight(1f), onClick = onDismiss)
                }
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun TvDrawerCapButton(
    label: String,
    icon: ImageVector,
    checked: Boolean,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    var focused by remember { mutableStateOf(false) }
    val bg = when {
        focused -> accent
        checked -> accent.copy(alpha = 0.22f)
        else -> colors.surface800
    }
    val fg = when {
        focused -> colors.onAccent
        checked -> accent
        else -> colors.textPrimary
    }
    TvSurface(
        onClick = onClick,
        modifier = modifier.onFocusChanged { focused = it.isFocused },
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.04f),
        glow = rememberBrandFocusGlow(accent),
        border = ClickableSurfaceDefaults.border(
            border = Border(BorderStroke(1.dp, if (checked) accent else Color.White.copy(alpha = 0.14f)), shape = RoundedCornerShape(10.dp)),
            focusedBorder = Border(BorderStroke(2.dp, Color.White), shape = RoundedCornerShape(10.dp))
        ),
        colors = ClickableSurfaceDefaults.colors(containerColor = bg, focusedContainerColor = accent),
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(10.dp))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(if (checked) Icons.Rounded.Check else icon, contentDescription = null, tint = fg, modifier = Modifier.size(15.dp))
            Text(label, color = fg, fontSize = 11.2.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
