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

data class DubbingVoicesUiState(
    val installedPackIds: Set<String> = emptySet(),
    val downloadingPackId: String? = null,
    val downloadLabel: String = "",
    val progress: Float = 0f,
    val totalInstalledMb: Float = 0f,
    val isLowRamDevice: Boolean = false,
    val ramTotalMb: Long = 0L,
    val lastError: String? = null,
    val disabledPackIds: Set<String> = emptySet()
) {
    val enabledPackIds: Set<String>
        get() = installedPackIds - disabledPackIds

    val hasAnyVoiceInstalled: Boolean
        get() = enabledPackIds.isNotEmpty()

    fun isPackEnabled(packId: String): Boolean =
        packId in installedPackIds && packId !in disabledPackIds
}

/**
 * Manages on-demand downloading (with HTTP Range resume), validation, and deletion of
 * Vietnamese Piper/VITS ONNX voice packs inside filesDir/vietsub_voices.
 * Uses the same NPE-safe initialization pattern as VietsubModelManager.
 */
class DubbingVoiceManager internal constructor(
    private val rootDirProvider: () -> File,
    private val totalRamMbProvider: () -> Long
) {
    constructor(context: Context) : this(
        rootDirProvider = {
            val appCtx = context.applicationContext ?: context
            File(appCtx.filesDir, "vietsub_voices")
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

    val isLowRamDevice: Boolean
        get() = ramTotalMb in 1L..3_200L

    private val disabledLock = Any()
    private fun disabledVoicesFile(): File = File(rootDir, "disabled_voices.txt")
    private val disabledIds: MutableSet<String> = loadDisabledIds()

    private val _state = MutableStateFlow(computeSnapshot(keepDownloadMeta = false, previous = null))
    val state: StateFlow<DubbingVoicesUiState> = _state.asStateFlow()

    private var downloadJob: Job? = null

    private fun loadDisabledIds(): MutableSet<String> = runCatching {
        val f = disabledVoicesFile()
        if (!f.exists()) return@runCatching LinkedHashSet()
        f.readLines(Charsets.UTF_8)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toCollection(LinkedHashSet())
    }.getOrDefault(LinkedHashSet())

    private fun persistDisabledIdsLocked() {
        runCatching {
            val f = disabledVoicesFile()
            f.parentFile?.let { if (!it.exists()) it.mkdirs() }
            if (disabledIds.isEmpty()) {
                if (f.exists()) f.delete()
            } else {
                f.writeText(disabledIds.joinToString("\n"), Charsets.UTF_8)
            }
        }
    }

    fun isPackEnabled(packId: String): Boolean = synchronized(disabledLock) {
        packId !in disabledIds
    }

    fun setPackEnabled(packId: String, enabled: Boolean) {
        synchronized(disabledLock) {
            if (enabled) disabledIds.remove(packId) else disabledIds.add(packId)
            persistDisabledIdsLocked()
        }
        val cur = _state.value
        _state.value = computeSnapshot(keepDownloadMeta = cur.downloadingPackId != null, previous = cur)
    }

    fun packDir(packId: String): File = File(rootDir, packId)
    fun onnxFile(packId: String): File = File(packDir(packId), "model.onnx")
    fun configFile(packId: String): File = File(packDir(packId), "config.json")

    fun isPackInstalled(packId: String): Boolean = runCatching {
        val pack = DubbingVoiceCatalog.findPack(packId) ?: return false
        val onnx = onnxFile(packId)
        val cfg = configFile(packId)
        onnx.exists() && onnx.length() >= pack.minBytes && cfg.exists() && cfg.length() >= 1_000L
    }.getOrDefault(false)

    fun refreshState() {
        val cur = _state.value
        _state.value = computeSnapshot(keepDownloadMeta = cur.downloadingPackId != null, previous = cur)
    }

    fun downloadPack(packId: String) {
        val pack = DubbingVoiceCatalog.findPack(packId) ?: return
        if (downloadJob?.isActive == true) return
        downloadJob = scope.launch {
            _state.update {
                it.copy(
                    downloadingPackId = pack.packId,
                    downloadLabel = "Chuẩn bị tải ${pack.displayName}...",
                    progress = 0f,
                    lastError = null
                )
            }
            try {
                val cfgTarget = configFile(pack.packId)
                val onnxTarget = onnxFile(pack.packId)
                if (!cfgTarget.exists() || cfgTarget.length() < 1_000L) {
                    downloadSingleFile(
                        url = pack.configUrl,
                        targetFile = cfgTarget,
                        minBytes = 1_000L,
                        label = "cấu hình ${pack.displayName}",
                        expectedBytes = 4_000L,
                        packId = pack.packId,
                        reportProgress = false
                    )
                }
                if (!onnxTarget.exists() || onnxTarget.length() < pack.minBytes) {
                    val estBytes = (pack.sizeMb * 1024f * 1024f).toLong().coerceAtLeast(pack.minBytes)
                    downloadSingleFile(
                        url = pack.onnxUrl,
                        targetFile = onnxTarget,
                        minBytes = pack.minBytes,
                        label = pack.displayName,
                        expectedBytes = estBytes,
                        packId = pack.packId,
                        reportProgress = true
                    )
                }
                _state.value = computeSnapshot(keepDownloadMeta = false, previous = null)
            } catch (_: CancellationException) {
                _state.value = computeSnapshot(keepDownloadMeta = false, previous = null).copy(
                    lastError = "Đã hủy tải ${pack.displayName}"
                )
            } catch (t: Throwable) {
                _state.value = computeSnapshot(keepDownloadMeta = false, previous = null).copy(
                    lastError = t.message ?: "Tải gói giọng thất bại"
                )
            }
        }
    }

    fun cancelDownload() {
        downloadJob?.cancel()
        downloadJob = null
    }

    fun deletePack(packId: String) {
        if (_state.value.downloadingPackId == packId) {
            cancelDownload()
        }
        runCatching {
            packDir(packId).deleteRecursively()
        }
        synchronized(disabledLock) {
            if (disabledIds.remove(packId)) persistDisabledIdsLocked()
        }
        _state.value = computeSnapshot(keepDownloadMeta = false, previous = null)
    }

    fun release() {
        cancelDownload()
        scope.cancel()
    }

    private suspend fun downloadSingleFile(
        url: String,
        targetFile: File,
        minBytes: Long,
        label: String,
        expectedBytes: Long,
        packId: String,
        reportProgress: Boolean
    ) = withContext(Dispatchers.IO) {
        targetFile.parentFile?.let { parent ->
            if (!parent.exists()) parent.mkdirs()
        }
        val partFile = File(targetFile.parentFile, targetFile.name + ".part")
        val existingLen = if (partFile.exists()) partFile.length().coerceAtLeast(0L) else 0L
        val reqBuilder = Request.Builder().url(url).header("User-Agent", "QUANGLN-TV/Android")
        if (existingLen > 0L) {
            reqBuilder.header("Range", "bytes=$existingLen-")
        }
        http.newCall(reqBuilder.build()).execute().use { resp ->
            if (resp.code == 416 && partFile.exists() && partFile.length() >= minBytes) {
                promotePartFile(partFile, targetFile)
                return@withContext
            }
            if (!resp.isSuccessful && resp.code != 206) {
                error("HTTP ${resp.code} khi tải $label")
            }
            val body = resp.body ?: error("Phản hồi rỗng khi tải $label")
            val contentLen = body.contentLength().takeIf { it > 0L }
            val append = resp.code == 206 && existingLen > 0L
            val totalExpected = if (append && contentLen != null) {
                existingLen + contentLen
            } else {
                contentLen ?: expectedBytes
            }.coerceAtLeast(1L)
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
                        if (reportProgress) {
                            val now = System.currentTimeMillis()
                            if (now - lastUiReport >= 160L) {
                                lastUiReport = now
                                val pct = (written.toFloat() / totalExpected.toFloat()).coerceIn(0f, 0.99f)
                                val mbDone = written / (1024f * 1024f)
                                val mbTotal = totalExpected / (1024f * 1024f)
                                _state.update {
                                    it.copy(
                                        downloadingPackId = packId,
                                        downloadLabel = "Đang tải $label (%.1f/%.1f MB)".format(mbDone, mbTotal),
                                        progress = pct
                                    )
                                }
                            }
                        }
                    }
                }
            }
            if (!isActive) throw CancellationException("Cancelled")
            if (partFile.length() < minBytes) {
                partFile.delete()
                error("Tệp tải về chưa đầy đủ ($label)")
            }
            promotePartFile(partFile, targetFile)
        }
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
        previous: DubbingVoicesUiState? = null
    ): DubbingVoicesUiState = runCatching {
        val installed = LinkedHashSet<String>()
        var totalBytes = 0L
        for (pack in DubbingVoiceCatalog.packs) {
            val onnx = onnxFile(pack.packId)
            val cfg = configFile(pack.packId)
            if (onnx.exists() && onnx.length() >= pack.minBytes && cfg.exists() && cfg.length() >= 1_000L) {
                installed.add(pack.packId)
                totalBytes += onnx.length() + cfg.length()
            }
        }
        val cur = if (keepDownloadMeta) previous else null
        val disabledSnap = synchronized(disabledLock) { disabledIds.toSet() }
        DubbingVoicesUiState(
            installedPackIds = installed,
            downloadingPackId = cur?.downloadingPackId,
            downloadLabel = cur?.downloadLabel ?: "",
            progress = cur?.progress ?: 0f,
            totalInstalledMb = totalBytes / (1024f * 1024f),
            isLowRamDevice = isLowRamDevice,
            ramTotalMb = ramTotalMb,
            lastError = cur?.lastError,
            disabledPackIds = disabledSnap
        )
    }.getOrElse {
        DubbingVoicesUiState(
            isLowRamDevice = isLowRamDevice,
            ramTotalMb = ramTotalMb
        )
    }
}
