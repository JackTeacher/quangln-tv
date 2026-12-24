package com.quangln.tv.core.vietsub

import android.content.Context
import com.quangln.tv.core.vod.VodVietnameseTranslator
import kotlinx.coroutines.flow.StateFlow

/**
 * Single shared runtime owning all Zero-API-Key Vietsub AI engines so ONNX sessions
 * and ML Kit recognizers/translators are never duplicated in RAM across Live TV and VOD.
 */
class ZeroApiVietsubRuntime(
    context: Context,
    translator: VodVietnameseTranslator = VodVietnameseTranslator()
) {
    val modelManager = VietsubModelManager(context.applicationContext)
    val voiceManager = DubbingVoiceManager(context.applicationContext)
    val sileroVad = SileroVadEngine(modelManager)
    val senseVoice = SenseVoiceOnnxEngine(modelManager)
    val piperTts = VietnamesePiperTtsEngine(context.applicationContext, voiceManager)
    val hardsubOcr = HardsubOcrEngine()
    val contextTranslator = SubtitleContextTranslator(context.applicationContext, translator)
    val lanAsrServer = MobileLanAsrServer(sileroVad, senseVoice, piperTts)

    val modelsState: StateFlow<VietsubModelsUiState> = modelManager.state
    val voicesState: StateFlow<DubbingVoicesUiState> = voiceManager.state
    val lanAsrStatus: StateFlow<MobileLanAsrStatus> = lanAsrServer.status

    fun downloadModels() {
        modelManager.downloadAllOnDeviceModels()
    }

    fun cancelDownload() {
        modelManager.cancelDownload()
    }

    fun deleteModels() {
        senseVoice.release()
        sileroVad.release()
        modelManager.deleteAllModels()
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
        lanAsrServer.release()
        hardsubOcr.release()
        contextTranslator.release()
        piperTts.release()
        voiceManager.release()
        senseVoice.release()
        sileroVad.release()
        modelManager.release()
    }
}
