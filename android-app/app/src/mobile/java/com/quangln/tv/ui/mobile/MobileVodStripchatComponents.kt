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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.quangln.tv.core.vod.StripchatFilterState
import com.quangln.tv.core.vod.VodCountryFilter
import com.quangln.tv.core.vod.VodFollowedModel
import com.quangln.tv.core.vod.VodItem
import com.quangln.tv.core.vod.VodStripchatSort
import com.quangln.tv.core.vod.toFollowedModel
import com.quangln.tv.ui.theme.LocalQuanglnColors

@Composable
internal fun MobileVodStripchatQuickBar(
    filterState: StripchatFilterState,
    webLoggedIn: Boolean,
    webSyncing: Boolean,
    accent: Color,
    onOpenLoginSync: () -> Unit,
    onOpenFilterModal: () -> Unit,
    onToggleOnlyHd: () -> Unit,
    onToggleOnlyPublic: () -> Unit,
    onSelectSort: (VodStripchatSort) -> Unit,
    onClearTag: () -> Unit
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
        item(key = "sc_login_sync") {
            val label = when {
                webSyncing -> "Đang đồng bộ..."
                webLoggedIn && filterState.accountUsername.isNotBlank() -> "✓ @${filterState.accountUsername}"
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
                        CircularProgressIndicator(
                            color = accent,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(13.dp)
                        )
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
        item(key = "sc_web_filters") {
            val count = listOf(
                filterState.selectedTagSlug.isNotBlank(),
                filterState.onlyHd,
                filterState.onlyPublic,
                filterState.sort != VodStripchatSort.POPULAR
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
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = null,
                        tint = if (count > 0) accent else colors.textSecondary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = if (count > 0) "Bộ lọc Web ($count)" else "Bộ lọc Web",
                        color = if (count > 0) accent else colors.textPrimary,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
        item(key = "sc_hd") {
            MobileScChip(
                label = "Chỉ HD",
                selected = filterState.onlyHd,
                accent = accent,
                onClick = onToggleOnlyHd
            )
        }
        item(key = "sc_public") {
            MobileScChip(
                label = "Bỏ khóa 🔒",
                selected = filterState.onlyPublic,
                accent = accent,
                onClick = onToggleOnlyPublic
            )
        }
        items(VodStripchatSort.entries, key = { "sc_sort_${it.id}" }) { sort ->
            MobileScChip(
                label = sort.label,
                selected = filterState.sort == sort,
                accent = accent,
                onClick = { onSelectSort(sort) }
            )
        }
        if (filterState.selectedTagSlug.isNotBlank()) {
            item(key = "sc_active_tag") {
                Surface(
                    onClick = onClearTag,
                    color = accent.copy(alpha = 0.22f),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, accent)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "#${filterState.selectedTagLabel.ifBlank { filterState.selectedTagSlug }}",
                            color = Color.White,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Bỏ lọc",
                            tint = Color.White,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MobileScChip(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    Surface(
        onClick = onClick,
        color = if (selected) accent else colors.surface800,
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(1.dp, if (selected) accent else colors.borderSubtle)
    ) {
        Text(
            text = label,
            color = if (selected) colors.onAccent else colors.textSecondary,
            fontSize = 11.5.sp,
            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MobileVodStripchatFilterModal(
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

    val maxDialogHeight = (LocalConfiguration.current.screenHeightDp * 0.80f).dp.coerceIn(360.dp, 640.dp)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Surface(
            color = colors.surface900,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, colors.borderSubtle),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(vertical = 12.dp)
                .heightIn(max = maxDialogHeight)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Bộ lọc danh mục Live Cam",
                            color = colors.textPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "Đồng bộ nhóm & tag từ trang web • Luôn phát chất lượng cao nhất",
                            color = colors.textSecondary,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(
                        onClick = onDismiss,
                        color = colors.surface800,
                        shape = CircleShape,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Close, contentDescription = "Đóng", tint = colors.textPrimary, modifier = Modifier.size(16.dp))
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Nhóm chính", color = colors.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        listOf(
                            "girls" to "Cô gái",
                            "couples" to "Cặp đôi",
                            "trans" to "Trans",
                            "men" to "Nam"
                        ).forEach { (id, lbl) ->
                            MobileScChip(
                                label = lbl,
                                selected = tempPrimary == id,
                                accent = accent,
                                onClick = { tempPrimary = id }
                            )
                        }
                    }

                    Text("Sắp xếp", color = colors.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        VodStripchatSort.entries.forEach { s ->
                            MobileScChip(
                                label = s.label,
                                selected = tempSort == s,
                                accent = accent,
                                onClick = { tempSort = s }
                            )
                        }
                    }

                    Surface(
                        color = colors.surface800.copy(alpha = 0.7f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, colors.borderSubtle)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    Icon(Icons.Rounded.HighQuality, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                                    Text("Ưu tiên / Chỉ phòng HD", color = colors.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                                }
                                Switch(
                                    checked = tempOnlyHd,
                                    onCheckedChange = { tempOnlyHd = it },
                                    colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = accent)
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    Icon(Icons.Rounded.LockOpen, contentDescription = null, tint = Color(0xFF22C55E), modifier = Modifier.size(16.dp))
                                    Text("Ẩn phòng khóa 🔒 (Private/Ticket)", color = colors.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                                }
                                Switch(
                                    checked = tempOnlyPublic,
                                    onCheckedChange = { tempOnlyPublic = it },
                                    colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = accent)
                                )
                            }
                        }
                    }

                    Text("Quốc gia / Khu vực", color = colors.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        countries.forEach { c ->
                            MobileScChip(
                                label = c.shortLabel,
                                selected = tempCountry == c.slug,
                                accent = accent,
                                onClick = { tempCountry = c.slug }
                            )
                        }
                    }

                    if (filterState.loadingFilters) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(color = accent, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                            Text("Đang tải thêm danh mục từ trang web...", color = colors.textSecondary, fontSize = 11.5.sp)
                        }
                    }

                    filterState.tagGroups.forEach { group ->
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = group.title,
                                color = colors.textPrimary,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                                verticalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                group.tags.forEach { opt ->
                                    val lbl = if (opt.count > 0) "${opt.label} (${opt.count})" else opt.label
                                    val isSel = tempTagSlug == opt.slug
                                    MobileScChip(
                                        label = lbl,
                                        selected = isSel,
                                        accent = accent,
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

                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = {
                            tempPrimary = "girls"
                            tempTagSlug = ""
                            tempTagLabel = ""
                            tempCountry = "all"
                            tempOnlyHd = false
                            tempOnlyPublic = false
                            tempSort = VodStripchatSort.POPULAR
                        }
                    ) {
                        Text("Đặt lại", color = colors.textSecondary, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(Modifier.weight(1f))
                    OutlinedButton(onClick = onDismiss, shape = RoundedCornerShape(10.dp)) {
                        Text("Hủy", color = colors.textPrimary, fontSize = 12.5.sp)
                    }
                    Button(
                        onClick = {
                            onApply(tempPrimary, tempTagSlug, tempTagLabel, tempCountry, tempOnlyHd, tempOnlyPublic, tempSort)
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = accent),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Áp dụng", color = colors.onAccent, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
internal fun MobileVodStripchatFollowingPanel(
    followedModels: List<VodFollowedModel>,
    feedItems: List<VodItem>,
    accountUsername: String,
    webLoggedIn: Boolean,
    webSyncing: Boolean,
    webStatusNote: String?,
    feedLoading: Boolean,
    feedError: String?,
    isTablet: Boolean,
    accent: Color,
    onOpenWebLogin: () -> Unit,
    onResyncWeb: () -> Unit,
    onRefreshFeed: () -> Unit,
    onToggleFollowModel: (VodFollowedModel) -> Unit,
    onOpenLiveRoom: (VodItem) -> Unit
) {
    val colors = LocalQuanglnColors.current
    var liveFilter by remember { mutableStateOf("all") }
    val liveCount = remember(feedItems) { feedItems.count { it.categoryName == "Đang phát trực tiếp" } }
    val offlineCount = remember(feedItems) { feedItems.count { it.categoryName == "Ngoại tuyến" } }
    val visibleItems = remember(feedItems, liveFilter) {
        when (liveFilter) {
            "live" -> feedItems.filter { it.categoryName == "Đang phát trực tiếp" }
            "off" -> feedItems.filter { it.categoryName == "Ngoại tuyến" }
            else -> feedItems
        }
    }
    val cols = if (isTablet) 3 else 2

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            color = colors.surface900,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, if (webLoggedIn) Color(0xFF22C55E).copy(alpha = 0.55f) else colors.borderSubtle),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (webLoggedIn) Icons.Rounded.Sync else Icons.Rounded.AccountCircle,
                        contentDescription = null,
                        tint = if (webLoggedIn) Color(0xFF22C55E) else accent,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = if (webLoggedIn) {
                            "Đã kết nối tài khoản${if (accountUsername.isNotBlank()) " @$accountUsername" else ""}"
                        } else {
                            "Đồng bộ Model đã theo dõi từ tài khoản Web"
                        },
                        color = colors.textPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (!webStatusNote.isNullOrBlank()) {
                    Text(
                        text = webStatusNote,
                        color = colors.textSecondary,
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = onOpenWebLogin,
                        colors = ButtonDefaults.buttonColors(containerColor = accent),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = if (webLoggedIn) "Mở Web / Đổi TK" else "Đăng nhập Web",
                            color = colors.onAccent,
                            fontSize = 12.sp,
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

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            MobileScChip(
                label = "Tất cả (${feedItems.size})",
                selected = liveFilter == "all",
                accent = accent,
                onClick = { liveFilter = "all" }
            )
            MobileScChip(
                label = "🔴 Live ($liveCount)",
                selected = liveFilter == "live",
                accent = accent,
                onClick = { liveFilter = "live" }
            )
            MobileScChip(
                label = "Offline ($offlineCount)",
                selected = liveFilter == "off",
                accent = accent,
                onClick = { liveFilter = "off" }
            )
            Spacer(Modifier.weight(1f))
            Surface(
                onClick = onRefreshFeed,
                color = colors.surface800,
                shape = CircleShape,
                modifier = Modifier.size(30.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Làm mới", tint = colors.textPrimary, modifier = Modifier.size(16.dp))
                }
            }
        }

        when {
            feedLoading -> Box(
                modifier = Modifier.fillMaxWidth().height(180.dp),
                contentAlignment = Alignment.Center
            ) { CircularProgressIndicator(color = accent) }

            !feedError.isNullOrBlank() -> Surface(
                color = colors.surface900,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, colors.warning.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = feedError,
                    color = colors.warning,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(14.dp)
                )
            }

            visibleItems.isEmpty() -> Surface(
                color = colors.surface900,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, colors.borderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Rounded.Favorite, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(28.dp))
                    Text(
                        text = if (followedModels.isEmpty()) {
                            "Chưa có model theo dõi nào. Hãy đăng nhập Web rồi bấm \"✓ Đồng bộ\", hoặc bấm \"+ Theo dõi\" trong từng phòng Live."
                        } else {
                            "Không có model nào khớp bộ lọc trạng thái hiện tại."
                        },
                        color = colors.textSecondary,
                        fontSize = 12.sp,
                        lineHeight = 17.sp
                    )
                }
            }

            else -> visibleItems.chunked(cols).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    row.forEach { item ->
                        MobileScFollowedCard(
                            item = item,
                            accent = accent,
                            modifier = Modifier.weight(1f),
                            onOpen = { onOpenLiveRoom(item) },
                            onUnfollow = {
                                item.toFollowedModel()?.let(onToggleFollowModel)
                            }
                        )
                    }
                    repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun MobileScFollowedCard(
    item: VodItem,
    accent: Color,
    modifier: Modifier = Modifier,
    onOpen: () -> Unit,
    onUnfollow: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    val context = LocalContext.current
    val isLive = item.categoryName == "Đang phát trực tiếp"
    val imgReq = remember(item.posterUrl, item.referer, context) {
        if (item.posterUrl.isNotBlank()) {
            ImageRequest.Builder(context)
                .data(item.posterUrl)
                .apply { if (item.referer.isNotBlank()) addHeader("Referer", item.referer) }
                .crossfade(true)
                .build()
        } else null
    }

    Surface(
        onClick = onOpen,
        color = colors.surface900,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, if (isLive) Color(0xFFEF4444).copy(alpha = 0.5f) else colors.borderSubtle),
        modifier = modifier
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
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color(0xAA020617))
                            )
                        )
                )
                Surface(
                    color = if (isLive) Color(0xE6DC2626) else Color(0xCC334155),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.align(Alignment.TopStart).padding(6.dp)
                ) {
                    Text(
                        text = if (isLive) "LIVE" else if (item.title.startsWith("🔒")) "KHÓA" else "OFF",
                        color = Color.White,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                Surface(
                    onClick = onUnfollow,
                    color = Color(0x99020617),
                    shape = CircleShape,
                    modifier = Modifier.align(Alignment.TopEnd).padding(5.dp).size(24.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Favorite,
                            contentDescription = "Bỏ theo dõi",
                            tint = Color(0xFFFB7185),
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
                Text(
                    text = item.remarks.ifBlank { item.categoryName },
                    color = Color(0xFFE2E8F0),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.align(Alignment.BottomStart).padding(horizontal = 7.dp, vertical = 5.dp)
                )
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
