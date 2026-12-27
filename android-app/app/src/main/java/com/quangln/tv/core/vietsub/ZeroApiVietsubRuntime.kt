package com.quangln.tv.core.vietsub

import android.app.ActivityManager
import android.content.Context
import com.quangln.tv.core.vod.VodVietnameseTranslator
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
import kotlin.math.PI
import kotlin.math.sin

data class VietsubDiagnosticsUiState(
    val availRamMb: Long = 0L,
    val totalRamMb: Long = 0L,
    val activeAsrPack: String = "Chưa nạp",
    val lastAsrLatencyMs: Long = 0L,
    val avgAsrLatencyMs: Long = 0L,
    val asrCalls: Int = 0,
    val activeTranslateTier: String = "Chưa chạy",
    val lastTranslateLatencyMs: Long = 0L,
    val cacheHitRatePct: Int = 0,
    val selfTestRunning: Boolean = false,
    val selfTestSummary: String = ""
)

internal class VietsubDiagnosticsTracker {
    private val lock = Any()
    private var asrCalls = 0
    private var asrTotalMs = 0L
    private var lastAsrMs = 0L
    private var lastAsrPack = "Chưa nạp"
    private var translateCalls = 0
    private var translateCacheHits = 0
    private var lastTranslateTier = "Chưa chạy"
    private var lastTranslateMs = 0L

    fun recordAsr(packLabel: String, latencyMs: Long): VietsubDiagnosticsUiState = synchronized(lock) {
        asrCalls++
        lastAsrMs = latencyMs.coerceAtLeast(0L)
        asrTotalMs += lastAsrMs
        lastAsrPack = packLabel
        snapshotLocked()
    }

    fun recordTranslate(tier: String, latencyMs: Long, fromCache: Boolean): VietsubDiagnosticsUiState = synchronized(lock) {
        translateCalls++
        if (fromCache) translateCacheHits++
        lastTranslateTier = tier
        lastTranslateMs = latencyMs.coerceAtLeast(0L)
        snapshotLocked()
    }

    fun snapshot(): VietsubDiagnosticsUiState = synchronized(lock) { snapshotLocked() }

    private fun snapshotLocked(): VietsubDiagnosticsUiState = VietsubDiagnosticsUiState(
        activeAsrPack = lastAsrPack,
        lastAsrLatencyMs = lastAsrMs,
        avgAsrLatencyMs = if (asrCalls > 0) asrTotalMs / asrCalls else 0L,
        asrCalls = asrCalls,
        activeTranslateTier = lastTranslateTier,
        lastTranslateLatencyMs = lastTranslateMs,
        cacheHitRatePct = if (translateCalls > 0) (translateCacheHits * 100) / translateCalls else 0
    )
}

/**
 * Single shared runtime owning all Zero-API-Key Vietsub AI engines so ONNX sessions
 * and ML Kit recognizers/translators are never duplicated in RAM across Live TV and VOD.
 */
class ZeroApiVietsubRuntime(
    context: Context,
    translator: VodVietnameseTranslator = VodVietnameseTranslator()
) {
    private val appContext = context.applicationContext ?: context
    private val diagScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val diagTracker = VietsubDiagnosticsTracker()
    private var selfTestJob: Job? = null

    val modelManager = VietsubModelManager(appContext)
    val voiceManager = DubbingVoiceManager(appContext)
    val sileroVad = SileroVadEngine(modelManager)
    val senseVoice = SenseVoiceOnnxEngine(modelManager)
    val moonshine = MoonshineOnnxEngine(modelManager)
    val whisper = WhisperOnnxEngine(modelManager)
    val zipformer = StreamingZipformerEngine(modelManager)
    val asrRouter = AsrEngineRouter(modelManager, senseVoice, moonshine, whisper, zipformer)
    val speakerDiarization = SpeakerDiarizationEngine(modelManager)
    val marianTranslator = OnDeviceMarianTranslator(modelManager)
    val piperTts = VietnamesePiperTtsEngine(appContext, voiceManager)
    val hardsubOcr = HardsubOcrEngine()
    val contextTranslator = SubtitleContextTranslator(appContext, translator, marianTranslator)
    val lanAsrServer = MobileLanAsrServer(sileroVad, senseVoice, piperTts, asrRouter = asrRouter)

    val modelsState: StateFlow<VietsubModelsUiState> = modelManager.state
    val voicesState: StateFlow<DubbingVoicesUiState> = voiceManager.state
    val lanAsrStatus: StateFlow<MobileLanAsrStatus> = lanAsrServer.status

    private val _diagnosticsState = MutableStateFlow(readMemoryInto(diagTracker.snapshot()))
    val diagnosticsState: StateFlow<VietsubDiagnosticsUiState> = _diagnosticsState.asStateFlow()

    init {
        asrRouter.onInferenceMeasured = { packLabel, ms ->
            val snap = readMemoryInto(diagTracker.recordAsr(packLabel, ms))
            _diagnosticsState.update {
                snap.copy(selfTestRunning = it.selfTestRunning, selfTestSummary = it.selfTestSummary)
            }
        }
        contextTranslator.onTranslateMeasured = { tier, ms, fromCache ->
            val snap = readMemoryInto(diagTracker.recordTranslate(tier, ms, fromCache))
            _diagnosticsState.update {
                snap.copy(selfTestRunning = it.selfTestRunning, selfTestSummary = it.selfTestSummary)
            }
        }
    }

    fun runQuickAiSelfTest() {
        if (selfTestJob?.isActive == true) return
        _diagnosticsState.update { it.copy(selfTestRunning = true, selfTestSummary = "Đang kiểm tra RAM, DSP & FFT...") }
        selfTestJob = diagScope.launch {
            val resSummary = runCatching {
                val (availMb, totalMb) = queryMemoryMb()
                val synth = ShortArray(24_000) { i ->
                    (sin(2.0 * PI * 190.0 * i / 16_000.0) * 9_000.0).toInt().toShort()
                }
                val frontend = AudioVocalFrontend()
                val dspStart = System.nanoTime()
                val enhanced = frontend.enhanceMonoPcm16(synth)
                val pitch = YinPitchGenderEstimator.analyzeUtterance(enhanced)
                val melStart = System.nanoTime()
                WhisperOnnxEngine.computeWhisperMel80(enhanced, targetFrames = 300)
                val melMs = ((System.nanoTime() - melStart) / 1_000_000L).coerceAtLeast(1L)
                val dspMs = ((melStart - dspStart) / 1_000_000L).coerceAtLeast(1L)
                val installedCount = asrRouter.installedPackIds().size
                val vadTag = if (sileroVad.isModelAvailable) "VAD OK" else "chưa VAD"
                val pitchTag = if (pitch.medianF0Hz > 0f) "${pitch.medianF0Hz.toInt()}Hz" else "OK"
                "✓ RAM trống $availMb/$totalMb MB • DSP ${dspMs}ms ($pitchTag) • Mel FFT ${melMs}ms • $installedCount/7 gói ($vadTag)"
            }.getOrElse { err ->
                "Lỗi kiểm tra: ${err.message ?: "không xác định"}"
            }
            val memSnap = readMemoryInto(diagTracker.snapshot())
            _diagnosticsState.value = memSnap.copy(
                activeAsrPack = asrRouter.activeLoadedPackLabel(),
                selfTestRunning = false,
                selfTestSummary = resSummary
            )
        }
    }

    private fun readMemoryInto(base: VietsubDiagnosticsUiState): VietsubDiagnosticsUiState {
        val (availMb, totalMb) = queryMemoryMb()
        return base.copy(
            availRamMb = availMb,
            totalRamMb = totalMb,
            activeAsrPack = if (base.activeAsrPack == "Chưa nạp") asrRouter.activeLoadedPackLabel() else base.activeAsrPack
        )
    }

    private fun queryMemoryMb(): Pair<Long, Long> = runCatching {
        val am = appContext.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val info = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(info)
        (info.availMem / (1024L * 1024L)) to (info.totalMem / (1024L * 1024L))
    }.getOrDefault(0L to 0L)

    fun downloadModels() {
        modelManager.downloadAllOnDeviceModels()
    }

    fun downloadAsrPack(pack: OnDeviceAsrPackId) {
        modelManager.downloadPack(pack)
    }

    fun cancelDownload() {
        modelManager.cancelDownload()
    }

    fun deleteAsrPack(pack: OnDeviceAsrPackId) {
        asrRouter.releasePack(pack)
        modelManager.deletePack(pack)
    }

    fun deleteModels() {
        speakerDiarization.release()
        marianTranslator.release()
        asrRouter.releaseAll()
        sileroVad.release()
        modelManager.deleteAllModels()
    }

    fun downloadSpeakerDiarizationPack() {
        modelManager.downloadSpeakerPack()
    }

    fun deleteSpeakerDiarizationPack() {
        speakerDiarization.release()
        modelManager.deleteSpeakerPack()
    }

    fun downloadTranslatePack(pack: OnDeviceTranslatePackId) {
        modelManager.downloadTranslatePack(pack)
    }

    fun deleteTranslatePack(pack: OnDeviceTranslatePackId) {
        marianTranslator.evictPack(pack)
        modelManager.deleteTranslatePack(pack)
    }

    fun downloadVoicePack(packId: String) {
        voiceManager.downloadPack(packId)
    }

    fun cancelVoiceDownload() {
        voiceManager.cancelDownload()
    }

    fun deleteVoicePack(packId: String) {
        piperTts.evictPack(packId)
        voiceManager.deletePack(packId)
    }

    fun setLibraryEnabled(packId: String, enabled: Boolean) {
        modelManager.setPackIdEnabled(packId, enabled)
        if (!enabled) {
            when (packId) {
                VietsubModelManager.VAD_PACK_ID -> sileroVad.release()
                VietsubModelManager.SPEAKER_PACK_ID -> speakerDiarization.release()
                else -> {
                    OnDeviceAsrPackId.fromId(packId)?.let { asrRouter.releasePack(it) }
                    OnDeviceTranslatePackId.fromId(packId)?.let { marianTranslator.evictPack(it) }
                }
            }
        }
    }

    fun setVoicePackEnabled(packId: String, enabled: Boolean) {
        voiceManager.setPackEnabled(packId, enabled)
        if (!enabled) {
            piperTts.evictPack(packId)
        }
    }

    fun toggleLanAsrServer(): Boolean {
        return if (lanAsrStatus.value.running) {
            lanAsrServer.stop()
            false
        } else {
            lanAsrServer.start()
            true
        }
    }

    fun release() {
        selfTestJob?.cancel()
        diagScope.cancel()
        lanAsrServer.release()
        hardsubOcr.release()
        contextTranslator.release()
        marianTranslator.release()
        speakerDiarization.release()
        piperTts.release()
        voiceManager.release()
        asrRouter.releaseAll()
        sileroVad.release()
        modelManager.release()
    }
}
