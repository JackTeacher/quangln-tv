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
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Tune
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.quangln.tv.core.vod.PimpBunnyFilterState
import com.quangln.tv.core.vod.VodCategory
import com.quangln.tv.core.vod.VodFollowedModel
import com.quangln.tv.core.vod.VodItem
import com.quangln.tv.core.vod.VodPimpBunnyDuration
import com.quangln.tv.core.vod.VodPimpBunnyModelType
import com.quangln.tv.core.vod.VodPimpBunnySort
import com.quangln.tv.ui.theme.LocalQuanglnColors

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
                filterState.selectedTagSlug.isNotBlank()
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
                    Icon(Icons.Rounded.Tune, contentDescription = null, tint = if (count > 0) accent else colors.textSecondary, modifier = Modifier.size(14.dp))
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
private fun MobilePbChip(label: String, selected: Boolean, accent: Color, onClick: () -> Unit) {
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MobileVodPimpBunnyFilterModal(
    categories: List<VodCategory>,
    selectedCategoryId: String,
    filterState: PimpBunnyFilterState,
    accent: Color,
    onSelectModelType: (VodPimpBunnyModelType) -> Unit,
    onSearchModelQueryChange: (String) -> Unit,
    onApply: (
        categoryId: String,
        sort: VodPimpBunnySort,
        duration: VodPimpBunnyDuration,
        modelPath: String,
        modelName: String,
        tagSlug: String,
        tagLabel: String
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

    LaunchedEffect(Unit) {
        if (filterState.models.isEmpty() && !filterState.modelsLoading) {
            onSelectModelType(filterState.modelType)
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            color = colors.surface900,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, colors.borderSubtle),
            modifier = Modifier.fillMaxWidth(0.94f).heightIn(max = 690.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Bộ lọc đầy đủ", color = colors.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
                        Text("Danh mục, Sắp xếp, Thời lượng, Model & Tag trực tiếp từ web", color = colors.textSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Surface(onClick = onDismiss, color = colors.surface800, shape = CircleShape, modifier = Modifier.size(32.dp)) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Close, contentDescription = "Đóng", tint = colors.textPrimary, modifier = Modifier.size(16.dp))
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Column(
                    modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Sắp xếp", color = colors.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        VodPimpBunnySort.entries.forEach { s ->
                            MobilePbChip(s.label, tempSort == s, accent) { tempSort = s }
                        }
                    }
                    Text("Thời lượng video", color = colors.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        VodPimpBunnyDuration.entries.forEach { d ->
                            MobilePbChip(d.label, tempDur == d, accent) { tempDur = d }
                        }
                    }
                    Text("Chuyên mục (${(categories.size - 1).coerceAtLeast(0)})", color = colors.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        categories.forEach { c ->
                            MobilePbChip(c.name, tempCat == c.id, accent) {
                                tempCat = c.id
                                tempTagSlug = ""
                                tempTagLabel = ""
                                tempModelPath = ""
                                tempModelName = ""
                            }
                        }
                    }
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
                        modifier = Modifier.fillMaxWidth().height(52.dp)
                    )
                    val shownModels = if (filterState.modelSearchQuery.trim().length >= 2) {
                        filterState.modelSearchResults
                    } else {
                        filterState.models
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        item(key = "pb_m_all") {
                            MobilePbChip("Tất cả", tempModelPath.isBlank(), accent) {
                                tempModelPath = ""
                                tempModelName = ""
                            }
                        }
                        items(shownModels.take(40), key = { "pb_m_${it.key}" }) { m ->
                            val path = m.category.ifBlank { "/models/${m.slug}/" }
                            MobilePbChip(m.displayName, tempModelPath == path, accent) {
                                tempModelPath = path
                                tempModelName = m.displayName
                                tempTagSlug = ""
                                tempTagLabel = ""
                            }
                        }
                    }
                    if (filterState.popularTags.isNotEmpty()) {
                        Text("Tag phổ biến", color = colors.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            filterState.popularTags.take(40).forEach { t ->
                                val isSel = tempTagSlug == t.slug
                                MobilePbChip(t.name, isSel, accent) {
                                    if (isSel) {
                                        tempTagSlug = ""
                                        tempTagLabel = ""
                                    } else {
                                        tempTagSlug = t.slug
                                        tempTagLabel = t.name
                                        tempModelPath = ""
                                        tempModelName = ""
                                    }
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
                    TextButton(onClick = {
                        tempCat = "all"
                        tempSort = VodPimpBunnySort.LATEST
                        tempDur = VodPimpBunnyDuration.ANY
                        tempModelPath = ""
                        tempModelName = ""
                        tempTagSlug = ""
                        tempTagLabel = ""
                    }) {
                        Text("Đặt lại", color = colors.textSecondary, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(Modifier.weight(1f))
                    OutlinedButton(onClick = onDismiss, shape = RoundedCornerShape(10.dp)) {
                        Text("Hủy", color = colors.textPrimary, fontSize = 12.5.sp)
                    }
                    Button(
                        onClick = {
                            onApply(tempCat, tempSort, tempDur, tempModelPath, tempModelName, tempTagSlug, tempTagLabel)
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

        // Subscribed models horizontal strip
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

        // Account tabs: Subscriptions + Playlists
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
