package com.quangln.tv.ui.mobile

import android.app.Activity
import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.CastConnected
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.quangln.tv.core.data.Channel
import com.quangln.tv.core.data.ChannelHealth
import com.quangln.tv.core.data.UpscaleMode
import com.quangln.tv.core.data.VideoAspectMode
import com.quangln.tv.core.data.VideoQualityCap
import com.quangln.tv.core.network.DiscoveredTv
import com.quangln.tv.core.player.SlotPlaybackState
import com.quangln.tv.core.player.VOD_PLAYBACK_SPEEDS
import com.quangln.tv.core.player.formatMediaTime
import com.quangln.tv.core.player.formatPlaybackSpeed
import com.quangln.tv.ui.shared.ChannelLogoBadge
import com.quangln.tv.ui.shared.LiveTvVietsubCaptionOverlay
import com.quangln.tv.ui.shared.QuanglnViewModel
import com.quangln.tv.ui.shared.VideoSlotSurface
import com.quangln.tv.ui.theme.LocalQuanglnColors
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MobileLiveScreen(
    viewModel: QuanglnViewModel,
    isFullscreen: Boolean,
    isInPipMode: Boolean,
    onBackToHome: () -> Unit,
    onEnterPip: () -> Unit,
    onToggleFullscreen: (Boolean) -> Unit,
    onOpenUtilitiesTab: () -> Unit,
    onRotateOrientation: () -> Unit = {},
    initialShowSearch: Boolean = false,
    onConsumeInitialSearch: () -> Unit = {}
) {
    val colors = LocalQuanglnColors.current
    val context = LocalContext.current
    val activity = context as? Activity

    val uiState by viewModel.coordinator.uiState.collectAsStateWithLifecycle()
    val showNerds by viewModel.showNerds.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val liveSubState by viewModel.liveTvVietsubState.collectAsStateWithLifecycle()
    val networkProfile by viewModel.networkProfile.collectAsStateWithLifecycle()
    val lastConnectedTvUrl by viewModel.lastConnectedTvUrl.collectAsStateWithLifecycle()

    val controller = viewModel.coordinator.controllers.first()
    val slotState = uiState.slotStates.firstOrNull()
    val activeChannel = slotState?.channel
    val isVod = slotState?.isVodPlayback == true || activeChannel?.id?.startsWith("vod_") == true
    val vodAccent = colors.accent
    val activeAspectMode = viewModel.getChannelAspectMode(activeChannel?.id)
    val activeQualityCap = viewModel.getChannelQualityCap(activeChannel?.id)

    var showVideoHud by remember { mutableStateOf(true) }
    var isTouchLocked by rememberSaveable { mutableStateOf(false) }
    var showSearchBar by rememberSaveable { mutableStateOf(false) }
    var isGridMode by rememberSaveable { mutableStateOf(false) }
    var showSourceSheet by remember { mutableStateOf(false) }
    var showToolsSheet by remember { mutableStateOf(false) }
    var showLiveVietsubSheet by remember { mutableStateOf(false) }
    var showCastSheet by remember { mutableStateOf(false) }
    var showFullscreenChannelDrawer by remember { mutableStateOf(false) }
    var showSpeedMenu by remember { mutableStateOf(false) }
    var hudInteractionTick by remember { mutableIntStateOf(0) }
    var gestureHint by remember { mutableStateOf<String?>(null) }
    var brightnessLevel by remember { mutableFloatStateOf(0.7f) }
    var volumeLevel by remember { mutableFloatStateOf(0.8f) }

    LaunchedEffect(initialShowSearch) {
        if (initialShowSearch) {
            showSearchBar = true
            onConsumeInitialSearch()
        }
    }

    LaunchedEffect(gestureHint) {
        if (gestureHint != null) {
            delay(900)
            gestureHint = null
        }
    }

    LaunchedEffect(
        showVideoHud,
        isTouchLocked,
        showFullscreenChannelDrawer,
        showSpeedMenu,
        slotState?.isPaused,
        isVod,
        hudInteractionTick
    ) {
        if (showVideoHud && !showFullscreenChannelDrawer && !showSpeedMenu && !(isVod && slotState?.isPaused == true)) {
            delay(if (isTouchLocked) 2500 else 4500)
            showVideoHud = false
        }
    }

    val liveRed = Color(0xFFEF4444)
    val scrubProgress = remember(slotState?.positionMs, slotState?.durationMs, slotState?.isAtLiveEdge, isVod) {
        val dur = slotState?.durationMs ?: 0L
        val pos = slotState?.positionMs ?: 0L
        when {
            isVod && dur > 0L -> (pos.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
            isVod -> 0f
            dur > 0L && slotState?.isAtLiveEdge == false -> (pos.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
            else -> 1f
        }
    }
    var userScrubValue by remember { mutableFloatStateOf(-1f) }
    val sliderDisplayValue = if (userScrubValue >= 0f) userScrubValue else scrubProgress

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background950)
    ) {
        if (!isFullscreen && !isInPipMode) {
            Spacer(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.Black)
                    .statusBarsPadding()
            )
        }

        // EDGE-TO-EDGE FULL-BLEED 16:9 PORTRAIT OR FULLSCREEN LANDSCAPE VIDEO
        Box(
            modifier = if (isFullscreen) {
                Modifier.fillMaxSize()
            } else {
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
            }
        ) {
            if (slotState != null) {
                VideoSlotSurface(
                    controller = controller,
                    slotState = slotState,
                    isActiveAudio = true,
                    showNerds = showNerds,
                    edgeToEdge = true,
                    showOverlayChrome = false,
                    isPipMode = isInPipMode,
                    hideNativeSubtitles = !isVod && liveSubState.enabled,
                    aspectMode = activeAspectMode,
                    modifier = Modifier.fillMaxSize(),
                    onSurfaceReady = { viewModel.registerSurfaceView(0, it) }
                )
            }

            if (!isInPipMode) {
                val gestureModifier = if (isTouchLocked) {
                    Modifier
                        .fillMaxSize()
                        .pointerInput(isTouchLocked) {
                            detectTapGestures(onTap = { showVideoHud = !showVideoHud })
                        }
                } else {
                    Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onTap = { showVideoHud = !showVideoHud },
                                onDoubleTap = { offset ->
                                    if (offset.x < size.width / 2f) {
                                        controller.seekRelative(-10_000L)
                                        gestureHint = "Tua lùi -10s"
                                    } else {
                                        controller.seekRelative(10_000L)
                                        gestureHint = "Tua tới +10s"
                                    }
                                }
                            )
                        }
                        .pointerInput(Unit) {
                            detectVerticalDragGestures(
                                onVerticalDrag = { change, dragAmount ->
                                    val x = change.position.x
                                    val delta = -dragAmount / 480f
                                    if (x < size.width / 2f) {
                                        brightnessLevel = (brightnessLevel + delta).coerceIn(0.1f, 1f)
                                        activity?.window?.attributes = activity?.window?.attributes?.apply {
                                            screenBrightness = brightnessLevel
                                        }
                                        gestureHint = "Độ sáng: ${(brightnessLevel * 100).toInt()}%"
                                    } else {
                                        volumeLevel = (volumeLevel + delta).coerceIn(0f, 1f)
                                        controller.setVolume(volumeLevel)
                                        gestureHint = "Âm lượng: ${(volumeLevel * 100).toInt()}%"
                                    }
                                },
                                onDragEnd = { gestureHint = null }
                            )
                        }
                        .pointerInput(isFullscreen, isVod) {
                            var startX = 0f
                            var totalDragX = 0f
                            var drawerOpened = false
                            detectHorizontalDragGestures(
                                onDragStart = { offset ->
                                    startX = offset.x
                                    totalDragX = 0f
                                    drawerOpened = false
                                },
                                onHorizontalDrag = { _, dragAmount ->
                                    totalDragX += dragAmount
                                    if (isFullscreen && !isVod && !drawerOpened && startX > size.width * 0.80f && totalDragX < -50f) {
                                        showFullscreenChannelDrawer = true
                                        drawerOpened = true
                                        gestureHint = null
                                    } else if (!isVod && !drawerOpened) {
                                        gestureHint = when {
                                            totalDragX < -70f -> "Thả để qua kênh sau →"
                                            totalDragX > 70f -> "← Thả để về kênh trước"
                                            else -> null
                                        }
                                    }
                                },
                                onDragCancel = { gestureHint = null },
                                onDragEnd = {
                                    if (!isVod && !drawerOpened) {
                                        when {
                                            totalDragX < -110f -> viewModel.zapRelative(1)
                                            totalDragX > 110f -> viewModel.zapRelative(-1)
                                        }
                                    }
                                    gestureHint = null
                                }
                            )
                        }
                }
                Box(modifier = gestureModifier)
            }

            if (!isVod && !isInPipMode && liveSubState.enabled) {
                LiveTvVietsubCaptionOverlay(
                    uiState = liveSubState,
                    fontSizeSp = settings.liveTvVietsubConfig.subtitleSizeSp,
                    showStatusPill = showVideoHud,
                    accent = colors.accent,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(
                            bottom = when {
                                isFullscreen && showVideoHud -> 124.dp
                                showVideoHud -> 46.dp
                                else -> 10.dp
                            }
                        )
                )
            }

            if (gestureHint != null && !isInPipMode) {
                Surface(
                    color = Color(0xD8020617),
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.align(Alignment.Center)
                ) {
                    Text(
                        text = gestureHint.orEmpty(),
                        color = colors.accent,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                    )
                }
            }

            if (showVideoHud && !isInPipMode) {
                if (isTouchLocked) {
                    Surface(
                        onClick = { isTouchLocked = false },
                        color = Color(0xDA020617),
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, colors.accent),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 16.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Rounded.Lock, contentDescription = null, tint = colors.accent, modifier = Modifier.size(15.dp))
                            Text(
                                text = "Đã khóa cảm ứng • Nhấn để mở",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                } else if (!isFullscreen) {
                    MobilePortraitVideoHud(
                        isVod = isVod,
                        isFavorite = activeChannel != null && activeChannel.id in settings.favoriteIds,
                        isTvConnected = lastConnectedTvUrl.isNotBlank(),
                        isPaused = slotState?.isPaused == true,
                        positionMs = slotState?.positionMs ?: 0L,
                        durationMs = slotState?.durationMs ?: 0L,
                        playbackSpeed = slotState?.playbackSpeed ?: 1.0f,
                        sliderDisplayValue = sliderDisplayValue,
                        vodAccent = vodAccent,
                        liveRed = liveRed,
                        onBackToHome = onBackToHome,
                        onOpenCastSheet = { showCastSheet = true },
                        onToggleFavorite = { activeChannel?.let { viewModel.toggleFavorite(it.id) } },
                        onOpenToolsSheet = { showToolsSheet = true },
                        onSeekRelative = { deltaMs ->
                            controller.seekRelative(deltaMs)
                            gestureHint = if (deltaMs < 0) "Tua lùi -10s" else "Tua tới +10s"
                            hudInteractionTick++
                        },
                        onTogglePlayPause = {
                            controller.togglePlayPause()
                            hudInteractionTick++
                        },
                        onScrubChange = {
                            userScrubValue = it
                            hudInteractionTick++
                        },
                        onScrubFinish = {
                            if (userScrubValue >= 0f) {
                                controller.seekToFraction(userScrubValue)
                                userScrubValue = -1f
                            }
                            hudInteractionTick++
                        },
                        onToggleSpeedMenu = { showSpeedMenu = !showSpeedMenu },
                        onToggleFullscreen = { onToggleFullscreen(true) },
                        onSeekToLiveEdge = { controller.seekToLiveEdge() }
                    )
                } else {
                    MobileFullscreenVideoHud(
                        activeChannel = activeChannel,
                        slotState = slotState,
                        isVod = isVod,
                        liveVietsubEnabled = liveSubState.enabled,
                        isFavorite = activeChannel != null && activeChannel.id in settings.favoriteIds,
                        isTvConnected = lastConnectedTvUrl.isNotBlank(),
                        seniorMode = settings.seniorMode,
                        activeAspectMode = activeAspectMode,
                        networkSummaryLabel = networkProfile.summaryLabel,
                        sliderDisplayValue = sliderDisplayValue,
                        vodAccent = vodAccent,
                        liveRed = liveRed,
                        onExitFullscreen = { onToggleFullscreen(false) },
                        onRotateOrientation = onRotateOrientation,
                        onOpenLiveVietsub = { showLiveVietsubSheet = true },
                        onOpenCastSheet = { showCastSheet = true },
                        onLockTouch = { isTouchLocked = true },
                        onToggleFavorite = { activeChannel?.let { viewModel.toggleFavorite(it.id) } },
                        onSeekRelative = { deltaMs ->
                            controller.seekRelative(deltaMs)
                            gestureHint = if (deltaMs < 0) "Tua lùi -10s" else "Tua tới +10s"
                            hudInteractionTick++
                        },
                        onTogglePlayPause = {
                            controller.togglePlayPause()
                            hudInteractionTick++
                        },
                        onScrubChange = {
                            userScrubValue = it
                            hudInteractionTick++
                        },
                        onScrubFinish = {
                            if (userScrubValue >= 0f) {
                                controller.seekToFraction(userScrubValue)
                                userScrubValue = -1f
                            }
                            hudInteractionTick++
                        },
                        onSeekToLiveEdge = { controller.seekToLiveEdge() },
                        onToggleSpeedMenu = { showSpeedMenu = !showSpeedMenu },
                        onCycleAspectMode = { activeChannel?.let { viewModel.cycleChannelAspectMode(it.id) } },
                        onOpenSourceSheet = { showSourceSheet = true },
                        onOpenChannelDrawer = { showFullscreenChannelDrawer = true },
                        onOpenToolsSheet = { showToolsSheet = true }
                    )
                }
            }

            if (showSpeedMenu && isVod && !isInPipMode) {
                MobileVodSpeedOverlay(
                    currentSpeed = slotState?.playbackSpeed ?: 1.0f,
                    vodAccent = vodAccent,
                    onSelectSpeed = { spd ->
                        controller.setPlaybackSpeed(spd)
                        gestureHint = "Tốc độ: ${formatPlaybackSpeed(spd)}"
                        showSpeedMenu = false
                        hudInteractionTick++
                    },
                    onDismiss = { showSpeedMenu = false }
                )
            }

            // Thin edge-to-edge bottom line in Portrait when HUD is hidden
            if (!isFullscreen && !isInPipMode && !(isVod && showVideoHud)) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(2.5.dp)
                        .background(Color.White.copy(alpha = 0.24f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(sliderDisplayValue.coerceIn(if (isVod) 0f else 0.05f, 1f))
                            .fillMaxHeight()
                            .background(if (isVod) vodAccent else liveRed)
                    )
                }
            }

            // In-Fullscreen Right Channel Picker Drawer
            if (isFullscreen && showFullscreenChannelDrawer && !isInPipMode) {
                MobileFullscreenChannelDrawer(
                    viewModel = viewModel,
                    activeChannelId = activeChannel?.id,
                    onDismiss = { showFullscreenChannelDrawer = false }
                )
            }
        }

        if (!isFullscreen && !isInPipMode) {
            MobilePortraitChannelBrowser(
                viewModel = viewModel,
                activeChannel = activeChannel,
                slotState = slotState,
                activeAspectMode = activeAspectMode,
                liveRed = liveRed,
                showSearchBar = showSearchBar,
                onToggleSearchBar = { showSearchBar = !showSearchBar },
                onCloseSearchBar = { showSearchBar = false },
                isGridMode = isGridMode,
                onToggleGridMode = { isGridMode = !isGridMode },
                onOpenSourceSheet = { showSourceSheet = true },
                modifier = Modifier.weight(1f)
            )
        }
    }

    if (showSourceSheet && activeChannel != null) {
        MobileStreamSourceSheet(
            viewModel = viewModel,
            activeChannel = activeChannel,
            slotState = slotState,
            networkSummaryLabel = networkProfile.summaryLabel,
            upscaleMode = settings.upscaleMode,
            onDismiss = { showSourceSheet = false }
        )
    }

    if (showToolsSheet) {
        MobilePlayerToolsSheet(
            viewModel = viewModel,
            activeChannel = activeChannel,
            slotState = slotState,
            isAudioOnly = uiState.isAudioOnly,
            showNerds = showNerds,
            liveVietsubEnabled = liveSubState.enabled,
            activeAspectMode = activeAspectMode,
            activeQualityCap = activeQualityCap,
            sleepTimerMinutes = settings.sleepTimerMinutes,
            onTriggerFailoverTest = {
                controller.triggerManualFailoverTest()
                showToolsSheet = false
            },
            onOpenLiveVietsub = {
                showToolsSheet = false
                showLiveVietsubSheet = true
            },
            onEnterPip = {
                showToolsSheet = false
                onEnterPip()
            },
            onOpenUtilitiesTab = {
                showToolsSheet = false
                onOpenUtilitiesTab()
            },
            onDismiss = { showToolsSheet = false }
        )
    }

    if (showLiveVietsubSheet && !isVod) {
        MobileLiveVietsubModal(
            viewModel = viewModel,
            uiState = liveSubState,
            config = settings.liveTvVietsubConfig,
            accent = colors.accent,
            onDismiss = { showLiveVietsubSheet = false }
        )
    }

    if (showCastSheet) {
        MobileCastToTvSheet(
            viewModel = viewModel,
            activeChannel = activeChannel,
            activeStreamIndex = slotState?.activeStreamIndex ?: 0,
            lastConnectedTvUrl = lastConnectedTvUrl,
            onDismiss = { showCastSheet = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MobilePortraitVideoHud(
    isVod: Boolean,
    isFavorite: Boolean,
    isTvConnected: Boolean,
    isPaused: Boolean,
    positionMs: Long,
    durationMs: Long,
    playbackSpeed: Float,
    sliderDisplayValue: Float,
    vodAccent: Color,
    liveRed: Color,
    onBackToHome: () -> Unit,
    onOpenCastSheet: () -> Unit,
    onToggleFavorite: () -> Unit,
    onOpenToolsSheet: () -> Unit,
    onSeekRelative: (Long) -> Unit,
    onTogglePlayPause: () -> Unit,
    onScrubChange: (Float) -> Unit,
    onScrubFinish: () -> Unit,
    onToggleSpeedMenu: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onSeekToLiveEdge: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color(0x8C020617),
                        Color.Transparent,
                        Color(0xB8020617)
                    )
                )
            )
    ) {
        HudIconCircle(
            icon = Icons.Rounded.KeyboardArrowDown,
            contentDescription = "Về Trang chủ",
            tint = Color.White,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp),
            onClick = onBackToHome
        )

        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            HudIconCircle(
                icon = if (isTvConnected) Icons.Rounded.CastConnected else Icons.Rounded.Cast,
                contentDescription = "Phát lên TV",
                tint = if (isTvConnected) colors.accent else Color.White,
                onClick = onOpenCastSheet
            )
            HudIconCircle(
                icon = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                contentDescription = "Yêu thích",
                tint = if (isFavorite) liveRed else Color.White,
                onClick = onToggleFavorite
            )
            HudIconCircle(
                icon = Icons.Rounded.MoreHoriz,
                contentDescription = "Tùy chọn",
                tint = Color.White,
                onClick = onOpenToolsSheet
            )
        }

        if (isVod) {
            Row(
                modifier = Modifier.align(Alignment.Center),
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.48f))
                        .clickable { onSeekRelative(-10_000L) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Replay10,
                        contentDescription = "Lùi 10 giây",
                        tint = Color.White,
                        modifier = Modifier.size(25.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.52f))
                        .clickable(onClick = onTogglePlayPause),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                        contentDescription = "Phát/Tạm dừng",
                        tint = Color.White,
                        modifier = Modifier.size(30.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.48f))
                        .clickable { onSeekRelative(10_000L) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Forward10,
                        contentDescription = "Tua 10 giây",
                        tint = Color.White,
                        modifier = Modifier.size(25.dp)
                    )
                }
            }

            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = 10.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = formatMediaTime(positionMs),
                    color = Color.White,
                    fontSize = 10.5.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false
                )
                Slider(
                    value = sliderDisplayValue,
                    onValueChange = onScrubChange,
                    onValueChangeFinished = onScrubFinish,
                    thumb = {
                        Box(
                            modifier = Modifier
                                .size(13.dp)
                                .clip(CircleShape)
                                .background(vodAccent)
                                .border(1.5.dp, Color.White, CircleShape)
                        )
                    },
                    colors = SliderDefaults.colors(
                        activeTrackColor = vodAccent,
                        inactiveTrackColor = Color.White.copy(alpha = 0.28f)
                    ),
                    modifier = Modifier.weight(1f).height(26.dp)
                )
                Text(
                    text = if (durationMs > 0L) formatMediaTime(durationMs) else "VOD",
                    color = Color.White,
                    fontSize = 10.5.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false
                )
                Surface(
                    onClick = onToggleSpeedMenu,
                    color = vodAccent.copy(alpha = 0.88f),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = formatPlaybackSpeed(playbackSpeed),
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                    )
                }
                HudIconCircle(
                    icon = Icons.Rounded.ScreenRotation,
                    contentDescription = "Xoay ngang",
                    tint = Color.White,
                    onClick = onToggleFullscreen
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.45f))
                    .clickable(onClick = onTogglePlayPause),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                    contentDescription = "Phát/Tạm dừng",
                    tint = Color.White,
                    modifier = Modifier.size(30.dp)
                )
            }

            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = 10.dp, bottom = 9.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = onSeekToLiveEdge,
                    color = Color(0xFFE11D48),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = "Đang phát sóng",
                        color = Color.White,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }

                HudIconCircle(
                    icon = Icons.Rounded.ScreenRotation,
                    contentDescription = "Xoay ngang",
                    tint = Color.White,
                    onClick = onToggleFullscreen
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MobileFullscreenVideoHud(
    activeChannel: Channel?,
    slotState: SlotPlaybackState?,
    isVod: Boolean,
    liveVietsubEnabled: Boolean,
    isFavorite: Boolean,
    isTvConnected: Boolean,
    seniorMode: Boolean,
    activeAspectMode: VideoAspectMode,
    networkSummaryLabel: String,
    sliderDisplayValue: Float,
    vodAccent: Color,
    liveRed: Color,
    onExitFullscreen: () -> Unit,
    onRotateOrientation: () -> Unit,
    onOpenLiveVietsub: () -> Unit,
    onOpenCastSheet: () -> Unit,
    onLockTouch: () -> Unit,
    onToggleFavorite: () -> Unit,
    onSeekRelative: (Long) -> Unit,
    onTogglePlayPause: () -> Unit,
    onScrubChange: (Float) -> Unit,
    onScrubFinish: () -> Unit,
    onSeekToLiveEdge: () -> Unit,
    onToggleSpeedMenu: () -> Unit,
    onCycleAspectMode: () -> Unit,
    onOpenSourceSheet: () -> Unit,
    onOpenChannelDrawer: () -> Unit,
    onOpenToolsSheet: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color(0x7A020617),
                        Color.Transparent,
                        Color(0xE6020617)
                    )
                )
            )
            .displayCutoutPadding()
    ) {
        HudIconCircle(
            icon = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = "Thu nhỏ",
            tint = Color.White,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(horizontal = 24.dp, vertical = 18.dp),
            onClick = onExitFullscreen
        )

        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(horizontal = 24.dp, vertical = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (!isVod) {
                HudIconCircle(
                    icon = Icons.Rounded.ClosedCaption,
                    contentDescription = "Vietsub Live TV",
                    tint = if (liveVietsubEnabled) colors.accent else Color.White,
                    onClick = onOpenLiveVietsub
                )
            }
            HudIconCircle(
                icon = if (isTvConnected) Icons.Rounded.CastConnected else Icons.Rounded.Cast,
                contentDescription = "Phát lên TV",
                tint = if (isTvConnected) colors.accent else Color.White,
                onClick = onOpenCastSheet
            )
            HudIconCircle(
                icon = Icons.Rounded.LockOpen,
                contentDescription = "Khóa cảm ứng",
                tint = Color.White,
                onClick = onLockTouch
            )
            HudIconCircle(
                icon = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                contentDescription = "Yêu thích",
                tint = if (isFavorite) liveRed else Color.White,
                onClick = onToggleFavorite
            )
        }

        if (isVod) {
            Row(
                modifier = Modifier.align(Alignment.Center),
                horizontalArrangement = Arrangement.spacedBy(28.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.50f))
                        .clickable { onSeekRelative(-10_000L) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Replay10, contentDescription = "Lùi 10s", tint = Color.White, modifier = Modifier.size(30.dp))
                }
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(vodAccent.copy(alpha = 0.85f))
                        .clickable(onClick = onTogglePlayPause),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (slotState?.isPaused == true) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                        contentDescription = "Phát/Tạm dừng",
                        tint = Color.White,
                        modifier = Modifier.size(34.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.50f))
                        .clickable { onSeekRelative(10_000L) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Forward10, contentDescription = "Tua 10s", tint = Color.White, modifier = Modifier.size(30.dp))
                }
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .then(if (!isLandscape) Modifier.navigationBarsPadding() else Modifier)
                .padding(start = if (isLandscape) 28.dp else 12.dp, end = if (isLandscape) 28.dp else 12.dp, bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (activeChannel != null) {
                Text(
                    text = activeChannel.name,
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val qualityLabel = slotState?.realQualityBadge?.ifBlank { activeChannel.quality } ?: activeChannel.quality
                val upscalePart = slotState?.upscaleBadge.orEmpty().let { if (it.isNotBlank()) " • $it" else "" }
                val fsSubtitle = if (isVod) {
                    val speedStr = formatPlaybackSpeed(slotState?.playbackSpeed ?: 1.0f)
                    val pausedStr = if (slotState?.isPaused == true) " • Đang tạm dừng" else ""
                    "Kho Phim VOD • $qualityLabel$upscalePart • Tốc độ $speedStr$pausedStr"
                } else if (seniorMode) {
                    "${activeChannel.group} • ${activeAspectMode.label}"
                } else {
                    "${activeChannel.group} • $qualityLabel$upscalePart • $networkSummaryLabel • Nguồn #${(slotState?.activeStreamIndex ?: 0) + 1}"
                }
                Text(
                    text = fsSubtitle,
                    color = Color(0xFFCBD5E1),
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val elapsedSec = ((slotState?.positionMs ?: 0L) / 1000L).toInt()
                val trackColor = if (isVod) vodAccent else liveRed
                Text(
                    text = if (isVod) formatMediaTime(slotState?.positionMs ?: 0L) else "%02d:%02d".format(elapsedSec / 60, elapsedSec % 60),
                    color = Color.White,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false
                )

                Slider(
                    value = sliderDisplayValue,
                    onValueChange = onScrubChange,
                    onValueChangeFinished = onScrubFinish,
                    thumb = {
                        Box(
                            modifier = Modifier
                                .size(16.dp)
                                .clip(CircleShape)
                                .background(trackColor)
                                .border(2.dp, Color.White, CircleShape)
                        )
                    },
                    colors = SliderDefaults.colors(
                        activeTrackColor = trackColor,
                        inactiveTrackColor = Color.White.copy(alpha = 0.28f)
                    ),
                    modifier = Modifier.weight(1f)
                )

                if (isVod) {
                    Text(
                        text = if ((slotState?.durationMs ?: 0L) > 0L) formatMediaTime(slotState?.durationMs ?: 0L) else "VOD",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false
                    )
                } else {
                    Surface(
                        onClick = onSeekToLiveEdge,
                        color = Color.Transparent
                    ) {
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
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            if (isVod) {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(if (isLandscape) 8.dp else 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        GlassControlPill(
                            icon = Icons.Rounded.Lock,
                            label = "Khóa",
                            compact = !isLandscape,
                            onClick = onLockTouch
                        )
                        GlassControlPill(
                            icon = Icons.Rounded.ScreenRotation,
                            label = "Xoay",
                            compact = !isLandscape,
                            onClick = onRotateOrientation
                        )
                        GlassControlPill(
                            icon = Icons.Rounded.AspectRatio,
                            label = activeAspectMode.label,
                            compact = !isLandscape,
                            onClick = onCycleAspectMode
                        )
                        GlassControlPill(
                            icon = Icons.Rounded.Speed,
                            label = formatPlaybackSpeed(slotState?.playbackSpeed ?: 1.0f),
                            compact = !isLandscape,
                            onClick = onToggleSpeedMenu
                        )
                        GlassControlPill(
                            icon = Icons.Rounded.Settings,
                            label = "Chất lượng",
                            compact = !isLandscape,
                            onClick = onOpenToolsSheet
                        )
                    }
                }
            } else {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(if (isLandscape) 8.dp else 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        GlassControlPill(
                            icon = Icons.Rounded.History,
                            label = "Nguồn phát",
                            compact = !isLandscape,
                            onClick = onOpenSourceSheet
                        )
                        GlassControlPill(
                            icon = Icons.Rounded.GridView,
                            label = "Chọn kênh",
                            compact = !isLandscape,
                            onClick = onOpenChannelDrawer
                        )
                        GlassControlPill(
                            icon = Icons.Rounded.ScreenRotation,
                            label = "Xoay",
                            compact = !isLandscape,
                            onClick = onRotateOrientation
                        )
                        GlassControlPill(
                            icon = Icons.Rounded.AspectRatio,
                            label = activeAspectMode.label,
                            compact = !isLandscape,
                            onClick = onCycleAspectMode
                        )
                        GlassControlPill(
                            icon = Icons.Rounded.Settings,
                            label = "Cài đặt",
                            compact = !isLandscape,
                            onClick = onOpenToolsSheet
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MobileVodSpeedOverlay(
    currentSpeed: Float,
    vodAccent: Color,
    onSelectSpeed: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.55f))
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = colors.surface900.copy(alpha = 0.96f),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.5.dp, vodAccent),
            modifier = Modifier
                .padding(16.dp)
                .clickable(enabled = false) {}
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Tốc độ phát video",
                    color = colors.textPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    VOD_PLAYBACK_SPEEDS.forEach { spd ->
                        val selected = kotlin.math.abs(currentSpeed - spd) < 0.05f
                        Surface(
                            onClick = { onSelectSpeed(spd) },
                            color = if (selected) vodAccent else colors.surface800,
                            shape = RoundedCornerShape(9.dp),
                            border = BorderStroke(1.dp, if (selected) vodAccent else colors.borderSubtle)
                        ) {
                            Text(
                                text = formatPlaybackSpeed(spd),
                                color = if (selected) Color.White else colors.textPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MobileStreamSourceSheet(
    viewModel: QuanglnViewModel,
    activeChannel: Channel,
    slotState: SlotPlaybackState?,
    networkSummaryLabel: String,
    upscaleMode: UpscaleMode,
    onDismiss: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    val deviceUpscaleProfile by viewModel.deviceUpscaleProfile.collectAsStateWithLifecycle()
    val probeResults by viewModel.streamProbeResults.collectAsStateWithLifecycle()
    val isProbing by viewModel.isProbingStreams.collectAsStateWithLifecycle()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.surface900
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Nguồn phát: ${activeChannel.name}",
                        color = colors.textPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = slotState?.routeSummary.orEmpty().ifBlank { networkSummaryLabel },
                        color = colors.textSecondary,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        onClick = { viewModel.cycleUpscaleMode() },
                        color = colors.accent.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(9.dp),
                        border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.45f))
                    ) {
                        val gpuBtnLabel = if (upscaleMode == UpscaleMode.AUTO) {
                            "GPU: Auto (${deviceUpscaleProfile.recommendedMode.shortLabel})"
                        } else {
                            "GPU: ${upscaleMode.shortLabel}"
                        }
                        Text(
                            text = gpuBtnLabel,
                            color = colors.accent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp)
                        )
                    }
                    OutlinedButton(
                        onClick = { viewModel.probeActiveChannelStreams() },
                        enabled = !isProbing
                    ) {
                        Icon(Icons.Rounded.Sensors, contentDescription = null, tint = colors.accent, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (isProbing) "Đang đo..." else "Đo nguồn",
                            color = colors.accent,
                            fontSize = 12.sp,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            activeChannel.streams.forEachIndexed { idx, stream ->
                val active = idx == (slotState?.activeStreamIndex ?: 0)
                val probe = probeResults[idx]
                Surface(
                    onClick = {
                        viewModel.selectStreamIndex(0, idx)
                        onDismiss()
                    },
                    color = if (active) colors.accent.copy(alpha = 0.16f) else colors.surface800,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(
                        if (active) 1.5.dp else 1.dp,
                        if (active) colors.accent else colors.borderSubtle
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = if (active) Icons.Rounded.CheckCircle else Icons.Rounded.SwapHoriz,
                            contentDescription = null,
                            tint = if (active) colors.accent else colors.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            val streamSpec = buildString {
                                append(stream.type.uppercase())
                                if (stream.height > 0) {
                                    append(" • ${stream.height}p")
                                    if (stream.fps >= 45f) append("50")
                                }
                                if (stream.ispTags.isNotEmpty()) {
                                    append(" • ${stream.ispTags.joinToString("/") { it.uppercase() }}")
                                }
                                append(if (stream.latencyMs > 0) " • ${stream.latencyMs}ms" else " • Dự phòng")
                            }
                            Text(
                                text = "Nguồn #${idx + 1}: ${stream.label}",
                                color = if (active) colors.accent else colors.textPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = streamSpec,
                                color = colors.textSecondary,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (probe != null) {
                            Surface(
                                color = if (probe.ok) colors.success.copy(alpha = 0.18f) else colors.danger.copy(alpha = 0.18f),
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Text(
                                    text = probe.statusText,
                                    color = if (probe.ok) colors.success else colors.danger,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MobilePlayerToolsSheet(
    viewModel: QuanglnViewModel,
    activeChannel: Channel?,
    slotState: SlotPlaybackState?,
    isAudioOnly: Boolean,
    showNerds: Boolean,
    liveVietsubEnabled: Boolean,
    activeAspectMode: VideoAspectMode,
    activeQualityCap: VideoQualityCap,
    sleepTimerMinutes: Int,
    onTriggerFailoverTest: () -> Unit,
    onOpenLiveVietsub: () -> Unit,
    onEnterPip: () -> Unit,
    onOpenUtilitiesTab: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    val sleepRemainingSeconds by viewModel.sleepRemainingSeconds.collectAsStateWithLifecycle()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.surface900
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Công cụ phát & Tiện ích", color = colors.textPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ActionPillButton(
                    icon = Icons.Rounded.Headphones,
                    label = if (isAudioOnly) "Tắt Nghe" else "Nghe nền",
                    selected = isAudioOnly,
                    accent = colors.accent,
                    modifier = Modifier.weight(1f),
                    onClick = { viewModel.toggleAudioOnly() }
                )
                ActionPillButton(
                    icon = Icons.Rounded.PhotoCamera,
                    label = "Chụp PNG",
                    selected = false,
                    accent = colors.accent,
                    modifier = Modifier.weight(1f),
                    onClick = { viewModel.captureSnapshot(0) }
                )
                ActionPillButton(
                    icon = Icons.Rounded.FiberManualRecord,
                    label = if (slotState?.isRecording == true) "Dừng DVR" else "Ghi DVR",
                    selected = slotState?.isRecording == true,
                    accent = colors.danger,
                    modifier = Modifier.weight(1f),
                    onClick = { viewModel.toggleDvr(0) }
                )
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ActionPillButton(
                    icon = Icons.Rounded.Bolt,
                    label = "Failover",
                    selected = false,
                    accent = colors.warning,
                    modifier = Modifier.weight(1f),
                    onClick = onTriggerFailoverTest
                )
                ActionPillButton(
                    icon = Icons.Rounded.BugReport,
                    label = "Nerds",
                    selected = showNerds,
                    accent = colors.accent,
                    modifier = Modifier.weight(1f),
                    onClick = { viewModel.toggleNerds() }
                )
                ActionPillButton(
                    icon = Icons.Rounded.PictureInPictureAlt,
                    label = "Thu nhỏ",
                    selected = false,
                    accent = colors.accent,
                    modifier = Modifier.weight(1f),
                    onClick = onEnterPip
                )
            }

            Text("Tỷ lệ màn hình & Chất lượng (Lưu riêng theo kênh)", color = colors.accent, fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ActionPillButton(
                    icon = Icons.Rounded.AspectRatio,
                    label = activeAspectMode.label,
                    selected = activeAspectMode.id != "fit",
                    accent = colors.accent,
                    modifier = Modifier.weight(1f),
                    onClick = { activeChannel?.let { viewModel.cycleChannelAspectMode(it.id) } }
                )
                ActionPillButton(
                    icon = Icons.Rounded.HighQuality,
                    label = "CL: ${activeQualityCap.label}",
                    selected = activeQualityCap.id != "auto",
                    accent = colors.accent,
                    modifier = Modifier.weight(1f),
                    onClick = { activeChannel?.let { viewModel.cycleChannelQualityCap(it.id) } }
                )
                if (slotState?.isVodPlayback != true) {
                    ActionPillButton(
                        icon = Icons.Rounded.ClosedCaption,
                        label = if (liveVietsubEnabled) "Vietsub: BẬT" else "Vietsub Live",
                        selected = liveVietsubEnabled,
                        accent = colors.accent,
                        modifier = Modifier.weight(1f),
                        onClick = onOpenLiveVietsub
                    )
                }
            }

            Text("Hẹn giờ tắt tự động (Sleep Timer)", color = colors.accent, fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(0 to "Tắt", 15 to "15p", 30 to "30p", 45 to "45p", 60 to "60p").forEach { (mins, label) ->
                    val sel = sleepTimerMinutes == mins && (mins == 0 || sleepRemainingSeconds > 0)
                    Surface(
                        onClick = { viewModel.setSleepTimer(mins) },
                        color = if (sel) colors.accent else colors.surface800,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(vertical = 8.dp)
                        ) {
                            Text(
                                text = label,
                                color = if (sel) colors.onAccent else colors.textPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            activeChannel?.let { ch ->
                Surface(
                    onClick = { viewModel.toggleChannelLock(ch.id) },
                    color = colors.surface800,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = if (ch.locked) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = colors.warning
                        )
                        Text(
                            text = if (ch.locked) "Gỡ khóa PIN khỏi ${ch.name}" else "Khóa PIN bảo vệ kênh ${ch.name}",
                            color = colors.textPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            Button(
                onClick = onOpenUtilitiesTab,
                colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.Widgets, contentDescription = null, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(6.dp))
                Text("Mở Trung tâm Tiện ích & DVR", fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MobileCastToTvSheet(
    viewModel: QuanglnViewModel,
    activeChannel: Channel?,
    activeStreamIndex: Int,
    lastConnectedTvUrl: String,
    onDismiss: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    val discoveredTvs by viewModel.discoveredTvs.collectAsStateWithLifecycle()
    val isDiscoveringTvs by viewModel.isDiscoveringTvs.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.discoverTvsOnLan()
    }
    var tvAddressInput by rememberSaveable { mutableStateOf(lastConnectedTvUrl) }
    var pausePhoneOnCast by rememberSaveable { mutableStateOf(true) }
    LaunchedEffect(discoveredTvs, lastConnectedTvUrl) {
        if (tvAddressInput.isBlank()) {
            tvAddressInput = lastConnectedTvUrl.ifBlank { discoveredTvs.firstOrNull()?.baseUrl.orEmpty() }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.surface900
    ) {
        MobileCastSheetContent(
            activeChannel = activeChannel,
            activeStreamIndex = activeStreamIndex,
            discoveredTvs = discoveredTvs,
            isDiscoveringTvs = isDiscoveringTvs,
            tvAddressInput = tvAddressInput,
            pausePhoneOnCast = pausePhoneOnCast,
            onTvAddressChange = { tvAddressInput = it },
            onPausePhoneChange = { pausePhoneOnCast = it },
            onDiscoverTvs = { viewModel.discoverTvsOnLan() },
            onCastToTv = { url ->
                tvAddressInput = url
                viewModel.castCurrentChannelToTv(url, pausePhoneOnSuccess = pausePhoneOnCast)
                onDismiss()
            },
            onSendRemoteCommand = { action -> viewModel.sendTvRemoteCommand(tvAddressInput, action) }
        )
    }
}

@Composable
private fun MobileCastSheetContent(
    activeChannel: Channel?,
    activeStreamIndex: Int,
    discoveredTvs: List<DiscoveredTv>,
    isDiscoveringTvs: Boolean,
    tvAddressInput: String,
    pausePhoneOnCast: Boolean,
    onTvAddressChange: (String) -> Unit,
    onPausePhoneChange: (Boolean) -> Unit,
    onDiscoverTvs: () -> Unit,
    onCastToTv: (String) -> Unit,
    onSendRemoteCommand: (String) -> Unit
) {
    val colors = LocalQuanglnColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.CastConnected, contentDescription = null, tint = colors.accent)
                Column {
                    Text(
                        text = "Phát kênh đang xem lên TV",
                        color = colors.textPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Chung mạng Wi-Fi / LAN với ứng dụng QUANGLN TV trên TV",
                        color = colors.textSecondary,
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            OutlinedButton(
                onClick = onDiscoverTvs,
                enabled = !isDiscoveringTvs
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, tint = colors.accent, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                    text = if (isDiscoveringTvs) "Đang tìm..." else "Tìm TV",
                    color = colors.accent,
                    fontSize = 12.sp,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        if (activeChannel != null) {
            Surface(
                color = colors.surface800,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.35f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ChannelLogoBadge(channel = activeChannel, width = 50.dp, height = 34.dp, cornerRadius = 8.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = activeChannel.name,
                            color = colors.textPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${activeChannel.group} • Nguồn #${activeStreamIndex + 1}",
                            color = colors.textSecondary,
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(
                        color = colors.accent.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = activeChannel.quality,
                            color = colors.accent,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }
        }

        MobileCastDiscoveredTvList(
            discoveredTvs = discoveredTvs,
            selectedUrl = tvAddressInput,
            isDiscoveringTvs = isDiscoveringTvs,
            onSelectTv = onCastToTv
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Tạm dừng trên điện thoại khi phát lên TV",
                color = colors.textPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f)
            )
            Switch(
                checked = pausePhoneOnCast,
                onCheckedChange = onPausePhoneChange,
                colors = SwitchDefaults.colors(checkedThumbColor = colors.onAccent, checkedTrackColor = colors.accent)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = tvAddressInput,
                onValueChange = onTvAddressChange,
                placeholder = { Text("192.168.1.x hoặc http://...:8788", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = colors.accent,
                    unfocusedBorderColor = colors.borderSubtle,
                    focusedTextColor = colors.textPrimary,
                    unfocusedTextColor = colors.textPrimary
                ),
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = { onCastToTv(tvAddressInput) },
                enabled = activeChannel != null && tvAddressInput.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)
            ) {
                Text("Phát lên TV", fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
            }
        }

        if (tvAddressInput.isNotBlank()) {
            MobileCastRemoteControlRow(onCommand = onSendRemoteCommand)
        }
        Spacer(Modifier.height(14.dp))
    }
}

@Composable
private fun MobileCastDiscoveredTvList(
    discoveredTvs: List<DiscoveredTv>,
    selectedUrl: String,
    isDiscoveringTvs: Boolean,
    onSelectTv: (String) -> Unit
) {
    val colors = LocalQuanglnColors.current
    if (discoveredTvs.isNotEmpty()) {
        Text(
            text = "Android TV tìm thấy trên Wi-Fi (${discoveredTvs.size}):",
            color = colors.textSecondary,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            discoveredTvs.forEach { tv ->
                val selected = selectedUrl == tv.baseUrl
                Surface(
                    onClick = { onSelectTv(tv.baseUrl) },
                    color = if (selected) colors.accent.copy(alpha = 0.16f) else colors.surface800,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, if (selected) colors.accent else colors.borderSubtle)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Rounded.Tv, contentDescription = null, tint = colors.accent, modifier = Modifier.size(22.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tv.name,
                                color = colors.textPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = tv.baseUrl,
                                color = colors.textSecondary,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Surface(
                            color = colors.accent,
                            shape = RoundedCornerShape(9.dp)
                        ) {
                            Text(
                                text = "Phát ngay",
                                color = colors.onAccent,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }
    } else if (!isDiscoveringTvs) {
        Surface(
            color = colors.surface800.copy(alpha = 0.7f),
            shape = RoundedCornerShape(11.dp),
            border = BorderStroke(1.dp, colors.borderSubtle)
        ) {
            Text(
                text = "Chưa tự thấy TV? Hãy mở app QUANGLN TV v4.0.0 trên Android TV (cùng Wi-Fi) hoặc nhập địa chỉ IP của TV bên dưới.",
                color = colors.textSecondary,
                fontSize = 12.sp,
                modifier = Modifier.padding(12.dp)
            )
        }
    }
}

@Composable
private fun MobileCastRemoteControlRow(onCommand: (String) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        OutlinedButton(
            onClick = { onCommand("zap_up") },
            modifier = Modifier.weight(1f)
        ) {
            Icon(Icons.Rounded.SkipPrevious, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(3.dp))
            Text("Trước", fontSize = 11.5.sp, maxLines = 1, softWrap = false)
        }
        OutlinedButton(
            onClick = { onCommand("zap_down") },
            modifier = Modifier.weight(1f)
        ) {
            Icon(Icons.Rounded.SkipNext, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(3.dp))
            Text("Sau", fontSize = 11.5.sp, maxLines = 1, softWrap = false)
        }
        OutlinedButton(
            onClick = { onCommand("play_pause") },
            modifier = Modifier.weight(1f)
        ) {
            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(3.dp))
            Text("Phát/Dừng", fontSize = 11.5.sp, maxLines = 1, softWrap = false)
        }
        OutlinedButton(
            onClick = { onCommand("mute") },
            modifier = Modifier.weight(1f)
        ) {
            Icon(Icons.AutoMirrored.Rounded.VolumeOff, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(3.dp))
            Text("Tiếng", fontSize = 11.5.sp, maxLines = 1, softWrap = false)
        }
    }
}

@Composable
private fun MobileFullscreenChannelDrawer(
    viewModel: QuanglnViewModel,
    activeChannelId: String?,
    onDismiss: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    val allChannels by viewModel.allChannels.collectAsStateWithLifecycle()
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.45f))
            .clickable(onClick = onDismiss)
    ) {
        Surface(
            color = colors.surface900.copy(alpha = 0.96f),
            shape = RoundedCornerShape(topStart = 18.dp, bottomStart = 18.dp),
            border = BorderStroke(1.dp, colors.borderSubtle),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .width(300.dp)
                .fillMaxHeight()
                .clickable(enabled = false) {}
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Chọn nhanh kênh", color = colors.textPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Đóng", tint = colors.textSecondary)
                    }
                }
                Spacer(Modifier.height(6.dp))
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(allChannels, key = { "fs_${it.id}" }) { ch ->
                        val playing = ch.id == activeChannelId
                        Surface(
                            onClick = {
                                viewModel.selectChannel(ch, 0)
                                onDismiss()
                            },
                            color = if (playing) colors.accent.copy(alpha = 0.16f) else colors.surface800,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, if (playing) colors.accent else colors.borderSubtle)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    color = colors.logoTileBg,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.size(width = 52.dp, height = 34.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        ChannelLogoBadge(channel = ch, width = 44.dp, height = 28.dp, cornerRadius = 6.dp, showFrame = false)
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = ch.name,
                                        color = if (playing) colors.accent else colors.textPrimary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${ch.group} • ${ch.quality}",
                                        color = colors.textSecondary,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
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
private fun MobilePortraitChannelBrowser(
    viewModel: QuanglnViewModel,
    activeChannel: Channel?,
    slotState: SlotPlaybackState?,
    activeAspectMode: VideoAspectMode,
    liveRed: Color,
    showSearchBar: Boolean,
    onToggleSearchBar: () -> Unit,
    onCloseSearchBar: () -> Unit,
    isGridMode: Boolean,
    onToggleGridMode: () -> Unit,
    onOpenSourceSheet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalQuanglnColors.current
    val configuration = LocalConfiguration.current
    val gridCols = if (configuration.screenWidthDp >= 600) 5 else 3
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    val channels by viewModel.filteredChannels.collectAsStateWithLifecycle()
    val allChannels by viewModel.allChannels.collectAsStateWithLifecycle()
    val selectedGroup by viewModel.selectedGroup.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val liveSubState by viewModel.liveTvVietsubState.collectAsStateWithLifecycle()
    val networkProfile by viewModel.networkProfile.collectAsStateWithLifecycle()
    val channelHealthMap by viewModel.channelHealthMap.collectAsStateWithLifecycle()
    val isScanningHealth by viewModel.isScanningHealth.collectAsStateWithLifecycle()

    val groups = remember(allChannels) {
        val hasAdult18 = allChannels.any { it.isAdult18Plus }
        val hasMature = allChannels.any { it.isMature16Plus }
        buildList {
            add("Tất cả")
            add("★ Yêu thích")
            add("Vừa xem")
            if (hasAdult18) add("Nội dung 18+")
            if (hasMature) add("Giải trí 16+")
            addAll(allChannels.map { it.group }.distinct())
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        if (activeChannel != null) {
            val isFav = activeChannel.id in settings.favoriteIds
            val latencyMs = slotState?.activeStream?.latencyMs ?: 0
            Surface(
                color = colors.surface900,
                border = if (colors.isDark) null else BorderStroke(1.dp, colors.borderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        color = colors.logoTileBg,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.size(width = 64.dp, height = 40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            ChannelLogoBadge(
                                channel = activeChannel,
                                width = 56.dp,
                                height = 34.dp,
                                cornerRadius = 8.dp,
                                showFrame = false
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        val qualityLabel = slotState?.realQualityBadge?.ifBlank { activeChannel.quality } ?: activeChannel.quality
                        val upscalePart = slotState?.upscaleBadge.orEmpty().let { if (it.isNotBlank()) " • $it" else "" }
                        Text(
                            text = if (settings.seniorMode) {
                                "${activeChannel.group} • ${activeAspectMode.label}"
                            } else {
                                "${activeChannel.group} • $qualityLabel$upscalePart • ${networkProfile.summaryLabel} • ${latencyMs}ms"
                            },
                            color = colors.textSecondary,
                            fontSize = if (settings.seniorMode) 12.5.sp else 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = activeChannel.name,
                            color = colors.textPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = if (settings.seniorMode) 18.sp else 15.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(
                        onClick = { viewModel.toggleFavorite(activeChannel.id) },
                        color = colors.surface800,
                        shape = CircleShape,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = "Yêu thích",
                                tint = if (isFav) liveRed else colors.textPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = onOpenSourceSheet,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(Icons.Rounded.Tune, contentDescription = "Nguồn & Công cụ", tint = colors.textPrimary)
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LazyRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                items(groups, key = { it }) { grp ->
                    val sel = grp == selectedGroup
                    Surface(
                        onClick = { viewModel.selectGroup(grp) },
                        color = if (sel) colors.selectedChipBg else colors.surface900,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, if (sel) colors.selectedChipBg else colors.borderSubtle)
                    ) {
                        Text(
                            text = grp,
                            color = if (sel) colors.selectedChipText else colors.textPrimary,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp)
                        )
                    }
                }
            }

            Surface(
                onClick = { viewModel.scanFilteredChannelsHealth() },
                color = colors.surface900,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, if (isScanningHealth) colors.accent else colors.borderSubtle),
                modifier = Modifier.size(36.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Sensors,
                        contentDescription = "Quét kênh sống",
                        tint = if (isScanningHealth) colors.warning else colors.success,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Surface(
                onClick = onToggleSearchBar,
                color = colors.surface900,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, colors.borderSubtle),
                modifier = Modifier.size(36.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Search, contentDescription = "Tìm kênh", tint = colors.accent, modifier = Modifier.size(18.dp))
                }
            }

            Surface(
                onClick = onToggleGridMode,
                color = colors.surface900,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, colors.borderSubtle),
                modifier = Modifier.size(36.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isGridMode) Icons.AutoMirrored.Rounded.ViewList else Icons.Rounded.GridView,
                        contentDescription = "Đổi kiểu xem",
                        tint = colors.accent,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        if (showSearchBar) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { viewModel.updateSearchQuery(it) },
                placeholder = { Text("Tìm kênh không dấu (vtv1, htv7, thvl...)", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = colors.accent) },
                trailingIcon = {
                    IconButton(onClick = {
                        if (searchQuery.isNotEmpty()) viewModel.updateSearchQuery("") else onCloseSearchBar()
                    }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Đóng", tint = colors.textSecondary)
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = colors.accent,
                    unfocusedBorderColor = colors.borderSubtle,
                    focusedContainerColor = colors.surface900,
                    unfocusedContainerColor = colors.surface900,
                    focusedTextColor = colors.textPrimary,
                    unfocusedTextColor = colors.textPrimary,
                    focusedPlaceholderColor = colors.textSecondary,
                    unfocusedPlaceholderColor = colors.textSecondary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, bottom = 6.dp)
            )
        }

        if (!isGridMode) {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 112.dp + navBarBottom),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(channels, key = { it.id }) { ch ->
                    val isPlaying = activeChannel?.id == ch.id
                    val isFav = ch.id in settings.favoriteIds
                    val latencyMs = ch.streams.minOfOrNull { it.latencyMs } ?: 0
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.selectChannel(ch, 0) },
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = colors.logoTileBg,
                            shape = RoundedCornerShape(10.dp),
                            border = if (isPlaying) {
                                BorderStroke(1.2.dp, colors.accent)
                            } else if (!colors.isDark) {
                                BorderStroke(1.dp, colors.borderSubtle)
                            } else null,
                            modifier = Modifier.size(width = 86.dp, height = 64.dp)
                        ) {
                            Box(modifier = Modifier.fillMaxSize()) {
                                if (isPlaying) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.CenterStart)
                                            .width(3.5.dp)
                                            .fillMaxHeight()
                                            .background(liveRed)
                                    )
                                }
                                ChannelLogoBadge(
                                    channel = ch,
                                    modifier = Modifier.align(Alignment.Center),
                                    width = 72.dp,
                                    height = 44.dp,
                                    cornerRadius = 8.dp,
                                    showFrame = false
                                )
                            }
                        }

                        Surface(
                            color = colors.surfaceCardAlt,
                            shape = RoundedCornerShape(10.dp),
                            border = if (isPlaying) {
                                BorderStroke(1.2.dp, colors.accent.copy(alpha = 0.65f))
                            } else if (!colors.isDark) {
                                BorderStroke(1.dp, colors.borderSubtle)
                            } else null,
                            modifier = Modifier
                                .weight(1f)
                                .height(64.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val chHealth = channelHealthMap[ch.id] ?: ChannelHealth.UNKNOWN
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        if (chHealth != ChannelHealth.UNKNOWN) {
                                            Box(
                                                modifier = Modifier
                                                    .size(7.dp)
                                                    .clip(CircleShape)
                                                    .background(if (chHealth == ChannelHealth.ALIVE) colors.success else colors.danger)
                                            )
                                        }
                                        Text(
                                            text = if (settings.seniorMode) {
                                                ch.group
                                            } else if (chHealth == ChannelHealth.DEAD) {
                                                "${ch.group} • Lỗi tín hiệu"
                                            } else {
                                                "${ch.group} • ${ch.quality} • ${latencyMs}ms"
                                            },
                                            color = if (chHealth == ChannelHealth.DEAD) colors.danger else colors.textSecondary,
                                            fontSize = if (settings.seniorMode) 12.sp else 11.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        if (ch.locked) {
                                            Icon(Icons.Rounded.Lock, contentDescription = null, tint = colors.warning, modifier = Modifier.size(13.dp))
                                        }
                                        if (isFav) {
                                            Icon(Icons.Rounded.Star, contentDescription = null, tint = colors.warning, modifier = Modifier.size(13.dp))
                                        }
                                    }
                                }
                                Text(
                                    text = ch.name,
                                    color = if (isPlaying) colors.accent else colors.textPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = if (settings.seniorMode) 16.5.sp else 14.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(2.5.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(colors.borderSubtle.copy(alpha = 0.45f))
                                ) {
                                    if (isPlaying) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(0.85f)
                                                .fillMaxHeight()
                                                .background(liveRed)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(gridCols),
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 112.dp + navBarBottom),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(channels, key = { it.id }) { ch ->
                    val isPlaying = activeChannel?.id == ch.id
                    val isFav = ch.id in settings.favoriteIds
                    Surface(
                        onClick = { viewModel.selectChannel(ch, 0) },
                        color = if (isPlaying) colors.accent.copy(alpha = 0.14f) else colors.surface900,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            if (isPlaying) 1.5.dp else 1.dp,
                            if (isPlaying) colors.accent else colors.borderSubtle
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(modifier = Modifier.fillMaxWidth()) {
                                Surface(
                                    color = colors.logoTileBg,
                                    shape = RoundedCornerShape(10.dp),
                                    border = if (!colors.isDark) BorderStroke(1.dp, colors.borderSubtle.copy(alpha = 0.7f)) else null,
                                    modifier = Modifier
                                        .align(Alignment.Center)
                                        .size(width = 76.dp, height = 46.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        ChannelLogoBadge(
                                            channel = ch,
                                            width = 66.dp,
                                            height = 36.dp,
                                            cornerRadius = 8.dp,
                                            showFrame = false
                                        )
                                    }
                                }
                                if (ch.locked) {
                                    Icon(
                                        Icons.Rounded.Lock,
                                        contentDescription = null,
                                        tint = colors.warning,
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .size(13.dp)
                                    )
                                }
                                if (isFav) {
                                    Icon(
                                        Icons.Rounded.Star,
                                        contentDescription = null,
                                        tint = colors.warning,
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .size(13.dp)
                                    )
                                }
                            }
                            Text(
                                text = ch.name,
                                color = if (isPlaying) colors.accent else colors.textPrimary,
                                fontSize = if (settings.seniorMode) 13.5.sp else 11.5.sp,
                                fontWeight = if (isPlaying) FontWeight.Bold else FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                            if (!settings.seniorMode) {
                                Text(
                                    text = "${ch.quality} • ${ch.streams.size} nguồn",
                                    color = colors.textSecondary,
                                    fontSize = 9.5.sp,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HudIconCircle(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.52f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(19.dp))
    }
}

@Composable
private fun GlassControlPill(
    icon: ImageVector,
    label: String,
    compact: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = Color(0xCC242D3D),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = if (compact) 8.dp else 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 7.dp)
        ) {
            Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(if (compact) 15.dp else 17.dp))
            Text(
                text = label,
                color = Color.White,
                fontSize = if (compact) 11.sp else 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun ActionPillButton(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    Surface(
        onClick = onClick,
        color = if (selected) accent.copy(alpha = 0.2f) else colors.surface800,
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(1.dp, if (selected) accent else colors.borderSubtle),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) accent else colors.textSecondary,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                color = if (selected) accent else colors.textPrimary,
                fontSize = 11.5.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
