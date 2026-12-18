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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.focus.onFocusChanged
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
import com.quangln.tv.core.vod.VOD_PRESET_SOURCES
import com.quangln.tv.core.vod.VodEmbedRequest
import com.quangln.tv.core.vod.VodItem
import com.quangln.tv.core.vod.VodPresetSource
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
    activeVodEpisodeUrl: String? = null,
    onPlayVodSession: (TvVodPlaybackSession) -> Unit = {},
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
    val allowAdultVod = !isKids && settings.vodShowAdultContent
    val state by vodViewModel.state.collectAsStateWithLifecycle()
    val tvCompanionUrl by viewModel.tvCompanionUrl.collectAsStateWithLifecycle()

    val allSources = remember(settings.vodSources, allowAdultVod) {
        viewModel.getAllVodSources(settings, includeAdult = allowAdultVod)
    }
    val enabledSources = remember(allSources) { allSources.filter { it.enabled } }
    val activeSource = remember(allSources, settings.activeVodSourceId, isKids) {
        if (isKids) {
            null
        } else {
            allSources.firstOrNull { it.id == settings.activeVodSourceId && it.enabled }
                ?: allSources.firstOrNull { it.enabled }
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
    var focusedPosterItem by remember(state.items) { mutableStateOf(state.items.firstOrNull()) }

    val topFocus = remember { FocusRequester() }
    val detailFirstFocus = remember { FocusRequester() }
    val sourceFirstFocus = remember { FocusRequester() }
    val sourceNameFieldFocus = remember { FocusRequester() }
    val sourceUrlFieldFocus = remember { FocusRequester() }

    val vodAccent = colors.accent

    LaunchedEffect(showSourceModal) {
        if (showSourceModal && tvCompanionUrl == null) {
            viewModel.startTvCompanionServer()
        }
    }

    LaunchedEffect(activeSource?.id, activeSource?.baseUrl, isKids, allowAdultVod, isVodLocked, allSources, settings.vodAutoFailover, settings.vodMultiSourceSearch) {
        if (!isVodLocked) {
            vodViewModel.onAutoFailoverSourceSelected = { fb ->
                viewModel.selectVodSource(fb.id, silent = true)
            }
            vodViewModel.syncSource(
                activeSource = activeSource,
                allSources = allSources,
                kidsOnly = isKids,
                hideAdultContent = !allowAdultVod,
                autoFailover = settings.vodAutoFailover,
                multiSourceSearch = settings.vodMultiSourceSearch
            )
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
                    if (!isKids && enabledSources.size > 1 && activeSource != null) {
                        val curIdx = enabledSources.indexOfFirst { it.id == activeSource.id }.coerceAtLeast(0)
                        val nextSrc = enabledSources[(curIdx + 1) % enabledSources.size]
                        TvFocusButton(
                            label = "Đổi nhanh API → ${nextSrc.name.take(12)}",
                            onClick = { viewModel.selectVodSource(nextSrc.id) }
                        )
                    }
                    if (!isKids) {
                        TvFocusButton(
                            label = "Quản lý API",
                            onClick = {
                                showSourceModal = true
                                vodViewModel.checkAllSourcesHealth(allSources)
                            }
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
                        isKids || activeSource == null -> {
                            TvVodNoSourcePanel(
                                isKids = isKids,
                                hasDisabledSources = allSources.isNotEmpty(),
                                accent = vodAccent,
                                onAddPreset = { viewModel.addPresetVodSource(it) },
                                onOpenManager = { showSourceModal = true }
                            )
                        }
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
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                val heroItem = focusedPosterItem ?: state.items.firstOrNull()
                                if (heroItem != null && state.detail == null) {
                                    TvVodHeroSpotlight(
                                        item = heroItem,
                                        activeSourceLabel = state.activeSourceLabel,
                                        accent = vodAccent,
                                        onOpenDetail = { vodViewModel.openDetail(heroItem) }
                                    )
                                }
                                LazyVerticalGrid(
                                    columns = GridCells.Fixed(5),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    contentPadding = PaddingValues(start = 4.dp, end = 4.dp, top = 4.dp, bottom = 18.dp),
                                    modifier = Modifier.weight(1f).fillMaxWidth()
                                ) {
                                    itemsIndexed(state.items, key = { idx, item -> "${idx}_${item.id}" }) { _, item ->
                                        TvVodPosterCard(
                                            item = item,
                                            accent = vodAccent,
                                            onFocused = { focusedPosterItem = item },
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
        }

        // 10-FOOT FULLSCREEN DETAIL OVERLAY
        val picked = state.detail
        if (picked != null) {
            TvVodDetailOverlay(
                item = picked,
                detailLoading = state.detailLoading,
                detailError = state.detailError,
                activeSourceLabel = state.detailSourceName.ifBlank { state.activeSourceLabel },
                activeEpisodeUrl = activeVodEpisodeUrl ?: activeEmbedRequest?.episode?.url,
                relatedItems = state.items.filter { it.id != picked.id },
                detailAlternatives = state.detailAlternatives,
                searchingAlternatives = state.searchingAlternatives,
                accent = vodAccent,
                firstFocusRequester = detailFirstFocus,
                onPlayEpisode = { movie, serverName, serverEps, epIdx ->
                    val ep = serverEps.getOrNull(epIdx) ?: return@TvVodDetailOverlay
                    if (ep.isEmbed) {
                        viewModel.coordinator.controllers.forEach { it.setPaused(true) }
                        activeEmbedRequest = VodEmbedRequest(movie, ep)
                    } else {
                        vodViewModel.closeDetail()
                        onPlayVodSession(TvVodPlaybackSession(movie, serverName, serverEps, epIdx))
                    }
                },
                onSwitchAlternative = { alt -> vodViewModel.switchDetailToAlternative(alt) },
                onSelectRelated = { rel -> vodViewModel.openDetail(rel) },
                onReloadDetail = { vodViewModel.openDetail(picked) },
                onClose = { vodViewModel.closeDetail() }
            )
        }

        // MULTI-API SOURCE MANAGER OVERLAY (10-FOOT + QR LAN)
        if (showSourceModal) {
            TvVodSourceManagerOverlay(
                allSources = allSources,
                activeSourceId = activeSource?.id.orEmpty(),
                healthMap = state.healthMap,
                isCheckingHealth = state.isCheckingHealth,
                urlProbeResult = state.urlProbeResult,
                isProbingUrl = state.isProbingUrl,
                newSourceName = newSourceName,
                newSourceUrl = newSourceUrl,
                vodAutoFailover = settings.vodAutoFailover,
                vodMultiSourceSearch = settings.vodMultiSourceSearch,
                tvCompanionUrl = tvCompanionUrl,
                isKids = !allowAdultVod,
                savedVodRepos = settings.savedVodRepos,
                accent = vodAccent,
                sourceFirstFocus = sourceFirstFocus,
                sourceNameFieldFocus = sourceNameFieldFocus,
                sourceUrlFieldFocus = sourceUrlFieldFocus,
                detectProtocol = { vodViewModel.detectProtocolLabel(it) },
                onSelectSource = { id ->
                    viewModel.selectVodSource(id)
                    showSourceModal = false
                },
                onCheckAllHealth = { vodViewModel.checkAllSourcesHealth(allSources) },
                onCheckSingleHealth = { vodViewModel.checkSingleSourceHealth(it) },
                onMoveSource = { id, dir -> viewModel.moveVodSource(id, dir) },
                onCycleGroup = { id -> viewModel.cycleVodSourceGroup(id, !allowAdultVod) },
                onToggleEnabled = { viewModel.toggleVodSourceEnabled(it) },
                onRemoveSource = { viewModel.removeVodSource(it) },
                onAddPreset = { viewModel.addPresetVodSource(it) },
                onImportSampleRepo = { viewModel.importVodRepoFromUrl(com.quangln.tv.core.vod.DEFAULT_SAMPLE_VOD_REPO_URL) },
                onRefreshRepo = { viewModel.refreshSavedVodRepo(it) },
                onRemoveRepo = { viewModel.removeSavedVodRepo(it) },
                onToggleAutoFailover = { viewModel.setVodAutoFailover(it) },
                onToggleMultiSearch = { viewModel.setVodMultiSourceSearch(it) },
                onOpenKeyboard = { fld -> sourceKeyboardField = fld },
                onAddSource = {
                    val lowerUrl = newSourceUrl.trim().lowercase()
                    if (lowerUrl.endsWith("repo.json") || "vod_repo" in lowerUrl) {
                        viewModel.importVodRepoFromUrl(newSourceUrl)
                        newSourceName = ""
                        newSourceUrl = ""
                        vodViewModel.clearUrlProbe()
                        lastEditedSourceField = null
                    } else {
                        val resolvedName = newSourceName.ifBlank { state.urlProbeResult?.suggestedName.orEmpty() }
                        val added = viewModel.addVodSource(
                            name = resolvedName,
                            baseUrl = newSourceUrl,
                            groupId = state.urlProbeResult?.suggestedGroupId.orEmpty()
                        )
                        if (added != null) {
                            newSourceName = ""
                            newSourceUrl = ""
                            vodViewModel.clearUrlProbe()
                            lastEditedSourceField = null
                            showSourceModal = false
                        }
                    }
                },
                onDismiss = {
                    vodViewModel.clearUrlProbe()
                    lastEditedSourceField = null
                    showSourceModal = false
                }
            )
        }

        // VIRTUAL KEYBOARD FOR SOURCE API FIELDS (D-PAD FRIENDLY)
        sourceKeyboardField?.let { field ->
            val isUrlField = field == "url"
            TvVirtualKeyboardModal(
                initialText = if (isUrlField) newSourceUrl else newSourceName,
                onConfirm = { entered ->
                    if (isUrlField) {
                        newSourceUrl = entered
                        vodViewModel.probeCandidateUrl(entered)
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
                vodShowAdultContent = settings.vodShowAdultContent,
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
private fun TvVodPosterCard(
    item: VodItem,
    accent: Color,
    onFocused: () -> Unit = {},
    onClick: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    val context = LocalContext.current
    TvSurface(
        onClick = onClick,
        modifier = Modifier.onFocusChanged { if (it.isFocused) onFocused() },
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
                        color = Color(0xCC020617),
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
                        modifier = Modifier.align(Alignment.TopEnd).padding(6.dp)
                    ) {
                        Text(
                            text = badge.take(10),
                            color = accent,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                    }
                }
                if (item.altSources.isNotEmpty() || item.sourceName.isNotBlank()) {
                    val srcBadge = if (item.altSources.isNotEmpty()) {
                        "✦ ${item.altSources.size + 1} nguồn"
                    } else {
                        item.sourceName.substringBefore(" (").trim().take(10)
                    }
                    M3Surface(
                        color = if (item.altSources.isNotEmpty()) Color(0xDDF59E0B) else Color(0xCC020617),
                        shape = RoundedCornerShape(5.dp),
                        modifier = Modifier.align(Alignment.TopStart).padding(6.dp)
                    ) {
                        Text(
                            text = srcBadge,
                            color = if (item.altSources.isNotEmpty()) Color(0xFF0B1120) else Color.White,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.ExtraBold,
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

@Composable
private fun TvVodNoSourcePanel(
    isKids: Boolean,
    hasDisabledSources: Boolean,
    accent: Color,
    onAddPreset: (VodPresetSource) -> Unit,
    onOpenManager: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        M3Surface(
            color = colors.surface900,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.5.dp, accent.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth(0.86f)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = if (isKids) Icons.Rounded.Lock else Icons.Rounded.Movie,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(38.dp)
                )
                Text(
                    text = when {
                        isKids -> "Kho Phim VOD tạm ẩn trên Hồ sơ Trẻ em"
                        hasDisabledSources -> "Các nguồn API phim đều đang tắt"
                        else -> "Chưa có nguồn API phim nào"
                    },
                    color = colors.textPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = if (isKids) {
                        "Nguồn API phim bên ngoài chưa phân loại riêng cho trẻ em. Chuyển sang Hồ sơ Chính để sử dụng Kho Phim VOD."
                    } else {
                        "Chọn nhanh 1 nguồn phim bên dưới hoặc mở Quản lý API để quét mã QR từ điện thoại."
                    },
                    color = colors.textSecondary,
                    fontSize = 12.5.sp
                )
                if (!isKids) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        VOD_PRESET_SOURCES.forEach { preset ->
                            TvFocusButton(
                                label = "+ ${preset.name.substringBefore(" (")}",
                                onClick = { onAddPreset(preset) }
                            )
                        }
                        TvFocusButton(
                            label = "Quản lý API / QR",
                            selected = true,
                            onClick = onOpenManager
                        )
                    }
                }
            }
        }
    }
}
