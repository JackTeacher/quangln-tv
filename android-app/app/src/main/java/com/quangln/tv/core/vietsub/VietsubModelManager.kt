package com.quangln.tv.core.vietsub

import android.app.ActivityManager
import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

enum class OnDeviceAsrPackId(
    val id: String,
    val displayName: String,
    val shortLabel: String,
    val sizeMb: Int,
    val minRamMb: Int,
    val languagesSummary: String,
    val bestFor: String
) {
    SENSEVOICE_SMALL(
        id = "sensevoice_small_int8",
        displayName = "SenseVoice-Small Int8",
        shortLabel = "SenseVoice",
        sizeMb = 228,
        minRamMb = 3_000,
        languagesSummary = "ZH / JA / KO / YUE / EN + Cảm xúc",
        bestFor = "Phim Trung, Nhật, Hàn, cổ trang & có nhãn cảm xúc"
    ),
    ZIPFORMER_STREAM_EN(
        id = "zipformer_stream_en",
        displayName = "Streaming Zipformer EN",
        shortLabel = "Stream EN ~1s",
        sizeMb = 69,
        minRamMb = 1_800,
        languagesSummary = "Tiếng Anh cuốn chiếu",
        bestFor = "Live TV tiếng Anh siêu nhanh (chạy mượt cả TV Box 2GB)"
    ),
    ZIPFORMER_STREAM_ZH_EN(
        id = "zipformer_stream_zh_en",
        displayName = "Streaming Zipformer ZH–EN",
        shortLabel = "Stream ZH/EN",
        sizeMb = 189,
        minRamMb = 3_000,
        languagesSummary = "Trung + Anh cuốn chiếu",
        bestFor = "Live TV song ngữ Trung–Anh độ trễ thấp ~1s"
    ),
    MOONSHINE_TINY_EN(
        id = "moonshine_tiny_en_int8",
        displayName = "Moonshine-Tiny EN Int8",
        shortLabel = "Moonshine Tiny",
        sizeMb = 118,
        minRamMb = 2_000,
        languagesSummary = "Tiếng Anh (siêu nhanh)",
        bestFor = "Phim Âu Mỹ trên máy yếu / TV Box"
    ),
    MOONSHINE_BASE_EN(
        id = "moonshine_base_en_int8",
        displayName = "Moonshine-Base EN Int8",
        shortLabel = "Moonshine Base",
        sizeMb = 274,
        minRamMb = 3_800,
        languagesSummary = "Tiếng Anh (chịu ồn tốt)",
        bestFor = "Phim Hollywood nói nhanh, nhạc nền/hành động lớn"
    ),
    WHISPER_BASE(
        id = "whisper_base_int8",
        displayName = "Whisper-Base Int8 (99 tiếng)",
        shortLabel = "Whisper Base",
        sizeMb = 153,
        minRamMb = 3_000,
        languagesSummary = "99 ngôn ngữ (Thái, Pháp, TBN, Nga...)",
        bestFor = "Kênh quốc tế ngoài nhóm Trung/Nhật/Hàn/Anh"
    ),
    WHISPER_SMALL(
        id = "whisper_small_int8",
        displayName = "Whisper-Small Int8 (99 tiếng)",
        shortLabel = "Whisper Small",
        sizeMb = 358,
        minRamMb = 5_500,
        languagesSummary = "99 ngôn ngữ (chính xác cao)",
        bestFor = "Điện thoại RAM 6GB+ xem phim đa quốc gia"
    );

    companion object {
        fun fromId(id: String): OnDeviceAsrPackId? =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) }
    }
}

enum class OnDeviceTranslatePackId(
    val id: String,
    val displayName: String,
    val shortLabel: String,
    val sizeMb: Int,
    val minRamMb: Int,
    val languagesSummary: String,
    val repo: String,
    val isPivotHub: Boolean = false
) {
    OPUS_EN_VI(
        id = "opus_mt_en_vi",
        displayName = "OPUS-MT Anh → Việt (Int8)",
        shortLabel = "EN→VI",
        sizeMb = 101,
        minRamMb = 1_800,
        languagesSummary = "Tiếng Anh → Việt (bắt buộc làm cầu nối)",
        repo = "Xenova/opus-mt-en-vi",
        isPivotHub = true
    ),
    OPUS_MUL_EN(
        id = "opus_mt_mul_en",
        displayName = "OPUS-MT Đa ngữ → Việt (Int8)",
        shortLabel = "Đa ngữ→VI",
        sizeMb = 113,
        minRamMb = 2_000,
        languagesSummary = "100+ tiếng (Trung/Nhật/Pháp/TBN/Nga...) → EN → VI",
        repo = "Xenova/opus-mt-mul-en"
    ),
    OPUS_ZH_EN(
        id = "opus_mt_zh_en",
        displayName = "OPUS-MT Trung → Việt (Chuyên sâu)",
        shortLabel = "ZH→VI",
        sizeMb = 114,
        minRamMb = 2_000,
        languagesSummary = "Chuyên sâu phim Trung/Cổ trang → EN → VI",
        repo = "Xenova/opus-mt-zh-en"
    ),
    OPUS_KO_EN(
        id = "opus_mt_ko_en",
        displayName = "OPUS-MT Hàn → Việt (Int8)",
        shortLabel = "KO→VI",
        sizeMb = 113,
        minRamMb = 2_000,
        languagesSummary = "Chuyên sâu phim Hàn Quốc → EN → VI",
        repo = "Xenova/opus-mt-ko-en"
    ),
    OPUS_JA_EN(
        id = "opus_mt_jap_en",
        displayName = "OPUS-MT Nhật → Việt (Dự phòng)",
        shortLabel = "JA→VI",
        sizeMb = 94,
        minRamMb = 2_000,
        languagesSummary = "Dự phòng Nhật (khuyên dùng Đa ngữ cho Anime/phim)",
        repo = "Xenova/opus-mt-jap-en"
    );

    companion object {
        fun fromId(id: String): OnDeviceTranslatePackId? =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) }
    }
}

data class VietsubModelsUiState(
    val vadReady: Boolean = false,
    val senseVoiceReady: Boolean = false,
    val downloading: Boolean = false,
    val activeDownloadLabel: String = "",
    val progress: Float = 0f,
    val totalInstalledMb: Float = 0f,
    val isLowRamDevice: Boolean = false,
    val ramTotalMb: Long = 0L,
    val lastError: String? = null,
    val installedPackIds: Set<String> = emptySet(),
    val downloadingPackId: String? = null,
    val speakerDiarizationReady: Boolean = false,
    val installedTranslatePackIds: Set<String> = emptySet(),
    val disabledPackIds: Set<String> = emptySet()
) {
    val enabledInstalledPackIds: Set<String>
        get() = installedPackIds - disabledPackIds

    val enabledTranslatePackIds: Set<String>
        get() = installedTranslatePackIds - disabledPackIds

    val vadEnabled: Boolean
        get() = vadReady && VietsubModelManager.VAD_PACK_ID !in disabledPackIds

    val speakerDiarizationEnabled: Boolean
        get() = speakerDiarizationReady && VietsubModelManager.SPEAKER_PACK_ID !in disabledPackIds

    val fullOfflineAsrReady: Boolean
        get() = enabledInstalledPackIds.isNotEmpty()

    val anyOfflineAsrReady: Boolean
        get() = enabledInstalledPackIds.isNotEmpty()

    val offlineNeuralEnViReady: Boolean
        get() = OnDeviceTranslatePackId.OPUS_EN_VI.id in enabledTranslatePackIds

    val offlineNeuralMultilingualReady: Boolean
        get() = offlineNeuralEnViReady && enabledTranslatePackIds.size >= 2

    fun isPackInstalled(pack: OnDeviceAsrPackId): Boolean = pack.id in installedPackIds

    fun isPackEnabled(pack: OnDeviceAsrPackId): Boolean = isPackInstalled(pack) && pack.id !in disabledPackIds

    fun isTranslatePackInstalled(pack: OnDeviceTranslatePackId): Boolean = pack.id in installedTranslatePackIds

    fun isTranslatePackEnabled(pack: OnDeviceTranslatePackId): Boolean =
        isTranslatePackInstalled(pack) && pack.id !in disabledPackIds
}

internal data class ModelArtifactSpec(
    val label: String,
    val targetFile: File,
    val minBytes: Long,
    val expectedBytes: Long,
    val urls: List<String>
)

/**
 * Manages on-demand downloading, HTTP Range resume, validation, and deletion of zero-API-key ONNX models
 * (Silero VAD v5 + SenseVoice-Small + Moonshine Tiny/Base EN + Whisper Base/Small 99 langs + Streaming Zipformer)
 * stored in app internal filesDir.
 */
class VietsubModelManager internal constructor(
    private val rootDirProvider: () -> File,
    private val totalRamMbProvider: () -> Long
) {
    constructor(context: Context) : this(
        rootDirProvider = {
            val appCtx = context.applicationContext ?: context
            File(appCtx.filesDir, "vietsub_models")
        },
        totalRamMbProvider = {
            val appCtx = context.applicationContext ?: context
            val am = appCtx.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            val info = ActivityManager.MemoryInfo()
            am?.getMemoryInfo(info)
            info.totalMem / (1024L * 1024L)
        }
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val rootDir: File
        get() = rootDirProvider()

    private val ramTotalMb: Long by lazy {
        runCatching { totalRamMbProvider() }.getOrDefault(0L)
    }

    private val isLowRamDevice: Boolean
        get() = ramTotalMb in 1L..3_200L

    private val disabledLock = Any()
    private fun disabledStateFile(): File = File(rootDir, "disabled_packs.txt")
    private val disabledIds: MutableSet<String> = loadDisabledIds()

    private val _state = MutableStateFlow(computeSnapshot(keepDownloadMeta = false, previous = null))
    val state: StateFlow<VietsubModelsUiState> = _state.asStateFlow()

    private var downloadJob: Job? = null

    private fun loadDisabledIds(): MutableSet<String> = runCatching {
        val f = disabledStateFile()
        if (!f.exists()) return@runCatching LinkedHashSet()
        f.readLines(Charsets.UTF_8)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toCollection(LinkedHashSet())
    }.getOrDefault(LinkedHashSet())

    private fun persistDisabledIdsLocked() {
        runCatching {
            val f = disabledStateFile()
            f.parentFile?.let { if (!it.exists()) it.mkdirs() }
            if (disabledIds.isEmpty()) {
                if (f.exists()) f.delete()
            } else {
                f.writeText(disabledIds.joinToString("\n"), Charsets.UTF_8)
            }
        }
    }

    fun isPackIdEnabled(packId: String): Boolean = synchronized(disabledLock) {
        packId !in disabledIds
    }

    fun setPackIdEnabled(packId: String, enabled: Boolean) {
        synchronized(disabledLock) {
            if (enabled) disabledIds.remove(packId) else disabledIds.add(packId)
            persistDisabledIdsLocked()
        }
        val cur = _state.value
        _state.value = computeSnapshot(keepDownloadMeta = cur.downloading, previous = cur)
    }

    fun enabledInstalledPackIds(): Set<String> = synchronized(disabledLock) {
        _state.value.installedPackIds - disabledIds
    }

    fun enabledTranslatePackIds(): Set<String> = synchronized(disabledLock) {
        _state.value.installedTranslatePackIds - disabledIds
    }

    fun sileroVadFile(): File = File(rootDir, "silero_vad.onnx")
    fun speakerModelFile(): File = File(File(rootDir, SPEAKER_PACK_ID), SPEAKER_FILE_NAME)
    fun translatePackDir(pack: OnDeviceTranslatePackId): File = File(rootDir, pack.id)
    fun packDir(pack: OnDeviceAsrPackId): File = File(rootDir, pack.id)
    fun senseVoiceModelFile(): File = File(packDir(OnDeviceAsrPackId.SENSEVOICE_SMALL), "model.int8.onnx")
    fun senseVoiceTokensFile(): File = File(packDir(OnDeviceAsrPackId.SENSEVOICE_SMALL), "tokens.txt")

    fun packFile(pack: OnDeviceAsrPackId, fileName: String): File = File(packDir(pack), fileName)

    fun isSpeakerPackReady(): Boolean = runCatching {
        val f = speakerModelFile()
        f.exists() && f.length() >= MIN_SPEAKER_BYTES
    }.getOrDefault(false)

    fun isTranslatePackReady(pack: OnDeviceTranslatePackId): Boolean = runCatching {
        translatePackArtifacts(pack).all { it.targetFile.exists() && it.targetFile.length() >= it.minBytes }
    }.getOrDefault(false)

    fun isPackReady(pack: OnDeviceAsrPackId): Boolean = runCatching {
        packArtifacts(pack).all { it.targetFile.exists() && it.targetFile.length() >= it.minBytes }
    }.getOrDefault(false)

    internal fun speakerArtifact(): ModelArtifactSpec = ModelArtifactSpec(
        label = "CAM++ Phân vai đa nhân vật (27 MB)",
        targetFile = speakerModelFile(),
        minBytes = MIN_SPEAKER_BYTES,
        expectedBytes = 28_281_165L,
        urls = listOf("https://huggingface.co/csukuangfj/speaker-embedding-models/resolve/main/$SPEAKER_FILE_NAME")
    )

    internal fun translatePackArtifacts(pack: OnDeviceTranslatePackId): List<ModelArtifactSpec> {
        val dir = translatePackDir(pack)
        val base = "https://huggingface.co/${pack.repo}/resolve/main"
        val (cfgSize, tokSize, encSize, decSize) = when (pack) {
            OnDeviceTranslatePackId.OPUS_EN_VI -> listOf(1_389L, 5_163_544L, 46_932_760L, 54_173_961L)
            OnDeviceTranslatePackId.OPUS_MUL_EN -> listOf(1_390L, 6_089_424L, 52_302_104L, 59_585_253L)
            OnDeviceTranslatePackId.OPUS_ZH_EN -> listOf(1_389L, 6_381_339L, 52_726_552L, 60_013_017L)
            OnDeviceTranslatePackId.OPUS_KO_EN -> listOf(1_389L, 6_487_044L, 52_726_553L, 60_013_018L)
            OnDeviceTranslatePackId.OPUS_JA_EN -> listOf(1_377L, 5_068_572L, 43_139_352L, 50_350_917L)
        }
        return listOf(
            ModelArtifactSpec("${pack.shortLabel} config.json", File(dir, "config.json"), 500L, cfgSize, listOf("$base/config.json")),
            ModelArtifactSpec("${pack.shortLabel} tokenizer.json", File(dir, "tokenizer.json"), tokSize / 2, tokSize, listOf("$base/tokenizer.json")),
            ModelArtifactSpec("${pack.shortLabel} encoder", File(dir, "encoder_model_int8.onnx"), encSize / 2, encSize, listOf("$base/onnx/encoder_model_int8.onnx")),
            ModelArtifactSpec("${pack.shortLabel} decoder", File(dir, "decoder_model_merged_int8.onnx"), decSize / 2, decSize, listOf("$base/onnx/decoder_model_merged_int8.onnx"))
        )
    }

    internal fun packArtifacts(pack: OnDeviceAsrPackId): List<ModelArtifactSpec> {
        val dir = packDir(pack)
        return when (pack) {
            OnDeviceAsrPackId.SENSEVOICE_SMALL -> listOf(
                ModelArtifactSpec(
                    label = "SenseVoice tokens.txt",
                    targetFile = File(dir, "tokens.txt"),
                    minBytes = MIN_TOKENS_BYTES,
                    expectedBytes = 315_894L,
                    urls = listOf(SENSEVOICE_TOKENS_URL)
                ),
                ModelArtifactSpec(
                    label = "SenseVoice-Small Int8 (228 MB)",
                    targetFile = File(dir, "model.int8.onnx"),
                    minBytes = MIN_SENSEVOICE_BYTES,
                    expectedBytes = 239_233_841L,
                    urls = listOf(SENSEVOICE_MODEL_URL)
                )
            )
            OnDeviceAsrPackId.MOONSHINE_TINY_EN -> moonshineArtifacts(
                dir,
                repo = "sherpa-onnx-moonshine-tiny-en-int8",
                labelPrefix = "Moonshine-Tiny",
                sizes = listOf(6_800_738L, 18_249_187L, 53_216_096L, 45_264_830L, 436_688L)
            )
            OnDeviceAsrPackId.MOONSHINE_BASE_EN -> moonshineArtifacts(
                dir,
                repo = "sherpa-onnx-moonshine-base-en-int8",
                labelPrefix = "Moonshine-Base",
                sizes = listOf(14_077_290L, 50_311_494L, 122_120_451L, 99_983_837L, 436_688L)
            )
            OnDeviceAsrPackId.WHISPER_BASE -> whisperArtifacts(
                dir,
                repo = "sherpa-onnx-whisper-base",
                prefix = "base",
                encBytes = 29_120_534L,
                decBytes = 130_672_026L,
                tokBytes = 816_730L
            )
            OnDeviceAsrPackId.WHISPER_SMALL -> whisperArtifacts(
                dir,
                repo = "sherpa-onnx-whisper-small",
                prefix = "small",
                encBytes = 112_442_483L,
                decBytes = 262_226_114L,
                tokBytes = 816_730L
            )
            OnDeviceAsrPackId.ZIPFORMER_STREAM_EN -> listOf(
                hfSpec(dir, "tokens.txt", "Zipformer EN tokens", 2_000L, 5_048L, "sherpa-onnx-streaming-zipformer-en-2023-06-26"),
                hfSpec(dir, "decoder-epoch-99-avg-1-chunk-16-left-128.int8.onnx", "Zipformer EN decoder", 500_000L, 1_307_236L, "sherpa-onnx-streaming-zipformer-en-2023-06-26"),
                hfSpec(dir, "joiner-epoch-99-avg-1-chunk-16-left-128.int8.onnx", "Zipformer EN joiner", 100_000L, 259_335L, "sherpa-onnx-streaming-zipformer-en-2023-06-26"),
                hfSpec(dir, "encoder-epoch-99-avg-1-chunk-16-left-128.int8.onnx", "Zipformer EN encoder (68 MB)", 30_000_000L, 71_083_163L, "sherpa-onnx-streaming-zipformer-en-2023-06-26")
            )
            OnDeviceAsrPackId.ZIPFORMER_STREAM_ZH_EN -> listOf(
                hfSpec(dir, "tokens.txt", "Zipformer ZH-EN tokens", 20_000L, 56_317L, "sherpa-onnx-streaming-zipformer-bilingual-zh-en-2023-02-20"),
                hfSpec(dir, "decoder-epoch-99-avg-1.int8.onnx", "Zipformer ZH-EN decoder", 4_000_000L, 13_091_040L, "sherpa-onnx-streaming-zipformer-bilingual-zh-en-2023-02-20"),
                hfSpec(dir, "joiner-epoch-99-avg-1.int8.onnx", "Zipformer ZH-EN joiner", 1_000_000L, 3_228_404L, "sherpa-onnx-streaming-zipformer-bilingual-zh-en-2023-02-20"),
                hfSpec(dir, "encoder-epoch-99-avg-1.int8.onnx", "Zipformer ZH-EN encoder (174 MB)", 90_000_000L, 181_895_032L, "sherpa-onnx-streaming-zipformer-bilingual-zh-en-2023-02-20")
            )
        }
    }

    private fun moonshineArtifacts(
        dir: File,
        repo: String,
        labelPrefix: String,
        sizes: List<Long>
    ): List<ModelArtifactSpec> = listOf(
        hfSpec(dir, "tokens.txt", "$labelPrefix tokens", 100_000L, sizes[4], repo),
        hfSpec(dir, "preprocess.onnx", "$labelPrefix preprocess", 2_000_000L, sizes[0], repo),
        hfSpec(dir, "encode.int8.onnx", "$labelPrefix encode", 8_000_000L, sizes[1], repo),
        hfSpec(dir, "uncached_decode.int8.onnx", "$labelPrefix decode A", 20_000_000L, sizes[2], repo),
        hfSpec(dir, "cached_decode.int8.onnx", "$labelPrefix decode B", 20_000_000L, sizes[3], repo)
    )

    private fun whisperArtifacts(
        dir: File,
        repo: String,
        prefix: String,
        encBytes: Long,
        decBytes: Long,
        tokBytes: Long
    ): List<ModelArtifactSpec> = listOf(
        hfSpec(dir, "$prefix-tokens.txt", "Whisper-$prefix tokens", 200_000L, tokBytes, repo),
        hfSpec(dir, "$prefix-encoder.int8.onnx", "Whisper-$prefix encoder", encBytes / 2, encBytes, repo),
        hfSpec(dir, "$prefix-decoder.int8.onnx", "Whisper-$prefix decoder", decBytes / 2, decBytes, repo)
    )

    private fun hfSpec(
        dir: File,
        fileName: String,
        label: String,
        minBytes: Long,
        expectedBytes: Long,
        repo: String
    ): ModelArtifactSpec = ModelArtifactSpec(
        label = label,
        targetFile = File(dir, fileName),
        minBytes = minBytes,
        expectedBytes = expectedBytes,
        urls = listOf("https://huggingface.co/csukuangfj/$repo/resolve/main/$fileName")
    )

    fun refreshState() {
        val current = _state.value
        _state.value = computeSnapshot(keepDownloadMeta = current.downloading, previous = current)
    }

    fun downloadAllOnDeviceModels() {
        downloadPack(OnDeviceAsrPackId.SENSEVOICE_SMALL)
    }

    fun downloadPack(pack: OnDeviceAsrPackId) {
        if (downloadJob?.isActive == true) return
        downloadJob = scope.launch {
            _state.update {
                it.copy(
                    downloading = true,
                    downloadingPackId = pack.id,
                    activeDownloadLabel = "Chuẩn bị tải ${pack.displayName}...",
                    progress = 0f,
                    lastError = null
                )
            }
            val vadSpec = ModelArtifactSpec(
                label = "Silero VAD v5 (2.1 MB)",
                targetFile = sileroVadFile(),
                minBytes = MIN_VAD_BYTES,
                expectedBytes = 2_204_103L,
                urls = listOf(SILERO_VAD_URL_PRIMARY, SILERO_VAD_URL_FALLBACK)
            )
            val specs = listOf(vadSpec) + packArtifacts(pack)
            val totalExpected = specs.sumOf { it.expectedBytes }.coerceAtLeast(1L)
            var completedBytes = 0L

            try {
                for (spec in specs) {
                    if (spec.targetFile.exists() && spec.targetFile.length() >= spec.minBytes) {
                        completedBytes += spec.expectedBytes
                        _state.update {
                            it.copy(progress = (completedBytes.toFloat() / totalExpected).coerceIn(0f, 1f))
                        }
                        continue
                    }
                    downloadSingleArtifact(spec, completedBytes, totalExpected)
                    completedBytes += spec.expectedBytes
                }
                _state.value = computeSnapshot().copy(
                    downloading = false,
                    downloadingPackId = null,
                    activeDownloadLabel = "",
                    progress = 1f,
                    lastError = null
                )
            } catch (_: CancellationException) {
                _state.value = computeSnapshot().copy(
                    downloading = false,
                    downloadingPackId = null,
                    activeDownloadLabel = "",
                    progress = 0f,
                    lastError = "Đã hủy tải ${pack.shortLabel}"
                )
            } catch (t: Throwable) {
                _state.value = computeSnapshot().copy(
                    downloading = false,
                    downloadingPackId = null,
                    activeDownloadLabel = "",
                    progress = 0f,
                    lastError = t.message ?: "Tải model thất bại"
                )
            }
        }
    }

    fun cancelDownload() {
        downloadJob?.cancel()
        downloadJob = null
    }

    fun downloadSpeakerPack() {
        launchArtifactBatch(
            packId = SPEAKER_PACK_ID,
            displayLabel = "CAM++ Phân vai đa nhân vật",
            specs = listOf(speakerArtifact())
        )
    }

    fun deleteSpeakerPack() {
        if (_state.value.downloadingPackId == SPEAKER_PACK_ID) cancelDownload()
        runCatching {
            val dir = File(rootDir, SPEAKER_PACK_ID)
            if (dir.exists()) dir.deleteRecursively()
        }
        synchronized(disabledLock) {
            if (disabledIds.remove(SPEAKER_PACK_ID)) persistDisabledIdsLocked()
        }
        _state.value = computeSnapshot()
    }

    fun downloadTranslatePack(pack: OnDeviceTranslatePackId) {
        launchArtifactBatch(
            packId = pack.id,
            displayLabel = pack.displayName,
            specs = translatePackArtifacts(pack)
        )
    }

    fun deleteTranslatePack(pack: OnDeviceTranslatePackId) {
        if (_state.value.downloadingPackId == pack.id) cancelDownload()
        runCatching {
            val dir = translatePackDir(pack)
            if (dir.exists()) dir.deleteRecursively()
        }
        synchronized(disabledLock) {
            if (disabledIds.remove(pack.id)) persistDisabledIdsLocked()
        }
        _state.value = computeSnapshot()
    }

    private fun launchArtifactBatch(
        packId: String,
        displayLabel: String,
        specs: List<ModelArtifactSpec>
    ) {
        if (downloadJob?.isActive == true) return
        downloadJob = scope.launch {
            _state.update {
                it.copy(
                    downloading = true,
                    downloadingPackId = packId,
                    activeDownloadLabel = "Chuẩn bị tải $displayLabel...",
                    progress = 0f,
                    lastError = null
                )
            }
            val totalExpected = specs.sumOf { it.expectedBytes }.coerceAtLeast(1L)
            var completedBytes = 0L
            try {
                for (spec in specs) {
                    if (spec.targetFile.exists() && spec.targetFile.length() >= spec.minBytes) {
                        completedBytes += spec.expectedBytes
                        _state.update {
                            it.copy(progress = (completedBytes.toFloat() / totalExpected).coerceIn(0f, 1f))
                        }
                        continue
                    }
                    downloadSingleArtifact(spec, completedBytes, totalExpected)
                    completedBytes += spec.expectedBytes
                }
                _state.value = computeSnapshot().copy(
                    downloading = false,
                    downloadingPackId = null,
                    activeDownloadLabel = "",
                    progress = 1f,
                    lastError = null
                )
            } catch (_: CancellationException) {
                _state.value = computeSnapshot().copy(
                    downloading = false,
                    downloadingPackId = null,
                    activeDownloadLabel = "",
                    progress = 0f,
                    lastError = "Đã hủy tải $displayLabel"
                )
            } catch (t: Throwable) {
                _state.value = computeSnapshot().copy(
                    downloading = false,
                    downloadingPackId = null,
                    activeDownloadLabel = "",
                    progress = 0f,
                    lastError = t.message ?: "Tải model thất bại"
                )
            }
        }
    }

    fun deletePack(pack: OnDeviceAsrPackId) {
        if (_state.value.downloadingPackId == pack.id) {
            cancelDownload()
        }
        runCatching {
            val dir = packDir(pack)
            if (dir.exists()) dir.deleteRecursively()
        }
        synchronized(disabledLock) {
            if (disabledIds.remove(pack.id)) persistDisabledIdsLocked()
        }
        _state.value = computeSnapshot()
    }

    fun deleteAllModels() {
        cancelDownload()
        runCatching {
            sileroVadFile().delete()
            File(sileroVadFile().absolutePath + ".part").delete()
            File(rootDir, SPEAKER_PACK_ID).let { if (it.exists()) it.deleteRecursively() }
            OnDeviceAsrPackId.entries.forEach { pack ->
                val dir = packDir(pack)
                if (dir.exists()) dir.deleteRecursively()
            }
            OnDeviceTranslatePackId.entries.forEach { pack ->
                val dir = translatePackDir(pack)
                if (dir.exists()) dir.deleteRecursively()
            }
        }
        synchronized(disabledLock) {
            disabledIds.clear()
            persistDisabledIdsLocked()
        }
        _state.value = computeSnapshot()
    }

    fun release() {
        cancelDownload()
        scope.cancel()
    }

    private suspend fun downloadSingleArtifact(
        spec: ModelArtifactSpec,
        baseCompletedBytes: Long,
        totalExpectedBytes: Long
    ) = withContext(Dispatchers.IO) {
        spec.targetFile.parentFile?.let { parent ->
            if (!parent.exists()) parent.mkdirs()
        }
        val partFile = File(spec.targetFile.parentFile, spec.targetFile.name + ".part")
        var lastError: Throwable? = null
        for (url in spec.urls) {
            try {
                val existingLen = if (partFile.exists()) partFile.length().coerceAtLeast(0L) else 0L
                val reqBuilder = Request.Builder().url(url).header("User-Agent", "QUANGLN-TV/Android")
                if (existingLen > 0L) {
                    reqBuilder.header("Range", "bytes=$existingLen-")
                }
                http.newCall(reqBuilder.build()).execute().use { resp ->
                    if (resp.code == 416) {
                        if (partFile.exists() && partFile.length() >= spec.minBytes) {
                            promotePartFile(partFile, spec.targetFile)
                            return@withContext
                        }
                    }
                    if (!resp.isSuccessful && resp.code != 206) {
                        error("HTTP ${resp.code} khi tải ${spec.label}")
                    }
                    val body = resp.body ?: error("Phản hồi rỗng khi tải ${spec.label}")
                    val append = resp.code == 206 && existingLen > 0L
                    var written = if (append) existingLen else 0L
                    val buf = ByteArray(64 * 1024)
                    var lastUiReport = 0L

                    body.byteStream().use { ins ->
                        FileOutputStream(partFile, append).use { fos ->
                            while (isActive) {
                                val read = ins.read(buf)
                                if (read < 0) break
                                fos.write(buf, 0, read)
                                written += read
                                val now = System.currentTimeMillis()
                                if (now - lastUiReport >= 180L) {
                                    lastUiReport = now
                                    val totalSoFar = baseCompletedBytes + written.coerceAtMost(spec.expectedBytes)
                                    val pct = (totalSoFar.toFloat() / totalExpectedBytes).coerceIn(0f, 0.99f)
                                    val mbDone = written / (1024f * 1024f)
                                    val mbTotal = spec.expectedBytes / (1024f * 1024f)
                                    _state.update {
                                        it.copy(
                                            downloading = true,
                                            activeDownloadLabel = "Đang tải ${spec.label} (%.1f/%.1f MB)".format(mbDone, mbTotal),
                                            progress = pct
                                        )
                                    }
                                }
                            }
                        }
                    }
                    if (!isActive) throw CancellationException("Cancelled")
                    if (partFile.length() < spec.minBytes) {
                        partFile.delete()
                        error("Tệp tải về chưa đầy đủ (${spec.label})")
                    }
                    promotePartFile(partFile, spec.targetFile)
                    return@withContext
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                lastError = t
            }
        }
        throw lastError ?: IllegalStateException("Không tải được ${spec.label}")
    }

    private fun promotePartFile(part: File, target: File) {
        if (target.exists()) target.delete()
        if (!part.renameTo(target)) {
            part.copyTo(target, overwrite = true)
            part.delete()
        }
    }

    private fun computeSnapshot(
        keepDownloadMeta: Boolean = false,
        previous: VietsubModelsUiState? = null
    ): VietsubModelsUiState = runCatching {
        val vadF = sileroVadFile()
        val vadReady = vadF.exists() && vadF.length() >= MIN_VAD_BYTES
        val installedIds = LinkedHashSet<String>()
        var totalBytes = if (vadF.exists()) vadF.length() else 0L

        for (pack in OnDeviceAsrPackId.entries) {
            val dir = packDir(pack)
            if (dir.exists()) {
                dir.listFiles()?.forEach { f ->
                    if (f.isFile && !f.name.endsWith(".part")) {
                        totalBytes += f.length()
                    }
                }
            }
            if (isPackReady(pack)) {
                installedIds.add(pack.id)
            }
        }

        val speakerF = speakerModelFile()
        val speakerReady = speakerF.exists() && speakerF.length() >= MIN_SPEAKER_BYTES
        if (speakerF.exists()) totalBytes += speakerF.length()

        val installedTranslateIds = LinkedHashSet<String>()
        for (pack in OnDeviceTranslatePackId.entries) {
            val dir = translatePackDir(pack)
            if (dir.exists()) {
                dir.listFiles()?.forEach { f ->
                    if (f.isFile && !f.name.endsWith(".part")) {
                        totalBytes += f.length()
                    }
                }
            }
            if (isTranslatePackReady(pack)) {
                installedTranslateIds.add(pack.id)
            }
        }

        val svReady = OnDeviceAsrPackId.SENSEVOICE_SMALL.id in installedIds
        val disabledSnap = synchronized(disabledLock) { disabledIds.toSet() }
        val cur = if (keepDownloadMeta) previous else null
        VietsubModelsUiState(
            vadReady = vadReady,
            senseVoiceReady = svReady,
            downloading = cur?.downloading ?: false,
            activeDownloadLabel = cur?.activeDownloadLabel ?: "",
            progress = cur?.progress ?: 0f,
            totalInstalledMb = totalBytes / (1024f * 1024f),
            isLowRamDevice = isLowRamDevice,
            ramTotalMb = ramTotalMb,
            lastError = cur?.lastError,
            installedPackIds = installedIds,
            downloadingPackId = cur?.downloadingPackId,
            speakerDiarizationReady = speakerReady,
            installedTranslatePackIds = installedTranslateIds,
            disabledPackIds = disabledSnap
        )
    }.getOrElse {
        VietsubModelsUiState(
            isLowRamDevice = isLowRamDevice,
            ramTotalMb = ramTotalMb
        )
    }

    companion object {
        const val VAD_PACK_ID = "silero_vad"
        const val SPEAKER_PACK_ID = "speaker_campplus"
        private const val SPEAKER_FILE_NAME = "3dspeaker_speech_campplus_sv_zh_en_16k-common_advanced.onnx"
        private const val MIN_SPEAKER_BYTES = 15_000_000L
        private const val MIN_VAD_BYTES = 500_000L
        private const val MIN_TOKENS_BYTES = 100_000L
        private const val MIN_SENSEVOICE_BYTES = 100_000_000L

        private const val SILERO_VAD_URL_PRIMARY =
            "https://raw.githubusercontent.com/snakers4/silero-vad/master/src/silero_vad/data/silero_vad.onnx"
        private const val SILERO_VAD_URL_FALLBACK =
            "https://github.com/snakers4/silero-vad/raw/master/src/silero_vad/data/silero_vad.onnx"
        private const val SENSEVOICE_MODEL_URL =
            "https://huggingface.co/csukuangfj/sherpa-onnx-sense-voice-zh-en-ja-ko-yue-2024-07-17/resolve/main/model.int8.onnx"
        private const val SENSEVOICE_TOKENS_URL =
            "https://huggingface.co/csukuangfj/sherpa-onnx-sense-voice-zh-en-ja-ko-yue-2024-07-17/resolve/main/tokens.txt"
    }
}
