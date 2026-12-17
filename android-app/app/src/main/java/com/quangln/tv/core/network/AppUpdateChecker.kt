package com.quangln.tv.core.network

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.quangln.tv.core.data.AppVersionInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

data class UpdateCheckResult(
    val hasUpdate: Boolean,
    val latestVersionName: String,
    val latestVersionCode: Int,
    val downloadUrl: String,
    val releaseNotes: String
)

data class OtaDownloadState(
    val isDownloading: Boolean = false,
    val progressPercent: Int = 0,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val downloadedFilePath: String? = null,
    val error: String? = null
)

object AppUpdateChecker {
    private const val FALLBACK_VERSION_JSON_URL =
        "https://raw.githubusercontent.com/JackTeacher/quangln-tv/main/pipeline/dist/version.json"

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    suspend fun checkForUpdates(
        url: String,
        isTvFlavor: Boolean,
        currentVersionCode: Int
    ): Result<UpdateCheckResult> = withContext(Dispatchers.IO) {
        runCatching {
            val trimmed = url.trim()
            require(trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
                "URL version.json không hợp lệ"
            }
            val candidates = buildList {
                add(trimmed)
                if (trimmed.contains("jackteacher.github.io/quangln-tv", ignoreCase = true) ||
                    trimmed.contains("quangln.github.io/quangln-tv", ignoreCase = true)
                ) {
                    add(FALLBACK_VERSION_JSON_URL)
                }
            }.distinct()

            var lastError: Throwable? = null
            for (candidate in candidates) {
                val attempt = runCatching {
                    val sep = if ('?' in candidate) '&' else '?'
                    val bustUrl = "${candidate}${sep}ts=${System.currentTimeMillis() / 60_000L}"
                    val req = Request.Builder()
                        .url(bustUrl)
                        .header("User-Agent", "QUANGLN-TV/4.1")
                        .header("Cache-Control", "no-cache")
                        .build()
                    client.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) error("HTTP ${resp.code}")
                        val raw = resp.body?.string().orEmpty()
                        val info = json.decodeFromString<AppVersionInfo>(raw)
                        val targetUrl = if (isTvFlavor) {
                            info.tvApkUrl.ifBlank { info.mobileApkUrl }
                        } else {
                            info.mobileApkUrl.ifBlank { info.tvApkUrl }
                        }
                        val cumulativeNotes = if (info.versionCode > currentVersionCode && info.history.isNotEmpty()) {
                            info.history
                                .filter { it.versionCode > currentVersionCode && it.notes.isNotBlank() }
                                .sortedByDescending { it.versionCode }
                                .joinToString("\n") { "• v${it.versionName}: ${it.notes}" }
                                .ifBlank { info.releaseNotes }
                        } else {
                            info.releaseNotes
                        }
                        UpdateCheckResult(
                            hasUpdate = info.versionCode > currentVersionCode,
                            latestVersionName = info.versionName,
                            latestVersionCode = info.versionCode,
                            downloadUrl = targetUrl,
                            releaseNotes = cumulativeNotes
                        )
                    }
                }
                val result = attempt.getOrNull()
                if (result != null) return@runCatching result
                lastError = attempt.exceptionOrNull()
            }
            throw (lastError ?: IllegalStateException("Không thể kiểm tra cập nhật"))
        }
    }

    suspend fun downloadApk(
        context: Context,
        apkUrl: String,
        versionName: String,
        onProgress: (percent: Int, downloaded: Long, total: Long) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanUrl = apkUrl.trim()
            require(cleanUrl.startsWith("http://") || cleanUrl.startsWith("https://")) {
                "Liên kết tải APK không hợp lệ"
            }
            val dir = File(context.cacheDir, "ota_updates").apply { mkdirs() }
            dir.listFiles()?.forEach { old ->
                if (old.name.endsWith(".apk", ignoreCase = true)) {
                    runCatching { old.delete() }
                }
            }
            val safeVer = versionName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val targetFile = File(dir, "quangln-tv-$safeVer.apk")

            val req = Request.Builder()
                .url(cleanUrl)
                .header("User-Agent", "QUANGLN-TV/4.1")
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val body = resp.body ?: error("Phản hồi tải về rỗng")
                val total = body.contentLength()
                var downloaded = 0L
                var lastPct = -1
                val buffer = ByteArray(16 * 1024)

                body.byteStream().use { input ->
                    FileOutputStream(targetFile).use { output ->
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            val pct = if (total > 0L) {
                                ((downloaded * 100L) / total).toInt().coerceIn(0, 100)
                            } else {
                                0
                            }
                            if (pct != lastPct) {
                                lastPct = pct
                                onProgress(pct, downloaded, total)
                            }
                        }
                        output.flush()
                    }
                }
                if (!targetFile.exists() || targetFile.length() < 1024L) {
                    error("File APK tải về bị lỗi")
                }
                onProgress(100, downloaded, total.coerceAtLeast(downloaded))
                targetFile
            }
        }
    }

    fun launchApkInstaller(context: Context, apkFile: File): Result<Boolean> = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            val permIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(permIntent)
            return@runCatching false
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)
        val installIntent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(installIntent)
        true
    }
}
