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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import com.quangln.tv.core.vod.StripchatFilterState
import com.quangln.tv.core.vod.VodCountryFilter
import com.quangln.tv.core.vod.VodFollowedModel
import com.quangln.tv.core.vod.VodItem
import com.quangln.tv.core.vod.VodStripchatSort
import com.quangln.tv.core.vod.VodViewModel
import com.quangln.tv.ui.theme.LocalQuanglnColors

@Composable
internal fun TvVodStripchatFilterRibbon(
    filterState: StripchatFilterState,
    webLoggedIn: Boolean,
    webSyncing: Boolean,
    accent: Color,
    vodViewModel: VodViewModel,
    onOpenLoginSync: () -> Unit,
    onOpenFilterDialog: () -> Unit
) {
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        item(key = "tv_sc_login") {
            val lbl = when {
                webSyncing -> "Đang đồng bộ..."
                webLoggedIn && filterState.accountUsername.isNotBlank() -> "✓ @${filterState.accountUsername}"
                webLoggedIn -> "✓ Đã đăng nhập"
                else -> "Đăng nhập & Đồng bộ"
            }
            TvFocusButton(
                label = lbl,
                selected = webLoggedIn,
                onClick = onOpenLoginSync
            )
        }
        item(key = "tv_sc_filters") {
            val count = listOf(
                filterState.selectedTagSlug.isNotBlank(),
                filterState.onlyHd,
                filterState.onlyPublic,
                filterState.sort != VodStripchatSort.POPULAR
            ).count { it }
            TvFocusButton(
                label = if (count > 0) "Danh mục Web ($count)" else "Danh mục Web",
                selected = count > 0,
                onClick = onOpenFilterDialog
            )
        }
        item(key = "tv_sc_hd") {
            TvFocusButton(
                label = "Chỉ HD",
                selected = filterState.onlyHd,
                onClick = { vodViewModel.toggleStripchatOnlyHd() }
            )
        }
        item(key = "tv_sc_public") {
            TvFocusButton(
                label = "Bỏ khóa 🔒",
                selected = filterState.onlyPublic,
                onClick = { vodViewModel.toggleStripchatOnlyPublic() }
            )
        }
        items(VodStripchatSort.entries, key = { "tv_sc_sort_${it.id}" }) { sort ->
            TvFocusButton(
                label = sort.label,
                selected = filterState.sort == sort,
                onClick = { vodViewModel.selectStripchatSort(sort) }
            )
        }
        if (filterState.selectedTagSlug.isNotBlank()) {
            item(key = "tv_sc_tag_clear") {
                TvFocusButton(
                    label = "#${filterState.selectedTagLabel.ifBlank { filterState.selectedTagSlug }} ×",
                    selected = true,
                    onClick = { vodViewModel.clearStripchatTagFilter() }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TvVodStripchatFilterDialog(
    filterState: StripchatFilterState,
    countries: List<VodCountryFilter>,
    selectedCountrySlug: String,
    accent: Color,
    onApply: (
        primaryTag: String,
        tagSlug: String,
        tagLabel: String,
        countrySlug: String,
        onlyHd: Boolean,
        onlyPublic: Boolean,
        sort: VodStripchatSort
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    var tempPrimary by remember(filterState.primaryTag) { mutableStateOf(filterState.primaryTag) }
    var tempTagSlug by remember(filterState.selectedTagSlug) { mutableStateOf(filterState.selectedTagSlug) }
    var tempTagLabel by remember(filterState.selectedTagLabel) { mutableStateOf(filterState.selectedTagLabel) }
    var tempCountry by remember(selectedCountrySlug) { mutableStateOf(selectedCountrySlug) }
    var tempOnlyHd by remember(filterState.onlyHd) { mutableStateOf(filterState.onlyHd) }
    var tempOnlyPublic by remember(filterState.onlyPublic) { mutableStateOf(filterState.onlyPublic) }
    var tempSort by remember(filterState.sort) { mutableStateOf(filterState.sort) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xD9020617)),
        contentAlignment = Alignment.Center
    ) {
        M3Surface(
            color = colors.surface900,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
            modifier = Modifier
                .fillMaxWidth(0.84f)
                .heightIn(max = 560.dp)
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Bộ lọc danh mục Live Cam (từ Web)",
                            color = colors.textPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "Dùng D-Pad chọn danh mục • Chất lượng Live luôn đặt cao nhất",
                            color = colors.textSecondary,
                            fontSize = 12.sp
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TvFocusButton(
                            label = "Đặt lại",
                            onClick = {
                                tempPrimary = "girls"
                                tempTagSlug = ""
                                tempTagLabel = ""
                                tempCountry = "all"
                                tempOnlyHd = false
                                tempOnlyPublic = false
                                tempSort = VodStripchatSort.POPULAR
                            }
                        )
                        TvFocusButton(label = "Hủy", onClick = onDismiss)
                        TvFocusButton(
                            label = "Áp dụng",
                            selected = true,
                            onClick = {
                                onApply(tempPrimary, tempTagSlug, tempTagLabel, tempCountry, tempOnlyHd, tempOnlyPublic, tempSort)
                                onDismiss()
                            }
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Nhóm chính & Tùy chọn", color = colors.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("girls" to "Cô gái", "couples" to "Cặp đôi", "trans" to "Trans", "men" to "Nam").forEach { (id, lbl) ->
                            TvFocusButton(label = lbl, selected = tempPrimary == id, onClick = { tempPrimary = id })
                        }
                        TvFocusButton(label = "Chỉ HD", selected = tempOnlyHd, onClick = { tempOnlyHd = !tempOnlyHd })
                        TvFocusButton(label = "Ẩn phòng khóa 🔒", selected = tempOnlyPublic, onClick = { tempOnlyPublic = !tempOnlyPublic })
                    }
                    Text("Sắp xếp", color = colors.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        VodStripchatSort.entries.forEach { s ->
                            TvFocusButton(label = s.label, selected = tempSort == s, onClick = { tempSort = s })
                        }
                    }
                    Text("Quốc gia / Khu vực", color = colors.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        countries.forEach { c ->
                            TvFocusButton(label = c.shortLabel, selected = tempCountry == c.slug, onClick = { tempCountry = c.slug })
                        }
                    }
                    filterState.tagGroups.forEach { g ->
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(g.title, color = colors.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                g.tags.forEach { opt ->
                                    val isSel = tempTagSlug == opt.slug
                                    val lbl = if (opt.count > 0) "${opt.label} (${opt.count})" else opt.label
                                    TvFocusButton(
                                        label = lbl,
                                        selected = isSel,
                                        onClick = {
                                            if (isSel) {
                                                tempTagSlug = ""
                                                tempTagLabel = ""
                                            } else {
                                                tempTagSlug = opt.slug
                                                tempTagLabel = opt.label
                                            }
                                        }
                                    )
                                }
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
internal fun TvVodStripchatFollowingPanel(
    followedModels: List<VodFollowedModel>,
    feedItems: List<VodItem>,
    accountUsername: String,
    webLoggedIn: Boolean,
    webSyncing: Boolean,
    webStatusNote: String?,
    feedLoading: Boolean,
    feedError: String?,
    accent: Color,
    onOpenWebLogin: () -> Unit,
    onResyncWeb: () -> Unit,
    onRefreshFeed: () -> Unit,
    onOpenLiveRoom: (VodItem) -> Unit
) {
    val colors = LocalQuanglnColors.current
    var liveFilter by remember { mutableStateOf("all") }
    val liveCount = remember(feedItems) { feedItems.count { it.categoryName == "Đang phát trực tiếp" } }
    val visibleItems = remember(feedItems, liveFilter) {
        if (liveFilter == "live") feedItems.filter { it.categoryName == "Đang phát trực tiếp" } else feedItems
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        M3Surface(
            color = colors.surface900,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, if (webLoggedIn) Color(0xFF22C55E).copy(alpha = 0.55f) else colors.borderSubtle),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = if (webLoggedIn) {
                            "Tài khoản đã đồng bộ${if (accountUsername.isNotBlank()) " @$accountUsername" else ""}"
                        } else {
                            "Đồng bộ Model đã theo dõi từ tài khoản Web"
                        },
                        color = colors.textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = webStatusNote ?: "${followedModels.size} model đang theo dõi • $liveCount đang Live",
                        color = colors.textSecondary,
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                TvFocusButton(
                    label = if (webLoggedIn) "Mở Web" else "Đăng nhập Web",
                    selected = !webLoggedIn,
                    onClick = onOpenWebLogin
                )
                TvFocusButton(
                    label = if (webSyncing) "Đang đồng bộ..." else "↻ Đồng bộ",
                    onClick = onResyncWeb
                )
                TvFocusButton(label = "Tất cả (${feedItems.size})", selected = liveFilter == "all", onClick = { liveFilter = "all" })
                TvFocusButton(label = "🔴 Live ($liveCount)", selected = liveFilter == "live", onClick = { liveFilter = "live" })
                TvFocusButton(label = "↻", onClick = onRefreshFeed)
            }
        }

        when {
            feedLoading -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = accent)
            }
            !feedError.isNullOrBlank() -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(feedError, color = colors.warning, fontSize = 13.sp)
            }
            visibleItems.isEmpty() -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    "Chưa có model nào. Bấm \"Đăng nhập Web\" → đăng nhập → bấm \"✓ Đồng bộ\".",
                    color = colors.textSecondary,
                    fontSize = 13.sp
                )
            }
            else -> LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(visibleItems, key = { "tv_sc_fol_${it.id}" }) { item ->
                    val isLive = item.categoryName == "Đang phát trực tiếp"
                    val context = LocalContext.current
                    val imgReq = remember(item.posterUrl, item.referer, context) {
                        if (item.posterUrl.isNotBlank()) {
                            ImageRequest.Builder(context)
                                .data(item.posterUrl)
                                .apply { if (item.referer.isNotBlank()) addHeader("Referer", item.referer) }
                                .crossfade(true)
                                .build()
                        } else null
                    }
                    TvSurface(
                        onClick = { onOpenLiveRoom(item) },
                        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(12.dp)),
                        colors = ClickableSurfaceDefaults.colors(
                            containerColor = colors.surface900,
                            focusedContainerColor = colors.surface800
                        ),
                        border = ClickableSurfaceDefaults.border(
                            focusedBorder = Border(BorderStroke(2.dp, accent), shape = RoundedCornerShape(12.dp))
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(16f / 10f)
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
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xAA020617))))
                                )
                                M3Surface(
                                    color = if (isLive) Color(0xE6DC2626) else Color(0xCC334155),
                                    shape = RoundedCornerShape(6.dp),
                                    modifier = Modifier.align(Alignment.TopStart).padding(6.dp)
                                ) {
                                    Text(
                                        text = if (isLive) "LIVE" else if (item.title.startsWith("🔒")) "KHÓA" else "OFF",
                                        color = Color.White,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                Text(
                                    text = item.remarks.ifBlank { item.categoryName },
                                    color = Color(0xFFE2E8F0),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    modifier = Modifier.align(Alignment.BottomStart).padding(6.dp)
                                )
                            }
                            Text(
                                text = item.title,
                                color = colors.textPrimary,
                                fontSize = 12.5.sp,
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
