package com.quangln.tv.ui.mobile

import android.app.Activity
import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.quangln.tv.core.data.UpscaleMode
import com.quangln.tv.core.data.VideoQualityCap
import com.quangln.tv.core.player.SlotPlaybackState
import com.quangln.tv.core.player.VOD_PLAYBACK_SPEEDS
import com.quangln.tv.core.player.formatPlaybackSpeed
import com.quangln.tv.ui.shared.QuanglnViewModel
import com.quangln.tv.ui.shared.VideoSlotSurface
import com.quangln.tv.ui.shared.VodSubtitleCaptionBar
import com.quangln.tv.ui.theme.LocalQuanglnColors
import kotlinx.coroutines.delay
import kotlin.math.abs

@Composable
fun MobileVodExoPlayerBox(
    viewModel: QuanglnViewModel,
    title: String,
    movieYear: String = "",
    movieOriginalTitle: String = "",
    episodeLabel: String,
    accent: Color,
    isFullscreen: Boolean,
    hasPrevEpisode: Boolean,
    hasNextEpisode: Boolean,
    onPrevEpisode: () -> Unit,
    onNextEpisode: () -> Unit,
    onEnterFullscreen: (preferPortrait: Boolean) -> Unit,
    onExitFullscreen: () -> Unit,
    onRotateOrientation: () -> Unit,
    onRetryPlayback: (() -> Unit)? = null,
    onOpenInWebView: (() -> Unit)? = null,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val controller = viewModel.coordinator.controllers.first()
    val uiState by viewModel.coordinator.uiState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val vodSubState by viewModel.vodSubtitleState.collectAsStateWithLifecycle()
    val dubConfig = settings.vodDubbingConfig
    val slotState = uiState.slotStates.firstOrNull()
    val activeChannel = slotState?.channel
    val activeAspectMode = remember(settings.channelAspectModes, activeChannel?.id) {
        viewModel.getChannelAspectMode(activeChannel?.id)
    }
    val activeQualityCap = remember(settings.channelQualityCaps, activeChannel?.id) {
        viewModel.getChannelQualityCap(activeChannel?.id)
    }
    val isVerticalVideo = (slotState?.videoHeight ?: 0) > (slotState?.videoWidth ?: 0) &&
        (slotState?.videoWidth ?: 0) > 0

    var showHud by remember { mutableStateOf(true) }
    var hudInteractionTick by remember { mutableIntStateOf(0) }
    var isTouchLocked by remember { mutableStateOf(false) }
    var showSpeedMenu by remember { mutableStateOf(false) }
    var showQualityMenu by remember { mutableStateOf(false) }
    var showSubtitleMenu by remember { mutableStateOf(false) }
    var userScrubValue by remember { mutableFloatStateOf(-1f) }
    var gestureHint by remember { mutableStateOf<String?>(null) }
    var brightnessLevel by remember {
        val current = activity?.window?.attributes?.screenBrightness ?: -1f
        mutableFloatStateOf(if (current in 0.1f..1f) current else 0.6f)
    }
    var volumeLevel by remember { mutableFloatStateOf(0.85f) }

    LaunchedEffect(showHud, hudInteractionTick, isTouchLocked, showSpeedMenu, showQualityMenu, showSubtitleMenu, slotState?.isPaused, userScrubValue) {
        if (showHud && !isTouchLocked && !showSpeedMenu && !showQualityMenu && !showSubtitleMenu && slotState?.isPaused != true && userScrubValue < 0f) {
            delay(4500)
            showHud = false
        }
    }

    LaunchedEffect(gestureHint) {
        if (gestureHint != null) {
            delay(1300)
            gestureHint = null
        }
    }

    val sliderValue = remember(slotState?.positionMs, slotState?.durationMs, userScrubValue) {
        if (userScrubValue >= 0f) {
            userScrubValue
        } else {
            val pos = (slotState?.positionMs ?: 0L).coerceAtLeast(0L)
            val dur = (slotState?.durationMs ?: 0L).coerceAtLeast(0L)
            if (dur > 0L) (pos.toFloat() / dur.toFloat()).coerceIn(0f, 1f) else 0f
        }
    }

    Box(
        modifier = modifier.background(Color.Black)
    ) {
        if (slotState != null) {
            VideoSlotSurface(
                controller = controller,
                slotState = slotState,
                isActiveAudio = true,
                showNerds = false,
                edgeToEdge = true,
                showOverlayChrome = false,
                isPipMode = false,
                aspectMode = activeAspectMode,
                modifier = Modifier.fillMaxSize(),
                onSurfaceReady = { viewModel.registerSurfaceView(0, it) }
            )
        }

        val gestureModifier = if (isTouchLocked) {
            Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures(onTap = { showHud = !showHud })
                }
        } else {
            Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = {
                            showHud = !showHud
                            hudInteractionTick++
                        },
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
                            val delta = -dragAmount / 480f
                            if (change.position.x < size.width / 2f) {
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
        }
        Box(modifier = gestureModifier)

        if (slotState != null &&
            !slotState.isBuffering &&
            !slotState.isReady &&
            !slotState.failoverMessage.isNullOrBlank() &&
            (onRetryPlayback != null || onOpenInWebView != null)
        ) {
            VodExoErrorActionOverlay(
                accent = accent,
                onRetry = onRetryPlayback,
                onOpenWebView = onOpenInWebView,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = if (showHud) 54.dp else 14.dp)
            )
        }

        if (dubConfig.subtitlesEnabled || vodSubState.isSpeakingDub) {
            VodSubtitleCaptionBar(
                cueText = if (dubConfig.subtitlesEnabled) vodSubState.activeCueText else "",
                fontSizeSp = if (isFullscreen) dubConfig.subtitleSizeSp else (dubConfig.subtitleSizeSp * 0.86f),
                isSpeakingDub = vodSubState.isSpeakingDub,
                speakerLabel = vodSubState.activeSpeakerLabel,
                accent = accent,
                hardsubBlurMask = dubConfig.vodHardsubBlurMaskEnabled,
                activeHardsubBox = vodSubState.activeHardsubBox,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(
                        bottom = when {
                            isFullscreen && showHud -> 108.dp
                            isFullscreen -> 22.dp
                            showHud -> 46.dp
                            else -> 12.dp
                        }
                    )
            )
        }

        if (gestureHint != null) {
            Surface(
                color = Color(0xD8020617),
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, accent),
                modifier = Modifier.align(Alignment.Center)
            ) {
                Text(
                    text = gestureHint.orEmpty(),
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                )
            }
        }

        if (showHud) {
            if (isTouchLocked) {
                Surface(
                    onClick = { isTouchLocked = false },
                    color = Color(0xDA020617),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, accent),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 14.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = accent, modifier = Modifier.size(15.dp))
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
                VodExoPortraitHud(
                    isPaused = slotState?.isPaused == true,
                    positionMs = slotState?.positionMs ?: 0L,
                    durationMs = slotState?.durationMs ?: 0L,
                    playbackSpeed = slotState?.playbackSpeed ?: 1.0f,
                    sliderValue = sliderValue,
                    accent = accent,
                    onBack = onBack,
                    onLockTouch = { isTouchLocked = true },
                    onCycleAspectMode = { activeChannel?.let { viewModel.cycleChannelAspectMode(it.id) } },
                    onSeekRelative = { delta ->
                        controller.seekRelative(delta)
                        gestureHint = if (delta < 0) "Tua lùi -10s" else "Tua tới +10s"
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
                    onToggleSpeedMenu = {
                        showQualityMenu = false
                        showSpeedMenu = !showSpeedMenu
                    },
                    onToggleQualityMenu = {
                        showSpeedMenu = false
                        showQualityMenu = !showQualityMenu
                        hudInteractionTick++
                    },
                    onOpenSubtitles = {
                        showSpeedMenu = false
                        showQualityMenu = false
                        showSubtitleMenu = true
                        hudInteractionTick++
                    },
                    onEnterFullscreen = { onEnterFullscreen(isVerticalVideo) }
                )
            } else {
                VodExoFullscreenHud(
                    title = title,
                    episodeLabel = episodeLabel,
                    slotState = slotState,
                    activeAspectLabel = activeAspectMode.label,
                    activeQualityLabel = activeQualityCap.label,
                    sliderValue = sliderValue,
                    accent = accent,
                    isLandscape = isLandscape,
                    hasPrevEpisode = hasPrevEpisode,
                    hasNextEpisode = hasNextEpisode,
                    onExitFullscreen = onExitFullscreen,
                    onPrevEpisode = onPrevEpisode,
                    onNextEpisode = onNextEpisode,
                    onSeekRelative = { delta ->
                        controller.seekRelative(delta)
                        gestureHint = if (delta < 0) "Tua lùi -10s" else "Tua tới +10s"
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
                    onLockTouch = { isTouchLocked = true },
                    onRotateOrientation = onRotateOrientation,
                    onCycleAspectMode = { activeChannel?.let { viewModel.cycleChannelAspectMode(it.id) } },
                    onToggleSpeedMenu = {
                        showQualityMenu = false
                        showSpeedMenu = !showSpeedMenu
                    },
                    onToggleQualityMenu = {
                        showSpeedMenu = false
                        showQualityMenu = !showQualityMenu
                        hudInteractionTick++
                    },
                    onOpenSubtitles = {
                        showSpeedMenu = false
                        showQualityMenu = false
                        showSubtitleMenu = true
                        hudInteractionTick++
                    }
                )
            }
        }

        if (showSpeedMenu) {
            VodExoSpeedOverlay(
                currentSpeed = slotState?.playbackSpeed ?: 1.0f,
                accent = accent,
                onSelectSpeed = { spd ->
                    controller.setPlaybackSpeed(spd)
                    showSpeedMenu = false
                    hudInteractionTick++
                },
                onDismiss = { showSpeedMenu = false }
            )
        }

        if (showQualityMenu) {
            VodExoQualityOverlay(
                realQualityBadge = slotState?.realQualityBadge?.ifBlank { "HD" } ?: "HD",
                availableVideoHeights = slotState?.availableVideoHeights.orEmpty(),
                upscaleBadge = slotState?.upscaleBadge.orEmpty(),
                selectedQualityCap = activeQualityCap,
                selectedUpscaleMode = settings.upscaleMode,
                accent = accent,
                onSelectQualityCap = { cap ->
                    val targetId = activeChannel?.id ?: "vod_default"
                    viewModel.setChannelQualityCap(targetId, cap)
                    hudInteractionTick++
                },
                onSelectUpscaleMode = { mode ->
                    viewModel.setUpscaleMode(mode)
                    hudInteractionTick++
                },
                onDismiss = { showQualityMenu = false }
            )
        }

        if (showSubtitleMenu) {
            MobileVodSubtitleModal(
                viewModel = viewModel,
                movieTitle = title,
                movieYear = movieYear,
                movieOriginalTitle = movieOriginalTitle,
                episodeLabel = episodeLabel,
                accent = accent,
                onDismiss = { showSubtitleMenu = false }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VodExoPortraitHud(
    isPaused: Boolean,
    positionMs: Long,
    durationMs: Long,
    playbackSpeed: Float,
    sliderValue: Float,
    accent: Color,
    onBack: () -> Unit,
    onLockTouch: () -> Unit,
    onCycleAspectMode: () -> Unit,
    onSeekRelative: (Long) -> Unit,
    onTogglePlayPause: () -> Unit,
    onScrubChange: (Float) -> Unit,
    onScrubFinish: () -> Unit,
    onToggleSpeedMenu: () -> Unit,
    onToggleQualityMenu: () -> Unit,
    onOpenSubtitles: () -> Unit,
    onEnterFullscreen: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0x99020617), Color(0x18020617), Color(0xC0020617))
                )
            )
    ) {
        VodCircleBtn(
            icon = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = "Quay lại",
            modifier = Modifier.align(Alignment.TopStart).padding(10.dp),
            onClick = onBack
        )

        Row(
            modifier = Modifier.align(Alignment.TopEnd).padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            VodCircleBtn(Icons.Rounded.HighQuality, "Chất lượng & Tăng nét", onClick = onToggleQualityMenu)
            VodCircleBtn(Icons.Rounded.Subtitles, "Phụ đề & Thuyết minh", onClick = onOpenSubtitles)
            VodCircleBtn(Icons.Rounded.LockOpen, "Khóa cảm ứng", onClick = onLockTouch)
            VodCircleBtn(Icons.Rounded.AspectRatio, "Tỷ lệ khung hình", onClick = onCycleAspectMode)
        }

        Row(
            modifier = Modifier.align(Alignment.Center),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            VodSeekBtn(Icons.Rounded.Replay10, "Lùi 10 giây", 44) { onSeekRelative(-10_000L) }
            VodSeekBtn(
                icon = if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                contentDescription = "Phát/Tạm dừng",
                sizeDp = 54,
                bgColor = Color.Black.copy(alpha = 0.56f),
                onClick = onTogglePlayPause
            )
            VodSeekBtn(Icons.Rounded.Forward10, "Tua 10 giây", 44) { onSeekRelative(10_000L) }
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
                text = formatVodTime(positionMs),
                color = Color.White,
                fontSize = 10.5.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false
            )
            Slider(
                value = sliderValue,
                onValueChange = onScrubChange,
                onValueChangeFinished = onScrubFinish,
                thumb = {
                    Box(
                        modifier = Modifier
                            .size(13.dp)
                            .clip(CircleShape)
                            .background(accent)
                            .border(1.5.dp, Color.White, CircleShape)
                    )
                },
                colors = SliderDefaults.colors(
                    activeTrackColor = accent,
                    inactiveTrackColor = Color.White.copy(alpha = 0.28f)
                ),
                modifier = Modifier.weight(1f).height(26.dp)
            )
            Text(
                text = if (durationMs > 0L) formatVodTime(durationMs) else "VOD",
                color = Color.White,
                fontSize = 10.5.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false
            )
            Surface(
                onClick = onToggleSpeedMenu,
                color = accent.copy(alpha = 0.9f),
                shape = RoundedCornerShape(6.dp)
            ) {
                Text(
                    text = formatPlaybackSpeed(playbackSpeed),
                    color = LocalQuanglnColors.current.onAccent,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                )
            }
            VodCircleBtn(Icons.Rounded.Fullscreen, "Toàn màn hình", onClick = onEnterFullscreen)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VodExoFullscreenHud(
    title: String,
    episodeLabel: String,
    slotState: SlotPlaybackState?,
    activeAspectLabel: String,
    activeQualityLabel: String,
    sliderValue: Float,
    accent: Color,
    isLandscape: Boolean,
    hasPrevEpisode: Boolean,
    hasNextEpisode: Boolean,
    onExitFullscreen: () -> Unit,
    onPrevEpisode: () -> Unit,
    onNextEpisode: () -> Unit,
    onSeekRelative: (Long) -> Unit,
    onTogglePlayPause: () -> Unit,
    onScrubChange: (Float) -> Unit,
    onScrubFinish: () -> Unit,
    onLockTouch: () -> Unit,
    onRotateOrientation: () -> Unit,
    onCycleAspectMode: () -> Unit,
    onToggleSpeedMenu: () -> Unit,
    onToggleQualityMenu: () -> Unit,
    onOpenSubtitles: () -> Unit
) {
    val isPaused = slotState?.isPaused == true
    val speedStr = formatPlaybackSpeed(slotState?.playbackSpeed ?: 1.0f)
    val qualityLabel = slotState?.realQualityBadge?.ifBlank { "HD" } ?: "HD"
    val upscalePart = slotState?.upscaleBadge?.takeIf { it.isNotBlank() }?.let { " • $it" } ?: ""

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xA6020617), Color.Transparent, Color(0xE6020617))
                )
            )
            .displayCutoutPadding()
    ) {
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .padding(horizontal = if (isLandscape) 22.dp else 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            VodCircleBtn(
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Thu nhỏ",
                onClick = onExitFullscreen
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = Color.White,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$episodeLabel • $qualityLabel$upscalePart • Tốc độ $speedStr",
                    color = Color(0xFFCBD5E1),
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Row(
            modifier = Modifier.align(Alignment.Center),
            horizontalArrangement = Arrangement.spacedBy(if (isLandscape) 20.dp else 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            VodSeekBtn(
                icon = Icons.Rounded.SkipPrevious,
                contentDescription = "Tập trước",
                sizeDp = if (isLandscape) 44 else 40,
                enabled = hasPrevEpisode,
                onClick = onPrevEpisode
            )
            VodSeekBtn(Icons.Rounded.Replay10, "Lùi 10 giây", if (isLandscape) 50 else 46) { onSeekRelative(-10_000L) }
            VodSeekBtn(
                icon = if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                contentDescription = "Phát/Tạm dừng",
                sizeDp = if (isLandscape) 62 else 58,
                bgColor = accent.copy(alpha = 0.88f),
                iconTint = LocalQuanglnColors.current.onAccent,
                onClick = onTogglePlayPause
            )
            VodSeekBtn(Icons.Rounded.Forward10, "Tua 10 giây", if (isLandscape) 50 else 46) { onSeekRelative(10_000L) }
            VodSeekBtn(
                icon = Icons.Rounded.SkipNext,
                contentDescription = "Tập tiếp theo",
                sizeDp = if (isLandscape) 44 else 40,
                enabled = hasNextEpisode,
                onClick = onNextEpisode
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .then(if (!isLandscape) Modifier.navigationBarsPadding() else Modifier)
                .padding(start = if (isLandscape) 26.dp else 12.dp, end = if (isLandscape) 26.dp else 12.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = formatVodTime(slotState?.positionMs ?: 0L),
                    color = Color.White,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false
                )
                Slider(
                    value = sliderValue,
                    onValueChange = onScrubChange,
                    onValueChangeFinished = onScrubFinish,
                    thumb = {
                        Box(
                            modifier = Modifier
                                .size(15.dp)
                                .clip(CircleShape)
                                .background(accent)
                                .border(2.dp, Color.White, CircleShape)
                        )
                    },
                    colors = SliderDefaults.colors(
                        activeTrackColor = accent,
                        inactiveTrackColor = Color.White.copy(alpha = 0.28f)
                    ),
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = if ((slotState?.durationMs ?: 0L) > 0L) formatVodTime(slotState?.durationMs ?: 0L) else "VOD",
                    color = Color.White,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false
                )
            }

            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(if (isLandscape) 8.dp else 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    VodBottomPill(Icons.Rounded.Lock, "Khóa", compact = !isLandscape, onClick = onLockTouch)
                    VodBottomPill(Icons.Rounded.ScreenRotation, "Xoay", compact = !isLandscape, onClick = onRotateOrientation)
                    VodBottomPill(Icons.Rounded.AspectRatio, activeAspectLabel, compact = !isLandscape, onClick = onCycleAspectMode)
                    VodBottomPill(Icons.Rounded.Speed, speedStr, compact = !isLandscape, onClick = onToggleSpeedMenu)
                    VodBottomPill(Icons.Rounded.HighQuality, activeQualityLabel, compact = !isLandscape, onClick = onToggleQualityMenu)
                    VodBottomPill(Icons.Rounded.Subtitles, "Phụ đề / TM", compact = !isLandscape, onClick = onOpenSubtitles)
                }
            }
        }
    }
}

@Composable
private fun VodExoSpeedOverlay(
    currentSpeed: Float,
    accent: Color,
    onSelectSpeed: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.6f))
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = colors.surface900,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.5.dp, accent),
            modifier = Modifier
                .widthIn(max = 360.dp)
                .fillMaxWidth(0.88f)
                .clickable(enabled = false) {}
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Tốc độ phát phim",
                        color = colors.textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Đóng", tint = colors.textSecondary)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    VOD_PLAYBACK_SPEEDS.forEach { spd ->
                        val selected = abs(currentSpeed - spd) < 0.05f
                        Surface(
                            onClick = { onSelectSpeed(spd) },
                            color = if (selected) accent else colors.surface800,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, if (selected) accent else colors.borderSubtle),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = formatPlaybackSpeed(spd),
                                    color = if (selected) colors.onAccent else colors.textPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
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
private fun VodExoQualityOverlay(
    realQualityBadge: String,
    availableVideoHeights: List<Int>,
    upscaleBadge: String,
    selectedQualityCap: VideoQualityCap,
    selectedUpscaleMode: UpscaleMode,
    accent: Color,
    onSelectQualityCap: (VideoQualityCap) -> Unit,
    onSelectUpscaleMode: (UpscaleMode) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    val trackInfo = remember(availableVideoHeights) {
        when {
            availableVideoHeights.size > 1 ->
                "Luồng hỗ trợ: ${availableVideoHeights.joinToString(" / ") { "${it}p" }}"
            availableVideoHeights.size == 1 ->
                "Nguồn đơn ${availableVideoHeights.first()}p • Bật Tăng nét GPU bên dưới để ảnh nét hơn"
            else ->
                "Đang nhận diện luồng video từ máy chủ..."
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.62f))
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = colors.surface900,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.5.dp, accent),
            modifier = Modifier
                .widthIn(max = 430.dp)
                .fillMaxWidth(0.92f)
                .clickable(enabled = false) {}
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Chất lượng & Tăng nét",
                            color = colors.textPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = if (upscaleBadge.isNotBlank()) {
                                "Đang phát: $realQualityBadge • $upscaleBadge"
                            } else {
                                "Đang phát: $realQualityBadge"
                            },
                            color = accent,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Đóng", tint = colors.textSecondary)
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "1. Độ phân giải luồng",
                        color = colors.textPrimary,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = trackInfo,
                        color = colors.textSecondary,
                        fontSize = 11.sp
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        VideoQualityCap.entries.forEach { cap ->
                            val selected = selectedQualityCap == cap
                            Surface(
                                onClick = { onSelectQualityCap(cap) },
                                color = if (selected) accent else colors.surface800,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, if (selected) accent else colors.borderSubtle)
                            ) {
                                Text(
                                    text = cap.label,
                                    color = if (selected) colors.onAccent else colors.textPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "2. Tăng nét GPU (Upscaler)",
                        color = colors.textPrimary,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = selectedUpscaleMode.description,
                        color = colors.textSecondary,
                        fontSize = 11.sp,
                        lineHeight = 15.sp
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        UpscaleMode.entries.forEach { mode ->
                            val selected = selectedUpscaleMode == mode
                            Surface(
                                onClick = { onSelectUpscaleMode(mode) },
                                color = if (selected) accent else colors.surface800,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, if (selected) accent else colors.borderSubtle)
                            ) {
                                Text(
                                    text = mode.label,
                                    color = if (selected) colors.onAccent else colors.textPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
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
private fun VodCircleBtn(
    icon: ImageVector,
    contentDescription: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.54f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = contentDescription, tint = Color.White, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun VodSeekBtn(
    icon: ImageVector,
    contentDescription: String,
    sizeDp: Int,
    bgColor: Color = Color.Black.copy(alpha = 0.48f),
    iconTint: Color = Color.White,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(if (enabled) bgColor else Color.Black.copy(alpha = 0.22f))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (enabled) iconTint else Color.White.copy(alpha = 0.35f),
            modifier = Modifier.size((sizeDp * 0.55f).dp)
        )
    }
}

@Composable
private fun VodBottomPill(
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
            modifier = Modifier.padding(horizontal = if (compact) 9.dp else 13.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp)
        ) {
            Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(if (compact) 15.dp else 16.dp))
            Text(
                text = label,
                color = Color.White,
                fontSize = if (compact) 11.5.sp else 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun VodExoErrorActionOverlay(
    accent: Color,
    onRetry: (() -> Unit)?,
    onOpenWebView: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onRetry != null) {
            Surface(
                onClick = onRetry,
                color = accent,
                shape = RoundedCornerShape(999.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        tint = Color(0xFF042F2E),
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Thử lại",
                        color = Color(0xFF042F2E),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
        if (onOpenWebView != null) {
            Surface(
                onClick = onOpenWebView,
                color = Color(0xE60F172A),
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.7f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Public,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Mở WebView",
                        color = Color.White,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

private fun formatVodTime(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0L) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}
