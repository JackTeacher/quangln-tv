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
import com.quangln.tv.core.vod.VodFollowedModel
import com.quangln.tv.core.vod.VodItem
import com.quangln.tv.core.vod.VodPimpBunnyDuration
import com.quangln.tv.core.vod.VodPimpBunnyModelType
import com.quangln.tv.core.vod.VodPimpBunnySort
import com.quangln.tv.core.vod.VodViewModel
import com.quangln.tv.ui.theme.LocalQuanglnColors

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
                filterState.selectedTagSlug.isNotBlank()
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TvVodPimpBunnyFilterDialog(
    categories: List<VodCategory>,
    selectedCategoryId: String,
    filterState: PimpBunnyFilterState,
    accent: Color,
    onSelectModelType: (VodPimpBunnyModelType) -> Unit,
    onOpenModelSearchKeyboard: () -> Unit,
    onApply: (String, VodPimpBunnySort, VodPimpBunnyDuration, String, String, String, String) -> Unit,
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

    LaunchedEffect(Unit) {
        if (filterState.models.isEmpty() && !filterState.modelsLoading) {
            onSelectModelType(filterState.modelType)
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
            modifier = Modifier.fillMaxWidth(0.84f).heightIn(max = 570.dp)
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Bộ lọc đầy đủ (D-Pad)", color = colors.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                        Text("Danh mục, Sắp xếp, Thời lượng, Model & Tag trực tiếp từ trang web", color = colors.textSecondary, fontSize = 12.sp)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TvFocusButton(label = "Đặt lại", onClick = {
                            tempCat = "all"
                            tempSort = VodPimpBunnySort.LATEST
                            tempDur = VodPimpBunnyDuration.ANY
                            tempModelPath = ""
                            tempModelName = ""
                            tempTagSlug = ""
                            tempTagLabel = ""
                        })
                        TvFocusButton(label = "Hủy", onClick = onDismiss)
                        TvFocusButton(label = "Áp dụng", selected = true, onClick = {
                            onApply(tempCat, tempSort, tempDur, tempModelPath, tempModelName, tempTagSlug, tempTagLabel)
                            onDismiss()
                        })
                    }
                }
                Spacer(Modifier.height(12.dp))
                Column(
                    modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Sắp xếp & Thời lượng", color = colors.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        VodPimpBunnySort.entries.forEach { s ->
                            TvFocusButton(s.label, selected = tempSort == s, onClick = { tempSort = s })
                        }
                        VodPimpBunnyDuration.entries.forEach { d ->
                            TvFocusButton(d.label, selected = tempDur == d, onClick = { tempDur = d })
                        }
                    }
                    Text("Chuyên mục", color = colors.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        categories.forEach { c ->
                            TvFocusButton(c.name, selected = tempCat == c.id, onClick = {
                                tempCat = c.id
                                tempTagSlug = ""
                                tempTagLabel = ""
                                tempModelPath = ""
                                tempModelName = ""
                            })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Model / Creator", color = colors.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        TvFocusButton(label = "Tìm Model...", onClick = onOpenModelSearchKeyboard)
                        VodPimpBunnyModelType.entries.forEach { mt ->
                            TvFocusButton(mt.label, selected = filterState.modelType == mt, onClick = { onSelectModelType(mt) })
                        }
                    }
                    val shownModels = if (filterState.modelSearchQuery.trim().length >= 2) {
                        filterState.modelSearchResults
                    } else {
                        filterState.models
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item(key = "tv_pb_m_all") {
                            TvFocusButton("Tất cả", selected = tempModelPath.isBlank(), onClick = {
                                tempModelPath = ""
                                tempModelName = ""
                            })
                        }
                        items(shownModels.take(30), key = { "tv_pb_m_${it.key}" }) { m ->
                            val path = m.category.ifBlank { "/models/${m.slug}/" }
                            TvFocusButton(m.displayName, selected = tempModelPath == path, onClick = {
                                tempModelPath = path
                                tempModelName = m.displayName
                                tempTagSlug = ""
                                tempTagLabel = ""
                            })
                        }
                    }
                    if (filterState.popularTags.isNotEmpty()) {
                        Text("Tag phổ biến", color = colors.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            filterState.popularTags.take(30).forEach { t ->
                                val isSel = tempTagSlug == t.slug
                                TvFocusButton(t.name, selected = isSel, onClick = {
                                    if (isSel) { tempTagSlug = ""; tempTagLabel = "" }
                                    else { tempTagSlug = t.slug; tempTagLabel = t.name; tempModelPath = ""; tempModelName = "" }
                                })
                            }
                        }
                    }
                }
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
