package com.quangln.tv.ui.mobile

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Movie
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.quangln.tv.core.data.ProfileMode
import com.quangln.tv.core.vod.VOD_PRESET_SOURCES
import com.quangln.tv.core.vod.VOD_LCR_MODELS_CATEGORY_ID
import com.quangln.tv.core.vod.VodApiSource
import com.quangln.tv.core.vod.VodCategory
import com.quangln.tv.core.vod.VodEmbedRequest
import com.quangln.tv.core.vod.VodEpisode
import com.quangln.tv.core.vod.VodFollowedModel
import com.quangln.tv.core.vod.VodItem
import com.quangln.tv.core.vod.VodLiveCamRipsAdapter
import com.quangln.tv.core.vod.VodPresetSource
import com.quangln.tv.core.vod.VodRepository
import com.quangln.tv.core.vod.VodSourceMode
import com.quangln.tv.core.vod.VodTasteEngine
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
import com.quangln.tv.ui.shared.MobileContinueWatchingStrip
import com.quangln.tv.ui.shared.VodUpNextCountdownOverlay
import kotlinx.coroutines.delay
import com.quangln.tv.core.vod.visibleVodFollowedModels
import com.quangln.tv.ui.shared.QuanglnViewModel
import com.quangln.tv.ui.shared.VodEmbedPlayerOverlay
import com.quangln.tv.ui.shared.VodWebMode
import com.quangln.tv.ui.theme.LocalQuanglnColors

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
    val sourceWatchHistory = remember(
        visibleWatchHistory,
        allowAdultVod,
        activeSource?.id,
        activeSource?.baseUrl,
        activeSource?.name
    ) {
        VodWatchProgressRules.visibleWatchHistoryForSource(
            list = visibleWatchHistory,
            allowAdultContent = allowAdultVod,
            activeSourceId = activeSource?.id.orEmpty(),
            activeSourceBaseUrl = activeSource?.baseUrl.orEmpty(),
            activeSourceName = activeSource?.name.orEmpty()
        )
    }
    var pendingResumeWatch by remember { mutableStateOf<VodWatchProgress?>(null) }
    var upNextCountdownSec by remember { mutableStateOf<Int?>(null) }
    var upNextCancelledUrl by remember { mutableStateOf<String?>(null) }
    val visibleFollowedModels = remember(activeProfile.vodFollowedModels, allowAdultVod) {
        activeProfile.vodFollowedModels.visibleVodFollowedModels(allowAdultVod)
    }
    val sourceFollowedModels = remember(
        visibleFollowedModels,
        state.isHtmlNativeSource,
        state.stripchatFilter.enabled,
        state.pimpBunnyFilter.enabled,
        state.activeSourceId
    ) {
        when {
            state.pimpBunnyFilter.enabled -> visibleFollowedModels.filterForPimpBunnySource(state.activeSourceId)
            state.stripchatFilter.enabled -> visibleFollowedModels.filterForStripchatSource(state.activeSourceId)
            state.isHtmlNativeSource -> visibleFollowedModels.filterForLiveCamRipsSource()
            else -> emptyList()
        }
    }

    var favoritesOnly by rememberSaveable { mutableStateOf(false) }
    var followingOnly by rememberSaveable { mutableStateOf(false) }
    var followingOriginFilter by rememberSaveable { mutableStateOf("all") }
    var followingSelectedModelKey by rememberSaveable { mutableStateOf<String?>(null) }
    var webSessionModalUrl by remember { mutableStateOf<String?>(null) }
    var webSessionModalMode by remember { mutableStateOf("verify_403") }
    var searchInput by remember(state.keyword) { mutableStateOf(state.keyword) }
    var showSearchBar by remember { mutableStateOf(false) }
    var showQuickSourceSheet by remember { mutableStateOf(false) }
    var showSourceDialog by remember { mutableStateOf(false) }
    var showFilterDialog by remember { mutableStateOf(false) }
    var showSecurityDialog by remember { mutableStateOf(false) }
    var activeEpisode by remember(state.detail?.id) { mutableStateOf<VodEpisode?>(null) }
    var activeEpisodeIsExo by remember(state.detail?.id) { mutableStateOf(false) }
    var exoSwitchedFromEmbedUrl by remember(state.detail?.id) { mutableStateOf<String?>(null) }
    var failedStreamUrls by remember(state.detail?.id, state.resolvedEpisodeStreams) { mutableStateOf<Set<String>>(emptySet()) }
    var autoFailoverNotice by remember(state.detail?.id) { mutableStateOf<String?>(null) }
    val playerUiState by viewModel.playerUiState.collectAsStateWithLifecycle()
    val slot0 = playerUiState.slotStates.firstOrNull()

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

    LaunchedEffect(followingOnly, followingSelectedModelKey, followingOriginFilter, state.activeSourceId, activeProfile.vodWebFollowingUrl, state.stripchatFilter.enabled, state.pimpBunnyFilter.enabled) {
        if (followingOnly && (state.stripchatFilter.enabled || state.pimpBunnyFilter.enabled)) {
            vodViewModel.loadFollowingFeed(models = sourceFollowedModels)
        } else if (followingOnly && state.isHtmlNativeSource) {
            vodViewModel.loadFollowingFeed(
                models = sourceFollowedModels,
                filterModelId = followingSelectedModelKey,
                savedWebFollowingUrl = activeProfile.vodWebFollowingUrl,
                originFilter = followingOriginFilter,
                onModelsDiscovered = { sId, sUrl, models ->
                    viewModel.mergeWebFollowedModels(sId, sUrl, models, additive = true)
                }
            )
            if (state.discoverModels.isEmpty()) {
                vodViewModel.loadDiscoverModels(page = 1)
            }
        }
    }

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

    LaunchedEffect(
        isVodLocked,
        state.detail != null,
        showSourceDialog,
        showQuickSourceSheet,
        showFilterDialog,
        showSecurityDialog,
        webSessionModalUrl != null
    ) {
        onOverlayVisibilityChanged(
            isVodLocked ||
                state.detail != null ||
                showSourceDialog ||
                showQuickSourceSheet ||
                showFilterDialog ||
                showSecurityDialog ||
                webSessionModalUrl != null
        )
    }

    LaunchedEffect(
        slot0?.channel?.id,
        slot0?.channel?.streams?.firstOrNull()?.url,
        slot0?.streamErrorCount,
        slot0?.lastFailedStreamUrl,
        slot0?.suggestWebViewFallbackUrl,
        slot0?.isReady,
        activeEpisode?.url,
        activeEpisodeIsExo,
        exoSwitchedFromEmbedUrl
    ) {
        val ep = activeEpisode ?: return@LaunchedEffect
        val s0 = slot0 ?: return@LaunchedEffect
        if (!activeEpisodeIsExo) return@LaunchedEffect
        val switchedDirectUrl = exoSwitchedFromEmbedUrl
        val targetStreamUrl = switchedDirectUrl ?: ep.url
        val slotMatchesActive = s0.channel?.streams?.any { it.url == targetStreamUrl } == true
        if (!slotMatchesActive) return@LaunchedEffect
        val suggestedWebUrl = s0.suggestWebViewFallbackUrl
        if (!suggestedWebUrl.isNullOrBlank()) {
            viewModel.coordinator.controllers.forEach { it.setPaused(true) }
            exoSwitchedFromEmbedUrl = null
            activeEpisode = ep.copy(url = suggestedWebUrl, streamType = "embed")
            activeEpisodeIsExo = false
            autoFailoverNotice = "⚡ Luồng cần trình duyệt → đã tự mở WebView"
            return@LaunchedEffect
        }
        if (s0.isReady && s0.lastFailedStreamUrl != ep.url && s0.lastFailedStreamUrl != switchedDirectUrl && autoFailoverNotice != null) {
            kotlinx.coroutines.delay(3500L)
            autoFailoverNotice = null
            return@LaunchedEffect
        }
        val failedUrl = s0.lastFailedStreamUrl
        if (ep.isEmbed && switchedDirectUrl != null && !s0.isBuffering &&
            ((failedUrl.isNotBlank() && failedUrl == switchedDirectUrl) ||
                (s0.streamErrorCount > 0 && !s0.isReady && !s0.failoverMessage.isNullOrBlank()))
        ) {
            viewModel.coordinator.controllers.forEach { it.setPaused(true) }
            exoSwitchedFromEmbedUrl = null
            activeEpisodeIsExo = false
            autoFailoverNotice = "⚡ Luồng ExoPlayer bị chặn HTTP → đã tự chuyển về WebView"
            return@LaunchedEffect
        }
        if (failedUrl.isBlank() || failedUrl != ep.url) return@LaunchedEffect
        if (s0.channel?.id?.startsWith("vod_") != true) return@LaunchedEffect
        if (ep.url in failedStreamUrls) return@LaunchedEffect

        val nextFailed = failedStreamUrls + ep.url
        failedStreamUrls = nextFailed

        val detail = state.detail ?: return@LaunchedEffect
        val candidates = if (state.resolvedEpisodeStreams.size > 1) {
            state.resolvedEpisodeStreams
        } else {
            emptyList()
        }
        if (candidates.size <= 1) return@LaunchedEffect

        val nextCandidate = candidates.firstOrNull { !it.isEmbed && it.url !in nextFailed }
            ?: candidates.firstOrNull { it.isEmbed && it.url !in nextFailed }
        if (nextCandidate != null) {
            val nextIdx = candidates.indexOfFirst { it.url == nextCandidate.url } + 1
            autoFailoverNotice = "⚡ Luồng lỗi → tự chuyển sang #$nextIdx"
            if (nextCandidate.isEmbed) {
                viewModel.coordinator.controllers.forEach { it.setPaused(true) }
                activeEpisode = nextCandidate
                activeEpisodeIsExo = false
            } else {
                activeEpisode = nextCandidate
                activeEpisodeIsExo = true
                viewModel.selectChannel(detail.toPlaybackChannel(nextCandidate), 0)
            }
        } else {
            autoFailoverNotice = "✕ Đã thử hết ${nextFailed.size}/${candidates.size} luồng phát đều lỗi"
        }
    }

    LaunchedEffect(state.detail) {
        state.detail?.let { viewModel.updateVodFavoriteSnapshot(it) }
    }

    // Resume saved watch progress once detail episodes load
    LaunchedEffect(state.detail?.id, state.detail?.episodes?.size, pendingResumeWatch?.key) {
        val pending = pendingResumeWatch ?: return@LaunchedEffect
        val detail = state.detail ?: return@LaunchedEffect
        if (detail.id != pending.itemId || detail.episodes.isEmpty()) return@LaunchedEffect
        val idx = detail.episodes.indexOfFirst { it.url == pending.episodeUrl }
            .takeIf { it >= 0 }
            ?: pending.episodeIndex.coerceIn(0, detail.episodes.lastIndex)
        val ep = detail.episodes[idx]
        pendingResumeWatch = null
        if (ep.isEmbed) {
            activeEpisode = ep
            activeEpisodeIsExo = false
        } else {
            activeEpisode = ep
            activeEpisodeIsExo = true
            viewModel.selectChannelWithResume(detail.toPlaybackChannel(ep), pending.positionMs, 0)
            viewModel.showToast("Tiếp tục từ ${VodWatchProgress.formatClock(pending.positionMs)}")
        }
    }

    // Periodically save watch progress while playing ExoPlayer VOD
    LaunchedEffect(activeEpisodeIsExo, activeEpisode?.url, state.detail?.id) {
        val ep = activeEpisode ?: return@LaunchedEffect
        val detail = state.detail ?: return@LaunchedEffect
        if (!activeEpisodeIsExo) return@LaunchedEffect
        val epIdx = detail.episodes.indexOfFirst { it.url == ep.url }.coerceAtLeast(0)
        while (true) {
            delay(5_000L)
            val s0 = viewModel.playerUiState.value.slotStates.firstOrNull() ?: continue
            if (s0.channel?.id?.startsWith("vod_") == true && s0.durationMs > 0L) {
                viewModel.recordVodWatchProgress(
                    item = detail,
                    episodeIndex = epIdx,
                    episodeLabel = ep.label,
                    episodeUrl = ep.url,
                    positionMs = s0.positionMs,
                    durationMs = s0.durationMs
                )
            }
        }
    }

    // Auto Up Next countdown when near the end of a multi-episode series
    val upNextCandidate = remember(state.detail?.episodes, activeEpisode?.url, activeEpisodeIsExo) {
        val ep = activeEpisode
        val detail = state.detail
        if (!activeEpisodeIsExo || ep == null || detail == null) null
        else VodWatchProgressRules.computeUpNextEpisode(detail.episodes, ep.url)
    }
    LaunchedEffect(slot0?.positionMs, slot0?.durationMs, slot0?.isEnded, upNextCandidate?.second?.url, upNextCancelledUrl) {
        val ep = activeEpisode
        val cand = upNextCandidate
        if (ep == null || cand == null || upNextCancelledUrl == ep.url) {
            if (upNextCountdownSec != null) upNextCountdownSec = null
            return@LaunchedEffect
        }
        val dur = slot0?.durationMs ?: 0L
        val pos = slot0?.positionMs ?: 0L
        val nearEnd = (slot0?.isEnded == true) ||
            (dur > 30_000L && dur - pos in 0L..VodWatchProgressRules.UP_NEXT_TRIGGER_REMAINING_MS)
        if (nearEnd && upNextCountdownSec == null) {
            var left = VodWatchProgressRules.UP_NEXT_COUNTDOWN_SEC
            while (left > 0) {
                upNextCountdownSec = left
                delay(1_000L)
                left--
            }
            upNextCountdownSec = null
            val detail = state.detail ?: return@LaunchedEffect
            val nextEp = cand.second
            if (nextEp.isEmbed) {
                activeEpisode = nextEp
                activeEpisodeIsExo = false
            } else {
                activeEpisode = nextEp
                activeEpisodeIsExo = true
                viewModel.selectChannel(detail.toPlaybackChannel(nextEp), 0)
            }
        } else if (!nearEnd && upNextCountdownSec != null) {
            upNextCountdownSec = null
        }
    }

    LaunchedEffect(activeEpisode != null, state.detail != null) {
        onEmbedPlayingChanged(state.detail != null && activeEpisode != null)
    }

    LaunchedEffect(state.stremioSubtitles, activeEpisodeIsExo, activeEpisode?.url) {
        if (activeEpisodeIsExo && state.stremioSubtitles.isNotEmpty()) {
            viewModel.attachVodStremioSubtitles(state.stremioSubtitles)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            stopExoIfVodPlaying()
            activeEpisode = null
            activeEpisodeIsExo = false
            onEmbedPlayingChanged(false)
            onOverlayVisibilityChanged(false)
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

    val displayItems = remember(state.items, state.capabilityFilter, sourceWatchHistory) {
        VodTasteEngine.applyCapabilityFilter(state.items, state.capabilityFilter, sourceWatchHistory)
    }
    var useDetailedGrid by rememberSaveable { mutableStateOf(false) }
    val showHero = !favoritesOnly && !followingOnly && !state.isHtmlNativeSource && displayItems.isNotEmpty() && state.keyword.isBlank() && !showSearchBar && state.error == null
    val showDiscoveryFeed = showHero && !state.hasActiveFilters && state.selectedCategoryId == "all" && state.page <= 1 && displayItems.size >= 4
    val effectiveGridCols = when {
        state.isHtmlNativeSource -> if (isTablet) 3 else 2
        useDetailedGrid -> if (isTablet) 3 else 2
        else -> gridCols
    }
    val heroItems = remember(displayItems, showHero) {
        if (showHero) displayItems.take(5) else emptyList()
    }
    val chunkedGridRows = remember(displayItems, effectiveGridCols) {
        displayItems.chunked(effectiveGridCols)
    }
    val favoriteGridRows = remember(visibleFavorites, gridCols) {
        visibleFavorites.chunked(gridCols)
    }
    val selectedCategoryName = remember(
        state.categories,
        state.selectedCategoryId,
        state.selectedCountrySlug,
        state.selectedYear,
        state.countries,
        state.keyword,
        state.activeModelFilter,
        state.activeTagFilter,
        state.activeWebsiteFilter,
        favoritesOnly,
        visibleFavorites.size
    ) {
        when {
            favoritesOnly -> "Phim yêu thích (${visibleFavorites.size})"
            state.keyword.isNotBlank() -> "Kết quả tìm \"${state.keyword}\""
            state.activeModelFilter != null -> "Model: ${state.activeModelFilter?.displayName}"
            !state.activeTagFilter.isNullOrBlank() -> "Tag #${state.activeTagFilter}"
            !state.activeWebsiteFilter.isNullOrBlank() -> "Nền tảng: ${state.activeWebsiteFilter}"
            else -> {
                val baseCat = state.categories.firstOrNull { it.id == state.selectedCategoryId }?.name ?: "Danh sách phim"
                val countryPart = if (state.selectedCountrySlug != "all") state.selectedCountryLabel else ""
                val yearPart = if (state.selectedYear != "all") state.selectedYear else ""
                listOf(baseCat, countryPart, yearPart).filter { it.isNotBlank() }.joinToString(" • ")
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background950)
    ) {
        val isShowingSpaBrowser = !favoritesOnly && state.isWebSpaMode && activeSource != null && state.detail == null
        Column(modifier = Modifier.fillMaxSize()) {
            if (!showHero && !isShowingSpaBrowser) {
                MobileVodCompactTopBar(
                    isKids = isKids,
                    sourceLabel = state.activeSourceLabel,
                    vodLockEnabled = settings.vodLockEnabled,
                    showSearchBar = showSearchBar || state.keyword.isNotEmpty(),
                    searchInput = searchInput,
                    keyword = state.keyword,
                    accent = vodAccent,
                    onSearchInputChange = { searchInput = it },
                    onSubmitSearch = { favoritesOnly = false; vodViewModel.submitSearch(searchInput) },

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

            if (isShowingSpaBrowser) {
                activeSource?.let { spaSource ->
                    MobileVodSpaBrowserPane(
                        source = spaSource,
                        resolving = state.resolvingWebSpa,
                        accent = vodAccent,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(bottom = 86.dp + navBarBottom),
                        onSwitchSource = { showQuickSourceSheet = true },
                        onOpenSourceManager = { showSourceDialog = true },
                        onOpenSecurity = { showSecurityDialog = true },
                        onPickDetailUrl = { detailUrl ->
                            vodViewModel.openWebSpaDetail(spaSource, detailUrl) { item, ep ->
                                vodViewModel.showResolvedDetail(item, spaSource.name)
                                if (ep.isEmbed) {
                                    viewModel.coordinator.controllers.forEach { it.setPaused(true) }
                                    activeEpisode = ep
                                    activeEpisodeIsExo = false
                                } else {
                                    activeEpisode = ep
                                    activeEpisodeIsExo = true
                                    viewModel.selectChannel(item.toPlaybackChannel(ep), 0)
                                }
                            }
                        },
                        onSwitchToExoPlayer = { ch ->
                            val directUrl = ch.streams.firstOrNull()?.url.orEmpty()
                            val ep = VodEpisode(label = "HLS Direct", url = directUrl, streamType = ch.streams.firstOrNull()?.type ?: "hls")
                            val item = VodItem(
                                id = ch.id.removePrefix("vod_"),
                                sourceMode = VodSourceMode.CUSTOM_MACCMS,
                                title = ch.name,
                                posterUrl = "",
                                episodes = listOf(ep),
                                sourceId = spaSource.id,
                                sourceName = spaSource.name,
                                sourceBaseUrl = spaSource.baseUrl
                            )
                            vodViewModel.showResolvedDetail(item, spaSource.name)
                            activeEpisode = ep
                            activeEpisodeIsExo = true
                            viewModel.selectChannel(ch, 0)
                        },
                        onClose = { showQuickSourceSheet = true }
                    )
                }
            } else {
            val vodListState = rememberLazyListState()
            var lastScrolledPage by remember(state.activeSourceId) { mutableStateOf(state.page) }
            LaunchedEffect(state.page, state.activeSourceId) {
                if (state.page > 0 && lastScrolledPage > 0 && state.page != lastScrolledPage) {
                    vodListState.scrollToItem(0)
                }
                lastScrolledPage = state.page
            }
            LazyColumn(
                state = vodListState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(bottom = 108.dp + navBarBottom),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (showHero) {
                    item(key = "vod_hero") {
                        MobileVodCinematicHeroCarousel(
                            items = heroItems,
                            isTablet = isTablet,
                            accent = vodAccent,
                            isFavorite = { profileFavorites.findMatchingFavorite(it) != null },
                            onToggleFavorite = { viewModel.toggleVodFavorite(it) },
                            onSelectItem = { vodViewModel.openDetail(it) }
                        )
                    }
                }

                if (!favoritesOnly && !followingOnly && state.keyword.isBlank() && sourceWatchHistory.isNotEmpty()) {
                    item(key = "vod_continue_watching") {
                        MobileContinueWatchingStrip(
                            items = sourceWatchHistory,
                            accent = vodAccent,
                            onResume = { entry ->
                                pendingResumeWatch = entry
                                vodViewModel.openDetail(entry.toVodItem())
                            },
                            onRemove = { entry ->
                                viewModel.removeVodWatchProgress(entry.key)
                            }
                        )
                    }
                }

                if (!isKids && !favoritesOnly && !showHero && activeSource != null) {
                    item(key = "vod_sources") {
                        MobileVodQuickSourcePill(
                            activeSource = activeSource,
                            health = state.healthMap[activeSource.id],
                            totalCount = state.total,
                            sourceCount = allSources.size,
                            accent = vodAccent,
                            onOpenQuickSheet = { showQuickSourceSheet = true },
                            onOpenManager = { showSourceDialog = true }
                        )
                    }
                }

                if (!favoritesOnly) {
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
                }

                if (!isKids) {
                    item(key = "vod_precision_filter_bar") {
                        MobileVodPrecisionFilterBar(
                            state = state,
                            vodViewModel = vodViewModel,
                            favoritesOnly = favoritesOnly,
                            followingOnly = followingOnly,
                            favoritesCount = visibleFavorites.size,
                            followingCount = sourceFollowedModels.size,
                            showFollowingTab = state.isHtmlNativeSource || state.stripchatFilter.enabled || state.pimpBunnyFilter.enabled,
                            accent = vodAccent,
                            onSelectExplore = {
                                favoritesOnly = false
                                followingOnly = false
                            },
                            onSelectFavorites = {
                                favoritesOnly = true
                                followingOnly = false
                                showSearchBar = false
                            },
                            onSelectFollowing = {
                                followingOnly = true
                                favoritesOnly = false
                                showSearchBar = false
                            },
                            onOpenFullFilter = { showFilterDialog = true },
                            onOpenWebSync = {
                                when {
                                    state.pimpBunnyFilter.enabled -> {
                                        val origin = VodPimpBunnyAdapter.normalizeSiteRoot(activeSource?.baseUrl.orEmpty())
                                        webSessionModalMode = "pb_login_sync"
                                        webSessionModalUrl = "$origin/?login"
                                    }
                                    state.stripchatFilter.enabled -> {
                                        val origin = VodStripchatAdapter.normalizeSiteRoot(activeSource?.baseUrl.orEmpty())
                                        webSessionModalMode = "sc_login_sync"
                                        webSessionModalUrl = "$origin/favorites"
                                    }
                                }
                            },
                            onPinCurrentFilter = { viewModel.pinVodFilterShelf(vodViewModel.buildCurrentPinnedShelf()) }
                        )
                    }
                }

                if (!isKids && !favoritesOnly && !followingOnly && state.isHtmlNativeSource && activeSource != null) {
                    if (state.activeModelFilter == null && state.activeTagFilter == null && state.keyword.isBlank()) {
                        item(key = "lcr_websites") {
                            MobileVodWebsiteFilterStrip(
                                websites = state.availableWebsites,
                                selectedWebsite = state.activeWebsiteFilter,
                                accent = vodAccent,
                                onSelectWebsite = { site -> vodViewModel.selectWebsiteFilter(site) }
                            )
                        }
                    }
                    state.activeModelFilter?.let { mf ->
                        val isFol = visibleFollowedModels.any { it.key == mf.key || (mf.modelId.isNotBlank() && it.modelId == mf.modelId) }
                        item(key = "lcr_model_banner") {
                            MobileVodModelProfileBanner(
                                model = mf,
                                isFollowed = isFol,
                                accent = vodAccent,
                                onToggleFollow = {
                                    val nowLocal = viewModel.toggleVodFollowedModel(mf)
                                    vodViewModel.syncWebFollowAction(mf, nowLocal)
                                },
                                onBack = { vodViewModel.clearModelProfile() }
                            )
                        }
                    }
                    state.activeTagFilter?.let { tf ->
                        item(key = "lcr_tag_banner") {
                            MobileVodTagFilterBanner(
                                tag = tf,
                                accent = vodAccent,
                                onClear = { vodViewModel.clearTagFilter() }
                            )
                        }
                    }
                }

                if (!isKids && !favoritesOnly && !followingOnly && (showDiscoveryFeed || activeProfile.vodPinnedShelves.isNotEmpty())) {
                    mobileVodDiscoveryItems(
                        showFullDiscovery = showDiscoveryFeed,
                        pinnedShelves = activeProfile.vodPinnedShelves,
                        catalog = displayItems,
                        categories = state.categories,
                        favorites = profileFavorites,
                        watchHistory = sourceWatchHistory,
                        followedModels = sourceFollowedModels,
                        accent = vodAccent,
                        isFavorite = { profileFavorites.findMatchingFavorite(it) != null },
                        onToggleFavorite = { viewModel.toggleVodFavorite(it) },
                        onSelectItem = { vodViewModel.openDetail(it) },
                        onSelectCategory = { vodViewModel.selectCategory(it) },
                        onApplyPinnedShelf = { vodViewModel.applyPinnedFilterShelf(it) },
                        onRemovePinnedShelf = { viewModel.removeVodPinnedFilterShelf(it) },
                        onSelectPortraitEntity = { entity ->
                            when {
                                entity.followedModel != null && (state.isHtmlNativeSource || state.pimpBunnyFilter.enabled || state.stripchatFilter.enabled) -> {
                                    vodViewModel.openModelProfile(entity.followedModel)
                                }
                                entity.kind == "actor" && state.videoLibraryFilter.enabled -> {
                                    vodViewModel.selectVideoLibraryActor("", entity.slug)
                                }
                                entity.kind == "channel" && state.videoLibraryFilter.enabled -> {
                                    vodViewModel.selectVideoLibraryChannel("", entity.slug)
                                }
                                else -> vodViewModel.selectTagFilter(entity.slug)
                            }
                        }
                    )
                }

                if (!favoritesOnly && !followingOnly && state.isHtmlNativeSource &&
                    state.keyword.isNotBlank() && state.generalSearchMatchedModels.isNotEmpty()
                ) {
                    item(key = "lcr_search_models_box") {
                        Box(modifier = Modifier.padding(horizontal = 14.dp)) {
                            MobileVodModelSearchResultsBox(
                                query = state.keyword,
                                results = state.generalSearchMatchedModels,
                                error = null,
                                followedModels = visibleFollowedModels,
                                accent = vodAccent,
                                onOpenModel = { vodViewModel.openModelProfile(it) },
                                onToggleFollow = { dm ->
                                    val nowLocal = viewModel.toggleVodFollowedModel(dm)
                                    vodViewModel.syncWebFollowAction(dm, nowLocal)
                                },
                                onClear = { vodViewModel.clearGeneralSearchMatchedModels() }
                            )
                        }
                    }
                }

                when {
                    followingOnly && !isKids && state.pimpBunnyFilter.enabled -> {
                        item(key = "pb_following_panel") {
                            MobileVodPimpBunnyAccountPanel(
                                followedModels = sourceFollowedModels,
                                feedItems = state.followingFeedItems,
                                filterState = state.pimpBunnyFilter,
                                webLoggedIn = state.webFollowLoggedIn,
                                webSyncing = state.webFollowSyncing,
                                webStatusNote = state.webFollowStatusNote,
                                feedLoading = state.followingFeedLoading,
                                feedError = state.followingFeedError,
                                isTablet = isTablet,
                                accent = vodAccent,
                                onOpenWebLogin = {
                                    val origin = VodPimpBunnyAdapter.normalizeSiteRoot(activeSource?.baseUrl.orEmpty())
                                    webSessionModalMode = "pb_login_sync"
                                    webSessionModalUrl = "$origin/?login"
                                },
                                onResyncWeb = {
                                    vodViewModel.syncWebFollowedModels(
                                        onFollowingUrlFound = { viewModel.saveVodWebFollowingUrl(it) },
                                        onMerged = { sId, sUrl, models ->
                                            viewModel.mergeWebFollowedModels(sId, sUrl, models, additive = true)
                                        }
                                    )
                                },
                                onSelectAccountTab = { tab ->
                                    vodViewModel.selectPimpBunnyAccountTab(tab, sourceFollowedModels)
                                },
                                onOpenModelVideos = { m ->
                                    followingOnly = false
                                    favoritesOnly = false
                                    vodViewModel.openModelProfile(m)
                                },
                                onRefreshFeed = { vodViewModel.loadFollowingFeed(models = sourceFollowedModels) },
                                onOpenVideoDetail = { vodViewModel.openDetail(it) }
                            )
                        }
                    }
                    followingOnly && !isKids && state.stripchatFilter.enabled -> {
                        item(key = "sc_following_panel") {
                            MobileVodStripchatFollowingPanel(
                                followedModels = sourceFollowedModels,
                                feedItems = state.followingFeedItems,
                                accountUsername = state.stripchatFilter.accountUsername,
                                webLoggedIn = state.webFollowLoggedIn,
                                webSyncing = state.webFollowSyncing,
                                webStatusNote = state.webFollowStatusNote,
                                feedLoading = state.followingFeedLoading,
                                feedError = state.followingFeedError,
                                isTablet = isTablet,
                                accent = vodAccent,
                                onOpenWebLogin = {
                                    val origin = VodStripchatAdapter.normalizeSiteRoot(activeSource?.baseUrl.orEmpty())
                                    webSessionModalMode = "sc_login_sync"
                                    webSessionModalUrl = "$origin/favorites"
                                },
                                onResyncWeb = {
                                    vodViewModel.syncWebFollowedModels(
                                        onFollowingUrlFound = { viewModel.saveVodWebFollowingUrl(it) },
                                        onMerged = { sId, sUrl, models ->
                                            viewModel.mergeWebFollowedModels(sId, sUrl, models, additive = false)
                                        }
                                    )
                                },
                                onRefreshFeed = {
                                    vodViewModel.loadFollowingFeed(models = sourceFollowedModels)
                                },
                                onToggleFollowModel = { dm ->
                                    viewModel.toggleVodFollowedModel(dm)
                                    vodViewModel.loadFollowingFeed(models = sourceFollowedModels.filterNot { it.key == dm.key })
                                },
                                onOpenLiveRoom = { vodViewModel.openDetail(it) }
                            )
                        }
                    }
                    followingOnly && !isKids && state.isHtmlNativeSource -> {
                        item(key = "lcr_following_panel") {
                            MobileVodFollowingPanel(
                                followedModels = visibleFollowedModels,
                                discoverModels = state.discoverModels,
                                feedItems = state.followingFeedItems,
                                selectedModelId = followingSelectedModelKey,
                                originFilter = followingOriginFilter,
                                webLoggedIn = state.webFollowLoggedIn,
                                hasSavedWebUrl = activeProfile.vodWebFollowingUrl.isNotBlank(),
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
                                accent = vodAccent,
                                onSearchModel = { q -> vodViewModel.searchModelsByName(q) },
                                onClearModelSearch = { vodViewModel.clearModelSearch() },
                                onSelectModelId = { followingSelectedModelKey = it },
                                onSelectOriginFilter = { followingOriginFilter = it },
                                onOpenWebLogin = {
                                    webSessionModalMode = "login_sync"
                                    webSessionModalUrl = state.discoveredFollowingUrl?.takeIf { VodLiveCamRipsAdapter.isFollowingPageUrl(it) }
                                        ?: activeProfile.vodWebFollowingUrl.takeIf { VodLiveCamRipsAdapter.isFollowingPageUrl(it) }
                                        ?: activeSource?.baseUrl?.trimEnd('/')?.plus("/followed")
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
                                onRefreshFeed = {
                                    vodViewModel.loadFollowingFeed(
                                        models = visibleFollowedModels,
                                        filterModelId = followingSelectedModelKey,
                                        savedWebFollowingUrl = activeProfile.vodWebFollowingUrl,
                                        originFilter = followingOriginFilter,
                                        onModelsDiscovered = { sId, sUrl, models ->
                                            viewModel.mergeWebFollowedModels(sId, sUrl, models, additive = true)
                                        }
                                    )
                                },
                                onToggleFollowModel = { dm ->
                                    val nowLocal = viewModel.toggleVodFollowedModel(dm)
                                    vodViewModel.syncWebFollowAction(dm, nowLocal)
                                },
                                onOpenModelProfile = { dm ->
                                    followingOnly = false
                                    vodViewModel.openModelProfile(dm)
                                },
                                onOpenVideoDetail = { vodViewModel.openDetail(it) }
                            )
                        }
                    }
                    state.isHtmlNativeSource && state.sessionVerificationUrl != null && !favoritesOnly -> {
                        item(key = "lcr_session_verify") {
                            MobileVodSessionVerifyCard(
                                targetUrl = state.sessionVerificationUrl.orEmpty(),
                                accent = vodAccent,
                                onOpenWebVerify = {
                                    webSessionModalMode = "verify_403"
                                    webSessionModalUrl = state.sessionVerificationUrl
                                },
                                onRetry = { vodViewModel.onSessionVerified() }
                            )
                        }
                    }
                    state.isHtmlNativeSource && state.selectedCategoryId == VOD_LCR_MODELS_CATEGORY_ID && !favoritesOnly && state.activeModelFilter == null && state.activeTagFilter == null && state.activeWebsiteFilter.isNullOrBlank() && state.keyword.isBlank() -> {
                        item(key = "lcr_models_search_bar") {
                            var dmQuery by remember(state.modelSearchQuery) { mutableStateOf(state.modelSearchQuery) }
                            Column(
                                modifier = Modifier.padding(horizontal = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                MobileVodModelSearchBar(
                                    query = dmQuery,
                                    loading = state.modelSearchLoading,
                                    accent = vodAccent,
                                    onQueryChange = { dmQuery = it },
                                    onSubmit = { vodViewModel.searchModelsByName(dmQuery) },
                                    onClear = {
                                        dmQuery = ""
                                        vodViewModel.clearModelSearch()
                                    }
                                )
                                if (state.modelSearchResults.isNotEmpty() || state.modelSearchError != null) {
                                    MobileVodModelSearchResultsBox(
                                        query = state.modelSearchQuery.ifBlank { dmQuery },
                                        results = state.modelSearchResults,
                                        error = state.modelSearchError,
                                        followedModels = visibleFollowedModels,
                                        accent = vodAccent,
                                        onOpenModel = { vodViewModel.openModelProfile(it) },
                                        onToggleFollow = { dm ->
                                            val nowLocal = viewModel.toggleVodFollowedModel(dm)
                                            vodViewModel.syncWebFollowAction(dm, nowLocal)
                                        },
                                        onClear = {
                                            dmQuery = ""
                                            vodViewModel.clearModelSearch()
                                        }
                                    )
                                }
                            }
                        }
                        if (state.discoverModelsLoading && state.discoverModels.isEmpty()) {
                            item(key = "lcr_models_loading") {
                                Box(modifier = Modifier.fillMaxWidth().height(220.dp), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator(color = vodAccent)
                                }
                            }
                        } else if (state.discoverModels.isEmpty()) {
                            item(key = "lcr_models_empty") {
                                Surface(
                                    color = colors.surface900,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, colors.borderSubtle),
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = "Chưa tải được danh sách model.",
                                            color = colors.textSecondary,
                                            fontSize = 12.5.sp
                                        )
                                        OutlinedButton(
                                            onClick = { vodViewModel.loadDiscoverModels(page = 1) },
                                            shape = RoundedCornerShape(10.dp)
                                        ) {
                                            Text("Thử lại", color = vodAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        } else {
                            items(state.discoverModels, key = { "dm_${it.key}" }) { dm ->
                                val isFol = visibleFollowedModels.any { it.key == dm.key || (dm.modelId.isNotBlank() && it.modelId == dm.modelId) }
                                Box(modifier = Modifier.padding(horizontal = 14.dp)) {
                                    MobileVodModelRowCard(
                                        model = dm,
                                        isFollowed = isFol,
                                        accent = vodAccent,
                                        onOpen = { vodViewModel.openModelProfile(dm) },
                                        onToggleFollow = {
                                            val nowLocal = viewModel.toggleVodFollowedModel(dm)
                                            vodViewModel.syncWebFollowAction(dm, nowLocal)
                                        }
                                    )
                                }
                            }
                            if (state.discoverModelsHasMore) {
                                item(key = "lcr_models_load_more") {
                                    Box(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        OutlinedButton(
                                            onClick = { vodViewModel.loadMoreDiscoverModels() },
                                            enabled = !state.discoverModelsLoadingMore,
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            if (state.discoverModelsLoadingMore) {
                                                CircularProgressIndicator(color = vodAccent, modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                                Spacer(Modifier.width(8.dp))
                                                Text(
                                                    "Đang tải trang ${state.discoverModelsPage + 1}...",
                                                    color = colors.textPrimary,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            } else {
                                                Text(
                                                    "Tải thêm trang ${state.discoverModelsPage + 1}",
                                                    color = vodAccent,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    favoritesOnly && !isKids -> {
                        if (visibleFavorites.isEmpty()) {
                            item(key = "vod_fav_empty") {
                                MobileVodFavoritesEmptyCard(
                                    hiddenByAdultFilter = profileFavorites.isNotEmpty() && visibleFavorites.isEmpty(),
                                    accent = vodAccent,
                                    onExplore = { favoritesOnly = false }
                                )
                            }
                        } else {
                            item(key = "vod_grid_header") {
                                MobileVodGridHeader(
                                    title = selectedCategoryName,
                                    trailing = "Mới thêm trước",
                                    accent = vodAccent,
                                    icon = Icons.Rounded.Favorite,
                                    iconTint = Color(0xFFFB7185),
                                    trailingColor = Color(0xFFFDA4AF)
                                )
                            }
                            itemsIndexed(
                                items = favoriteGridRows,
                                key = { rIdx, row -> "fav_row_${rIdx}_${row.firstOrNull()?.key.orEmpty()}" }
                            ) { _, rowFavorites ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp),
                                    horizontalArrangement = Arrangement.spacedBy(9.dp)
                                ) {
                                    rowFavorites.forEach { fav ->
                                        val favItem = fav.toVodItem()
                                        MobileVodCinematicPosterCard(
                                            item = favItem,
                                            accent = vodAccent,
                                            modifier = Modifier.weight(1f),
                                            isFavorite = true,
                                            sourceMissing = fav.isSourceMissing(knownSourceIds),
                                            onToggleFavorite = { viewModel.toggleVodFavorite(favItem) },
                                            onClick = { vodViewModel.openDetail(favItem) }
                                        )
                                    }
                                    repeat(gridCols - rowFavorites.size) {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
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
                    displayItems.isEmpty() -> {
                        item(key = "vod_empty") {
                            Box(
                                modifier = Modifier.fillMaxWidth().height(260.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Rounded.Movie, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(36.dp))
                                    Text(
                                        text = if (state.hasActiveFilters) "Không có phim khớp bộ lọc" else "Không tìm thấy phim phù hợp",
                                        color = colors.textPrimary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (state.hasActiveFilters) {
                                            OutlinedButton(onClick = { vodViewModel.resetFilters() }) {
                                                Text("Đặt lại bộ lọc", color = vodAccent)
                                            }
                                        }
                                        OutlinedButton(onClick = { vodViewModel.refresh() }) {
                                            Text("Tải lại", color = if (state.hasActiveFilters) colors.textPrimary else vodAccent)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    else -> {
                        val hasPagedResults = !state.isMultiSourceResult && (state.pageCount > 1 || state.page > 1)
                        if (state.pimpBunnyFilter.enabled &&
                            state.pimpBunnyFilter.selectedModelCategorySlugs.isNotEmpty() &&
                            state.pimpBunnyFilter.selectedModelPath.isBlank() &&
                            state.pimpBunnyFilter.models.isNotEmpty()
                        ) {
                            item(key = "vod_pb_matched_models") {
                                val selLabels = state.pimpBunnyFilter.selectedModelCategorySlugs.map {
                                    state.pimpBunnyFilter.selectedModelCategoryLabels[it] ?: it
                                }
                                MobileVodPimpBunnyMatchedModelsStrip(
                                    models = state.pimpBunnyFilter.models,
                                    selectedLabels = selLabels,
                                    accent = vodAccent,
                                    onSelectModel = { m ->
                                        val path = m.category.ifBlank { "/models/${m.slug}/" }
                                        vodViewModel.selectPimpBunnyModel(path, m.displayName)
                                    },
                                    onClearFilter = { vodViewModel.clearPimpBunnyExtraFilter("model_categories") }
                                )
                            }
                        }
                        item(key = "vod_grid_header") {
                            MobileVodCatalogGridHeader(
                                title = selectedCategoryName,
                                trailing = if (hasPagedResults) {
                                    "Trang ${state.page}/${maxOf(state.pageCount, state.page)} • ${displayItems.size} phim"
                                } else {
                                    "${displayItems.size} phim"
                                },
                                showDensityToggle = !state.isHtmlNativeSource,
                                useDetailedGrid = useDetailedGrid,
                                accent = vodAccent,
                                onToggleDensity = { useDetailedGrid = !useDetailedGrid }
                            )
                        }

                        itemsIndexed(
                            items = chunkedGridRows,
                            key = { rIdx, row -> "row_${rIdx}_${row.firstOrNull()?.id.orEmpty()}" }
                        ) { rIdx, rowItems ->
                            if (!hasPagedResults && rIdx >= chunkedGridRows.size - 2 && state.canLoadMore) {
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
                                    if (state.isHtmlNativeSource) {
                                        MobileVodCamPosterCard(
                                            item = item,
                                            accent = vodAccent,
                                            modifier = Modifier.weight(1f),
                                            onClick = { vodViewModel.openDetail(item) }
                                        )
                                    } else if (useDetailedGrid) {
                                        val isFav = profileFavorites.findMatchingFavorite(item) != null
                                        MobileVodDetailedPosterCard(
                                            item = item,
                                            accent = vodAccent,
                                            isFavorite = isFav,
                                            modifier = Modifier.weight(1f),
                                            onToggleFavorite = { viewModel.toggleVodFavorite(item) },
                                            onClick = { vodViewModel.openDetail(item) }
                                        )
                                    } else {
                                        val isFav = profileFavorites.findMatchingFavorite(item) != null
                                        MobileVodCinematicPosterCard(
                                            item = item,
                                            accent = vodAccent,
                                            modifier = Modifier.weight(1f),
                                            isFavorite = isFav,
                                            onToggleFavorite = { viewModel.toggleVodFavorite(item) },
                                            onClick = { vodViewModel.openDetail(item) }
                                        )
                                    }
                                }
                                repeat(effectiveGridCols - rowItems.size) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }

                        if (hasPagedResults) {
                            item(key = "vod_pagination_bar") {
                                MobileVodPaginationBar(
                                    currentPage = state.page.coerceAtLeast(1),
                                    pageCount = maxOf(state.pageCount, state.page),
                                    itemCount = state.items.size,
                                    loading = state.loading || state.loadingMore,
                                    accent = vodAccent,
                                    onSelectPage = { targetPage -> vodViewModel.goToPage(targetPage) }
                                )
                            }
                        } else if (state.loadingMore) {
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
        }

        if (showHero) {
            MobileVodGlassTopBar(
                isKids = isKids,
                activeSource = activeSource,
                health = activeSource?.let { state.healthMap[it.id] },
                sourceCount = allSources.size,
                vodLockEnabled = settings.vodLockEnabled,
                accent = vodAccent,
                onOpenQuickSource = { showQuickSourceSheet = true },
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
        val previewContext = LocalContext.current
        var pendingSeekMs by remember(picked.id, activeEpisode?.url) { mutableStateOf<Long?>(null) }
        val firstPreviewEp = picked.episodes.firstOrNull { !it.isLazyStremio && it.url.isNotBlank() }
        LaunchedEffect(picked.id, firstPreviewEp?.url, activeEpisode?.url) {
            viewModel.setVodSubtitleMovieContext(
                title = picked.title,
                category = picked.categoryName,
                area = picked.area,
                overview = picked.description
            )
            if (activeEpisode == null && firstPreviewEp != null) {
                vodViewModel.loadDetailPreview(previewContext, picked, firstPreviewEp)
            }
        }
        LaunchedEffect(pendingSeekMs, slot0?.isReady, slot0?.durationMs, activeEpisodeIsExo) {
            val targetMs = pendingSeekMs ?: return@LaunchedEffect
            if (activeEpisodeIsExo && slot0?.isReady == true && slot0.durationMs > 0L) {
                viewModel.coordinator.controllers.firstOrNull()?.seekToPositionMs(targetMs)
                pendingSeekMs = null
            }
        }
        val pickedModel = picked.toFollowedModel()
        val pickedModelFollowed = pickedModel != null && visibleFollowedModels.any {
            it.key == pickedModel.key || (pickedModel.modelId.isNotBlank() && it.modelId == pickedModel.modelId)
        }
        MobileVodDetailScreen(
            viewModel = viewModel,
            item = picked,
            detailLoading = state.detailLoading,
            detailError = state.detailError,
            activeSourceLabel = state.detailSourceName.ifBlank { state.activeSourceLabel },
            relatedItems = picked.detailRelatedItems.ifEmpty { state.items.filter { it.id != picked.id } },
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
            isLandscape = isLandscape,
            isEmbedFullscreen = isEmbedFullscreen,
            activeEpisode = activeEpisode,
            activeEpisodeIsExo = activeEpisodeIsExo,
            detailAlternatives = state.detailAlternatives,
            searchingAlternatives = state.searchingAlternatives,
            resolvingEpisodeVideoId = state.resolvingEpisodeVideoId,
            resolvingEpisodeLabel = state.resolvingEpisodeLabel,
            resolvedEpisodeStreams = state.resolvedEpisodeStreams,
            resolvedEpisodeError = state.resolvedEpisodeError,
            failedStreamUrls = failedStreamUrls,
            autoFailoverNotice = autoFailoverNotice,
            detailPreview = state.detailPreview,
            detailPreviewLoading = state.detailPreviewLoading,
            stremioConfigureUrl = state.stremioConfigureUrl,
            onOpenStremioConfigure = { cfgUrl ->
                webSessionModalMode = "stremio_configure"
                webSessionModalUrl = cfgUrl
            },
            onRetryActiveEpisode = {
                val ep = activeEpisode ?: return@MobileVodDetailScreen
                failedStreamUrls = failedStreamUrls - ep.url
                autoFailoverNotice = null
                if (ep.stremioVideoId.isNotBlank()) {
                    vodViewModel.resolveStremioEpisode(ep.copy(url = "")) { resolved, _ ->
                        if (resolved.isEmbed) {
                            viewModel.coordinator.controllers.forEach { it.setPaused(true) }
                            activeEpisode = resolved
                            activeEpisodeIsExo = false
                        } else {
                            activeEpisode = resolved
                            activeEpisodeIsExo = true
                            viewModel.selectChannel(picked.toPlaybackChannel(resolved), 0)
                        }
                    }
                } else {
                    viewModel.selectChannel(picked.toPlaybackChannel(ep), 0)
                }
            },
            onOpenActiveInWebView = {
                val ep = activeEpisode ?: return@MobileVodDetailScreen
                if (ep.url.isBlank()) return@MobileVodDetailScreen
                viewModel.coordinator.controllers.forEach { it.setPaused(true) }
                exoSwitchedFromEmbedUrl = null
                activeEpisode = ep.copy(streamType = "embed")
                activeEpisodeIsExo = false
            },
            onSelectResolvedStream = { ep ->
                exoSwitchedFromEmbedUrl = null
                failedStreamUrls = failedStreamUrls - ep.url
                autoFailoverNotice = null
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
            onSwitchAlternative = { alt ->
                if (activeEpisodeIsExo) stopExoIfVodPlaying()
                exoSwitchedFromEmbedUrl = null
                activeEpisode = null
                activeEpisodeIsExo = false
                failedStreamUrls = emptySet()
                autoFailoverNotice = null
                onSetVodFullscreen(false, true)
                vodViewModel.switchDetailToAlternative(alt)
            },
            onSetVodFullscreen = onSetVodFullscreen,
            onRotateVodOrientation = onRotateVodOrientation,
            onPlayEpisode = { ep ->
                exoSwitchedFromEmbedUrl = null
                failedStreamUrls = emptySet()
                autoFailoverNotice = null
                vodViewModel.resolveStremioEpisode(ep) { resolved, _ ->
                    if (resolved.isEmbed) {
                        viewModel.coordinator.controllers.forEach { it.setPaused(true) }
                        activeEpisode = resolved
                        activeEpisodeIsExo = false
                    } else {
                        activeEpisode = resolved
                        activeEpisodeIsExo = true
                        viewModel.selectChannel(picked.toPlaybackChannel(resolved), 0)
                    }
                }
            },
            onPlayEpisodeAt = { ep, seekMs ->
                pendingSeekMs = seekMs.takeIf { it > 0L }
                exoSwitchedFromEmbedUrl = null
                failedStreamUrls = emptySet()
                autoFailoverNotice = null
                vodViewModel.resolveStremioEpisode(ep) { resolved, _ ->
                    if (resolved.isEmbed) {
                        pendingSeekMs = null
                        viewModel.coordinator.controllers.forEach { it.setPaused(true) }
                        activeEpisode = resolved
                        activeEpisodeIsExo = false
                    } else {
                        activeEpisode = resolved
                        activeEpisodeIsExo = true
                        viewModel.selectChannel(picked.toPlaybackChannel(resolved), 0)
                    }
                }
            },
            onStopPlayback = {
                if (activeEpisodeIsExo) stopExoIfVodPlaying()
                exoSwitchedFromEmbedUrl = null
                activeEpisode = null
                activeEpisodeIsExo = false
                failedStreamUrls = emptySet()
                autoFailoverNotice = null
                onSetVodFullscreen(false, true)
            },
            onSwitchEmbedToExoPlayer = { ch ->
                exoSwitchedFromEmbedUrl = ch.streams.firstOrNull()?.url
                activeEpisodeIsExo = true
                viewModel.selectChannel(ch, 0)
            },
            onSelectRelated = { rel ->
                if (activeEpisodeIsExo) stopExoIfVodPlaying()
                exoSwitchedFromEmbedUrl = null
                activeEpisode = null
                activeEpisodeIsExo = false
                failedStreamUrls = emptySet()
                autoFailoverNotice = null
                onSetVodFullscreen(false, true)
                vodViewModel.openDetail(rel)
            },
            onReloadDetail = {
                if (activeEpisode != null && slot0?.isReady != true) {
                    if (activeEpisodeIsExo) stopExoIfVodPlaying()
                    exoSwitchedFromEmbedUrl = null
                    activeEpisode = null
                    activeEpisodeIsExo = false
                }
                failedStreamUrls = emptySet()
                autoFailoverNotice = null
                vodViewModel.openDetail(picked)
            },
            onBack = {
                if (activeEpisodeIsExo) stopExoIfVodPlaying()
                exoSwitchedFromEmbedUrl = null
                activeEpisode = null
                activeEpisodeIsExo = false
                failedStreamUrls = emptySet()
                autoFailoverNotice = null
                onSetVodFullscreen(false, true)
                vodViewModel.closeDetail()
            }
        )
        val curUpNextSec = upNextCountdownSec
        val curUpNextCand = upNextCandidate
        if (curUpNextSec != null && curUpNextCand != null && activeEpisodeIsExo) {
            Box(modifier = Modifier.fillMaxSize()) {
                VodUpNextCountdownOverlay(
                    nextEpisodeLabel = curUpNextCand.second.label,
                    secondsRemaining = curUpNextSec,
                    accent = vodAccent,
                    isTv = false,
                    onPlayNow = {
                        upNextCountdownSec = null
                        val nextEp = curUpNextCand.second
                        if (nextEp.isEmbed) {
                            activeEpisode = nextEp
                            activeEpisodeIsExo = false
                        } else {
                            activeEpisode = nextEp
                            activeEpisodeIsExo = true
                            viewModel.selectChannel(picked.toPlaybackChannel(nextEp), 0)
                        }
                    },
                    onCancel = {
                        upNextCancelledUrl = activeEpisode?.url
                        upNextCountdownSec = null
                    },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 10.dp, bottom = 20.dp)
                )
            }
        }
    }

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
        MobileVodWebSessionModal(
            title = when {
                isStremioConfigure -> "Cấu hình Stremio Addon"
                isLoginSync -> "Đăng nhập tài khoản Web"
                else -> "Xác nhận phiên truy cập"
            },
            url = targetUrl,
            verifyActionLabel = when {
                isStremioConfigure -> "✓ Lưu cấu hình"
                isLoginSync -> "✓ Đồng bộ"
                else -> "✓ Xong"
            },
            onStremioManifestCaptured = if (isStremioConfigure) applyCapturedStremioManifest else null,
            onDone = { currentUrl, pageHtml ->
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
                            viewModel.showToast("Chưa thấy link manifest.json đã cấu hình. Hãy đăng nhập trên web addon rồi bấm Install / copy link.")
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
            onClose = { webSessionModalUrl = null }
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
            isKidsProfile = isKids,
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

    if (showFilterDialog && state.pimpBunnyFilter.enabled) {
        MobileVodPimpBunnyFilterModal(
            categories = state.categories,
            selectedCategoryId = state.selectedCategoryId,
            filterState = state.pimpBunnyFilter,
            accent = vodAccent,
            onSelectModelType = { mt -> vodViewModel.loadPimpBunnyModels(mt, page = 1) },
            onSearchModelQueryChange = { q -> vodViewModel.searchPimpBunnyModels(q) },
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
            capabilityFilter = state.capabilityFilter,
            sourceId = state.activeSourceId,
            sourceName = state.activeSourceName,
            onApplyCapability = { vodViewModel.updateCapabilityFilter(it) },
            onPinShelf = { viewModel.pinVodFilterShelf(it) },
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
            onDismiss = { showFilterDialog = false }
        )
    } else if (showFilterDialog && state.stripchatFilter.enabled) {
        MobileVodStripchatFilterModal(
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
            onDismiss = { showFilterDialog = false }
        )
    } else if (showFilterDialog) {
        MobileVodProFilterSheet(
            categories = state.categories,
            countries = state.countries,
            selectedCategoryId = state.selectedCategoryId,
            selectedCountrySlug = state.selectedCountrySlug,
            selectedYear = state.selectedYear,
            capabilityFilter = state.capabilityFilter,
            matchedCount = displayItems.size,
            totalLoaded = state.items.size,
            sourceId = state.activeSourceId,
            sourceName = state.activeSourceName,
            accent = vodAccent,
            videoLibraryFilter = state.videoLibraryFilter,
            onSearchActorQueryChange = { q -> vodViewModel.searchVideoLibraryActors(q) },
            onApplyCapability = { vodViewModel.updateCapabilityFilter(it) },
            onPinShelf = { viewModel.pinVodFilterShelf(it) },
            onApplyVideoLibrary = { catId, countrySlug, year, only4k, sort, actorSlug, actorName, chanSlug, chanName, netSlug, netName ->
                favoritesOnly = false
                vodViewModel.applyVideoLibraryFilters(
                    categoryId = catId,
                    countrySlug = countrySlug,
                    year = year,
                    only4k = only4k,
                    sort = sort,
                    actorSlug = actorSlug,
                    actorName = actorName,
                    channelSlug = chanSlug,
                    channelName = chanName,
                    networkSlug = netSlug,
                    networkName = netName
                )
                showFilterDialog = false
            },
            onApply = { catId, countrySlug, year ->
                favoritesOnly = false
                vodViewModel.applyFilters(catId, countrySlug, year)
                showFilterDialog = false
            },
            onDismiss = { showFilterDialog = false }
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
private fun MobileVodSpaBrowserPane(
    source: VodApiSource,
    resolving: Boolean,
    accent: Color,
    modifier: Modifier = Modifier,
    onSwitchSource: () -> Unit,
    onOpenSourceManager: () -> Unit,
    onOpenSecurity: () -> Unit,
    onPickDetailUrl: (String) -> Unit,
    onSwitchToExoPlayer: (com.quangln.tv.core.data.Channel) -> Unit,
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
    Box(modifier = modifier) {
        VodEmbedPlayerOverlay(
            request = homeReq,
            isTv = false,
            isFullscreen = false,
            modifier = Modifier.fillMaxSize(),
            mode = VodWebMode.BROWSE_SPA,
            applyBrowseStatusBarPadding = true,
            onBrowseDetailUrlPicked = onPickDetailUrl,
            onBrowseSwitchSource = onSwitchSource,
            onBrowseOpenSourceManager = onOpenSourceManager,
            onBrowseOpenSecurity = onOpenSecurity,
            onSwitchToExoPlayer = onSwitchToExoPlayer,
            onClose = onClose
        )
        if (resolving) {
            Surface(
                color = Color(0xCC020617),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, accent),
                modifier = Modifier.align(Alignment.Center)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(color = accent, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Text("Đang giải mã luồng phát...", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                }
            }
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
                placeholder = { Text("Tìm phim (tiếng Việt hoặc tên gốc)...", fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) },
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
private fun MobileVodCategoryStrip(
    categories: List<VodCategory>,
    selectedCategoryId: String,
    accent: Color,
    favoritesCount: Int = 0,
    favoritesSelected: Boolean = false,
    showFollowingTab: Boolean = false,
    followingCount: Int = 0,
    followingSelected: Boolean = false,
    onSelectFavorites: () -> Unit = {},
    onSelectFollowing: () -> Unit = {},
    onSelectCategory: (String) -> Unit
) {
    val colors = LocalQuanglnColors.current
    Box(modifier = Modifier.fillMaxWidth()) {
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            contentPadding = PaddingValues(start = 14.dp, end = 30.dp)
        ) {
            if (showFollowingTab) {
                item(key = "cat_following_special") {
                    Surface(
                        onClick = onSelectFollowing,
                        color = if (followingSelected) colors.selectedChipBg else accent.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(
                            1.dp,
                            if (followingSelected) colors.selectedChipBg else accent.copy(alpha = 0.48f)
                        )
                    ) {
                        Text(
                            text = "Đã theo dõi ($followingCount)",
                            color = if (followingSelected) colors.selectedChipText else colors.textPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }
            item(key = "cat_favorites_special") {
                Surface(
                    onClick = onSelectFavorites,
                    color = if (favoritesSelected) colors.selectedChipBg else Color(0xFFFB7185).copy(alpha = 0.13f),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(
                        1.dp,
                        if (favoritesSelected) colors.selectedChipBg else Color(0xFFFB7185).copy(alpha = 0.48f)
                    )
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = if (favoritesSelected) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = null,
                            tint = if (favoritesSelected) Color(0xFFF43F5E) else Color(0xFFFB7185),
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Yêu thích ($favoritesCount)",
                            color = if (favoritesSelected) colors.selectedChipText else Color(0xFFFFE4E6),
                            fontSize = 12.sp,
                            fontWeight = if (favoritesSelected) FontWeight.Bold else FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
            items(categories, key = { it.id }) { cat ->
                val selected = !favoritesSelected && !followingSelected && cat.id == selectedCategoryId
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
private fun MobileVodGridHeader(
    title: String,
    trailing: String,
    accent: Color,
    icon: ImageVector,
    iconTint: Color = accent,
    trailingColor: Color = accent
) {
    val colors = LocalQuanglnColors.current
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
            Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(18.dp))
            Text(
                text = title,
                color = colors.textPrimary,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            text = trailing,
            color = trailingColor,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun MobileVodFavoritesEmptyCard(
    hiddenByAdultFilter: Boolean,
    accent: Color,
    onExplore: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(320.dp)
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFFFB7185).copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.FavoriteBorder,
                    contentDescription = null,
                    tint = Color(0xFFFB7185),
                    modifier = Modifier.size(30.dp)
                )
            }
            Text(
                text = if (hiddenByAdultFilter) "Phim yêu thích đang bị ẩn" else "Chưa có phim yêu thích",
                color = colors.textPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center
            )
            Text(
                text = if (hiddenByAdultFilter) {
                    "Các phim yêu thích hiện có đang bị ẩn theo cài đặt nội dung 18+ trong Cài đặt."
                } else {
                    "Nhấn ♥ trên poster hoặc trong trang chi tiết phim để lưu phim yêu thích theo hồ sơ."
                },
                color = colors.textSecondary,
                fontSize = 12.5.sp,
                textAlign = TextAlign.Center,
                lineHeight = 18.sp
            )
            OutlinedButton(
                onClick = onExplore,
                border = BorderStroke(1.dp, accent.copy(alpha = 0.65f)),
                shape = RoundedCornerShape(999.dp)
            ) {
                Text("Khám phá phim", color = accent, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun MobileVodRecommendedRail(
    items: List<VodItem>,
    accent: Color,
    isFavorite: (VodItem) -> Boolean = { false },
    onToggleFavorite: (VodItem) -> Unit = {},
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
                MobileVodCinematicPosterCard(
                    item = item,
                    accent = accent,
                    modifier = Modifier.width(112.dp),
                    isFavorite = isFavorite(item),
                    onToggleFavorite = { onToggleFavorite(item) },
                    onClick = { onSelectItem(item) }
                )
            }
        }
    }
}

private val VOD_KEYPAD_SUB_LABELS = mapOf(
    "2" to "ABC",
    "3" to "DEF",
    "4" to "GHI",
    "5" to "JKL",
    "6" to "MNO",
    "7" to "PQRS",
    "8" to "TUV",
    "9" to "WXYZ"
)

@Composable
private fun MobileVodLockGate(
    accent: Color,
    onUnlock: (String) -> Boolean,
    onBack: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    val haptics = LocalHapticFeedback.current
    var pin by remember { mutableStateOf("") }
    var isError by remember { mutableStateOf(false) }
    var errorShakeTick by remember { mutableIntStateOf(0) }
    val shakeX = remember { Animatable(0f) }

    LaunchedEffect(errorShakeTick) {
        if (errorShakeTick == 0) return@LaunchedEffect
        val offsets = listOf(-14f, 14f, -10f, 10f, -5f, 5f, 0f)
        for (target in offsets) {
            shakeX.animateTo(target, animationSpec = tween(durationMillis = 42))
        }
    }

    fun appendDigit(d: String) {
        if (pin.length >= 6) return
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        isError = false
        val next = pin + d
        pin = next
        if (next.length == 6) {
            if (!onUnlock(next)) {
                isError = true
                errorShakeTick++
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                pin = ""
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background950)
    ) {
        // Cinema Vault Spotlight ambient radial glow
        Canvas(modifier = Modifier.fillMaxSize()) {
            val topAlpha = if (!colors.isDark) 0.14f else 0.22f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(accent.copy(alpha = topAlpha), Color.Transparent),
                    center = Offset(size.width * 0.5f, size.height * 0.14f),
                    radius = size.width * 0.78f
                ),
                center = Offset(size.width * 0.5f, size.height * 0.14f),
                radius = size.width * 0.78f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(accent.copy(alpha = 0.08f), Color.Transparent),
                    center = Offset(size.width * 0.85f, size.height * 0.86f),
                    radius = size.width * 0.62f
                ),
                center = Offset(size.width * 0.85f, size.height * 0.86f),
                radius = size.width * 0.62f
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Bar: Back pill + RIÊNG TƯ badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = onBack,
                    color = colors.surface900,
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, colors.borderSubtle)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Quay lại Trang chủ",
                            tint = colors.textPrimary,
                            modifier = Modifier.size(17.dp)
                        )
                        Text(
                            text = "Trang chủ",
                            color = colors.textPrimary,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                Surface(
                    color = accent.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.36f))
                ) {
                    Text(
                        text = "● RIÊNG TƯ",
                        color = accent,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.6.sp,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            // Center P1 Vault Emblem + Title + 6 Glowing Orbs
            Column(
                modifier = Modifier
                    .widthIn(max = 308.dp)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(84.dp)
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawCircle(
                            color = accent.copy(alpha = 0.45f),
                            style = Stroke(
                                width = 1.5.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 9f), 0f)
                            )
                        )
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(58.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    listOf(accent.copy(alpha = 0.26f), colors.surface900)
                                )
                            )
                            .border(1.4.dp, accent.copy(alpha = 0.65f), CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = "Kho Phim Riêng Tư",
                        color = colors.textPrimary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Nhập mã PIN 6 chữ số để mở khóa",
                        color = colors.textSecondary,
                        fontSize = 12.5.sp,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(Modifier.height(4.dp))

                // 6 minimalist glowing cinema orbs with horizontal shake on wrong PIN
                Row(
                    modifier = Modifier
                        .height(28.dp)
                        .offset { IntOffset(shakeX.value.roundToInt(), 0) },
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(6) { idx ->
                        val filled = idx < pin.length
                        val active = idx == pin.length && !isError
                        val targetSize = when {
                            filled -> 15.dp
                            active -> 14.dp
                            else -> 11.dp
                        }
                        val orbSize by animateDpAsState(
                            targetValue = targetSize,
                            animationSpec = tween(durationMillis = 140),
                            label = "vod_orb_$idx"
                        )
                        val orbColor = when {
                            isError -> colors.danger
                            filled || active -> accent
                            else -> colors.textSecondary.copy(alpha = 0.42f)
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.size(24.dp)
                        ) {
                            if (filled) {
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .background(orbColor.copy(alpha = 0.22f))
                                )
                                Box(
                                    modifier = Modifier
                                        .size(orbSize)
                                        .clip(CircleShape)
                                        .background(orbColor)
                                )
                            } else {
                                if (active) {
                                    Box(
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clip(CircleShape)
                                            .background(accent.copy(alpha = 0.16f))
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(orbSize)
                                        .border(
                                            width = if (active || isError) 1.8.dp else 1.6.dp,
                                            color = orbColor,
                                            shape = CircleShape
                                        )
                                )
                            }
                        }
                    }
                }

                // Fixed-height status line (no default PIN hint shown on lock screen)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(22.dp),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        isError -> Text(
                            text = "Mật khẩu không đúng, vui lòng thử lại",
                            color = colors.danger,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        pin.isNotEmpty() -> Text(
                            text = "Đã nhập ${pin.length}/6 • Tự mở khi đủ",
                            color = colors.textSecondary,
                            fontSize = 11.5.sp
                        )
                    }
                }
            }

            // Bottom Circular Frosted-Glass Tactile Keypad
            MobileVodP1Keypad(
                hasInput = pin.isNotEmpty(),
                onDigit = { appendDigit(it) },
                onClear = {
                    isError = false
                    pin = ""
                },
                onBackspace = {
                    isError = false
                    pin = pin.dropLast(1)
                },
                modifier = Modifier.padding(bottom = 26.dp)
            )
        }
    }
}

@Composable
private fun MobileVodP1Keypad(
    hasInput: Boolean,
    onDigit: (String) -> Unit,
    onClear: () -> Unit,
    onBackspace: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalQuanglnColors.current
    val rows = remember {
        listOf(
            listOf("1", "2", "3"),
            listOf("4", "5", "6"),
            listOf("7", "8", "9"),
            listOf("CLEAR", "0", "BACK")
        )
    }
    Column(
        modifier = modifier
            .widthIn(max = 264.dp)
            .fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        rows.forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                row.forEach { key ->
                    val isClear = key == "CLEAR"
                    val isBack = key == "BACK"
                    val isSpecial = isClear || isBack
                    val enabled = !isSpecial || hasInput
                    Surface(
                        onClick = {
                            when (key) {
                                "CLEAR" -> onClear()
                                "BACK" -> onBackspace()
                                else -> onDigit(key)
                            }
                        },
                        enabled = enabled,
                        color = when {
                            isSpecial -> Color.Transparent
                            !colors.isDark -> colors.surface900
                            else -> colors.surface900.copy(alpha = 0.88f)
                        },
                        shape = CircleShape,
                        border = if (isSpecial) null else BorderStroke(1.dp, colors.borderSubtle),
                        modifier = Modifier.size(64.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            when {
                                isClear -> Text(
                                    text = "Xóa",
                                    color = if (enabled) colors.textSecondary else colors.textSecondary.copy(alpha = 0.32f),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                                isBack -> Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Backspace,
                                    contentDescription = "Xóa 1 số",
                                    tint = if (enabled) colors.textPrimary else colors.textSecondary.copy(alpha = 0.32f),
                                    modifier = Modifier.size(22.dp)
                                )
                                else -> {
                                    val sub = VOD_KEYPAD_SUB_LABELS[key].orEmpty()
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = key,
                                            color = colors.textPrimary,
                                            fontSize = 22.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            lineHeight = 23.sp
                                        )
                                        if (sub.isNotEmpty()) {
                                            Text(
                                                text = sub,
                                                color = colors.textSecondary.copy(alpha = 0.72f),
                                                fontSize = 8.5.sp,
                                                fontWeight = FontWeight.Medium,
                                                letterSpacing = 1.sp,
                                                lineHeight = 10.sp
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
