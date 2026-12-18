package com.quangln.tv.ui.mobile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QrCodeScanner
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
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.quangln.tv.core.data.ProfileMode
import com.quangln.tv.core.vod.VOD_PRESET_SOURCES
import com.quangln.tv.core.vod.VodCategory
import com.quangln.tv.core.vod.VodEpisode
import com.quangln.tv.core.vod.VodItem
import com.quangln.tv.core.vod.VodPresetSource
import com.quangln.tv.core.vod.VodViewModel
import com.quangln.tv.ui.shared.QuanglnViewModel
import com.quangln.tv.ui.theme.LocalQuanglnColors
import kotlinx.coroutines.delay

@Composable
fun MobileVodScreen(
    viewModel: QuanglnViewModel,
    vodViewModel: VodViewModel,
    onBack: () -> Unit,
    onOverlayVisibilityChanged: (Boolean) -> Unit = {},
    isLandscape: Boolean = false,
    isEmbedFullscreen: Boolean = false,
    onSetVodFullscreen: (fullscreen: Boolean, preferPortrait: Boolean) -> Unit = { _, _ -> },
    onRotateVodOrientation: () -> Unit = {},
    onEmbedPlayingChanged: (Boolean) -> Unit = {}
) {
    val colors = LocalQuanglnColors.current
    val configuration = LocalConfiguration.current
    val isTablet = configuration.screenWidthDp >= 640
    val gridCols = if (isTablet) 5 else 3
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val vodUnlocked by viewModel.vodUnlockedSession.collectAsStateWithLifecycle()
    val isVodLocked = settings.vodLockEnabled && !vodUnlocked
    val activeProfile by viewModel.activeProfile.collectAsStateWithLifecycle()
    val isKids = activeProfile.resolvedMode == ProfileMode.KIDS
    val allowAdultVod = !isKids && settings.vodShowAdultContent
    val state by vodViewModel.state.collectAsStateWithLifecycle()

    val allSources = remember(settings.vodSources, allowAdultVod) {
        viewModel.getAllVodSources(settings, includeAdult = allowAdultVod)
    }
    val activeSource = remember(allSources, settings.activeVodSourceId, isKids) {
        if (isKids) {
            null
        } else {
            allSources.firstOrNull { it.id == settings.activeVodSourceId && it.enabled }
                ?: allSources.firstOrNull { it.enabled }
        }
    }

    var searchInput by remember(state.keyword) { mutableStateOf(state.keyword) }
    var showSearchBar by remember { mutableStateOf(false) }
    var showQuickSourceSheet by remember { mutableStateOf(false) }
    var showSourceDialog by remember { mutableStateOf(false) }
    var showSecurityDialog by remember { mutableStateOf(false) }
    var activeEpisode by remember(state.detail?.id) { mutableStateOf<VodEpisode?>(null) }
    var activeEpisodeIsExo by remember(state.detail?.id) { mutableStateOf(false) }

    val stopExoIfVodPlaying = {
        val currentCh = viewModel.coordinator.uiState.value.slotStates.firstOrNull()?.channel
        if (currentCh?.id?.startsWith("vod_") == true) {
            viewModel.coordinator.controllers.forEach { it.setPaused(true) }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.coordinator.controllers.forEach { it.setPaused(true) }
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

    LaunchedEffect(isVodLocked, state.detail != null) {
        onOverlayVisibilityChanged(isVodLocked || state.detail != null)
    }

    LaunchedEffect(activeEpisode != null, state.detail != null) {
        onEmbedPlayingChanged(state.detail != null && activeEpisode != null)
    }

    DisposableEffect(Unit) {
        onDispose {
            stopExoIfVodPlaying()
            activeEpisode = null
            activeEpisodeIsExo = false
            onEmbedPlayingChanged(false)
            onSetVodFullscreen(false, true)
        }
    }

    val vodAccent = colors.accent

    if (isVodLocked) {
        MobileVodLockGate(
            accent = vodAccent,
            onUnlock = { viewModel.verifyAndUnlockVodPin(it) },
            onBack = onBack
        )
        return
    }

    val showHero = state.items.isNotEmpty() && state.keyword.isBlank() && !showSearchBar && state.error == null
    val heroItems = remember(state.items, showHero) {
        if (showHero) state.items.take(5) else emptyList()
    }
    val recommendedItems = remember(state.items, showHero) {
        if (showHero && state.items.size > 5) state.items.drop(5).take(10) else emptyList()
    }
    val chunkedGridRows = remember(state.items, gridCols) {
        state.items.chunked(gridCols)
    }
    val selectedCategoryName = remember(state.categories, state.selectedCategoryId, state.keyword) {
        if (state.keyword.isNotBlank()) {
            "Kết quả tìm \"${state.keyword}\""
        } else {
            state.categories.firstOrNull { it.id == state.selectedCategoryId }?.name ?: "Danh sách phim"
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background950)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (!showHero) {
                MobileVodCompactTopBar(
                    isKids = isKids,
                    sourceLabel = state.activeSourceLabel,
                    vodLockEnabled = settings.vodLockEnabled,
                    showSearchBar = showSearchBar || state.keyword.isNotEmpty(),
                    searchInput = searchInput,
                    keyword = state.keyword,
                    accent = vodAccent,
                    onSearchInputChange = { searchInput = it },
                    onSubmitSearch = { vodViewModel.submitSearch(searchInput) },
                    onClearOrCloseSearch = {
                        searchInput = ""
                        showSearchBar = false
                        vodViewModel.clearSearch()
                    },
                    onOpenSearch = { showSearchBar = true },
                    onOpenSourceDialog = { showSourceDialog = true },
                    onOpenSecurityDialog = { showSecurityDialog = true },
                    onRefresh = { vodViewModel.refresh() }
                )
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(bottom = 108.dp + navBarBottom),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (showHero) {
                    item(key = "vod_hero") {
                        MobileVodHeroCarousel(
                            items = heroItems,
                            isTablet = isTablet,
                            sourceName = state.activeSourceName,
                            accent = vodAccent,
                            onSelectItem = { vodViewModel.openDetail(it) }
                        )
                    }
                }

                if (!isKids) {
                    item(key = "vod_sources") {
                        MobileVodQuickSourcePill(
                            activeSource = activeSource,
                            health = activeSource?.let { state.healthMap[it.id] },
                            totalCount = state.total,
                            sourceCount = allSources.size,
                            accent = vodAccent,
                            onOpenQuickSheet = { showQuickSourceSheet = true },
                            onOpenManager = { showSourceDialog = true }
                        )
                    }
                }

                state.failoverNotice?.let { notice ->
                    item(key = "vod_failover_notice") {
                        Surface(
                            onClick = { vodViewModel.dismissFailoverNotice() },
                            color = colors.warning.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, colors.warning.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp)
                        ) {
                            Text(
                                text = "⚡ $notice (Chạm để ẩn)",
                                color = colors.warning,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }
                }

                if (!isKids && activeSource != null) {
                    item(key = "vod_categories") {
                        MobileVodCategoryStrip(
                            categories = state.categories,
                            selectedCategoryId = state.selectedCategoryId,
                            accent = vodAccent,
                            onSelectCategory = { vodViewModel.selectCategory(it) }
                        )
                    }
                }

                if (recommendedItems.isNotEmpty()) {
                    item(key = "vod_recommended") {
                        MobileVodRecommendedRail(
                            items = recommendedItems,
                            accent = vodAccent,
                            onSelectItem = { vodViewModel.openDetail(it) }
                        )
                    }
                }

                when {
                    isKids -> {
                        item(key = "vod_kids_hidden") {
                            MobileVodKidsHiddenCard(accent = vodAccent)
                        }
                    }
                    activeSource == null -> {
                        item(key = "vod_no_sources") {
                            MobileVodEmptySourcesCard(
                                hasDisabledSources = allSources.isNotEmpty(),
                                accent = vodAccent,
                                onAddPreset = { viewModel.addPresetVodSource(it) },
                                onOpenManager = { showSourceDialog = true }
                            )
                        }
                    }
                    state.loading && state.items.isEmpty() -> {
                        item(key = "vod_loading") {
                            Box(
                                modifier = Modifier.fillMaxWidth().height(280.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    CircularProgressIndicator(color = vodAccent)
                                    Text("Đang tải kho phim...", color = colors.textSecondary, fontSize = 13.sp)
                                }
                            }
                        }
                    }
                    state.error != null && state.items.isEmpty() -> {
                        item(key = "vod_error") {
                            Box(
                                modifier = Modifier.fillMaxWidth().height(280.dp).padding(horizontal = 20.dp),
                                contentAlignment = Alignment.Center
                            ) {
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
                    }
                    state.items.isEmpty() -> {
                        item(key = "vod_empty") {
                            Box(
                                modifier = Modifier.fillMaxWidth().height(260.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Rounded.Movie, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(36.dp))
                                    Text("Không tìm thấy phim phù hợp", color = colors.textPrimary, fontWeight = FontWeight.Bold)
                                    OutlinedButton(onClick = { vodViewModel.refresh() }) {
                                        Text("Tải lại", color = vodAccent)
                                    }
                                }
                            }
                        }
                    }
                    else -> {
                        item(key = "vod_grid_header") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.GridView, contentDescription = null, tint = vodAccent, modifier = Modifier.size(18.dp))
                                    Text(
                                        text = selectedCategoryName,
                                        color = colors.textPrimary,
                                        fontSize = 15.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = "${state.total} phim",
                                    color = vodAccent,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        itemsIndexed(
                            items = chunkedGridRows,
                            key = { rIdx, row -> "row_${rIdx}_${row.firstOrNull()?.id.orEmpty()}" }
                        ) { rIdx, rowItems ->
                            if (rIdx >= chunkedGridRows.size - 2 && state.canLoadMore) {
                                LaunchedEffect(chunkedGridRows.size) {
                                    vodViewModel.loadMore()
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp),
                                horizontalArrangement = Arrangement.spacedBy(9.dp)
                            ) {
                                rowItems.forEach { item ->
                                    MobileVodPosterCard(
                                        item = item,
                                        accent = vodAccent,
                                        modifier = Modifier.weight(1f),
                                        onClick = { vodViewModel.openDetail(item) }
                                    )
                                }
                                repeat(gridCols - rowItems.size) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }

                        if (state.loadingMore) {
                            item(key = "vod_loading_more") {
                                Box(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator(color = vodAccent, modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showHero) {
            MobileVodOverlayBrandBar(
                isKids = isKids,
                vodLockEnabled = settings.vodLockEnabled,
                accent = vodAccent,
                onOpenSearch = { showSearchBar = true },
                onOpenSourceDialog = { showSourceDialog = true },
                onOpenSecurityDialog = { showSecurityDialog = true },
                onRefresh = { vodViewModel.refresh() },
                modifier = Modifier.align(Alignment.TopCenter)
            )
        }
    }

    val picked = state.detail
    if (picked != null) {
        MobileVodDetailScreen(
            viewModel = viewModel,
            item = picked,
            detailLoading = state.detailLoading,
            detailError = state.detailError,
            activeSourceLabel = state.detailSourceName.ifBlank { state.activeSourceLabel },
            relatedItems = state.items.filter { it.id != picked.id },
            accent = vodAccent,
            isLandscape = isLandscape,
            isEmbedFullscreen = isEmbedFullscreen,
            activeEpisode = activeEpisode,
            activeEpisodeIsExo = activeEpisodeIsExo,
            detailAlternatives = state.detailAlternatives,
            searchingAlternatives = state.searchingAlternatives,
            onSwitchAlternative = { alt ->
                if (activeEpisodeIsExo) stopExoIfVodPlaying()
                activeEpisode = null
                activeEpisodeIsExo = false
                onSetVodFullscreen(false, true)
                vodViewModel.switchDetailToAlternative(alt)
            },
            onSetVodFullscreen = onSetVodFullscreen,
            onRotateVodOrientation = onRotateVodOrientation,
            onPlayEpisode = { ep ->
                if (ep.isEmbed) {
                    viewModel.coordinator.controllers.forEach { it.setPaused(true) }
                    activeEpisode = ep
                    activeEpisodeIsExo = false
                } else {
                    activeEpisode = ep
                    activeEpisodeIsExo = true
                    viewModel.selectChannel(picked.toPlaybackChannel(ep), 0)
                }
            },
            onStopPlayback = {
                if (activeEpisodeIsExo) stopExoIfVodPlaying()
                activeEpisode = null
                activeEpisodeIsExo = false
                onSetVodFullscreen(false, true)
            },
            onSwitchEmbedToExoPlayer = { ch ->
                activeEpisodeIsExo = true
                viewModel.selectChannel(ch, 0)
            },
            onSelectRelated = { rel ->
                if (activeEpisodeIsExo) stopExoIfVodPlaying()
                activeEpisode = null
                activeEpisodeIsExo = false
                onSetVodFullscreen(false, true)
                vodViewModel.openDetail(rel)
            },
            onReloadDetail = { vodViewModel.openDetail(picked) },
            onBack = {
                if (activeEpisodeIsExo) stopExoIfVodPlaying()
                activeEpisode = null
                activeEpisodeIsExo = false
                onSetVodFullscreen(false, true)
                vodViewModel.closeDetail()
            }
        )
    }

    if (showQuickSourceSheet) {
        MobileVodSourceQuickSheet(
            allSources = allSources,
            activeSourceId = activeSource?.id.orEmpty(),
            healthMap = state.healthMap,
            isCheckingHealth = state.isCheckingHealth,
            isKids = !allowAdultVod,
            accent = vodAccent,
            detectProtocol = { vodViewModel.detectProtocolLabel(it) },
            onSelectSource = { id ->
                viewModel.selectVodSource(id)
                showQuickSourceSheet = false
            },
            onPingAll = { vodViewModel.checkAllSourcesHealth(allSources) },
            onOpenFullManager = {
                showQuickSourceSheet = false
                showSourceDialog = true
            },
            onDismiss = { showQuickSourceSheet = false }
        )
    }

    if (showSourceDialog) {
        MobileVodSourceManagerModal(
            viewModel = viewModel,
            allSources = allSources,
            activeSource = activeSource,
            healthMap = state.healthMap,
            isCheckingHealth = state.isCheckingHealth,
            urlProbeResult = state.urlProbeResult,
            isProbingUrl = state.isProbingUrl,
            vodAutoFailover = settings.vodAutoFailover,
            vodMultiSourceSearch = settings.vodMultiSourceSearch,
            isKids = !allowAdultVod,
            savedVodRepos = settings.savedVodRepos,
            repoPreview = state.repoPreview,
            isLoadingRepo = state.isLoadingRepo,
            repoError = state.repoError,
            accent = vodAccent,
            detectProtocol = { vodViewModel.detectProtocolLabel(it) },
            onProbeUrl = { vodViewModel.probeCandidateUrl(it) },
            onClearProbe = { vodViewModel.clearUrlProbe() },
            onLoadRepoPreview = { vodViewModel.loadRepoPreview(it) },
            onClearRepoPreview = { vodViewModel.clearRepoPreview() },
            onCheckAllHealth = { vodViewModel.checkAllSourcesHealth(allSources) },
            onCheckSingleHealth = { vodViewModel.checkSingleSourceHealth(it) },
            onDismiss = {
                vodViewModel.clearUrlProbe()
                vodViewModel.clearRepoPreview()
                showSourceDialog = false
            }
        )
    }

    if (showSecurityDialog) {
        MobileVodSecurityDialog(
            viewModel = viewModel,
            vodLockEnabled = settings.vodLockEnabled,
            vodShowAdultContent = settings.vodShowAdultContent,
            accent = vodAccent,
            onDismiss = { showSecurityDialog = false }
        )
    }
}

@Composable
private fun MobileVodOverlayBrandBar(
    isKids: Boolean,
    vodLockEnabled: Boolean,
    accent: Color,
    onOpenSearch: () -> Unit,
    onOpenSourceDialog: () -> Unit,
    onOpenSecurityDialog: () -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color(0xD8020617), Color(0x66020617), Color.Transparent)))
            .statusBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            modifier = Modifier.weight(1f).padding(end = 6.dp)
        ) {
            Surface(
                color = accent.copy(alpha = 0.18f),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                modifier = Modifier.size(28.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Movie, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                }
            }
            Text(
                text = if (isKids) "PHIM THIẾU NHI" else "QUANGLN PHIM",
                color = Color.White,
                fontSize = 13.5.sp,
                letterSpacing = (-0.2).sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            VodCircleIconButton(Icons.Rounded.Search, "Tìm kiếm", Color.White, onClick = onOpenSearch)
            if (!isKids) {
                VodCircleIconButton(Icons.Rounded.Tune, "Quản lý API", Color.White, onClick = onOpenSourceDialog)
            }
            VodCircleIconButton(
                icon = Icons.Rounded.Lock,
                contentDescription = "Khóa VOD",
                tint = if (vodLockEnabled) accent else Color.White,
                onClick = onOpenSecurityDialog
            )
            VodCircleIconButton(Icons.Rounded.Refresh, "Làm mới", Color.White, onClick = onRefresh)
        }
    }
}

@Composable
private fun MobileVodCompactTopBar(
    isKids: Boolean,
    sourceLabel: String,
    vodLockEnabled: Boolean,
    showSearchBar: Boolean,
    searchInput: String,
    keyword: String,
    accent: Color,
    onSearchInputChange: (String) -> Unit,
    onSubmitSearch: () -> Unit,
    onClearOrCloseSearch: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSourceDialog: () -> Unit,
    onOpenSecurityDialog: () -> Unit,
    onRefresh: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.Movie, contentDescription = null, tint = accent, modifier = Modifier.size(21.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isKids) "Phim Thiếu nhi" else "Kho Phim VOD",
                        color = colors.textPrimary,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = sourceLabel,
                        color = colors.textSecondary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                if (!showSearchBar) {
                    IconButton(onClick = onOpenSearch, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Rounded.Search, contentDescription = "Tìm phim", tint = colors.textPrimary, modifier = Modifier.size(20.dp))
                    }
                }
                if (!isKids) {
                    IconButton(onClick = onOpenSourceDialog, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Rounded.Tune, contentDescription = "Quản lý API", tint = accent, modifier = Modifier.size(20.dp))
                    }
                }
                IconButton(onClick = onOpenSecurityDialog, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Rounded.Lock, contentDescription = "Khóa VOD", tint = if (vodLockEnabled) accent else colors.textSecondary, modifier = Modifier.size(19.dp))
                }
                IconButton(onClick = onRefresh, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Làm mới", tint = colors.textPrimary, modifier = Modifier.size(20.dp))
                }
            }
        }

        if (showSearchBar) {
            OutlinedTextField(
                value = searchInput,
                onValueChange = onSearchInputChange,
                placeholder = { Text("Tìm tên phim...", fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                singleLine = true,
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = colors.textSecondary) },
                trailingIcon = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (searchInput.isNotEmpty() || keyword.isNotEmpty()) {
                            IconButton(onClick = onClearOrCloseSearch) {
                                Icon(Icons.Rounded.Close, contentDescription = "Đóng tìm", tint = colors.textSecondary)
                            }
                        } else {
                            IconButton(onClick = onClearOrCloseSearch) {
                                Icon(Icons.Rounded.Close, contentDescription = "Đóng", tint = colors.textSecondary)
                            }
                        }
                        TextButton(onClick = onSubmitSearch) {
                            Text("Tìm", color = accent, fontWeight = FontWeight.Bold)
                        }
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSubmitSearch() }),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accent,
                    unfocusedBorderColor = colors.borderSubtle,
                    focusedTextColor = colors.textPrimary,
                    unfocusedTextColor = colors.textPrimary
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun MobileVodHeroCarousel(
    items: List<VodItem>,
    isTablet: Boolean,
    sourceName: String,
    accent: Color,
    onSelectItem: (VodItem) -> Unit
) {
    val colors = LocalQuanglnColors.current
    val context = LocalContext.current
    val pagerState = rememberPagerState(pageCount = { items.size })

    LaunchedEffect(pagerState, items.size) {
        if (items.size > 1) {
            while (true) {
                delay(6000)
                val next = (pagerState.currentPage + 1) % items.size
                pagerState.animateScrollToPage(next)
            }
        }
    }

    val heroHeight = if (isTablet) 400.dp else 330.dp
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(heroHeight)
    ) {
        HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
            val hero = items[page]
            Box(modifier = Modifier.fillMaxSize()) {
                if (hero.posterUrl.isNotBlank()) {
                    val req = remember(hero.posterUrl, hero.referer, context) {
                        ImageRequest.Builder(context)
                            .data(hero.posterUrl)
                            .apply { if (hero.referer.isNotBlank()) addHeader("Referer", hero.referer) }
                            .crossfade(true)
                            .build()
                    }
                    AsyncImage(
                        model = req,
                        contentDescription = hero.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(modifier = Modifier.fillMaxSize().background(colors.surface900), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Movie, contentDescription = null, tint = accent, modifier = Modifier.size(54.dp))
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color(0x55020617),
                                    Color.Transparent,
                                    Color(0x99020617),
                                    colors.background950
                                )
                            )
                        )
                )

                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 18.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Surface(
                            color = Color(0xCC020617),
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.65f))
                        ) {
                            Text(
                                text = sourceName,
                                color = accent,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        Text(
                            text = hero.title,
                            color = Color.White,
                            fontSize = 21.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            lineHeight = 25.sp
                        )
                        val meta = hero.displayMeta.ifBlank { hero.year }
                        if (meta.isNotBlank()) {
                            Text(
                                text = meta,
                                color = Color(0xFFCBD5E1),
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Surface(
                        onClick = { onSelectItem(hero) },
                        color = accent,
                        shape = CircleShape,
                        shadowElevation = 6.dp,
                        border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.85f)),
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = "Xem ngay", tint = colors.onAccent, modifier = Modifier.size(28.dp))
                        }
                    }
                }
            }
        }

        if (items.size > 1) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(items.size) { idx ->
                    val active = idx == pagerState.currentPage
                    Box(
                        modifier = Modifier
                            .size(width = if (active) 16.dp else 5.dp, height = 5.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (active) Color.White else Color.White.copy(alpha = 0.35f))
                    )
                }
            }
        }
    }
}

@Composable
private fun MobileVodCategoryStrip(
    categories: List<VodCategory>,
    selectedCategoryId: String,
    accent: Color,
    onSelectCategory: (String) -> Unit
) {
    val colors = LocalQuanglnColors.current
    Box(modifier = Modifier.fillMaxWidth()) {
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            contentPadding = PaddingValues(start = 14.dp, end = 30.dp)
        ) {
            items(categories, key = { it.id }) { cat ->
                val selected = cat.id == selectedCategoryId
                Surface(
                    onClick = { onSelectCategory(cat.id) },
                    color = if (selected) colors.selectedChipBg else colors.surface900,
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, if (selected) colors.selectedChipBg else colors.borderSubtle)
                ) {
                    Text(
                        text = cat.name,
                        color = if (selected) colors.selectedChipText else colors.textPrimary,
                        fontSize = 12.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .width(26.dp)
                .height(34.dp)
                .background(Brush.horizontalGradient(listOf(Color.Transparent, colors.background950)))
        )
    }
}

@Composable
private fun MobileVodRecommendedRail(
    items: List<VodItem>,
    accent: Color,
    onSelectItem: (VodItem) -> Unit
) {
    val colors = LocalQuanglnColors.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Icon(Icons.Rounded.LocalFireDepartment, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
            Text(
                text = "Phim đề xuất",
                color = colors.textPrimary,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(horizontal = 14.dp)
        ) {
            items(items, key = { "rec_${it.id}" }) { item ->
                MobileVodPosterCard(
                    item = item,
                    accent = accent,
                    modifier = Modifier.width(114.dp),
                    onClick = { onSelectItem(item) }
                )
            }
        }
    }
}

@Composable
private fun VodCircleIconButton(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = Color(0x99020617),
        shape = CircleShape,
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.20f)),
        modifier = Modifier.size(31.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(16.dp))
        }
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
                                        color = if (isAction) colors.onAccent else colors.textPrimary,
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
    vodShowAdultContent: Boolean,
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
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                VodPinManagementContent(
                    viewModel = viewModel,
                    vodLockEnabled = vodLockEnabled,
                    vodShowAdultContent = vodShowAdultContent,
                    accent = accent,
                    showLockNowButton = true,
                    onLockNow = {
                        viewModel.lockVodNow()
                        onDismiss()
                    }
                )
            }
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
    vodShowAdultContent: Boolean = false,
    accent: Color,
    showLockNowButton: Boolean = false,
    onLockNow: () -> Unit = {}
) {
    val colors = LocalQuanglnColors.current
    var currentPin by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var showDisableVerifyDialog by remember { mutableStateOf(false) }
    var pendingAdultToggleTarget by remember { mutableStateOf<Boolean?>(null) }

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

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text("Hiện nội dung 18+ trong Kho Phim VOD", color = colors.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    text = if (vodShowAdultContent) {
                        "Đang HIỆN • Cần nhập mật khẩu 6 số để ẩn"
                    } else {
                        "Đang ẨN • Tự lọc nguồn, thể loại & kết quả dịch 18+"
                    },
                    color = colors.textSecondary,
                    fontSize = 11.sp
                )
            }
            Switch(
                checked = vodShowAdultContent,
                onCheckedChange = { targetShow ->
                    pendingAdultToggleTarget = targetShow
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
            colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = colors.onAccent),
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
        VodPinConfirmDialog(
            title = "Xác nhận tắt khóa VOD",
            subtitle = "Nhập mật khẩu 6 chữ số hiện tại để tắt lớp khóa Kho Phim:",
            confirmLabel = "Xác nhận tắt",
            accent = accent,
            onConfirm = { entered ->
                val ok = viewModel.setVodLockEnabled(false, verifyPin = entered)
                if (ok) showDisableVerifyDialog = false
                ok
            },
            onDismiss = { showDisableVerifyDialog = false }
        )
    }

    pendingAdultToggleTarget?.let { targetShow ->
        VodPinConfirmDialog(
            title = if (targetShow) "Xác nhận HIỆN nội dung 18+" else "Xác nhận ẨN nội dung 18+",
            subtitle = if (targetShow) {
                "Nhập mật khẩu Kho Phim 6 số hiện tại để cho phép hiển thị nguồn & phim 18+:"
            } else {
                "Nhập mật khẩu Kho Phim 6 số hiện tại để ẩn toàn bộ nguồn, thể loại & kết quả dịch 18+:"
            },
            confirmLabel = if (targetShow) "Xác nhận hiện 18+" else "Xác nhận ẩn 18+",
            accent = accent,
            onConfirm = { entered ->
                val ok = viewModel.setVodShowAdultContent(targetShow, verifyPin = entered)
                if (ok) pendingAdultToggleTarget = null
                ok
            },
            onDismiss = { pendingAdultToggleTarget = null }
        )
    }
}

@Composable
private fun VodPinConfirmDialog(
    title: String,
    subtitle: String,
    confirmLabel: String,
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
        title = { Text(title, color = colors.textPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = subtitle,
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
                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = colors.onAccent)
            ) {
                Text(confirmLabel)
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
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    val context = LocalContext.current
    Surface(
        onClick = onClick,
        color = colors.surface900,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, colors.borderSubtle),
        modifier = modifier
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
                        color = Color(0xCC020617),
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
                        modifier = Modifier.align(Alignment.TopEnd).padding(6.dp)
                    ) {
                        Text(
                            text = badgeText.take(10),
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
                    Surface(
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
                fontWeight = FontWeight.SemiBold,
                minLines = 2,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 15.sp,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp)
            )
        }
    }
}

@Composable
private fun MobileVodKidsHiddenCard(accent: Color) {
    val colors = LocalQuanglnColors.current
    Surface(
        color = colors.surface900,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 16.dp)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(Icons.Rounded.Lock, contentDescription = null, tint = accent, modifier = Modifier.size(34.dp))
            Text(
                text = "Kho Phim VOD tạm ẩn trên Hồ sơ Trẻ em",
                color = colors.textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Các nguồn API phim bên ngoài không kiểm duyệt riêng cho trẻ em. Hãy chuyển sang Hồ sơ Chính để sử dụng Kho Phim VOD.",
                color = colors.textSecondary,
                fontSize = 12.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun MobileVodEmptySourcesCard(
    hasDisabledSources: Boolean,
    accent: Color,
    onAddPreset: (VodPresetSource) -> Unit,
    onOpenManager: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    Surface(
        color = colors.surface900,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Movie, contentDescription = null, tint = accent, modifier = Modifier.size(26.dp))
            }
            Text(
                text = if (hasDisabledSources) "Các nguồn API phim đều đang tắt" else "Chưa có nguồn API phim nào",
                color = colors.textPrimary,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Chọn nhanh 1 nguồn phim phổ biến bên dưới hoặc dán URL API / quét mã QR từ Android TV.",
                color = colors.textSecondary,
                fontSize = 12.sp,
                textAlign = TextAlign.Center
            )
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(horizontal = 4.dp)
            ) {
                items(VOD_PRESET_SOURCES, key = { "empty_preset_${it.name}" }) { preset ->
                    Surface(
                        onClick = { onAddPreset(preset) },
                        color = accent.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.6f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                            Text(
                                text = preset.name,
                                color = colors.textPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
            Button(
                onClick = onOpenManager,
                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = colors.onAccent),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Quản lý API / Quét QR", fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
            }
        }
    }
}
