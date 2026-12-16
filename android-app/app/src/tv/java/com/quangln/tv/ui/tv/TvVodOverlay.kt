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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface as M3Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Surface as TvSurface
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
import kotlinx.coroutines.delay

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun TvVodOverlay(
    viewModel: QuanglnViewModel,
    vodViewModel: VodViewModel,
    focusRestoreTick: Int = 0,
    onPlayChannel: (Channel) -> Unit,
    onClose: () -> Unit,
    onRegisterBackInterceptor: ((() -> Boolean)?) -> Unit = {}
) {
    val colors = LocalQuanglnColors.current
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

    var showSearchKeyboard by remember { mutableStateOf(false) }
    var showSourceModal by remember { mutableStateOf(false) }
    var sourceKeyboardField by remember { mutableStateOf<String?>(null) }
    var lastEditedSourceField by remember { mutableStateOf<String?>(null) }
    var newSourceName by remember { mutableStateOf("") }
    var newSourceUrl by remember { mutableStateOf("") }
    var vodSecurityFlow by remember { mutableStateOf<String?>(null) }
    var activeEmbedRequest by remember { mutableStateOf<VodEmbedRequest?>(null) }

    val topFocus = remember { FocusRequester() }
    val detailFirstFocus = remember { FocusRequester() }
    val sourceFirstFocus = remember { FocusRequester() }
    val sourceNameFieldFocus = remember { FocusRequester() }
    val sourceUrlFieldFocus = remember { FocusRequester() }

    val vodAccent = Color(0xFF8B5CF6)

    LaunchedEffect(activeSource.id, activeSource.baseUrl, isKids, isVodLocked) {
        if (!isVodLocked) {
            vodViewModel.syncSource(activeSource, isKids)
        }
    }

    DisposableEffect(vodViewModel, onClose) {
        onRegisterBackInterceptor {
            when {
                activeEmbedRequest != null -> {
                    activeEmbedRequest = null
                    true
                }
                isVodLocked -> {
                    onClose()
                    true
                }
                vodSecurityFlow != null -> {
                    vodSecurityFlow = if (vodSecurityFlow == "menu") null else "menu"
                    true
                }
                sourceKeyboardField != null -> {
                    lastEditedSourceField = sourceKeyboardField
                    sourceKeyboardField = null
                    true
                }
                showSearchKeyboard -> {
                    showSearchKeyboard = false
                    true
                }
                showSourceModal -> {
                    showSourceModal = false
                    lastEditedSourceField = null
                    true
                }
                state.detail != null -> {
                    vodViewModel.closeDetail()
                    true
                }
                else -> {
                    onClose()
                    true
                }
            }
        }
        onDispose {
            onRegisterBackInterceptor(null)
        }
    }

    if (isVodLocked) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(colors.background950.copy(alpha = 0.97f), colors.background950.copy(alpha = 0.99f))
                    )
                )
        ) {
            TvPinModal(
                channelName = "Kho Phim VOD",
                titleOverride = "Mở khóa Kho Phim VOD",
                subtitleOverride = "Nhập mật khẩu riêng gồm 6 chữ số (mặc định: 000000)",
                pinLength = 6,
                accentOverride = vodAccent,
                autoSubmitOnFull = true,
                onSubmitPin = { entered -> viewModel.verifyAndUnlockVodPin(entered) },
                onDismiss = onClose
            )
        }
        return
    }

    LaunchedEffect(focusRestoreTick, state.detail, showSourceModal, showSearchKeyboard, vodSecurityFlow, sourceKeyboardField) {
        delay(80)
        when {
            vodSecurityFlow != null || showSearchKeyboard || sourceKeyboardField != null -> Unit
            showSourceModal -> {
                val targetFocus = when (lastEditedSourceField) {
                    "name" -> sourceNameFieldFocus
                    "url" -> sourceUrlFieldFocus
                    else -> sourceFirstFocus
                }
                lastEditedSourceField = null
                runCatching { targetFocus.requestFocus() }
            }
            state.detail != null -> runCatching { detailFirstFocus.requestFocus() }
            else -> runCatching { topFocus.requestFocus() }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(colors.background950.copy(alpha = 0.97f), colors.background950.copy(alpha = 0.99f))
                )
            )
            .padding(horizontal = 32.dp, vertical = 20.dp)
            .onPreviewKeyEvent { ev ->
                if (ev.type == KeyEventType.KeyDown && (ev.key == Key.Back || ev.key == Key.Escape)) {
                    when {
                        vodSecurityFlow != null -> {
                            vodSecurityFlow = if (vodSecurityFlow == "menu") null else "menu"
                            true
                        }
                        sourceKeyboardField != null -> {
                            lastEditedSourceField = sourceKeyboardField
                            sourceKeyboardField = null
                            true
                        }
                        showSearchKeyboard -> { showSearchKeyboard = false; true }
                        showSourceModal -> {
                            showSourceModal = false
                            lastEditedSourceField = null
                            true
                        }
                        state.detail != null -> { vodViewModel.closeDetail(); true }
                        else -> { onClose(); true }
                    }
                } else {
                    false
                }
            }
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. HEADER BAR
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Movie, contentDescription = null, tint = vodAccent, modifier = Modifier.size(28.dp))
                    Column {
                        Text(
                            text = if (isKids) "KHO PHIM THIẾU NHI" else "KHO PHIM VOD",
                            color = colors.textPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        val kwSuffix = if (state.keyword.isNotBlank()) " • Tìm: \"${state.keyword}\"" else ""
                        Text(
                            text = "${state.activeSourceLabel} • ${state.total} phim$kwSuffix",
                            color = colors.textSecondary,
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    TvFocusButton(
                        label = if (state.keyword.isBlank()) "Tìm kiếm" else "Tìm: ${state.keyword.take(10)}",
                        modifier = Modifier.focusRequester(topFocus),
                        onClick = { showSearchKeyboard = true }
                    )
                    if (state.keyword.isNotBlank()) {
                        TvFocusButton(
                            label = "Xóa tìm",
                            onClick = { vodViewModel.clearSearch() }
                        )
                    }
                    if (!isKids && allSources.size > 1) {
                        val curIdx = allSources.indexOfFirst { it.id == activeSource.id }.coerceAtLeast(0)
                        val nextSrc = allSources[(curIdx + 1) % allSources.size]
                        TvFocusButton(
                            label = "Đổi nhanh API → ${nextSrc.name.take(12)}",
                            onClick = { viewModel.selectVodSource(nextSrc.id) }
                        )
                    }
                    if (!isKids) {
                        TvFocusButton(
                            label = "Quản lý API",
                            onClick = { showSourceModal = true }
                        )
                    }
                    TvFocusButton(
                        label = "Khóa / MK",
                        onClick = { vodSecurityFlow = "menu" }
                    )
                    TvFocusButton(
                        label = if (state.loading) "Đang tải..." else "Làm mới",
                        onClick = { vodViewModel.refresh() }
                    )
                    TvFocusButton(
                        label = "Đóng",
                        onClick = onClose
                    )
                }
            }

            // 2. SPLIT CONTENT: LEFT CATEGORIES + RIGHT POSTER GRID
            Row(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                M3Surface(
                    color = colors.surface900,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, colors.borderSubtle),
                    modifier = Modifier.width(204.dp).fillMaxHeight()
                ) {
                    LazyColumn(
                        contentPadding = PaddingValues(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(state.categories, key = { it.id }) { cat ->
                            TvFocusButton(
                                label = cat.name,
                                selected = cat.id == state.selectedCategoryId,
                                modifier = Modifier.fillMaxWidth(),
                                onClick = { vodViewModel.selectCategory(cat.id) }
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    when {
                        state.loading && state.items.isEmpty() -> {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    CircularProgressIndicator(color = vodAccent)
                                    Text("Đang tải kho phim...", color = colors.textSecondary, fontSize = 13.sp)
                                }
                            }
                        }
                        state.error != null && state.items.isEmpty() -> {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text(state.error.orEmpty(), color = colors.warning, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        TvFocusButton(label = "Thử tải lại", onClick = { vodViewModel.refresh() })
                                        if (!isKids) {
                                            TvFocusButton(label = "Quản lý API", onClick = { showSourceModal = true })
                                        }
                                    }
                                }
                            }
                        }
                        state.items.isEmpty() -> {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text("Không tìm thấy phim nào", color = colors.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                    TvFocusButton(label = "Tải lại", onClick = { vodViewModel.refresh() })
                                }
                            }
                        }
                        else -> {
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(5),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                itemsIndexed(state.items, key = { idx, item -> "${idx}_${item.id}" }) { _, item ->
                                    TvVodPosterCard(
                                        item = item,
                                        accent = vodAccent,
                                        onClick = { vodViewModel.openDetail(item) }
                                    )
                                }
                                if (state.canLoadMore) {
                                    item(span = { GridItemSpan(maxLineSpan) }) {
                                        Box(
                                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            TvFocusButton(
                                                label = if (state.loadingMore) "Đang tải thêm..." else "Tải thêm trang ${state.page + 1}",
                                                onClick = { vodViewModel.loadMore() }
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

        // DETAIL OVERLAY MODAL
        val picked = state.detail
        if (picked != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.72f)),
                contentAlignment = Alignment.Center
            ) {
                M3Surface(
                    color = colors.surface900,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(2.dp, vodAccent),
                    modifier = Modifier.widthIn(min = 480.dp, max = 660.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = picked.title,
                            color = colors.textPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (picked.displayMeta.isNotBlank()) {
                            Text(
                                text = picked.displayMeta,
                                color = vodAccent,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        if (picked.description.isNotBlank()) {
                            Text(
                                text = picked.description,
                                color = colors.textSecondary,
                                fontSize = 12.sp,
                                maxLines = 3,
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
                                    CircularProgressIndicator(color = vodAccent, modifier = Modifier.size(22.dp))
                                    Text("Đang lấy luồng phát...", color = colors.textPrimary, fontSize = 13.sp)
                                }
                            }
                            state.detailError != null -> {
                                Text(state.detailError.orEmpty(), color = colors.warning, fontSize = 13.sp)
                            }
                            picked.episodes.isEmpty() -> {
                                Text("Không tìm thấy tệp/luồng phát hợp lệ", color = colors.warning, fontSize = 13.sp)
                            }
                            else -> {
                                LazyColumn(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height((picked.episodes.size.coerceAtMost(5) * 46).dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(picked.episodes.indices.toList(), key = { idx -> "${idx}_${picked.episodes[idx].url}" }) { idx ->
                                        val ep = picked.episodes[idx]
                                        TvFocusButton(
                                            label = "▶ ${ep.label}",
                                            selected = idx == 0,
                                            modifier = if (idx == 0) Modifier.fillMaxWidth().focusRequester(detailFirstFocus) else Modifier.fillMaxWidth(),
                                            onClick = {
                                                vodViewModel.closeDetail()
                                                if (ep.isEmbed) {
                                                    viewModel.coordinator.controllers.forEach { it.setPaused(true) }
                                                    activeEmbedRequest = VodEmbedRequest(picked, ep)
                                                } else {
                                                    onPlayChannel(picked.toPlaybackChannel(ep))
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        TvFocusButton(
                            label = "Đóng (BACK)",
                            modifier = if (state.detailLoading || picked.episodes.isEmpty()) {
                                Modifier.fillMaxWidth().focusRequester(detailFirstFocus)
                            } else {
                                Modifier.fillMaxWidth()
                            },
                            onClick = { vodViewModel.closeDetail() }
                        )
                    }
                }
            }
        }

        // MULTI-API SOURCE MANAGER MODAL
        if (showSourceModal) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.72f)),
                contentAlignment = Alignment.Center
            ) {
                M3Surface(
                    color = colors.surface900,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(2.dp, vodAccent),
                    modifier = Modifier.widthIn(min = 520.dp, max = 680.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "CHUYỂN ĐỔI & QUẢN LÝ NGUỒN API PHIM",
                            color = colors.textPrimary,
                            fontSize = 16.5.sp,
                            fontWeight = FontWeight.ExtraBold
                        )

                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height((allSources.size.coerceAtMost(4) * 52).dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(allSources.indices.toList(), key = { idx -> allSources[idx].id }) { idx ->
                                val src = allSources[idx]
                                val selected = src.id == activeSource.id
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TvFocusButton(
                                        label = "${if (selected) "✓ " else ""}${src.name}",
                                        selected = selected,
                                        modifier = if (idx == 0) {
                                            Modifier.weight(1f).focusRequester(sourceFirstFocus)
                                        } else {
                                            Modifier.weight(1f)
                                        },
                                        onClick = {
                                            viewModel.selectVodSource(src.id)
                                            showSourceModal = false
                                        }
                                    )
                                    if (!src.isBuiltIn) {
                                        TvFocusButton(
                                            label = "Xóa",
                                            onClick = { viewModel.removeVodSource(src.id) }
                                        )
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = colors.borderSubtle)
                        Text(
                            text = "+ Thêm nguồn API mới (MacCMS / KKPhim / Nguồn C) — Nhấn OK vào ô để mở bàn phím",
                            color = vodAccent,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            TvVodFieldTrigger(
                                label = "Tên nguồn",
                                value = newSourceName,
                                placeholder = "Nhấn OK để nhập tên...",
                                accent = vodAccent,
                                modifier = Modifier
                                    .weight(0.38f)
                                    .focusRequester(sourceNameFieldFocus),
                                onClick = { sourceKeyboardField = "name" }
                            )
                            TvVodFieldTrigger(
                                label = "URL API (phim.nguonc.com/api, phimapi.com, .../provide/vod/)",
                                value = newSourceUrl,
                                placeholder = "Nhấn OK để nhập URL...",
                                accent = vodAccent,
                                modifier = Modifier
                                    .weight(0.62f)
                                    .focusRequester(sourceUrlFieldFocus),
                                onClick = { sourceKeyboardField = "url" }
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            TvFocusButton(
                                label = "Thêm & Dùng ngay",
                                selected = true,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    val added = viewModel.addVodSource(newSourceName, newSourceUrl)
                                    if (added != null) {
                                        newSourceName = ""
                                        newSourceUrl = ""
                                        lastEditedSourceField = null
                                        showSourceModal = false
                                    }
                                }
                            )
                            TvFocusButton(
                                label = "Đóng (BACK)",
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    lastEditedSourceField = null
                                    showSourceModal = false
                                }
                            )
                        }
                    }
                }
            }
        }

        // VIRTUAL KEYBOARD FOR SOURCE API FIELDS (D-PAD FRIENDLY)
        sourceKeyboardField?.let { field ->
            val isUrlField = field == "url"
            TvVirtualKeyboardModal(
                initialText = if (isUrlField) newSourceUrl else newSourceName,
                onConfirm = { entered ->
                    if (isUrlField) {
                        newSourceUrl = entered
                    } else {
                        newSourceName = entered
                    }
                    lastEditedSourceField = field
                    sourceKeyboardField = null
                },
                onDismiss = {
                    lastEditedSourceField = field
                    sourceKeyboardField = null
                },
                title = if (isUrlField) "Nhập URL API phim (MacCMS / REST)" else "Nhập tên nguồn API phim",
                placeholder = if (isUrlField) "https://phim.nguonc.com/api" else "Ví dụ: Nguồn C, KKPhim...",
                maxLength = if (isUrlField) 180 else 32,
                urlMode = isUrlField
            )
        }

        // VIRTUAL KEYBOARD FOR REMOTE SEARCH
        if (showSearchKeyboard) {
            TvVirtualKeyboardModal(
                initialText = state.keyword,
                onConfirm = { query ->
                    showSearchKeyboard = false
                    vodViewModel.submitSearch(query)
                },
                onDismiss = { showSearchKeyboard = false },
                title = "Bàn phím ảo — Tìm kiếm phim VOD",
                placeholder = "Nhập tên phim cần tìm...",
                maxLength = 40
            )
        }

        // 6-DIGIT VOD LOCK & PASSWORD MODAL
        vodSecurityFlow?.let { flow ->
            TvVodPinFlowModal(
                flowState = flow,
                vodLockEnabled = settings.vodLockEnabled,
                viewModel = viewModel,
                onFlowChange = { vodSecurityFlow = it },
                onDismiss = { vodSecurityFlow = null },
                showLockNowAction = true,
                onLockNow = { viewModel.lockVodNow() }
            )
        }

        // FULLSCREEN WEBVIEW EMBED PLAYER (NGUONC / LINK_EMBED FALLBACK)
        activeEmbedRequest?.let { req ->
            VodEmbedPlayerOverlay(
                request = req,
                isTv = true,
                onSwitchToExoPlayer = { ch ->
                    activeEmbedRequest = null
                    onPlayChannel(ch)
                },
                onClose = { activeEmbedRequest = null }
            )
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun TvVodFieldTrigger(
    label: String,
    value: String,
    placeholder: String,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    TvSurface(
        onClick = onClick,
        modifier = modifier,
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.02f),
        glow = rememberBrandFocusGlow(accent),
        border = ClickableSurfaceDefaults.border(
            border = Border(BorderStroke(1.dp, colors.borderSubtle), shape = RoundedCornerShape(10.dp)),
            focusedBorder = Border(BorderStroke(3.dp, accent), shape = RoundedCornerShape(10.dp))
        ),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = colors.background950,
            focusedContainerColor = colors.surface800
        ),
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(10.dp))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                color = accent,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value.ifBlank { placeholder },
                color = if (value.isBlank()) colors.textSecondary else colors.textPrimary,
                fontSize = 13.sp,
                fontWeight = if (value.isBlank()) FontWeight.Normal else FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun TvVodPosterCard(
    item: VodItem,
    accent: Color,
    onClick: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    val context = LocalContext.current
    TvSurface(
        onClick = onClick,
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.05f),
        glow = rememberBrandFocusGlow(accent),
        border = ClickableSurfaceDefaults.border(
            border = Border(BorderStroke(1.dp, colors.borderSubtle), shape = RoundedCornerShape(13.dp)),
            focusedBorder = Border(BorderStroke(3.dp, accent), shape = RoundedCornerShape(13.dp))
        ),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = colors.surface900,
            focusedContainerColor = colors.surface800
        ),
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(13.dp))
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.72f)
                    .clip(RoundedCornerShape(topStart = 13.dp, topEnd = 13.dp))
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
                        Icon(Icons.Rounded.Movie, contentDescription = null, tint = accent, modifier = Modifier.size(34.dp))
                    }
                }
                val badge = item.year.ifBlank { item.remarks }
                if (badge.isNotBlank()) {
                    M3Surface(
                        color = accent.copy(alpha = 0.9f),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.align(Alignment.TopEnd).padding(6.dp)
                    ) {
                        Text(
                            text = badge.take(10),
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
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 15.sp,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp)
            )
        }
    }
}
