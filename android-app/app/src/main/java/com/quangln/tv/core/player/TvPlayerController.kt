package com.quangln.tv.core.player

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.text.CueGroup
import androidx.media3.common.util.UnstableApi
import android.webkit.CookieManager
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.hls.DefaultHlsExtractorFactory
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.ts.DefaultTsPayloadReaderFactory
import java.io.File
import androidx.media3.exoplayer.mediacodec.MediaCodecInfo
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import com.quangln.tv.core.data.Channel
import com.quangln.tv.core.data.ChannelHealth
import com.quangln.tv.core.data.LogLevel
import com.quangln.tv.core.data.M3uParser
import com.quangln.tv.core.data.StreamSource
import com.quangln.tv.core.data.UpscaleMode
import com.quangln.tv.core.data.VideoQualityCap
import com.quangln.tv.core.network.AppSecureDns
import com.quangln.tv.core.network.NetworkProfile
import com.quangln.tv.core.network.NetworkTransport
import com.quangln.tv.core.network.SmartStreamRouter
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

data class SlotPlaybackState(
    val slotIndex: Int,
    val channel: Channel? = null,
    val activeStreamIndex: Int = 0,
    val isBuffering: Boolean = false,
    val isPaused: Boolean = false,
    val isReady: Boolean = false,
    val isEnded: Boolean = false,
    val isYouTubeMode: Boolean = false,
    val youtubeUrl: String = "",
    val youtubeVideoId: String? = null,
    val failoverMessage: String? = null,
    val videoWidth: Int = 0,
    val videoHeight: Int = 0,
    val fps: Float = 0f,
    val bitrateKbps: Int = 0,
    val bufferMs: Long = 0L,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val isAtLiveEdge: Boolean = true,
    val droppedFrames: Int = 0,
    val isRecording: Boolean = false,
    val recordingSeconds: Int = 0,
    val isAudioOnly: Boolean = false,
    val routeSummary: String = "",
    val upscaleBadge: String = "",
    val playbackSpeed: Float = 1.0f,
    val availableVideoHeights: List<Int> = emptyList(),
    val liveSubtitleText: String = "",
    val hasEmbeddedSubtitles: Boolean = false,
    val lastFailedStreamUrl: String = "",
    val streamErrorCount: Int = 0,
    val lastFailedHttpCode: Int = 0,
    val suggestWebViewFallbackUrl: String? = null,
    val playerInstanceId: Int = 0
) {
    val activeStream: StreamSource?
        get() = channel?.streams?.getOrNull(activeStreamIndex)

    val isVodPlayback: Boolean
        get() = channel?.id?.startsWith("vod_") == true

    val realQualityBadge: String
        get() = if (videoHeight > 0) {
            val roundedFps = fps.roundToInt()
            if (roundedFps >= 20) "${videoHeight}p • ${roundedFps}fps" else "${videoHeight}p"
        } else {
            channel?.quality ?: "HD"
        }
}

val VOD_PLAYBACK_SPEEDS: List<Float> = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)

fun formatPlaybackSpeed(speed: Float): String {
    val clean = (speed * 100f).roundToInt() / 100f
    return when {
        clean == 1.0f -> "1.0x"
        clean == 2.0f -> "2.0x"
        (clean * 10f) % 1f == 0f -> "%.1fx".format(clean)
        else -> "%.2fx".format(clean)
    }
}

fun formatMediaTime(ms: Long): String {
    val totalSec = (ms.coerceAtLeast(0L) / 1000L).toInt()
    val hours = totalSec / 3600
    val mins = (totalSec % 3600) / 60
    val secs = totalSec % 60
    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, mins, secs)
    } else {
        "%02d:%02d".format(mins, secs)
    }
}

@OptIn(UnstableApi::class)
class TvPlayerController(
    private val context: Context,
    val slotIndex: Int,
    private val router: SmartStreamRouter = SmartStreamRouter(),
    private val onLog: (LogLevel, String) -> Unit,
    private val onUpscaleAutoDowngraded: (UpscaleMode, String) -> Unit = { _, _ -> },
    private val onStreamHealthReported: (channelId: String, health: ChannelHealth, latencyMs: Int) -> Unit = { _, _, _ -> }
) {
    companion object {
        private const val DEFAULT_USER_AGENT = VodStreamHttpUtils.CHROME_131_MOBILE_UA
        private val YOUTUBE_ID_REGEX = Regex(""""videoId"\s*:\s*"([a-zA-Z0-9_-]{11})"""")
        private val YOUTUBE_SHORT_REGEX = Regex("""(?:youtu\.be/|youtube\.com/(?:watch\?v=|live/|embed/))([a-zA-Z0-9_-]{11})""")
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val httpClient = OkHttpClient.Builder()
        .dns(AppSecureDns)
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val _state = MutableStateFlow(SlotPlaybackState(slotIndex = slotIndex))
    val state: StateFlow<SlotPlaybackState> = _state.asStateFlow()

    private var failFastSeconds: Int = 4
    private var hardwareDecode: Boolean = true
    private var autoFrameRate50Hz: Boolean = true
    private var dataSaver5g: Boolean = false
    private var isCellularMode: Boolean = false
    private var upscaleMode: UpscaleMode = UpscaleMode.CAS
    private var upscaleIsAuto: Boolean = true
    private var upscaleAuto720pOnly: Boolean = true
    private var upscaleSharpness: Float = 0.65f
    private var videoQualityCap: VideoQualityCap = VideoQualityCap.AUTO
    private var sourceVideoHeight: Int = 0
    private var dropWindowStartMs: Long = 0L
    private var dropWindowCount: Int = 0
    private var watchdogJob: Job? = null
    private var prewarmJob: Job? = null
    private var statsJob: Job? = null
    private var ytResolveJob: Job? = null
    private var raceJob: Job? = null
    private var vodRecoveryJob: Job? = null
    private var vodHttpRecoveryAttemptedUrl: String? = null
    private var vodContainerSkipUrl: String = ""
    private var vodContainerSkipCount: Int = 0
    private var vodContainerLastHealthyMs: Long = 0L
    private var playerInstanceCounter: Int = 0
    private var vodIoRetryUrl: String = ""
    private var vodIoRetryCount: Int = 0
    private var vodWatchdogReconnectCount: Int = 0
    private var vodLastHealthyMs: Long = 0L
    private var lastSeekOrReadyMs: Long = 0L
    private var glEffectsBypassedForChannelId: String? = null
    private var swDecodeFallbackForChannelId: String? = null
    private var pendingAutoDowngradeMode: UpscaleMode? = null
    private var currentVolume: Float = 0f
    private var dubDuckMultiplier: Float = 1f
    private var duckJob: Job? = null
    private var currentPlaybackSpeed: Float = 1.0f
    private var pendingResumePositionMs: Long = 0L
    private var pendingResumePaused: Boolean = false
    private var isSlotActive: Boolean = false
    private var currentNetworkProfile: NetworkProfile = NetworkProfile()
    private var activeRouteOrder: List<Int> = emptyList()

    private var trackSelector: DefaultTrackSelector? = null
    private val audioTapProcessor: LiveAudioTapProcessor? = if (slotIndex == 0) LiveAudioTapProcessor() else null
    private var _player: ExoPlayer? = null
    val player: ExoPlayer
        get() = _player ?: buildExoPlayer(hardwareDecode).also {
            _player = it
            if (isAudioOnlyEnabled) {
                it.trackSelectionParameters = it.trackSelectionParameters
                    .buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, true)
                    .build()
            }
        }

    private var isAudioOnlyEnabled: Boolean = false

    init {
        startStatsPolling()
    }

    private fun buildExoPlayer(hardwareDecode: Boolean): ExoPlayer {
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                if (isCellularMode) 6_000 else 4_000,   // minBufferMs
                if (isCellularMode) 35_000 else 28_000, // maxBufferMs
                if (isCellularMode) 1_200 else 900,     // bufferForPlaybackMs
                if (isCellularMode) 2_200 else 1_500    // bufferForPlaybackAfterRebufferMs
            )
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()

        val ts = DefaultTrackSelector(context)
        trackSelector = ts
        applyTrackSelectorParams()

        val activeChId = _state.value.channel?.id
        val effectiveHw = hardwareDecode && (activeChId == null || swDecodeFallbackForChannelId != activeChId)
        val bypassGlEffects = activeChId != null && glEffectsBypassedForChannelId == activeChId

        val renderersFactory = object : DefaultRenderersFactory(context) {
            override fun buildAudioSink(
                ctx: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): AudioSink? {
                val tap = audioTapProcessor ?: return super.buildAudioSink(
                    ctx,
                    enableFloatOutput,
                    enableAudioTrackPlaybackParams
                )
                return DefaultAudioSink.Builder(ctx)
                    .setEnableFloatOutput(enableFloatOutput)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .setAudioProcessors(arrayOf(tap))
                    .build()
            }
        }.apply {
            setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER)
            if (!effectiveHw) {
                setMediaCodecSelector { mimeType, requiresSecureDecoder, requiresTunnelingDecoder ->
                    val all = MediaCodecSelector.DEFAULT.getDecoderInfos(
                        mimeType,
                        requiresSecureDecoder,
                        requiresTunnelingDecoder
                    )
                    val sw = all.filter { info: MediaCodecInfo ->
                        info.softwareOnly || info.name.startsWith("OMX.google.", ignoreCase = true) ||
                            info.name.startsWith("c2.android.", ignoreCase = true)
                    }
                    sw.ifEmpty { all }
                }
            }
        }

        val frameRateStrategy = if (autoFrameRate50Hz) {
            C.VIDEO_CHANGE_FRAME_RATE_STRATEGY_ONLY_IF_SEAMLESS
        } else {
            C.VIDEO_CHANGE_FRAME_RATE_STRATEGY_OFF
        }

        return ExoPlayer.Builder(context, renderersFactory)
            .setTrackSelector(ts)
            .setLoadControl(loadControl)
            .setVideoChangeFrameRateStrategy(frameRateStrategy)
            .build()
            .apply {
                volume = currentVolume * dubDuckMultiplier
                if (upscaleMode != UpscaleMode.OFF && !bypassGlEffects) {
                    runCatching {
                        setVideoEffects(
                            GpuVideoUpscaler.buildEffects(
                                mode = upscaleMode,
                                autoOnly720p = upscaleAuto720pOnly,
                                sharpness = upscaleSharpness
                            )
                        )
                        val modeTag = if (upscaleIsAuto) "Tự động → ${upscaleMode.label}" else upscaleMode.label
                        onLog(
                            LogLevel.INFO,
                            "[GPU Upscale] Kích hoạt $modeTag (${if (upscaleAuto720pOnly) "tối ưu chuẩn nguồn" else "mọi độ phân giải"})"
                        )
                    }.onFailure { err ->
                        onLog(LogLevel.WARN, "[GPU Upscale] Không thể gắn shader GLES: ${err.message}")
                    }
                }
                addListener(playerListener)
                addAnalyticsListener(analyticsListener)
            }
    }

    private val playerListener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            when (playbackState) {
                Player.STATE_BUFFERING -> {
                    _state.update { it.copy(isBuffering = true, isReady = false) }
                    if (isSlotActive && !_state.value.isYouTubeMode && !_state.value.isPaused) {
                        armWatchdog("Buffering quá ${failFastSeconds}s")
                    }
                }
                Player.STATE_READY -> {
                    cancelWatchdog()
                    val nowElapsed = SystemClock.elapsedRealtime()
                    lastSeekOrReadyMs = nowElapsed
                    val ch = _state.value.channel
                    val st = _state.value.activeStream
                    if (ch != null && ch.id.startsWith("vod_")) {
                        if (vodContainerLastHealthyMs == 0L) {
                            vodContainerLastHealthyMs = nowElapsed
                        } else if (vodContainerSkipCount > 0 && nowElapsed - vodContainerLastHealthyMs >= 20_000L) {
                            vodContainerSkipCount = 0
                            vodContainerLastHealthyMs = nowElapsed
                        }
                        if (vodLastHealthyMs == 0L) {
                            vodLastHealthyMs = nowElapsed
                        } else if ((vodIoRetryCount > 0 || vodWatchdogReconnectCount > 0) &&
                            nowElapsed - vodLastHealthyMs >= 20_000L
                        ) {
                            vodIoRetryCount = 0
                            vodWatchdogReconnectCount = 0
                            vodLastHealthyMs = nowElapsed
                        }
                    }
                    if (ch != null) {
                        if (st != null && !st.type.equals("youtube", ignoreCase = true)) {
                            router.recordSuccess(currentNetworkProfile.isp, st.url)
                        }
                        onStreamHealthReported(ch.id, ChannelHealth.ALIVE, st?.latencyMs ?: 0)
                    }
                    _state.update {
                        it.copy(
                            isBuffering = false,
                            isReady = true,
                            failoverMessage = null
                        )
                    }
                }
                Player.STATE_ENDED -> {
                    val endedId = _state.value.channel?.id.orEmpty()
                    if (endedId.startsWith("vod_")) {
                        cancelWatchdog()
                        onLog(LogLevel.INFO, "[VOD] Đã phát xong ${_state.value.channel?.name.orEmpty()}")
                        _state.update { it.copy(isBuffering = false, isPaused = true, isEnded = true) }
                    } else if (isSlotActive && !_state.value.isYouTubeMode) {
                        onLog(LogLevel.WARN, "[Slot ${slotIndex + 1}] Luồng kết thúc bất ngờ, kích hoạt Failover.")
                        advanceToNextStream("Luồng kết thúc")
                    }
                }
                Player.STATE_IDLE -> Unit
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            cancelWatchdog()
            val cur = _state.value
            val ch = cur.channel
            val chName = ch?.name ?: "Kênh"
            val idx = cur.activeStreamIndex + 1
            val httpCode = VodStreamHttpUtils.extractHttpStatusCode(error)
            val readable = VodStreamHttpUtils.formatReadablePlaybackError(error.errorCodeName, httpCode)
            val logDetail = if (httpCode > 0) "$readable (${error.errorCodeName})" else readable
            onLog(
                LogLevel.ERROR,
                "[Media3 Error] Ô ${slotIndex + 1} ($chName) Nguồn #$idx: $logDetail"
            )
            if (!isSlotActive) return
            val failedStream = cur.activeStream
            val curPosMs = maxOf(cur.positionMs, _player?.currentPosition ?: 0L)
            val isVod = ch?.id?.startsWith("vod_") == true

            // 1) GLES shader / VideoFrameProcessor crash -> bypass upscale effects for this channel & resume
            val isGlError = error.errorCode == PlaybackException.ERROR_CODE_VIDEO_FRAME_PROCESSING_FAILED ||
                error.errorCode == PlaybackException.ERROR_CODE_VIDEO_FRAME_PROCESSOR_INIT_FAILED
            if (isGlError && ch != null && upscaleMode != UpscaleMode.OFF && glEffectsBypassedForChannelId != ch.id) {
                glEffectsBypassedForChannelId = ch.id
                pendingResumePositionMs = if (isVod) curPosMs else 0L
                pendingResumePaused = false
                onLog(LogLevel.WARN, "[GPU Upscale Bypass] ${error.errorCodeName} → tắt tạm shader cho $chName & phát tiếp")
                recreatePlayerAndResume()
                return
            }

            // 2) Hardware decoder init / format failure -> retry once with software decoder & resume
            val isDecodeError = error.errorCode in setOf(
                PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
                PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
                PlaybackException.ERROR_CODE_DECODING_FAILED
            )
            if (isDecodeError && ch != null && hardwareDecode && swDecodeFallbackForChannelId != ch.id) {
                swDecodeFallbackForChannelId = ch.id
                pendingResumePositionMs = if (isVod) curPosMs else 0L
                pendingResumePaused = false
                onLog(LogLevel.WARN, "[SW Decode Fallback] ${error.errorCodeName} → chuyển giải mã phần mềm cho $chName")
                recreatePlayerAndResume()
                return
            }

            // 3) VOD mid-playback transient IO / timeout / behind-live-window retry with backoff
            val isTransientIo = error.errorCode in setOf(
                PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
                PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
                PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
                PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE,
                PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW
            ) || (error.errorCode == PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS &&
                httpCode in setOf(429, 500, 502, 503, 504))
            if (isVod && ch != null && failedStream != null && isTransientIo && curPosMs >= 2_000L) {
                if (vodIoRetryUrl != failedStream.url) {
                    vodIoRetryUrl = failedStream.url
                    vodIoRetryCount = 0
                }
                val backoffMs = VodStreamHttpUtils.nextVodTransientRetryDelayMs(vodIoRetryCount)
                if (backoffMs != null) {
                    vodIoRetryCount++
                    vodLastHealthyMs = 0L
                    onLog(
                        LogLevel.WARN,
                        "[VOD Retry] ${error.errorCodeName} (HTTP $httpCode) tại ${formatMediaTime(curPosMs)} → nối lại sau ${backoffMs}ms (lần $vodIoRetryCount)"
                    )
                    _state.update {
                        it.copy(
                            isBuffering = true,
                            failoverMessage = "Mạng chập chờn — tự nối lại tại ${formatMediaTime(curPosMs)}..."
                        )
                    }
                    vodRecoveryJob?.cancel()
                    vodRecoveryJob = scope.launch {
                        delay(backoffMs)
                        val latest = _state.value
                        if (!isActive || !isSlotActive || latest.isPaused || latest.channel?.id != ch.id) return@launch
                        pendingResumePositionMs = curPosMs
                        pendingResumePaused = false
                        prepareStream(ch, cur.activeStreamIndex, overrideStream = failedStream)
                    }
                    return
                }
            }

            // 4) Mid-movie corrupted HLS/container segment skip (+6s -> +12s -> +20s)
            val isContainerOrDecodeError = error.errorCode in setOf(
                PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
                PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED,
                PlaybackException.ERROR_CODE_DECODING_FAILED
            )
            if (isVod && ch != null && failedStream != null && isContainerOrDecodeError && curPosMs >= 2_000L) {
                if (vodContainerSkipUrl != failedStream.url) {
                    vodContainerSkipUrl = failedStream.url
                    vodContainerSkipCount = 0
                }
                val skipMs = VodStreamHttpUtils.nextContainerSkipMs(vodContainerSkipCount)
                if (skipMs != null) {
                    vodContainerSkipCount++
                    vodContainerLastHealthyMs = 0L
                    pendingResumePositionMs = curPosMs + skipMs
                    pendingResumePaused = false
                    val skipSec = skipMs / 1_000L
                    onLog(
                        LogLevel.WARN,
                        "[VOD Skip] ${error.errorCodeName} tại ${formatMediaTime(curPosMs)} → bỏ qua +${skipSec}s (lần $vodContainerSkipCount)"
                    )
                    _state.update {
                        it.copy(
                            isBuffering = true,
                            failoverMessage = "Bỏ qua đoạn lỗi container (+${skipSec}s)..."
                        )
                    }
                    prepareStream(ch, cur.activeStreamIndex, overrideStream = failedStream)
                    return
                }
            }

            // 5) VOD HTTP / MIME / Manifest recovery probe (expands UA/Referer/Range & detects true container from bytes)
            val canTryVodRecovery = isVod &&
                ch != null &&
                failedStream != null &&
                vodHttpRecoveryAttemptedUrl != failedStream.url &&
                ((error.errorCode == PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS &&
                    httpCode in setOf(0, 400, 401, 403, 404, 405, 410, 416, 421, 429, 500, 502, 503, 504)) ||
                    error.errorCode in setOf(
                        PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
                        PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
                        PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED,
                        PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED,
                        PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
                        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
                        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT
                    ))
            if (canTryVodRecovery) {
                attemptVodHttpRecovery(ch, cur.activeStreamIndex, failedStream, error.errorCodeName, httpCode, curPosMs)
            } else {
                advanceToNextStream(readable, httpCode)
            }
        }

        override fun onVideoSizeChanged(videoSize: VideoSize) {
            _state.update {
                val effectiveHeight = if (sourceVideoHeight > 0) sourceVideoHeight else videoSize.height
                it.copy(
                    videoWidth = if (it.videoWidth > 0 && sourceVideoHeight > 0) it.videoWidth else videoSize.width,
                    videoHeight = effectiveHeight,
                    upscaleBadge = GpuVideoUpscaler.activeBadge(upscaleMode, upscaleAuto720pOnly, effectiveHeight, upscaleIsAuto)
                )
            }
        }

        override fun onTracksChanged(tracks: Tracks) {
            val heights = tracks.groups
                .asSequence()
                .filter { it.type == C.TRACK_TYPE_VIDEO }
                .flatMap { group ->
                    (0 until group.length).asSequence().mapNotNull { i ->
                        if (!group.isTrackSupported(i)) return@mapNotNull null
                        val fmt = group.getTrackFormat(i)
                        when {
                            fmt.width > 0 && fmt.height > 0 -> minOf(fmt.width, fmt.height)
                            fmt.height > 0 -> fmt.height
                            else -> null
                        }
                    }
                }
                .filter { it >= 144 }
                .distinct()
                .sortedDescending()
                .toList()
            _state.update {
                it.copy(
                    availableVideoHeights = heights,
                    hasEmbeddedSubtitles = tracks.groups.any { g -> g.type == C.TRACK_TYPE_TEXT }
                )
            }
        }

        override fun onCues(cueGroup: CueGroup) {
            val txt = cueGroup.cues
                .mapNotNull { it.text?.toString()?.trim()?.takeIf { line -> line.isNotEmpty() } }
                .joinToString(" ")
            _state.update { if (it.liveSubtitleText == txt) it else it.copy(liveSubtitleText = txt) }
        }
    }

    private val analyticsListener = object : AnalyticsListener {
        override fun onVideoInputFormatChanged(
            eventTime: AnalyticsListener.EventTime,
            format: Format,
            decoderReuseEvaluation: androidx.media3.exoplayer.DecoderReuseEvaluation?
        ) {
            if (format.height > 0) {
                sourceVideoHeight = format.height
            }
            val effectiveHeight = if (sourceVideoHeight > 0) sourceVideoHeight else _state.value.videoHeight
            _state.update {
                it.copy(
                    fps = if (format.frameRate > 0f) format.frameRate else it.fps,
                    bitrateKbps = if (format.bitrate > 0) format.bitrate / 1000 else it.bitrateKbps,
                    videoWidth = if (format.width > 0) format.width else it.videoWidth,
                    videoHeight = effectiveHeight,
                    upscaleBadge = GpuVideoUpscaler.activeBadge(upscaleMode, upscaleAuto720pOnly, effectiveHeight, upscaleIsAuto)
                )
            }
        }

        override fun onDroppedVideoFrames(
            eventTime: AnalyticsListener.EventTime,
            droppedFrames: Int,
            elapsedMs: Long
        ) {
            _state.update { it.copy(droppedFrames = it.droppedFrames + droppedFrames) }
            if (upscaleMode != UpscaleMode.OFF && _state.value.isReady && !_state.value.isBuffering && isSlotActive) {
                val now = SystemClock.elapsedRealtime()
                if (now - lastSeekOrReadyMs < 6_000L) return
                if (now - dropWindowStartMs > 5_000L) {
                    dropWindowStartMs = now
                    dropWindowCount = 0
                }
                dropWindowCount += droppedFrames
                if (dropWindowCount >= 48) {
                    val nextMode = when (upscaleMode) {
                        UpscaleMode.FSR_4K -> UpscaleMode.FSR
                        UpscaleMode.FSR -> UpscaleMode.CAS
                        else -> UpscaleMode.OFF
                    }
                    dropWindowCount = 0
                    dropWindowStartMs = now
                    val msg = "GPU quá tải (rớt khung hình) → tự hạ về ${nextMode.label}"
                    onLog(LogLevel.WARN, "[GPU Upscale Guard] $msg")
                    upscaleMode = nextMode
                    upscaleIsAuto = false
                    pendingAutoDowngradeMode = nextMode
                    recreatePlayerAndResume()
                    onUpscaleAutoDowngraded(nextMode, msg)
                }
            }
        }
    }

    private fun recreatePlayerAndResume() {
        val oldPlayer = _player ?: return
        val prevChannel = _state.value.channel
        val prevStreamIdx = _state.value.activeStreamIndex
        val wasAudioOnly = _state.value.isAudioOnly
        val wasPaused = _state.value.isPaused
        mainHandler.post {
            if (pendingResumePositionMs <= 0L) {
                pendingResumePositionMs = if (prevChannel?.id?.startsWith("vod_") == true) {
                    oldPlayer.currentPosition.coerceAtLeast(0L)
                } else {
                    0L
                }
            }
            pendingResumePaused = wasPaused
            oldPlayer.removeListener(playerListener)
            oldPlayer.removeAnalyticsListener(analyticsListener)
            oldPlayer.release()
            _player = buildExoPlayer(hardwareDecode)
            playerInstanceCounter++
            _state.update { it.copy(playerInstanceId = playerInstanceCounter) }
            setAudioOnly(wasAudioOnly)
            if (isSlotActive && prevChannel != null) {
                prepareStream(prevChannel, prevStreamIdx)
            }
        }
    }

    fun updateSettings(
        failFastSec: Int,
        hwDecode: Boolean,
        autoFrameRate: Boolean = this.autoFrameRate50Hz,
        dataSaverOn5g: Boolean = this.dataSaver5g,
        isCellular: Boolean = this.isCellularMode,
        upscaleMode: UpscaleMode = this.upscaleMode,
        upscaleIsAuto: Boolean = this.upscaleIsAuto,
        upscaleAuto720pOnly: Boolean = this.upscaleAuto720pOnly,
        upscaleSharpness: Float = this.upscaleSharpness,
        qualityCap: VideoQualityCap? = null
    ) {
        val clamped = failFastSec.coerceIn(2, 10)
        val clampedSharp = upscaleSharpness.coerceIn(0.2f, 1.0f)
        val effectiveUpscaleMode = when {
            pendingAutoDowngradeMode == null -> upscaleMode
            upscaleMode == pendingAutoDowngradeMode -> {
                pendingAutoDowngradeMode = null
                upscaleMode
            }
            else -> this.upscaleMode
        }
        val recreate = hwDecode != this.hardwareDecode ||
            autoFrameRate != this.autoFrameRate50Hz ||
            effectiveUpscaleMode != this.upscaleMode ||
            upscaleAuto720pOnly != this.upscaleAuto720pOnly ||
            abs(clampedSharp - this.upscaleSharpness) > 0.04f
        this.failFastSeconds = clamped
        this.hardwareDecode = hwDecode
        this.autoFrameRate50Hz = autoFrameRate
        this.dataSaver5g = dataSaverOn5g
        this.isCellularMode = isCellular
        this.upscaleMode = effectiveUpscaleMode
        this.upscaleIsAuto = upscaleIsAuto
        this.upscaleAuto720pOnly = upscaleAuto720pOnly
        this.upscaleSharpness = clampedSharp
        if (qualityCap != null) {
            this.videoQualityCap = qualityCap
        }
        this.dropWindowCount = 0

        applyTrackSelectorParams()
        _state.update {
            it.copy(
                upscaleBadge = GpuVideoUpscaler.activeBadge(
                    effectiveUpscaleMode,
                    upscaleAuto720pOnly,
                    sourceVideoHeight.takeIf { h -> h > 0 } ?: it.videoHeight,
                    upscaleIsAuto
                )
            )
        }

        if (recreate && _player != null) {
            recreatePlayerAndResume()
        }
    }

    private fun applyTrackSelectorParams(forceHighestOverride: Boolean = false) {
        val ts = trackSelector ?: return
        val isLiveCamChannel = forceHighestOverride || _state.value.channel?.id?.startsWith("vod_sc_") == true
        val forceHighest = isLiveCamChannel || ((videoQualityCap == VideoQualityCap.HIGHEST) && !(dataSaver5g && isCellularMode))
        val builder = ts.buildUponParameters()
            .setExceedVideoConstraintsIfNecessary(true)
        if (forceHighest) {
            builder
                .setForceHighestSupportedBitrate(true)
                .setMaxVideoBitrate(Int.MAX_VALUE)
                .clearVideoSizeConstraints()
                .clearViewportSizeConstraints()
        } else {
            val dataCap = if (dataSaver5g && isCellularMode) 4_800_000 else Int.MAX_VALUE
            val effectiveBitrate = minOf(dataCap, videoQualityCap.maxBitrate)
            builder
                .setForceHighestSupportedBitrate(false)
                .setMaxVideoBitrate(effectiveBitrate)
            if (videoQualityCap.maxHeight < Int.MAX_VALUE) {
                val maxW = when (videoQualityCap) {
                    VideoQualityCap.HIGHEST -> Int.MAX_VALUE
                    VideoQualityCap.P1080 -> 1920
                    VideoQualityCap.P720 -> 1280
                    VideoQualityCap.P480 -> 854
                    VideoQualityCap.AUTO -> Int.MAX_VALUE
                }
                builder.setMaxVideoSize(maxW, videoQualityCap.maxHeight)
            } else {
                builder.clearVideoSizeConstraints()
            }
        }
        val nextParams = builder.build()
        if (ts.parameters != nextParams) {
            ts.parameters = nextParams
        }
    }

    /**
     * Lightweight TCP/TLS + DNS pre-warming for Instant Zap on neighbor & favorite channels.
     */
    fun prewarmUrls(urls: List<String>) {
        val targets = urls.filter { it.startsWith("http") && "youtube" !in it }.distinct().take(4)
        if (targets.isEmpty()) return
        prewarmJob?.cancel()
        prewarmJob = scope.launch(Dispatchers.IO) {
            targets.forEach { target ->
                runCatching {
                    val req = Request.Builder()
                        .url(target)
                        .header("User-Agent", DEFAULT_USER_AGENT)
                        .header("Range", "bytes=0-1023")
                        .build()
                    httpClient.newCall(req).execute().use { it.body?.close() }
                }
            }
        }
    }

    fun setVolume(volume: Float) {
        currentVolume = volume
        _player?.volume = volume * dubDuckMultiplier
    }

    fun setDubDucking(ducked: Boolean, duckFactor: Float = 0.25f) {
        val target = if (ducked) duckFactor.coerceIn(0.08f, 0.85f) else 1.0f
        if (abs(dubDuckMultiplier - target) < 0.02f) return
        duckJob?.cancel()
        val start = dubDuckMultiplier.coerceIn(0.05f, 1.0f)
        val lnStart = kotlin.math.ln(start.toDouble())
        val lnTarget = kotlin.math.ln(target.toDouble())
        val steps = if (ducked) 5 else 10
        val stepDelayMs = if (ducked) 11L else 28L // 55ms attack / 280ms smooth release
        duckJob = scope.launch {
            for (step in 1..steps) {
                val t = step.toFloat() / steps.toFloat()
                // Ease-out curve in log-dB space matches human loudness perception.
                val eased = if (ducked) t else (1f - (1f - t) * (1f - t))
                dubDuckMultiplier = kotlin.math.exp(lnStart + (lnTarget - lnStart) * eased).toFloat()
                _player?.volume = currentVolume * dubDuckMultiplier
                delay(stepDelayMs)
            }
            dubDuckMultiplier = target
            _player?.volume = currentVolume * target
        }
    }

    fun setSlotActive(active: Boolean) {
        isSlotActive = active
        if (!active) {
            cancelWatchdog()
            raceJob?.cancel()
            ytResolveJob?.cancel()
            vodRecoveryJob?.cancel()
            vodHttpRecoveryAttemptedUrl = null
            vodContainerSkipUrl = ""
            vodContainerSkipCount = 0
            vodContainerLastHealthyMs = 0L
            vodIoRetryUrl = ""
            vodIoRetryCount = 0
            vodWatchdogReconnectCount = 0
            vodLastHealthyMs = 0L
            glEffectsBypassedForChannelId = null
            swDecodeFallbackForChannelId = null
            _player?.let {
                it.playWhenReady = false
                it.stop()
            }
            _state.update { it.copy(isBuffering = false, failoverMessage = null) }
        }
    }

    fun playChannelSmart(
        channel: Channel,
        net: NetworkProfile,
        smartEnabled: Boolean,
        dataSaverOn5g: Boolean
    ) {
        currentNetworkProfile = net
        isCellularMode = net.transport == NetworkTransport.CELLULAR
        dataSaver5g = dataSaverOn5g
        applyTrackSelectorParams(forceHighestOverride = channel.id.startsWith("vod_sc_"))

        val streams = channel.streams
        if (streams.isEmpty()) {
            onLog(LogLevel.WARN, "[Slot ${slotIndex + 1}] ${channel.name} không có luồng phát.")
            return
        }
        if (!smartEnabled || streams.size <= 1) {
            activeRouteOrder = streams.indices.toList()
            playChannel(channel, 0, routeLabel = "Thủ công • ${net.summaryLabel}")
            return
        }

        isSlotActive = true
        raceJob?.cancel()
        cancelWatchdog()
        ytResolveJob?.cancel()
        vodRecoveryJob?.cancel()
        vodHttpRecoveryAttemptedUrl = null
        vodContainerSkipUrl = ""
        vodContainerSkipCount = 0
        vodContainerLastHealthyMs = 0L
        vodIoRetryUrl = ""
        vodIoRetryCount = 0
        vodWatchdogReconnectCount = 0
        vodLastHealthyMs = 0L
        glEffectsBypassedForChannelId = null
        swDecodeFallbackForChannelId = null

        val ranked = router.rankStreams(streams, net, dataSaverOn5g)
        activeRouteOrder = ranked
        val routeText = "Smart Router • ${net.summaryLabel}"
        sourceVideoHeight = 0
        dropWindowCount = 0

        _state.update {
            it.copy(
                channel = channel,
                activeStreamIndex = ranked.firstOrNull() ?: 0,
                isYouTubeMode = false,
                isBuffering = true,
                isReady = false,
                isPaused = false,
                failoverMessage = null,
                streamErrorCount = 0,
                lastFailedStreamUrl = "",
                lastFailedHttpCode = 0,
                suggestWebViewFallbackUrl = null,
                videoWidth = 0,
                videoHeight = 0,
                fps = 0f,
                bitrateKbps = 0,
                droppedFrames = 0,
                routeSummary = routeText,
                upscaleBadge = "",
                availableVideoHeights = emptyList()
            )
        }

        raceJob = scope.launch {
            val winnerIdx = router.raceTopCandidates(streams, ranked, net, httpClient)
            if (!isActive || !isSlotActive || _state.value.isPaused || _state.value.channel?.id != channel.id) return@launch
            activeRouteOrder = listOf(winnerIdx) + ranked.filterNot { it == winnerIdx }
            onLog(
                LogLevel.OK,
                "[Smart Router] ${channel.name} (${net.summaryLabel}) → Nguồn #${winnerIdx + 1} (${streams[winnerIdx].label})"
            )
            prepareStream(channel, winnerIdx)
        }
    }

    fun onNetworkProfileChanged(
        newProfile: NetworkProfile,
        smartEnabled: Boolean,
        dataSaverOn5g: Boolean
    ): Boolean {
        currentNetworkProfile = newProfile
        isCellularMode = newProfile.transport == NetworkTransport.CELLULAR
        dataSaver5g = dataSaverOn5g
        applyTrackSelectorParams()

        val cur = _state.value
        val ch = cur.channel ?: return false
        if (!isSlotActive || cur.isPaused || !smartEnabled || ch.streams.size <= 1) return false
        val curStream = cur.activeStream ?: return false

        val incompatible = !router.isStreamCompatible(curStream, newProfile)
        val ranked = router.rankStreams(ch.streams, newProfile, dataSaverOn5g)
        val bestIdx = ranked.firstOrNull() ?: cur.activeStreamIndex
        val curScore = router.scoreStream(curStream, newProfile, dataSaverOn5g)
        val bestScore = router.scoreStream(ch.streams[bestIdx], newProfile, dataSaverOn5g)

        val shouldSwitch = incompatible || (bestIdx != cur.activeStreamIndex && (bestScore - curScore >= 500.0 || cur.isBuffering))
        if (shouldSwitch) {
            onLog(LogLevel.INFO, "[Seamless Handover] ${newProfile.summaryLabel} → tối ưu luồng ${ch.name}")
            playChannelSmart(ch, newProfile, smartEnabled = true, dataSaverOn5g = dataSaverOn5g)
            return true
        }
        _state.update { it.copy(routeSummary = "Smart Router • ${newProfile.summaryLabel}") }
        return false
    }

    fun playChannelAtPosition(
        channel: Channel,
        startPositionMs: Long,
        startStreamIndex: Int = 0
    ) {
        pendingResumePositionMs = startPositionMs.coerceAtLeast(0L)
        pendingResumePaused = false
        playChannel(channel, startStreamIndex)
    }

    fun playChannel(
        channel: Channel,
        startStreamIndex: Int = 0,
        routeLabel: String = "Thủ công • ${currentNetworkProfile.summaryLabel}"
    ) {
        audioTapProcessor?.resetCaptureBuffer()
        isSlotActive = true
        raceJob?.cancel()
        vodRecoveryJob?.cancel()
        vodHttpRecoveryAttemptedUrl = null
        vodContainerSkipUrl = ""
        vodContainerSkipCount = 0
        vodContainerLastHealthyMs = 0L
        vodIoRetryUrl = ""
        vodIoRetryCount = 0
        vodWatchdogReconnectCount = 0
        vodLastHealthyMs = 0L
        glEffectsBypassedForChannelId = null
        swDecodeFallbackForChannelId = null
        val streams = channel.streams
        if (streams.isEmpty()) {
            onLog(LogLevel.WARN, "[Slot ${slotIndex + 1}] ${channel.name} không có luồng phát.")
            return
        }
        val safeIdx = startStreamIndex.coerceIn(0, streams.lastIndex)
        activeRouteOrder = listOf(safeIdx) + streams.indices.filterNot { it == safeIdx }
        sourceVideoHeight = 0
        dropWindowCount = 0
        _state.update {
            it.copy(
                channel = channel,
                activeStreamIndex = safeIdx,
                isPaused = false,
                failoverMessage = null,
                streamErrorCount = 0,
                lastFailedStreamUrl = "",
                lastFailedHttpCode = 0,
                suggestWebViewFallbackUrl = null,
                videoWidth = 0,
                videoHeight = 0,
                fps = 0f,
                bitrateKbps = 0,
                droppedFrames = 0,
                routeSummary = routeLabel,
                upscaleBadge = "",
                availableVideoHeights = emptyList()
            )
        }
        prepareStream(channel, safeIdx)
    }

    private fun prepareStream(
        channel: Channel,
        streamIndex: Int,
        overrideStream: StreamSource? = null
    ) {
        cancelWatchdog()
        ytResolveJob?.cancel()
        sourceVideoHeight = 0
        dropWindowCount = 0
        val stream = overrideStream ?: channel.streams.getOrNull(streamIndex) ?: return

        if (stream.type.equals("youtube", ignoreCase = true)) {
            _player?.let {
                it.playWhenReady = false
                it.stop()
            }
            val directId = stream.videoId ?: extractYouTubeIdFromUrl(stream.url)
            _state.update {
                it.copy(
                    activeStreamIndex = streamIndex,
                    isYouTubeMode = true,
                    youtubeUrl = stream.url,
                    youtubeVideoId = directId,
                    isBuffering = directId == null,
                    isReady = directId != null,
                    failoverMessage = null,
                    lastFailedHttpCode = 0,
                    suggestWebViewFallbackUrl = null
                )
            }
            onLog(
                LogLevel.OK,
                "[YouTube Fallback] Ô ${slotIndex + 1} chuyển sang ${stream.label} (${channel.name})"
            )
            if (directId == null) {
                resolveYouTubeIdAsync(stream.url)
            }
            return
        }

        val sanitizedUrl = VodStreamHttpUtils.sanitizeHttpStreamUrl(stream.url)
        val (explicitUserAgent, cleanHeaders) = VodStreamHttpUtils.sanitizeStreamHeaders(stream.headers)
        val normalizedHeaders = LinkedHashMap(cleanHeaders)
        val isVod = channel.id.startsWith("vod_")
        if (isVod) {
            // Strip any static Cookie header so WebViewCookieJar manages domain-scoped cookies safely across redirects.
            normalizedHeaders.keys.removeAll { it.equals("Cookie", ignoreCase = true) }
        }
        val userAgent = explicitUserAgent?.takeIf { it.isNotBlank() } ?: DEFAULT_USER_AGENT
        val timeoutMs = (failFastSeconds * 1000).coerceIn(2000, 10_000)

        val dataSourceFactory: HttpDataSource.Factory = if (isVod) {
            val vodOkClient = httpClient.newBuilder()
                .cookieJar(WebViewCookieJar())
                .connectTimeout(12_000L, TimeUnit.MILLISECONDS)
                .readTimeout(20_000L, TimeUnit.MILLISECONDS)
                .followRedirects(true)
                .followSslRedirects(true)
                .build()
            OkHttpMediaDataSource.Factory(vodOkClient, userAgent).apply {
                if (normalizedHeaders.isNotEmpty()) {
                    setDefaultRequestProperties(normalizedHeaders)
                }
            }
        } else {
            DefaultHttpDataSource.Factory()
                .setUserAgent(userAgent)
                .setConnectTimeoutMs(timeoutMs)
                .setReadTimeoutMs(timeoutMs)
                .setAllowCrossProtocolRedirects(true)
                .apply {
                    if (normalizedHeaders.isNotEmpty()) {
                        setDefaultRequestProperties(normalizedHeaders)
                    }
                }
        }

        val mediaItem = MediaItem.fromUri(Uri.parse(sanitizedUrl))
        val cleanPath = sanitizedUrl.substringBefore("?")
        val isAutoDetect = stream.type.equals("auto", ignoreCase = true)
        val useProgressive = stream.type.equals("mpegts", ignoreCase = true) ||
            stream.type.equals("mp4", ignoreCase = true) ||
            stream.type.equals("progressive", ignoreCase = true) ||
            M3uParser.isMpegTsUrl(sanitizedUrl) ||
            VodStreamHttpUtils.isProgressiveExtension(cleanPath)
        val mediaSource = when {
            isAutoDetect -> DefaultMediaSourceFactory(dataSourceFactory, DefaultExtractorsFactory())
                .createMediaSource(mediaItem)
            useProgressive -> ProgressiveMediaSource.Factory(dataSourceFactory, DefaultExtractorsFactory())
                .createMediaSource(mediaItem)
            else -> {
                val hlsItem = MediaItem.Builder()
                    .setUri(Uri.parse(sanitizedUrl))
                    .setMimeType(MimeTypes.APPLICATION_M3U8)
                    .build()
                val lenientHlsExtractor = DefaultHlsExtractorFactory(
                    DefaultTsPayloadReaderFactory.FLAG_ALLOW_NON_IDR_KEYFRAMES or
                        DefaultTsPayloadReaderFactory.FLAG_DETECT_ACCESS_UNITS,
                    true
                )
                HlsMediaSource.Factory(dataSourceFactory)
                    .setExtractorFactory(lenientHlsExtractor)
                    .setAllowChunklessPreparation(true)
                    .createMediaSource(hlsItem)
            }
        }

        if (!isVod) {
            currentPlaybackSpeed = 1.0f
            dubDuckMultiplier = 1f
        }
        val resumePos = pendingResumePositionMs
        pendingResumePositionMs = 0L
        val resumePaused = pendingResumePaused
        pendingResumePaused = false
        _state.update {
            it.copy(
                activeStreamIndex = streamIndex,
                isYouTubeMode = false,
                youtubeUrl = "",
                youtubeVideoId = null,
                isBuffering = true,
                isReady = false,
                isEnded = false,
                isPaused = resumePaused,
                playbackSpeed = currentPlaybackSpeed,
                availableVideoHeights = emptyList(),
                liveSubtitleText = "",
                hasEmbeddedSubtitles = false,
                lastFailedStreamUrl = "",
                lastFailedHttpCode = 0,
                suggestWebViewFallbackUrl = null
            )
        }
        applyTrackSelectorParams(forceHighestOverride = channel.id.startsWith("vod_sc_"))

        runCatching {
            val exo = player
            exo.setMediaSource(mediaSource)
            if (resumePos > 1_000L && isVod) {
                exo.seekTo(resumePos)
            }
            exo.prepare()
            exo.setPlaybackSpeed(currentPlaybackSpeed)
            exo.playWhenReady = !resumePaused
            exo.volume = currentVolume * dubDuckMultiplier

            onLog(
                LogLevel.INFO,
                "[Media3] Ô ${slotIndex + 1} mở ${channel.name} — Nguồn #${streamIndex + 1} (${stream.label})"
            )
            armWatchdog("Timeout ${failFastSeconds}s từ Nguồn #${streamIndex + 1}")
        }.onFailure { err ->
            onLog(LogLevel.ERROR, "[Media3 Init Error] Ô ${slotIndex + 1}: ${err.message}")
            advanceToNextStream("Lỗi khởi tạo Media3")
        }
    }

    private fun attemptVodHttpRecovery(
        channel: Channel,
        streamIndex: Int,
        failedStream: StreamSource,
        errorCodeName: String,
        httpCode: Int,
        resumePosMs: Long = 0L
    ) {
        vodHttpRecoveryAttemptedUrl = failedStream.url
        vodRecoveryJob?.cancel()
        _state.update {
            it.copy(
                isBuffering = true,
                failoverMessage = "Đang tự tối ưu kết nối phát..."
            )
        }
        val (explicitUa, cleanHdrs) = VodStreamHttpUtils.sanitizeStreamHeaders(failedStream.headers)
        val mergedHdrs = LinkedHashMap(cleanHdrs).apply {
            keys.removeAll { it.equals("Cookie", ignoreCase = true) }
        }
        val recoveryClient = httpClient.newBuilder()
            .cookieJar(WebViewCookieJar())
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()

        vodRecoveryJob = scope.launch(Dispatchers.IO) {
            val outcome = VodHttpPlaybackRecovery.probeAndRecover(
                client = recoveryClient,
                originalUrl = failedStream.url,
                initialHeaders = mergedHdrs,
                initialUserAgent = explicitUa ?: DEFAULT_USER_AGENT,
                failedHttpCode = httpCode
            )
            mainHandler.post {
                val cur = _state.value
                if (!isSlotActive || cur.channel?.id != channel.id) return@post
                when (outcome) {
                    is VodHttpPlaybackRecovery.ProbeOutcome.RetryDirect -> {
                        onLog(
                            LogLevel.OK,
                            "[VOD Recovery] Tự tối ưu thành công (${outcome.streamType}) cho ${channel.name}"
                        )
                        if (resumePosMs >= 2_000L) {
                            pendingResumePositionMs = resumePosMs
                            pendingResumePaused = false
                        }
                        _state.update { it.copy(failoverMessage = null) }
                        prepareStream(
                            channel,
                            streamIndex,
                            overrideStream = failedStream.copy(
                                url = outcome.finalUrl,
                                type = outcome.streamType,
                                headers = outcome.headers
                            )
                        )
                    }
                    is VodHttpPlaybackRecovery.ProbeOutcome.UseWebView -> {
                        onLog(LogLevel.WARN, "[VOD Recovery] ${outcome.reason} → gợi ý mở WebView")
                        _state.update {
                            it.copy(
                                isBuffering = false,
                                lastFailedHttpCode = httpCode,
                                lastFailedStreamUrl = failedStream.url,
                                suggestWebViewFallbackUrl = outcome.targetUrl,
                                failoverMessage = outcome.reason,
                                streamErrorCount = it.streamErrorCount + 1
                            )
                        }
                    }
                    is VodHttpPlaybackRecovery.ProbeOutcome.Failed -> {
                        val finalCode = if (outcome.httpCode > 0) outcome.httpCode else httpCode
                        val readable = VodStreamHttpUtils.formatReadablePlaybackError(errorCodeName, finalCode)
                        advanceToNextStream(readable, finalCode)
                    }
                }
            }
        }
    }

    private fun resolveYouTubeIdAsync(url: String) {
        ytResolveJob = scope.launch(Dispatchers.IO) {
            val resolved = runCatching {
                val req = Request.Builder()
                    .url(url)
                    .header("User-Agent", DEFAULT_USER_AGENT)
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use null
                    val html = resp.body?.string().orEmpty()
                    YOUTUBE_ID_REGEX.find(html)?.groupValues?.getOrNull(1)
                }
            }.getOrNull()

            mainHandler.post {
                if (!_state.value.isYouTubeMode) return@post
                if (resolved != null) {
                    _state.update {
                        it.copy(youtubeVideoId = resolved, isBuffering = false, isReady = true)
                    }
                } else {
                    onLog(LogLevel.WARN, "[YouTube] Không tách được Video ID trực tiếp từ $url")
                    _state.update {
                        it.copy(
                            isBuffering = false,
                            failoverMessage = "Kênh YouTube này hiện chưa phát trực tiếp"
                        )
                    }
                }
            }
        }
    }

    private fun extractYouTubeIdFromUrl(url: String): String? {
        return YOUTUBE_SHORT_REGEX.find(url)?.groupValues?.getOrNull(1)
    }

    private fun armWatchdog(reason: String) {
        watchdogJob?.cancel()
        val expectedChannelId = _state.value.channel?.id
        val expectedStreamIdx = _state.value.activeStreamIndex
        val isVod = _state.value.isVodPlayback
        val curPosAtArm = maxOf(_state.value.positionMs, _player?.currentPosition ?: 0L)
        val waitMs = when {
            !isVod -> failFastSeconds * 1000L
            curPosAtArm >= 2_000L -> 20_000L
            else -> maxOf(failFastSeconds * 1000L, 16_000L)
        }
        watchdogJob = scope.launch {
            delay(waitMs)
            val current = _state.value
            if (isActive &&
                isSlotActive &&
                !current.isYouTubeMode &&
                !current.isPaused &&
                !current.isReady &&
                current.channel?.id == expectedChannelId &&
                current.activeStreamIndex == expectedStreamIdx
            ) {
                val curCh = current.channel
                val livePos = maxOf(current.positionMs, _player?.currentPosition ?: 0L)
                if (isVod && curCh != null && livePos >= 2_000L && vodWatchdogReconnectCount < 2) {
                    vodWatchdogReconnectCount++
                    vodLastHealthyMs = 0L
                    pendingResumePositionMs = livePos
                    pendingResumePaused = false
                    onLog(
                        LogLevel.WARN,
                        "[VOD Reconnect] Buffering quá ${waitMs / 1000}s tại ${formatMediaTime(livePos)} → nối lại (lần $vodWatchdogReconnectCount)"
                    )
                    _state.update {
                        it.copy(
                            isBuffering = true,
                            failoverMessage = "Kết nối chậm — tự nối lại tại ${formatMediaTime(livePos)}..."
                        )
                    }
                    prepareStream(curCh, current.activeStreamIndex)
                    return@launch
                }
                onLog(
                    LogLevel.WARN,
                    "[Watchdog Fail-Fast] Ô ${slotIndex + 1} (${current.channel?.name}) $reason — Tự chuyển nguồn..."
                )
                advanceToNextStream(reason)
            }
        }
    }

    private fun cancelWatchdog() {
        watchdogJob?.cancel()
        watchdogJob = null
    }

    fun advanceToNextStream(reason: String, httpCode: Int = 0) {
        val current = _state.value
        if (current.isPaused || !isSlotActive) return
        val channel = current.channel ?: return
        current.activeStream?.let { failed ->
            if (!failed.type.equals("youtube", ignoreCase = true)) {
                router.recordFailure(currentNetworkProfile.isp, failed.url, httpCode)
            }
        }
        if (channel.streams.size <= 1) {
            val failedUrl = current.activeStream?.url.orEmpty()
            onStreamHealthReported(channel.id, ChannelHealth.DEAD, -1)
            _state.update {
                it.copy(
                    isBuffering = false,
                    failoverMessage = "$reason • Không còn nguồn dự phòng",
                    lastFailedStreamUrl = failedUrl,
                    lastFailedHttpCode = httpCode,
                    streamErrorCount = it.streamErrorCount + 1
                )
            }
            onLog(LogLevel.ERROR, "[Failover] ${channel.name} chỉ có 1 nguồn, không thể chuyển tiếp.")
            return
        }

        val order = if (activeRouteOrder.size == channel.streams.size) {
            activeRouteOrder
        } else {
            channel.streams.indices.toList()
        }
        val curPos = order.indexOf(current.activeStreamIndex).let { if (it < 0) 0 else it }
        val nextIdx = order.getOrNull(curPos + 1)
        if (nextIdx == null) {
            onStreamHealthReported(channel.id, ChannelHealth.DEAD, -1)
            _state.update {
                it.copy(
                    isBuffering = false,
                    failoverMessage = "$reason • Đã thử hết ${channel.streams.size} nguồn",
                    lastFailedHttpCode = httpCode
                )
            }
            onLog(LogLevel.ERROR, "[Failover] ${channel.name} đã thử hết toàn bộ nguồn dự phòng.")
            return
        }

        val nextStream = channel.streams[nextIdx]
        _state.update {
            it.copy(
                failoverMessage = "Fail-Fast: $reason → Chuyển sang Nguồn #${nextIdx + 1} (${nextStream.label})"
            )
        }
        onLog(
            LogLevel.OK,
            "[Auto-Failover] Ô ${slotIndex + 1} (${channel.name}) → Nguồn #${nextIdx + 1} (${nextStream.label})"
        )
        prepareStream(channel, nextIdx)
    }

    fun triggerManualFailoverTest() {
        val current = _state.value
        val ch = current.channel ?: return
        if (ch.streams.size <= 1) {
            _state.update { it.copy(failoverMessage = "Kênh chỉ có 1 nguồn — không có nguồn dự phòng để chuyển") }
            scope.launch {
                delay(2200)
                _state.update { it.copy(failoverMessage = null) }
            }
            return
        }
        val nextIdx = (current.activeStreamIndex + 1) % ch.streams.size
        onLog(
            LogLevel.WARN,
            "[Test Failover] Giả lập lỗi HTTP 503 ở Ô ${slotIndex + 1} (${ch.name}) → Nhảy sang Nguồn #${nextIdx + 1}"
        )
        _state.update {
            it.copy(failoverMessage = "Mô phỏng HTTP 503 • Đang chuyển sang Nguồn #${nextIdx + 1}...")
        }
        scope.launch {
            delay(900)
            prepareStream(ch, nextIdx)
        }
    }

    fun nextSource() {
        val current = _state.value
        val ch = current.channel ?: return
        if (ch.streams.size <= 1) return
        val nextIdx = (current.activeStreamIndex + 1) % ch.streams.size
        playStreamAt(nextIdx)
    }

    fun playStreamAt(streamIndex: Int) {
        val ch = _state.value.channel ?: return
        val safeIdx = streamIndex.coerceIn(0, ch.streams.lastIndex.coerceAtLeast(0))
        val target = ch.streams.getOrNull(safeIdx) ?: return
        onLog(LogLevel.INFO, "[Stream Switch] ${ch.name} → Nguồn #${safeIdx + 1} (${target.label})")
        prepareStream(ch, safeIdx)
    }

    /**
     * Plays a locally saved DVR .ts segment directly inside Media3 ExoPlayer.
     */
    fun playLocalFile(filePath: String, title: String) {
        val file = File(filePath)
        if (!file.exists() || file.length() <= 0L) {
            onLog(LogLevel.WARN, "[DVR] Không tìm thấy tệp ghi: $filePath")
            return
        }
        cancelWatchdog()
        val localChannel = Channel(
            id = "dvr_local_${file.name}",
            name = "DVR: $title",
            group = "Bản ghi DVR",
            streams = listOf(StreamSource(url = Uri.fromFile(file).toString(), type = "file", label = "DVR Offline"))
        )
        _state.update {
            it.copy(
                channel = localChannel,
                activeStreamIndex = 0,
                isYouTubeMode = false,
                youtubeVideoId = null,
                isBuffering = true,
                isReady = false,
                isPaused = false,
                failoverMessage = null
            )
        }
        val exo = player
        val dataSourceFactory = DefaultDataSource.Factory(context)
        val mediaSource = ProgressiveMediaSource.Factory(dataSourceFactory)
            .createMediaSource(MediaItem.fromUri(Uri.fromFile(file)))
        exo.setMediaSource(mediaSource)
        exo.prepare()
        exo.playWhenReady = true
        onLog(LogLevel.OK, "[DVR Playback] Đang phát bản ghi: $title (${file.length() / 1024} KB)")
    }

    fun togglePlayPause() {
        if (_state.value.isYouTubeMode) {
            _state.update { it.copy(isPaused = !it.isPaused) }
            return
        }
        val exo = _player ?: return
        if (exo.playbackState == Player.STATE_ENDED) {
            exo.seekTo(0L)
            exo.playWhenReady = true
            _state.update { it.copy(isPaused = false, isEnded = false, positionMs = 0L) }
            return
        }
        val willPause = exo.isPlaying || exo.playWhenReady
        exo.playWhenReady = !willPause
        _state.update { it.copy(isPaused = willPause) }
        if (willPause) cancelWatchdog()
    }

    fun setPlaybackSpeed(speed: Float) {
        if (_state.value.isYouTubeMode) return
        val clamped = speed.coerceIn(0.5f, 2.0f)
        currentPlaybackSpeed = clamped
        _player?.setPlaybackSpeed(clamped)
        _state.update { it.copy(playbackSpeed = clamped) }
    }

    fun cyclePlaybackSpeed(): Float {
        if (_state.value.isYouTubeMode) return 1.0f
        val cur = currentPlaybackSpeed
        val idx = VOD_PLAYBACK_SPEEDS.indexOfFirst { abs(it - cur) < 0.05f }
        val next = VOD_PLAYBACK_SPEEDS[if (idx >= 0) (idx + 1) % VOD_PLAYBACK_SPEEDS.size else 2]
        setPlaybackSpeed(next)
        return next
    }

    fun setPaused(paused: Boolean) {
        if (paused) {
            raceJob?.cancel()
            raceJob = null
            ytResolveJob?.cancel()
            ytResolveJob = null
            cancelWatchdog()
            _player?.let {
                it.playWhenReady = false
                it.pause()
            }
            _state.update { it.copy(isPaused = true, isBuffering = false) }
            return
        }
        val cur = _state.value
        if (cur.isYouTubeMode) {
            _state.update { it.copy(isPaused = false) }
            return
        }
        val ch = cur.channel
        if (ch != null && (_player == null || _player?.playbackState == Player.STATE_IDLE)) {
            _state.update { it.copy(isPaused = false) }
            prepareStream(ch, cur.activeStreamIndex)
            return
        }
        _player?.let {
            it.playWhenReady = true
            it.play()
        }
        _state.update { it.copy(isPaused = false) }
    }

    fun seekRelative(deltaMs: Long) {
        if (_state.value.isYouTubeMode) return
        val exo = _player ?: return
        val duration = exo.duration
        val target = (exo.currentPosition + deltaMs).coerceAtLeast(0L)
        val clamped = if (duration != C.TIME_UNSET && duration > 0) target.coerceAtMost(duration) else target
        lastSeekOrReadyMs = SystemClock.elapsedRealtime()
        exo.seekTo(clamped)
        _state.update { it.copy(positionMs = clamped, isEnded = false) }
    }

    fun seekToPositionMs(positionMs: Long) {
        if (_state.value.isYouTubeMode) return
        val exo = _player ?: return
        val duration = exo.duration
        val safe = positionMs.coerceAtLeast(0L)
        val clamped = if (duration != C.TIME_UNSET && duration > 0L) safe.coerceAtMost(duration) else safe
        lastSeekOrReadyMs = SystemClock.elapsedRealtime()
        exo.seekTo(clamped)
        _state.update { it.copy(positionMs = clamped, isEnded = false) }
    }

    fun seekToLiveEdge() {
        if (_state.value.isYouTubeMode) return
        _player?.seekToDefaultPosition()
    }

    fun seekToFraction(fraction: Float) {
        if (_state.value.isYouTubeMode) return
        val clamped = fraction.coerceIn(0f, 1f)
        if (!_state.value.isVodPlayback && clamped >= 0.96f) {
            seekToLiveEdge()
            return
        }
        val exo = _player ?: return
        val dur = exo.duration
        if (dur != C.TIME_UNSET && dur > 0L) {
            val targetMs = (dur * clamped).toLong().coerceIn(0L, dur)
            lastSeekOrReadyMs = SystemClock.elapsedRealtime()
            exo.seekTo(targetMs)
            _state.update { it.copy(positionMs = targetMs) }
        } else {
            val offsetBack = ((1f - clamped) * 30_000f).toLong()
            seekRelative(-offsetBack)
        }
    }

    fun setAudioOnly(enabled: Boolean) {
        isAudioOnlyEnabled = enabled
        _player?.let { exo ->
            val params = exo.trackSelectionParameters
                .buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, enabled)
                .build()
            exo.trackSelectionParameters = params
        }
        _state.update { it.copy(isAudioOnly = enabled) }
    }

    fun notifyYouTubeError(errorMessage: String) {
        onLog(LogLevel.ERROR, "[YouTube Error] Ô ${slotIndex + 1}: $errorMessage")
        advanceToNextStream("YouTube lỗi ($errorMessage)")
    }

    fun configureLiveAudioCapture(
        enabled: Boolean,
        maxChunkMs: Long,
        onSpeechLevel: (Float) -> Unit,
        onWavChunkReady: (ByteArray, Long) -> Unit,
        vocalBoostEnabled: Boolean = true,
        vadScorer: ((ShortArray) -> Float)? = null,
        onStreamPcmFrame: ((ShortArray) -> Unit)? = null
    ) {
        audioTapProcessor?.configureCapture(
            enabled = enabled,
            maxChunkMs = maxChunkMs,
            onSpeechLevel = onSpeechLevel,
            onWavChunkReady = onWavChunkReady,
            vocalBoostEnabled = vocalBoostEnabled,
            vadScorer = vadScorer,
            onStreamPcmFrame = onStreamPcmFrame
        )
    }

    fun updateRecordingStatus(recording: Boolean, seconds: Int) {
        _state.update { it.copy(isRecording = recording, recordingSeconds = seconds) }
    }

    private fun startStatsPolling() {
        statsJob = scope.launch {
            while (isActive) {
                if (isSlotActive && !_state.value.isYouTubeMode) {
                    val exo = _player
                    if (exo != null) {
                        val buf = exo.totalBufferedDuration.coerceAtLeast(0L)
                        val pos = exo.currentPosition.coerceAtLeast(0L)
                        val dur = exo.duration.takeIf { it != C.TIME_UNSET && it > 0L } ?: 0L
                        val atLive = when {
                            _state.value.isVodPlayback -> false
                            exo.isCurrentMediaItemLive && dur > 0L -> (dur - pos) <= 15_000L
                            else -> dur == 0L || (dur - pos) <= 5_000L
                        }
                        _state.update {
                            it.copy(
                                bufferMs = buf,
                                positionMs = pos,
                                durationMs = dur,
                                isAtLiveEdge = atLive
                            )
                        }
                    }
                }
                val delayMs = if (_state.value.isVodPlayback) 250L else 1000L
                delay(delayMs)
            }
        }
    }

    fun release() {
        audioTapProcessor?.configureCapture(false, 3_800L, {}, { _, _ -> })
        audioTapProcessor?.resetCaptureBuffer()
        duckJob?.cancel()
        dubDuckMultiplier = 1f
        cancelWatchdog()
        raceJob?.cancel()
        statsJob?.cancel()
        ytResolveJob?.cancel()
        vodRecoveryJob?.cancel()
        vodHttpRecoveryAttemptedUrl = null
        vodContainerSkipUrl = ""
        vodContainerSkipCount = 0
        vodContainerLastHealthyMs = 0L
        vodIoRetryUrl = ""
        vodIoRetryCount = 0
        vodWatchdogReconnectCount = 0
        vodLastHealthyMs = 0L
        glEffectsBypassedForChannelId = null
        swDecodeFallbackForChannelId = null
        pendingAutoDowngradeMode = null
        scope.cancel()
        _player?.let { exo ->
            exo.removeListener(playerListener)
            exo.removeAnalyticsListener(analyticsListener)
            exo.release()
        }
        _player = null
    }
}
