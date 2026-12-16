package com.quangln.tv.core.player

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.view.PixelCopy
import android.view.SurfaceView
import com.quangln.tv.core.data.Channel
import com.quangln.tv.core.data.DiagnosticLog
import com.quangln.tv.core.data.DvrRecord
import com.quangln.tv.core.data.ChannelHealth
import com.quangln.tv.core.data.LogLevel
import com.quangln.tv.core.data.SnapshotItem
import com.quangln.tv.core.data.UpscaleMode
import com.quangln.tv.core.data.VideoQualityCap
import com.quangln.tv.core.network.NetworkProfile
import com.quangln.tv.core.network.SmartStreamRouter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.net.URI
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

enum class MultiViewLayout(val slotCount: Int, val label: String) {
    SINGLE(1, "1 Ô"),
    SPLIT_2(2, "2 Ô"),
    FOCUS_3(3, "1+2 Ô"),
    QUAD_4(4, "4 Ô (2×2)")
}

data class MultiWindowUiState(
    val layout: MultiViewLayout = MultiViewLayout.SINGLE,
    val activeAudioSlot: Int = 0,
    val isAudioOnly: Boolean = false,
    val slotStates: List<SlotPlaybackState> = emptyList()
)

class MultiWindowPlayerCoordinator(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
    private val dvrHttpClient = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private var logCounter = 0L
    private val _logs = MutableStateFlow<List<DiagnosticLog>>(emptyList())
    val logs: StateFlow<List<DiagnosticLog>> = _logs.asStateFlow()

    val router = SmartStreamRouter()
    var onUpscaleAutoDowngraded: ((UpscaleMode, String) -> Unit)? = null
    var onStreamHealthReported: ((channelId: String, health: ChannelHealth, latencyMs: Int) -> Unit)? = null

    val controllers: List<TvPlayerController> = (0 until 4).map { idx ->
        TvPlayerController(
            context = context,
            slotIndex = idx,
            router = router,
            onLog = { level, message -> appendLog(level, message) },
            onUpscaleAutoDowngraded = { nextMode, msg ->
                onUpscaleAutoDowngraded?.invoke(nextMode, msg)
            },
            onStreamHealthReported = { channelId, health, latencyMs ->
                onStreamHealthReported?.invoke(channelId, health, latencyMs)
            }
        )
    }

    private val _uiState = MutableStateFlow(
        MultiWindowUiState(
            layout = MultiViewLayout.SINGLE,
            activeAudioSlot = 0,
            slotStates = controllers.map { it.state.value }
        )
    )
    val uiState: StateFlow<MultiWindowUiState> = _uiState.asStateFlow()

    private val dvrJobs = mutableMapOf<Int, Job>()
    private val activeChannels = arrayOfNulls<Channel>(4)

    init {
        controllers.forEachIndexed { idx, ctrl ->
            scope.launch {
                ctrl.state.collect { slotState ->
                    _uiState.update { current ->
                        val updatedList = current.slotStates.toMutableList()
                        if (idx < updatedList.size) {
                            updatedList[idx] = slotState
                        }
                        current.copy(slotStates = updatedList)
                    }
                }
            }
        }
        appendLog(LogLevel.OK, "[Media3] Khởi tạo 4-Slot MultiWindowPlayerCoordinator (ExoPlayer 1.5.1).")
    }

    fun appendLog(level: LogLevel, message: String) {
        val entry = DiagnosticLog(
            id = ++logCounter,
            timestamp = timeFormat.format(Date()),
            level = level,
            message = message
        )
        _logs.update { list -> (listOf(entry) + list).take(80) }
    }

    fun updatePlayerSettings(
        failFastSec: Int,
        hwDecode: Boolean,
        autoFrameRate50Hz: Boolean = true,
        dataSaver5g: Boolean = false,
        isCellular: Boolean = false,
        upscaleMode: UpscaleMode = UpscaleMode.CAS,
        upscaleIsAuto: Boolean = false,
        upscaleAuto720pOnly: Boolean = true,
        upscaleSharpness: Float = 0.65f,
        qualityCap: VideoQualityCap? = null
    ) {
        controllers.forEach {
            it.updateSettings(
                failFastSec = failFastSec,
                hwDecode = hwDecode,
                autoFrameRate = autoFrameRate50Hz,
                dataSaverOn5g = dataSaver5g,
                isCellular = isCellular,
                upscaleMode = upscaleMode,
                upscaleIsAuto = upscaleIsAuto,
                upscaleAuto720pOnly = upscaleAuto720pOnly,
                upscaleSharpness = upscaleSharpness,
                qualityCap = qualityCap
            )
        }
    }

    fun prewarmNeighborStreams(urls: List<String>) {
        controllers.firstOrNull()?.prewarmUrls(urls)
    }

    fun setLayout(layout: MultiViewLayout, fallbackChannels: List<Channel>) {
        val safeAudioSlot = _uiState.value.activeAudioSlot.coerceIn(0, layout.slotCount - 1)
        _uiState.update { it.copy(layout = layout, activeAudioSlot = safeAudioSlot) }

        controllers.forEachIndexed { idx, ctrl ->
            if (idx < layout.slotCount) {
                ctrl.setVolume(if (idx == safeAudioSlot) 1f else 0f)
                val assigned = activeChannels[idx] ?: fallbackChannels.getOrNull(idx % fallbackChannels.size.coerceAtLeast(1))
                if (assigned != null && ctrl.state.value.channel?.id != assigned.id) {
                    activeChannels[idx] = assigned
                    ctrl.playChannel(assigned, 0)
                } else if (assigned != null) {
                    ctrl.setSlotActive(true)
                    ctrl.setPaused(false)
                }
            } else {
                ctrl.setVolume(0f)
                ctrl.setSlotActive(false)
            }
        }
        appendLog(LogLevel.INFO, "[Multi-View] Chuyển bố cục: ${layout.label} (Âm thanh: Ô ${safeAudioSlot + 1})")
    }

    fun focusAudioOn(slotIndex: Int) {
        val safeIdx = slotIndex.coerceIn(0, _uiState.value.layout.slotCount - 1)
        _uiState.update { it.copy(activeAudioSlot = safeIdx) }
        controllers.forEachIndexed { idx, ctrl ->
            ctrl.setVolume(if (idx == safeIdx) 1f else 0f)
        }
        val chName = controllers[safeIdx].state.value.channel?.name ?: "Ô ${safeIdx + 1}"
        appendLog(LogLevel.INFO, "[Audio Focus] Chuyển âm thanh sang Ô ${safeIdx + 1} ($chName)")
    }

    fun assignChannelToSlot(
        slotIndex: Int,
        channel: Channel,
        networkProfile: NetworkProfile = NetworkProfile(),
        smartEnabled: Boolean = true,
        dataSaver5g: Boolean = false
    ) {
        val idx = slotIndex.coerceIn(0, 3)
        activeChannels[idx] = channel
        if (idx < _uiState.value.layout.slotCount) {
            controllers[idx].setVolume(if (idx == _uiState.value.activeAudioSlot) 1f else 0f)
            controllers[idx].playChannelSmart(channel, networkProfile, smartEnabled, dataSaver5g)
        }
    }

    fun handleNetworkProfileChanged(
        newProfile: NetworkProfile,
        smartEnabled: Boolean,
        dataSaver5g: Boolean
    ): Boolean {
        var switched = false
        controllers.forEachIndexed { idx, ctrl ->
            if (idx < _uiState.value.layout.slotCount) {
                if (ctrl.onNetworkProfileChanged(newProfile, smartEnabled, dataSaver5g)) {
                    switched = true
                }
            }
        }
        return switched
    }

    fun playInActiveSlot(
        channel: Channel,
        networkProfile: NetworkProfile = NetworkProfile(),
        smartEnabled: Boolean = true,
        dataSaver5g: Boolean = false
    ) {
        val slot = _uiState.value.activeAudioSlot
        assignChannelToSlot(slot, channel, networkProfile, smartEnabled, dataSaver5g)
    }

    fun setAudioOnly(enabled: Boolean) {
        _uiState.update { it.copy(isAudioOnly = enabled) }
        controllers.forEach { it.setAudioOnly(enabled) }
        appendLog(
            LogLevel.INFO,
            if (enabled) "[Audio-Only] Đã tắt luồng Video (TRACK_TYPE_VIDEO), giữ âm thanh nền."
            else "[Audio-Only] Đã bật lại hiển thị Video."
        )
    }

    fun pauseAll() {
        controllers.forEachIndexed { idx, ctrl ->
            if (idx < _uiState.value.layout.slotCount) {
                ctrl.setPaused(true)
            }
        }
    }

    fun toggleDvrRecording(slotIndex: Int, onSaved: (DvrRecord) -> Unit) {
        val existing = dvrJobs[slotIndex]
        if (existing != null) {
            existing.cancel()
            dvrJobs.remove(slotIndex)
            return
        }

        val ctrl = controllers.getOrNull(slotIndex) ?: return
        val slotState = ctrl.state.value
        val ch = slotState.channel ?: return
        val stream = slotState.activeStream ?: return
        if (stream.type.equals("youtube", ignoreCase = true)) {
            appendLog(LogLevel.WARN, "[DVR] Không hỗ trợ ghi luồng YouTube trực tiếp, hãy chuyển sang nguồn HLS.")
            return
        }

        val dvrDir = File(context.filesDir, "dvr").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        val outFile = File(dvrDir, "${ch.id}_$stamp.ts")
        ctrl.updateRecordingStatus(true, 0)
        appendLog(LogLevel.OK, "[DVR] Bắt đầu ghi hình ${ch.name} → ${outFile.name}")

        val job = scope.launch(Dispatchers.IO) {
            val startMs = System.currentTimeMillis()
            val downloadedSegments = HashSet<String>()
            var totalBytes = 0L

            val tickerJob = launch {
                while (isActive) {
                    val sec = ((System.currentTimeMillis() - startMs) / 1000).toInt()
                    withContext(Dispatchers.Main) {
                        ctrl.updateRecordingStatus(true, sec)
                    }
                    delay(1000)
                }
            }

            try {
                FileOutputStream(outFile).use { fos ->
                    while (isActive) {
                        val reqBuilder = Request.Builder().url(stream.url)
                        stream.headers.forEach { (k, v) -> reqBuilder.header(k, v) }
                        val mediaPlaylistUrl = resolveMediaPlaylistUrl(stream.url, stream.headers) ?: stream.url
                        val segReq = Request.Builder().url(mediaPlaylistUrl).apply {
                            stream.headers.forEach { (k, v) -> header(k, v) }
                        }.build()

                        val playlistText = dvrHttpClient.newCall(segReq).execute().use { resp ->
                            if (resp.isSuccessful) resp.body?.string().orEmpty() else ""
                        }

                        val segments = playlistText.lineSequence()
                            .map { it.trim() }
                            .filter { it.isNotEmpty() && !it.startsWith("#") }
                            .map { resolveRelativeUrl(mediaPlaylistUrl, it) }
                            .toList()

                        for (segUrl in segments) {
                            if (!isActive) break
                            if (segUrl in downloadedSegments) continue
                            downloadedSegments.add(segUrl)
                            val dlReq = Request.Builder().url(segUrl).apply {
                                stream.headers.forEach { (k, v) -> header(k, v) }
                            }.build()
                            dvrHttpClient.newCall(dlReq).execute().use { sResp ->
                                if (sResp.isSuccessful) {
                                    val bytes = sResp.body?.bytes()
                                    if (bytes != null && bytes.isNotEmpty()) {
                                        fos.write(bytes)
                                        totalBytes += bytes.size
                                    }
                                }
                            }
                        }
                        delay(2000)
                    }
                }
            } catch (_: Exception) {
                // Cancellation or stream hiccup ends recording cleanly
            } finally {
                tickerJob.cancel()
                val durSec = ((System.currentTimeMillis() - startMs) / 1000).toInt().coerceAtLeast(1)
                val finalSize = if (outFile.exists()) outFile.length() else totalBytes
                withContext(Dispatchers.Main) {
                    ctrl.updateRecordingStatus(false, 0)
                    dvrJobs.remove(slotIndex)
                    val record = DvrRecord(
                        id = "dvr_$stamp",
                        channelId = ch.id,
                        channelName = ch.name,
                        title = "${ch.name} (${SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())})",
                        filePath = outFile.absolutePath,
                        durationSec = durSec,
                        sizeBytes = finalSize,
                        createdAt = SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()).format(Date())
                    )
                    onSaved(record)
                    appendLog(LogLevel.OK, "[DVR] Đã lưu bản ghi ${ch.name} (${durSec}s • ${finalSize / 1024} KB)")
                }
            }
        }
        dvrJobs[slotIndex] = job
    }

    private fun resolveMediaPlaylistUrl(url: String, headers: Map<String, String>): String? {
        val req = Request.Builder().url(url).apply {
            headers.forEach { (k, v) -> header(k, v) }
        }.build()
        return runCatching {
            dvrHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body?.string().orEmpty()
                if ("#EXT-X-STREAM-INF" !in body) return@use url
                val variant = body.lineSequence()
                    .map { it.trim() }
                    .firstOrNull { it.isNotEmpty() && !it.startsWith("#") }
                variant?.let { resolveRelativeUrl(url, it) }
            }
        }.getOrNull()
    }

    private fun resolveRelativeUrl(base: String, relative: String): String {
        return runCatching { URI(base).resolve(relative).toString() }.getOrDefault(relative)
    }

    suspend fun captureSnapshot(
        surfaceView: SurfaceView?,
        channel: Channel,
        programTitle: String
    ): SnapshotItem? {
        if (surfaceView == null || !surfaceView.holder.surface.isValid || surfaceView.width <= 0 || surfaceView.height <= 0) {
            appendLog(LogLevel.WARN, "[Snapshot] Khung hình video chưa sẵn sàng để chụp PixelCopy.")
            return null
        }

        val bitmap = Bitmap.createBitmap(
            surfaceView.width.coerceAtMost(1280),
            surfaceView.height.coerceAtMost(720),
            Bitmap.Config.ARGB_8888
        )

        val copyOk = suspendCancellableCoroutine { cont ->
            PixelCopy.request(
                surfaceView,
                bitmap,
                { result -> cont.resume(result == PixelCopy.SUCCESS) },
                Handler(Looper.getMainLooper())
            )
        }

        if (!copyOk) {
            bitmap.recycle()
            appendLog(LogLevel.ERROR, "[Snapshot] PixelCopy thất bại khi chụp khung hình ${channel.name}.")
            return null
        }

        return withContext(Dispatchers.IO) {
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
            val fileName = "QUANGLN_${channel.id}_$stamp.png"
            val savedPathOrUri = saveBitmapToMediaStore(bitmap, fileName)
            bitmap.recycle()
            if (savedPathOrUri != null) {
                appendLog(LogLevel.OK, "[Snapshot] Đã lưu ảnh PNG ($fileName) vào thư viện Ảnh.")
                SnapshotItem(
                    id = "snap_$stamp",
                    channelId = channel.id,
                    channelName = channel.name,
                    programTitle = programTitle,
                    filePathOrUri = savedPathOrUri,
                    createdAt = SimpleDateFormat("HH:mm:ss dd/MM", Locale.getDefault()).format(Date())
                )
            } else {
                null
            }
        }
    }

    private fun saveBitmapToMediaStore(bitmap: Bitmap, fileName: String): String? {
        return runCatching {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/QUANGLN_TV")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return null
            resolver.openOutputStream(uri)?.use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            uri.toString()
        }.getOrElse {
            // Fallback to internal filesDir if MediaStore rejects
            runCatching {
                val snapDir = File(context.filesDir, "snapshots").apply { mkdirs() }
                val file = File(snapDir, fileName)
                FileOutputStream(file).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                file.absolutePath
            }.getOrNull()
        }
    }

    fun release() {
        dvrJobs.values.forEach { it.cancel() }
        dvrJobs.clear()
        controllers.forEach { it.release() }
        scope.cancel()
    }
}
