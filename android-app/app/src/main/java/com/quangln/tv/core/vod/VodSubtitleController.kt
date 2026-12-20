package com.quangln.tv.core.vod

import android.content.Context
import com.quangln.tv.core.player.LiveAudioAsrClient
import com.quangln.tv.core.player.LiveTvVietsubConfig
import com.quangln.tv.core.player.SlotPlaybackState
import com.quangln.tv.core.player.TvPlayerController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class VodSubtitleController(
    context: Context,
    private val translator: VodVietnameseTranslator = VodVietnameseTranslator(),
    private val repository: VodSubtitleRepository = VodSubtitleRepository(),
    private val asrClient: LiveAudioAsrClient = LiveAudioAsrClient(),
    private val onDuckingChanged: (ducked: Boolean, duckFactor: Float) -> Unit
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val cacheStore = VodSubtitleCacheStore(context)
    private val hlsExtractor = HlsLookAheadAudioExtractor(context)

    private val _state = MutableStateFlow(VodSubtitleUiState())
    val state: StateFlow<VodSubtitleUiState> = _state.asStateFlow()

    private val dubbingEngine = VodDubbingEngine(
        context = context,
        onDuckingChanged = onDuckingChanged,
        onSpeakingStateChanged = { speaking, speaker ->
            _state.update { it.copy(isSpeakingDub = speaking, activeSpeakerLabel = speaker) }
        }
    )

    private val realtimeQueue = Channel<Triple<ByteArray, Long, Long>>(
        capacity = 2,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )

    private var searchJob: Job? = null
    private var loadJob: Job? = null
    private var windowTranslateJob: Job? = null
    private var liveTranslateJob: Job? = null
    private var cacheLoadJob: Job? = null
    private var hlsPlaylistJob: Job? = null
    private var hlsLookAheadJob: Job? = null
    private var realtimeConsumerJob: Job? = null

    private var lastChannelId: String = ""
    private var lastStreamUrl: String = ""
    private var lastEmbeddedRaw: String = ""
    private var lastPrefetchedCueIdx: Int = -1
    private var latestPositionMs: Long = 0L
    private var latestDubbingConfig: VodDubbingConfig = VodDubbingConfig()
    private var latestLiveAsrConfig: LiveTvVietsubConfig = LiveTvVietsubConfig()

    private var hlsPlaylistChecked: Boolean = false
    private var hlsLookAheadSupported: Boolean = true
    private var hlsExtractFailures: Int = 0
    private var hlsSegments: List<HlsSegmentInfo> = emptyList()
    private val transcribedWindowStarts = HashSet<Long>()
    private var lastAiContextLine: String = ""
    private var lastCacheSavedSize: Int = 0

    init {
        startRealtimeAudioAiConsumer()
    }

    fun onPlaybackTick(
        slotState: SlotPlaybackState?,
        config: VodDubbingConfig,
        liveAsrConfig: LiveTvVietsubConfig = LiveTvVietsubConfig(),
        slot0Controller: TvPlayerController? = null
    ) {
        latestDubbingConfig = config
        latestLiveAsrConfig = liveAsrConfig

        if (slotState == null || !slotState.isVodPlayback) {
            if (lastChannelId.isNotEmpty() || _state.value.cues.isNotEmpty() || _state.value.activeCueText.isNotEmpty()) {
                resetForNewVideo("", "", slot0Controller)
            }
            return
        }

        latestPositionMs = slotState.positionMs.coerceAtLeast(0L)
        val chId = slotState.channel?.id.orEmpty()
        val streamUrl = slotState.activeStream?.url.orEmpty()
        if (chId != lastChannelId || streamUrl != lastStreamUrl) {
            resetForNewVideo(chId, streamUrl, slot0Controller)
        }

        if (_state.value.hasEmbeddedTextTracks != slotState.hasEmbeddedSubtitles) {
            _state.update { it.copy(hasEmbeddedTextTracks = slotState.hasEmbeddedSubtitles) }
        }

        if (!config.dubbingEnabled || slotState.isPaused) {
            if (_state.value.isSpeakingDub) {
                dubbingEngine.stopAndFlush()
            } else if (slotState.isPaused || !config.dubbingEnabled) {
                onDuckingChanged(false, 1.0f)
            }
        }

        // Layer 1A: Manual / Online / Stremio / Cached / Generated timed cues drive display & dubbing.
        val cues = _state.value.cues
        if (cues.isNotEmpty()) {
            val effectivePosMs = (slotState.positionMs + config.subtitleOffsetMs).coerceAtLeast(0L)
            val activeIdx = findCueIndexAt(cues, effectivePosMs)
            val activeCue = if (activeIdx >= 0) cues[activeIdx] else null

            if (activeIdx >= 0 && activeCue != null && config.autoTranslateForeignSub) {
                val lookAheadIdx = (activeIdx + 16).coerceAtMost(cues.lastIndex)
                if (activeCue.translatedText == null || cues[lookAheadIdx].translatedText == null) {
                    ensureWindowTranslated(activeIdx, config)
                }
            }

            val displayText = if (config.subtitlesEnabled) {
                activeCue?.displayText.orEmpty()
            } else {
                ""
            }
            if (_state.value.activeCueText != displayText || _state.value.activeCueIndex != activeIdx) {
                _state.update { it.copy(activeCueText = displayText, activeCueIndex = activeIdx) }
            }

            if (config.dubbingEnabled && !slotState.isPaused && activeCue != null) {
                val line = activeCue.displayText
                val stillForeign = translator.detectForeignScriptLang(line) != null
                if (line.isNotBlank() && (!config.autoTranslateForeignSub || !stillForeign || activeCue.translatedText != null)) {
                    dubbingEngine.speakCue(
                        cueKey = "cue_${activeCue.index}_${line.hashCode()}",
                        rawText = line,
                        durationMs = (activeCue.endMs - activeCue.startMs).coerceAtLeast(900L),
                        cueStartMs = activeCue.startMs,
                        config = config
                    )
                    if (activeIdx + 1 < cues.size && lastPrefetchedCueIdx != activeIdx + 1) {
                        lastPrefetchedCueIdx = activeIdx + 1
                        val nextCue = cues[activeIdx + 1]
                        if (nextCue.translatedText != null || !config.autoTranslateForeignSub) {
                            dubbingEngine.prefetchCue(nextCue.displayText, config)
                        }
                    }
                }
            }

            val src = _state.value.sourceType
            val isManualTrack = src == VodSubtitleSourceType.ONLINE_SEARCH || src == VodSubtitleSourceType.CUSTOM_URL_OR_LOCAL
            if (isManualTrack) {
                stopVodAudioCapture(slot0Controller)
                return
            }
            // Allow Layer 2 Look-Ahead to continue prefetching upcoming windows even while cues already exist!
            tickVodAudioAi(slotState, config, liveAsrConfig, slot0Controller, isLookAheadContinue = true)
            return
        }

        // Layer 1B: Embedded HLS/MP4 soft text track fallback when no external SRT/VTT is loaded.
        val liveRaw = slotState.liveSubtitleText.trim()
        if (liveRaw.isNotEmpty() || (slotState.hasEmbeddedSubtitles && _state.value.sourceType == VodSubtitleSourceType.EMBEDDED_PLAYER)) {
            stopVodAudioCapture(slot0Controller)
            if (liveRaw != lastEmbeddedRaw) {
                lastEmbeddedRaw = liveRaw
                if (liveRaw.isBlank()) {
                    _state.update { it.copy(activeCueText = "", activeCueIndex = -1) }
                } else if (!config.autoTranslateForeignSub || !translator.needsTranslation(liveRaw, translateLatin = true)) {
                    updateEmbeddedDisplayAndSpeak(liveRaw, slotState, config)
                } else {
                    _state.update {
                        it.copy(
                            sourceType = VodSubtitleSourceType.EMBEDDED_PLAYER,
                            activeCueText = if (config.subtitlesEnabled) liveRaw else ""
                        )
                    }
                    liveTranslateJob?.cancel()
                    liveTranslateJob = scope.launch {
                        val map = translator.translateLinesToVietnamese(listOf(liveRaw), forceLatin = true)
                        val vi = map[liveRaw.replace("\r", " ").replace("\n", " ").trim()] ?: liveRaw
                        if (lastEmbeddedRaw == liveRaw) {
                            updateEmbeddedDisplayAndSpeak(vi, slotState, config)
                        }
                    }
                }
            }
            return
        }

        // Layers 2 & 3: Hybrid Audio AI (HLS Look-Ahead -> Real-Time Audio-Tap Fallback)
        tickVodAudioAi(slotState, config, liveAsrConfig, slot0Controller, isLookAheadContinue = false)
    }

    private fun updateEmbeddedDisplayAndSpeak(
        displayLine: String,
        slotState: SlotPlaybackState,
        config: VodDubbingConfig
    ) {
        _state.update {
            it.copy(
                sourceType = VodSubtitleSourceType.EMBEDDED_PLAYER,
                selectedTrackLabel = if (it.selectedTrackLabel.isBlank()) "Phụ đề có sẵn trong luồng" else it.selectedTrackLabel,
                activeCueText = if (config.subtitlesEnabled) displayLine else ""
            )
        }
        if (config.dubbingEnabled && !slotState.isPaused && displayLine.isNotBlank()) {
            dubbingEngine.speakCue(
                cueKey = "emb_${displayLine.hashCode()}",
                rawText = displayLine,
                durationMs = 3_200L,
                cueStartMs = slotState.positionMs,
                config = config
            )
        }
    }

    fun searchOnlineSubtitles(title: String, year: String, episodeLabel: String) {
        searchJob?.cancel()
        _state.update { it.copy(loading = true, statusText = "Đang tìm phụ đề khớp phim...") }
        searchJob = scope.launch {
            repository.searchOpenSubtitles(title, year, episodeLabel)
                .onSuccess { list ->
                    _state.update {
                        it.copy(
                            loading = false,
                            availableOnlineTracks = list,
                            statusText = if (list.isEmpty()) {
                                "Không thấy phụ đề online cho \"$title\" — hãy chọn tệp .srt/.vtt từ máy"
                            } else {
                                "Tìm thấy ${list.size} bản phụ đề"
                            }
                        )
                    }
                }
                .onFailure { err ->
                    _state.update {
                        it.copy(loading = false, statusText = "Lỗi tìm phụ đề: ${err.message}")
                    }
                }
        }
    }

    fun attachStremioSubtitles(tracks: List<VodSubtitleTrackOption>, config: VodDubbingConfig?) {
        if (tracks.isEmpty()) return
        val merged = (tracks + _state.value.availableOnlineTracks).distinctBy { it.downloadUrl }
        _state.update { st ->
            st.copy(
                availableOnlineTracks = merged,
                statusText = if (st.statusText.isBlank()) "Đã tìm thấy ${tracks.size} phụ đề từ Stremio" else st.statusText
            )
        }
        if (config != null && config.subtitlesEnabled && _state.value.cues.isEmpty() && !_state.value.loading) {
            val preferred = tracks.firstOrNull { it.isVietnamese }
                ?: if (config.autoTranslateForeignSub) {
                    tracks.firstOrNull { it.languageCode.startsWith("en") } ?: tracks.firstOrNull()
                } else {
                    null
                }
            if (preferred != null) {
                selectOnlineTrack(preferred, config)
            }
        }
    }

    fun selectOnlineTrack(track: VodSubtitleTrackOption, config: VodDubbingConfig) {
        loadJob?.cancel()
        _state.update { it.copy(loading = true, statusText = "Đang tải ${track.fileName}...") }
        loadJob = scope.launch {
            repository.downloadSubtitle(track.downloadUrl)
                .onSuccess { parsedCues ->
                    applyLoadedCues(
                        cues = parsedCues,
                        sourceType = VodSubtitleSourceType.ONLINE_SEARCH,
                        label = "${track.languageLabel}: ${track.fileName}",
                        isAlreadyVietnamese = track.isVietnamese,
                        config = config
                    )
                }
                .onFailure { err ->
                    _state.update { it.copy(loading = false, statusText = err.message ?: "Không tải được phụ đề") }
                }
        }
    }

    fun loadFromUrl(url: String, config: VodDubbingConfig) {
        loadJob?.cancel()
        _state.update { it.copy(loading = true, statusText = "Đang tải phụ đề từ URL...") }
        loadJob = scope.launch {
            repository.downloadSubtitle(url)
                .onSuccess { parsedCues ->
                    val shortName = url.substringAfterLast('/').substringBefore('?').ifBlank { "URL .srt/.vtt" }
                    applyLoadedCues(
                        cues = parsedCues,
                        sourceType = VodSubtitleSourceType.CUSTOM_URL_OR_LOCAL,
                        label = shortName,
                        isAlreadyVietnamese = false,
                        config = config
                    )
                }
                .onFailure { err ->
                    _state.update { it.copy(loading = false, statusText = err.message ?: "Không tải được phụ đề") }
                }
        }
    }

    fun loadFromRawText(rawText: String, fileLabel: String, config: VodDubbingConfig) {
        val parsed = repository.parseSrtOrVtt(rawText)
        if (parsed.isEmpty()) {
            _state.update { it.copy(statusText = "Không đọc được nội dung SRT/VTT hợp lệ") }
            return
        }
        applyLoadedCues(
            cues = parsed,
            sourceType = VodSubtitleSourceType.CUSTOM_URL_OR_LOCAL,
            label = fileLabel.ifBlank { "Tệp phụ đề máy" },
            isAlreadyVietnamese = false,
            config = config
        )
    }

    fun clearLoadedSubtitles() {
        loadJob?.cancel()
        windowTranslateJob?.cancel()
        dubbingEngine.stopAndFlush()
        lastPrefetchedCueIdx = -1
        _state.update {
            it.copy(
                loading = false,
                translating = false,
                sourceType = VodSubtitleSourceType.NONE,
                selectedTrackLabel = "",
                cues = emptyList(),
                activeCueText = "",
                activeCueIndex = -1,
                statusText = "Đã xóa phụ đề đang nạp"
            )
        }
    }

    fun previewVoice(config: VodDubbingConfig) {
        dubbingEngine.speakPreviewSample(config)
    }

    fun stopDubbingNow() {
        dubbingEngine.stopAndFlush()
    }

    fun clearAudioAiCacheForCurrentVideo() {
        val url = lastStreamUrl
        transcribedWindowStarts.clear()
        lastCacheSavedSize = 0
        hlsLookAheadJob?.cancel()
        scope.launch {
            cacheStore.clearCachedCues(url)
            val src = _state.value.sourceType
            if (src == VodSubtitleSourceType.AUDIO_AI_CACHE ||
                src == VodSubtitleSourceType.AUDIO_AI_LOOKAHEAD ||
                src == VodSubtitleSourceType.AUDIO_AI_REALTIME
            ) {
                clearLoadedSubtitles()
            } else {
                _state.update { it.copy(statusText = "Đã xóa cache phụ đề AI", audioAiBufferedUntilMs = 0L) }
            }
        }
    }

    fun release() {
        searchJob?.cancel()
        loadJob?.cancel()
        windowTranslateJob?.cancel()
        liveTranslateJob?.cancel()
        cacheLoadJob?.cancel()
        hlsPlaylistJob?.cancel()
        hlsLookAheadJob?.cancel()
        realtimeConsumerJob?.cancel()
        dubbingEngine.release()
        scope.cancel()
    }

    private fun stopVodAudioCapture(slot0Controller: TvPlayerController?) {
        slot0Controller?.configureLiveAudioCapture(false, 3_600L, {}, { _, _ -> })
        if (_state.value.audioAiSpeechLevel != 0f) {
            _state.update { it.copy(audioAiSpeechLevel = 0f) }
        }
    }

    private fun tickVodAudioAi(
        slotState: SlotPlaybackState,
        config: VodDubbingConfig,
        liveAsrConfig: LiveTvVietsubConfig,
        slot0Controller: TvPlayerController?,
        isLookAheadContinue: Boolean
    ) {
        if (!config.subtitlesEnabled || !config.vodAudioAiEnabled) {
            stopVodAudioCapture(slot0Controller)
            if (_state.value.audioAiActive) {
                _state.update { it.copy(audioAiActive = false, audioAiTierLabel = "", audioAiSpeechLevel = 0f) }
            }
            return
        }

        if (!liveAsrConfig.hasActiveTier2Credentials) {
            stopVodAudioCapture(slot0Controller)
            val needHint = "Cần nhập Gemini / Groq Key hoặc LAN Whisper"
            if (_state.value.audioAiTierLabel != needHint || _state.value.audioAiActive) {
                _state.update { it.copy(audioAiActive = false, audioAiTierLabel = needHint, audioAiSpeechLevel = 0f) }
            }
            return
        }

        if (slotState.isPaused || !slotState.isReady) {
            stopVodAudioCapture(slot0Controller)
            return
        }

        val streamUrl = slotState.activeStream?.url.orEmpty()
        val headers = slotState.activeStream?.headers.orEmpty()
        if (config.vodAudioAiLookAheadEnabled && hlsLookAheadSupported && streamUrl.isNotBlank()) {
            if (!hlsPlaylistChecked) {
                hlsPlaylistChecked = true
                hlsPlaylistJob?.cancel()
                hlsPlaylistJob = scope.launch {
                    val loaded = hlsExtractor.loadPlaylist(streamUrl, headers)
                    if (lastStreamUrl != streamUrl) return@launch
                    if (loaded.isNullOrEmpty()) {
                        hlsLookAheadSupported = false
                    } else {
                        hlsSegments = loaded
                    }
                }
                return
            }

            if (hlsSegments.isNotEmpty()) {
                stopVodAudioCapture(slot0Controller)
                val posMs = slotState.positionMs.coerceAtLeast(0L)
                val bucketStart = (posMs / LOOKAHEAD_WINDOW_MS) * LOOKAHEAD_WINDOW_MS
                val nextBucket = bucketStart + LOOKAHEAD_WINDOW_MS
                val targetStart = when {
                    bucketStart !in transcribedWindowStarts && bucketStart < hlsSegments.last().startMs + hlsSegments.last().durationMs -> bucketStart
                    nextBucket !in transcribedWindowStarts && nextBucket - posMs <= LOOKAHEAD_PREFETCH_LEAD_MS &&
                        nextBucket < hlsSegments.last().startMs + hlsSegments.last().durationMs -> nextBucket
                    else -> -1L
                }
                if (targetStart >= 0L && hlsLookAheadJob?.isActive != true) {
                    runHlsLookAheadWindow(streamUrl, targetStart, headers, liveAsrConfig)
                }
                val badge = "Lớp 2 • Quét trước HLS (0ms)"
                if (!_state.value.audioAiActive || _state.value.audioAiTierLabel != badge) {
                    _state.update { it.copy(audioAiActive = true, audioAiTierLabel = badge, audioAiError = null) }
                }
                return
            }
            if (hlsPlaylistJob?.isActive == true) return
        }

        // If we are only continuing Look-Ahead on cached/loaded cues, don't start real-time capture over existing cues.
        if (isLookAheadContinue && _state.value.sourceType == VodSubtitleSourceType.AUDIO_AI_CACHE) {
            stopVodAudioCapture(slot0Controller)
            return
        }

        // Layer 3: Real-time ExoPlayer Audio-Tap Fallback (MP4, encrypted HLS, Stremio proxy, etc.)
        val rtBadge = "Lớp 3 • Nghe trực tiếp ExoPlayer"
        if (!_state.value.audioAiActive || _state.value.audioAiTierLabel != rtBadge) {
            _state.update { it.copy(audioAiActive = true, audioAiTierLabel = rtBadge, audioAiError = null) }
        }
        slot0Controller?.configureLiveAudioCapture(
            enabled = true,
            maxChunkMs = 3_600L,
            onSpeechLevel = { lvl ->
                _state.update { it.copy(audioAiSpeechLevel = lvl) }
            },
            onWavChunkReady = { wavBytes, durMs ->
                realtimeQueue.trySend(Triple(wavBytes, durMs, latestPositionMs))
            }
        )
    }

    private fun runHlsLookAheadWindow(
        streamUrl: String,
        windowStartMs: Long,
        headers: Map<String, String>,
        liveAsrConfig: LiveTvVietsubConfig
    ) {
        transcribedWindowStarts.add(windowStartMs)
        hlsLookAheadJob = scope.launch {
            val extracted = hlsExtractor.extractWindowWav16kMono(
                segments = hlsSegments,
                windowStartMs = windowStartMs,
                windowTargetMs = LOOKAHEAD_WINDOW_MS,
                headers = headers
            )
            if (lastStreamUrl != streamUrl) return@launch
            if (extracted == null) {
                hlsExtractFailures++
                transcribedWindowStarts.remove(windowStartMs)
                if (hlsExtractFailures >= 2) {
                    hlsLookAheadSupported = false
                    _state.update { it.copy(audioAiError = "HLS không giải mã trước được → tự chuyển Lớp 3") }
                }
                return@launch
            }
            hlsExtractFailures = 0
            val (wavBytes, actualDurMs) = extracted
            val asrRes = asrClient.transcribeTimedWindow(
                wavBytes = wavBytes,
                windowStartMs = windowStartMs,
                windowDurationMs = actualDurMs,
                config = liveAsrConfig,
                previousContext = lastAiContextLine
            )
            if (lastStreamUrl != streamUrl) return@launch

            asrRes.onSuccess { segs ->
                if (segs.isNotEmpty()) {
                    val needTranslate = segs.filter { it.vietnameseText.isNullOrBlank() }.map { it.originalText }
                    val viMap = if (needTranslate.isNotEmpty()) {
                        translator.translateLinesToVietnamese(needTranslate, forceLatin = true)
                    } else {
                        emptyMap()
                    }
                    val newCues = segs.mapNotNull { seg ->
                        val vi = seg.vietnameseText?.takeIf { it.isNotBlank() }
                            ?: viMap[seg.originalText.replace("\r", " ").replace("\n", " ").trim()]
                            ?: seg.originalText
                        val cleanVi = vi.trim()
                        if (cleanVi.isEmpty()) null
                        else VodSubtitleCue(
                            index = 0,
                            startMs = seg.startMs,
                            endMs = seg.endMs,
                            rawText = seg.originalText,
                            translatedText = cleanVi
                        )
                    }
                    if (newCues.isNotEmpty()) {
                        lastAiContextLine = newCues.last().displayText
                        val merged = mergeAndSortCues(_state.value.cues, newCues)
                        val bufferedEnd = (windowStartMs + actualDurMs).coerceAtLeast(_state.value.audioAiBufferedUntilMs)
                        _state.update {
                            it.copy(
                                sourceType = VodSubtitleSourceType.AUDIO_AI_LOOKAHEAD,
                                selectedTrackLabel = "Vietsub AI (Quét trước HLS)",
                                cues = merged,
                                audioAiBufferedUntilMs = bufferedEnd,
                                audioAiError = null,
                                statusText = "Đã tạo ${merged.size} dòng phụ đề AI (đến ${formatShortClock(bufferedEnd)})"
                            )
                        }
                        if (merged.size > lastCacheSavedSize) {
                            lastCacheSavedSize = merged.size
                            cacheStore.saveCachedCues(streamUrl, merged)
                        }
                    }
                } else {
                    val bufferedEnd = (windowStartMs + actualDurMs).coerceAtLeast(_state.value.audioAiBufferedUntilMs)
                    _state.update { it.copy(audioAiBufferedUntilMs = bufferedEnd, audioAiError = null) }
                }
            }.onFailure { err ->
                transcribedWindowStarts.remove(windowStartMs)
                _state.update { it.copy(audioAiError = err.message ?: "Lỗi nhận dạng âm thanh AI") }
            }
        }
    }

    private fun startRealtimeAudioAiConsumer() {
        realtimeConsumerJob?.cancel()
        realtimeConsumerJob = scope.launch {
            for ((wavBytes, chunkMs, posMs) in realtimeQueue) {
                val cfg = latestDubbingConfig
                val liveCfg = latestLiveAsrConfig
                if (!cfg.subtitlesEnabled || !cfg.vodAudioAiEnabled || !liveCfg.hasActiveTier2Credentials) {
                    continue
                }
                val streamUrlSnapshot = lastStreamUrl
                val res = asrClient.processChunk(wavBytes, liveCfg, lastAiContextLine)
                if (streamUrlSnapshot != lastStreamUrl) continue
                res.onSuccess { asr ->
                    val rawVi = asr.vietnameseText?.takeIf { it.isNotBlank() }
                    val finalVi = when {
                        rawVi != null -> rawVi
                        asr.originalText.isBlank() -> ""
                        else -> {
                            val map = translator.translateLinesToVietnamese(listOf(asr.originalText), forceLatin = true)
                            map[asr.originalText.replace("\r", " ").replace("\n", " ").trim()] ?: asr.originalText
                        }
                    }.trim()
                    if (finalVi.isNotBlank()) {
                        lastAiContextLine = finalVi
                        val startMs = (posMs - chunkMs).coerceAtLeast(0L)
                        val endMs = posMs + 3_500L
                        val cue = VodSubtitleCue(
                            index = 0,
                            startMs = startMs,
                            endMs = endMs,
                            rawText = asr.originalText.ifBlank { finalVi },
                            translatedText = finalVi
                        )
                        val merged = mergeAndSortCues(_state.value.cues, listOf(cue))
                        _state.update {
                            it.copy(
                                sourceType = VodSubtitleSourceType.AUDIO_AI_REALTIME,
                                selectedTrackLabel = "Vietsub AI (Âm thanh trực tiếp)",
                                cues = merged,
                                activeCueText = if (cfg.subtitlesEnabled) finalVi else "",
                                audioAiError = null,
                                statusText = "Đang nghe trực tiếp • ${merged.size} câu"
                            )
                        }
                        if (cfg.dubbingEnabled) {
                            dubbingEngine.speakCue(
                                cueKey = "rt_${startMs}_${finalVi.hashCode()}",
                                rawText = finalVi,
                                durationMs = 3_200L,
                                cueStartMs = startMs,
                                config = cfg
                            )
                        }
                        if (merged.size - lastCacheSavedSize >= 4) {
                            lastCacheSavedSize = merged.size
                            cacheStore.saveCachedCues(streamUrlSnapshot, merged)
                        }
                    }
                }.onFailure { err ->
                    _state.update { it.copy(audioAiError = err.message ?: "Lỗi nhận dạng AI") }
                }
            }
        }
    }

    private fun mergeAndSortCues(existing: List<VodSubtitleCue>, incoming: List<VodSubtitleCue>): List<VodSubtitleCue> {
        val combined = (existing + incoming).sortedBy { it.startMs }
        val deduped = mutableListOf<VodSubtitleCue>()
        for (cue in combined) {
            val prev = deduped.lastOrNull()
            if (prev != null && kotlin.math.abs(prev.startMs - cue.startMs) < 400L && prev.displayText == cue.displayText) {
                continue
            }
            deduped.add(cue.copy(index = deduped.size))
        }
        return deduped
    }

    private fun formatShortClock(ms: Long): String {
        val totalSec = (ms / 1000L).coerceAtLeast(0L)
        val mins = totalSec / 60L
        val secs = totalSec % 60L
        return "%02d:%02d".format(mins, secs)
    }

    private fun applyLoadedCues(
        cues: List<VodSubtitleCue>,
        sourceType: VodSubtitleSourceType,
        label: String,
        isAlreadyVietnamese: Boolean,
        config: VodDubbingConfig
    ) {
        dubbingEngine.stopAndFlush()
        lastPrefetchedCueIdx = -1
        val normalizedCues = if (isAlreadyVietnamese) {
            cues.map { it.copy(translatedText = it.rawText) }
        } else {
            cues
        }
        _state.update {
            it.copy(
                loading = false,
                sourceType = sourceType,
                selectedTrackLabel = label,
                cues = normalizedCues,
                activeCueText = "",
                activeCueIndex = -1,
                statusText = "Đã nạp ${normalizedCues.size} dòng thoại"
            )
        }
        if (!isAlreadyVietnamese && config.autoTranslateForeignSub && normalizedCues.isNotEmpty()) {
            ensureWindowTranslated(0, config)
        }
    }

    private fun ensureWindowTranslated(startIdx: Int, config: VodDubbingConfig) {
        if (!config.autoTranslateForeignSub) return
        if (windowTranslateJob?.isActive == true) return
        val snapshot = _state.value.cues
        if (snapshot.isEmpty()) return

        windowTranslateJob = scope.launch {
            _state.update { it.copy(translating = true) }
            val updated = repository.translateCueWindow(snapshot, startIdx, windowSize = 24, translator = translator)
            val currentIdx = _state.value.activeCueIndex
            val refreshedText = if (config.subtitlesEnabled && currentIdx in updated.indices) {
                updated[currentIdx].displayText
            } else {
                _state.value.activeCueText
            }
            _state.update {
                it.copy(
                    translating = false,
                    cues = updated,
                    activeCueText = refreshedText
                )
            }
        }
    }

    private fun findCueIndexAt(cues: List<VodSubtitleCue>, posMs: Long): Int {
        var lo = 0
        var hi = cues.lastIndex
        var candidate = -1
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            val cue = cues[mid]
            if (cue.startMs <= posMs) {
                candidate = mid
                lo = mid + 1
            } else {
                hi = mid - 1
            }
        }
        if (candidate >= 0) {
            val cue = cues[candidate]
            if (posMs <= cue.endMs) return candidate
        }
        return -1
    }

    private fun resetForNewVideo(channelId: String, streamUrl: String, slot0Controller: TvPlayerController? = null) {
        lastChannelId = channelId
        lastStreamUrl = streamUrl
        lastEmbeddedRaw = ""
        lastPrefetchedCueIdx = -1
        lastAiContextLine = ""
        lastCacheSavedSize = 0
        hlsPlaylistChecked = false
        hlsLookAheadSupported = true
        hlsExtractFailures = 0
        hlsSegments = emptyList()
        transcribedWindowStarts.clear()
        loadJob?.cancel()
        windowTranslateJob?.cancel()
        liveTranslateJob?.cancel()
        cacheLoadJob?.cancel()
        hlsPlaylistJob?.cancel()
        hlsLookAheadJob?.cancel()
        slot0Controller?.configureLiveAudioCapture(false, 3_600L, {}, { _, _ -> })
        dubbingEngine.stopAndFlush()
        _state.update {
            VodSubtitleUiState(hasEmbeddedTextTracks = it.hasEmbeddedTextTracks)
        }
        // Layer 1B: Check local AI .srt cache for instant 0ms replay!
        if (streamUrl.isNotBlank()) {
            cacheLoadJob = scope.launch {
                val cached = cacheStore.loadCachedCues(streamUrl, repository)
                if (lastStreamUrl == streamUrl && cached.isNotEmpty() && _state.value.cues.isEmpty()) {
                    val lastEnd = cached.maxOfOrNull { it.endMs } ?: 0L
                    lastCacheSavedSize = cached.size
                    _state.update {
                        it.copy(
                            sourceType = VodSubtitleSourceType.AUDIO_AI_CACHE,
                            selectedTrackLabel = "Vietsub AI (Bộ nhớ đệm .srt)",
                            cues = cached,
                            audioAiBufferedUntilMs = lastEnd,
                            audioAiTierLabel = "Lớp 1 • Bộ nhớ đệm .srt (${cached.size} câu)",
                            statusText = "Đã nạp lại ${cached.size} câu phụ đề AI từ máy"
                        )
                    }
                }
            }
        }
    }

    companion object {
        private const val LOOKAHEAD_WINDOW_MS = 40_000L
        private const val LOOKAHEAD_PREFETCH_LEAD_MS = 32_000L
    }
}
