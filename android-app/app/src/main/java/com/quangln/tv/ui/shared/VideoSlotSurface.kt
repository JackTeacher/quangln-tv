package com.quangln.tv.ui.shared

import android.view.SurfaceView
import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.ElectricBolt
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.PlayerConstants
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.YouTubePlayer
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.listeners.AbstractYouTubePlayerListener
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.views.YouTubePlayerView
import com.quangln.tv.core.data.VideoAspectMode
import com.quangln.tv.core.player.SlotPlaybackState
import com.quangln.tv.core.player.TvPlayerController
import com.quangln.tv.ui.theme.LocalQuanglnColors
import com.quangln.tv.ui.theme.Slate900
import com.quangln.tv.ui.theme.Slate950
import com.quangln.tv.ui.theme.WarningAmber

@OptIn(UnstableApi::class)
@Composable
fun VideoSlotSurface(
    controller: TvPlayerController,
    slotState: SlotPlaybackState,
    isActiveAudio: Boolean,
    showNerds: Boolean,
    modifier: Modifier = Modifier,
    edgeToEdge: Boolean = false,
    showOverlayChrome: Boolean = true,
    isPipMode: Boolean = false,
    hideNativeSubtitles: Boolean = false,
    aspectMode: VideoAspectMode = VideoAspectMode.FIT,
    onSurfaceReady: (SurfaceView?) -> Unit = {}
) {
    val colors = LocalQuanglnColors.current
    val channel = slotState.channel
    val stream = slotState.activeStream
    val lifecycleOwner = LocalLifecycleOwner.current
    var loadedYtVideoId by remember { mutableStateOf<String?>(null) }

    val noFrame = isPipMode || edgeToEdge
    val borderColor = when {
        noFrame -> Color.Transparent
        isActiveAudio -> colors.accent.copy(alpha = 0.85f)
        else -> Color(0x3394A3B8)
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(if (noFrame) 0.dp else 14.dp))
            .background(Color.Black)
            .border(
                width = if (noFrame) 0.dp else if (isActiveAudio) 1.5.dp else 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(if (noFrame) 0.dp else 14.dp)
            )
    ) {
        if (slotState.isYouTubeMode) {
            val videoId = slotState.youtubeVideoId
            if (videoId != null) {
                var ytPlayerRef by remember { mutableStateOf<YouTubePlayer?>(null) }
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        YouTubePlayerView(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            isFocusable = false
                            isFocusableInTouchMode = false
                            descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
                            enableAutomaticInitialization = false
                            lifecycleOwner.lifecycle.addObserver(this)
                            initialize(object : AbstractYouTubePlayerListener() {
                                override fun onReady(youTubePlayer: YouTubePlayer) {
                                    ytPlayerRef = youTubePlayer
                                    loadedYtVideoId = videoId
                                    youTubePlayer.loadVideo(videoId, 0f)
                                    if (!isActiveAudio) youTubePlayer.mute() else youTubePlayer.unMute()
                                }

                                override fun onError(
                                    youTubePlayer: YouTubePlayer,
                                    error: PlayerConstants.PlayerError
                                ) {
                                    controller.notifyYouTubeError(error.name)
                                }
                            })
                        }
                    },
                    update = { view ->
                        val p = ytPlayerRef
                        if (p != null) {
                            if (loadedYtVideoId != videoId) {
                                loadedYtVideoId = videoId
                                p.loadVideo(videoId, 0f)
                            }
                            if (isActiveAudio) p.unMute() else p.mute()
                            if (slotState.isPaused) p.pause() else p.play()
                        }
                        view.keepScreenOn = !slotState.isPaused
                    }
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(colors.background950),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = colors.accent, modifier = Modifier.size(30.dp))
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Đang kết nối YouTube Live...",
                            color = colors.textSecondary,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        } else {
            val targetResize = when (aspectMode) {
                VideoAspectMode.FIT, VideoAspectMode.RATIO_4_3 -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                VideoAspectMode.FILL -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                VideoAspectMode.ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
            }
            val playerBoxModifier = if (aspectMode == VideoAspectMode.RATIO_4_3) {
                Modifier.fillMaxHeight().aspectRatio(4f / 3f)
            } else {
                Modifier.fillMaxSize()
            }
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                AndroidView(
                    modifier = playerBoxModifier,
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            isFocusable = false
                            isFocusableInTouchMode = false
                            descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
                            useController = false
                            resizeMode = targetResize
                            keepScreenOn = true
                            setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                            subtitleView?.visibility = if (slotState.isVodPlayback || hideNativeSubtitles) android.view.View.GONE else android.view.View.VISIBLE
                            player = controller.player
                            videoSurfaceView?.let { sv ->
                                sv.isFocusable = false
                                sv.isFocusableInTouchMode = false
                            }
                            (videoSurfaceView as? SurfaceView)?.let(onSurfaceReady)
                        }
                    },
                    update = { view ->
                        val instanceId = slotState.playerInstanceId
                        if (view.player !== controller.player || view.tag != instanceId) {
                            view.player = controller.player
                            view.tag = instanceId
                        }
                        if (view.resizeMode != targetResize) {
                            view.resizeMode = targetResize
                        }
                        view.subtitleView?.visibility = if (slotState.isVodPlayback || hideNativeSubtitles) android.view.View.GONE else android.view.View.VISIBLE
                        view.keepScreenOn = !slotState.isPaused
                        (view.videoSurfaceView as? SurfaceView)?.let(onSurfaceReady)
                    }
                )
            }
            DisposableEffect(slotState.slotIndex) {
                onDispose { onSurfaceReady(null) }
            }
        }

        // Audio-Only Visual Cover
        if (slotState.isAudioOnly && !isPipMode) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(colors.background950.copy(alpha = 0.96f), colors.surface900.copy(alpha = 0.98f))
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Headphones,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(34.dp)
                    )
                    Text(
                        text = "${channel?.name ?: "QUANGLN TV"} — NGHE NỀN",
                        color = colors.accent,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.5.sp
                    )
                    Text(
                        text = "Đã tắt luồng Video để tiết kiệm pin & dữ liệu",
                        color = colors.textSecondary,
                        fontSize = 11.sp
                    )
                }
            }
        }

        // Clean Top Overlay Chrome (only shown when requested)
        if (showOverlayChrome && !isPipMode && channel != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(Slate950.copy(alpha = 0.78f), Color.Transparent)
                        )
                    )
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = Slate950.copy(alpha = 0.78f),
                    shape = RoundedCornerShape(99.dp),
                    border = BorderStroke(1.dp, Color(0x3394A3B8)),
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ChannelLogoBadge(
                            channel = channel,
                            width = 26.dp,
                            height = 18.dp,
                            cornerRadius = 4.dp
                        )
                        LivePulseDot(isLive = slotState.isReady)
                        Text(
                            text = channel.name,
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                        val isYt = stream?.type.equals("youtube", ignoreCase = true)
                        Surface(
                            color = if (isYt) colors.danger.copy(alpha = 0.25f) else colors.accent.copy(alpha = 0.18f),
                            shape = RoundedCornerShape(5.dp)
                        ) {
                            Text(
                                text = "${if (isYt) "YT" else "HLS"} #${slotState.activeStreamIndex + 1}",
                                color = if (isYt) Color(0xFFFCA5A5) else Color(0xFF67E8F9),
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.5.dp)
                            )
                        }
                        if (slotState.isRecording) {
                            Surface(color = colors.danger, shape = RoundedCornerShape(5.dp)) {
                                val m = slotState.recordingSeconds / 60
                                val s = slotState.recordingSeconds % 60
                                Text(
                                    text = "REC %02d:%02d".format(m, s),
                                    color = Color.White,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.5.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.size(6.dp))

                Surface(
                    color = if (isActiveAudio) colors.accent.copy(alpha = 0.22f) else Slate900.copy(alpha = 0.78f),
                    shape = RoundedCornerShape(99.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = if (isActiveAudio) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                            contentDescription = null,
                            tint = if (isActiveAudio) colors.accent else colors.textSecondary,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = if (isActiveAudio) "Nghe" else "Tắt",
                            color = if (isActiveAudio) colors.accent else colors.textSecondary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        // Stats for Nerds HUD
        if (showNerds && isActiveAudio && !isPipMode && channel != null) {
            Surface(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 10.dp, top = 42.dp),
                color = Slate950.copy(alpha = 0.88f),
                shape = RoundedCornerShape(9.dp),
                border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.45f))
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Engine: Media3 ExoPlayer 1.5.1",
                        color = colors.accent,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Stream: ${stream?.label ?: "N/A"} (${stream?.type?.uppercase() ?: "HLS"})",
                        color = colors.textPrimary,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp
                    )
                    val resText = if (slotState.videoWidth > 0) {
                        "${slotState.videoWidth}x${slotState.videoHeight}"
                    } else channel.quality
                    val fpsText = if (slotState.fps > 0f) "${slotState.fps.toInt()}fps" else "--fps"
                    Text(
                        text = "Video: $resText @ $fpsText • Bitrate: ${slotState.bitrateKbps} kbps",
                        color = colors.textPrimary,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp
                    )
                    Text(
                        text = "Buffer: ${"%.1f".format(slotState.bufferMs / 1000f)}s • Ping: ${stream?.latencyMs ?: 0}ms • Drop: ${slotState.droppedFrames}",
                        color = colors.textSecondary,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp
                    )
                }
            }
        }

        // Buffering Shimmer + Spinner
        if (slotState.isBuffering && !slotState.isPaused && !slotState.isYouTubeMode && !isPipMode) {
            ShimmerBox(
                modifier = Modifier.fillMaxSize(),
                cornerRadius = if (noFrame) 0.dp else 14.dp,
                alpha = 0.22f
            )
            CircularProgressIndicator(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(34.dp),
                color = colors.accent,
                strokeWidth = 3.dp
            )
        }

        // Failover Alert Banner
        slotState.failoverMessage?.let { msg ->
            Surface(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(16.dp),
                color = Slate900.copy(alpha = 0.94f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, WarningAmber)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.ElectricBolt, contentDescription = null, tint = WarningAmber, modifier = Modifier.size(18.dp))
                    Text(
                        text = msg,
                        color = colors.textPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}
