package com.quangln.tv.core.vod

import kotlinx.serialization.Serializable

data class VodSubtitleCue(
    val index: Int,
    val startMs: Long,
    val endMs: Long,
    val rawText: String,
    val translatedText: String? = null,
    val emotionTag: String = "",
    val inferredMale: Boolean? = null
) {
    val displayText: String
        get() = (translatedText ?: rawText).trim()
}

data class VodSubtitleTrackOption(
    val id: String,
    val fileName: String,
    val languageCode: String,
    val languageLabel: String,
    val downloadUrl: String,
    val isVietnamese: Boolean,
    val format: String
)

enum class VodSubtitleSourceType {
    NONE,
    EMBEDDED_PLAYER,
    ONLINE_SEARCH,
    CUSTOM_URL_OR_LOCAL,
    AUDIO_AI_CACHE,
    AUDIO_AI_LOOKAHEAD,
    AUDIO_AI_REALTIME,
    HARDSUB_OCR
}

enum class VodVoiceEngine(val id: String, val label: String, val subtitle: String) {
    NEURAL_ONLINE("neural_online", "Google MP3 (Mượt)", "Miễn phí • Tự điều chỉnh nhịp & tông giọng"),
    ANDROID_TTS("android_tts", "Android TTS (Offline)", "Đọc trực tiếp trên máy • Không cần mạng"),
    ELEVENLABS("elevenlabs", "ElevenLabs (Giọng mẫu AI)", "Dùng API Key & Voice ID giọng mẫu của bạn"),
    CUSTOM_URL("custom_url", "Server Giọng mẫu (F5-TTS)", "Gọi URL Server LAN / Cloud GPU của bạn");

    companion object {
        fun fromId(id: String): VodVoiceEngine =
            entries.firstOrNull { it.id == id } ?: NEURAL_ONLINE
    }
}

enum class VodVoiceGenderMode(val id: String, val label: String) {
    FEMALE("female", "Giọng Nữ"),
    MALE("male", "Giọng Nam"),
    DUAL_DIALOGUE("dual", "2 giọng đối thoại (Nữ ↔ Nam)");

    companion object {
        fun fromId(id: String): VodVoiceGenderMode =
            entries.firstOrNull { it.id == id } ?: DUAL_DIALOGUE
    }
}

@Serializable
data class VodDubbingConfig(
    val subtitlesEnabled: Boolean = true,
    val autoTranslateForeignSub: Boolean = true,
    val subtitleSizeSp: Float = 17f,
    val subtitleOffsetMs: Long = 0L,
    val dubbingEnabled: Boolean = false,
    val voiceEngineId: String = VodVoiceEngine.NEURAL_ONLINE.id,
    val voiceGenderId: String = VodVoiceGenderMode.DUAL_DIALOGUE.id,
    val prosodyEmotionEnabled: Boolean = true,
    val duckingLevel: Float = 0.25f,
    val baseSpeechRate: Float = 1.05f,
    val elevenLabsApiKey: String = "",
    val elevenLabsVoiceId: String = "",
    val customTtsUrl: String = "",
    val vodAudioAiEnabled: Boolean = false,
    val vodAudioAiLookAheadEnabled: Boolean = true,
    val vodHardsubOcrEnabled: Boolean = false,
    val vodContextTranslateEnabled: Boolean = true,
    val vodOfflineTranslateFallback: Boolean = true,
    val vodAutoSyncSubEnabled: Boolean = true
) {
    val resolvedVoiceEngine: VodVoiceEngine
        get() = VodVoiceEngine.fromId(voiceEngineId)

    val resolvedVoiceGender: VodVoiceGenderMode
        get() = VodVoiceGenderMode.fromId(voiceGenderId)
}

data class VodSubtitleUiState(
    val loading: Boolean = false,
    val translating: Boolean = false,
    val statusText: String = "",
    val sourceType: VodSubtitleSourceType = VodSubtitleSourceType.NONE,
    val availableOnlineTracks: List<VodSubtitleTrackOption> = emptyList(),
    val selectedTrackLabel: String = "",
    val cues: List<VodSubtitleCue> = emptyList(),
    val activeCueText: String = "",
    val activeCueIndex: Int = -1,
    val isSpeakingDub: Boolean = false,
    val activeSpeakerLabel: String = "",
    val hasEmbeddedTextTracks: Boolean = false,
    val audioAiActive: Boolean = false,
    val audioAiTierLabel: String = "",
    val audioAiSpeechLevel: Float = 0f,
    val audioAiBufferedUntilMs: Long = 0L,
    val audioAiError: String? = null,
    val autoSyncSummary: String = "",
    val hardsubOcrActive: Boolean = false
)
