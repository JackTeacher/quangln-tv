package com.quangln.tv.ui.mobile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.quangln.tv.core.data.Channel
import com.quangln.tv.core.data.ProfileMode
import com.quangln.tv.core.vod.BUILTIN_ARCHIVE_SOURCE
import com.quangln.tv.core.vod.VodEmbedRequest
import com.quangln.tv.core.vod.VodItem
import com.quangln.tv.core.vod.VodViewModel
import com.quangln.tv.ui.shared.QuanglnViewModel
import com.quangln.tv.ui.shared.VodEmbedPlayerOverlay
import com.quangln.tv.ui.theme.LocalQuanglnColors

@Composable
fun MobileVodScreen(
    viewModel: QuanglnViewModel,
    vodViewModel: VodViewModel,
    onPlayChannel: (Channel) -> Unit,
    onBack: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    val configuration = LocalConfiguration.current
    val gridCols = if (configuration.screenWidthDp >= 640) 5 else 3

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val vodUnlocked by viewModel.vodUnlockedSession.collectAsStateWithLifecycle()
    val isVodLocked = settings.vodLockEnabled && !vodUnlocked
    val activeProfile by viewModel.activeProfile.collectAsStateWithLifecycle()
    val isKids = activeProfile.resolvedMode == ProfileMode.KIDS
    val state by vodViewModel.state.collectAsStateWithLifecycle()

    val allSources = remember(settings.vodSources) { viewModel.getAllVodSources(settings) }
    val activeSource = remember(allSources, settings.activeVodSourceId, isKids) {
        if (isKids) {
            BUILTIN_ARCHIVE_SOURCE
        } else {
            allSources.firstOrNull { it.id == settings.activeVodSourceId } ?: BUILTIN_ARCHIVE_SOURCE
        }
    }

    var searchInput by remember(state.keyword) { mutableStateOf(state.keyword) }
    var showSourceDialog by remember { mutableStateOf(false) }
    var showSecurityDialog by remember { mutableStateOf(false) }
    var activeEmbedRequest by remember { mutableStateOf<VodEmbedRequest?>(null) }

    LaunchedEffect(activeSource.id, activeSource.baseUrl, isKids, isVodLocked) {
        if (!isVodLocked) {
            vodViewModel.syncSource(activeSource, isKids)
        }
    }

    val vodAccent = Color(0xFF8B5CF6)

    if (isVodLocked) {
        MobileVodLockGate(
            accent = vodAccent,
            onUnlock = { viewModel.verifyAndUnlockVodPin(it) },
            onBack = onBack
        )
        return
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background950)
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .widthIn(max = 920.dp)
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            // 1. HEADER
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Quay lại",
                            tint = colors.textPrimary
                        )
                    }
                    Icon(
                        Icons.Rounded.Movie,
                        contentDescription = null,
                        tint = vodAccent,
                        modifier = Modifier.size(22.dp)
                    )
                    Column {
                        Text(
                            text = if (isKids) "Kho Phim Thiếu nhi" else "Kho Phim VOD",
                            color = colors.textPrimary,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 17.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${state.activeSourceLabel} • ${state.total} phim",
                            color = colors.textSecondary,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (!isKids) {
                        Surface(
                            onClick = { showSourceDialog = true },
                            color = vodAccent.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(9.dp),
                            border = BorderStroke(1.dp, vodAccent.copy(alpha = 0.45f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Rounded.Tune, contentDescription = null, tint = vodAccent, modifier = Modifier.size(15.dp))
                                Text("Quản lý API", color = vodAccent, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    IconButton(onClick = { showSecurityDialog = true }) {
                        Icon(
                            Icons.Rounded.Lock,
                            contentDescription = "Khóa & Mật khẩu VOD",
                            tint = if (settings.vodLockEnabled) vodAccent else colors.textSecondary
                        )
                    }
                    IconButton(onClick = { vodViewModel.refresh() }) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Làm mới", tint = colors.textPrimary)
                    }
                }
            }

            // 1b. 1-TAP MULTI-API SWITCHER BAR
            if (!isKids) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(vertical = 1.dp)
                ) {
                    items(allSources, key = { it.id }) { src ->
                        val selected = src.id == activeSource.id
                        Surface(
                            onClick = { viewModel.selectVodSource(src.id) },
                            color = if (selected) vodAccent.copy(alpha = 0.22f) else colors.surface900,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, if (selected) vodAccent else colors.borderSubtle)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = if (selected) Icons.Rounded.Check else Icons.Rounded.Public,
                                    contentDescription = null,
                                    tint = if (selected) vodAccent else colors.textSecondary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = src.name,
                                    color = if (selected) colors.textPrimary else colors.textSecondary,
                                    fontSize = 11.5.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                    item {
                        Surface(
                            onClick = { showSourceDialog = true },
                            color = colors.surface800,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, vodAccent.copy(alpha = 0.45f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, tint = vodAccent, modifier = Modifier.size(14.dp))
                                Text("Thêm API", color = vodAccent, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // 2. SEARCH BAR
            OutlinedTextField(
                value = searchInput,
                onValueChange = { searchInput = it },
                placeholder = { Text("Tìm tên phim (VD: Chaplin, Sherlock, NASA...)", fontSize = 13.sp) },
                singleLine = true,
                leadingIcon = {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = colors.textSecondary)
                },
                trailingIcon = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (searchInput.isNotEmpty() || state.keyword.isNotEmpty()) {
                            IconButton(onClick = {
                                searchInput = ""
                                vodViewModel.clearSearch()
                            }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Xóa", tint = colors.textSecondary)
                            }
                        }
                        TextButton(onClick = { vodViewModel.submitSearch(searchInput) }) {
                            Text("Tìm", color = vodAccent, fontWeight = FontWeight.Bold)
                        }
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { vodViewModel.submitSearch(searchInput) }),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = vodAccent,
                    unfocusedBorderColor = colors.borderSubtle,
                    focusedTextColor = colors.textPrimary,
                    unfocusedTextColor = colors.textPrimary
                ),
                modifier = Modifier.fillMaxWidth()
            )

            // 3. CATEGORIES STRIP
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                items(state.categories, key = { it.id }) { cat ->
                    val selected = cat.id == state.selectedCategoryId
                    Surface(
                        onClick = { vodViewModel.selectCategory(cat.id) },
                        color = if (selected) vodAccent else colors.surface900,
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, if (selected) vodAccent else colors.borderSubtle)
                    ) {
                        Text(
                            text = cat.name,
                            color = if (selected) Color.White else colors.textPrimary,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            // 4. GRID BODY
            when {
                state.loading && state.items.isEmpty() -> {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            CircularProgressIndicator(color = vodAccent)
                            Text("Đang tải kho phim...", color = colors.textSecondary, fontSize = 13.sp)
                        }
                    }
                }
                state.error != null && state.items.isEmpty() -> {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(state.error.orEmpty(), color = colors.warning, fontSize = 13.sp, textAlign = TextAlign.Center)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { vodViewModel.refresh() }) {
                                    Text("Thử lại", color = vodAccent)
                                }
                                if (!isKids) {
                                    OutlinedButton(onClick = { showSourceDialog = true }) {
                                        Text("Đổi API phim", color = colors.textPrimary)
                                    }
                                }
                            }
                        }
                    }
                }
                state.items.isEmpty() -> {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Movie, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(36.dp))
                            Text("Không tìm thấy phim phù hợp", color = colors.textPrimary, fontWeight = FontWeight.Bold)
                            OutlinedButton(onClick = { vodViewModel.refresh() }) {
                                Text("Tải lại", color = vodAccent)
                            }
                        }
                    }
                }
                else -> {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(gridCols),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(9.dp),
                        contentPadding = PaddingValues(bottom = 18.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        itemsIndexed(state.items, key = { idx, item -> "${idx}_${item.id}" }) { idx, item ->
                            if (idx >= state.items.size - 4 && state.canLoadMore) {
                                LaunchedEffect(state.items.size) {
                                    vodViewModel.loadMore()
                                }
                            }
                            MobileVodPosterCard(
                                item = item,
                                accent = vodAccent,
                                onClick = { vodViewModel.openDetail(item) }
                            )
                        }
                    }
                    if (state.loadingMore) {
                        Box(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = vodAccent, modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                        }
                    }
                }
            }
        }
    }

    // DETAIL DIALOG
    val picked = state.detail
    if (picked != null) {
        AlertDialog(
            onDismissRequest = { vodViewModel.closeDetail() },
            containerColor = colors.surface900,
            titleContentColor = colors.textPrimary,
            textContentColor = colors.textSecondary,
            title = {
                Text(
                    text = picked.title,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 16.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (picked.displayMeta.isNotBlank()) {
                        Text(picked.displayMeta, color = vodAccent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                    if (picked.description.isNotBlank()) {
                        Text(
                            text = picked.description,
                            color = colors.textSecondary,
                            fontSize = 12.sp,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    when {
                        state.detailLoading -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(vertical = 8.dp)
                            ) {
                                CircularProgressIndicator(color = vodAccent, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                Text("Đang lấy liên kết phát...", color = colors.textPrimary, fontSize = 12.5.sp)
                            }
                        }
                        state.detailError != null -> {
                            Text(state.detailError.orEmpty(), color = colors.warning, fontSize = 12.5.sp)
                        }
                        picked.episodes.isEmpty() -> {
                            Text("Chưa có tập phát nào khả dụng", color = colors.warning, fontSize = 12.5.sp)
                        }
                        else -> {
                            Text(
                                text = "Chọn tập / luồng phát (${picked.episodes.size}):",
                                color = colors.textPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.5.sp
                            )
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height((picked.episodes.size.coerceAtMost(5) * 44).dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                items(picked.episodes, key = { it.url }) { ep ->
                                    Button(
                                        onClick = {
                                            vodViewModel.closeDetail()
                                            if (ep.isEmbed) {
                                                viewModel.coordinator.controllers.forEach { it.setPaused(true) }
                                                activeEmbedRequest = VodEmbedRequest(picked, ep)
                                            } else {
                                                onPlayChannel(picked.toPlaybackChannel(ep))
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = vodAccent, contentColor = Color.White),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        modifier = Modifier.fillMaxWidth().height(38.dp)
                                    ) {
                                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(ep.label, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 12.5.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { vodViewModel.closeDetail() }) {
                    Text("Đóng", color = colors.textSecondary)
                }
            }
        )
    }

    // MULTI-API SOURCE MANAGER DIALOG
    if (showSourceDialog) {
        var newName by remember { mutableStateOf("") }
        var newUrl by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showSourceDialog = false },
            containerColor = colors.surface900,
            titleContentColor = colors.textPrimary,
            textContentColor = colors.textSecondary,
            title = { Text("Quản lý & chuyển nguồn API phim", fontWeight = FontWeight.Bold, fontSize = 16.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height((allSources.size.coerceAtMost(4) * 56).dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(allSources, key = { it.id }) { src ->
                            val isSelected = src.id == activeSource.id
                            Surface(
                                onClick = {
                                    viewModel.selectVodSource(src.id)
                                    showSourceDialog = false
                                },
                                color = if (isSelected) vodAccent.copy(alpha = 0.18f) else colors.surface800,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, if (isSelected) vodAccent else colors.borderSubtle),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isSelected) Icons.Rounded.Check else Icons.Rounded.Public,
                                        contentDescription = null,
                                        tint = if (isSelected) vodAccent else colors.textSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = src.name,
                                            color = colors.textPrimary,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = src.baseUrl,
                                            color = colors.textSecondary,
                                            fontSize = 10.5.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (!src.isBuiltIn) {
                                        IconButton(
                                            onClick = { viewModel.removeVodSource(src.id) },
                                            modifier = Modifier.size(30.dp)
                                        ) {
                                            Icon(Icons.Rounded.Delete, contentDescription = "Xóa nguồn", tint = colors.danger, modifier = Modifier.size(17.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = colors.borderSubtle)
                    Text("Thêm nguồn API phim mới (MacCMS / KKPhim / Nguồn C)", color = colors.textPrimary, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)

                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        label = { Text("Tên hiển thị (VD: Phim Bộ, Nguồn 2)") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = vodAccent,
                            unfocusedBorderColor = colors.borderSubtle,
                            focusedTextColor = colors.textPrimary,
                            unfocusedTextColor = colors.textPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newUrl,
                        onValueChange = { newUrl = it },
                        label = { Text("URL API (phim.nguonc.com/api, phimapi.com, .../provide/vod/)") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = vodAccent,
                            unfocusedBorderColor = colors.borderSubtle,
                            focusedTextColor = colors.textPrimary,
                            unfocusedTextColor = colors.textPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val added = viewModel.addVodSource(newName, newUrl)
                        if (added != null) {
                            newName = ""
                            newUrl = ""
                            showSourceDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = vodAccent, contentColor = Color.White)
                ) {
                    Text("Thêm & Dùng ngay", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSourceDialog = false }) {
                    Text("Đóng", color = colors.textSecondary)
                }
            }
        )
    }

    if (showSecurityDialog) {
        MobileVodSecurityDialog(
            viewModel = viewModel,
            vodLockEnabled = settings.vodLockEnabled,
            accent = vodAccent,
            onDismiss = { showSecurityDialog = false }
        )
    }

    activeEmbedRequest?.let { req ->
        VodEmbedPlayerOverlay(
            request = req,
            isTv = false,
            onSwitchToExoPlayer = { ch ->
                activeEmbedRequest = null
                onPlayChannel(ch)
            },
            onClose = { activeEmbedRequest = null }
        )
    }
}

@Composable
private fun MobileVodLockGate(
    accent: Color,
    onUnlock: (String) -> Boolean,
    onBack: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    var pin by remember { mutableStateOf("") }
    var isError by remember { mutableStateOf(false) }

    fun appendDigit(d: String) {
        if (pin.length >= 6) return
        isError = false
        val next = pin + d
        pin = next
        if (next.length == 6) {
            if (!onUnlock(next)) {
                isError = true
                pin = ""
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background950)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 18.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().align(Alignment.TopStart),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Quay lại", tint = colors.textPrimary)
            }
            Text("Quay lại Trang chủ", color = colors.textSecondary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        }

        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .widthIn(max = 360.dp)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                color = accent.copy(alpha = 0.16f),
                shape = CircleShape,
                border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                modifier = Modifier.size(60.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = accent, modifier = Modifier.size(28.dp))
                }
            }
            Text(
                text = "Kho Phim VOD được bảo vệ",
                color = colors.textPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Nhập mật khẩu riêng 6 chữ số để mở khóa\n(Mặc định ban đầu: 000000)",
                color = colors.textSecondary,
                fontSize = 12.5.sp,
                textAlign = TextAlign.Center
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(6) { idx ->
                    val filled = idx < pin.length
                    val current = idx == pin.length
                    Surface(
                        color = colors.surface900,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(
                            width = if (current || filled) 2.dp else 1.dp,
                            color = when {
                                isError -> colors.danger
                                current -> accent
                                filled -> accent.copy(alpha = 0.7f)
                                else -> colors.borderSubtle
                            }
                        ),
                        modifier = Modifier.size(width = 42.dp, height = 48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = if (filled) "•" else "",
                                color = if (isError) colors.danger else accent,
                                fontSize = 24.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }
            }

            if (isError) {
                Text(
                    text = "Mật khẩu 6 số không đúng, vui lòng thử lại",
                    color = colors.danger,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            val rows = listOf(
                listOf("1", "2", "3"),
                listOf("4", "5", "6"),
                listOf("7", "8", "9"),
                listOf("Xóa", "0", "Mở")
            )
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rows.forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        row.forEach { key ->
                            val isAction = key == "Mở"
                            Surface(
                                onClick = {
                                    isError = false
                                    when (key) {
                                        "Xóa" -> pin = pin.dropLast(1)
                                        "Mở" -> {
                                            if (pin.length < 6 || !onUnlock(pin)) {
                                                isError = true
                                                pin = ""
                                            }
                                        }
                                        else -> appendDigit(key)
                                    }
                                },
                                color = if (isAction) accent else colors.surface900,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, if (isAction) accent else colors.borderSubtle),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = key,
                                        color = if (isAction) Color.White else colors.textPrimary,
                                        fontSize = if (key.length == 1) 18.sp else 13.5.sp,
                                        fontWeight = FontWeight.Bold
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

@Composable
private fun MobileVodSecurityDialog(
    viewModel: QuanglnViewModel,
    vodLockEnabled: Boolean,
    accent: Color,
    onDismiss: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface900,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Lock, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                Text("Bảo mật Kho Phim VOD", color = colors.textPrimary, fontWeight = FontWeight.ExtraBold)
            }
        },
        text = {
            VodPinManagementContent(
                viewModel = viewModel,
                vodLockEnabled = vodLockEnabled,
                accent = accent,
                showLockNowButton = true,
                onLockNow = {
                    viewModel.lockVodNow()
                    onDismiss()
                }
            )
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Đóng", color = accent, fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
fun VodPinManagementContent(
    viewModel: QuanglnViewModel,
    vodLockEnabled: Boolean,
    accent: Color,
    showLockNowButton: Boolean = false,
    onLockNow: () -> Unit = {}
) {
    val colors = LocalQuanglnColors.current
    var currentPin by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var showDisableVerifyDialog by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text("Yêu cầu mật khẩu 6 số khi vào Kho Phim", color = colors.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    text = if (vodLockEnabled) "Đang BẬT • Mặc định ban đầu: 000000" else "Đang TẮT • Ai cũng có thể mở Kho Phim",
                    color = colors.textSecondary,
                    fontSize = 11.sp
                )
            }
            Switch(
                checked = vodLockEnabled,
                onCheckedChange = { wantEnable ->
                    if (wantEnable) {
                        viewModel.setVodLockEnabled(true)
                    } else {
                        showDisableVerifyDialog = true
                    }
                },
                colors = SwitchDefaults.colors(checkedTrackColor = accent)
            )
        }

        if (showLockNowButton && vodLockEnabled) {
            OutlinedButton(
                onClick = onLockNow,
                border = BorderStroke(1.dp, accent),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.Lock, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Khóa Kho Phim ngay", color = accent, fontWeight = FontWeight.Bold)
            }
        }

        HorizontalDivider(color = colors.borderSubtle)
        Text("Đổi mật khẩu Kho Phim (6 chữ số)", color = colors.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)

        val tfColors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = accent,
            unfocusedBorderColor = colors.borderSubtle,
            focusedTextColor = colors.textPrimary,
            unfocusedTextColor = colors.textPrimary,
            focusedLabelColor = accent,
            unfocusedLabelColor = colors.textSecondary
        )
        OutlinedTextField(
            value = currentPin,
            onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) currentPin = it },
            label = { Text("Mật khẩu hiện tại (6 số)") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            colors = tfColors,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = newPin,
            onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) newPin = it },
            label = { Text("Mật khẩu mới (6 số)") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            colors = tfColors,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = confirmPin,
            onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) confirmPin = it },
            label = { Text("Nhập lại mật khẩu mới") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            colors = tfColors,
            modifier = Modifier.fillMaxWidth()
        )
        Button(
            onClick = {
                if (newPin != confirmPin) {
                    viewModel.showToast("Mật khẩu xác nhận không khớp")
                } else if (viewModel.updateVodPin(currentPin, newPin)) {
                    currentPin = ""
                    newPin = ""
                    confirmPin = ""
                }
            },
            enabled = currentPin.length == 6 && newPin.length == 6 && confirmPin.length == 6,
            colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.White),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Đổi mật khẩu 6 số", fontWeight = FontWeight.Bold)
        }
        Text(
            text = "Mật khẩu VOD độc lập với mã PIN Trẻ em 4 số.",
            color = colors.textSecondary,
            fontSize = 11.sp
        )
    }

    if (showDisableVerifyDialog) {
        DisableVodLockConfirmDialog(
            accent = accent,
            onConfirm = { entered ->
                val ok = viewModel.setVodLockEnabled(false, verifyPin = entered)
                if (ok) showDisableVerifyDialog = false
                ok
            },
            onDismiss = { showDisableVerifyDialog = false }
        )
    }
}

@Composable
private fun DisableVodLockConfirmDialog(
    accent: Color,
    onConfirm: (String) -> Boolean,
    onDismiss: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    var verifyPin by remember { mutableStateOf("") }
    var isErr by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface900,
        title = { Text("Xác nhận tắt khóa VOD", color = colors.textPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Nhập mật khẩu 6 chữ số hiện tại để tắt lớp khóa Kho Phim:",
                    color = colors.textSecondary,
                    fontSize = 12.5.sp
                )
                OutlinedTextField(
                    value = verifyPin,
                    onValueChange = {
                        if (it.length <= 6 && it.all(Char::isDigit)) {
                            verifyPin = it
                            isErr = false
                        }
                    },
                    label = { Text("Mật khẩu 6 số hiện tại") },
                    singleLine = true,
                    isError = isErr,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accent,
                        unfocusedBorderColor = colors.borderSubtle,
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                if (isErr) {
                    Text("Mật khẩu không đúng", color = colors.danger, fontSize = 11.5.sp)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (!onConfirm(verifyPin)) {
                        isErr = true
                        verifyPin = ""
                    }
                },
                enabled = verifyPin.length == 6,
                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.White)
            ) {
                Text("Xác nhận tắt")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Hủy", color = colors.textSecondary)
            }
        }
    )
}

@Composable
private fun MobileVodPosterCard(
    item: VodItem,
    accent: Color,
    onClick: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    val context = LocalContext.current
    Surface(
        onClick = onClick,
        color = colors.surface900,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, colors.borderSubtle)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.72f)
                    .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
                    .background(colors.surface800)
            ) {
                if (item.posterUrl.isNotBlank()) {
                    val req = remember(item.posterUrl, item.referer, context) {
                        ImageRequest.Builder(context)
                            .data(item.posterUrl)
                            .apply {
                                if (item.referer.isNotBlank()) addHeader("Referer", item.referer)
                            }
                            .crossfade(true)
                            .build()
                    }
                    AsyncImage(
                        model = req,
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Movie, contentDescription = null, tint = accent, modifier = Modifier.size(32.dp))
                    }
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(34.dp)
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))))
                )
                val badgeText = item.year.ifBlank { item.remarks }
                if (badgeText.isNotBlank()) {
                    Surface(
                        color = accent.copy(alpha = 0.9f),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.align(Alignment.TopEnd).padding(6.dp)
                    ) {
                        Text(
                            text = badgeText.take(10),
                            color = Color.White,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            Text(
                text = item.title,
                color = colors.textPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 15.sp,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp)
            )
        }
    }
}
