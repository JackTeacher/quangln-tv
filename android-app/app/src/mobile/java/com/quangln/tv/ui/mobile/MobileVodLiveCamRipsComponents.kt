package com.quangln.tv.ui.mobile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.quangln.tv.core.vod.VodEmbedRequest
import com.quangln.tv.core.vod.VodEpisode
import com.quangln.tv.core.vod.VodFollowedModel
import com.quangln.tv.core.vod.VodItem
import com.quangln.tv.core.vod.VodSourceMode
import com.quangln.tv.core.vod.toFollowedModel
import com.quangln.tv.ui.shared.VodEmbedPlayerOverlay
import com.quangln.tv.ui.shared.VodWebMode
import com.quangln.tv.ui.theme.LocalQuanglnColors

@Composable
internal fun MobileVodSessionVerifyCard(
    targetUrl: String,
    accent: Color,
    onOpenWebVerify: () -> Unit,
    onRetry: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    Surface(
        color = colors.surface900,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, colors.warning.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                color = colors.warning.copy(alpha = 0.16f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Security,
                        contentDescription = null,
                        tint = colors.warning,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
            Text(
                text = "Trang nguồn yêu cầu xác nhận phiên",
                color = colors.textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Kết nối trực tiếp nhận HTTP 403. QUANGLN TV không vượt rào ngầm — hãy mở WebView hiển thị để tự xác nhận phiên, sau đó quay lại app sẽ tự dùng cookie hợp lệ cho Lưới Poster Native.",
                color = colors.textSecondary,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                lineHeight = 17.sp
            )
            Text(
                text = targetUrl,
                color = accent,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedButton(
                    onClick = onRetry,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Thử lại", color = colors.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
                Button(
                    onClick = onOpenWebVerify,
                    colors = ButtonDefaults.buttonColors(containerColor = accent),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1.6f)
                ) {
                    Text("Mở WebView xác nhận", color = colors.onAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
        }
    }
}

@Composable
internal fun MobileVodWebSessionModal(
    title: String,
    url: String,
    verifyActionLabel: String,
    onDone: (currentUrl: String, pageHtml: String) -> Unit,
    onStremioManifestCaptured: ((String) -> Unit)? = null,
    onClose: () -> Unit
) {
    val req = remember(url, title) {
        val ep = VodEpisode(label = "Web", url = url, streamType = "embed", skipDefaultReferer = true)
        val item = VodItem(
            id = "lcr_session_${url.hashCode()}",
            sourceMode = VodSourceMode.CUSTOM_MACCMS,
            title = title,
            posterUrl = "",
            episodes = listOf(ep),
            referer = url
        )
        VodEmbedRequest(item, ep)
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        VodEmbedPlayerOverlay(
            request = req,
            isTv = false,
            isFullscreen = true,
            mode = VodWebMode.BROWSE_SPA,
            applyBrowseStatusBarPadding = true,
            verifyActionLabel = verifyActionLabel,
            onVerifyDoneWithHtml = onDone,
            onStremioManifestCaptured = onStremioManifestCaptured,
            onBrowseSwitchSource = onClose,
            onSwitchToExoPlayer = {},
            onClose = onClose
        )
    }
}

@Composable
internal fun MobileVodCamPosterCard(
    item: VodItem,
    accent: Color,
    modifier: Modifier = Modifier,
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

    Surface(
        onClick = onClick,
        color = colors.surface900,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, colors.borderSubtle),
        modifier = modifier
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
                    Surface(
                        color = Color(0xCC020617),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(5.dp)
                    ) {
                        Text(
                            text = item.siteName.ifBlank { item.area },
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                    }
                }
                Surface(
                    color = Color(0xFFE11D48),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(5.dp)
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
                    Surface(
                        color = Color(0xD8020617),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(5.dp)
                    ) {
                        Text(
                            text = item.remarks,
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            Column(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = item.modelSlug.ifBlank { item.title },
                    color = colors.textPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = item.categoryName.ifBlank { "Live" },
                        color = accent,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (item.year.isNotBlank()) {
                        Text(
                            text = item.year,
                            color = colors.textSecondary,
                            fontSize = 10.sp,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun MobileVodWebsiteFilterStrip(
    websites: List<String>,
    selectedWebsite: String?,
    accent: Color,
    onSelectWebsite: (String?) -> Unit
) {
    val colors = LocalQuanglnColors.current
    LazyRow(
        contentPadding = PaddingValues(horizontal = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        item(key = "lcr_site_label") {
            Text(
                text = "Nền tảng:",
                color = colors.textSecondary,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false
            )
        }
        item(key = "lcr_site_all") {
            val active = selectedWebsite.isNullOrBlank()
            Surface(
                onClick = { if (!active) onSelectWebsite(null) },
                color = if (active) colors.selectedChipBg else colors.surface900,
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, if (active) colors.selectedChipBg else colors.borderSubtle)
            ) {
                Text(
                    text = "Tất cả",
                    color = if (active) colors.selectedChipText else colors.textPrimary,
                    fontSize = 11.5.sp,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                )
            }
        }
        items(websites, key = { "lcr_site_${it.lowercase()}" }) { site ->
            val active = selectedWebsite.equals(site, ignoreCase = true)
            Surface(
                onClick = { onSelectWebsite(if (active) null else site) },
                color = if (active) accent.copy(alpha = 0.22f) else colors.surface900,
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, if (active) accent else colors.borderSubtle)
            ) {
                Text(
                    text = site,
                    color = if (active) accent else colors.textPrimary,
                    fontSize = 11.5.sp,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
internal fun MobileVodTagFilterBanner(
    tag: String,
    accent: Color,
    onClear: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    Surface(
        color = accent.copy(alpha = 0.14f),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Đang lọc tag: #$tag",
                color = colors.textPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Surface(
                onClick = onClear,
                color = colors.surface900,
                shape = RoundedCornerShape(999.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = null, tint = colors.textPrimary, modifier = Modifier.size(13.dp))
                    Text("Bỏ lọc", color = colors.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun MobileVodModelAvatar(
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
            fontSize = (sizeDp * 0.34f).coerceAtLeast(10f).sp,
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

@Composable
internal fun MobileVodModelProfileBanner(
    model: VodFollowedModel,
    isFollowed: Boolean,
    accent: Color,
    onToggleFollow: () -> Unit,
    onBack: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    Surface(
        color = colors.surface900,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                onClick = onBack,
                color = colors.surface800,
                shape = CircleShape,
                modifier = Modifier.size(32.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Quay lại", tint = Color.White, modifier = Modifier.size(16.dp))
                }
            }
            MobileVodModelAvatar(model = model, accent = accent, sizeDp = 38)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = model.displayName,
                    color = colors.textPrimary,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = listOf(model.site, model.category).filter { it.isNotBlank() }.joinToString(" • ").ifBlank { "Trang Model" },
                    color = colors.textSecondary,
                    fontSize = 11.sp,
                    maxLines = 1
                )
            }
            MobileVodFollowButton(
                isFollowed = isFollowed,
                accent = accent,
                onClick = onToggleFollow
            )
        }
    }
}

@Composable
internal fun MobileVodFollowButton(
    isFollowed: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    Surface(
        onClick = onClick,
        color = if (isFollowed) colors.surface800 else accent,
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(1.dp, if (isFollowed) colors.borderSubtle else accent)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = if (isFollowed) Icons.Rounded.Check else Icons.Rounded.Add,
                contentDescription = null,
                tint = if (isFollowed) accent else colors.onAccent,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = if (isFollowed) "Đang theo dõi" else "Theo dõi",
                color = if (isFollowed) colors.textPrimary else colors.onAccent,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
internal fun MobileVodFollowingPanel(
    followedModels: List<VodFollowedModel>,
    discoverModels: List<VodFollowedModel>,
    feedItems: List<VodItem>,
    selectedModelId: String?,
    originFilter: String,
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
    onSearchModel: (String) -> Unit = {},
    onClearModelSearch: () -> Unit = {},
    onSelectModelId: (String?) -> Unit,
    onSelectOriginFilter: (String) -> Unit,
    onOpenWebLogin: () -> Unit,
    onResyncWeb: () -> Unit,
    onScanMoreModels: () -> Unit = {},
    onLoadMoreFeed: () -> Unit = {},
    onSelectFeedPage: (Int) -> Unit = {},
    onRefreshFeed: () -> Unit,
    onToggleFollowModel: (VodFollowedModel) -> Unit,
    onOpenModelProfile: (VodFollowedModel) -> Unit,
    onOpenVideoDetail: (VodItem) -> Unit
) {
    val colors = LocalQuanglnColors.current
    val webCount = remember(followedModels) { followedModels.count { it.followedWeb } }
    val localCount = remember(followedModels) { followedModels.count { it.followedLocal } }
    val isSynced = webLoggedIn || webCount > 0 || hasSavedWebUrl
    var localModelQuery by remember(modelSearchQuery) { mutableStateOf(modelSearchQuery) }
    val filteredModels = remember(followedModels, originFilter, localModelQuery) {
        val byOrigin = when (originFilter) {
            "web" -> followedModels.filter { it.followedWeb }
            "local" -> followedModels.filter { it.followedLocal }
            else -> followedModels
        }
        val needle = localModelQuery.trim().lowercase()
        if (needle.isEmpty()) byOrigin
        else byOrigin.filter { needle in it.displayName.lowercase() || needle in it.slug.lowercase() }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Only show full Web Account Sync banner when NOT yet synced
        if (!isSynced) {
            Surface(
                color = colors.surface900,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, colors.warning.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Sync,
                            contentDescription = null,
                            tint = colors.warning,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Chưa đồng bộ tài khoản Web",
                                color = colors.textPrimary,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = webStatusNote ?: "Theo dõi cục bộ dùng ngay; đăng nhập WebView để kéo thêm danh sách từ web.",
                                color = colors.textSecondary,
                                fontSize = 11.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (webSyncing) {
                            CircularProgressIndicator(color = accent, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onOpenWebLogin,
                            colors = ButtonDefaults.buttonColors(containerColor = accent),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1.3f)
                        ) {
                            Text(
                                text = "Đăng nhập WebView",
                                color = colors.onAccent,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                        OutlinedButton(
                            onClick = onResyncWeb,
                            enabled = !webSyncing,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Đồng bộ lại", color = colors.textPrimary, fontSize = 11.5.sp, maxLines = 1)
                        }
                    }
                }
            }
        }

        // Model Search Bar (filters local avatar strip + searches remote web models)
        MobileVodModelSearchBar(
            query = localModelQuery,
            loading = modelSearchLoading,
            accent = accent,
            onQueryChange = { localModelQuery = it },
            onSubmit = { onSearchModel(localModelQuery) },
            onClear = {
                localModelQuery = ""
                onClearModelSearch()
            }
        )
        if (modelSearchResults.isNotEmpty() || modelSearchError != null) {
            MobileVodModelSearchResultsBox(
                query = modelSearchQuery.ifBlank { localModelQuery },
                results = modelSearchResults,
                error = modelSearchError,
                followedModels = followedModels,
                accent = accent,
                onOpenModel = onOpenModelProfile,
                onToggleFollow = onToggleFollowModel,
                onClear = {
                    localModelQuery = ""
                    onClearModelSearch()
                }
            )
        }

        // Origin Filter Pills (own horizontally-scrollable row so labels never clip)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val pills = listOf(
                    "all" to "Tất cả (${followedModels.size})",
                    "web" to "Web ($webCount)",
                    "local" to "Trên máy ($localCount)"
                )
                pills.forEach { (key, label) ->
                    val active = originFilter == key
                    Surface(
                        onClick = { onSelectOriginFilter(key) },
                        color = if (active) colors.selectedChipBg else colors.surface900,
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, if (active) colors.selectedChipBg else colors.borderSubtle)
                    ) {
                        Text(
                            text = label,
                            color = if (active) colors.selectedChipText else colors.textPrimary,
                            fontSize = 11.5.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }
            if (isSynced) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        onClick = { if (!webSyncing) onResyncWeb() },
                        color = colors.surface900,
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, colors.borderSubtle)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            if (webSyncing) {
                                CircularProgressIndicator(color = accent, modifier = Modifier.size(12.dp), strokeWidth = 1.8.dp)
                            } else {
                                Icon(Icons.Rounded.Sync, contentDescription = null, tint = Color(0xFF10B981), modifier = Modifier.size(14.dp))
                            }
                            Text(
                                text = "Đồng bộ lại",
                                color = colors.textPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                    Surface(
                        onClick = { if (!scanningBatch) onScanMoreModels() },
                        color = colors.surface900,
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, colors.borderSubtle)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (scanningBatch) {
                                CircularProgressIndicator(color = accent, modifier = Modifier.size(11.dp), strokeWidth = 1.6.dp)
                            }
                            Text(
                                text = "+5 trang",
                                color = accent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                    Surface(
                        onClick = onOpenWebLogin,
                        color = colors.surface900,
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, colors.borderSubtle)
                    ) {
                        Text(
                            text = "WebView",
                            color = accent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                        )
                    }
                }
                if (!webStatusNote.isNullOrBlank()) {
                    Text(
                        text = webStatusNote,
                        color = colors.textSecondary,
                        fontSize = 11.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // Followed Avatar Strip (pixel-balanced "Tất cả" + model cards)
        if (filteredModels.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item(key = "follow_all") {
                    val active = selectedModelId == null
                    Surface(
                        onClick = { onSelectModelId(null) },
                        color = if (active) accent.copy(alpha = 0.2f) else colors.surface900,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, if (active) accent else colors.borderSubtle),
                        modifier = Modifier.width(82.dp).height(94.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically)
                        ) {
                            Box(
                                modifier = Modifier.size(38.dp).clip(CircleShape).background(accent),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${filteredModels.size}",
                                    color = colors.onAccent,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1
                                )
                            }
                            Text(
                                text = "Tất cả",
                                color = colors.textPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                            Text(
                                text = "Feed",
                                color = accent,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }
                }
                items(filteredModels, key = { it.key }) { model ->
                    val active = selectedModelId == model.key
                    Surface(
                        onClick = { onSelectModelId(model.key) },
                        color = if (active) accent.copy(alpha = 0.2f) else colors.surface900,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, if (active) accent else colors.borderSubtle),
                        modifier = Modifier.width(82.dp).height(94.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically)
                        ) {
                            MobileVodModelAvatar(model = model, accent = accent, sizeDp = 38)
                            Text(
                                text = model.displayName,
                                color = colors.textPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = when {
                                    model.followedWeb && model.followedLocal -> "W+M"
                                    model.followedWeb -> "Web"
                                    else -> "Máy"
                                },
                                color = if (model.followedWeb) Color(0xFF34D399) else colors.textSecondary,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // Feed Header & Videos
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (!selectedModelName.isNullOrBlank()) {
                        "Video của $selectedModelName ($feedTotalItems)"
                    } else {
                        "Video mới từ model đang theo dõi"
                    },
                    color = colors.textPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (feedLoadingMore && !selectedModelName.isNullOrBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        CircularProgressIndicator(color = accent, modifier = Modifier.size(11.dp), strokeWidth = 1.6.dp)
                        Text(
                            text = "Đang gom thêm video các trang cũ...",
                            color = colors.textSecondary,
                            fontSize = 10.5.sp,
                            maxLines = 1
                        )
                    }
                } else if (feedPage > 1 || feedTotalPages > 1) {
                    Text(
                        text = if (!selectedModelName.isNullOrBlank()) {
                            "Trang $feedPage / $feedTotalPages • ${feedItems.size} video/trang"
                        } else {
                            "Trang $feedPage • ${feedItems.size} video/trang"
                        },
                        color = colors.textSecondary,
                        fontSize = 10.5.sp,
                        maxLines = 1
                    )
                }
            }
            Surface(onClick = onRefreshFeed, color = colors.surface900, shape = RoundedCornerShape(8.dp)) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, tint = accent, modifier = Modifier.size(13.dp))
                    Text("Tải lại", color = accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        when {
            feedLoading -> {
                Box(modifier = Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = accent, modifier = Modifier.size(26.dp))
                }
            }
            feedError != null -> {
                Text(feedError, color = colors.warning, fontSize = 12.sp)
            }
            feedItems.isEmpty() -> {
                Surface(
                    color = colors.surface900,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, colors.borderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (followedModels.isEmpty()) {
                            "Bạn chưa theo dõi model nào. Bấm + Theo dõi ở mục Khám phá bên dưới hoặc đăng nhập WebView để đồng bộ."
                        } else {
                            "Chưa có video mới hoặc hãy bấm Tải lại để lấy feed từ các model đang chọn."
                        },
                        color = colors.textSecondary,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
            else -> {
                val rows = feedItems.chunked(2)
                rows.forEach { row ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        row.forEach { vid ->
                            MobileVodCamPosterCard(
                                item = vid,
                                accent = accent,
                                modifier = Modifier.weight(1f),
                                onClick = { onOpenVideoDetail(vid) }
                            )
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
                if (feedTotalPages > 1 || feedHasMore || feedPage > 1) {
                    MobileVodFollowingPaginationBar(
                        currentPage = feedPage.coerceAtLeast(1),
                        totalPages = feedTotalPages.coerceAtLeast(1),
                        hasMore = feedHasMore,
                        loading = feedLoadingMore && selectedModelName.isNullOrBlank(),
                        itemCount = feedItems.size,
                        accent = accent,
                        onSelectPage = onSelectFeedPage
                    )
                }
            }
        }

        // Discover More (/models)
        if (discoverModels.isNotEmpty()) {
            Text(
                text = "Khám phá thêm (/models)",
                color = colors.textPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 4.dp)
            )
            discoverModels.take(8).forEach { dm ->
                val isFol = followedModels.any { it.key == dm.key || (dm.modelId.isNotBlank() && it.modelId == dm.modelId) }
                MobileVodModelRowCard(
                    model = dm,
                    isFollowed = isFol,
                    accent = accent,
                    onOpen = { onOpenModelProfile(dm) },
                    onToggleFollow = { onToggleFollowModel(dm) }
                )
            }
        }
    }
}

@Composable
private fun MobileVodFollowingPaginationBar(
    currentPage: Int,
    totalPages: Int,
    hasMore: Boolean,
    loading: Boolean,
    itemCount: Int,
    accent: Color,
    onSelectPage: (Int) -> Unit
) {
    val colors = LocalQuanglnColors.current
    val maxPage = maxOf(totalPages, if (hasMore) currentPage + 1 else currentPage).coerceAtLeast(1)
    val startPage = (currentPage - 2).coerceAtLeast(1)
    val endPage = (startPage + 4).coerceAtMost(maxPage)
    val adjustedStart = (endPage - 4).coerceAtLeast(1)
    val pages = (adjustedStart..endPage).toList()

    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val canPrev = currentPage > 1 && !loading
            Surface(
                onClick = { if (canPrev) onSelectPage(currentPage - 1) },
                enabled = canPrev,
                color = colors.surface900,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, if (canPrev) colors.borderSubtle else colors.borderSubtle.copy(alpha = 0.4f))
            ) {
                Text(
                    text = "‹",
                    color = if (canPrev) colors.textPrimary else colors.textSecondary.copy(alpha = 0.45f),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                )
            }
            pages.forEach { p ->
                val active = p == currentPage
                Surface(
                    onClick = { if (!loading && !active) onSelectPage(p) },
                    enabled = !loading,
                    color = if (active) accent else colors.surface900,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, if (active) accent else colors.borderSubtle)
                ) {
                    Text(
                        text = "$p",
                        color = if (active) colors.onAccent else colors.textPrimary,
                        fontSize = 12.sp,
                        fontWeight = if (active) FontWeight.ExtraBold else FontWeight.SemiBold,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp)
                    )
                }
            }
            val canNext = (currentPage < totalPages || hasMore) && !loading
            Surface(
                onClick = { if (canNext) onSelectPage(currentPage + 1) },
                enabled = canNext,
                color = colors.surface900,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, if (canNext) colors.borderSubtle else colors.borderSubtle.copy(alpha = 0.4f))
            ) {
                Text(
                    text = "›",
                    color = if (canNext) colors.textPrimary else colors.textSecondary.copy(alpha = 0.45f),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                )
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (loading) {
                CircularProgressIndicator(color = accent, modifier = Modifier.size(12.dp), strokeWidth = 1.6.dp)
            }
            Text(
                text = "Trang $currentPage / $maxPage${if (hasMore && currentPage >= totalPages) "+" else ""} • $itemCount video/trang",
                color = colors.textSecondary,
                fontSize = 11.sp
            )
        }
    }
}

@Composable
internal fun MobileVodModelRowCard(
    model: VodFollowedModel,
    isFollowed: Boolean,
    accent: Color,
    onOpen: () -> Unit,
    onToggleFollow: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    Surface(
        onClick = onOpen,
        color = colors.surface900,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, colors.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MobileVodModelAvatar(model = model, accent = accent, sizeDp = 40)
            Column(modifier = Modifier.weight(1f)) {
                Text(model.displayName, color = colors.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    text = listOf(model.site, model.category).filter { it.isNotBlank() }.joinToString(" • ").ifBlank { "LiveCam Model" },
                    color = colors.textSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            MobileVodFollowButton(isFollowed = isFollowed, accent = accent, onClick = onToggleFollow)
        }
    }
}

@Composable
internal fun MobileVodModelSearchBar(
    query: String,
    loading: Boolean,
    accent: Color,
    onQueryChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onClear: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            singleLine = true,
            placeholder = {
                Text("Tìm tên model...", color = colors.textSecondary, fontSize = 12.sp, maxLines = 1)
            },
            leadingIcon = {
                Icon(Icons.Rounded.Search, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
            },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    Surface(onClick = onClear, color = Color.Transparent, shape = CircleShape) {
                        Icon(Icons.Rounded.Close, contentDescription = "Xóa", tint = colors.textSecondary, modifier = Modifier.padding(4.dp).size(16.dp))
                    }
                }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { if (!loading && query.isNotBlank()) onSubmit() }),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = colors.textPrimary,
                unfocusedTextColor = colors.textPrimary,
                focusedBorderColor = accent,
                unfocusedBorderColor = colors.borderSubtle,
                focusedContainerColor = colors.surface900,
                unfocusedContainerColor = colors.surface900
            ),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f)
        )
        Surface(
            onClick = { if (!loading && query.isNotBlank()) onSubmit() },
            enabled = !loading && query.isNotBlank(),
            color = accent,
            shape = RoundedCornerShape(12.dp)
        ) {
            Box(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                if (loading) {
                    CircularProgressIndicator(color = colors.onAccent, modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                } else {
                    Text("Tìm", color = colors.onAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

@Composable
internal fun MobileVodModelSearchResultsBox(
    query: String,
    results: List<VodFollowedModel>,
    error: String?,
    followedModels: List<VodFollowedModel>,
    accent: Color,
    onOpenModel: (VodFollowedModel) -> Unit,
    onToggleFollow: (VodFollowedModel) -> Unit,
    onClear: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    Surface(
        color = colors.surface900,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (results.isNotEmpty()) "Model khớp \"$query\" (${results.size})" else "Kết quả tìm model",
                    color = colors.textPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
                Surface(onClick = onClear, color = colors.surface800, shape = RoundedCornerShape(999.dp)) {
                    Text("Đóng", color = colors.textSecondary, fontSize = 10.5.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                }
            }
            if (error != null && results.isEmpty()) {
                Text(error, color = colors.warning, fontSize = 11.5.sp)
            } else {
                results.take(12).forEach { m ->
                    val isFol = followedModels.any { it.key == m.key || (m.modelId.isNotBlank() && it.modelId == m.modelId) }
                    MobileVodModelRowCard(
                        model = m,
                        isFollowed = isFol,
                        accent = accent,
                        onOpen = { onOpenModel(m) },
                        onToggleFollow = { onToggleFollow(m) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MobileVodDetailTagsAndModelBar(
    item: VodItem,
    isModelFollowed: Boolean,
    accent: Color,
    onOpenModelProfile: () -> Unit,
    onToggleFollowModel: () -> Unit,
    onSelectTag: (String) -> Unit
) {
    val colors = LocalQuanglnColors.current
    if (item.modelSlug.isBlank() && item.tags.isEmpty()) return
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (item.modelSlug.isNotBlank()) {
            Surface(
                onClick = onOpenModelProfile,
                color = colors.surface900,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, colors.borderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MobileVodModelAvatar(
                        model = item.toFollowedModel() ?: VodFollowedModel(
                            key = item.id,
                            modelId = item.modelId,
                            slug = item.modelSlug,
                            displayName = item.modelSlug,
                            sourceBaseUrl = item.sourceBaseUrl,
                            avatarUrl = item.posterUrl
                        ),
                        accent = accent,
                        sizeDp = 34
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(item.modelSlug, color = colors.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        Text(
                            text = listOf(item.siteName.ifBlank { item.area }, "Xem trang Model").filter { it.isNotBlank() }.joinToString(" • "),
                            color = colors.textSecondary,
                            fontSize = 11.sp
                        )
                    }
                    MobileVodFollowButton(isFollowed = isModelFollowed, accent = accent, onClick = onToggleFollowModel)
                }
            }
        }
        if (item.tags.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                item.tags.forEach { tag ->
                    Surface(
                        onClick = { onSelectTag(tag) },
                        color = colors.surface800,
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, colors.borderSubtle)
                    ) {
                        Text(
                            text = "#$tag",
                            color = accent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}
