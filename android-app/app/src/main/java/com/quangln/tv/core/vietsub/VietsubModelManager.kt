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

data class VietsubModelsUiState(
    val vadReady: Boolean = false,
    val senseVoiceReady: Boolean = false,
    val downloading: Boolean = false,
    val activeDownloadLabel: String = "",
    val progress: Float = 0f,
    val totalInstalledMb: Float = 0f,
    val isLowRamDevice: Boolean = false,
    val ramTotalMb: Long = 0L,
    val lastError: String? = null
) {
    val fullOfflineAsrReady: Boolean
        get() = vadReady && senseVoiceReady
}

private data class ModelArtifactSpec(
    val label: String,
    val targetFile: File,
    val minBytes: Long,
    val expectedBytes: Long,
    val urls: List<String>
)

/**
 * Manages on-demand downloading, HTTP Range resume, validation, and deletion of zero-API-key ONNX models
 * (Silero VAD v5 ~2.1 MB + SenseVoice-Small Int8 ~228 MB) stored in app internal filesDir.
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

    private val senseVoiceDir: File
        get() = File(rootDir, "sensevoice_small_int8")

    private val ramTotalMb: Long by lazy {
        runCatching { totalRamMbProvider() }.getOrDefault(0L)
    }

    private val isLowRamDevice: Boolean
        get() = ramTotalMb in 1L..3_200L

    private val _state = MutableStateFlow(computeSnapshot(keepDownloadMeta = false, previous = null))
    val state: StateFlow<VietsubModelsUiState> = _state.asStateFlow()

    private var downloadJob: Job? = null

    fun sileroVadFile(): File = File(rootDir, "silero_vad.onnx")
    fun senseVoiceModelFile(): File = File(senseVoiceDir, "model.int8.onnx")
    fun senseVoiceTokensFile(): File = File(senseVoiceDir, "tokens.txt")

    fun refreshState() {
        val current = _state.value
        _state.value = computeSnapshot(keepDownloadMeta = current.downloading, previous = current)
    }

    fun downloadAllOnDeviceModels() {
        if (downloadJob?.isActive == true) return
        downloadJob = scope.launch {
            _state.update {
                it.copy(
                    downloading = true,
                    activeDownloadLabel = "Chuẩn bị tải gói AI Offline...",
                    progress = 0f,
                    lastError = null
                )
            }
            val specs = listOf(
                ModelArtifactSpec(
                    label = "Silero VAD v5 (2.1 MB)",
                    targetFile = sileroVadFile(),
                    minBytes = MIN_VAD_BYTES,
                    expectedBytes = 2_204_103L,
                    urls = listOf(SILERO_VAD_URL_PRIMARY, SILERO_VAD_URL_FALLBACK)
                ),
                ModelArtifactSpec(
                    label = "SenseVoice tokens.txt",
                    targetFile = senseVoiceTokensFile(),
                    minBytes = MIN_TOKENS_BYTES,
                    expectedBytes = 315_894L,
                    urls = listOf(SENSEVOICE_TOKENS_URL)
                ),
                ModelArtifactSpec(
                    label = "SenseVoice-Small Int8 (228 MB)",
                    targetFile = senseVoiceModelFile(),
                    minBytes = MIN_SENSEVOICE_BYTES,
                    expectedBytes = 239_233_841L,
                    urls = listOf(SENSEVOICE_MODEL_URL)
                )
            )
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
                    activeDownloadLabel = "",
                    progress = 1f,
                    lastError = null
                )
            } catch (_: CancellationException) {
                _state.value = computeSnapshot().copy(
                    downloading = false,
                    activeDownloadLabel = "",
                    progress = 0f,
                    lastError = "Đã hủy tải gói AI"
                )
            } catch (t: Throwable) {
                _state.value = computeSnapshot().copy(
                    downloading = false,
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

    fun deleteAllModels() {
        cancelDownload()
        runCatching {
            sileroVadFile().delete()
            File(sileroVadFile().absolutePath + ".part").delete()
            senseVoiceModelFile().delete()
            File(senseVoiceModelFile().absolutePath + ".part").delete()
            senseVoiceTokensFile().delete()
            File(senseVoiceTokensFile().absolutePath + ".part").delete()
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
                        // Range already satisfied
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
        val svModelF = senseVoiceModelFile()
        val svTokF = senseVoiceTokensFile()
        val vadReady = vadF.exists() && vadF.length() >= MIN_VAD_BYTES
        val svReady = svModelF.exists() && svModelF.length() >= MIN_SENSEVOICE_BYTES &&
            svTokF.exists() && svTokF.length() >= MIN_TOKENS_BYTES
        val totalBytes = (if (vadReady) vadF.length() else 0L) +
            (if (svModelF.exists()) svModelF.length() else 0L) +
            (if (svTokF.exists()) svTokF.length() else 0L)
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
            lastError = cur?.lastError
        )
    }.getOrElse {
        VietsubModelsUiState(
            isLowRamDevice = isLowRamDevice,
            ramTotalMb = ramTotalMb
        )
    }

    companion object {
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
