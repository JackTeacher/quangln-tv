package com.quangln.tv.core.vod

import android.content.Context
import com.quangln.tv.core.player.SlotPlaybackState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class VodSubtitleController(
    context: Context,
    private val translator: VodVietnameseTranslator = VodVietnameseTranslator(),
    private val repository: VodSubtitleRepository = VodSubtitleRepository(),
    private val onDuckingChanged: (ducked: Boolean, duckFactor: Float) -> Unit
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow(VodSubtitleUiState())
    val state: StateFlow<VodSubtitleUiState> = _state.asStateFlow()

    private val dubbingEngine = VodDubbingEngine(
        context = context,
        onDuckingChanged = onDuckingChanged,
        onSpeakingStateChanged = { speaking, speaker ->
            _state.update { it.copy(isSpeakingDub = speaking, activeSpeakerLabel = speaker) }
        }
    )

    private var searchJob: Job? = null
    private var loadJob: Job? = null
    private var windowTranslateJob: Job? = null
    private var liveTranslateJob: Job? = null

    private var lastChannelId: String = ""
    private var lastStreamUrl: String = ""
    private var lastEmbeddedRaw: String = ""
    private var lastPrefetchedCueIdx: Int = -1

    fun onPlaybackTick(slotState: SlotPlaybackState?, config: VodDubbingConfig) {
        if (slotState == null || !slotState.isVodPlayback) {
            if (lastChannelId.isNotEmpty() || _state.value.cues.isNotEmpty() || _state.value.activeCueText.isNotEmpty()) {
                resetForNewVideo("", "")
            }
            return
        }

        val chId = slotState.channel?.id.orEmpty()
        val streamUrl = slotState.activeStream?.url.orEmpty()
        if (chId != lastChannelId || streamUrl != lastStreamUrl) {
            resetForNewVideo(chId, streamUrl)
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
            return
        }

        // Embedded HLS/MP4 soft text track fallback when no external SRT/VTT is loaded
        val liveRaw = slotState.liveSubtitleText.trim()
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

    fun release() {
        searchJob?.cancel()
        loadJob?.cancel()
        windowTranslateJob?.cancel()
        liveTranslateJob?.cancel()
        dubbingEngine.release()
        scope.cancel()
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

    private fun resetForNewVideo(channelId: String, streamUrl: String) {
        lastChannelId = channelId
        lastStreamUrl = streamUrl
        lastEmbeddedRaw = ""
        lastPrefetchedCueIdx = -1
        loadJob?.cancel()
        windowTranslateJob?.cancel()
        liveTranslateJob?.cancel()
        dubbingEngine.stopAndFlush()
        _state.update {
            VodSubtitleUiState(hasEmbeddedTextTracks = it.hasEmbeddedTextTracks)
        }
    }
}
