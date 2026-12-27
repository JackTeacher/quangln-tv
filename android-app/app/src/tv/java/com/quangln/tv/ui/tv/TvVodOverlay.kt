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
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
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
import com.quangln.tv.core.vod.VOD_LCR_MODELS_CATEGORY_ID
import com.quangln.tv.core.vod.VOD_PRESET_SOURCES
import com.quangln.tv.core.vod.VodApiSource
import com.quangln.tv.core.vod.VodEmbedRequest
import com.quangln.tv.core.vod.VodEpisode
import com.quangln.tv.core.vod.VodFavorite
import com.quangln.tv.core.vod.VodFollowedModel
import com.quangln.tv.core.vod.VodItem
import com.quangln.tv.core.vod.VodLiveCamRipsAdapter
import com.quangln.tv.core.vod.VodPresetSource
import com.quangln.tv.core.vod.VodRepository
import com.quangln.tv.core.vod.VodSourceMode
import com.quangln.tv.core.vod.VodViewModel
import com.quangln.tv.core.vod.VodStripchatAdapter
import com.quangln.tv.core.vod.VodPimpBunnyAdapter
import com.quangln.tv.core.vod.filterForLiveCamRipsSource
import com.quangln.tv.core.vod.filterForPimpBunnySource
import com.quangln.tv.core.vod.filterForStripchatSource
import com.quangln.tv.core.vod.findMatchingFavorite
import com.quangln.tv.core.vod.toFollowedModel
import com.quangln.tv.core.vod.VodWatchProgress
import com.quangln.tv.core.vod.VodWatchProgressRules
import com.quangln.tv.core.vod.visibleVodFavorites
import com.quangln.tv.core.vod.visibleVodFollowedModels
import com.quangln.tv.ui.shared.TvContinueWatchingStrip
import com.quangln.tv.ui.shared.QuanglnViewModel
import com.quangln.tv.ui.shared.VodEmbedPlayerOverlay
import com.quangln.tv.ui.shared.VodWebMode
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
    onSwitchEmbedToExoPlayer: ((VodEmbedRequest, Channel) -> Unit)? = null,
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
    val knownSourceIds = remember(settings.vodSources) {
        settings.vodSources.map { it.id }.toSet()
    }
    val profileFavorites = activeProfile.vodFavorites
    val visibleFavorites = remember(profileFavorites, allowAdultVod) {
        profileFavorites.visibleVodFavorites(allowAdultVod)
    }
    val visibleWatchHistory = remember(activeProfile.vodWatchHistory, allowAdultVod) {
        VodWatchProgressRules.visibleWatchHistory(activeProfile.vodWatchHistory, allowAdultVod)
    }
    var pendingResumeWatch by remember { mutableStateOf<VodWatchProgress?>(null) }
    val visibleFollowedModels = remember(activeProfile.vodFollowedModels, allowAdultVod) {
        activeProfile.vodFollowedModels.visibleVodFollowedModels(allowAdultVod)
    }
    val sourceFollowedModels = remember(
        visibleFollowedModels,
        state.stripchatFilter.enabled,
        state.pimpBunnyFilter.enabled,
        state.activeSourceId
    ) {
        when {
            state.pimpBunnyFilter.enabled -> visibleFollowedModels.filterForPimpBunnySource(state.activeSourceId)
            state.stripchatFilter.enabled -> visibleFollowedModels.filterForStripchatSource(state.activeSourceId)
            else -> visibleFollowedModels.filterForLiveCamRipsSource()
        }
    }
    var favoritesOnly by remember { mutableStateOf(false) }
    var followingOnly by remember { mutableStateOf(false) }
    var followingSelectedModelKey by remember { mutableStateOf<String?>(null) }
    var webSessionModalUrl by remember { mutableStateOf<String?>(null) }
    var webSessionModalMode by remember { mutableStateOf("verify_403") }

    var showSearchKeyboard by remember { mutableStateOf(false) }
    var showModelSearchKeyboard by remember { mutableStateOf(false) }
    var showYearCombobox by remember { mutableStateOf(false) }
    var showStripchatFilterDialog by remember { mutableStateOf(false) }
    var showPimpBunnyFilterDialog by remember { mutableStateOf(false) }
    var showPbModelKeyboard by remember { mutableStateOf(false) }
    var vlFacetPickerMode by remember { mutableStateOf<String?>(null) }
    var showVlActorKeyboard by remember { mutableStateOf(false) }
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

    LaunchedEffect(isKids) {
        if (isKids) {
            favoritesOnly = false
            followingOnly = false
        }
    }

    LaunchedEffect(state.isHtmlNativeSource, state.stripchatFilter.enabled, state.pimpBunnyFilter.enabled) {
        if (!state.isHtmlNativeSource && !state.stripchatFilter.enabled && !state.pimpBunnyFilter.enabled) {
            followingOnly = false
            followingSelectedModelKey = null
        }
    }

    LaunchedEffect(followingOnly, followingSelectedModelKey, state.activeSourceId, activeProfile.vodWebFollowingUrl, state.stripchatFilter.enabled, state.pimpBunnyFilter.enabled) {
        if (followingOnly && (state.stripchatFilter.enabled || state.pimpBunnyFilter.enabled)) {
            vodViewModel.loadFollowingFeed(models = sourceFollowedModels)
        } else if (followingOnly && state.isHtmlNativeSource) {
            vodViewModel.loadFollowingFeed(
                models = sourceFollowedModels,
                filterModelId = followingSelectedModelKey,
                savedWebFollowingUrl = activeProfile.vodWebFollowingUrl,
                onModelsDiscovered = { sId, sUrl, models ->
                    viewModel.mergeWebFollowedModels(sId, sUrl, models, additive = true)
                }
            )
            if (state.discoverModels.isEmpty()) {
                vodViewModel.loadDiscoverModels(page = 1)
            }
        }
    }

    LaunchedEffect(state.detail) {
        state.detail?.let { viewModel.updateVodFavoriteSnapshot(it) }
    }

    LaunchedEffect(state.stremioSubtitles, activeVodEpisodeUrl) {
        if (state.stremioSubtitles.isNotEmpty() && activeVodEpisodeUrl != null && activeEmbedRequest == null) {
            viewModel.attachVodStremioSubtitles(state.stremioSubtitles)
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
                webSessionModalUrl != null -> {
                    webSessionModalUrl = null
                    true
                }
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
                showModelSearchKeyboard -> {
                    showModelSearchKeyboard = false
                    true
                }
                showYearCombobox -> {
                    showYearCombobox = false
                    true
                }
                showStripchatFilterDialog -> {
                    showStripchatFilterDialog = false
                    true
                }
                showPbModelKeyboard -> {
                    showPbModelKeyboard = false
                    true
                }
                showPimpBunnyFilterDialog -> {
                    showPimpBunnyFilterDialog = false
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
                state.activeModelFilter != null -> {
                    vodViewModel.clearModelProfile()
                    true
                }
                state.activeTagFilter != null -> {
                    vodViewModel.clearTagFilter()
                    true
                }
                state.activeWebsiteFilter != null -> {
                    vodViewModel.clearWebsiteFilter()
                    true
                }
                favoritesOnly -> {
                    favoritesOnly = false
                    true
                }
                followingOnly -> {
                    followingOnly = false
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

    LaunchedEffect(focusRestoreTick, state.detail, showSourceModal, showSearchKeyboard, showModelSearchKeyboard, showYearCombobox, vodSecurityFlow, sourceKeyboardField) {
        delay(80)
        when {
            vodSecurityFlow != null || showSearchKeyboard || showModelSearchKeyboard || showYearCombobox || sourceKeyboardField != null -> Unit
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
                        webSessionModalUrl != null -> {
                            webSessionModalUrl = null
                            true
                        }
                        activeEmbedRequest != null -> {
                            activeEmbedRequest = null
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
                        showSearchKeyboard -> { showSearchKeyboard = false; true }
                        showModelSearchKeyboard -> { showModelSearchKeyboard = false; true }
                        showVlActorKeyboard -> { showVlActorKeyboard = false; true }
                        vlFacetPickerMode != null -> { vlFacetPickerMode = null; true }
                        showPbModelKeyboard -> { showPbModelKeyboard = false; true }
                        showPimpBunnyFilterDialog -> { showPimpBunnyFilterDialog = false; true }
                        showStripchatFilterDialog -> { showStripchatFilterDialog = false; true }
                        showYearCombobox -> { showYearCombobox = false; true }
                        showSourceModal -> {
                            showSourceModal = false
                            lastEditedSourceField = null
                            true
                        }
                        state.detail != null -> { vodViewModel.closeDetail(); true }
                        state.activeModelFilter != null -> { vodViewModel.clearModelProfile(); true }
                        state.activeTagFilter != null -> { vodViewModel.clearTagFilter(); true }
                        state.activeWebsiteFilter != null -> { vodViewModel.clearWebsiteFilter(); true }
                        favoritesOnly -> { favoritesOnly = false; true }
                        followingOnly -> { followingOnly = false; true }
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
            TvVodCinematicHeaderBar(
                isKids = isKids,
                activeSourceLabel = state.activeSourceLabel,
                totalItems = state.total,
                keyword = state.keyword,
                selectedCountryLabel = state.selectedCountryLabel,
                selectedYear = state.selectedYear,
                loading = state.loading,
                enabledSources = enabledSources,
                activeSource = activeSource,
                accent = vodAccent,
                topFocus = topFocus,
                onOpenSearch = { showSearchKeyboard = true },
                onClearSearch = { vodViewModel.clearSearch() },
                onQuickSwitchSource = { nextId -> viewModel.selectVodSource(nextId) },
                onOpenSourceManager = {
                    showSourceModal = true
                    vodViewModel.checkAllSourcesHealth(allSources)
                },
                onOpenSecurity = { vodSecurityFlow = "menu" },
                onRefresh = { vodViewModel.refresh() },
                onClose = onClose
            )

            if (!favoritesOnly && state.isWebSpaMode && activeSource != null && state.detail == null && activeEmbedRequest == null) {
                TvVodSpaBrowserPane(
                    source = activeSource,
                    resolving = state.resolvingWebSpa,
                    accent = vodAccent,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    onPickDetailUrl = { detailUrl ->
                        vodViewModel.openWebSpaDetail(activeSource, detailUrl) { item, ep ->
                            if (!ep.isEmbed) {
                                onPlayVodSession(TvVodPlaybackSession(item, activeSource.name, item.episodes, 0))
                            } else {
                                viewModel.coordinator.controllers.forEach { it.setPaused(true) }
                                activeEmbedRequest = VodEmbedRequest(item, ep)
                            }
                        }
                    },
                    onSwitchToExoPlayer = { ch ->
                        viewModel.selectChannel(ch)
                        onClose()
                    },
                    onClose = onClose
                )
            } else {
                if (!favoritesOnly && !followingOnly && state.keyword.isBlank() && visibleWatchHistory.isNotEmpty()) {
                    TvContinueWatchingStrip(
                        items = visibleWatchHistory,
                        accent = vodAccent,
                        onResume = { entry ->
                            pendingResumeWatch = entry
                            vodViewModel.openDetail(entry.toVodItem())
                        },
                        onRemove = { entry -> viewModel.removeVodWatchProgress(entry.key) },
                        modifier = Modifier.padding(horizontal = 24.dp)
                    )
                }
                TvVodBrowseSplitContent(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    isKids = isKids,
                    state = state,
                    activeSource = activeSource,
                    allSources = allSources,
                    visibleFavorites = visibleFavorites,
                    profileFavorites = profileFavorites,
                    visibleFollowedModels = sourceFollowedModels,
                    knownSourceIds = knownSourceIds,
                    vodViewModel = vodViewModel,
                    favoritesOnly = favoritesOnly,
                    followingOnly = followingOnly,
                    followingSelectedModelKey = followingSelectedModelKey,
                    focusedPosterItem = focusedPosterItem,
                    accent = vodAccent,
                    onSelectFavoritesOnly = {
                        favoritesOnly = it
                        if (it) followingOnly = false
                    },
                    onSelectFollowingOnly = {
                        followingOnly = it
                        if (it) favoritesOnly = false
                    },
                    onSelectFollowingModelKey = { followingSelectedModelKey = it },
                    onOpenWebSession = { url, mode ->
                        webSessionModalMode = mode
                        webSessionModalUrl = url
                    },
                    onResyncWeb = {
                        vodViewModel.syncWebFollowedModels(
                            customFollowingUrl = activeProfile.vodWebFollowingUrl.takeIf { VodLiveCamRipsAdapter.isFollowingPageUrl(it) },
                            onFollowingUrlFound = { viewModel.saveVodWebFollowingUrl(it) },
                            onMerged = { sId, sUrl, models ->
                                viewModel.mergeWebFollowedModels(sId, sUrl, models, additive = false)
                            }
                        )
                    },
                    onScanMoreModels = {
                        vodViewModel.scanMoreFollowingModels(
                            savedWebFollowingUrl = activeProfile.vodWebFollowingUrl,
                            batchSize = 5
                        ) { sId, sUrl, models ->
                            viewModel.mergeWebFollowedModels(sId, sUrl, models, additive = true)
                        }
                    },
                    onLoadMoreFeed = {
                        vodViewModel.loadMoreFollowingFeed(
                            savedWebFollowingUrl = activeProfile.vodWebFollowingUrl
                        ) { sId, sUrl, models ->
                            viewModel.mergeWebFollowedModels(sId, sUrl, models, additive = true)
                        }
                    },
                    onSelectFeedPage = { targetPage ->
                        vodViewModel.selectFollowingFeedPage(
                            page = targetPage,
                            savedWebFollowingUrl = activeProfile.vodWebFollowingUrl
                        ) { sId, sUrl, models ->
                            viewModel.mergeWebFollowedModels(sId, sUrl, models, additive = true)
                        }
                    },
                    onOpenModelSearch = { showModelSearchKeyboard = true },
                    onClearModelSearch = { vodViewModel.clearModelSearch() },
                    onClearGeneralSearchModels = { vodViewModel.clearGeneralSearchMatchedModels() },
                    onLoadMoreDiscoverModels = { vodViewModel.loadMoreDiscoverModels() },
                    onClearModelProfile = { vodViewModel.clearModelProfile() },
                    onClearTagFilter = { vodViewModel.clearTagFilter() },
                    onSelectWebsite = { vodViewModel.selectWebsiteFilter(it) },
                    savedWebFollowingUrl = activeProfile.vodWebFollowingUrl,
                    onToggleFollowModel = { dm ->
                        val nowLocal = viewModel.toggleVodFollowedModel(dm)
                        vodViewModel.syncWebFollowAction(dm, nowLocal)
                    },
                    onOpenModelProfile = { dm ->
                        followingOnly = false
                        favoritesOnly = false
                        vodViewModel.openModelProfile(dm)
                    },
                    onRetrySessionVerify = { vodViewModel.onSessionVerified() },
                    onSelectCategory = { catId ->
                        favoritesOnly = false
                        followingOnly = false
                        vodViewModel.selectCategory(catId)
                    },
                    onSelectCountry = { slug ->
                        favoritesOnly = false
                        followingOnly = false
                        vodViewModel.selectCountry(slug)
                    },
                    onToggleVl4k = {
                        favoritesOnly = false
                        followingOnly = false
                        vodViewModel.toggleVideoLibrary4k()
                    },
                    onSelectVlSort = { sort ->
                        favoritesOnly = false
                        followingOnly = false
                        vodViewModel.selectVideoLibrarySort(sort)
                    },
                    onOpenVlFacetPicker = { mode ->
                        when (mode) {
                            "sc_filter" -> showStripchatFilterDialog = true
                            "pb_filter" -> showPimpBunnyFilterDialog = true
                            else -> vlFacetPickerMode = mode
                        }
                    },
                    onClearVlFacet = { kind -> vodViewModel.clearVideoLibraryExtraFilter(kind) },
                    onOpenYearCombobox = { showYearCombobox = true },
                    onResetFilters = { vodViewModel.resetFilters() },
                    onToggleFavorite = { item -> viewModel.toggleVodFavorite(item) },
                    onOpenDetail = { vodViewModel.openDetail(it) },
                    onFocusPoster = { focusedPosterItem = it },
                    onAddPreset = { viewModel.addPresetVodSource(it) },
                    onOpenSourceManager = { showSourceModal = true },
                    onRefresh = { vodViewModel.refresh() },
                    onLoadMore = { vodViewModel.loadMore() },
                    onGoToPage = { p -> vodViewModel.goToPage(p) }
                )
            }
        }

        // 10-FOOT FULLSCREEN DETAIL OVERLAY
        val picked = state.detail
        LaunchedEffect(picked?.id, picked?.episodes?.size, pendingResumeWatch?.key) {
            val pending = pendingResumeWatch ?: return@LaunchedEffect
            val detail = picked ?: return@LaunchedEffect
            if (detail.id != pending.itemId || detail.episodes.isEmpty()) return@LaunchedEffect
            val idx = detail.episodes.indexOfFirst { it.url == pending.episodeUrl }
                .takeIf { it >= 0 }
                ?: pending.episodeIndex.coerceIn(0, detail.episodes.lastIndex)
            val ep = detail.episodes[idx]
            pendingResumeWatch = null
            if (!ep.isEmbed) {
                viewModel.showToast("Tiếp tục từ ${VodWatchProgress.formatClock(pending.positionMs)}")
                onPlayVodSession(
                    TvVodPlaybackSession(
                        item = detail,
                        episodes = detail.episodes,
                        currentIndex = idx,
                        serverName = detail.sourceName,
                        resumePositionMs = pending.positionMs
                    )
                )
            }
        }
        if (picked != null) {
            val previewContext = LocalContext.current
            val firstPreviewEp = picked.episodes.firstOrNull { !it.isLazyStremio && it.url.isNotBlank() }
            LaunchedEffect(picked.id, firstPreviewEp?.url) {
                viewModel.setVodSubtitleMovieContext(
                    title = picked.title,
                    category = picked.categoryName,
                    area = picked.area,
                    overview = picked.description
                )
                if (firstPreviewEp != null) {
                    vodViewModel.loadDetailPreview(previewContext, picked, firstPreviewEp)
                }
            }
            val pickedModel = picked.toFollowedModel()
            val pickedModelFollowed = pickedModel != null && visibleFollowedModels.any {
                it.key == pickedModel.key || (pickedModel.modelId.isNotBlank() && it.modelId == pickedModel.modelId)
            }
            TvVodDetailOverlay(
                item = picked,
                detailLoading = state.detailLoading,
                detailError = state.detailError,
                activeSourceLabel = state.detailSourceName.ifBlank { state.activeSourceLabel },
                activeEpisodeUrl = activeVodEpisodeUrl ?: activeEmbedRequest?.episode?.url,
                relatedItems = picked.detailRelatedItems.ifEmpty { state.items.filter { it.id != picked.id } },
                detailAlternatives = state.detailAlternatives,
                searchingAlternatives = state.searchingAlternatives,
                resolvingEpisodeVideoId = state.resolvingEpisodeVideoId,
                resolvingEpisodeLabel = state.resolvingEpisodeLabel,
                resolvedEpisodeStreams = state.resolvedEpisodeStreams,
                resolvedEpisodeError = state.resolvedEpisodeError,
                detailPreview = state.detailPreview,
                detailPreviewLoading = state.detailPreviewLoading,
                stremioConfigureUrl = state.stremioConfigureUrl,
                onOpenStremioConfigure = { cfgUrl ->
                    webSessionModalMode = "stremio_configure"
                    webSessionModalUrl = cfgUrl
                },
                onSelectResolvedStream = { ep ->
                    val allStreams = state.resolvedEpisodeStreams.ifEmpty { listOf(ep) }
                    val idx = allStreams.indexOfFirst { it.url == ep.url }.coerceAtLeast(0)
                    if (ep.isEmbed) {
                        viewModel.coordinator.controllers.forEach { it.setPaused(true) }
                        activeEmbedRequest = VodEmbedRequest(picked, ep)
                    } else {
                        vodViewModel.closeDetail()
                        onPlayVodSession(
                            TvVodPlaybackSession(
                                item = picked,
                                serverName = state.detailSourceName.ifBlank { "Stremio" },
                                episodes = allStreams,
                                currentIndex = idx,
                                isMultiStreamMirror = allStreams.size > 1
                            )
                        )
                    }
                },
                isFavorite = profileFavorites.findMatchingFavorite(picked) != null,
                onToggleFavorite = { viewModel.toggleVodFavorite(picked) },
                isModelFollowed = pickedModelFollowed,
                onToggleFollowModel = {
                    pickedModel?.let { m ->
                        val nowLocal = viewModel.toggleVodFollowedModel(m)
                        vodViewModel.syncWebFollowAction(m, nowLocal)
                    }
                },
                onOpenModelProfile = {
                    pickedModel?.let { m ->
                        followingOnly = false
                        favoritesOnly = false
                        vodViewModel.openModelProfile(m)
                    }
                },
                onSelectTag = { tag ->
                    followingOnly = false
                    favoritesOnly = false
                    vodViewModel.selectTagFilter(tag)
                },
                onSelectActor = { actor ->
                    followingOnly = false
                    favoritesOnly = false
                    vodViewModel.selectVideoLibraryActor("", actor)
                },
                onSelectChannel = { chan ->
                    followingOnly = false
                    favoritesOnly = false
                    vodViewModel.selectVideoLibraryChannel("", chan)
                },
                accent = vodAccent,
                firstFocusRequester = detailFirstFocus,
                onPlayEpisode = { movie, serverName, serverEps, epIdx ->
                    val ep = serverEps.getOrNull(epIdx) ?: return@TvVodDetailOverlay
                    vodViewModel.resolveStremioEpisode(ep) { resolved, allStreams ->
                        if (resolved.isEmbed) {
                            viewModel.coordinator.controllers.forEach { it.setPaused(true) }
                            activeEmbedRequest = VodEmbedRequest(movie, resolved)
                        } else {
                            val playList = if (ep.isLazyStremio) allStreams else serverEps
                            val playIdx = if (ep.isLazyStremio) {
                                playList.indexOfFirst { it.url == resolved.url }.coerceAtLeast(0)
                            } else {
                                epIdx
                            }
                            vodViewModel.closeDetail()
                            onPlayVodSession(
                                TvVodPlaybackSession(
                                    item = movie,
                                    serverName = serverName,
                                    episodes = playList,
                                    currentIndex = playIdx,
                                    isMultiStreamMirror = ep.isLazyStremio && playList.size > 1
                                )
                            )
                        }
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
                isKidsProfile = isKids,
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
                onToggleAdultMark = { id, markAdult -> viewModel.setVodSourceAdultMark(id, markAdult) },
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
                            groupId = state.urlProbeResult?.suggestedGroupId.orEmpty(),
                            protocolHint = state.urlProbeResult?.protocolLabel.orEmpty()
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

        // YEAR COMBOBOX MODAL (D-PAD)
        if (showYearCombobox) {
            TvVodYearComboboxModal(
                selectedYear = state.selectedYear,
                accent = vodAccent,
                onSelectYear = { yr ->
                    favoritesOnly = false
                    vodViewModel.selectYear(yr)
                    showYearCombobox = false
                },
                onDismiss = { showYearCombobox = false }
            )
        }

        // PIMPBUNNY DYNAMIC WEB FILTER DIALOG
        if (showPimpBunnyFilterDialog && state.pimpBunnyFilter.enabled) {
            TvVodPimpBunnyFilterDialog(
                categories = state.categories,
                selectedCategoryId = state.selectedCategoryId,
                filterState = state.pimpBunnyFilter,
                accent = vodAccent,
                onSelectModelType = { mt -> vodViewModel.loadPimpBunnyModels(mt, page = 1) },
                onOpenModelSearchKeyboard = { showPbModelKeyboard = true },
                onReloadModelCategories = { vodViewModel.loadPimpBunnyModelCategoryGroups(forceRefresh = true) },
                onLoadModelsWithCategories = { slugs, mSort ->
                    vodViewModel.loadPimpBunnyModels(
                        modelType = state.pimpBunnyFilter.modelType,
                        page = 1,
                        categorySlugs = slugs,
                        modelSort = mSort
                    )
                },
                onSelectModelsPage = { p -> vodViewModel.selectPimpBunnyModelsPage(p) },
                onApply = { catId, sort, dur, mPath, mName, tSlug, tLabel, mCatSlugs, mCatLabels, mSort ->
                    favoritesOnly = false
                    followingOnly = false
                    vodViewModel.applyPimpBunnyFilters(
                        categoryId = catId,
                        sort = sort,
                        duration = dur,
                        modelPath = mPath,
                        modelName = mName,
                        tagSlug = tSlug,
                        tagLabel = tLabel,
                        modelCategorySlugs = mCatSlugs,
                        modelCategoryLabels = mCatLabels,
                        modelSort = mSort
                    )
                },
                onDismiss = { showPimpBunnyFilterDialog = false }
            )
        }

        if (showPbModelKeyboard) {
            TvVirtualKeyboardModal(
                initialText = state.pimpBunnyFilter.modelSearchQuery,
                onConfirm = { query ->
                    showPbModelKeyboard = false
                    vodViewModel.searchPimpBunnyModels(query)
                },
                onDismiss = { showPbModelKeyboard = false },
                title = "Tìm tên Model / Creator",
                placeholder = "Nhập tên model cần tìm...",
                maxLength = 48
            )
        }

        // STRIPCHAT DYNAMIC WEB FILTER DIALOG
        if (showStripchatFilterDialog && state.stripchatFilter.enabled) {
            TvVodStripchatFilterDialog(
                filterState = state.stripchatFilter,
                countries = state.countries,
                selectedCountrySlug = state.selectedCountrySlug,
                accent = vodAccent,
                onApply = { primaryTag, tagSlug, tagLabel, countrySlug, onlyHd, onlyPublic, sort ->
                    favoritesOnly = false
                    followingOnly = false
                    vodViewModel.applyStripchatFilters(
                        primaryTag = primaryTag,
                        tagSlug = tagSlug,
                        tagLabel = tagLabel,
                        countrySlug = countrySlug,
                        onlyHd = onlyHd,
                        onlyPublic = onlyPublic,
                        sort = sort
                    )
                },
                onDismiss = { showStripchatFilterDialog = false }
            )
        }

        // VIDEOAPI FACET PICKER DIALOG (D-PAD: MODEL / CHANNEL / NETWORK)
        vlFacetPickerMode?.let { mode ->
            TvVodVideoLibraryFacetDialog(
                mode = mode,
                filterState = state.videoLibraryFilter,
                accent = vodAccent,
                onSelectActor = { slug, name ->
                    favoritesOnly = false
                    if (slug.isBlank()) vodViewModel.clearVideoLibraryExtraFilter("actor")
                    else vodViewModel.selectVideoLibraryActor(slug, name)
                },
                onSelectChannel = { slug, name ->
                    favoritesOnly = false
                    if (slug.isBlank()) vodViewModel.clearVideoLibraryExtraFilter("channel")
                    else vodViewModel.selectVideoLibraryChannel(slug, name)
                },
                onSelectNetwork = { slug, name ->
                    favoritesOnly = false
                    if (slug.isBlank()) vodViewModel.clearVideoLibraryExtraFilter("network")
                    else vodViewModel.selectVideoLibraryNetwork(slug, name)
                },
                onOpenActorKeyboard = { showVlActorKeyboard = true },
                onDismiss = { vlFacetPickerMode = null }
            )
        }

        if (showVlActorKeyboard) {
            TvVirtualKeyboardModal(
                initialText = state.videoLibraryFilter.actorSearchQuery,
                onConfirm = { query ->
                    showVlActorKeyboard = false
                    vodViewModel.searchVideoLibraryActors(query)
                },
                onDismiss = { showVlActorKeyboard = false },
                title = "Tìm tên Model / Diễn viên",
                placeholder = "Nhập tên diễn viên cần tìm...",
                maxLength = 48
            )
        }

        // VIRTUAL KEYBOARD FOR MODEL SEARCH (D-PAD)
        if (showModelSearchKeyboard) {
            TvVirtualKeyboardModal(
                initialText = state.modelSearchQuery,
                onConfirm = { query ->
                    showModelSearchKeyboard = false
                    vodViewModel.searchModelsByName(query)
                },
                onDismiss = { showModelSearchKeyboard = false },
                title = "Tìm theo tên Model (LiveCamRips)",
                placeholder = "Nhập tên model cần tìm...",
                maxLength = 48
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
                placeholder = "Nhập tên phim (tiếng Việt hoặc tên gốc)...",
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
        webSessionModalUrl?.let { targetUrl ->
            val isLoginSync = webSessionModalMode == "login_sync" ||
                webSessionModalMode == "sc_login_sync" ||
                webSessionModalMode == "pb_login_sync"
            val isStripchatSync = webSessionModalMode == "sc_login_sync"
            val isPimpBunnySync = webSessionModalMode == "pb_login_sync"
            val isStremioConfigure = webSessionModalMode == "stremio_configure"
            val expectedHost = remember(targetUrl) {
                runCatching { java.net.URI(targetUrl).host.orEmpty() }.getOrDefault("")
            }
            val applyCapturedStremioManifest: (String) -> Unit = { capturedUrl ->
                webSessionModalUrl = null
                val targetSrcId = state.detail?.sourceId?.takeIf { it.isNotBlank() } ?: activeSource?.id.orEmpty()
                val targetSrc = allSources.firstOrNull { it.id == targetSrcId } ?: activeSource
                if (targetSrc != null) {
                    viewModel.updateVodSource(
                        sourceId = targetSrc.id,
                        name = targetSrc.name,
                        baseUrl = capturedUrl,
                        groupId = targetSrc.groupId,
                        protocolHint = targetSrc.protocolHint.ifBlank { "Stremio" }
                    )
                    vodViewModel.onStremioAddonConfigured(targetSrc.id, targetSrc.baseUrl, capturedUrl)
                    viewModel.showToast("Đã lưu cấu hình Addon Stremio & đang tải lại")
                } else {
                    viewModel.showToast("Không tìm thấy nguồn Addon để cập nhật")
                }
            }
            val req = remember(targetUrl, isStremioConfigure, isLoginSync) {
                val ep = VodEpisode(label = "Web", url = targetUrl, streamType = "embed", skipDefaultReferer = true)
                val item = VodItem(
                    id = "tv_lcr_session_${targetUrl.hashCode()}",
                    sourceMode = VodSourceMode.CUSTOM_MACCMS,
                    title = when {
                        isStremioConfigure -> "Cấu hình Stremio Addon"
                        isLoginSync -> "Đăng nhập tài khoản Web"
                        else -> "Xác nhận phiên truy cập"
                    },
                    posterUrl = "",
                    episodes = listOf(ep),
                    referer = targetUrl
                )
                VodEmbedRequest(item, ep)
            }
            VodEmbedPlayerOverlay(
                request = req,
                isTv = true,
                mode = VodWebMode.BROWSE_SPA,
                verifyActionLabel = when {
                    isStremioConfigure -> "✓ Lưu cấu hình"
                    isLoginSync -> "✓ Đồng bộ"
                    else -> "✓ Xong"
                },
                onStremioManifestCaptured = if (isStremioConfigure) applyCapturedStremioManifest else null,
                onVerifyDoneWithHtml = { currentUrl, pageHtml ->
                    when {
                        isStremioConfigure -> {
                            val found = VodRepository.extractConfiguredStremioManifestUrl(
                                currentUrl = currentUrl,
                                pageHtml = pageHtml,
                                expectedHost = expectedHost
                            )
                            if (found != null) {
                                applyCapturedStremioManifest(found)
                            } else {
                                webSessionModalUrl = null
                                viewModel.showToast("Chưa thấy link manifest.json đã cấu hình. Hãy đăng nhập trên web addon rồi bấm Install.")
                            }
                        }
                        isLoginSync -> {
                            webSessionModalUrl = null
                            if (isStripchatSync || isPimpBunnySync) {
                                vodViewModel.syncWebFollowedModels(
                                    capturedHtml = pageHtml,
                                    capturedPageUrl = currentUrl,
                                    onFollowingUrlFound = { viewModel.saveVodWebFollowingUrl(it) },
                                    onMerged = { sId, sUrl, models ->
                                        viewModel.mergeWebFollowedModels(sId, sUrl, models, additive = true)
                                    }
                                )
                            } else {
                                val customUrl = currentUrl.takeIf { VodLiveCamRipsAdapter.isFollowingPageUrl(it) }
                                val validSavedUrl = activeProfile.vodWebFollowingUrl.takeIf { VodLiveCamRipsAdapter.isFollowingPageUrl(it) }
                                vodViewModel.syncWebFollowedModels(
                                    customFollowingUrl = customUrl ?: validSavedUrl,
                                    capturedHtml = pageHtml,
                                    capturedPageUrl = currentUrl,
                                    onFollowingUrlFound = { viewModel.saveVodWebFollowingUrl(it) },
                                    onMerged = { sId, sUrl, models ->
                                        viewModel.mergeWebFollowedModels(sId, sUrl, models, additive = false)
                                    }
                                )
                            }
                        }
                        else -> {
                            webSessionModalUrl = null
                            vodViewModel.onSessionVerified()
                        }
                    }
                },
                onSwitchToExoPlayer = {},
                onClose = { webSessionModalUrl = null }
            )
        }

        activeEmbedRequest?.let { req ->
            VodEmbedPlayerOverlay(
                request = req,
                isTv = true,
                onSwitchToExoPlayer = { ch ->
                    activeEmbedRequest = null
                    val handler = onSwitchEmbedToExoPlayer
                    if (handler != null) handler(req, ch) else onPlayChannel(ch)
                },
                onClose = { activeEmbedRequest = null }
            )
        }
    }
}

@Composable
private fun TvVodSpaBrowserPane(
    source: VodApiSource,
    resolving: Boolean,
    accent: Color,
    modifier: Modifier = Modifier,
    onPickDetailUrl: (String) -> Unit,
    onSwitchToExoPlayer: (Channel) -> Unit,
    onClose: () -> Unit
) {
    val homeReq = remember(source.id, source.baseUrl) {
        val ep = VodEpisode(label = "Web", url = source.baseUrl, streamType = "embed", skipDefaultReferer = true)
        val item = VodItem(
            id = "spa_home_${source.id}",
            sourceMode = VodSourceMode.CUSTOM_MACCMS,
            title = source.name,
            posterUrl = "",
            episodes = listOf(ep),
            referer = source.baseUrl,
            sourceId = source.id,
            sourceName = source.name,
            sourceBaseUrl = source.baseUrl
        )
        VodEmbedRequest(item, ep)
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color.Black)
    ) {
        VodEmbedPlayerOverlay(
            request = homeReq,
            isTv = true,
            isFullscreen = false,
            modifier = Modifier.fillMaxSize(),
            mode = VodWebMode.BROWSE_SPA,
            onBrowseDetailUrlPicked = onPickDetailUrl,
            onSwitchToExoPlayer = onSwitchToExoPlayer,
            onClose = onClose
        )
        if (resolving) {
            M3Surface(
                color = Color(0xCC020617),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, accent),
                modifier = Modifier.align(Alignment.Center)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(color = accent, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    Text("Đang giải mã luồng phát...", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun TvVodBrowseSplitContent(
    modifier: Modifier = Modifier,
    isKids: Boolean,
    state: com.quangln.tv.core.vod.VodUiState,
    activeSource: com.quangln.tv.core.vod.VodApiSource?,
    allSources: List<com.quangln.tv.core.vod.VodApiSource>,
    visibleFavorites: List<VodFavorite>,
    profileFavorites: List<VodFavorite>,
    visibleFollowedModels: List<VodFollowedModel>,
    knownSourceIds: Set<String>,
    vodViewModel: VodViewModel,
    favoritesOnly: Boolean,
    followingOnly: Boolean,
    followingSelectedModelKey: String?,
    focusedPosterItem: VodItem?,
    accent: Color,
    onSelectFavoritesOnly: (Boolean) -> Unit,
    onSelectFollowingOnly: (Boolean) -> Unit,
    onSelectFollowingModelKey: (String?) -> Unit,
    onOpenWebSession: (url: String, mode: String) -> Unit,
    onResyncWeb: () -> Unit,
    onScanMoreModels: () -> Unit = {},
    onLoadMoreFeed: () -> Unit = {},
    onSelectFeedPage: (Int) -> Unit = {},
    onOpenModelSearch: () -> Unit = {},
    onClearModelSearch: () -> Unit = {},
    onClearGeneralSearchModels: () -> Unit = {},
    onLoadMoreDiscoverModels: () -> Unit = {},
    onClearModelProfile: () -> Unit = {},
    onClearTagFilter: () -> Unit = {},
    onSelectWebsite: (String?) -> Unit = {},
    savedWebFollowingUrl: String = "",
    onToggleFollowModel: (VodFollowedModel) -> Unit,
    onOpenModelProfile: (VodFollowedModel) -> Unit,
    onRetrySessionVerify: () -> Unit,
    onSelectCategory: (String) -> Unit,
    onSelectCountry: (String) -> Unit,
    onToggleVl4k: () -> Unit = {},
    onSelectVlSort: (com.quangln.tv.core.vod.VodVideoLibrarySort) -> Unit = {},
    onOpenVlFacetPicker: (String) -> Unit = {},
    onClearVlFacet: (String) -> Unit = {},
    onOpenYearCombobox: () -> Unit,
    onResetFilters: () -> Unit,
    onToggleFavorite: (VodItem) -> Unit,
    onOpenDetail: (VodItem) -> Unit,
    onFocusPoster: (VodItem) -> Unit,
    onAddPreset: (VodPresetSource) -> Unit,
    onOpenSourceManager: () -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onGoToPage: (Int) -> Unit = {}
) {
    val colors = LocalQuanglnColors.current
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        TvVodCinematicSidebar(
            categories = state.categories,
            selectedCategoryId = state.selectedCategoryId,
            favoritesCount = visibleFavorites.size,
            favoritesOnly = favoritesOnly,
            showFollowingTab = state.isHtmlNativeSource || state.stripchatFilter.enabled || state.pimpBunnyFilter.enabled,
            followingCount = visibleFollowedModels.size,
            followingOnly = followingOnly,
            onSelectFavoritesOnly = onSelectFavoritesOnly,
            onSelectFollowingOnly = onSelectFollowingOnly,
            onSelectCategory = onSelectCategory
        )

        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
            when {
                followingOnly && !isKids && (state.pimpBunnyFilter.enabled || state.stripchatFilter.enabled) -> {
                    TvVodActiveAccountFollowingPanel(
                        state = state,
                        activeSource = activeSource,
                        visibleFollowedModels = visibleFollowedModels,
                        accent = accent,
                        vodViewModel = vodViewModel,
                        onOpenWebSession = onOpenWebSession,
                        onResyncWeb = onResyncWeb,
                        onOpenModelProfile = onOpenModelProfile,
                        onOpenDetail = onOpenDetail
                    )
                }
                followingOnly && !isKids && state.isHtmlNativeSource -> {
                    TvVodFollowingPanel(
                        followedModels = visibleFollowedModels,
                        discoverModels = state.discoverModels,
                        feedItems = state.followingFeedItems,
                        selectedModelKey = followingSelectedModelKey,
                        webLoggedIn = state.webFollowLoggedIn,
                        hasSavedWebUrl = savedWebFollowingUrl.isNotBlank(),
                        webSyncing = state.webFollowSyncing,
                        webStatusNote = state.webFollowStatusNote,
                        feedLoading = state.followingFeedLoading,
                        feedError = state.followingFeedError,
                        feedPage = state.followingFeedPage,
                        feedTotalPages = state.followingFeedTotalPages,
                        feedTotalItems = state.followingFeedTotalItems,
                        selectedModelName = state.followingSelectedModelName,
                        feedHasMore = state.followingFeedHasMore,
                        feedLoadingMore = state.followingFeedLoadingMore,
                        scanningBatch = state.followingScanningBatch,
                        modelSearchQuery = state.modelSearchQuery,
                        modelSearchResults = state.modelSearchResults,
                        modelSearchLoading = state.modelSearchLoading,
                        modelSearchError = state.modelSearchError,
                        accent = accent,
                        onOpenModelSearch = onOpenModelSearch,
                        onClearModelSearch = onClearModelSearch,
                        onSelectModelKey = onSelectFollowingModelKey,
                        onOpenWebLogin = {
                            val target = state.discoveredFollowingUrl?.takeIf { VodLiveCamRipsAdapter.isFollowingPageUrl(it) }
                                ?: savedWebFollowingUrl.takeIf { VodLiveCamRipsAdapter.isFollowingPageUrl(it) }
                                ?: activeSource?.baseUrl?.trimEnd('/')?.plus("/followed")
                                ?: "https://livecamrips.to/followed"
                            onOpenWebSession(target, "login_sync")
                        },
                        onResyncWeb = onResyncWeb,
                        onScanMoreModels = onScanMoreModels,
                        onLoadMoreFeed = onLoadMoreFeed,
                        onSelectFeedPage = onSelectFeedPage,
                        onToggleFollowModel = onToggleFollowModel,
                        onOpenModelProfile = onOpenModelProfile,
                        onOpenVideoDetail = onOpenDetail
                    )
                }
                state.isHtmlNativeSource && state.sessionVerificationUrl != null && !favoritesOnly -> {
                    TvVodSessionVerifyPanel(
                        targetUrl = state.sessionVerificationUrl.orEmpty(),
                        accent = accent,
                        onOpenWebVerify = { onOpenWebSession(state.sessionVerificationUrl.orEmpty(), "verify_403") },
                        onRetry = onRetrySessionVerify
                    )
                }
                state.isHtmlNativeSource && state.selectedCategoryId == VOD_LCR_MODELS_CATEGORY_ID && !favoritesOnly && state.activeModelFilter == null && state.activeTagFilter == null && state.activeWebsiteFilter.isNullOrBlank() && state.keyword.isBlank() -> {
                    TvVodDiscoverModelsPanel(
                        models = state.discoverModels,
                        followedModels = visibleFollowedModels,
                        loading = state.discoverModelsLoading,
                        accent = accent,
                        modelSearchQuery = state.modelSearchQuery,
                        modelSearchResults = state.modelSearchResults,
                        modelSearchLoading = state.modelSearchLoading,
                        modelSearchError = state.modelSearchError,
                        hasMore = state.discoverModelsHasMore,
                        loadingMore = state.discoverModelsLoadingMore,
                        currentPage = state.discoverModelsPage,
                        onLoadMore = onLoadMoreDiscoverModels,
                        onOpenModelSearch = onOpenModelSearch,
                        onClearModelSearch = onClearModelSearch,
                        onOpenModelProfile = onOpenModelProfile,
                        onToggleFollowModel = onToggleFollowModel
                    )
                }
                favoritesOnly && !isKids -> {
                    if (visibleFavorites.isEmpty()) {
                        TvVodFavoritesEmptyPanel(
                            hiddenByAdultFilter = profileFavorites.isNotEmpty(),
                            accent = accent,
                            onExplore = { onSelectFavoritesOnly(false) }
                        )
                    } else {
                        TvVodFavoritesGridPanel(
                            visibleFavorites = visibleFavorites,
                            knownSourceIds = knownSourceIds,
                            accent = accent,
                            onOpenDetail = onOpenDetail
                        )
                    }
                }
                isKids || activeSource == null -> {
                    TvVodNoSourcePanel(
                        isKids = isKids,
                        hasDisabledSources = allSources.isNotEmpty(),
                        accent = accent,
                        onAddPreset = onAddPreset,
                        onOpenManager = onOpenSourceManager
                    )
                }
                else -> {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val heroItem = focusedPosterItem ?: state.items.firstOrNull()
                        if (heroItem != null && state.detail == null && state.items.isNotEmpty() && !state.isHtmlNativeSource) {
                            TvVodAmbientHero(
                                item = heroItem,
                                activeSourceLabel = state.activeSourceLabel,
                                isFavorite = profileFavorites.findMatchingFavorite(heroItem) != null,
                                accent = accent,
                                onOpenDetail = { onOpenDetail(heroItem) },
                                onToggleFavorite = { onToggleFavorite(heroItem) }
                            )
                        }
                        if (!state.isHtmlNativeSource) {
                            TvVodCountryFilterRibbon(
                                countries = state.countries,
                                selectedCountrySlug = state.selectedCountrySlug,
                                selectedYear = state.selectedYear,
                                hasActiveFilters = state.hasActiveFilters,
                                accent = accent,
                                onSelectCountry = onSelectCountry,
                                onOpenYearCombobox = onOpenYearCombobox,
                                onResetFilters = onResetFilters
                            )
                            TvVodExtraSourceFilterRibbons(
                                state = state,
                                activeSource = activeSource,
                                accent = accent,
                                vodViewModel = vodViewModel,
                                onOpenWebSession = onOpenWebSession,
                                onToggleVl4k = onToggleVl4k,
                                onSelectVlSort = onSelectVlSort,
                                onOpenVlFacetPicker = onOpenVlFacetPicker,
                                onClearVlFacet = onClearVlFacet
                            )
                        } else if (state.activeModelFilter != null || state.activeTagFilter != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                state.activeModelFilter?.let { mf ->
                                    val isFol = visibleFollowedModels.any { it.key == mf.key || (mf.modelId.isNotBlank() && it.modelId == mf.modelId) }
                                    TvVodModelAvatar(model = mf, accent = accent, sizeDp = 30)
                                    Text("Model: ${mf.displayName}", color = colors.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                    TvFocusButton(
                                        label = if (isFol) "✓ Đang theo dõi" else "+ Theo dõi",
                                        selected = isFol,
                                        onClick = { onToggleFollowModel(mf) }
                                    )
                                    TvFocusButton(label = "← Quay lại", onClick = onClearModelProfile)
                                }
                                state.activeTagFilter?.let { tf ->
                                    Text("Tag: #$tf", color = colors.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                    TvFocusButton(label = "× Bỏ lọc", onClick = onClearTagFilter)
                                }
                            }
                        } else if (state.keyword.isBlank()) {
                            TvVodWebsiteFilterRibbon(
                                websites = state.availableWebsites,
                                selectedWebsite = state.activeWebsiteFilter,
                                onSelectWebsite = onSelectWebsite
                            )
                        }
                        if (state.isHtmlNativeSource && state.keyword.isNotBlank() &&
                            state.generalSearchMatchedModels.isNotEmpty() && !favoritesOnly && !followingOnly
                        ) {
                            TvVodModelSearchResultsStrip(
                                query = state.keyword,
                                results = state.generalSearchMatchedModels,
                                loading = false,
                                error = null,
                                followedModels = visibleFollowedModels,
                                accent = accent,
                                clearLabel = "Đóng",
                                onOpenModelProfile = onOpenModelProfile,
                                onToggleFollowModel = onToggleFollowModel,
                                onClear = onClearGeneralSearchModels
                            )
                        }
                        when {
                            state.loading && state.items.isEmpty() -> {
                                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        CircularProgressIndicator(color = accent)
                                        Text("Đang tải kho phim...", color = colors.textSecondary, fontSize = 13.sp)
                                    }
                                }
                            }
                            state.error != null && state.items.isEmpty() -> {
                                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Text(state.error.orEmpty(), color = colors.warning, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            if (state.hasActiveFilters) {
                                                TvFocusButton(label = "Đặt lại bộ lọc", onClick = onResetFilters)
                                            }
                                            TvFocusButton(label = "Thử tải lại", onClick = onRefresh)
                                            if (!isKids) {
                                                TvFocusButton(label = "Nguồn API", onClick = onOpenSourceManager)
                                            }
                                        }
                                    }
                                }
                            }
                            state.items.isEmpty() -> {
                                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Text(
                                            text = if (state.hasActiveFilters) "Không có phim khớp bộ lọc" else "Không tìm thấy phim nào",
                                            color = colors.textPrimary,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            if (state.hasActiveFilters) {
                                                TvFocusButton(label = "Đặt lại bộ lọc", selected = true, onClick = onResetFilters)
                                            }
                                            TvFocusButton(label = "Tải lại", onClick = onRefresh)
                                        }
                                    }
                                }
                            }
                            else -> {
                                val gridState = rememberLazyGridState()
                                var lastTvPage by remember(state.activeSourceId) { mutableStateOf(state.page) }
                                LaunchedEffect(state.page, state.activeSourceId) {
                                    if (state.page > 0 && lastTvPage > 0 && state.page != lastTvPage) {
                                        gridState.scrollToItem(0)
                                    }
                                    lastTvPage = state.page
                                }
                                LazyVerticalGrid(
                                    state = gridState,
                                    columns = GridCells.Fixed(if (state.isHtmlNativeSource) 4 else 5),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    contentPadding = PaddingValues(start = 4.dp, end = 4.dp, top = 4.dp, bottom = 18.dp),
                                    modifier = Modifier.weight(1f).fillMaxWidth()
                                ) {
                                    itemsIndexed(state.items, key = { idx, item -> "${idx}_${item.id}" }) { _, item ->
                                        if (state.isHtmlNativeSource) {
                                            TvVodCamPosterCard(
                                                item = item,
                                                accent = accent,
                                                onFocused = { onFocusPoster(item) },
                                                onClick = { onOpenDetail(item) }
                                            )
                                        } else {
                                            TvVodCinematicPosterCard(
                                                item = item,
                                                accent = accent,
                                                isFavorite = profileFavorites.findMatchingFavorite(item) != null,
                                                onFocused = { onFocusPoster(item) },
                                                onClick = { onOpenDetail(item) }
                                            )
                                        }
                                    }
                                    if (!state.isMultiSourceResult && (state.pageCount > 1 || state.page > 1)) {
                                        item(span = { GridItemSpan(maxLineSpan) }) {
                                            TvVodPaginationBar(
                                                currentPage = state.page.coerceAtLeast(1),
                                                pageCount = maxOf(state.pageCount, state.page),
                                                loading = state.loading || state.loadingMore,
                                                onSelectPage = onGoToPage
                                            )
                                        }
                                    } else if (state.canLoadMore) {
                                        item(span = { GridItemSpan(maxLineSpan) }) {
                                            Box(
                                                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                TvFocusButton(
                                                    label = if (state.loadingMore) "Đang tải thêm..." else "Tải thêm trang ${state.page + 1}",
                                                    onClick = onLoadMore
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
    }
}

@Composable
private fun TvVodFavoritesGridPanel(
    visibleFavorites: List<VodFavorite>,
    knownSourceIds: Set<String>,
    accent: Color,
    onOpenDetail: (VodItem) -> Unit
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
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Phim yêu thích",
                    color = colors.textPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "${visibleFavorites.size} phim • Mới thêm trước • Đồng bộ với Mobile",
                    color = colors.textSecondary,
                    fontSize = 11.5.sp
                )
            }
            M3Surface(
                color = Color(0xFFFB7185).copy(alpha = 0.14f),
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, Color(0xFFFB7185).copy(alpha = 0.45f))
            ) {
                Text(
                    text = "♥ Mới thêm trước",
                    color = Color(0xFFFDA4AF),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(5),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(start = 4.dp, end = 4.dp, top = 4.dp, bottom = 18.dp),
            modifier = Modifier.weight(1f).fillMaxWidth()
        ) {
            itemsIndexed(
                visibleFavorites,
                key = { idx, fav -> "fav_${idx}_${fav.key}" }
            ) { _, fav ->
                val favItem = fav.toVodItem()
                TvVodCinematicPosterCard(
                    item = favItem,
                    accent = accent,
                    isFavorite = true,
                    sourceMissing = fav.isSourceMissing(knownSourceIds),
                    onClick = { onOpenDetail(favItem) }
                )
            }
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

@Composable
private fun TvVodFavoritesEmptyPanel(
    hiddenByAdultFilter: Boolean,
    accent: Color,
    onExplore: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        M3Surface(
            color = colors.surface900,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.5.dp, Color(0xFFFB7185).copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth(0.86f)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.FavoriteBorder,
                    contentDescription = null,
                    tint = Color(0xFFFB7185),
                    modifier = Modifier.size(38.dp)
                )
                Text(
                    text = if (hiddenByAdultFilter) "Phim yêu thích đang bị ẩn" else "Chưa có phim yêu thích",
                    color = colors.textPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = if (hiddenByAdultFilter) {
                        "Các phim yêu thích hiện có đang bị ẩn theo cài đặt nội dung 18+ trong Cài đặt."
                    } else {
                        "Mở trang chi tiết phim và chọn Yêu thích để lưu phim theo hồ sơ. Danh sách sẽ tự đồng bộ với Mobile."
                    },
                    color = colors.textSecondary,
                    fontSize = 12.5.sp
                )
                TvFocusButton(
                    label = "Khám phá phim",
                    selected = true,
                    onClick = onExplore
                )
            }
        }
    }
}
