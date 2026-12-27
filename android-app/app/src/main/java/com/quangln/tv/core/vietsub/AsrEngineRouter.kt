package com.quangln.tv.core.vietsub

import java.util.Locale

enum class PreferredOnDeviceAsr(val id: String, val label: String) {
    AUTO("auto", "Tự động"),
    SENSEVOICE("sensevoice", "SenseVoice"),
    MOONSHINE("moonshine", "Moonshine EN"),
    WHISPER("whisper", "Whisper 99"),
    ZIPFORMER_STREAM("zipformer", "Stream ~1s");

    companion object {
        fun fromId(id: String): PreferredOnDeviceAsr =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: AUTO
    }
}

/**
 * Unified Zero-API-Key ONNX ASR Router enforcing the **Single-Active-Heavy-Session** RAM policy
 * so phones & low-RAM Android TV Boxes never hold two large ONNX models in memory at once.
 */
class AsrEngineRouter(
    private val modelManager: VietsubModelManager,
    private val senseVoice: SenseVoiceOnnxEngine,
    private val moonshine: MoonshineOnnxEngine,
    private val whisper: WhisperOnnxEngine,
    private val zipformer: StreamingZipformerEngine
) {
    private val switchLock = Any()

    @Volatile
    private var activeHeavyPack: OnDeviceAsrPackId? = null

    @Volatile
    var onInferenceMeasured: ((packLabel: String, latencyMs: Long) -> Unit)? = null

    fun activeLoadedPackLabel(): String = activeHeavyPack?.shortLabel ?: "Chưa nạp"

    val hasAnyOfflineAsrAvailable: Boolean
        get() = installedPackIds().isNotEmpty()

    fun installedPackIds(): Set<String> {
        val out = LinkedHashSet<String>()
        if (senseVoice.isModelAvailable && modelManager.isPackIdEnabled(OnDeviceAsrPackId.SENSEVOICE_SMALL.id)) {
            out.add(OnDeviceAsrPackId.SENSEVOICE_SMALL.id)
        }
        OnDeviceAsrPackId.entries.forEach { pack ->
            if (modelManager.isPackReady(pack) && modelManager.isPackIdEnabled(pack.id)) {
                out.add(pack.id)
            }
        }
        return out
    }

    fun selectStreamingZipformerPack(langHint: String, preferredId: String): OnDeviceAsrPackId? {
        val picked = selectPackFor(
            langHint = langHint,
            preferredId = preferredId,
            isLiveStreaming = true,
            installedPacks = installedPackIds()
        )
        return picked?.takeIf {
            it == OnDeviceAsrPackId.ZIPFORMER_STREAM_EN || it == OnDeviceAsrPackId.ZIPFORMER_STREAM_ZH_EN
        }
    }

    fun shouldUseStreamingZipformer(langHint: String, preferredId: String): Boolean =
        selectStreamingZipformerPack(langHint, preferredId) != null

    fun activeEngineBadge(langHint: String, preferredId: String, isLiveStreaming: Boolean): String {
        val pack = selectPackFor(langHint, preferredId, isLiveStreaming, installedPackIds())
        return pack?.shortLabel ?: "AI Offline"
    }

    fun transcribePcm16(
        pcm16k: ShortArray,
        langHint: String = "auto",
        preferredId: String = "auto",
        isLiveStreaming: Boolean = false,
        computeAcousticPitch: Boolean = false
    ): Result<SenseVoiceTranscript> {
        val installed = installedPackIds()
        val chosen = selectPackFor(langHint, preferredId, isLiveStreaming, installed)
            ?: return Result.failure(
                IllegalStateException("Chưa tải gói AI Offline nào — mở cài đặt Vietsub để tải 1 lần")
            )

        synchronized(switchLock) {
            if (activeHeavyPack != null && activeHeavyPack != chosen) {
                releasePackLocked(activeHeavyPack!!)
            }
            activeHeavyPack = chosen
        }

        val startedNs = System.nanoTime()
        val result = when (chosen) {
            OnDeviceAsrPackId.SENSEVOICE_SMALL -> senseVoice.transcribePcm16(
                pcm16k = pcm16k,
                langHint = langHint,
                computeAcousticPitch = computeAcousticPitch
            )
            OnDeviceAsrPackId.MOONSHINE_TINY_EN,
            OnDeviceAsrPackId.MOONSHINE_BASE_EN -> moonshine.transcribePcm16(
                pcm16k = pcm16k,
                pack = chosen,
                computeAcousticPitch = computeAcousticPitch
            )
            OnDeviceAsrPackId.WHISPER_BASE,
            OnDeviceAsrPackId.WHISPER_SMALL -> whisper.transcribePcm16(
                pcm16k = pcm16k,
                pack = chosen,
                langHint = langHint,
                computeAcousticPitch = computeAcousticPitch
            )
            OnDeviceAsrPackId.ZIPFORMER_STREAM_EN,
            OnDeviceAsrPackId.ZIPFORMER_STREAM_ZH_EN -> zipformer.transcribePcm16(
                pcm16k = pcm16k,
                pack = chosen
            )
        }
        if (result.isSuccess) {
            val elapsedMs = ((System.nanoTime() - startedNs) / 1_000_000L).coerceAtLeast(0L)
            onInferenceMeasured?.invoke(chosen.shortLabel, elapsedMs)
        }
        return result
    }

    fun prepareStreamingPack(pack: OnDeviceAsrPackId) {
        synchronized(switchLock) {
            if (activeHeavyPack != null && activeHeavyPack != pack) {
                releasePackLocked(activeHeavyPack!!)
            }
            activeHeavyPack = pack
        }
    }

    fun unloadAllIfIdle(idleMs: Long = 75_000L) {
        senseVoice.unloadIfIdle(idleMs)
        moonshine.unloadIfIdle(idleMs)
        whisper.unloadIfIdle(idleMs)
        zipformer.unloadIfIdle(idleMs)
    }

    fun releasePack(pack: OnDeviceAsrPackId) {
        synchronized(switchLock) {
            releasePackLocked(pack)
            if (activeHeavyPack == pack) activeHeavyPack = null
        }
    }

    fun releaseAll() {
        synchronized(switchLock) {
            senseVoice.release()
            moonshine.release()
            whisper.release()
            zipformer.release()
            activeHeavyPack = null
        }
    }

    private fun releasePackLocked(pack: OnDeviceAsrPackId) {
        when (pack) {
            OnDeviceAsrPackId.SENSEVOICE_SMALL -> senseVoice.release()
            OnDeviceAsrPackId.MOONSHINE_TINY_EN,
            OnDeviceAsrPackId.MOONSHINE_BASE_EN -> moonshine.release()
            OnDeviceAsrPackId.WHISPER_BASE,
            OnDeviceAsrPackId.WHISPER_SMALL -> whisper.release()
            OnDeviceAsrPackId.ZIPFORMER_STREAM_EN,
            OnDeviceAsrPackId.ZIPFORMER_STREAM_ZH_EN -> zipformer.release()
        }
    }

    companion object {
        private val WHISPER_ONLY_LANGS = setOf(
            "th", "fr", "es", "ru", "de", "pt", "it", "id", "ar", "hi", "tr", "vi", "pl", "nl"
        )
        private val CJK_LANGS = setOf("zh", "yue", "ja", "ko")

        /**
         * Selects the optimal installed ONNX ASR pack for the given language hint, user preference,
         * and Live streaming mode. Pure function for deterministic JVM unit testing.
         */
        internal fun selectPackFor(
            langHint: String,
            preferredId: String,
            isLiveStreaming: Boolean,
            installedPacks: Set<String>
        ): OnDeviceAsrPackId? {
            if (installedPacks.isEmpty()) return null
            val lang = langHint.trim().lowercase(Locale.ROOT).substringBefore('-')
            val pref = PreferredOnDeviceAsr.fromId(preferredId)

            fun firstInstalled(candidates: List<OnDeviceAsrPackId>): OnDeviceAsrPackId? =
                candidates.firstOrNull { it.id in installedPacks }

            // Honor explicit user override if compatible pack is installed
            when (pref) {
                PreferredOnDeviceAsr.SENSEVOICE -> firstInstalled(listOf(OnDeviceAsrPackId.SENSEVOICE_SMALL))?.let { return it }
                PreferredOnDeviceAsr.MOONSHINE -> firstInstalled(
                    listOf(OnDeviceAsrPackId.MOONSHINE_BASE_EN, OnDeviceAsrPackId.MOONSHINE_TINY_EN)
                )?.let { return it }
                PreferredOnDeviceAsr.WHISPER -> firstInstalled(
                    listOf(OnDeviceAsrPackId.WHISPER_SMALL, OnDeviceAsrPackId.WHISPER_BASE)
                )?.let { return it }
                PreferredOnDeviceAsr.ZIPFORMER_STREAM -> {
                    val order = if (lang == "en") {
                        listOf(OnDeviceAsrPackId.ZIPFORMER_STREAM_EN, OnDeviceAsrPackId.ZIPFORMER_STREAM_ZH_EN)
                    } else {
                        listOf(OnDeviceAsrPackId.ZIPFORMER_STREAM_ZH_EN, OnDeviceAsrPackId.ZIPFORMER_STREAM_EN)
                    }
                    firstInstalled(order)?.let { return it }
                }
                PreferredOnDeviceAsr.AUTO -> Unit
            }

            // Live TV streaming prefers ultra-low-latency Zipformer, then fast lightweight models when Zipformer isn't enabled
            if (isLiveStreaming) {
                when (lang) {
                    "en" -> firstInstalled(
                        listOf(
                            OnDeviceAsrPackId.ZIPFORMER_STREAM_EN,
                            OnDeviceAsrPackId.ZIPFORMER_STREAM_ZH_EN,
                            OnDeviceAsrPackId.MOONSHINE_TINY_EN,
                            OnDeviceAsrPackId.WHISPER_BASE,
                            OnDeviceAsrPackId.MOONSHINE_BASE_EN,
                            OnDeviceAsrPackId.SENSEVOICE_SMALL
                        )
                    )?.let { return it }
                    "zh", "yue" -> firstInstalled(
                        listOf(
                            OnDeviceAsrPackId.ZIPFORMER_STREAM_ZH_EN,
                            OnDeviceAsrPackId.SENSEVOICE_SMALL,
                            OnDeviceAsrPackId.WHISPER_BASE
                        )
                    )?.let { return it }
                    "", "auto" -> firstInstalled(
                        listOf(
                            OnDeviceAsrPackId.ZIPFORMER_STREAM_ZH_EN,
                            OnDeviceAsrPackId.ZIPFORMER_STREAM_EN,
                            OnDeviceAsrPackId.SENSEVOICE_SMALL,
                            OnDeviceAsrPackId.MOONSHINE_TINY_EN,
                            OnDeviceAsrPackId.WHISPER_BASE
                        )
                    )?.let { return it }
                    else -> if (lang in WHISPER_ONLY_LANGS) {
                        firstInstalled(
                            listOf(OnDeviceAsrPackId.WHISPER_BASE, OnDeviceAsrPackId.WHISPER_SMALL, OnDeviceAsrPackId.SENSEVOICE_SMALL)
                        )?.let { return it }
                    }
                }
            }

            val autoPriority = when {
                lang == "en" -> listOf(
                    OnDeviceAsrPackId.MOONSHINE_BASE_EN,
                    OnDeviceAsrPackId.MOONSHINE_TINY_EN,
                    OnDeviceAsrPackId.WHISPER_SMALL,
                    OnDeviceAsrPackId.WHISPER_BASE,
                    OnDeviceAsrPackId.SENSEVOICE_SMALL,
                    OnDeviceAsrPackId.ZIPFORMER_STREAM_EN,
                    OnDeviceAsrPackId.ZIPFORMER_STREAM_ZH_EN
                )
                lang in WHISPER_ONLY_LANGS -> listOf(
                    OnDeviceAsrPackId.WHISPER_SMALL,
                    OnDeviceAsrPackId.WHISPER_BASE,
                    OnDeviceAsrPackId.SENSEVOICE_SMALL
                )
                lang in CJK_LANGS -> listOf(
                    OnDeviceAsrPackId.SENSEVOICE_SMALL,
                    OnDeviceAsrPackId.WHISPER_SMALL,
                    OnDeviceAsrPackId.WHISPER_BASE,
                    OnDeviceAsrPackId.ZIPFORMER_STREAM_ZH_EN
                )
                else -> listOf(
                    OnDeviceAsrPackId.SENSEVOICE_SMALL,
                    OnDeviceAsrPackId.WHISPER_BASE,
                    OnDeviceAsrPackId.WHISPER_SMALL,
                    OnDeviceAsrPackId.MOONSHINE_BASE_EN,
                    OnDeviceAsrPackId.MOONSHINE_TINY_EN,
                    OnDeviceAsrPackId.ZIPFORMER_STREAM_ZH_EN,
                    OnDeviceAsrPackId.ZIPFORMER_STREAM_EN
                )
            }
            return firstInstalled(autoPriority)
        }
    }
}
