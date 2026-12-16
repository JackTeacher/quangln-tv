package com.quangln.tv.core.player

import android.app.ActivityManager
import android.content.Context
import android.hardware.display.DisplayManager
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.opengl.GLES20
import android.os.Build
import android.os.PowerManager
import android.view.Display
import com.quangln.tv.core.data.UpscaleMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class DeviceUpscaleProfile(
    val recommendedMode: UpscaleMode = UpscaleMode.CAS,
    val displayWidth: Int = 1920,
    val displayHeight: Int = 1080,
    val is4kDisplay: Boolean = false,
    val totalRamMb: Int = 0,
    val isLowRam: Boolean = false,
    val cpuCores: Int = 4,
    val gpuRenderer: String = "Đang nhận diện...",
    val gpuTier: Int = 2,
    val maxTextureSize: Int = 4096,
    val isPowerSave: Boolean = false,
    val thermalStatus: Int = 0,
    val reason: String = "Đang phân tích cấu hình thiết bị..."
) {
    val displayLabel: String
        get() = when {
            is4kDisplay -> "4K 2160p"
            max(displayWidth, displayHeight) >= 1920 -> "Full HD 1080p"
            else -> "HD ${min(displayWidth, displayHeight)}p"
        }

    val ramLabel: String
        get() = if (totalRamMb <= 0) "RAM ?" else String.format(Locale.US, "%.1f GB RAM", totalRamMb / 1024f)

    val gpuShortName: String
        get() {
            val cleaned = gpuRenderer
                .replace("OpenGL ES", "", ignoreCase = true)
                .replace("Mali-", "Mali ")
                .replace("(TM)", "", ignoreCase = true)
                .replace("(R)", "", ignoreCase = true)
                .trim()
            return if (cleaned.length <= 24) cleaned else cleaned.take(22) + "…"
        }

    val summaryLine: String
        get() = "$displayLabel • $ramLabel • $gpuShortName"
}

/**
 * Inspects real Display mode (4K vs 1080p), RAM capacity, CPU cores, OpenGL GPU renderer/texture limits,
 * and Battery Saver / Thermal throttling status to select the optimal real-time GPU upscale tier.
 */
class DeviceUpscaleProfiler(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val _profile = MutableStateFlow(DeviceUpscaleProfile())
    val profile: StateFlow<DeviceUpscaleProfile> = _profile.asStateFlow()

    @Volatile
    private var cachedGlInfo: GlHardwareInfo? = null

    private var thermalListener: Any? = null

    init {
        registerThermalListenerIfSupported()
        refreshNow()
    }

    fun refreshNow() {
        scope.launch {
            _profile.value = evaluateHardware()
        }
    }

    fun release() {
        unregisterThermalListenerIfSupported()
        scope.cancel()
    }

    private fun registerThermalListenerIfSupported() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
        val listener = PowerManager.OnThermalStatusChangedListener {
            refreshNow()
        }
        runCatching {
            pm.addThermalStatusListener(listener)
            thermalListener = listener
        }
    }

    private fun unregisterThermalListenerIfSupported() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        val listener = thermalListener as? PowerManager.OnThermalStatusChangedListener ?: return
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
        runCatching { pm.removeThermalStatusListener(listener) }
        thermalListener = null
    }

    private fun evaluateHardware(): DeviceUpscaleProfile {
        val (dispW, dispH, is4k) = inspectDisplay()
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        val totalRamMb = if (am != null) {
            am.getMemoryInfo(memInfo)
            (memInfo.totalMem / (1024L * 1024L)).toInt()
        } else {
            0
        }
        val isLowRam = am?.isLowRamDevice == true
        val cpuCores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)

        val gl = cachedGlInfo ?: probeOpenGlInfo().also { cachedGlInfo = it }
        val gpuTier = classifyGpuTier(gl.renderer)

        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val isPowerSave = pm?.isPowerSaveMode == true
        val thermalStatus = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching { pm?.currentThermalStatus ?: 0 }.getOrDefault(0)
        } else {
            0
        }

        val (recommended, reason) = decideRecommendedMode(
            is4k = is4k,
            totalRamMb = totalRamMb,
            isLowRam = isLowRam,
            gpuTier = gpuTier,
            maxTex = gl.maxTextureSize,
            isPowerSave = isPowerSave,
            thermalStatus = thermalStatus
        )

        return DeviceUpscaleProfile(
            recommendedMode = recommended,
            displayWidth = dispW,
            displayHeight = dispH,
            is4kDisplay = is4k,
            totalRamMb = totalRamMb,
            isLowRam = isLowRam,
            cpuCores = cpuCores,
            gpuRenderer = gl.renderer,
            gpuTier = gpuTier,
            maxTextureSize = gl.maxTextureSize,
            isPowerSave = isPowerSave,
            thermalStatus = thermalStatus,
            reason = reason
        )
    }

    private fun inspectDisplay(): Triple<Int, Int, Boolean> {
        val dm = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        val display = dm?.getDisplay(Display.DEFAULT_DISPLAY)
        if (display == null) {
            val metrics = context.resources.displayMetrics
            val w = metrics.widthPixels
            val h = metrics.heightPixels
            return Triple(w, h, max(w, h) >= 3800 && min(w, h) >= 2100)
        }
        val currentMode = display.mode
        var maxW = currentMode.physicalWidth
        var maxH = currentMode.physicalHeight
        var is4k = max(maxW, maxH) >= 3800 && min(maxW, maxH) >= 2100

        display.supportedModes.forEach { m ->
            if (max(m.physicalWidth, m.physicalHeight) >= 3800 && min(m.physicalWidth, m.physicalHeight) >= 2100) {
                is4k = true
                maxW = m.physicalWidth
                maxH = m.physicalHeight
            }
        }
        return Triple(maxW, maxH, is4k)
    }

    private fun classifyGpuTier(renderer: String): Int {
        val gpu = renderer.lowercase(Locale.ROOT)
        val soc = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Build.SOC_MODEL.lowercase(Locale.ROOT)
        } else {
            Build.HARDWARE.lowercase(Locale.ROOT)
        }

        // Tier 1: software renderers or entry-level TV Box GPUs
        if (gpu.contains("swiftshader") ||
            gpu.contains("llvmpipe") ||
            gpu.contains("mali-400") ||
            gpu.contains("mali-450") ||
            gpu.contains("mali-t7") ||
            gpu.contains("mali-t8") ||
            gpu.contains("mali-g31") ||
            gpu.contains("powervr ge8") ||
            gpu.contains("adreno (tm) 3") ||
            gpu.contains("adreno (tm) 505") ||
            gpu.contains("adreno (tm) 506")
        ) {
            return 1
        }

        // Tier 3: flagship mobile GPUs, Nvidia Shield Tegra, Xclipse, Immortalis, Mali-G7x/G610+
        if (gpu.contains("immortalis") ||
            gpu.contains("tegra") ||
            gpu.contains("xclipse") ||
            gpu.contains("apple") ||
            Regex("""adreno[^\d]*(7\d\d|8\d\d|650|660|680|690)""").containsMatchIn(gpu) ||
            Regex("""mali-g(77|78|610|615|710|715|720|725)""").containsMatchIn(gpu) ||
            soc.contains("sm8") || soc.contains("mt698") || soc.contains("mt689") || soc.contains("s928")
        ) {
            return 3
        }

        // Tier 2: solid mid-range mobile & modern 4K TV Box GPUs (Mali-G52/G57, Adreno 610-642)
        return 2
    }

    private fun decideRecommendedMode(
        is4k: Boolean,
        totalRamMb: Int,
        isLowRam: Boolean,
        gpuTier: Int,
        maxTex: Int,
        isPowerSave: Boolean,
        thermalStatus: Int
    ): Pair<UpscaleMode, String> {
        if (isPowerSave) {
            return UpscaleMode.OFF to "Máy đang bật Tiết kiệm pin → tắt GPU shader để giữ thời lượng pin"
        }
        if (thermalStatus >= 3) {
            return UpscaleMode.OFF to "Thiết bị đang nóng → tạm tắt GPU shader để giảm nhiệt"
        }
        if (thermalStatus == 2) {
            return UpscaleMode.CAS to "Thiết bị hơi ấm → chọn Tăng nét CAS nhẹ để giữ mượt"
        }
        if (isLowRam || (totalRamMb in 1..2200) || gpuTier <= 1) {
            val ramGb = (totalRamMb / 1024f * 10f).roundToInt() / 10f
            return UpscaleMode.CAS to "Phần cứng gọn nhẹ (${ramGb}GB RAM, GPU Tier $gpuTier) → dùng Tăng nét CAS siêu nhẹ"
        }
        if (is4k && totalRamMb >= 3500 && gpuTier >= 3 && maxTex >= 3840) {
            return UpscaleMode.FSR_4K to "Màn hình 4K + GPU mạnh (Tier 3) → bật tối đa FSR 4K (2160p)"
        }
        if (is4k) {
            return UpscaleMode.FSR to "TV/màn 4K + GPU tầm trung → FSR 1080p rồi để chip TV phóng tiếp lên 4K"
        }
        return UpscaleMode.FSR to "Màn hình HD/Full HD + phần cứng tốt (GPU Tier $gpuTier) → tối ưu FSR 1080p"
    }

    private data class GlHardwareInfo(
        val renderer: String,
        val maxTextureSize: Int
    )

    private fun probeOpenGlInfo(): GlHardwareInfo {
        var display: EGLDisplay = EGL14.EGL_NO_DISPLAY
        var surface: EGLSurface = EGL14.EGL_NO_SURFACE
        var eglContext: EGLContext = EGL14.EGL_NO_CONTEXT
        return try {
            display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
            if (display === EGL14.EGL_NO_DISPLAY) {
                return GlHardwareInfo(Build.HARDWARE, 4096)
            }
            val version = IntArray(2)
            if (!EGL14.eglInitialize(display, version, 0, version, 1)) {
                return GlHardwareInfo(Build.HARDWARE, 4096)
            }
            val configAttribs = intArrayOf(
                EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT,
                EGL14.EGL_RED_SIZE, 8,
                EGL14.EGL_GREEN_SIZE, 8,
                EGL14.EGL_BLUE_SIZE, 8,
                EGL14.EGL_NONE
            )
            val configs = arrayOfNulls<EGLConfig>(1)
            val numConfigs = IntArray(1)
            if (!EGL14.eglChooseConfig(display, configAttribs, 0, configs, 0, 1, numConfigs, 0) ||
                numConfigs[0] <= 0 || configs[0] == null
            ) {
                return GlHardwareInfo(Build.HARDWARE, 4096)
            }
            val pbufferAttribs = intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE)
            surface = EGL14.eglCreatePbufferSurface(display, configs[0], pbufferAttribs, 0)
            val ctxAttribs = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE)
            eglContext = EGL14.eglCreateContext(display, configs[0], EGL14.EGL_NO_CONTEXT, ctxAttribs, 0)
            if (surface === EGL14.EGL_NO_SURFACE || eglContext === EGL14.EGL_NO_CONTEXT) {
                return GlHardwareInfo(Build.HARDWARE, 4096)
            }
            if (!EGL14.eglMakeCurrent(display, surface, surface, eglContext)) {
                return GlHardwareInfo(Build.HARDWARE, 4096)
            }
            val renderer = GLES20.glGetString(GLES20.GL_RENDERER)?.trim().orEmpty().ifBlank { Build.HARDWARE }
            val maxTex = IntArray(1)
            GLES20.glGetIntegerv(GLES20.GL_MAX_TEXTURE_SIZE, maxTex, 0)
            GlHardwareInfo(renderer, maxTex[0].takeIf { it >= 1024 } ?: 4096)
        } catch (_: Throwable) {
            GlHardwareInfo(Build.HARDWARE, 4096)
        } finally {
            if (display !== EGL14.EGL_NO_DISPLAY) {
                EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
                if (surface !== EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(display, surface)
                if (eglContext !== EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(display, eglContext)
                EGL14.eglTerminate(display)
            }
        }
    }
}
