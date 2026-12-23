package com.quangln.tv.ui.tv

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface as M3Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Surface as TvSurface
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.quangln.tv.core.vod.VodFollowedModel
import com.quangln.tv.core.vod.VodItem
import com.quangln.tv.core.vod.toFollowedModel
import com.quangln.tv.ui.theme.LocalQuanglnColors

@Composable
internal fun TvVodSessionVerifyPanel(
    targetUrl: String,
    accent: Color,
    onOpenWebVerify: () -> Unit,
    onRetry: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        M3Surface(
            color = colors.surface900,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, colors.warning.copy(alpha = 0.55f)),
            modifier = Modifier.width(540.dp)
        ) {
            Column(
                modifier = Modifier.padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Security,
                    contentDescription = null,
                    tint = colors.warning,
                    modifier = Modifier.size(40.dp)
                )
                Text(
                    text = "Trang nguồn yêu cầu xác nhận phiên",
                    color = colors.textPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Máy chủ trả HTTP 403 khi tải danh sách trực tiếp. Hãy mở WebView hiển thị để tự xác nhận phiên, sau đó quay lại app sẽ dùng cookie hợp lệ cho Lưới Poster 10-foot.",
                    color = colors.textSecondary,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                    lineHeight = 18.sp
                )
                Text(
                    text = targetUrl,
                    color = accent,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TvFocusButton(
                        label = "Mở WebView xác nhận phiên",
                        selected = true,
                        onClick = onOpenWebVerify
                    )
                    TvFocusButton(
                        label = "Thử tải lại",
                        onClick = onRetry
                    )
                }
            }
        }
    }
}

@Composable
internal fun TvVodModelAvatar(
    model: VodFollowedModel,
    accent: Color,
    sizeDp: Int,
    modifier: Modifier = Modifier
) {
    val colors = LocalQuanglnColors.current
    val context = LocalContext.current
    val imgReq = remember(model.avatarUrl, model.sourceBaseUrl, context) {
        if (model.avatarUrl.isNotBlank()) {
            ImageRequest.Builder(context)
                .data(model.avatarUrl)
                .apply { if (model.sourceBaseUrl.isNotBlank()) addHeader("Referer", model.sourceBaseUrl) }
                .crossfade(true)
                .build()
        } else {
            null
        }
    }
    Box(
        modifier = modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(colors.surface800),
        contentAlignment = Alignment.Center
    ) {
        val fallback = model.displayName.trim().take(2).uppercase().ifBlank { "?" }
        Text(
            text = fallback,
            color = accent,
            fontSize = (sizeDp * 0.34f).coerceAtLeast(9f).sp,
            fontWeight = FontWeight.ExtraBold
        )
        if (imgReq != null) {
            AsyncImage(
                model = imgReq,
                contentDescription = model.displayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
internal fun TvVodCamPosterCard(
    item: VodItem,
    accent: Color,
    onFocused: () -> Unit = {},
    onClick: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    val context = LocalContext.current
    val imgReq = remember(item.posterUrl, item.referer, context) {
        if (item.posterUrl.isNotBlank()) {
            ImageRequest.Builder(context)
                .data(item.posterUrl)
                .apply { if (item.referer.isNotBlank()) addHeader("Referer", item.referer) }
                .crossfade(true)
                .build()
        } else {
            null
        }
    }

    TvSurface(
        onClick = onClick,
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(12.dp)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = colors.surface900,
            focusedContainerColor = colors.surface800
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)), shape = RoundedCornerShape(12.dp)),
            focusedBorder = Border(BorderStroke(2.dp, accent), shape = RoundedCornerShape(12.dp))
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.03f),
        modifier = Modifier
            .fillMaxWidth()
            .onFocusChanged { if (it.isFocused) onFocused() }
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(Color(0xFF0F172A))
            ) {
                if (imgReq != null) {
                    AsyncImage(
                        model = imgReq,
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                if (item.siteName.isNotBlank() || item.area.isNotBlank()) {
                    M3Surface(
                        color = Color(0xCC020617),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.align(Alignment.TopStart).padding(6.dp)
                    ) {
                        Text(
                            text = item.siteName.ifBlank { item.area },
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                M3Surface(
                    color = Color(0xFFE11D48),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.align(Alignment.TopEnd).padding(6.dp)
                ) {
                    Text(
                        text = "18+",
                        color = Color.White,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
                if (item.remarks.isNotBlank()) {
                    M3Surface(
                        color = Color(0xD8020617),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp)
                    ) {
                        Text(
                            text = item.remarks,
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            Column(
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = item.modelSlug.ifBlank { item.title },
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = listOf(item.categoryName, item.year).filter { it.isNotBlank() }.joinToString(" • ").ifBlank { "Live" },
                    color = Color(0xFFCBD5E1),
                    fontSize = 10.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
internal fun TvVodFollowingPanel(
    followedModels: List<VodFollowedModel>,
    discoverModels: List<VodFollowedModel>,
    feedItems: List<VodItem>,
    selectedModelKey: String?,
    webLoggedIn: Boolean,
    hasSavedWebUrl: Boolean = false,
    webSyncing: Boolean,
    webStatusNote: String?,
    feedLoading: Boolean,
    feedError: String?,
    feedPage: Int = 1,
    feedTotalPages: Int = 1,
    feedTotalItems: Int = 0,
    selectedModelName: String? = null,
    feedHasMore: Boolean = false,
    feedLoadingMore: Boolean = false,
    scanningBatch: Boolean = false,
    modelSearchQuery: String = "",
    modelSearchResults: List<VodFollowedModel> = emptyList(),
    modelSearchLoading: Boolean = false,
    modelSearchError: String? = null,
    accent: Color,
    onOpenModelSearch: () -> Unit = {},
    onClearModelSearch: () -> Unit = {},
    onSelectModelKey: (String?) -> Unit,
    onOpenWebLogin: () -> Unit,
    onResyncWeb: () -> Unit,
    onScanMoreModels: () -> Unit = {},
    onLoadMoreFeed: () -> Unit = {},
    onSelectFeedPage: (Int) -> Unit = {},
    onToggleFollowModel: (VodFollowedModel) -> Unit,
    onOpenModelProfile: (VodFollowedModel) -> Unit,
    onOpenVideoDetail: (VodItem) -> Unit
) {
    val colors = LocalQuanglnColors.current
    Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        // Left Model Rail
        M3Surface(
            color = colors.surface900.copy(alpha = 0.85f),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
            modifier = Modifier.width(220.dp).fillMaxHeight()
        ) {
            LazyColumn(
                contentPadding = PaddingValues(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                item(key = "tv_fol_hdr") {
                    Text(
                        text = "MODEL THEO DÕI (${followedModels.size})",
                        color = colors.textSecondary,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                    )
                }
                item(key = "tv_fol_search_model") {
                    TvFocusButton(
                        label = if (modelSearchQuery.isBlank()) "🔍 Tìm model" else "Tìm: ${modelSearchQuery.take(10)}",
                        selected = modelSearchQuery.isNotBlank(),
                        modifier = Modifier.fillMaxWidth(),
                        onClick = onOpenModelSearch
                    )
                }
                item(key = "tv_fol_all") {
                    TvFocusButton(
                        label = "Tất cả feed mới",
                        selected = selectedModelKey == null,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { onSelectModelKey(null) }
                    )
                }
                items(followedModels, key = { "tv_fm_${it.key}" }) { m ->
                    val tag = when {
                        m.followedWeb && m.followedLocal -> " [W+M]"
                        m.followedWeb -> " [Web]"
                        else -> " [Máy]"
                    }
                    TvFocusButton(
                        label = "${m.displayName}$tag",
                        selected = selectedModelKey == m.key,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { onSelectModelKey(m.key) }
                    )
                }
                item(key = "tv_fol_web_login") {
                    TvFocusButton(
                        label = if (webLoggedIn) "Mở trang Web" else "Đăng nhập Web",
                        selected = false,
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                        onClick = onOpenWebLogin
                    )
                }
                item(key = "tv_fol_resync") {
                    TvFocusButton(
                        label = if (webSyncing) "Đang đồng bộ..." else "Đồng bộ Web",
                        selected = false,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = onResyncWeb
                    )
                }
                if (webLoggedIn || hasSavedWebUrl) {
                    item(key = "tv_fol_scan5") {
                        TvFocusButton(
                            label = if (scanningBatch) "Đang quét..." else "+5 trang cũ",
                            selected = false,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = onScanMoreModels
                        )
                    }
                }
            }
        }

        // Right Feed + Discover
        Column(modifier = Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when {
                            !selectedModelName.isNullOrBlank() -> "Video của $selectedModelName ($feedTotalItems)"
                            webLoggedIn -> "Đã theo dõi (${followedModels.size})"
                            else -> "Đã theo dõi • Cục bộ & QR LAN"
                        },
                        color = colors.textPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    if (feedLoadingMore && !selectedModelName.isNullOrBlank()) {
                        Text(
                            text = "Đang gom thêm video các trang cũ...",
                            color = colors.textSecondary,
                            fontSize = 11.5.sp,
                            maxLines = 1
                        )
                    } else if (!webLoggedIn || webStatusNote != null || feedPage > 1 || feedTotalPages > 1) {
                        Text(
                            text = when {
                                !selectedModelName.isNullOrBlank() && (feedPage > 1 || feedTotalPages > 1) ->
                                    "Trang $feedPage / $feedTotalPages • ${feedItems.size} video/trang"
                                webStatusNote != null -> webStatusNote
                                feedPage > 1 || feedTotalPages > 1 -> "Trang $feedPage • ${feedItems.size} video/trang"
                                else -> "Chọn model bên trái để lọc feed hoặc thêm từ mục Khám phá bên dưới."
                            },
                            color = colors.textSecondary,
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (webSyncing || feedLoading || feedLoadingMore) {
                    CircularProgressIndicator(color = accent, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                }
            }

            if (modelSearchLoading || modelSearchResults.isNotEmpty() || modelSearchError != null) {
                TvVodModelSearchResultsStrip(
                    query = modelSearchQuery,
                    results = modelSearchResults,
                    loading = modelSearchLoading,
                    error = modelSearchError,
                    followedModels = followedModels,
                    accent = accent,
                    onOpenModelProfile = onOpenModelProfile,
                    onToggleFollowModel = onToggleFollowModel,
                    onClear = onClearModelSearch
                )
            }

            when {
                feedError != null -> {
                    Text(feedError, color = colors.warning, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
                feedItems.isEmpty() && !feedLoading -> {
                    M3Surface(
                        color = colors.surface900,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (followedModels.isEmpty()) {
                                "Chưa theo dõi model nào. Thêm ở hàng Khám phá bên dưới hoặc bấm Đăng nhập Web."
                            } else {
                                "Chưa tải được video mới cho model đang chọn."
                            },
                            color = colors.textSecondary,
                            fontSize = 12.5.sp,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
                else -> {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(4),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f).fillMaxWidth()
                    ) {
                        items(feedItems, key = { "tv_ff_${it.id}" }) { vid ->
                            TvVodCamPosterCard(
                                item = vid,
                                accent = accent,
                                onClick = { onOpenVideoDetail(vid) }
                            )
                        }
                        if (feedTotalPages > 1 || feedHasMore || feedPage > 1) {
                            item(span = { GridItemSpan(maxLineSpan) }, key = "tv_ff_pager") {
                                val safeCur = feedPage.coerceAtLeast(1)
                                val maxPage = maxOf(feedTotalPages, if (feedHasMore) safeCur + 1 else safeCur).coerceAtLeast(1)
                                val startPage = (safeCur - 2).coerceAtLeast(1)
                                val endPage = (startPage + 4).coerceAtMost(maxPage)
                                val adjustedStart = (endPage - 4).coerceAtLeast(1)
                                val pages = (adjustedStart..endPage).toList()
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (safeCur > 1) {
                                        TvFocusButton(
                                            label = "‹ Trước",
                                            onClick = { onSelectFeedPage(safeCur - 1) }
                                        )
                                    }
                                    pages.forEach { p ->
                                        TvFocusButton(
                                            label = "$p",
                                            selected = p == safeCur,
                                            onClick = { if (p != safeCur) onSelectFeedPage(p) }
                                        )
                                    }
                                    if (safeCur < feedTotalPages || feedHasMore) {
                                        TvFocusButton(
                                            label = "Sau ›",
                                            onClick = { onSelectFeedPage(safeCur + 1) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (discoverModels.isNotEmpty()) {
                Text(
                    text = "Khám phá thêm (/models)",
                    color = colors.textPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(discoverModels.take(8), key = { "tv_dm_${it.key}" }) { dm ->
                        val isFol = followedModels.any { it.key == dm.key || (dm.modelId.isNotBlank() && it.modelId == dm.modelId) }
                        M3Surface(
                            color = colors.surface900,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.1f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                TvVodModelAvatar(model = dm, accent = accent, sizeDp = 26)
                                Text(dm.displayName, color = colors.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                TvFocusButton(
                                    label = "Xem",
                                    onClick = { onOpenModelProfile(dm) }
                                )
                                TvFocusButton(
                                    label = if (isFol) "✓ Đã theo" else "+ Theo dõi",
                                    selected = isFol,
                                    onClick = { onToggleFollowModel(dm) }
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
internal fun TvVodDiscoverModelsPanel(
    models: List<VodFollowedModel>,
    followedModels: List<VodFollowedModel>,
    loading: Boolean,
    accent: Color,
    modelSearchQuery: String = "",
    modelSearchResults: List<VodFollowedModel> = emptyList(),
    modelSearchLoading: Boolean = false,
    modelSearchError: String? = null,
    hasMore: Boolean = false,
    loadingMore: Boolean = false,
    currentPage: Int = 1,
    onLoadMore: () -> Unit = {},
    onOpenModelSearch: () -> Unit = {},
    onClearModelSearch: () -> Unit = {},
    onOpenModelProfile: (VodFollowedModel) -> Unit,
    onToggleFollowModel: (VodFollowedModel) -> Unit
) {
    val colors = LocalQuanglnColors.current
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Danh sách Model (/models)",
                color = colors.textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold
            )
            TvFocusButton(
                label = if (modelSearchQuery.isBlank()) "🔍 Tìm model" else "Tìm: ${modelSearchQuery.take(10)}",
                selected = modelSearchQuery.isNotBlank(),
                onClick = onOpenModelSearch
            )
        }
        if (modelSearchLoading || modelSearchResults.isNotEmpty() || modelSearchError != null) {
            TvVodModelSearchResultsStrip(
                query = modelSearchQuery,
                results = modelSearchResults,
                loading = modelSearchLoading,
                error = modelSearchError,
                followedModels = followedModels,
                accent = accent,
                onOpenModelProfile = onOpenModelProfile,
                onToggleFollowModel = onToggleFollowModel,
                onClear = onClearModelSearch
            )
        }
        if (loading && models.isEmpty()) {
            Box(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = accent)
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(4.dp),
                modifier = Modifier.weight(1f).fillMaxWidth()
            ) {
                items(models, key = { "tv_dgrid_${it.key}" }) { dm ->
                    val isFol = followedModels.any { it.key == dm.key || (dm.modelId.isNotBlank() && it.modelId == dm.modelId) }
                    M3Surface(
                        color = colors.surface900,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f))
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TvVodModelAvatar(model = dm, accent = accent, sizeDp = 38)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(dm.displayName, color = colors.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(dm.site.ifBlank { "LiveCam Model" }, color = colors.textSecondary, fontSize = 11.sp, maxLines = 1)
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TvFocusButton(label = "Trang Model", onClick = { onOpenModelProfile(dm) })
                                TvFocusButton(
                                    label = if (isFol) "✓ Đang theo dõi" else "+ Theo dõi",
                                    selected = isFol,
                                    onClick = { onToggleFollowModel(dm) }
                                )
                            }
                        }
                    }
                }
                if (hasMore) {
                    item(span = { GridItemSpan(maxLineSpan) }, key = "tv_dm_more") {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            TvFocusButton(
                                label = if (loadingMore) "Đang tải trang ${currentPage + 1}..." else "Tải thêm trang ${currentPage + 1}",
                                selected = false,
                                onClick = onLoadMore
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun TvVodWebsiteFilterRibbon(
    websites: List<String>,
    selectedWebsite: String?,
    onSelectWebsite: (String?) -> Unit
) {
    val colors = LocalQuanglnColors.current
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        item(key = "tv_lcr_site_label") {
            Text(
                text = "Websites:",
                color = colors.textSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
        item(key = "tv_lcr_site_all") {
            TvFocusButton(
                label = "Tất cả",
                selected = selectedWebsite.isNullOrBlank(),
                onClick = { onSelectWebsite(null) }
            )
        }
        items(websites, key = { "tv_lcr_site_${it.lowercase()}" }) { site ->
            val active = selectedWebsite.equals(site, ignoreCase = true)
            TvFocusButton(
                label = site,
                selected = active,
                onClick = { onSelectWebsite(if (active) null else site) }
            )
        }
    }
}

@Composable
internal fun TvVodModelSearchResultsStrip(
    query: String,
    results: List<VodFollowedModel>,
    loading: Boolean,
    error: String?,
    followedModels: List<VodFollowedModel>,
    accent: Color,
    clearLabel: String = "Xóa tìm",
    onOpenModelProfile: (VodFollowedModel) -> Unit,
    onToggleFollowModel: (VodFollowedModel) -> Unit,
    onClear: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (loading) "Đang tìm model \"$query\"..." else "Model khớp \"$query\" (${results.size})",
                color = colors.textPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
            TvFocusButton(label = clearLabel, onClick = onClear)
        }
        if (error != null && results.isEmpty() && !loading) {
            Text(error, color = colors.warning, fontSize = 12.sp)
        } else if (results.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(results.take(12), key = { "tv_msr_${it.key}" }) { m ->
                    val isFol = followedModels.any { it.key == m.key || (m.modelId.isNotBlank() && it.modelId == m.modelId) }
                    M3Surface(
                        color = colors.surface900,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TvVodModelAvatar(model = m, accent = accent, sizeDp = 28)
                            Text(m.displayName, color = colors.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                            TvFocusButton(label = "Xem", onClick = { onOpenModelProfile(m) })
                            TvFocusButton(
                                label = if (isFol) "✓ Đã theo" else "+ Theo dõi",
                                selected = isFol,
                                onClick = { onToggleFollowModel(m) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun TvVodDetailModelFollowRow(
    item: VodItem,
    isModelFollowed: Boolean,
    accent: Color = LocalQuanglnColors.current.accent,
    onOpenModelProfile: () -> Unit,
    onToggleFollowModel: () -> Unit,
    onSelectTag: (String) -> Unit
) {
    val colors = LocalQuanglnColors.current
    if (item.modelSlug.isBlank() && item.tags.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (item.modelSlug.isNotBlank()) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TvVodModelAvatar(
                    model = item.toFollowedModel() ?: VodFollowedModel(
                        key = item.id,
                        modelId = item.modelId,
                        slug = item.modelSlug,
                        displayName = item.modelSlug,
                        sourceBaseUrl = item.sourceBaseUrl,
                        avatarUrl = item.posterUrl
                    ),
                    accent = accent,
                    sizeDp = 30
                )
                Text(
                    text = "Model: ${item.modelSlug}" + (if (item.siteName.isNotBlank()) " • ${item.siteName}" else ""),
                    color = colors.textPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
                TvFocusButton(
                    label = if (isModelFollowed) "✓ Đang theo dõi" else "+ Theo dõi",
                    selected = isModelFollowed,
                    onClick = onToggleFollowModel
                )
                TvFocusButton(
                    label = "Xem trang Model",
                    onClick = onOpenModelProfile
                )
            }
        }
        if (item.tags.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(item.tags.take(12), key = { "tv_tag_$it" }) { tag ->
                    TvFocusButton(
                        label = "#$tag",
                        onClick = { onSelectTag(tag) }
                    )
                }
            }
        }
    }
}
