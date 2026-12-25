package com.quangln.tv.core.player

import kotlinx.serialization.Serializable

enum class LiveVietsubMode(val id: String, val label: String, val subtitle: String) {
    HYBRID_AUTO(
        "hybrid",
        "Tự động 2 tầng",
        "Ưu tiên phụ đề gốc (0đ) → tự chuyển AI nghe tiếng nếu không có CC"
    ),
    CAPTION_ONLY(
        "cc_only",
        "Chỉ phụ đề gốc (0đ)",
        "Chỉ dịch phụ đề WebVTT / CEA-608 nhúng trong luồng"
    ),
    AUDIO_AI_ONLY(
        "audio_ai",
        "Luôn dùng AI nghe tiếng",
        "Bắt PCM nội bộ ExoPlayer + VAD để dịch mọi kênh"
    );

    companion object {
        fun fromId(id: String): LiveVietsubMode =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: HYBRID_AUTO
    }
}

enum class LiveAsrEngine(val id: String, val label: String, val subtitle: String) {
    ON_DEVICE_AI(
        "on_device_ai",
        "AI Offline trên máy (0 Key)",
        "SenseVoice / Moonshine EN / Whisper 99 / Streaming Zipformer ~1s"
    ),
    GEMINI_AUDIO(
        "gemini",
        "Gemini Flash Audio",
        "Nghe đa ngôn ngữ & dịch thẳng tiếng Việt • Có gói miễn phí"
    ),
    GROQ_WHISPER(
        "groq",
        "Groq Whisper Turbo",
        "Nhận dạng siêu nhanh (~0.25s) + tự dịch Việt • Có gói miễn phí"
    ),
    CUSTOM_LAN_WHISPER(
        "lan_whisper",
        "Server PC / NAS LAN",
        "Chạy Faster-Whisper cục bộ trong Wi-Fi nhà (0đ, không giới hạn)"
    );

    companion object {
        fun fromId(id: String): LiveAsrEngine =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: GEMINI_AUDIO
    }
}

enum class LiveSourceLanguage(val code: String, val label: String) {
    AUTO("auto", "Tự động"),
    EN("en", "Tiếng Anh"),
    JA("ja", "Tiếng Nhật"),
    KO("ko", "Tiếng Hàn"),
    ZH("zh", "Tiếng Trung"),
    TH("th", "Tiếng Thái"),
    FR("fr", "Tiếng Pháp"),
    RU("ru", "Tiếng Nga"),
    ES("es", "Tây Ban Nha"),
    DE("de", "Tiếng Đức"),
    PT("pt", "Bồ Đào Nha");

    companion object {
        fun fromCode(code: String): LiveSourceLanguage =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: AUTO
    }
}

@Serializable
data class LiveTvVietsubConfig(
    val enabled: Boolean = false,
    val autoEnableForForeignChannels: Boolean = false,
    val modeId: String = LiveVietsubMode.HYBRID_AUTO.id,
    val asrEngineId: String = LiveAsrEngine.GEMINI_AUDIO.id,
    val sourceLangCode: String = LiveSourceLanguage.AUTO.code,
    val showOriginalLine: Boolean = false,
    val liveDubbingEnabled: Boolean = false,
    val subtitleSizeSp: Float = 16.5f,
    val chunkMaxSeconds: Float = 2.4f,
    val geminiApiKey: String = "",
    val groqApiKey: String = "",
    val customWhisperUrl: String = "",
    val customWhisperModel: String = "whisper-1",
    val vocalBoostEnabled: Boolean = true,
    val offlineTranslateFallback: Boolean = true,
    val llmEmotionTranslateEnabled: Boolean = true,
    val preferredOnDeviceAsrId: String = "auto",
    val lanTranslateUrl: String = "",
    val preferOnDeviceNeuralTranslate: Boolean = false
) {
    val resolvedMode: LiveVietsubMode
        get() = LiveVietsubMode.fromId(modeId)

    val resolvedEngine: LiveAsrEngine
        get() = LiveAsrEngine.fromId(asrEngineId)

    val resolvedLanguage: LiveSourceLanguage
        get() = LiveSourceLanguage.fromCode(sourceLangCode)

    val hasLlmTranslatorKey: Boolean
        get() = groqApiKey.trim().isNotEmpty() || geminiApiKey.trim().isNotEmpty()

    val resolvedLanTranslateUrl: String
        get() {
            val explicit = lanTranslateUrl.trim()
            if (explicit.startsWith("http://", true) || explicit.startsWith("https://", true)) return explicit
            val whisperLan = customWhisperUrl.trim()
            if (resolvedEngine == LiveAsrEngine.CUSTOM_LAN_WHISPER &&
                (whisperLan.startsWith("http://", true) || whisperLan.startsWith("https://", true))
            ) {
                return whisperLan
            }
            return ""
        }

    val hasActiveTier2Credentials: Boolean
        get() = when (resolvedEngine) {
            LiveAsrEngine.ON_DEVICE_AI -> true
            LiveAsrEngine.GEMINI_AUDIO -> geminiApiKey.trim().isNotEmpty()
            LiveAsrEngine.GROQ_WHISPER -> groqApiKey.trim().isNotEmpty()
            LiveAsrEngine.CUSTOM_LAN_WHISPER -> {
                val u = customWhisperUrl.trim()
                u.startsWith("http://", ignoreCase = true) || u.startsWith("https://", ignoreCase = true)
            }
        }
}

enum class LiveVietsubActiveTier {
    IDLE,
    TIER1_EMBEDDED_CC,
    TIER2_AUDIO_AI,
    WAITING_CONFIG
}

data class LiveTvVietsubUiState(
    val enabled: Boolean = false,
    val activeTier: LiveVietsubActiveTier = LiveVietsubActiveTier.IDLE,
    val statusBadge: String = "",
    val vietnameseLine: String = "",
    val originalLine: String = "",
    val partialVietnameseLine: String = "",
    val partialOriginalLine: String = "",
    val isProcessingAudio: Boolean = false,
    val speechLevel: Float = 0f,
    val isSpeakingDub: Boolean = false,
    val activeSpeakerLabel: String = "",
    val lastError: String? = null,
    val hasEmbeddedTextTrack: Boolean = false,
    val activeChannelIsForeign: Boolean = false
)
