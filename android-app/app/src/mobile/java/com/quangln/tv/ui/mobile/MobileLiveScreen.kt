package com.quangln.tv.ui.mobile

import android.app.Activity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import com.quangln.tv.core.data.ChannelHealth
import com.quangln.tv.core.data.UpscaleMode
import com.quangln.tv.core.player.VOD_PLAYBACK_SPEEDS
import com.quangln.tv.core.player.formatMediaTime
import com.quangln.tv.core.player.formatPlaybackSpeed
import com.quangln.tv.ui.shared.ChannelLogoBadge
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
    initialShowSearch: Boolean = false,
    onConsumeInitialSearch: () -> Unit = {}
) {
    val colors = LocalQuanglnColors.current
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val gridCols = if (configuration.screenWidthDp >= 600) 5 else 3
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val activity = context as? Activity

    val uiState by viewModel.coordinator.uiState.collectAsStateWithLifecycle()
    val channels by viewModel.filteredChannels.collectAsStateWithLifecycle()
    val allChannels by viewModel.allChannels.collectAsStateWithLifecycle()
    val selectedGroup by viewModel.selectedGroup.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val groups = remember(allChannels) {
        val hasMature = allChannels.any { it.isMature16Plus }
        buildList {
            add("Tất cả")
            add("★ Yêu thích")
            add("Vừa xem")
            if (hasMature) add("Giải trí 16+")
            addAll(allChannels.map { it.group }.distinct())
        }
    }
    val showNerds by viewModel.showNerds.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val networkProfile by viewModel.networkProfile.collectAsStateWithLifecycle()
    val deviceUpscaleProfile by viewModel.deviceUpscaleProfile.collectAsStateWithLifecycle()
    val sleepRemaining by viewModel.sleepRemainingSeconds.collectAsStateWithLifecycle()
    val probeResults by viewModel.streamProbeResults.collectAsStateWithLifecycle()
    val isProbing by viewModel.isProbingStreams.collectAsStateWithLifecycle()
    val channelHealthMap by viewModel.channelHealthMap.collectAsStateWithLifecycle()
    val isScanningHealth by viewModel.isScanningHealth.collectAsStateWithLifecycle()
    val discoveredTvs by viewModel.discoveredTvs.collectAsStateWithLifecycle()
    val isDiscoveringTvs by viewModel.isDiscoveringTvs.collectAsStateWithLifecycle()
    val lastConnectedTvUrl by viewModel.lastConnectedTvUrl.collectAsStateWithLifecycle()

    val controller = viewModel.coordinator.controllers.first()
    val slotState = uiState.slotStates.firstOrNull()
    val activeChannel = slotState?.channel
    val isVod = slotState?.isVodPlayback == true || activeChannel?.id?.startsWith("vod_") == true
    val vodAccent = Color(0xFF8B5CF6)
    val activeAspectMode = viewModel.getChannelAspectMode(activeChannel?.id)
    val activeQualityCap = viewModel.getChannelQualityCap(activeChannel?.id)

    var showVideoHud by remember { mutableStateOf(true) }
    var isTouchLocked by rememberSaveable { mutableStateOf(false) }
    var showSearchBar by rememberSaveable { mutableStateOf(false) }
    var isGridMode by rememberSaveable { mutableStateOf(false) }
    var showSourceSheet by remember { mutableStateOf(false) }
    var showToolsSheet by remember { mutableStateOf(false) }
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
                    // SCREENSHOT 2 PORTRAIT VIDEO HUD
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
                            val isFav = activeChannel != null && activeChannel.id in settings.favoriteIds
                            HudIconCircle(
                                icon = if (lastConnectedTvUrl.isNotBlank()) Icons.Rounded.CastConnected else Icons.Rounded.Cast,
                                contentDescription = "Phát lên TV",
                                tint = if (lastConnectedTvUrl.isNotBlank()) colors.accent else Color.White,
                                onClick = { showCastSheet = true }
                            )
                            HudIconCircle(
                                icon = if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = "Yêu thích",
                                tint = if (isFav) liveRed else Color.White,
                                onClick = { activeChannel?.let { viewModel.toggleFavorite(it.id) } }
                            )
                            HudIconCircle(
                                icon = Icons.Rounded.MoreHoriz,
                                contentDescription = "Tùy chọn",
                                tint = Color.White,
                                onClick = { showToolsSheet = true }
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
                                        .clickable {
                                            controller.seekRelative(-10_000L)
                                            gestureHint = "Tua lùi -10s"
                                            hudInteractionTick++
                                        },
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
                                        .clickable {
                                            controller.togglePlayPause()
                                            hudInteractionTick++
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (slotState?.isPaused == true) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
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
                                        .clickable {
                                            controller.seekRelative(10_000L)
                                            gestureHint = "Tua tới +10s"
                                            hudInteractionTick++
                                        },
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
                                    text = formatMediaTime(slotState?.positionMs ?: 0L),
                                    color = Color.White,
                                    fontSize = 10.5.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                                Slider(
                                    value = sliderDisplayValue,
                                    onValueChange = {
                                        userScrubValue = it
                                        hudInteractionTick++
                                    },
                                    onValueChangeFinished = {
                                        if (userScrubValue >= 0f) {
                                            controller.seekToFraction(userScrubValue)
                                            userScrubValue = -1f
                                        }
                                        hudInteractionTick++
                                    },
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
                                    text = if ((slotState?.durationMs ?: 0L) > 0L) formatMediaTime(slotState?.durationMs ?: 0L) else "VOD",
                                    color = Color.White,
                                    fontSize = 10.5.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                                Surface(
                                    onClick = { showSpeedMenu = !showSpeedMenu },
                                    color = vodAccent.copy(alpha = 0.88f),
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = formatPlaybackSpeed(slotState?.playbackSpeed ?: 1.0f),
                                        color = Color.White,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                                    )
                                }
                                HudIconCircle(
                                    icon = Icons.Rounded.Fullscreen,
                                    contentDescription = "Toàn màn hình",
                                    tint = Color.White,
                                    onClick = { onToggleFullscreen(true) }
                                )
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .size(54.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.45f))
                                    .clickable { controller.togglePlayPause() },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (slotState?.isPaused == true) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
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
                                    onClick = { controller.seekToLiveEdge() },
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
                                    icon = Icons.Rounded.Fullscreen,
                                    contentDescription = "Toàn màn hình",
                                    tint = Color.White,
                                    onClick = { onToggleFullscreen(true) }
                                )
                            }
                        }
                    }
                } else {
                    // SCREENSHOT 1 FULLSCREEN LANDSCAPE CINEMA HUD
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
                            onClick = { onToggleFullscreen(false) }
                        )

                        Row(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(horizontal = 24.dp, vertical = 18.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            HudIconCircle(
                                icon = if (lastConnectedTvUrl.isNotBlank()) Icons.Rounded.CastConnected else Icons.Rounded.Cast,
                                contentDescription = "Phát lên TV",
                                tint = if (lastConnectedTvUrl.isNotBlank()) colors.accent else Color.White,
                                onClick = { showCastSheet = true }
                            )
                            HudIconCircle(
                                icon = Icons.Rounded.LockOpen,
                                contentDescription = "Khóa cảm ứng",
                                tint = Color.White,
                                onClick = { isTouchLocked = true }
                            )
                            val isFav = activeChannel != null && activeChannel.id in settings.favoriteIds
                            HudIconCircle(
                                icon = if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = "Yêu thích",
                                tint = if (isFav) liveRed else Color.White,
                                onClick = { activeChannel?.let { viewModel.toggleFavorite(it.id) } }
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
                                        .clickable {
                                            controller.seekRelative(-10_000L)
                                            gestureHint = "Tua lùi -10s"
                                            hudInteractionTick++
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.Replay10, contentDescription = "Lùi 10s", tint = Color.White, modifier = Modifier.size(30.dp))
                                }
                                Box(
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(CircleShape)
                                        .background(vodAccent.copy(alpha = 0.85f))
                                        .clickable {
                                            controller.togglePlayPause()
                                            hudInteractionTick++
                                        },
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
                                        .clickable {
                                            controller.seekRelative(10_000L)
                                            gestureHint = "Tua tới +10s"
                                            hudInteractionTick++
                                        },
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
                                .padding(start = 28.dp, end = 28.dp, bottom = 18.dp),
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
                                } else if (settings.seniorMode) {
                                    "${activeChannel.group} • ${activeAspectMode.label}"
                                } else {
                                    "${activeChannel.group} • $qualityLabel$upscalePart • ${networkProfile.summaryLabel} • Nguồn #${(slotState?.activeStreamIndex ?: 0) + 1}"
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
                                    onValueChange = {
                                        userScrubValue = it
                                        hudInteractionTick++
                                    },
                                    onValueChangeFinished = {
                                        if (userScrubValue >= 0f) {
                                            controller.seekToFraction(userScrubValue)
                                            userScrubValue = -1f
                                        }
                                        hudInteractionTick++
                                    },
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
                                        onClick = { controller.seekToLiveEdge() },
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
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    GlassControlPill(
                                        icon = Icons.Rounded.Replay10,
                                        label = "-10s",
                                        onClick = {
                                            controller.seekRelative(-10_000L)
                                            gestureHint = "Tua lùi -10s"
                                            hudInteractionTick++
                                        }
                                    )
                                    GlassControlPill(
                                        icon = if (slotState?.isPaused == true) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                        label = if (slotState?.isPaused == true) "Phát" else "Tạm dừng",
                                        onClick = {
                                            controller.togglePlayPause()
                                            hudInteractionTick++
                                        }
                                    )
                                    GlassControlPill(
                                        icon = Icons.Rounded.Forward10,
                                        label = "+10s",
                                        onClick = {
                                            controller.seekRelative(10_000L)
                                            gestureHint = "Tua tới +10s"
                                            hudInteractionTick++
                                        }
                                    )
                                    GlassControlPill(
                                        icon = Icons.Rounded.Speed,
                                        label = formatPlaybackSpeed(slotState?.playbackSpeed ?: 1.0f),
                                        onClick = { showSpeedMenu = !showSpeedMenu }
                                    )
                                    GlassControlPill(
                                        icon = Icons.Rounded.AspectRatio,
                                        label = activeAspectMode.label,
                                        onClick = { activeChannel?.let { viewModel.cycleChannelAspectMode(it.id) } }
                                    )
                                }
                            } else {
                                // 3 Frosted Glass Pill Buttons matching Screenshot 1
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    GlassControlPill(
                                        icon = Icons.Rounded.History,
                                        label = "Nguồn phát",
                                        onClick = { showSourceSheet = true }
                                    )
                                    GlassControlPill(
                                        icon = Icons.Rounded.GridView,
                                        label = "Chọn kênh",
                                        onClick = { showFullscreenChannelDrawer = true }
                                    )
                                    GlassControlPill(
                                        icon = Icons.Rounded.AspectRatio,
                                        label = activeAspectMode.label,
                                        onClick = { activeChannel?.let { viewModel.cycleChannelAspectMode(it.id) } }
                                    )
                                    GlassControlPill(
                                        icon = Icons.Rounded.Settings,
                                        label = "Cài đặt",
                                        onClick = { showToolsSheet = true }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (showSpeedMenu && isVod && !isInPipMode) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.55f))
                        .clickable { showSpeedMenu = false },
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
                                val curSpeed = slotState?.playbackSpeed ?: 1.0f
                                VOD_PLAYBACK_SPEEDS.forEach { spd ->
                                    val selected = kotlin.math.abs(curSpeed - spd) < 0.05f
                                    Surface(
                                        onClick = {
                                            controller.setPlaybackSpeed(spd)
                                            gestureHint = "Tốc độ: ${formatPlaybackSpeed(spd)}"
                                            showSpeedMenu = false
                                            hudInteractionTick++
                                        },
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
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.45f))
                        .clickable { showFullscreenChannelDrawer = false }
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
                                IconButton(onClick = { showFullscreenChannelDrawer = false }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Đóng", tint = colors.textSecondary)
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(allChannels, key = { "fs_${it.id}" }) { ch ->
                                    val playing = ch.id == activeChannel?.id
                                    Surface(
                                        onClick = {
                                            viewModel.selectChannel(ch, 0)
                                            showFullscreenChannelDrawer = false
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
        }

        if (!isFullscreen && !isInPipMode) {
            // ACTIVE CHANNEL INFO BAR (Screenshot 2)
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
                            onClick = { showSourceSheet = true },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(Icons.Rounded.Tune, contentDescription = "Nguồn & Công cụ", tint = colors.textPrimary)
                        }
                    }
                }
            }

            // CATEGORY FILTER PILLS + SEARCH & VIEW MODE TOGGLE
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
                    onClick = { showSearchBar = !showSearchBar },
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
                    onClick = { isGridMode = !isGridMode },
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
                            if (searchQuery.isNotEmpty()) viewModel.updateSearchQuery("") else showSearchBar = false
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

            // SPLIT-CARD LIST OR MULTI-COLUMN LOGO GRID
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
                            // Left logo tile with active left accent stripe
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

                            // Right themed info tile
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

    // STREAM SOURCE PICKER + LIVE STREAM PROBE SHEET
    if (showSourceSheet && activeChannel != null) {
        ModalBottomSheet(
            onDismissRequest = { showSourceSheet = false },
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
                            text = slotState?.routeSummary.orEmpty().ifBlank { networkProfile.summaryLabel },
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
                            val gpuBtnLabel = if (settings.upscaleMode == UpscaleMode.AUTO) {
                                "GPU: Auto (${deviceUpscaleProfile.recommendedMode.shortLabel})"
                            } else {
                                "GPU: ${settings.upscaleMode.shortLabel}"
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
                            showSourceSheet = false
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

    // TOOLS & SETTINGS SHEET (Sleep Timer, Audio-Only, DVR, Snapshot, Failover, Nerds, PiP, Lock PIN)
    if (showToolsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showToolsSheet = false },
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
                        label = if (uiState.isAudioOnly) "Tắt Nghe" else "Nghe nền",
                        selected = uiState.isAudioOnly,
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
                        onClick = {
                            controller.triggerManualFailoverTest()
                            showToolsSheet = false
                        }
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
                        onClick = {
                            showToolsSheet = false
                            onEnterPip()
                        }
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
                }

                Text("Hẹn giờ tắt tự động (Sleep Timer)", color = colors.accent, fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0 to "Tắt", 15 to "15p", 30 to "30p", 45 to "45p", 60 to "60p").forEach { (mins, label) ->
                        val sel = settings.sleepTimerMinutes == mins && (mins == 0 || sleepRemaining > 0)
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
                    onClick = {
                        showToolsSheet = false
                        onOpenUtilitiesTab()
                    },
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

    // CAST CURRENT CHANNEL TO ANDROID TV SHEET
    if (showCastSheet) {
        LaunchedEffect(showCastSheet) {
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
            onDismissRequest = { showCastSheet = false },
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
                        onClick = { viewModel.discoverTvsOnLan() },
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
                                    text = "${activeChannel.group} • Nguồn #${(slotState?.activeStreamIndex ?: 0) + 1}",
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

                if (discoveredTvs.isNotEmpty()) {
                    Text(
                        text = "Android TV tìm thấy trên Wi-Fi (${discoveredTvs.size}):",
                        color = colors.textSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        discoveredTvs.forEach { tv ->
                            val selected = tvAddressInput == tv.baseUrl
                            Surface(
                                onClick = {
                                    tvAddressInput = tv.baseUrl
                                    viewModel.castCurrentChannelToTv(tv.baseUrl, pausePhoneOnSuccess = pausePhoneOnCast)
                                    showCastSheet = false
                                },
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
                        onCheckedChange = { pausePhoneOnCast = it },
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
                        onValueChange = { tvAddressInput = it },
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
                        onClick = {
                            viewModel.castCurrentChannelToTv(tvAddressInput, pausePhoneOnSuccess = pausePhoneOnCast)
                            showCastSheet = false
                        },
                        enabled = activeChannel != null && tvAddressInput.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)
                    ) {
                        Text("Phát lên TV", fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                    }
                }

                if (tvAddressInput.isNotBlank()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedButton(
                            onClick = { viewModel.sendTvRemoteCommand(tvAddressInput, "zap_up") },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.SkipPrevious, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(3.dp))
                            Text("Trước", fontSize = 11.5.sp, maxLines = 1, softWrap = false)
                        }
                        OutlinedButton(
                            onClick = { viewModel.sendTvRemoteCommand(tvAddressInput, "zap_down") },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.SkipNext, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(3.dp))
                            Text("Sau", fontSize = 11.5.sp, maxLines = 1, softWrap = false)
                        }
                        OutlinedButton(
                            onClick = { viewModel.sendTvRemoteCommand(tvAddressInput, "play_pause") },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(3.dp))
                            Text("Phát/Dừng", fontSize = 11.5.sp, maxLines = 1, softWrap = false)
                        }
                        OutlinedButton(
                            onClick = { viewModel.sendTvRemoteCommand(tvAddressInput, "mute") },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.VolumeOff, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(3.dp))
                            Text("Tiếng", fontSize = 11.5.sp, maxLines = 1, softWrap = false)
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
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
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = Color(0xCC242D3D),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(17.dp))
            Text(
                text = label,
                color = Color.White,
                fontSize = 13.sp,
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
