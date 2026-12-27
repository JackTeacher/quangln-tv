package com.quangln.tv.core.player

import android.content.Context
import android.os.SystemClock
import com.quangln.tv.core.data.Channel
import com.quangln.tv.core.vietsub.LiveSentenceStitcher
import com.quangln.tv.core.vietsub.RollingSpeakerGenderStabilizer
import com.quangln.tv.core.vietsub.SubtitleCinemaFormatter
import com.quangln.tv.core.vietsub.SubtitleLlmCredentials
import com.quangln.tv.core.vietsub.SubtitleMovieContext
import com.quangln.tv.core.vietsub.ZeroApiVietsubRuntime
import com.quangln.tv.core.vod.VodDubbingConfig
import com.quangln.tv.core.vod.VodDubbingEngine
import com.quangln.tv.core.vod.VodVietnameseTranslator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel as CoroutineChannel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale

class LiveTvVietsubController(
    context: Context,
    private val translator: VodVietnameseTranslator = VodVietnameseTranslator(),
    private val localRuntime: ZeroApiVietsubRuntime? = null,
    private val asrClient: LiveAudioAsrClient = LiveAudioAsrClient(localRuntime),
    private val onDuckingChanged: (ducked: Boolean, duckFactor: Float) -> Unit
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _state = MutableStateFlow(LiveTvVietsubUiState())
    val state: StateFlow<LiveTvVietsubUiState> = _state.asStateFlow()

    private val dubbingEngine = VodDubbingEngine(
        context = context,
        localRuntime = localRuntime,
        onDuckingChanged = onDuckingChanged,
        onSpeakingStateChanged = { speaking, speaker ->
            _state.update { it.copy(isSpeakingDub = speaking, activeSpeakerLabel = speaker) }
        }
    )

    private val translationCache = object : LinkedHashMap<String, String>(128, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?): Boolean = size > 128
    }

    private data class PendingLiveTranslation(
        val originalText: String,
        val preTranslatedVi: String,
        val detectedLang: String,
        val emotionTag: String,
        val inferredMale: Boolean?,
        val medianF0Hz: Float = 0f,
        val durationMs: Long,
        val configSnapshot: LiveTvVietsubConfig,
        val dubbingSnapshot: VodDubbingConfig,
        val channelId: String
    )

    private val wavQueue = CoroutineChannel<Pair<ByteArray, Long>>(
        capacity = 2,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    private val translateQueue = CoroutineChannel<PendingLiveTranslation>(
        capacity = 3,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    private val streamPcmQueue = CoroutineChannel<ShortArray>(
        capacity = 4,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    private val sentenceStitcher = LiveSentenceStitcher()
    private val liveSpeakerStabilizer = RollingSpeakerGenderStabilizer()

    private var lastChannelId: String = ""
    private var activeChannelContext: SubtitleMovieContext = SubtitleMovieContext()
    private val recentContextLines = ArrayDeque<String>(4)
    private var channelStartElapsedMs: Long = 0L
    private var lastEmbeddedCueAtMs: Long = 0L
    private var lastRawEmbeddedCue: String = ""
    private var lastTranslatedBaseLine: String = ""
    private var lastSpokenKey: String = ""
    private var captionUpdatedAtMs: Long = 0L
    private var partialUpdatedAtMs: Long = 0L
    private var lastPartialTranslateAtMs: Long = 0L
    private var lastPartialRaw: String = ""
    @Volatile
    private var captionGeneration: Long = 0L
    @Volatile
    private var lastCommittedAtMs: Long = 0L

    private var tier1Job: Job? = null
    private var tier2WorkerJob: Job? = null
    private var tier2TranslateJob: Job? = null
    private var streamWorkerJob: Job? = null
    private var latestConfig: LiveTvVietsubConfig = LiveTvVietsubConfig()
    private var latestDubbingConfig: VodDubbingConfig = VodDubbingConfig()

    init {
        startTier2Consumer()
        startTier2Translator()
        startStreamingZipformerConsumer()
    }

    fun isLikelyForeignChannel(channel: Channel?): Boolean {
        if (channel == null) return false
        val grp = channel.group.lowercase(Locale.US)
        if ("quốc tế" in grp || "international" in grp || "nước ngoài" in grp) return true
        val lowerName = channel.name.lowercase(Locale.US)
        return FOREIGN_CHANNEL_KEYWORDS.any { it in lowerName }
    }

    fun onPlaybackTick(
        slotState: SlotPlaybackState?,
        config: LiveTvVietsubConfig,
        dubbingConfig: VodDubbingConfig,
        slot0Controller: TvPlayerController?
    ) {
        latestConfig = config
        latestDubbingConfig = dubbingConfig

        if (slotState?.isVodPlayback == true) {
            // VOD owns the ExoPlayer audio tap during VOD playback.
            deactivateAll(slot0Controller = null)
            return
        }
        if (slotState == null || slotState.isYouTubeMode || slotState.channel == null) {
            deactivateAll(slot0Controller)
            return
        }

        val ch = slotState.channel
        val isForeign = isLikelyForeignChannel(ch)
        val effectiveEnabled = config.enabled || (config.autoEnableForForeignChannels && isForeign)
        if (!effectiveEnabled) {
            deactivateAll(slot0Controller, isForeign = isForeign, hasEmbedded = slotState.hasEmbeddedSubtitles)
            return
        }

        val now = SystemClock.elapsedRealtime()
        if (ch.id != lastChannelId) {
            resetForChannel(ch.id, now, slot0Controller)
        }
        activeChannelContext = SubtitleMovieContext(title = ch.name, category = ch.group)

        if (slotState.isPaused || !config.liveDubbingEnabled) {
            if (_state.value.isSpeakingDub) {
                dubbingEngine.stopAndFlush()
            } else {
                onDuckingChanged(false, 1.0f)
            }
        }

        val mode = config.resolvedMode
        val rawEmbedded = slotState.liveSubtitleText.trim()
        if (rawEmbedded.isNotEmpty() && mode != LiveVietsubMode.AUDIO_AI_ONLY) {
            lastEmbeddedCueAtMs = now
            slot0Controller?.configureLiveAudioCapture(false, 3_800L, {}, { _, _ -> })
            handleTier1EmbeddedCue(rawEmbedded, slotState, config, dubbingConfig, isForeign, now)
            return
        }

        // Auto-expire old caption if silent for > 5.5s
        if (captionUpdatedAtMs > 0L && now - captionUpdatedAtMs > 5_500L && _state.value.vietnameseLine.isNotEmpty()) {
            _state.update { it.copy(vietnameseLine = "", originalLine = "") }
        }
        // Auto-expire stale streaming partial caption if speech pauses without endpoint commit
        if (partialUpdatedAtMs > 0L && now - partialUpdatedAtMs > 4_000L && _state.value.partialVietnameseLine.isNotEmpty()) {
            partialUpdatedAtMs = 0L
            lastPartialRaw = ""
            _state.update { it.copy(partialVietnameseLine = "", partialOriginalLine = "") }
        }

        val timeSinceChannelStart = now - channelStartElapsedMs
        val timeSinceLastCue = if (lastEmbeddedCueAtMs == 0L) Long.MAX_VALUE else now - lastEmbeddedCueAtMs
        val shouldUseTier2 = mode == LiveVietsubMode.AUDIO_AI_ONLY || (
            mode == LiveVietsubMode.HYBRID_AUTO && (
                (!slotState.hasEmbeddedSubtitles && timeSinceChannelStart > 500L) ||
                    (timeSinceLastCue > 6_000L && timeSinceChannelStart > 6_000L)
                )
            )

        if (!shouldUseTier2) {
            slot0Controller?.configureLiveAudioCapture(false, 3_800L, {}, { _, _ -> })
            _state.update {
                it.copy(
                    enabled = true,
                    activeTier = LiveVietsubActiveTier.TIER1_EMBEDDED_CC,
                    statusBadge = "Tầng 1 • Đợi phụ đề gốc...",
                    hasEmbeddedTextTrack = slotState.hasEmbeddedSubtitles,
                    activeChannelIsForeign = isForeign,
                    speechLevel = 0f,
                    lastError = null
                )
            }
            return
        }

        val onDeviceMissingModel = config.resolvedEngine == LiveAsrEngine.ON_DEVICE_AI &&
            localRuntime?.asrRouter?.hasAnyOfflineAsrAvailable != true
        if (!config.hasActiveTier2Credentials || onDeviceMissingModel) {
            slot0Controller?.configureLiveAudioCapture(false, 2_400L, {}, { _, _ -> })
            val needHint = when (config.resolvedEngine) {
                LiveAsrEngine.ON_DEVICE_AI -> "Tầng 2 • Chưa tải gói AI Offline nào"
                LiveAsrEngine.GEMINI_AUDIO -> "Tầng 2 • Cần nhập Gemini API Key"
                LiveAsrEngine.GROQ_WHISPER -> "Tầng 2 • Cần nhập Groq API Key"
                LiveAsrEngine.CUSTOM_LAN_WHISPER -> "Tầng 2 • Cần nhập URL Server LAN"
            }
            _state.update {
                it.copy(
                    enabled = true,
                    activeTier = LiveVietsubActiveTier.WAITING_CONFIG,
                    statusBadge = needHint,
                    hasEmbeddedTextTrack = slotState.hasEmbeddedSubtitles,
                    activeChannelIsForeign = isForeign,
                    speechLevel = 0f
                )
            }
            return
        }

        val streamPack = if (config.resolvedEngine == LiveAsrEngine.ON_DEVICE_AI) {
            localRuntime?.asrRouter?.selectStreamingZipformerPack(config.sourceLangCode, config.preferredOnDeviceAsrId)
        } else null
        val activeEngineLabel = when {
            config.resolvedEngine == LiveAsrEngine.ON_DEVICE_AI && streamPack != null ->
                "${streamPack.shortLabel} (~1s)"
            config.resolvedEngine == LiveAsrEngine.ON_DEVICE_AI -> {
                val baseTag = localRuntime?.asrRouter?.activeEngineBadge(config.sourceLangCode, config.preferredOnDeviceAsrId, false) ?: "AI Offline"
                if (config.llmEmotionTranslateEnabled && (config.hasLlmTranslatorKey || config.resolvedLanTranslateUrl.isNotBlank())) {
                    "$baseTag + Dịch cảm xúc"
                } else baseTag
            }
            else -> config.resolvedEngine.label
        }

        if (slotState.isPaused || !slotState.isReady) {
            slot0Controller?.configureLiveAudioCapture(false, 2_400L, {}, { _, _ -> })
            _state.update {
                it.copy(
                    enabled = true,
                    activeTier = LiveVietsubActiveTier.TIER2_AUDIO_AI,
                    statusBadge = "Tầng 2 • $activeEngineLabel",
                    hasEmbeddedTextTrack = slotState.hasEmbeddedSubtitles,
                    activeChannelIsForeign = isForeign,
                    speechLevel = 0f
                )
            }
            return
        }

        val maxChunkMs = (config.chunkMaxSeconds * 1_000f).toLong().coerceIn(1_200L, 4_500L)
        val sileroScorer: ((ShortArray) -> Float)? = if (streamPack == null && localRuntime?.sileroVad?.isModelAvailable == true) {
            { frame512 -> localRuntime.sileroVad.scoreFrame512(frame512) }
        } else {
            null
        }
        val streamCallback: ((ShortArray) -> Unit)? = if (streamPack != null) {
            { pcm5120 -> streamPcmQueue.trySend(pcm5120) }
        } else {
            null
        }
        slot0Controller?.configureLiveAudioCapture(
            enabled = true,
            maxChunkMs = maxChunkMs,
            onSpeechLevel = { lvl ->
                _state.update { it.copy(speechLevel = lvl) }
            },
            onWavChunkReady = { wav, durMs ->
                if (streamPack == null) wavQueue.trySend(wav to durMs)
            },
            vocalBoostEnabled = config.vocalBoostEnabled,
            vadScorer = sileroScorer,
            onStreamPcmFrame = streamCallback
        )
        _state.update {
            it.copy(
                enabled = true,
                activeTier = LiveVietsubActiveTier.TIER2_AUDIO_AI,
                statusBadge = "Tầng 2 • $activeEngineLabel",
                hasEmbeddedTextTrack = slotState.hasEmbeddedSubtitles,
                activeChannelIsForeign = isForeign
            )
        }
    }

    private fun handleTier1EmbeddedCue(
        rawCue: String,
        slotState: SlotPlaybackState,
        config: LiveTvVietsubConfig,
        dubbingConfig: VodDubbingConfig,
        isForeign: Boolean,
        nowMs: Long
    ) {
        partialUpdatedAtMs = 0L
        lastPartialRaw = ""
        captionGeneration++
        _state.update {
            it.copy(
                enabled = true,
                activeTier = LiveVietsubActiveTier.TIER1_EMBEDDED_CC,
                statusBadge = "Tầng 1 • Phụ đề gốc → Việt",
                hasEmbeddedTextTrack = slotState.hasEmbeddedSubtitles,
                activeChannelIsForeign = isForeign,
                partialVietnameseLine = "",
                partialOriginalLine = "",
                speechLevel = 0f,
                lastError = null
            )
        }
        val clean = rawCue.replace("\r", " ").replace("\n", " ").trim()
        if (clean == lastRawEmbeddedCue || clean.isBlank()) return
        val prev = lastRawEmbeddedCue
        lastRawEmbeddedCue = clean

        // If the live TV roll-up caption merely extends the same sentence, debounce slightly unless punctuated
        val isIncrementalRollup = prev.isNotBlank() &&
            clean.length > prev.length &&
            clean.startsWith(prev, ignoreCase = true) &&
            clean.last() !in charArrayOf('.', '?', '!', '。', '？', '！')

        val cached = translationCache[clean]
        if (cached != null) {
            publishLines(viLine = cached, origLine = clean, config = config, dubbingConfig = dubbingConfig, isPaused = slotState.isPaused)
            return
        }

        if (!translator.needsTranslation(clean, translateLatin = true)) {
            publishLines(viLine = clean, origLine = clean, config = config, dubbingConfig = dubbingConfig, isPaused = slotState.isPaused)
            return
        }

        tier1Job?.cancel()
        tier1Job = scope.launch {
            if (isIncrementalRollup) {
                delay(280L)
            }
            val vi = if (localRuntime != null) {
                val map = localRuntime.contextTranslator.translateBatchWithContext(
                    lines = listOf(clean),
                    previousContextLines = recentContextLines.toList(),
                    movieContext = activeChannelContext,
                    allowOfflineFallback = config.offlineTranslateFallback,
                    sourceLangHint = config.sourceLangCode,
                    llmCredentials = SubtitleLlmCredentials(
                        groqApiKey = config.groqApiKey,
                        geminiApiKey = config.geminiApiKey,
                        enabled = config.llmEmotionTranslateEnabled,
                        lanTranslateUrl = config.resolvedLanTranslateUrl
                    ),
                    preferOnDeviceNeuralTranslate = config.preferOnDeviceNeuralTranslate
                )
                map[clean]?.takeIf { it.isNotBlank() } ?: clean
            } else {
                val map = translator.translateLinesToVietnamese(listOf(clean), forceLatin = true)
                map[clean]?.takeIf { it.isNotBlank() } ?: clean
            }
            val formattedVi = SubtitleCinemaFormatter.formatCueText(vi)
            translationCache[clean] = formattedVi
            if (lastRawEmbeddedCue == clean) {
                captionUpdatedAtMs = nowMs
                publishLines(viLine = formattedVi, origLine = clean, config = config, dubbingConfig = dubbingConfig, isPaused = slotState.isPaused)
            }
        }
    }

    private fun startTier2Consumer() {
        tier2WorkerJob?.cancel()
        tier2WorkerJob = scope.launch {
            for ((wavBytes, durationMs) in wavQueue) {
                val cfg = latestConfig
                if (!cfg.hasActiveTier2Credentials) continue
                val channelSnapshot = lastChannelId
                _state.update { it.copy(isProcessingAudio = true, lastError = null) }

                // Skip double vocal DSP & redundant YIN pitch when only rendering text captions
                val res = asrClient.processChunk(
                    wavBytes = wavBytes,
                    config = cfg,
                    previousContext = lastTranslatedBaseLine,
                    alreadyVocalEnhanced = cfg.vocalBoostEnabled,
                    needAcousticPitch = cfg.liveDubbingEnabled
                )
                res.onSuccess { asr ->
                    val vi = asr.vietnameseText?.trim().orEmpty()
                    val origRaw = asr.originalText.trim()
                    val orig = if (vi.isBlank() && origRaw.isNotBlank()) {
                        sentenceStitcher.ingest(origRaw, SystemClock.elapsedRealtime())
                    } else origRaw
                    if (vi.isNotBlank() || orig.isNotBlank()) {
                        translateQueue.trySend(
                            PendingLiveTranslation(
                                originalText = orig,
                                preTranslatedVi = vi,
                                detectedLang = asr.detectedLang,
                                emotionTag = asr.emotionTag,
                                inferredMale = asr.inferredMale,
                                medianF0Hz = asr.medianF0Hz,
                                durationMs = durationMs,
                                configSnapshot = cfg,
                                dubbingSnapshot = latestDubbingConfig,
                                channelId = channelSnapshot
                            )
                        )
                    } else {
                        _state.update { it.copy(isProcessingAudio = false, lastError = null) }
                    }
                }.onFailure { err ->
                    _state.update {
                        it.copy(
                            isProcessingAudio = false,
                            lastError = err.message ?: "Lỗi nhận dạng giọng nói"
                        )
                    }
                }
            }
        }
    }

    private fun startTier2Translator() {
        tier2TranslateJob?.cancel()
        tier2TranslateJob = scope.launch {
            for (item in translateQueue) {
                if (item.channelId != lastChannelId) continue
                val cfg = item.configSnapshot
                var vi = item.preTranslatedVi
                val orig = item.originalText
                if (vi.isBlank() && orig.isNotBlank()) {
                    val useLlm = cfg.llmEmotionTranslateEnabled && (cfg.hasLlmTranslatorKey || cfg.resolvedLanTranslateUrl.isNotBlank())
                    val cacheKey = if (useLlm) "LLM|${item.emotionTag}|$orig" else orig
                    vi = translationCache[cacheKey] ?: run {
                        if (translator.needsTranslation(orig, translateLatin = true)) {
                            val tr = if (localRuntime != null) {
                                localRuntime.contextTranslator.translateBatchWithContext(
                                    lines = listOf(orig),
                                    previousContextLines = recentContextLines.toList(),
                                    movieContext = activeChannelContext,
                                    allowOfflineFallback = cfg.offlineTranslateFallback,
                                    sourceLangHint = item.detectedLang.ifBlank { cfg.sourceLangCode },
                                    emotionHints = listOf(item.emotionTag),
                                    speakerGenderHints = listOf(item.inferredMale),
                                    llmCredentials = SubtitleLlmCredentials(
                                        groqApiKey = cfg.groqApiKey,
                                        geminiApiKey = cfg.geminiApiKey,
                                        enabled = cfg.llmEmotionTranslateEnabled,
                                        lanTranslateUrl = cfg.resolvedLanTranslateUrl
                                    ),
                                    preferOnDeviceNeuralTranslate = cfg.preferOnDeviceNeuralTranslate,
                                    fastSingleTier = true
                                )[orig]
                            } else {
                                translator.translateLinesToVietnamese(listOf(orig), forceLatin = true)[orig]
                            }
                            if (!tr.isNullOrBlank()) {
                                val pretty = SubtitleCinemaFormatter.formatCueText(tr)
                                translationCache[cacheKey] = pretty
                                pretty
                            } else {
                                orig
                            }
                        } else {
                            orig
                        }
                    }
                }
                if (item.channelId != lastChannelId) continue
                val nowCheck = SystemClock.elapsedRealtime()
                if (cfg.resolvedMode != LiveVietsubMode.AUDIO_AI_ONLY &&
                    lastEmbeddedCueAtMs > 0L &&
                    nowCheck - lastEmbeddedCueAtMs < 6_000L
                ) {
                    _state.update { it.copy(isProcessingAudio = false) }
                    continue
                }
                if (vi.isNotBlank() || orig.isNotBlank()) {
                    val nowElapsed = SystemClock.elapsedRealtime()
                    val stableMale = liveSpeakerStabilizer.stabilize(item.inferredMale, item.medianF0Hz, nowElapsed)
                    captionUpdatedAtMs = nowElapsed
                    publishLines(
                        viLine = vi.ifBlank { orig },
                        origLine = orig,
                        config = cfg,
                        dubbingConfig = item.dubbingSnapshot,
                        isPaused = false,
                        durationHintMs = item.durationMs,
                        emotionTag = item.emotionTag,
                        inferredMale = stableMale
                    )
                }
                _state.update { it.copy(isProcessingAudio = false, lastError = null) }
            }
        }
    }

    private fun publishLines(
        viLine: String,
        origLine: String,
        config: LiveTvVietsubConfig,
        dubbingConfig: VodDubbingConfig,
        isPaused: Boolean,
        durationHintMs: Long = 3_200L,
        emotionTag: String = "",
        inferredMale: Boolean? = null
    ) {
        val cleanVi = viLine.trim()
        val cleanOrig = if (config.showOriginalLine && !origLine.equals(cleanVi, ignoreCase = true)) {
            origLine.trim()
        } else {
            ""
        }
        if (cleanVi.isNotBlank()) {
            lastTranslatedBaseLine = cleanVi
            val singleLine = cleanVi.replace('\n', ' ').trim()
            if (singleLine.isNotEmpty() && recentContextLines.lastOrNull() != singleLine) {
                recentContextLines.addLast(singleLine)
                while (recentContextLines.size > 3) {
                    recentContextLines.removeFirst()
                }
            }
        }
        val nowCommit = SystemClock.elapsedRealtime()
        captionUpdatedAtMs = nowCommit
        lastCommittedAtMs = nowCommit
        partialUpdatedAtMs = 0L
        lastPartialRaw = ""
        captionGeneration++
        _state.update {
            it.copy(
                vietnameseLine = cleanVi,
                originalLine = cleanOrig,
                partialVietnameseLine = "",
                partialOriginalLine = ""
            )
        }
        if (config.liveDubbingEnabled && !isPaused && cleanVi.isNotBlank()) {
            val speakKey = "live_${cleanVi.hashCode()}"
            if (speakKey != lastSpokenKey) {
                lastSpokenKey = speakKey
                val chGenre = localRuntime?.contextTranslator?.detectGenreProfile(activeChannelContext)
                    ?: com.quangln.tv.core.vietsub.SubtitleGenreProfile.DOCUMENTARY
                dubbingEngine.speakCue(
                    cueKey = speakKey,
                    rawText = cleanVi,
                    durationMs = durationHintMs.coerceIn(1_200L, 4_500L),
                    cueStartMs = SystemClock.elapsedRealtime(),
                    config = dubbingConfig.copy(dubbingEnabled = true),
                    emotionTag = emotionTag,
                    acousticMaleHint = inferredMale,
                    genre = chGenre
                )
            }
        }
    }

    private fun startStreamingZipformerConsumer() {
        streamWorkerJob?.cancel()
        streamWorkerJob = scope.launch {
            for (pcm5120 in streamPcmQueue) {
                val rt = localRuntime ?: continue
                val cfg = latestConfig
                if (cfg.resolvedEngine != LiveAsrEngine.ON_DEVICE_AI) continue
                val pack = rt.asrRouter.selectStreamingZipformerPack(cfg.sourceLangCode, cfg.preferredOnDeviceAsrId)
                    ?: continue
                val chSnapshot = lastChannelId
                rt.asrRouter.prepareStreamingPack(pack)
                val updRes = kotlinx.coroutines.withContext(Dispatchers.Default) {
                    rt.zipformer.acceptPcm16(pcm5120, pack)
                }
                if (chSnapshot != lastChannelId) continue
                updRes.onSuccess { upd ->
                    if (upd.committedText.isNotBlank()) {
                        partialUpdatedAtMs = 0L
                        _state.update { it.copy(partialVietnameseLine = "", partialOriginalLine = "") }
                        lastPartialRaw = ""
                        translateQueue.trySend(
                            PendingLiveTranslation(
                                originalText = upd.committedText,
                                preTranslatedVi = "",
                                detectedLang = upd.detectedLang,
                                emotionTag = "",
                                inferredMale = null,
                                durationMs = 2_400L,
                                configSnapshot = cfg,
                                dubbingSnapshot = latestDubbingConfig,
                                channelId = chSnapshot
                            )
                        )
                    }
                    val partial = upd.partialText.trim()
                    val now = SystemClock.elapsedRealtime()
                    if (partial.isNotEmpty() &&
                        partial != lastPartialRaw &&
                        now - lastPartialTranslateAtMs >= 320L &&
                        now - lastCommittedAtMs >= 220L
                    ) {
                        val genSnapshot = captionGeneration
                        lastPartialRaw = partial
                        lastPartialTranslateAtMs = now
                        val fastVi = translationCache[partial] ?: kotlinx.coroutines.withContext(Dispatchers.IO) {
                            rt.contextTranslator.translateBatchWithContext(
                                lines = listOf(partial),
                                previousContextLines = recentContextLines.toList(),
                                movieContext = activeChannelContext,
                                allowOfflineFallback = cfg.offlineTranslateFallback,
                                sourceLangHint = upd.detectedLang,
                                llmCredentials = SubtitleLlmCredentials(enabled = false, lanTranslateUrl = cfg.resolvedLanTranslateUrl),
                                preferOnDeviceNeuralTranslate = cfg.preferOnDeviceNeuralTranslate,
                                fastSingleTier = true
                            )[partial] ?: partial
                        }
                        val afterNow = SystemClock.elapsedRealtime()
                        val needsTr = translator.needsTranslation(partial, translateLatin = true)
                        val allowShow = shouldDisplayPartial(
                            sameChannel = chSnapshot == lastChannelId,
                            genAtStart = genSnapshot,
                            currentGen = captionGeneration,
                            nowMs = afterNow,
                            lastCommittedAtMs = lastCommittedAtMs,
                            rawPartial = partial,
                            translatedPartial = fastVi,
                            needsTranslation = needsTr
                        )
                        if (allowShow) {
                            partialUpdatedAtMs = afterNow
                            _state.update {
                                it.copy(
                                    partialVietnameseLine = fastVi,
                                    partialOriginalLine = if (cfg.showOriginalLine) partial else "",
                                    isProcessingAudio = true
                                )
                            }
                        }
                    }
                }.onFailure { err ->
                    _state.update { it.copy(lastError = err.message ?: "Lỗi Streaming Zipformer") }
                }
            }
        }
    }

    private fun resetForChannel(channelId: String, now: Long, slot0Controller: TvPlayerController?) {
        lastChannelId = channelId
        channelStartElapsedMs = now
        lastEmbeddedCueAtMs = 0L
        lastRawEmbeddedCue = ""
        lastTranslatedBaseLine = ""
        recentContextLines.clear()
        lastSpokenKey = ""
        captionUpdatedAtMs = 0L
        partialUpdatedAtMs = 0L
        lastPartialRaw = ""
        lastPartialTranslateAtMs = 0L
        lastCommittedAtMs = 0L
        captionGeneration++
        sentenceStitcher.reset()
        liveSpeakerStabilizer.reset()
        tier1Job?.cancel()
        dubbingEngine.stopAndFlush()
        localRuntime?.sileroVad?.resetStreamState()
        localRuntime?.zipformer?.resetStream()
        slot0Controller?.configureLiveAudioCapture(false, 2_400L, {}, { _, _ -> })
        while (wavQueue.tryReceive().isSuccess) {
            // Drain stale chunks from previous channel
        }
        while (translateQueue.tryReceive().isSuccess) {
            // Drain stale translations from previous channel
        }
        while (streamPcmQueue.tryReceive().isSuccess) {
            // Drain stale streaming PCM frames
        }
        _state.update {
            it.copy(
                vietnameseLine = "",
                originalLine = "",
                partialVietnameseLine = "",
                partialOriginalLine = "",
                isProcessingAudio = false,
                speechLevel = 0f,
                lastError = null
            )
        }
    }

    private fun deactivateAll(
        slot0Controller: TvPlayerController?,
        isForeign: Boolean = false,
        hasEmbedded: Boolean = false
    ) {
        if (_state.value.enabled || lastChannelId.isNotEmpty()) {
            tier1Job?.cancel()
            lastChannelId = ""
            activeChannelContext = SubtitleMovieContext()
            lastRawEmbeddedCue = ""
            lastTranslatedBaseLine = ""
            recentContextLines.clear()
            lastSpokenKey = ""
            captionUpdatedAtMs = 0L
            partialUpdatedAtMs = 0L
            lastPartialRaw = ""
            lastCommittedAtMs = 0L
            captionGeneration++
            sentenceStitcher.reset()
            dubbingEngine.stopAndFlush()
            localRuntime?.zipformer?.resetStream()
            slot0Controller?.configureLiveAudioCapture(false, 2_400L, {}, { _, _ -> })
            while (wavQueue.tryReceive().isSuccess) {
                // Drain queue
            }
            while (translateQueue.tryReceive().isSuccess) {
                // Drain queue
            }
            while (streamPcmQueue.tryReceive().isSuccess) {
                // Drain queue
            }
            _state.value = LiveTvVietsubUiState(
                enabled = false,
                activeTier = LiveVietsubActiveTier.IDLE,
                hasEmbeddedTextTrack = hasEmbedded,
                activeChannelIsForeign = isForeign
            )
        } else if (_state.value.activeChannelIsForeign != isForeign || _state.value.hasEmbeddedTextTrack != hasEmbedded) {
            _state.update { it.copy(activeChannelIsForeign = isForeign, hasEmbeddedTextTrack = hasEmbedded) }
        }
    }

    fun release() {
        tier1Job?.cancel()
        tier2WorkerJob?.cancel()
        tier2TranslateJob?.cancel()
        streamWorkerJob?.cancel()
        wavQueue.close()
        translateQueue.close()
        streamPcmQueue.close()
        dubbingEngine.release()
        scope.cancel()
    }

    companion object {
        internal fun shouldDisplayPartial(
            sameChannel: Boolean,
            genAtStart: Long,
            currentGen: Long,
            nowMs: Long,
            lastCommittedAtMs: Long,
            rawPartial: String,
            translatedPartial: String,
            needsTranslation: Boolean
        ): Boolean {
            if (!sameChannel) return false
            if (genAtStart != currentGen) return false
            if (lastCommittedAtMs > 0L && nowMs - lastCommittedAtMs in 0L..449L) return false
            val cleanRaw = rawPartial.trim()
            val cleanTr = translatedPartial.trim()
            if (cleanTr.isEmpty()) return false
            // Never flash untranslated foreign text on top of or in place of Vietnamese captions.
            if (needsTranslation && cleanTr.equals(cleanRaw, ignoreCase = true)) return false
            return true
        }

        private val FOREIGN_CHANNEL_KEYWORDS = listOf(
            "nhk", "bbc", "cnn", "bloomberg", "cnbc", "al jazeera", "dw", "france 24",
            "kbs", "arirang", "cctv", "cgtn", "cna", "euronews", "fox", "espn", "sky news",
            "abc news", "nbc", "tv5monde", "trt", "wion", "eurosport", "discovery", "nat geo",
            "national geographic", "hbo", "cinemax", "axn", "animax", "disney", "cartoon network"
        )
    }
}
