package com.quangln.tv.ui.tv

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface as M3Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Surface as TvSurface
import com.quangln.tv.BuildConfig
import com.quangln.tv.core.data.Channel
import com.quangln.tv.core.data.ChannelHealth
import com.quangln.tv.core.data.EpgProgram
import com.quangln.tv.core.data.KidsLockReason
import com.quangln.tv.core.data.UserSettings
import com.quangln.tv.core.data.WeatherInfo
import com.quangln.tv.core.network.NetworkProfile
import com.quangln.tv.core.network.OtaDownloadState
import com.quangln.tv.core.network.UpdateCheckResult
import com.quangln.tv.core.player.SlotPlaybackState
import com.quangln.tv.core.player.formatMediaTime
import com.quangln.tv.core.player.formatPlaybackSpeed
import com.quangln.tv.core.vod.VodViewModel
import com.quangln.tv.ui.shared.ChannelLogoBadge
import com.quangln.tv.ui.shared.EpgProgressBar
import com.quangln.tv.ui.shared.LivePulseDot
import com.quangln.tv.ui.shared.LiveTvVietsubCaptionOverlay
import com.quangln.tv.ui.shared.LunarCalendarUtil
import com.quangln.tv.ui.shared.QuanglnViewModel
import com.quangln.tv.core.vod.VodEmbedRequest
import com.quangln.tv.core.vod.VodWatchProgress
import com.quangln.tv.core.vod.VodWatchProgressRules
import com.quangln.tv.ui.shared.VodUpNextCountdownOverlay
import com.quangln.tv.ui.shared.VideoSlotSurface
import com.quangln.tv.ui.shared.VodEmbedPlayerOverlay
import com.quangln.tv.ui.shared.VodSubtitleCaptionBar
import com.quangln.tv.ui.theme.LocalQuanglnColors
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class TvOverlayMode {
    PROFILE_PICKER,
    HOME,
    NONE,
    MINI_DRAWER,
    CHANNEL_DRAWER,
    FOOTBALL_HUB,
    QUICK_MENU,
    SETTINGS_OVERLAY,
    VOD
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun TvRootScreen(
    viewModel: QuanglnViewModel,
    externalKeyTrigger: Pair<Int, Long>? = null,
    windowFocusToken: Int = 0,
    onLaunchVoiceSearch: () -> Unit = {},
    onLaunchVoiceInput: (String, (String) -> Unit) -> Unit = { _, _ -> },
    getVodViewModel: () -> VodViewModel = { VodViewModel() },
    onRequestExitApp: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    val playerState by viewModel.playerUiState.collectAsStateWithLifecycle()
    val allChannels by viewModel.allChannels.collectAsStateWithLifecycle()
    val filteredChannels by viewModel.filteredChannels.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val networkProfile by viewModel.networkProfile.collectAsStateWithLifecycle()
    val selectedGroup by viewModel.selectedGroup.collectAsStateWithLifecycle()
    val showNerds by viewModel.showNerds.collectAsStateWithLifecycle()
    val toastMsg by viewModel.toastMessage.collectAsStateWithLifecycle()
    val pendingLocked by viewModel.pendingLockedChannel.collectAsStateWithLifecycle()
    val liveWeather by viewModel.liveWeather.collectAsStateWithLifecycle()
    val sleepRemaining by viewModel.sleepRemainingSeconds.collectAsStateWithLifecycle()
    val hasSelectedProfileThisSession by viewModel.hasSelectedProfileThisSession.collectAsStateWithLifecycle()
    val channelHealthMap by viewModel.channelHealthMap.collectAsStateWithLifecycle()
    val kidsLockReason by viewModel.kidsLockReason.collectAsStateWithLifecycle()
    val activeProfile by viewModel.activeProfile.collectAsStateWithLifecycle()
    val epgTimeline by viewModel.epgTimeline.collectAsStateWithLifecycle()
    val updateCheckResult by viewModel.updateCheckResult.collectAsStateWithLifecycle()
    val otaDownload by viewModel.otaDownloadState.collectAsStateWithLifecycle()
    val updatePromptDismissed by viewModel.updatePromptDismissed.collectAsStateWithLifecycle()
    val vodSubState by viewModel.vodSubtitleState.collectAsStateWithLifecycle()
    val liveSubState by viewModel.liveTvVietsubState.collectAsStateWithLifecycle()

    val lockedProfile = remember(settings.lockedProfileId, settings.profiles) {
        settings.lockedProfileId.takeIf { it.isNotBlank() }
            ?.let { lid -> settings.profiles.firstOrNull { it.id == lid } }
    }
    var overlayMode by remember {
        mutableStateOf(
            if (settings.askProfileOnLaunch && !hasSelectedProfileThisSession && lockedProfile == null) {
                TvOverlayMode.PROFILE_PICKER
            } else {
                TvOverlayMode.HOME
            }
        )
    }
    LaunchedEffect(lockedProfile?.id) {
        val lp = lockedProfile ?: return@LaunchedEffect
        if (settings.activeProfileId != lp.id) {
            viewModel.selectProfile(lp, lp.pin.ifBlank { null })
        }
        if (overlayMode == TvOverlayMode.PROFILE_PICKER) {
            overlayMode = TvOverlayMode.HOME
        }
    }
    var miniEpgNowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(overlayMode) {
        if (overlayMode == TvOverlayMode.MINI_DRAWER) {
            miniEpgNowMs = System.currentTimeMillis()
            while (true) {
                delay(30_000L)
                miniEpgNowMs = System.currentTimeMillis()
            }
        }
    }
    var showChannelOsd by remember { mutableStateOf(true) }
    var numericBuffer by remember { mutableStateOf("") }
    var returnOverlayMode by remember { mutableStateOf(TvOverlayMode.HOME) }
    var profileBackInterceptor by remember { mutableStateOf<(() -> Boolean)?>(null) }
    var vodBackInterceptor by remember { mutableStateOf<(() -> Boolean)?>(null) }

    val activeSlotState = playerState.slotStates.firstOrNull() ?: SlotPlaybackState(0)
    val activeController = viewModel.coordinator.controllers.first()
    val activeChannel = activeSlotState.channel
    val isVodPlayback = activeSlotState.isVodPlayback
    val activeQualityCap = remember(settings.channelQualityCaps, activeChannel?.id) {
        viewModel.getChannelQualityCap(activeChannel?.id)
    }

    var vodActionHint by remember { mutableStateOf<String?>(null) }
    var vodHudInteractionTick by remember { mutableIntStateOf(0) }
    var activeVodSession by remember { mutableStateOf<TvVodPlaybackSession?>(null) }
    var lastSwitchedEmbedRequest by remember { mutableStateOf<VodEmbedRequest?>(null) }
    var lastSwitchedDirectUrl by remember { mutableStateOf<String?>(null) }
    var tvFallbackEmbedRequest by remember { mutableStateOf<VodEmbedRequest?>(null) }
    var failedVodStreamUrls by remember(activeVodSession?.item?.id, activeVodSession?.serverName, activeVodSession?.isMultiStreamMirror) {
        mutableStateOf<Set<String>>(emptySet())
    }
    var showVodEpisodePicker by remember { mutableStateOf(false) }
    var showVodQualityPicker by remember { mutableStateOf(false) }
    var showVodSubtitleModal by remember { mutableStateOf(false) }
    var showLiveVietsubModal by remember { mutableStateOf(false) }

    val playVodSessionAt: (TvVodPlaybackSession, Int) -> Unit = { session, idx ->
        val ep = session.episodes.getOrNull(idx)
        if (ep != null) {
            val resumeMs = if (idx == session.currentIndex) session.resumePositionMs else 0L
            activeVodSession = session.copy(currentIndex = idx, resumePositionMs = 0L)
            showVodEpisodePicker = false
            showVodQualityPicker = false
            if (resumeMs > 1_000L) {
                viewModel.selectChannelWithResume(session.item.toPlaybackChannel(ep), resumeMs, 0)
            } else {
                viewModel.selectChannel(session.item.toPlaybackChannel(ep))
            }
            overlayMode = TvOverlayMode.NONE
            showChannelOsd = true
            vodHudInteractionTick++
            vodActionHint = "▶ ${ep.label.substringAfter("] ").trim()}"
        }
    }
    var tvUpNextSec by remember { mutableStateOf<Int?>(null) }
    var tvUpNextCancelledUrl by remember { mutableStateOf<String?>(null) }

    val rootFocusRequester = remember { FocusRequester() }
    val vodPlayPauseFocus = remember { FocusRequester() }
    val miniDrawerFirstFocus = remember { FocusRequester() }
    val drawerFirstFocus = remember { FocusRequester() }
    val menuFirstFocus = remember { FocusRequester() }

    LaunchedEffect(viewModel) {
        runCatching { viewModel.startTvCompanionServer() }
        viewModel.setCompanionNavigator { cmd ->
            val hasActive = viewModel.playerUiState.value.slotStates.firstOrNull()?.channel != null
            when (cmd) {
                "play_fullscreen" -> {
                    overlayMode = TvOverlayMode.NONE
                    showChannelOsd = true
                }
                "open_home" -> overlayMode = TvOverlayMode.HOME
                "open_guide" -> {
                    returnOverlayMode = if (hasActive) TvOverlayMode.NONE else TvOverlayMode.HOME
                    overlayMode = TvOverlayMode.CHANNEL_DRAWER
                }
                "open_settings" -> {
                    returnOverlayMode = if (hasActive) TvOverlayMode.NONE else TvOverlayMode.HOME
                    overlayMode = TvOverlayMode.SETTINGS_OVERLAY
                }
            }
        }
    }

    LaunchedEffect(vodActionHint) {
        if (vodActionHint != null) {
            delay(2000)
            vodActionHint = null
        }
    }

    LaunchedEffect(activeVodSession?.item?.id, activeVodSession?.currentIndex, isVodPlayback) {
        val sess = activeVodSession ?: return@LaunchedEffect
        val ep = sess.episodes.getOrNull(sess.currentIndex) ?: return@LaunchedEffect
        if (!isVodPlayback) return@LaunchedEffect
        while (true) {
            delay(5_000L)
            val s0 = viewModel.playerUiState.value.slotStates.firstOrNull() ?: continue
            if (s0.channel?.id?.startsWith("vod_") == true && s0.durationMs > 0L) {
                viewModel.recordVodWatchProgress(
                    item = sess.item,
                    episodeIndex = sess.currentIndex,
                    episodeLabel = ep.label,
                    episodeUrl = ep.url,
                    positionMs = s0.positionMs,
                    durationMs = s0.durationMs
                )
            }
        }
    }

    val tvUpNextPair = remember(activeVodSession?.episodes, activeVodSession?.currentIndex) {
        val sess = activeVodSession ?: return@remember null
        val curEp = sess.episodes.getOrNull(sess.currentIndex) ?: return@remember null
        VodWatchProgressRules.computeUpNextEpisode(sess.episodes, curEp.url)
    }
    LaunchedEffect(activeSlotState.positionMs, activeSlotState.durationMs, activeSlotState.isEnded, tvUpNextPair?.second?.url, tvUpNextCancelledUrl, isVodPlayback) {
        val sess = activeVodSession
        val curEp = sess?.episodes?.getOrNull(sess.currentIndex)
        val cand = tvUpNextPair
        if (!isVodPlayback || sess == null || curEp == null || cand == null || tvUpNextCancelledUrl == curEp.url) {
            if (tvUpNextSec != null) tvUpNextSec = null
            return@LaunchedEffect
        }
        val dur = activeSlotState.durationMs
        val pos = activeSlotState.positionMs
        val nearEnd = activeSlotState.isEnded || (dur > 30_000L && dur - pos in 0L..VodWatchProgressRules.UP_NEXT_TRIGGER_REMAINING_MS)
        if (nearEnd && tvUpNextSec == null) {
            var left = VodWatchProgressRules.UP_NEXT_COUNTDOWN_SEC
            while (left > 0) {
                tvUpNextSec = left
                delay(1_000L)
                left--
            }
            tvUpNextSec = null
            playVodSessionAt(sess, cand.first)
        } else if (!nearEnd && tvUpNextSec != null) {
            tvUpNextSec = null
        }
    }

    LaunchedEffect(activeSlotState.streamErrorCount, activeSlotState.lastFailedStreamUrl, lastSwitchedDirectUrl, tvFallbackEmbedRequest) {
        val directUrl = lastSwitchedDirectUrl ?: return@LaunchedEffect
        if (tvFallbackEmbedRequest != null) return@LaunchedEffect
        val failedUrl = activeSlotState.lastFailedStreamUrl
        if (failedUrl.isNotBlank() && failedUrl == directUrl) {
            val savedReq = lastSwitchedEmbedRequest
            lastSwitchedDirectUrl = null
            if (savedReq != null) {
                activeController.setPaused(true)
                tvFallbackEmbedRequest = savedReq
                viewModel.showToast("Luồng trực tiếp lỗi HTTP → tự quay lại WebView")
            }
        }
    }

    LaunchedEffect(activeSlotState.suggestWebViewFallbackUrl, activeVodSession?.currentIndex, isVodPlayback, tvFallbackEmbedRequest) {
        val fallbackUrl = activeSlotState.suggestWebViewFallbackUrl ?: return@LaunchedEffect
        if (!isVodPlayback || tvFallbackEmbedRequest != null) return@LaunchedEffect
        val session = activeVodSession ?: return@LaunchedEffect
        val curEp = session.episodes.getOrNull(session.currentIndex) ?: return@LaunchedEffect
        activeController.setPaused(true)
        tvFallbackEmbedRequest = VodEmbedRequest(
            item = session.item,
            episode = curEp.copy(url = fallbackUrl, streamType = "embed")
        )
        viewModel.showToast("Luồng cần trình duyệt → tự mở WebView")
    }

    LaunchedEffect(activeSlotState.streamErrorCount, activeSlotState.lastFailedStreamUrl, activeVodSession?.currentIndex, activeVodSession?.isMultiStreamMirror, isVodPlayback) {
        val session = activeVodSession ?: return@LaunchedEffect
        if (!isVodPlayback || !session.isMultiStreamMirror) return@LaunchedEffect
        val failedUrl = activeSlotState.lastFailedStreamUrl
        val currentEp = session.episodes.getOrNull(session.currentIndex) ?: return@LaunchedEffect
        if (failedUrl.isBlank() || failedUrl != currentEp.url) return@LaunchedEffect
        if (currentEp.url in failedVodStreamUrls) return@LaunchedEffect

        val nextFailed = failedVodStreamUrls + currentEp.url
        failedVodStreamUrls = nextFailed
        val nextIdx = session.episodes.indexOfFirst { !it.isEmbed && it.url !in nextFailed }
        if (nextIdx >= 0) {
            playVodSessionAt(session, nextIdx)
            vodActionHint = "⚡ Luồng #${session.currentIndex + 1} lỗi → tự chuyển #${nextIdx + 1}/${session.episodes.size}"
        } else {
            vodActionHint = "✕ Đã thử hết ${nextFailed.size}/${session.episodes.size} luồng phát đều lỗi"
        }
    }

    LaunchedEffect(activeChannel?.id, showChannelOsd, activeSlotState.isPaused, vodHudInteractionTick, isVodPlayback, showVodEpisodePicker, showVodQualityPicker, showVodSubtitleModal) {
        if (showChannelOsd && !(isVodPlayback && activeSlotState.isPaused) && !showVodEpisodePicker && !showVodQualityPicker && !showVodSubtitleModal) {
            delay(if (isVodPlayback) 6000L else 5000L)
            showChannelOsd = false
        }
    }

    LaunchedEffect(numericBuffer) {
        if (numericBuffer.isNotEmpty()) {
            delay(1400)
            val targetNum = numericBuffer.toIntOrNull()
            numericBuffer = ""
            if (targetNum != null && targetNum > 0 && overlayMode != TvOverlayMode.VOD) {
                viewModel.selectChannelByNumber(targetNum)
                overlayMode = TvOverlayMode.NONE
                showChannelOsd = true
            }
        }
    }

    val pendingStartupUpdate = updateCheckResult?.takeIf {
        it.hasUpdate && it.downloadUrl.isNotBlank() && !updatePromptDismissed
    }
    val showStartupUpdateModal = pendingStartupUpdate != null && overlayMode != TvOverlayMode.PROFILE_PICKER

    val isFullscreenPlayerInputActive =
        overlayMode == TvOverlayMode.NONE &&
            pendingLocked == null &&
            kidsLockReason == KidsLockReason.NONE &&
            !showStartupUpdateModal &&
            !(isVodPlayback && showChannelOsd) &&
            !showVodEpisodePicker &&
            !showVodQualityPicker &&
            !showVodSubtitleModal &&
            !showLiveVietsubModal
    var rootHasFocus by remember { mutableStateOf(false) }
    var focusRestoreTick by remember { mutableIntStateOf(0) }

    val handleBackAction: () -> Unit = {
        when {
            kidsLockReason != KidsLockReason.NONE && overlayMode != TvOverlayMode.PROFILE_PICKER -> Unit
            pendingLocked != null -> viewModel.dismissPinModal()
            showStartupUpdateModal -> viewModel.dismissUpdatePrompt()
            showVodQualityPicker -> {
                showVodQualityPicker = false
                vodHudInteractionTick++
            }
            showVodSubtitleModal -> {
                showVodSubtitleModal = false
                vodHudInteractionTick++
            }
            showLiveVietsubModal -> showLiveVietsubModal = false
            showVodEpisodePicker -> {
                showVodEpisodePicker = false
                vodHudInteractionTick++
            }
            overlayMode == TvOverlayMode.PROFILE_PICKER -> {
                if (profileBackInterceptor?.invoke() != true) {
                    onRequestExitApp()
                }
            }
            overlayMode == TvOverlayMode.HOME -> onRequestExitApp()
            overlayMode == TvOverlayMode.VOD -> {
                if (vodBackInterceptor?.invoke() != true) {
                    overlayMode = if (activeChannel == null) TvOverlayMode.HOME else returnOverlayMode
                }
            }
            overlayMode == TvOverlayMode.NONE -> {
                overlayMode = if (isVodPlayback) TvOverlayMode.VOD else TvOverlayMode.HOME
            }
            else -> {
                overlayMode = if (activeChannel == null) TvOverlayMode.HOME else returnOverlayMode
            }
        }
    }

    BackHandler(enabled = true) {
        handleBackAction()
    }

    LaunchedEffect(windowFocusToken) {
        if (windowFocusToken > 0) {
            focusRestoreTick++
        }
    }

    LaunchedEffect(overlayMode, isFullscreenPlayerInputActive, rootHasFocus, focusRestoreTick, isVodPlayback, showChannelOsd, showVodEpisodePicker, showVodQualityPicker, showVodSubtitleModal) {
        if (overlayMode == TvOverlayMode.VOD && !isVodPlayback) {
            viewModel.coordinator.controllers.forEach { it.setPaused(true) }
        }
        if (overlayMode != TvOverlayMode.NONE) {
            if (showVodEpisodePicker) showVodEpisodePicker = false
            if (showVodQualityPicker) showVodQualityPicker = false
            if (showVodSubtitleModal) showVodSubtitleModal = false
        }
        when {
            isFullscreenPlayerInputActive -> {
                if (!rootHasFocus) {
                    delay(60)
                    runCatching { rootFocusRequester.requestFocus() }
                }
            }
            isVodPlayback && overlayMode == TvOverlayMode.NONE && showChannelOsd && !showVodEpisodePicker && !showVodQualityPicker && !showVodSubtitleModal -> {
                delay(80)
                runCatching { vodPlayPauseFocus.requestFocus() }
            }
            overlayMode == TvOverlayMode.MINI_DRAWER -> {
                delay(90)
                runCatching { miniDrawerFirstFocus.requestFocus() }
            }
            overlayMode == TvOverlayMode.CHANNEL_DRAWER -> {
                delay(90)
                runCatching { drawerFirstFocus.requestFocus() }
            }
            overlayMode == TvOverlayMode.QUICK_MENU -> {
                delay(90)
                runCatching { menuFirstFocus.requestFocus() }
            }
        }
    }

    LaunchedEffect(externalKeyTrigger) {
        val code = externalKeyTrigger?.first ?: return@LaunchedEffect
        when (code) {
            android.view.KeyEvent.KEYCODE_DPAD_UP,
            android.view.KeyEvent.KEYCODE_DPAD_DOWN,
            android.view.KeyEvent.KEYCODE_DPAD_LEFT,
            android.view.KeyEvent.KEYCODE_DPAD_RIGHT,
            android.view.KeyEvent.KEYCODE_DPAD_CENTER,
            android.view.KeyEvent.KEYCODE_ENTER,
            android.view.KeyEvent.KEYCODE_NUMPAD_ENTER -> {
                if (isFullscreenPlayerInputActive) {
                    if (isVodPlayback) {
                        when (code) {
                            android.view.KeyEvent.KEYCODE_DPAD_LEFT -> {
                                activeController.seekRelative(-10_000L)
                                vodActionHint = "⏪ Lùi 10 giây"
                                showChannelOsd = true
                                vodHudInteractionTick++
                            }
                            android.view.KeyEvent.KEYCODE_DPAD_RIGHT -> {
                                activeController.seekRelative(10_000L)
                                vodActionHint = "⏩ Tua 10 giây"
                                showChannelOsd = true
                                vodHudInteractionTick++
                            }
                            android.view.KeyEvent.KEYCODE_DPAD_UP,
                            android.view.KeyEvent.KEYCODE_DPAD_DOWN -> {
                                showChannelOsd = true
                                vodHudInteractionTick++
                            }
                            else -> {
                                val nextPaused = !activeSlotState.isPaused
                                activeController.togglePlayPause()
                                vodActionHint = if (nextPaused) "⏸ Tạm dừng" else "▶ Tiếp tục"
                                showChannelOsd = true
                                vodHudInteractionTick++
                            }
                        }
                    } else {
                        when (code) {
                            android.view.KeyEvent.KEYCODE_DPAD_UP -> {
                                viewModel.zapRelative(-1)
                                showChannelOsd = true
                                runCatching { rootFocusRequester.requestFocus() }
                            }
                            android.view.KeyEvent.KEYCODE_DPAD_DOWN -> {
                                viewModel.zapRelative(1)
                                showChannelOsd = true
                                runCatching { rootFocusRequester.requestFocus() }
                            }
                            android.view.KeyEvent.KEYCODE_DPAD_RIGHT -> {
                                returnOverlayMode = TvOverlayMode.NONE
                                overlayMode = TvOverlayMode.QUICK_MENU
                            }
                            else -> {
                                returnOverlayMode = TvOverlayMode.NONE
                                overlayMode = TvOverlayMode.MINI_DRAWER
                            }
                        }
                    }
                } else {
                    focusRestoreTick++
                }
            }
            android.view.KeyEvent.KEYCODE_CHANNEL_UP -> {
                viewModel.zapRelative(-1)
                overlayMode = TvOverlayMode.NONE
                showChannelOsd = true
            }
            android.view.KeyEvent.KEYCODE_CHANNEL_DOWN -> {
                viewModel.zapRelative(1)
                overlayMode = TvOverlayMode.NONE
                showChannelOsd = true
            }
            android.view.KeyEvent.KEYCODE_INFO,
            android.view.KeyEvent.KEYCODE_I -> {
                viewModel.toggleNerds()
                showChannelOsd = true
            }
            android.view.KeyEvent.KEYCODE_GUIDE -> {
                if (overlayMode == TvOverlayMode.HOME || overlayMode == TvOverlayMode.NONE) {
                    returnOverlayMode = overlayMode
                }
                overlayMode = TvOverlayMode.CHANNEL_DRAWER
            }
            android.view.KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                val nextPaused = !activeSlotState.isPaused
                activeController.togglePlayPause()
                if (isVodPlayback) {
                    vodActionHint = if (nextPaused) "⏸ Tạm dừng" else "▶ Tiếp tục"
                    vodHudInteractionTick++
                }
                showChannelOsd = true
            }
            android.view.KeyEvent.KEYCODE_MEDIA_REWIND -> {
                activeController.seekRelative(-10_000L)
                vodActionHint = "⏪ Lùi 10 giây"
                showChannelOsd = true
                vodHudInteractionTick++
            }
            android.view.KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> {
                activeController.seekRelative(10_000L)
                vodActionHint = "⏩ Tua 10 giây"
                showChannelOsd = true
                vodHudInteractionTick++
            }
            android.view.KeyEvent.KEYCODE_MENU,
            android.view.KeyEvent.KEYCODE_M -> {
                if (overlayMode == TvOverlayMode.QUICK_MENU) {
                    overlayMode = if (activeChannel == null) TvOverlayMode.HOME else returnOverlayMode
                } else {
                    if (overlayMode == TvOverlayMode.HOME || overlayMode == TvOverlayMode.NONE) {
                        returnOverlayMode = overlayMode
                    }
                    overlayMode = TvOverlayMode.QUICK_MENU
                }
            }
            in android.view.KeyEvent.KEYCODE_0..android.view.KeyEvent.KEYCODE_9 -> {
                if (overlayMode != TvOverlayMode.VOD && overlayMode != TvOverlayMode.SETTINGS_OVERLAY) {
                    val digit = code - android.view.KeyEvent.KEYCODE_0
                    if (numericBuffer.length < 3) {
                        numericBuffer += digit.toString()
                    }
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(rootFocusRequester)
            .onFocusChanged { rootHasFocus = it.hasFocus }
            .focusable(enabled = isFullscreenPlayerInputActive)
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false

                when (keyEvent.key) {
                    Key.Back, Key.Escape -> {
                        handleBackAction()
                        true
                    }
                    Key.Search -> {
                        onLaunchVoiceSearch()
                        true
                    }
                    Key.Info, Key.I -> {
                        viewModel.toggleNerds()
                        showChannelOsd = true
                        true
                    }
                    Key.Menu, Key.M -> {
                        if (overlayMode == TvOverlayMode.QUICK_MENU) {
                            overlayMode = if (activeChannel == null) TvOverlayMode.HOME else returnOverlayMode
                        } else {
                            if (overlayMode == TvOverlayMode.HOME || overlayMode == TvOverlayMode.NONE) {
                                returnOverlayMode = overlayMode
                            }
                            overlayMode = TvOverlayMode.QUICK_MENU
                        }
                        true
                    }
                    Key.ChannelUp -> {
                        viewModel.zapRelative(-1)
                        overlayMode = TvOverlayMode.NONE
                        showChannelOsd = true
                        true
                    }
                    Key.ChannelDown -> {
                        viewModel.zapRelative(1)
                        overlayMode = TvOverlayMode.NONE
                        showChannelOsd = true
                        true
                    }
                    Key.Zero, Key.NumPad0 -> if (overlayMode == TvOverlayMode.VOD || overlayMode == TvOverlayMode.SETTINGS_OVERLAY) false else { appendDigit("0", numericBuffer) { numericBuffer = it }; true }
                    Key.One, Key.NumPad1 -> if (overlayMode == TvOverlayMode.VOD || overlayMode == TvOverlayMode.SETTINGS_OVERLAY) false else { appendDigit("1", numericBuffer) { numericBuffer = it }; true }
                    Key.Two, Key.NumPad2 -> if (overlayMode == TvOverlayMode.VOD || overlayMode == TvOverlayMode.SETTINGS_OVERLAY) false else { appendDigit("2", numericBuffer) { numericBuffer = it }; true }
                    Key.Three, Key.NumPad3 -> if (overlayMode == TvOverlayMode.VOD || overlayMode == TvOverlayMode.SETTINGS_OVERLAY) false else { appendDigit("3", numericBuffer) { numericBuffer = it }; true }
                    Key.Four, Key.NumPad4 -> if (overlayMode == TvOverlayMode.VOD || overlayMode == TvOverlayMode.SETTINGS_OVERLAY) false else { appendDigit("4", numericBuffer) { numericBuffer = it }; true }
                    Key.Five, Key.NumPad5 -> if (overlayMode == TvOverlayMode.VOD || overlayMode == TvOverlayMode.SETTINGS_OVERLAY) false else { appendDigit("5", numericBuffer) { numericBuffer = it }; true }
                    Key.Six, Key.NumPad6 -> if (overlayMode == TvOverlayMode.VOD || overlayMode == TvOverlayMode.SETTINGS_OVERLAY) false else { appendDigit("6", numericBuffer) { numericBuffer = it }; true }
                    Key.Seven, Key.NumPad7 -> if (overlayMode == TvOverlayMode.VOD || overlayMode == TvOverlayMode.SETTINGS_OVERLAY) false else { appendDigit("7", numericBuffer) { numericBuffer = it }; true }
                    Key.Eight, Key.NumPad8 -> if (overlayMode == TvOverlayMode.VOD || overlayMode == TvOverlayMode.SETTINGS_OVERLAY) false else { appendDigit("8", numericBuffer) { numericBuffer = it }; true }
                    Key.Nine, Key.NumPad9 -> if (overlayMode == TvOverlayMode.VOD || overlayMode == TvOverlayMode.SETTINGS_OVERLAY) false else { appendDigit("9", numericBuffer) { numericBuffer = it }; true }
                    else -> {
                        if (isFullscreenPlayerInputActive) {
                            if (isVodPlayback) {
                                when (keyEvent.key) {
                                    Key.DirectionLeft -> {
                                        activeController.seekRelative(-10_000L)
                                        vodActionHint = "⏪ Lùi 10 giây"
                                        showChannelOsd = true
                                        vodHudInteractionTick++
                                        true
                                    }
                                    Key.DirectionRight -> {
                                        activeController.seekRelative(10_000L)
                                        vodActionHint = "⏩ Tua 10 giây"
                                        showChannelOsd = true
                                        vodHudInteractionTick++
                                        true
                                    }
                                    Key.DirectionUp, Key.DirectionDown -> {
                                        showChannelOsd = true
                                        vodHudInteractionTick++
                                        true
                                    }
                                    Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
                                        val nextPaused = !activeSlotState.isPaused
                                        activeController.togglePlayPause()
                                        vodActionHint = if (nextPaused) "⏸ Tạm dừng" else "▶ Tiếp tục"
                                        showChannelOsd = true
                                        vodHudInteractionTick++
                                        true
                                    }
                                    else -> false
                                }
                            } else {
                                when (keyEvent.key) {
                                    Key.DirectionCenter, Key.Enter, Key.NumPadEnter, Key.DirectionLeft -> {
                                        returnOverlayMode = TvOverlayMode.NONE
                                        overlayMode = TvOverlayMode.MINI_DRAWER
                                        true
                                    }
                                    Key.DirectionRight -> {
                                        returnOverlayMode = TvOverlayMode.NONE
                                        overlayMode = TvOverlayMode.QUICK_MENU
                                        true
                                    }
                                    Key.DirectionUp -> {
                                        viewModel.zapRelative(-1)
                                        showChannelOsd = true
                                        true
                                    }
                                    Key.DirectionDown -> {
                                        viewModel.zapRelative(1)
                                        showChannelOsd = true
                                        true
                                    }
                                    else -> false
                                }
                            }
                        } else {
                            false
                        }
                    }
                }
            }
    ) {
        // 1. Fullscreen Single-Channel Video Layer
        VideoSlotSurface(
            controller = activeController,
            slotState = activeSlotState,
            isActiveAudio = true,
            showNerds = showNerds,
            edgeToEdge = true,
            showOverlayChrome = overlayMode != TvOverlayMode.NONE &&
                overlayMode != TvOverlayMode.HOME &&
                overlayMode != TvOverlayMode.MINI_DRAWER,
            hideNativeSubtitles = !isVodPlayback && liveSubState.enabled,
            aspectMode = viewModel.getChannelAspectMode(activeChannel?.id),
            modifier = Modifier.fillMaxSize(),
            onSurfaceReady = { viewModel.registerSurfaceView(0, it) }
        )

        // 2. Top-Right Numeric Channel Input OSD
        if (numericBuffer.isNotEmpty()) {
            M3Surface(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 32.dp, end = 36.dp),
                color = colors.surface900.copy(alpha = 0.94f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(2.dp, colors.accent)
            ) {
                Text(
                    text = "CH $numericBuffer",
                    color = colors.accent,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                )
            }
        }

        if (sleepRemaining > 0 && numericBuffer.isEmpty() && overlayMode == TvOverlayMode.NONE) {
            val m = sleepRemaining / 60
            val s = sleepRemaining % 60
            M3Surface(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 32.dp, end = 36.dp),
                color = colors.surface900.copy(alpha = 0.94f),
                shape = RoundedCornerShape(99.dp),
                border = BorderStroke(1.dp, colors.warning)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Rounded.Bedtime, contentDescription = null, tint = colors.warning, modifier = Modifier.size(15.dp))
                    Text(
                        text = "Tắt sau %02d:%02d".format(m, s),
                        color = colors.warning,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        // 2b. Vietnamese VOD Subtitle & Expressive Dubbing Caption Bar
        val dubCfg = settings.vodDubbingConfig
        if (isVodPlayback && overlayMode == TvOverlayMode.NONE && (dubCfg.subtitlesEnabled || vodSubState.isSpeakingDub)) {
            VodSubtitleCaptionBar(
                cueText = if (dubCfg.subtitlesEnabled) vodSubState.activeCueText else "",
                fontSizeSp = dubCfg.subtitleSizeSp,
                isSpeakingDub = vodSubState.isSpeakingDub,
                speakerLabel = vodSubState.activeSpeakerLabel,
                accent = colors.accent,
                hardsubBlurMask = dubCfg.vodHardsubBlurMaskEnabled,
                activeHardsubBox = vodSubState.activeHardsubBox,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = if (showChannelOsd) 196.dp else 36.dp)
            )
        } else if (!isVodPlayback && overlayMode == TvOverlayMode.NONE && liveSubState.enabled) {
            LiveTvVietsubCaptionOverlay(
                uiState = liveSubState,
                fontSizeSp = settings.liveTvVietsubConfig.subtitleSizeSp,
                showStatusPill = showChannelOsd,
                accent = colors.accent,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = if (showChannelOsd) 168.dp else 32.dp)
            )
        }

        // Centered VOD Action Feedback Pill
        vodActionHint?.let { hint ->
            if (overlayMode == TvOverlayMode.NONE) {
                M3Surface(
                    color = Color(0xD8020617),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.5.dp, colors.accent),
                    modifier = Modifier.align(Alignment.Center)
                ) {
                    Text(
                        text = hint,
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 22.dp, vertical = 11.dp)
                    )
                }
            }
        }

        // 3. Fullscreen Cinema Player HUD matching Screenshot 1 (Bottom Scrim + Red Progress + Glass Pills)
        if (showChannelOsd && overlayMode == TvOverlayMode.NONE && activeChannel != null) {
            TvPlayerOsdOverlay(
                activeChannel = activeChannel,
                activeSlotState = activeSlotState,
                allChannels = allChannels,
                epgTimeline = epgTimeline,
                settings = settings,
                networkProfile = networkProfile,
                liveWeather = liveWeather,
                isVodPlayback = isVodPlayback,
                showChannelOsd = showChannelOsd,
                activeVodSession = activeVodSession,
                activeQualityCapLabel = activeQualityCap.label,
                vodPlayPauseFocus = vodPlayPauseFocus,
                modifier = Modifier.align(Alignment.BottomCenter),
                onSeekRelative = { deltaMs, hint ->
                    activeController.seekRelative(deltaMs)
                    vodActionHint = hint
                    vodHudInteractionTick++
                },
                onTogglePlayPause = {
                    val nextPaused = !activeSlotState.isPaused
                    activeController.togglePlayPause()
                    vodActionHint = if (nextPaused) "⏸ Tạm dừng" else "▶ Tiếp tục"
                    vodHudInteractionTick++
                },
                onPrevEpisode = {
                    val ses = activeVodSession
                    if (ses != null && ses.currentIndex > 0) {
                        playVodSessionAt(ses, ses.currentIndex - 1)
                    }
                },
                onNextEpisode = {
                    val ses = activeVodSession
                    if (ses != null && ses.currentIndex < ses.episodes.lastIndex) {
                        playVodSessionAt(ses, ses.currentIndex + 1)
                    }
                },
                onOpenEpisodePicker = {
                    if (activeVodSession != null) {
                        showVodEpisodePicker = true
                    }
                },
                onCycleSpeed = {
                    val next = activeController.cyclePlaybackSpeed()
                    vodActionHint = "Tốc độ phát: ${formatPlaybackSpeed(next)}"
                    vodHudInteractionTick++
                },
                onOpenQualityPicker = {
                    showVodEpisodePicker = false
                    showVodSubtitleModal = false
                    showVodQualityPicker = true
                    vodHudInteractionTick++
                },
                onOpenSubtitleModal = {
                    showVodEpisodePicker = false
                    showVodQualityPicker = false
                    showVodSubtitleModal = true
                    vodHudInteractionTick++
                },
                onOpenHome = { overlayMode = TvOverlayMode.HOME },
                onOpenMiniDrawer = {
                    returnOverlayMode = TvOverlayMode.NONE
                    overlayMode = TvOverlayMode.MINI_DRAWER
                },
                onLaunchVoiceSearch = onLaunchVoiceSearch,
                onOpenQuickMenu = {
                    returnOverlayMode = TvOverlayMode.NONE
                    overlayMode = TvOverlayMode.QUICK_MENU
                },
                onOpenSettings = {
                    returnOverlayMode = TvOverlayMode.NONE
                    overlayMode = TvOverlayMode.SETTINGS_OVERLAY
                },
                onOpenVod = { overlayMode = TvOverlayMode.VOD },
                onHideOsd = { showChannelOsd = false }
            )
        }

        // 4. Android TV Profile Picker Overlay
        if (overlayMode == TvOverlayMode.PROFILE_PICKER) {
            TvProfilePickerOverlay(
                viewModel = viewModel,
                onProfileChosen = {
                    overlayMode = if (viewModel.activeProfile.value.startupMode == "last_channel") {
                        TvOverlayMode.NONE
                    } else {
                        TvOverlayMode.HOME
                    }
                },
                onLaunchVoiceInput = onLaunchVoiceInput,
                onRegisterBackInterceptor = { profileBackInterceptor = it }
            )
        }

        // 5. Android TV Trang chủ (Home Overlay)
        if (overlayMode == TvOverlayMode.HOME) {
            TvHomeOverlay(
                viewModel = viewModel,
                activeChannel = activeChannel,
                focusRestoreTick = focusRestoreTick,
                onWatchFullscreen = {
                    viewModel.ensureChannelPlayingIfNeeded()
                    overlayMode = TvOverlayMode.NONE
                    showChannelOsd = true
                },
                onSelectChannel = { ch ->
                    viewModel.selectChannel(ch)
                    overlayMode = TvOverlayMode.NONE
                    showChannelOsd = true
                },
                onOpenGuide = {
                    returnOverlayMode = TvOverlayMode.HOME
                    overlayMode = TvOverlayMode.CHANNEL_DRAWER
                },
                onOpenQuickMenu = {
                    returnOverlayMode = TvOverlayMode.HOME
                    overlayMode = TvOverlayMode.QUICK_MENU
                },
                onOpenSettings = {
                    returnOverlayMode = TvOverlayMode.HOME
                    overlayMode = TvOverlayMode.SETTINGS_OVERLAY
                },
                onSelectCategory = { group ->
                    viewModel.selectGroup(group)
                    returnOverlayMode = TvOverlayMode.HOME
                    overlayMode = TvOverlayMode.CHANNEL_DRAWER
                },
                onOpenFootball = {
                    returnOverlayMode = TvOverlayMode.HOME
                    overlayMode = TvOverlayMode.FOOTBALL_HUB
                },
                onOpenVod = {
                    returnOverlayMode = TvOverlayMode.HOME
                    overlayMode = TvOverlayMode.VOD
                },
                onLaunchVoiceSearch = onLaunchVoiceSearch,
                onSwitchProfile = {
                    viewModel.reopenProfilePicker()
                    overlayMode = TvOverlayMode.PROFILE_PICKER
                }
            )
        }

        // 5.1 Kho Phim VOD (MacCMS + KKPhim + NguonC + OPhim API)
        if (tvUpNextSec != null && tvUpNextPair != null && activeVodSession != null && overlayMode == TvOverlayMode.NONE) {
            val sess = activeVodSession!!
            val curEpUrl = sess.episodes.getOrNull(sess.currentIndex)?.url
            VodUpNextCountdownOverlay(
                nextEpisodeLabel = tvUpNextPair.second.label,
                secondsRemaining = tvUpNextSec ?: 0,
                accent = colors.accent,
                isTv = true,
                onPlayNow = {
                    tvUpNextSec = null
                    playVodSessionAt(sess, tvUpNextPair.first)
                },
                onCancel = {
                    tvUpNextCancelledUrl = curEpUrl
                    tvUpNextSec = null
                },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 28.dp, bottom = 92.dp)
            )
        }
        if (overlayMode == TvOverlayMode.VOD) {
            val lazyVodVm = remember { getVodViewModel() }
            TvVodOverlay(
                viewModel = viewModel,
                vodViewModel = lazyVodVm,
                focusRestoreTick = focusRestoreTick,
                activeVodEpisodeUrl = activeVodSession?.let { it.episodes.getOrNull(it.currentIndex)?.url },
                onPlayVodSession = { session ->
                    playVodSessionAt(session, session.currentIndex)
                },
                onPlayChannel = { ch ->
                    lastSwitchedEmbedRequest = null
                    lastSwitchedDirectUrl = null
                    tvFallbackEmbedRequest = null
                    viewModel.selectChannel(ch)
                    overlayMode = TvOverlayMode.NONE
                    showChannelOsd = true
                },
                onSwitchEmbedToExoPlayer = { req, ch ->
                    lastSwitchedEmbedRequest = req
                    lastSwitchedDirectUrl = ch.streams.firstOrNull()?.url
                    tvFallbackEmbedRequest = null
                    viewModel.selectChannel(ch)
                    overlayMode = TvOverlayMode.NONE
                    showChannelOsd = true
                },
                onClose = {
                    val nextOverlay = if (activeChannel == null) TvOverlayMode.HOME else returnOverlayMode
                    overlayMode = nextOverlay
                    if (nextOverlay == TvOverlayMode.NONE && activeChannel != null && !isVodPlayback) {
                        activeController.setPaused(false)
                    }
                },
                onRegisterBackInterceptor = { vodBackInterceptor = it }
            )
        }

        tvFallbackEmbedRequest?.let { req ->
            VodEmbedPlayerOverlay(
                request = req,
                isTv = true,
                onSwitchToExoPlayer = { ch ->
                    tvFallbackEmbedRequest = null
                    lastSwitchedEmbedRequest = req
                    lastSwitchedDirectUrl = ch.streams.firstOrNull()?.url
                    viewModel.selectChannel(ch)
                    overlayMode = TvOverlayMode.NONE
                    showChannelOsd = true
                },
                onClose = {
                    tvFallbackEmbedRequest = null
                    overlayMode = TvOverlayMode.VOD
                }
            )
        }

        // 5a. Translucent Left-Edge Mini Channel Drawer (video stays brightly visible behind)
        if (overlayMode == TvOverlayMode.MINI_DRAWER) {
            TvMiniChannelDrawer(
                filteredChannels = filteredChannels,
                activeChannelId = activeChannel?.id,
                selectedGroup = selectedGroup,
                seniorMode = settings.seniorMode,
                epgTimeline = epgTimeline,
                miniEpgNowMs = miniEpgNowMs,
                channelHealthMap = channelHealthMap,
                firstFocusRequester = miniDrawerFirstFocus,
                focusRestoreTick = focusRestoreTick,
                onSelectChannel = { ch ->
                    viewModel.selectChannel(ch)
                    showChannelOsd = true
                    overlayMode = TvOverlayMode.NONE
                },
                onOpenFullGuide = { overlayMode = TvOverlayMode.CHANNEL_DRAWER }
            )
        }

        // 5b. Dual-Pane Channel Guide Drawer
        if (overlayMode == TvOverlayMode.CHANNEL_DRAWER) {
            TvChannelGuideOverlay(
                viewModel = viewModel,
                channels = filteredChannels,
                allChannels = allChannels,
                activeChannelId = activeChannel?.id,
                selectedGroup = selectedGroup,
                favoriteIds = settings.favoriteIds,
                firstFocusRequester = drawerFirstFocus,
                focusRestoreTick = focusRestoreTick,
                onSelectGroup = { viewModel.selectGroup(it) },
                onSelectChannel = { ch ->
                    viewModel.selectChannel(ch)
                    showChannelOsd = true
                    overlayMode = TvOverlayMode.NONE
                },
                onLaunchVoiceSearch = onLaunchVoiceSearch,
                onClose = {
                    overlayMode = if (activeChannel == null) TvOverlayMode.HOME else returnOverlayMode
                }
            )
        }

        // 5c. Football Hub Overlay
        if (overlayMode == TvOverlayMode.FOOTBALL_HUB) {
            TvFootballOverlay(
                viewModel = viewModel,
                focusRestoreTick = focusRestoreTick,
                onWatchChannel = { ch ->
                    viewModel.selectChannel(ch)
                    showChannelOsd = true
                    overlayMode = TvOverlayMode.NONE
                },
                onClose = {
                    overlayMode = if (activeChannel == null) TvOverlayMode.HOME else returnOverlayMode
                }
            )
        }

        // 3.1 Quick Episode Picker while watching VOD on TV
        val curSession = activeVodSession
        if (showVodEpisodePicker && isVodPlayback && overlayMode == TvOverlayMode.NONE && curSession != null) {
            TvVodQuickEpisodeOverlay(
                session = curSession,
                accent = colors.accent,
                onSelectEpisodeIndex = { idx -> playVodSessionAt(curSession, idx) },
                onDismiss = {
                    showVodEpisodePicker = false
                    vodHudInteractionTick++
                }
            )
        }

        // 3.2 Quality & GPU Upscaler Modal while watching VOD on TV
        if (showVodQualityPicker && isVodPlayback && overlayMode == TvOverlayMode.NONE && activeChannel != null) {
            TvVodQualityOverlay(
                realQualityBadge = activeSlotState.realQualityBadge.ifBlank { activeChannel.quality },
                availableVideoHeights = activeSlotState.availableVideoHeights,
                upscaleBadge = activeSlotState.upscaleBadge,
                selectedQualityCap = activeQualityCap,
                selectedUpscaleMode = settings.upscaleMode,
                accent = colors.accent,
                onSelectQualityCap = { cap ->
                    viewModel.setChannelQualityCap(activeChannel.id, cap)
                    vodHudInteractionTick++
                },
                onSelectUpscaleMode = { mode ->
                    viewModel.setUpscaleMode(mode)
                    vodHudInteractionTick++
                },
                onDismiss = {
                    showVodQualityPicker = false
                    vodHudInteractionTick++
                }
            )
        }

        // 3.3 VOD Vietnamese Subtitle & Dubbing Modal on TV
        if (showVodSubtitleModal && isVodPlayback && overlayMode == TvOverlayMode.NONE && activeChannel != null) {
            TvVodSubtitleOverlay(
                viewModel = viewModel,
                movieTitle = activeVodSession?.item?.title ?: activeChannel.name.substringBefore(" - "),
                movieYear = activeVodSession?.item?.year.orEmpty(),
                movieOriginalTitle = activeVodSession?.item?.originalTitle.orEmpty(),
                episodeLabel = activeVodSession?.let { it.episodes.getOrNull(it.currentIndex)?.label }.orEmpty(),
                accent = colors.accent,
                onDismiss = {
                    showVodSubtitleModal = false
                    vodHudInteractionTick++
                }
            )
        }

        // 3.4 Live TV Hybrid 2-Tier Auto-Vietsub Overlay
        if (showLiveVietsubModal && !isVodPlayback) {
            TvLiveVietsubOverlay(
                viewModel = viewModel,
                accent = colors.accent,
                onDismiss = { showLiveVietsubModal = false }
            )
        }

        // 6. Smart TV Horizontal Bottom Action Bar
        if (overlayMode == TvOverlayMode.QUICK_MENU) {
            TvBottomActionBar(
                viewModel = viewModel,
                allChannels = allChannels,
                favoriteIds = settings.favoriteIds,
                activeChannel = activeChannel,
                activeSlotState = activeSlotState,
                isAudioOnly = playerState.isAudioOnly,
                showNerds = showNerds,
                liveVietsubEnabled = liveSubState.enabled,
                firstFocusRequester = menuFirstFocus,
                onOpenHome = { overlayMode = TvOverlayMode.HOME },
                onOpenGuide = {
                    returnOverlayMode = TvOverlayMode.QUICK_MENU
                    overlayMode = TvOverlayMode.CHANNEL_DRAWER
                },
                onOpenLiveVietsub = {
                    overlayMode = TvOverlayMode.NONE
                    showLiveVietsubModal = true
                },
                onOpenSettings = {
                    returnOverlayMode = TvOverlayMode.QUICK_MENU
                    overlayMode = TvOverlayMode.SETTINGS_OVERLAY
                },
                onClose = {
                    overlayMode = if (activeChannel == null) TvOverlayMode.HOME else returnOverlayMode
                }
            )
        }

        // 7. TV Settings Overlay
        if (overlayMode == TvOverlayMode.SETTINGS_OVERLAY) {
            TvSettingsOverlay(
                viewModel = viewModel,
                focusRestoreTick = focusRestoreTick,
                onSwitchProfile = {
                    viewModel.reopenProfilePicker()
                    overlayMode = TvOverlayMode.PROFILE_PICKER
                },
                onClose = {
                    overlayMode = if (activeChannel == null) TvOverlayMode.HOME else returnOverlayMode
                }
            )
        }

        // 8. TV Kids Lock / Bedtime Overlay
        if (kidsLockReason != KidsLockReason.NONE && overlayMode != TvOverlayMode.PROFILE_PICKER) {
            TvKidsLockOverlay(
                profile = activeProfile,
                reason = kidsLockReason,
                onSubmitParentPin = { pin -> viewModel.unlockKidsExtraTime(pin, extraMinutes = 15) },
                onSwitchProfileWithPin = {
                    viewModel.reopenProfilePicker()
                    overlayMode = TvOverlayMode.PROFILE_PICKER
                }
            )
        }

        // 9. TV PIN Modal
        pendingLocked?.let { lockedCh ->
            TvPinModal(
                channelName = lockedCh.name,
                onSubmitPin = { pin -> viewModel.submitPin(pin) },
                onDismiss = { viewModel.dismissPinModal() }
            )
        }

        // 9b. Startup Auto-Update Notification Modal
        if (pendingStartupUpdate != null && overlayMode != TvOverlayMode.PROFILE_PICKER) {
            TvStartupUpdateModal(
                update = pendingStartupUpdate,
                otaDownload = otaDownload,
                onDownload = { viewModel.downloadAndInstallOtaUpdate() },
                onInstall = { viewModel.installDownloadedOtaApk() },
                onDismiss = { viewModel.dismissUpdatePrompt() }
            )
        }

        // 10. Top-Center Toast
        toastMsg?.let { msg ->
            M3Surface(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 28.dp),
                color = colors.surface900.copy(alpha = 0.96f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(2.dp, colors.accent)
            ) {
                Text(
                    text = msg,
                    color = colors.textPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                )
            }
        }
    }
}

@Composable
private fun TvRemoteHintPill(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = Modifier
            .focusProperties { canFocus = false }
            .clip(shape)
            .background(Color(0xCC242D3D))
            .border(1.dp, Color.White.copy(alpha = 0.14f), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(17.dp))
            Text(
                text = label,
                color = Color.White,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

private fun appendDigit(digit: String, current: String, update: (String) -> Unit) {
    if (current.length < 3) {
        update(current + digit)
    }
}

@Composable
private fun TvPlayerOsdOverlay(
    activeChannel: Channel,
    activeSlotState: SlotPlaybackState,
    allChannels: List<Channel>,
    epgTimeline: Map<String, List<EpgProgram>>,
    settings: UserSettings,
    networkProfile: NetworkProfile,
    liveWeather: WeatherInfo,
    isVodPlayback: Boolean,
    showChannelOsd: Boolean,
    activeVodSession: TvVodPlaybackSession?,
    activeQualityCapLabel: String,
    vodPlayPauseFocus: FocusRequester,
    modifier: Modifier = Modifier,
    onSeekRelative: (Long, String) -> Unit,
    onTogglePlayPause: () -> Unit,
    onPrevEpisode: () -> Unit,
    onNextEpisode: () -> Unit,
    onOpenEpisodePicker: () -> Unit,
    onCycleSpeed: () -> Unit,
    onOpenQualityPicker: () -> Unit,
    onOpenSubtitleModal: () -> Unit,
    onOpenHome: () -> Unit,
    onOpenMiniDrawer: () -> Unit,
    onLaunchVoiceSearch: () -> Unit,
    onOpenQuickMenu: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenVod: () -> Unit,
    onHideOsd: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    val idx1Based = allChannels.indexOfFirst { it.id == activeChannel.id }.let { if (it >= 0) it + 1 else 1 }
    val osdEpg = remember(epgTimeline, activeChannel.id, showChannelOsd) {
        resolveTvEpgSnapshot(epgTimeline[activeChannel.id], activeChannel.group, System.currentTimeMillis())
    }
    val lunar = remember { LunarCalendarUtil.getTodayLunar() }
    val nowClock = remember(activeChannel.id, showChannelOsd) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
    }
    val liveRed = Color(0xFFEF4444)
    val vodAccent = colors.accent
    val progressFrac = remember(activeSlotState.positionMs, activeSlotState.durationMs, activeSlotState.isAtLiveEdge, isVodPlayback) {
        val dur = activeSlotState.durationMs
        val pos = activeSlotState.positionMs
        when {
            isVodPlayback && dur > 0L -> (pos.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
            isVodPlayback -> 0f
            dur > 0L && !activeSlotState.isAtLiveEdge -> (pos.toFloat() / dur.toFloat()).coerceIn(0.02f, 1f)
            else -> 1f
        }
    }
    val elapsedSec = (activeSlotState.positionMs / 1000L).toInt()

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color.Transparent,
                        Color(0xA6020617),
                        Color(0xF0020617)
                    )
                )
            )
            .padding(start = 42.dp, end = 42.dp, top = 40.dp, bottom = 28.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = if (isVodPlayback) activeChannel.name else "%02d • %s".format(idx1Based, activeChannel.name),
                        color = Color.White,
                        fontSize = if (settings.seniorMode) 28.sp else 24.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val qualityLabel = activeSlotState.realQualityBadge.ifBlank { activeChannel.quality }
                    val upscalePart = activeSlotState.upscaleBadge.let { if (it.isNotBlank()) " • $it" else "" }
                    val subtitleText = if (isVodPlayback) {
                        val pausedTag = if (activeSlotState.isPaused) " • Đang tạm dừng" else ""
                        val epPrefix = if (activeVodSession != null) {
                            "${activeVodSession.serverName} • Tập ${activeVodSession.currentIndex + 1}/${activeVodSession.episodes.size} • "
                        } else {
                            "Kho Phim VOD • "
                        }
                        "$epPrefix$qualityLabel$upscalePart • Tốc độ ${formatPlaybackSpeed(activeSlotState.playbackSpeed)}$pausedTag"
                    } else if (settings.seniorMode) {
                        "${activeChannel.group} • $qualityLabel$upscalePart • Đang phát: ${osdEpg.nowTitle}"
                    } else {
                        "${activeChannel.group} • $qualityLabel$upscalePart • ${networkProfile.summaryLabel} • Đang phát: ${osdEpg.nowTitle}"
                    }
                    Text(
                        text = subtitleText,
                        color = Color(0xFFCBD5E1),
                        fontSize = if (settings.seniorMode) 16.sp else 13.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Column(
                    horizontalAlignment = Alignment.End,
                    modifier = Modifier.padding(start = 16.dp)
                ) {
                    Text(
                        text = nowClock,
                        color = if (isVodPlayback) vodAccent else colors.accent,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        text = "Âm lịch ${lunar.day}/${lunar.month} • ${liveWeather.cityName} ${liveWeather.tempDisplay}",
                        color = Color(0xFFFBBF24),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 360.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = if (isVodPlayback) {
                        formatMediaTime(activeSlotState.positionMs)
                    } else {
                        "%02d:%02d".format(elapsedSec / 60, elapsedSec % 60)
                    },
                    color = Color.White,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(16.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    val barColor = if (isVodPlayback) vodAccent else liveRed
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(if (isVodPlayback) 4.dp else 3.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color.White.copy(alpha = 0.28f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(progressFrac)
                                .fillMaxHeight()
                                .background(barColor)
                        )
                    }
                    if (!isVodPlayback || progressFrac >= 0.99f) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(barColor)
                                .border(2.dp, Color.White, CircleShape)
                        )
                    }
                }

                if (isVodPlayback) {
                    Text(
                        text = if (activeSlotState.durationMs > 0L) {
                            formatMediaTime(activeSlotState.durationMs)
                        } else {
                            "VOD"
                        },
                        color = Color.White,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false
                    )
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(liveRed)
                        )
                        Text(
                            text = "Trực tiếp",
                            color = Color.White,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            if (isVodPlayback) {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        modifier = Modifier
                            .horizontalScroll(rememberScrollState())
                            .onPreviewKeyEvent { ev ->
                                if (ev.type == KeyEventType.KeyDown && ev.key == Key.DirectionUp) {
                                    onHideOsd()
                                    true
                                } else {
                                    false
                                }
                            },
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (activeVodSession != null && activeVodSession.currentIndex > 0) {
                            TvFocusButton(
                                label = "⏮ Tập trước",
                                onClick = onPrevEpisode
                            )
                        }
                        TvFocusButton(
                            label = "⏪ -10s",
                            onClick = { onSeekRelative(-10_000L, "⏪ Lùi 10 giây") }
                        )
                        TvFocusButton(
                            label = if (activeSlotState.isPaused) "▶ Tiếp tục" else "⏸ Tạm dừng",
                            selected = true,
                            modifier = Modifier.focusRequester(vodPlayPauseFocus),
                            onClick = onTogglePlayPause
                        )
                        TvFocusButton(
                            label = "⏩ +10s",
                            onClick = { onSeekRelative(10_000L, "⏩ Tua 10 giây") }
                        )
                        if (activeVodSession != null && activeVodSession.currentIndex < activeVodSession.episodes.lastIndex) {
                            TvFocusButton(
                                label = "⏭ Tập sau",
                                onClick = onNextEpisode
                            )
                        }
                        if (activeVodSession != null && activeVodSession.episodes.size > 1) {
                            TvFocusButton(
                                label = "Chọn tập",
                                onClick = onOpenEpisodePicker
                            )
                        }
                        TvFocusButton(
                            label = "Tốc độ: ${formatPlaybackSpeed(activeSlotState.playbackSpeed)}",
                            onClick = onCycleSpeed
                        )
                        TvFocusButton(
                            label = "Chất lượng: $activeQualityCapLabel",
                            onClick = onOpenQualityPicker
                        )
                        TvFocusButton(
                            label = if (settings.vodDubbingConfig.dubbingEnabled) "Phụ đề / TM ✓" else "Phụ đề / TM",
                            onClick = onOpenSubtitleModal
                        )
                        TvFocusButton(
                            label = "Kho Phim",
                            onClick = onOpenVod
                        )
                    }
                }

                Text(
                    text = "◀/▶ Chọn nút hoặc tua ±10s • OK Tạm dừng/Xác nhận • ▲ Ẩn thanh điều khiển • BACK Về Kho Phim",
                    color = Color(0xFF94A3B8),
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TvRemoteHintPill(Icons.Rounded.Home, "BACK Trang chủ", onOpenHome)
                    TvRemoteHintPill(Icons.Rounded.GridView, "◀/OK Chọn kênh", onOpenMiniDrawer)
                    TvRemoteHintPill(Icons.Rounded.Mic, "MIC Giọng nói", onLaunchVoiceSearch)
                    TvRemoteHintPill(Icons.Rounded.History, "▶ Nguồn & Tiện ích", onOpenQuickMenu)
                    TvRemoteHintPill(Icons.Rounded.Settings, "MENU Cài đặt", onOpenSettings)
                }

                Text(
                    text = "▲▼ Đổi kênh • Phím 0-9 Nhập số kênh • INFO Nerds",
                    color = Color(0xFF94A3B8),
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun TvMiniChannelDrawer(
    filteredChannels: List<Channel>,
    activeChannelId: String?,
    selectedGroup: String,
    seniorMode: Boolean,
    epgTimeline: Map<String, List<EpgProgram>>,
    miniEpgNowMs: Long,
    channelHealthMap: Map<String, ChannelHealth>,
    firstFocusRequester: FocusRequester,
    focusRestoreTick: Int,
    onSelectChannel: (Channel) -> Unit,
    onOpenFullGuide: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    val miniListState = rememberLazyListState()
    val miniTargetFocusIdx = remember(filteredChannels, activeChannelId) {
        filteredChannels.indexOfFirst { it.id == activeChannelId }.takeIf { it >= 0 } ?: 0
    }
    LaunchedEffect(filteredChannels, miniTargetFocusIdx, focusRestoreTick) {
        if (filteredChannels.isNotEmpty()) {
            miniListState.scrollToItem(miniTargetFocusIdx)
            delay(90)
            runCatching { firstFocusRequester.requestFocus() }
        }
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.horizontalGradient(
                    listOf(
                        colors.background950.copy(alpha = 0.84f),
                        colors.background950.copy(alpha = 0.42f),
                        Color.Transparent
                    )
                )
            )
    ) {
        M3Surface(
            color = colors.surface900.copy(alpha = 0.88f),
            shape = RoundedCornerShape(topEnd = 18.dp, bottomEnd = 18.dp),
            border = BorderStroke(1.dp, colors.borderSubtle),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .width(372.dp)
                .fillMaxHeight()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 22.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = selectedGroup,
                            color = colors.textPrimary,
                            fontSize = if (seniorMode) 18.sp else 16.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${filteredChannels.size} kênh • Chọn nhanh",
                            color = colors.textSecondary,
                            fontSize = if (seniorMode) 13.sp else 11.5.sp
                        )
                    }
                    TvFocusButton(
                        label = "Kho kênh ▶",
                        onClick = onOpenFullGuide
                    )
                }

                LazyColumn(
                    state = miniListState,
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    itemsIndexed(filteredChannels, key = { _, ch -> "mini_${ch.id}" }) { index, ch ->
                        val isPlaying = ch.id == activeChannelId
                        val brandColor = parseChannelBrandColor(ch.color, colors.accent)
                        val epg = remember(epgTimeline, ch.id, miniEpgNowMs) {
                            resolveTvEpgSnapshot(epgTimeline[ch.id], ch.group, miniEpgNowMs)
                        }
                        val mod = if (index == miniTargetFocusIdx) {
                            Modifier.fillMaxWidth().focusRequester(firstFocusRequester)
                        } else {
                            Modifier.fillMaxWidth()
                        }
                        TvSurface(
                            onClick = { onSelectChannel(ch) },
                            modifier = mod,
                            scale = ClickableSurfaceDefaults.scale(focusedScale = 1.04f),
                            glow = rememberBrandFocusGlow(brandColor),
                            border = ClickableSurfaceDefaults.border(
                                border = Border(
                                    BorderStroke(
                                        if (isPlaying) 1.5.dp else 1.dp,
                                        if (isPlaying) colors.accent else colors.borderSubtle
                                    ),
                                    shape = RoundedCornerShape(12.dp)
                                ),
                                focusedBorder = Border(
                                    BorderStroke(2.5.dp, colors.accent),
                                    shape = RoundedCornerShape(12.dp)
                                )
                            ),
                            colors = ClickableSurfaceDefaults.colors(
                                containerColor = if (isPlaying) colors.accent.copy(alpha = 0.18f) else colors.surface800.copy(alpha = 0.85f),
                                focusedContainerColor = colors.surface800
                            ),
                            shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(12.dp))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "%02d".format(index + 1),
                                        color = if (isPlaying) colors.accent else colors.textSecondary,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = if (seniorMode) 14.sp else 12.sp
                                    )
                                    ChannelLogoBadge(channel = ch, width = 44.dp, height = 30.dp, cornerRadius = 7.dp)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = ch.name,
                                            color = if (isPlaying) colors.accent else colors.textPrimary,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = if (seniorMode) 16.sp else 13.5.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (!seniorMode) {
                                            Text(
                                                text = "${ch.group} • ${ch.quality}",
                                                color = colors.textSecondary,
                                                fontSize = 11.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        TvChannelHealthDot(health = channelHealthMap[ch.id])
                                        if (isPlaying) {
                                            LivePulseDot(isLive = true, modifier = Modifier.size(7.dp))
                                        }
                                    }
                                }

                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(5.dp)
                                                .clip(CircleShape)
                                                .background(colors.success)
                                        )
                                        Text(
                                            text = epg.nowTitle,
                                            color = colors.textPrimary,
                                            fontSize = if (seniorMode) 12.5.sp else 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (epg.remainingMinutes != null) {
                                            Text(
                                                text = "Còn ${epg.remainingMinutes}p",
                                                color = colors.accent,
                                                fontSize = 9.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                    EpgProgressBar(
                                        progress = epg.progress,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    if (!seniorMode) {
                                        Text(
                                            text = if (epg.nextStart.isNotEmpty()) {
                                                "Sắp phát ${epg.nextStart} • ${epg.nextTitle}"
                                            } else {
                                                "Sắp phát • ${epg.nextTitle}"
                                            },
                                            color = colors.textSecondary,
                                            fontSize = 10.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                TvFocusButton(
                    label = "Mở Kho kênh đầy đủ (◀/OK)",
                    onClick = onOpenFullGuide,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun TvStartupUpdateModal(
    update: UpdateCheckResult,
    otaDownload: OtaDownloadState,
    onDownload: () -> Unit,
    onInstall: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    val updateBtnFocus = remember { FocusRequester() }
    LaunchedEffect(update.latestVersionCode) {
        delay(100)
        runCatching { updateBtnFocus.requestFocus() }
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background950.copy(alpha = 0.84f))
            .onPreviewKeyEvent { ev ->
                if (ev.type == KeyEventType.KeyDown && (ev.key == Key.Back || ev.key == Key.Escape)) {
                    onDismiss()
                    true
                } else {
                    false
                }
            },
        contentAlignment = Alignment.Center
    ) {
        M3Surface(
            color = colors.surface900,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(2.dp, colors.accent),
            modifier = Modifier.widthIn(min = 520.dp, max = 680.dp)
        ) {
            val expandedMap = remember(update.latestVersionCode, update.currentVersionCode) {
                androidx.compose.runtime.mutableStateMapOf<Int, Boolean>().apply {
                    update.pendingEntries.forEachIndexed { idx, e -> put(e.versionCode, idx == 0) }
                }
            }
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(11.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SystemUpdate,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(26.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Có bản cập nhật mới v${update.latestVersionName}!",
                            color = colors.textPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = if (update.versionsBehind > 1) {
                                "Hiển thị đầy đủ ${update.versionsBehind} phiên bản từ máy bạn lên mới nhất (D-Pad ▲▼ cuộn, OK mở/thu gọn)"
                            } else {
                                "Bấm OK để tải và cài đặt tự động qua OTA"
                            },
                            color = colors.textSecondary,
                            fontSize = 11.5.sp
                        )
                    }
                }
                com.quangln.tv.ui.shared.SmartUpdateJourneyHeader(
                    update = update,
                    fallbackCurrentVersion = BuildConfig.VERSION_NAME,
                    accent = colors.accent
                )
                if (update.pendingEntries.isNotEmpty()) {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 270.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(update.pendingEntries, key = { it.versionCode }) { entry ->
                            val isLatest = entry.versionCode == update.pendingEntries.first().versionCode
                            val expanded = expandedMap[entry.versionCode] ?: isLatest
                            TvUpdateEntryCard(
                                entry = entry,
                                isLatest = isLatest,
                                expanded = expanded,
                                accent = colors.accent,
                                onToggle = { expandedMap[entry.versionCode] = !expanded }
                            )
                        }
                    }
                }
                com.quangln.tv.ui.shared.SmartUpdateProgressBlock(
                    otaDownload = otaDownload,
                    estimatedBytes = update.estimatedApkBytes,
                    accent = colors.accent
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TvFocusButton(
                        label = when {
                            otaDownload.downloadedFilePath != null -> "Cài đặt ngay"
                            otaDownload.isDownloading -> "Đang tải ${otaDownload.progressPercent}%..."
                            else -> "Cập nhật ngay"
                        },
                        selected = true,
                        modifier = Modifier
                            .weight(1f)
                            .focusRequester(updateBtnFocus),
                        onClick = {
                            when {
                                otaDownload.downloadedFilePath != null -> onInstall()
                                otaDownload.isDownloading -> Unit
                                else -> onDownload()
                            }
                        }
                    )
                    TvFocusButton(
                        label = "Để sau",
                        modifier = Modifier.weight(0.75f),
                        onClick = onDismiss
                    )
                }
            }
        }
    }
}

@Composable
private fun TvUpdateEntryCard(
    entry: com.quangln.tv.core.network.UpdateVersionEntry,
    isLatest: Boolean,
    expanded: Boolean,
    accent: Color,
    onToggle: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        val headerLabel = buildString {
            append(if (expanded) "▼ " else "▶ ")
            append("v${entry.versionName}")
            if (entry.date.isNotBlank()) append(" (${entry.date})")
            if (entry.title.isNotBlank()) append(" — ${entry.title}")
        }
        TvFocusButton(
            label = headerLabel,
            selected = isLatest,
            modifier = Modifier.fillMaxWidth(),
            onClick = onToggle
        )
        if (expanded) {
            val bullets = entry.highlights.ifEmpty {
                listOfNotNull(entry.rawNotes.takeIf { it.isNotBlank() })
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surface800.copy(alpha = 0.72f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                bullets.forEach { b ->
                    Text(
                        text = "• $b",
                        color = colors.textSecondary,
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp
                    )
                }
            }
        }
    }
}
