package com.quangln.tv.core.vod

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.os.Bundle
import android.os.SystemClock
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.quangln.tv.core.vietsub.SubtitleGenreProfile
import com.quangln.tv.core.vietsub.ZeroApiVietsubRuntime
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.TimeUnit

data class ProsodyPlan(
    val cleanedText: String,
    val rate: Float,
    val pitch: Float,
    val isMale: Boolean,
    val speakerLabel: String
)

enum class DubbingHandoverAction {
    IGNORE,
    PLAY_NOW,
    QUEUE_AFTER_CURRENT,
    INTERRUPT_AND_PLAY
}

private data class PendingDubRequest(
    val cueKey: String,
    val rawText: String,
    val normalizedText: String,
    val durationMs: Long,
    val cueStartMs: Long,
    val config: VodDubbingConfig,
    val emotionTag: String,
    val acousticMaleHint: Boolean?,
    val genre: SubtitleGenreProfile,
    val nextCueGapMs: Long,
    val forcedVoiceId: String?,
    val speakerBadgeOverride: String?,
    val enqueuedAtMs: Long
)

class VodDubbingEngine(
    private val context: Context,
    private val localRuntime: ZeroApiVietsubRuntime? = null,
    private val onDuckingChanged: (ducked: Boolean, duckFactor: Float) -> Unit,
    private val onSpeakingStateChanged: (isSpeaking: Boolean, speakerLabel: String) -> Unit
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val cacheDir = File(context.cacheDir, "vod_dub").apply { mkdirs() }
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(7, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var activeMediaPlayer: MediaPlayer? = null
    @Volatile
    private var activeAudioTrack: AudioTrack? = null
    private var speakJob: Job? = null
    private var duckReleaseJob: Job? = null
    private var activeCueKey: String = ""
    private var currentNormalizedText: String = ""
    private var lastSpokenNormalizedText: String = ""
    private var lastSpokenAtMs: Long = 0L
    private var currentUtteranceStartedAtMs: Long = 0L
    private var currentUtteranceExpectedEndMs: Long = 0L
    private var pendingRequest: PendingDubRequest? = null
    private var prevWasMale: Boolean = false
    private var lastCueStartMs: Long = -1L

    @Volatile
    private var ttsPendingDeferred: CompletableDeferred<Unit>? = null
    @Volatile
    private var activeUtteranceId: String = ""

    private fun ensureTtsInitialized(): Boolean {
        if (tts != null) return ttsReady
        tts = TextToSpeech(context.applicationContext) { status ->
            ttsReady = (status == TextToSpeech.SUCCESS)
            if (ttsReady) {
                val viLocale = Locale("vi", "VN")
                tts?.language = viLocale
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) = Unit
                    override fun onDone(utteranceId: String?) {
                        if (utteranceId == null || utteranceId == activeUtteranceId) {
                            ttsPendingDeferred?.complete(Unit)
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        if (utteranceId == null || utteranceId == activeUtteranceId) {
                            ttsPendingDeferred?.complete(Unit)
                        }
                    }

                    override fun onError(utteranceId: String?, errorCode: Int) {
                        if (utteranceId == null || utteranceId == activeUtteranceId) {
                            ttsPendingDeferred?.complete(Unit)
                        }
                    }
                })
            }
        }
        return ttsReady
    }

    fun analyzeProsody(
        rawText: String,
        durationMs: Long,
        config: VodDubbingConfig,
        cueStartMs: Long = -1L,
        emotionTag: String = "",
        acousticMaleHint: Boolean? = null
    ): ProsodyPlan {
        var cleaned = rawText
            .replace(STAGE_BRACKETS_REGEX, " ")
            .replace(MUSIC_NOTE_REGEX, " ")
            .trim()
        val hasDialogueDash = cleaned.startsWith("-") || cleaned.startsWith("—")
        cleaned = cleaned.trimStart('-', '—', ' ')
            .replace(MULTI_SPACE_REGEX, " ")
            .trim()

        val gapMs = if (lastCueStartMs >= 0L && cueStartMs > lastCueStartMs) {
            cueStartMs - lastCueStartMs
        } else {
            99_999L
        }

        val isMale = when (config.resolvedVoiceGender) {
            VodVoiceGenderMode.FEMALE -> false
            VodVoiceGenderMode.MALE -> true
            VodVoiceGenderMode.DUAL_DIALOGUE -> {
                val lower = cleaned.lowercase(Locale.ROOT)
                when {
                    // Prefer real acoustic YIN F0 pitch detection when available.
                    acousticMaleHint != null -> acousticMaleHint
                    FEMALE_CUES_REGEX.containsMatchIn(lower) -> false
                    MALE_CUES_REGEX.containsMatchIn(lower) -> true
                    hasDialogueDash || gapMs in 1L..2_400L -> !prevWasMale
                    else -> prevWasMale
                }
            }
        }
        prevWasMale = isMale
        if (cueStartMs >= 0L) lastCueStartMs = cueStartMs

        var pitch = if (isMale) 0.91f else 1.06f
        var rate = config.baseSpeechRate.coerceIn(0.85f, 1.4f)

        if (config.prosodyEmotionEnabled) {
            val em = emotionTag.uppercase(Locale.ROOT)
            val lower = cleaned.lowercase(Locale.ROOT)
            when {
                "ANGRY" in em -> {
                    rate *= 1.11f
                    pitch += 0.06f
                }
                "HAPPY" in em -> {
                    rate *= 1.05f
                    pitch += 0.05f
                }
                "SAD" in em -> {
                    rate *= 0.90f
                    pitch -= 0.06f
                }
                "SURPRISED" in em -> {
                    rate *= 1.06f
                    pitch += 0.07f
                }
                cleaned.contains('!') || URGENT_CUES_REGEX.containsMatchIn(lower) -> {
                    rate *= 1.07f
                    pitch += 0.05f
                }
                cleaned.contains('?') -> {
                    pitch += 0.03f
                }
                cleaned.contains("...") || cleaned.contains('…') || cleaned.contains('—') -> {
                    rate *= 0.92f
                    pitch -= 0.04f
                }
            }
        }

        // Auto Pace Control: adjust speed so narration fits cleanly inside the subtitle slot
        val words = cleaned.split(' ').count { it.isNotBlank() }.coerceAtLeast(1)
        val estimatedMs = (words / 3.1f) * 1000f
        if (durationMs in 900L..12_000L && estimatedMs > durationMs * 0.92f) {
            val neededBoost = (estimatedMs / (durationMs * 0.92f)).coerceIn(1.0f, 1.38f)
            rate = maxOf(rate, neededBoost)
        }

        val clampedRate = rate.coerceIn(0.88f, 1.42f)
        val clampedPitch = pitch.coerceIn(0.80f, 1.22f)
        val speakerLabel = if (isMale) "Giọng Nam" else "Giọng Nữ"
        return ProsodyPlan(
            cleanedText = cleaned,
            rate = clampedRate,
            pitch = clampedPitch,
            isMale = isMale,
            speakerLabel = speakerLabel
        )
    }

    fun speakCue(
        cueKey: String,
        rawText: String,
        durationMs: Long,
        cueStartMs: Long,
        config: VodDubbingConfig,
        emotionTag: String = "",
        acousticMaleHint: Boolean? = null,
        genre: SubtitleGenreProfile = SubtitleGenreProfile.MODERN_DRAMA,
        nextCueGapMs: Long = Long.MAX_VALUE,
        forcedVoiceId: String? = null,
        speakerBadgeOverride: String? = null
    ) {
        if (!config.dubbingEnabled) return
        val normalizedText = normalizeForDedup(rawText)
        if (normalizedText.isEmpty()) return

        val nowMs = SystemClock.elapsedRealtime()
        val isCurrentlySpeaking = speakJob?.isActive == true
        val elapsedMs = if (isCurrentlySpeaking) (nowMs - currentUtteranceStartedAtMs).coerceAtLeast(0L) else 0L
        val remainingMs = if (isCurrentlySpeaking) (currentUtteranceExpectedEndMs - nowMs).coerceAtLeast(0L) else 0L

        val action = decideHandover(
            newCueKey = cueKey,
            newNormalizedText = normalizedText,
            activeCueKey = activeCueKey,
            currentNormalizedText = currentNormalizedText,
            lastSpokenNormalizedText = lastSpokenNormalizedText,
            lastSpokenAtMs = lastSpokenAtMs,
            isCurrentlySpeaking = isCurrentlySpeaking,
            currentElapsedMs = elapsedMs,
            currentRemainingMs = remainingMs,
            nowMs = nowMs
        )
        if (action == DubbingHandoverAction.IGNORE) return

        val request = PendingDubRequest(
            cueKey = cueKey,
            rawText = rawText,
            normalizedText = normalizedText,
            durationMs = durationMs,
            cueStartMs = cueStartMs,
            config = config,
            emotionTag = emotionTag,
            acousticMaleHint = acousticMaleHint,
            genre = genre,
            nextCueGapMs = nextCueGapMs,
            forcedVoiceId = forcedVoiceId,
            speakerBadgeOverride = speakerBadgeOverride,
            enqueuedAtMs = nowMs
        )

        if (action == DubbingHandoverAction.QUEUE_AFTER_CURRENT) {
            pendingRequest = request
            return
        }

        pendingRequest = null
        duckReleaseJob?.cancel()
        speakJob?.cancel()
        stopMediaAndTtsOnly()

        speakJob = scope.launch {
            runSpeakLoop(request)
        }
    }

    private suspend fun runSpeakLoop(initial: PendingDubRequest) {
        var req: PendingDubRequest? = initial
        var lastDuckLevel = initial.config.duckingLevel
        var lastGapMs = initial.nextCueGapMs
        while (req != null && currentCoroutineContext().isActive) {
            val active = req
            lastDuckLevel = active.config.duckingLevel
            lastGapMs = active.nextCueGapMs

            val waitedMs = (SystemClock.elapsedRealtime() - active.enqueuedAtMs).coerceAtLeast(0L)
            val adjustedDurationMs = if (waitedMs > 0L && active.durationMs > 900L) {
                (active.durationMs - waitedMs).coerceAtLeast(900L)
            } else {
                active.durationMs
            }

            val plan = analyzeProsody(
                rawText = active.rawText,
                durationMs = adjustedDurationMs,
                config = active.config,
                cueStartMs = active.cueStartMs,
                emotionTag = active.emotionTag,
                acousticMaleHint = active.acousticMaleHint
            )
            if (plan.cleanedText.isBlank()) {
                req = pendingRequest
                pendingRequest = null
                continue
            }

            val words = plan.cleanedText.split(' ').count { it.isNotBlank() }.coerceAtLeast(1)
            val estPlayMs = (((words / 3.0f) * 1_000f) / plan.rate.coerceAtLeast(0.85f)).toLong().coerceIn(800L, 12_000L)
            val startAt = SystemClock.elapsedRealtime()
            activeCueKey = active.cueKey
            currentNormalizedText = active.normalizedText
            currentUtteranceStartedAtMs = startAt
            currentUtteranceExpectedEndMs = startAt + estPlayMs

            val displaySpeaker = active.speakerBadgeOverride?.takeIf { it.isNotBlank() } ?: plan.speakerLabel
            onSpeakingStateChanged(true, displaySpeaker)
            // Pre-duck immediately so the fast 55ms log-dB attack drops original dialogue before syllable 1.
            onDuckingChanged(true, active.config.duckingLevel.coerceIn(0.08f, 0.70f))

            val engine = active.config.resolvedVoiceEngine
            val playedAudio = when (engine) {
                VodVoiceEngine.ON_DEVICE_ONNX -> {
                    playViaOnDeviceOnnx(
                        plan, active.config, active.emotionTag, active.genre,
                        adjustedDurationMs, active.forcedVoiceId, active.speakerBadgeOverride
                    )
                }
                VodVoiceEngine.ELEVENLABS -> {
                    if (active.config.elevenLabsApiKey.isNotBlank() && active.config.elevenLabsVoiceId.isNotBlank()) {
                        playSynthesizedClips(plan, active.config, VodVoiceEngine.ELEVENLABS, active.emotionTag, active.genre)
                    } else {
                        false
                    }
                }
                VodVoiceEngine.CUSTOM_URL -> {
                    if (active.config.customTtsUrl.isNotBlank()) {
                        playSynthesizedClips(plan, active.config, VodVoiceEngine.CUSTOM_URL, active.emotionTag, active.genre)
                    } else {
                        false
                    }
                }
                VodVoiceEngine.NEURAL_ONLINE -> playSynthesizedClips(
                    plan, active.config, VodVoiceEngine.NEURAL_ONLINE, active.emotionTag, active.genre
                )
                VodVoiceEngine.ANDROID_TTS -> false
            }

            if (!playedAudio && engine != VodVoiceEngine.ANDROID_TTS && engine != VodVoiceEngine.NEURAL_ONLINE) {
                val fallbackMp3 = playSynthesizedClips(
                    plan, active.config, VodVoiceEngine.NEURAL_ONLINE, active.emotionTag, active.genre
                )
                if (!fallbackMp3) {
                    speakViaAndroidTts(plan)
                }
            } else if (!playedAudio) {
                speakViaAndroidTts(plan)
            }

            lastSpokenNormalizedText = active.normalizedText
            lastSpokenAtMs = SystemClock.elapsedRealtime()
            val queued = pendingRequest
            pendingRequest = null
            if (queued != null && queued.normalizedText == active.normalizedText) {
                req = null
            } else {
                req = queued
            }
        }
        currentNormalizedText = ""
        onSpeakingStateChanged(false, "")
        scheduleSmoothDuckRelease(lastDuckLevel, lastGapMs)
    }

    fun prefetchCue(
        rawText: String,
        config: VodDubbingConfig,
        emotionTag: String = "",
        acousticMaleHint: Boolean? = null,
        durationMs: Long = 0L,
        genre: SubtitleGenreProfile = SubtitleGenreProfile.MODERN_DRAMA,
        forcedVoiceId: String? = null
    ) {
        if (!config.dubbingEnabled) return
        val engine = config.resolvedVoiceEngine
        val cleaned = rawText
            .replace(STAGE_BRACKETS_REGEX, " ")
            .replace(MUSIC_NOTE_REGEX, " ")
            .trimStart('-', '—', ' ')
            .replace(MULTI_SPACE_REGEX, " ")
            .trim()
        if (cleaned.isBlank()) return

        if (engine == VodVoiceEngine.ON_DEVICE_ONNX) {
            val piper = localRuntime?.piperTts ?: return
            if (!piper.hasAnyInstalledVoice) return
            val wantMale = when (config.resolvedVoiceGender) {
                VodVoiceGenderMode.MALE -> true
                VodVoiceGenderMode.FEMALE -> false
                VodVoiceGenderMode.DUAL_DIALOGUE -> acousticMaleHint ?: prevWasMale
            }
            scope.launch(Dispatchers.Default) {
                piper.prefetchPcm(
                    rawText = cleaned,
                    preferredVoiceId = config.onnxVoiceId,
                    preferredMaleVoiceId = config.onnxMaleVoiceId,
                    wantMale = wantMale,
                    genre = genre,
                    emotionTag = emotionTag,
                    baseSpeechRate = config.baseSpeechRate,
                    slotDurationMs = durationMs,
                    prosodyEnabled = config.prosodyEmotionEnabled,
                    autoDirectorEnabled = config.autoDirectorEnabled,
                    forcedVoiceId = forcedVoiceId
                )
            }
            return
        }

        if (engine != VodVoiceEngine.NEURAL_ONLINE && engine != VodVoiceEngine.CUSTOM_URL) return
        scope.launch(Dispatchers.IO) {
            splitTtsChunks(cleaned, 180).take(2).forEach { chunk ->
                fetchOrLoadCachedAudio(chunk, ProsodyPlan(chunk, 1.0f, 1.0f, false, ""), config, engine, emotionTag, genre)
            }
        }
    }

    fun speakPreviewSample(config: VodDubbingConfig) {
        val sample = "Chào bạn! Đây là giọng thuyết minh tiếng Việt cảm xúc trên QUANGLN TV. Hãy sẵn sàng nhé!"
        activeCueKey = ""
        val previewConfig = config.copy(dubbingEnabled = true)
        speakCue(
            cueKey = "preview_${System.currentTimeMillis()}",
            rawText = sample,
            durationMs = 5_000L,
            cueStartMs = -1L,
            config = previewConfig
        )
    }

    fun stopAndFlush() {
        activeCueKey = ""
        currentNormalizedText = ""
        pendingRequest = null
        activeUtteranceId = ""
        speakJob?.cancel()
        speakJob = null
        duckReleaseJob?.cancel()
        duckReleaseJob = null
        stopMediaAndTtsOnly()
        onSpeakingStateChanged(false, "")
        onDuckingChanged(false, 1.0f)
    }

    fun release() {
        stopAndFlush()
        scope.cancel()
        runCatching { tts?.stop(); tts?.shutdown() }
        tts = null
        ttsReady = false
    }

    private fun scheduleSmoothDuckRelease(duckFactor: Float, nextCueGapMs: Long = Long.MAX_VALUE) {
        duckReleaseJob?.cancel()
        val holdMs = if (nextCueGapMs in 0L..900L) 520L else 300L
        duckReleaseJob = scope.launch {
            // Smart hold prevents volume pumping across rapid back-to-back dialogue.
            delay(holdMs)
            onDuckingChanged(false, duckFactor)
        }
    }

    private fun stopMediaAndTtsOnly() {
        ttsPendingDeferred?.complete(Unit)
        ttsPendingDeferred = null
        runCatching { tts?.stop() }
        activeAudioTrack?.let { track ->
            runCatching {
                track.pause()
                track.flush()
                track.stop()
                track.release()
            }
        }
        activeAudioTrack = null
        activeMediaPlayer?.let { mp ->
            runCatching {
                if (mp.isPlaying) mp.stop()
                mp.release()
            }
        }
        activeMediaPlayer = null
    }

    private suspend fun playViaOnDeviceOnnx(
        plan: ProsodyPlan,
        config: VodDubbingConfig,
        emotionTag: String,
        genre: SubtitleGenreProfile,
        durationMs: Long,
        forcedVoiceId: String? = null,
        speakerBadgeOverride: String? = null
    ): Boolean {
        val piper = localRuntime?.piperTts ?: return false
        if (!piper.hasAnyInstalledVoice) return false
        val audio = withContext(Dispatchers.Default) {
            piper.synthesizePcm(
                rawText = plan.cleanedText,
                preferredVoiceId = config.onnxVoiceId,
                preferredMaleVoiceId = config.onnxMaleVoiceId,
                wantMale = plan.isMale,
                genre = genre,
                emotionTag = emotionTag,
                baseSpeechRate = config.baseSpeechRate,
                slotDurationMs = durationMs,
                prosodyEnabled = config.prosodyEmotionEnabled,
                autoDirectorEnabled = config.autoDirectorEnabled,
                forcedVoiceId = forcedVoiceId
            )
        } ?: return false
        val badge = if (!speakerBadgeOverride.isNullOrBlank()) "$speakerBadgeOverride • ${audio.speakerName}" else audio.speakerName
        onSpeakingStateChanged(true, badge)
        return playPcm16(audio.pcm16, audio.sampleRate)
    }

    private suspend fun playPcm16(pcm: ShortArray, sampleRate: Int): Boolean = withContext(Dispatchers.IO) {
        if (pcm.isEmpty()) return@withContext false
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4_096)
        val bufferBytes = maxOf(minBuf * 2, 16_384)
        val track = runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .build()
                )
                .setTransferMode(AudioTrack.MODE_STREAM)
                .setBufferSizeInBytes(bufferBytes)
                .build()
        }.getOrNull() ?: return@withContext false

        activeAudioTrack = track
        var stopped = false
        return@withContext try {
            track.play()
            var offset = 0
            while (offset < pcm.size && activeAudioTrack === track && currentCoroutineContext().isActive) {
                val chunk = (pcm.size - offset).coerceAtMost(2_048)
                val written = track.write(pcm, offset, chunk)
                if (written <= 0) break
                offset += written
            }
            if (offset >= pcm.size && activeAudioTrack === track && currentCoroutineContext().isActive) {
                // In MODE_STREAM, stop() drains the remaining buffered samples instead of truncating.
                runCatching { track.stop() }
                stopped = true
                val initialHead = runCatching { track.playbackHeadPosition.toLong() and 0xFFFFFFFFL }.getOrDefault(0L)
                val remainingSamples = (pcm.size.toLong() - initialHead).coerceAtLeast(0L)
                val drainTimeoutMs = (((remainingSamples * 1_000L) / sampleRate.coerceAtLeast(8_000)) + 600L)
                    .coerceIn(400L, 8_000L)
                val waitStart = SystemClock.elapsedRealtime()
                while (activeAudioTrack === track && currentCoroutineContext().isActive) {
                    val head = runCatching { track.playbackHeadPosition.toLong() and 0xFFFFFFFFL }.getOrDefault(pcm.size.toLong())
                    if (head >= pcm.size.toLong()) break
                    if (SystemClock.elapsedRealtime() - waitStart >= drainTimeoutMs) break
                    delay(25L)
                }
                if (activeAudioTrack === track) {
                    delay(60L)
                }
            }
            true
        } catch (_: Throwable) {
            false
        } finally {
            runCatching {
                if (activeAudioTrack === track) activeAudioTrack = null
                if (!stopped) track.stop()
                track.release()
            }
        }
    }

    private suspend fun playSynthesizedClips(
        plan: ProsodyPlan,
        config: VodDubbingConfig,
        engine: VodVoiceEngine,
        emotionTag: String = "",
        genre: SubtitleGenreProfile = SubtitleGenreProfile.MODERN_DRAMA
    ): Boolean {
        val chunks = splitTtsChunks(plan.cleanedText, if (engine == VodVoiceEngine.NEURAL_ONLINE) 180 else 420)
        if (chunks.isEmpty()) return false
        for (chunk in chunks) {
            val file = withContext(Dispatchers.IO) {
                fetchOrLoadCachedAudio(chunk, plan, config, engine, emotionTag, genre)
            } ?: return false
            val played = playAudioFile(file, plan.rate, plan.pitch)
            if (!played) return false
        }
        return true
    }

    private suspend fun playAudioFile(file: File, rate: Float, pitch: Float): Boolean {
        if (!file.exists() || file.length() <= 64L) return false
        val done = CompletableDeferred<Boolean>()
        val mp = MediaPlayer()
        activeMediaPlayer = mp
        runCatching {
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .build()
            )
            mp.setDataSource(file.absolutePath)
            mp.setOnPreparedListener { readyMp ->
                runCatching {
                    val params = PlaybackParams()
                        .setSpeed(rate.coerceIn(0.75f, 1.5f))
                        .setPitch(pitch.coerceIn(0.78f, 1.25f))
                    readyMp.playbackParams = params
                }
                readyMp.start()
            }
            mp.setOnCompletionListener { done.complete(true) }
            mp.setOnErrorListener { _, _, _ ->
                done.complete(false)
                true
            }
            mp.prepareAsync()
        }.onFailure {
            done.complete(false)
        }
        val ok = withTimeoutOrNull(18_000L) { done.await() } ?: false
        runCatching {
            if (activeMediaPlayer === mp) activeMediaPlayer = null
            mp.release()
        }
        return ok
    }

    private suspend fun speakViaAndroidTts(plan: ProsodyPlan) {
        ensureTtsInitialized()
        if (!ttsReady) delay(280L)
        val engine = tts ?: return
        if (!ttsReady) return

        val viLocale = Locale("vi", "VN")
        runCatching {
            val matchedVoice = engine.voices?.firstOrNull { v ->
                v.locale.language == "vi" && !v.isNetworkConnectionRequired
            } ?: engine.voices?.firstOrNull { it.locale.language == "vi" }
            if (matchedVoice != null) {
                engine.voice = matchedVoice
            } else {
                engine.language = viLocale
            }
            engine.setSpeechRate(plan.rate)
            engine.setPitch(plan.pitch)
        }

        val deferred = CompletableDeferred<Unit>()
        val utteranceId = "vod_dub_${System.nanoTime()}"
        activeUtteranceId = utteranceId
        ttsPendingDeferred = deferred
        val params = Bundle().apply {
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1.0f)
        }
        val rc = engine.speak(plan.cleanedText, TextToSpeech.QUEUE_FLUSH, params, utteranceId)
        if (rc == TextToSpeech.SUCCESS) {
            withTimeoutOrNull(16_000L) { deferred.await() }
        }
        if (ttsPendingDeferred === deferred) {
            ttsPendingDeferred = null
        }
        if (activeUtteranceId == utteranceId) {
            activeUtteranceId = ""
        }
    }

    private fun fetchOrLoadCachedAudio(
        chunkText: String,
        plan: ProsodyPlan,
        config: VodDubbingConfig,
        engine: VodVoiceEngine,
        emotionTag: String = "",
        genre: SubtitleGenreProfile = SubtitleGenreProfile.MODERN_DRAMA
    ): File? {
        val voiceTag = when (engine) {
            VodVoiceEngine.ELEVENLABS -> config.elevenLabsVoiceId.trim()
            VodVoiceEngine.CUSTOM_URL -> "${config.customTtsUrl.trim()}|$emotionTag|${genre.name}"
            else -> if (plan.isMale) "vi_male" else "vi_female"
        }
        val cacheKey = sha256("${engine.id}|$voiceTag|$chunkText")
        val targetMp3 = File(cacheDir, "$cacheKey.mp3")
        val targetWav = File(cacheDir, "$cacheKey.wav")
        if (targetWav.exists() && targetWav.length() > 128L) return targetWav
        if (targetMp3.exists() && targetMp3.length() > 128L) return targetMp3

        val bytes = when (engine) {
            VodVoiceEngine.NEURAL_ONLINE -> fetchGoogleTtsMp3(chunkText)
            VodVoiceEngine.ELEVENLABS -> fetchElevenLabsMp3(chunkText, config)
            VodVoiceEngine.CUSTOM_URL -> fetchCustomTtsAudio(chunkText, plan, config, emotionTag, genre)
            VodVoiceEngine.ON_DEVICE_ONNX, VodVoiceEngine.ANDROID_TTS -> null
        } ?: return null

        if (bytes.size <= 128) return null
        trimCacheIfNeeded()
        val isRiffWav = bytes.size >= 4 &&
            bytes[0] == 'R'.code.toByte() &&
            bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() &&
            bytes[3] == 'F'.code.toByte()
        val target = if (isRiffWav) targetWav else targetMp3
        runCatching { target.writeBytes(bytes) }.getOrNull() ?: return null
        return target
    }

    private fun fetchGoogleTtsMp3(text: String): ByteArray? = runCatching {
        val q = URLEncoder.encode(text, "UTF-8")
        val url = "https://translate.google.com/translate_tts?ie=UTF-8&tl=vi&client=tw-ob&q=$q"
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 Chrome/131.0.0.0 Mobile Safari/537.36")
            .header("Referer", "https://translate.google.com/")
            .build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) null else resp.body?.bytes()
        }
    }.getOrNull()

    private fun fetchElevenLabsMp3(text: String, config: VodDubbingConfig): ByteArray? = runCatching {
        val apiKey = config.elevenLabsApiKey.trim()
        val voiceId = config.elevenLabsVoiceId.trim()
        if (apiKey.isBlank() || voiceId.isBlank()) return@runCatching null
        val payload = JSONObject()
            .put("text", text)
            .put("model_id", "eleven_flash_v2_5")
            .toString()
        val req = Request.Builder()
            .url("https://api.elevenlabs.io/v1/text-to-speech/$voiceId")
            .header("xi-api-key", apiKey)
            .header("Accept", "audio/mpeg")
            .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) null else resp.body?.bytes()
        }
    }.getOrNull()

    private fun fetchCustomTtsAudio(
        text: String,
        plan: ProsodyPlan,
        config: VodDubbingConfig,
        emotionTag: String = "",
        genre: SubtitleGenreProfile = SubtitleGenreProfile.MODERN_DRAMA
    ): ByteArray? {
        val baseUrl = config.customTtsUrl.trim()
        if (!baseUrl.startsWith("http://") && !baseUrl.startsWith("https://")) return null
        val postBytes = runCatching {
            val voiceId = if (plan.isMale) config.onnxMaleVoiceId else config.onnxVoiceId
            val payload = JSONObject()
                .put("text", text)
                .put("lang", "vi")
                .put("rate", plan.rate.toDouble())
                .put("pitch", plan.pitch.toDouble())
                .put("speaker", if (plan.isMale) "male" else "female")
                .put("isMale", plan.isMale)
                .put("voiceId", voiceId)
                .put("emotionTag", emotionTag)
                .put("genre", genre.name)
                .toString()
            val req = Request.Builder()
                .url(baseUrl)
                .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) resp.body?.bytes() else null
            }
        }.getOrNull()
        if (postBytes != null && postBytes.size > 128) return postBytes

        return runCatching {
            val sep = if ('?' in baseUrl) '&' else '?'
            val q = URLEncoder.encode(text, "UTF-8")
            val req = Request.Builder().url("${baseUrl}${sep}text=$q&lang=vi").build()
            httpClient.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) resp.body?.bytes() else null
            }
        }.getOrNull()
    }

    private fun trimCacheIfNeeded() {
        runCatching {
            val files = cacheDir.listFiles() ?: return
            if (files.size > 40) {
                files.sortedBy { it.lastModified() }
                    .take(files.size - 32)
                    .forEach { it.delete() }
            }
        }
    }

    private fun splitTtsChunks(text: String, maxChars: Int): List<String> {
        if (text.length <= maxChars) return listOf(text)
        val out = mutableListOf<String>()
        var remaining = text.trim()
        while (remaining.length > maxChars) {
            val slice = remaining.take(maxChars)
            val cut = slice.lastIndexOfAny(charArrayOf('.', '!', '?', ';', ',', ' '))
                .takeIf { it >= maxChars / 2 } ?: maxChars
            out.add(remaining.take(cut).trim())
            remaining = remaining.drop(cut).trim()
        }
        if (remaining.isNotBlank()) out.add(remaining)
        return out
    }

    private fun sha256(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }.take(24)
    }

    companion object {
        private val STAGE_BRACKETS_REGEX = Regex("\\[[^\\]]*\\]|\\([^\\)]*\\)")
        private val MUSIC_NOTE_REGEX = Regex("[♪♫]+")
        private val MULTI_SPACE_REGEX = Regex("\\s+")
        private val URGENT_CUES_REGEX = Regex("(?i)(?<!\\p{L})(cẩn thận|dừng lại|chạy đi|chạy mau|nhanh lên|nguy hiểm|không thể|cứu)(?!\\p{L})")
        private val FEMALE_CUES_REGEX = Regex("(?i)(?<!\\p{L})(em|chị|cô ấy|bà|mẹ|nàng)(?!\\p{L})")
        private val MALE_CUES_REGEX = Regex("(?i)(?<!\\p{L})(anh|chú|bác|ông|bố|cha|hắn)(?!\\p{L})")

        internal fun normalizeForDedup(rawText: String): String = rawText
            .replace(STAGE_BRACKETS_REGEX, " ")
            .replace(MUSIC_NOTE_REGEX, " ")
            .trimStart('-', '—', ' ')
            .replace(MULTI_SPACE_REGEX, " ")
            .trim()
            .lowercase(Locale.ROOT)

        internal fun decideHandover(
            newCueKey: String,
            newNormalizedText: String,
            activeCueKey: String,
            currentNormalizedText: String,
            lastSpokenNormalizedText: String,
            lastSpokenAtMs: Long,
            isCurrentlySpeaking: Boolean,
            currentElapsedMs: Long,
            currentRemainingMs: Long,
            nowMs: Long
        ): DubbingHandoverAction {
            if (newCueKey.isNotEmpty() && newCueKey == activeCueKey) {
                return DubbingHandoverAction.IGNORE
            }
            if (isCurrentlySpeaking && newNormalizedText.isNotEmpty() && newNormalizedText == currentNormalizedText) {
                return DubbingHandoverAction.IGNORE
            }
            if (!isCurrentlySpeaking &&
                newNormalizedText.isNotEmpty() &&
                newNormalizedText == lastSpokenNormalizedText &&
                nowMs - lastSpokenAtMs in 0L..2_499L
            ) {
                return DubbingHandoverAction.IGNORE
            }
            if (!isCurrentlySpeaking) return DubbingHandoverAction.PLAY_NOW
            if (currentRemainingMs <= 2_200L || currentElapsedMs < 3_500L) {
                return DubbingHandoverAction.QUEUE_AFTER_CURRENT
            }
            return DubbingHandoverAction.INTERRUPT_AND_PLAY
        }
    }
}
