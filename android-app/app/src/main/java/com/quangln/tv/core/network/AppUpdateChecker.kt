package com.quangln.tv.core.network

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.quangln.tv.core.data.AppVersionHistoryEntry
import com.quangln.tv.core.data.AppVersionInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.concurrent.TimeUnit

data class UpdateVersionEntry(
    val versionCode: Int,
    val versionName: String,
    val date: String = "",
    val title: String = "",
    val category: String = "feature",
    val highlights: List<String> = emptyList(),
    val rawNotes: String = ""
)

data class UpdateCheckResult(
    val hasUpdate: Boolean,
    val latestVersionName: String,
    val latestVersionCode: Int,
    val downloadUrl: String,
    val releaseNotes: String,
    val currentVersionCode: Int = 0,
    val currentVersionName: String = "",
    val versionsBehind: Int = 0,
    val pendingEntries: List<UpdateVersionEntry> = emptyList(),
    val summaryTags: List<String> = emptyList(),
    val estimatedApkBytes: Long = 0L,
    val releasedAt: String = ""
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
        currentVersionCode: Int,
        currentVersionName: String = ""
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
                        .header("User-Agent", "QUANGLN-TV/4.3")
                        .header("Cache-Control", "no-cache")
                        .build()
                    client.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) error("HTTP ${resp.code}")
                        val raw = resp.body?.string().orEmpty()
                        val info = json.decodeFromString<AppVersionInfo>(raw)
                        buildUpdateResult(
                            info = info,
                            isTvFlavor = isTvFlavor,
                            currentVersionCode = currentVersionCode,
                            currentVersionName = currentVersionName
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

    internal fun buildUpdateResult(
        info: AppVersionInfo,
        isTvFlavor: Boolean,
        currentVersionCode: Int,
        currentVersionName: String = ""
    ): UpdateCheckResult {
        val targetUrl = if (isTvFlavor) {
            info.tvApkUrl.ifBlank { info.mobileApkUrl }
        } else {
            info.mobileApkUrl.ifBlank { info.tvApkUrl }
        }
        val cleanCurrentName = cleanVersionLabel(currentVersionName)
        val cleanLatestName = cleanVersionLabel(info.versionName)
        val hasUpdate = info.versionCode > currentVersionCode

        val pendingEntries = if (hasUpdate) {
            val filtered = info.history
                .filter { it.versionCode > currentVersionCode && (it.notes.isNotBlank() || it.highlights.isNotEmpty() || it.title.isNotBlank()) }
                .sortedByDescending { it.versionCode }
                .map { toUpdateVersionEntry(it) }
            if (filtered.isNotEmpty()) {
                filtered
            } else {
                listOf(
                    toUpdateVersionEntry(
                        AppVersionHistoryEntry(
                            versionCode = info.versionCode,
                            versionName = cleanLatestName,
                            date = info.releasedAt,
                            notes = info.releaseNotes
                        )
                    )
                )
            }
        } else {
            emptyList()
        }

        val cumulativeNotes = if (hasUpdate && pendingEntries.isNotEmpty()) {
            pendingEntries.joinToString("\n") { entry ->
                val head = entry.title.ifBlank { entry.highlights.firstOrNull().orEmpty() }.ifBlank { entry.rawNotes }
                "• v${entry.versionName}: $head"
            }
        } else {
            info.releaseNotes
        }

        val summaryTags = if (hasUpdate) extractSummaryTags(pendingEntries, info.releaseNotes) else emptyList()
        val versionsBehind = if (hasUpdate) maxOf(pendingEntries.size, info.versionCode - currentVersionCode) else 0
        val estimatedBytes = if (isTvFlavor) info.tvSizeBytes else info.mobileSizeBytes
        val releasedAt = info.releasedAt.ifBlank { pendingEntries.firstOrNull()?.date.orEmpty() }

        return UpdateCheckResult(
            hasUpdate = hasUpdate,
            latestVersionName = cleanLatestName,
            latestVersionCode = info.versionCode,
            downloadUrl = targetUrl,
            releaseNotes = cumulativeNotes,
            currentVersionCode = currentVersionCode,
            currentVersionName = cleanCurrentName,
            versionsBehind = versionsBehind,
            pendingEntries = pendingEntries,
            summaryTags = summaryTags,
            estimatedApkBytes = estimatedBytes.coerceAtLeast(0L),
            releasedAt = releasedAt
        )
    }

    fun formatSizeMb(bytes: Long): String {
        if (bytes <= 0L) return ""
        val mb = bytes / (1024.0 * 1024.0)
        return String.format(Locale.US, "%.1f MB", mb)
    }

    private fun cleanVersionLabel(raw: String): String = raw.trim()
        .removePrefix("v")
        .removePrefix("V")
        .removeSuffix("-mobile")
        .removeSuffix("-tv")
        .trim()

    private fun toUpdateVersionEntry(entry: AppVersionHistoryEntry): UpdateVersionEntry {
        val raw = entry.notes.trim()
        val versionClean = cleanVersionLabel(entry.versionName)
        val cat = entry.category.trim().lowercase(Locale.ROOT).ifBlank {
            inferCategory(versionClean, raw)
        }
        val title = entry.title.trim().ifBlank { inferTitle(raw, versionClean) }
        val highlights = entry.highlights
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .ifEmpty { synthesizeHighlights(raw) }
        return UpdateVersionEntry(
            versionCode = entry.versionCode,
            versionName = versionClean,
            date = entry.date.trim(),
            title = title,
            category = cat,
            highlights = highlights,
            rawNotes = raw
        )
    }

    private fun inferCategory(versionName: String, rawNotes: String): String {
        val lower = rawNotes.lowercase(Locale.ROOT)
        return when {
            "hotfix" in lower || "văng ứng dụng" in lower || "văng app" in lower -> "hotfix"
            "sửa lỗi" in lower || "tối ưu dung lượng" in lower || "khắc phục" in lower -> "fix"
            versionName.endsWith(".0") -> "major"
            else -> "feature"
        }
    }

    private fun inferTitle(rawNotes: String, versionName: String): String {
        val clean = rawNotes.replace('\n', ' ').replace(Regex("\\s+"), " ").trim()
        if (clean.isEmpty()) return "Cập nhật phiên bản v$versionName"
        val firstClause = clean.substringBefore(':').trim()
        val candidate = if (firstClause.length in 10..78) {
            firstClause
        } else {
            clean.substringBefore('.').substringBefore(';').trim()
        }
        return candidate.take(78).ifBlank { "Cập nhật phiên bản v$versionName" }
    }

    private fun synthesizeHighlights(rawNotes: String): List<String> {
        val clean = rawNotes.replace('\n', ' ').replace(Regex("\\s+"), " ").trim()
        if (clean.isEmpty()) return emptyList()
        val numbered = clean.split(Regex("\\s*\\(\\d+\\)\\s*")).map { it.trim().trimEnd(';', '.', ',') }
            .filter { it.length >= 12 }
        val parts = if (numbered.size >= 2) {
            // Skip preamble sentence if it just introduces "(1)..."
            if (numbered.first().endsWith(":") || numbered.first().length < 28) numbered.drop(1) else numbered
        } else {
            clean.split(Regex("\\s*;\\s*")).map { it.trim().trimEnd('.') }.filter { it.length >= 12 }
        }
        return parts.take(4).map { seg ->
            val trimmed = seg.trim()
            if (trimmed.length > 140) trimmed.take(137).trimEnd() + "…" else trimmed
        }
    }

    private fun extractSummaryTags(entries: List<UpdateVersionEntry>, fallbackNotes: String): List<String> {
        val blob = buildString {
            entries.forEach { e ->
                append(e.title).append(' ')
                e.highlights.forEach { append(it).append(' ') }
                append(e.rawNotes).append(' ')
            }
            append(fallbackNotes)
        }.lowercase(Locale.ROOT)
        val tags = mutableListOf<String>()
        if (listOf("vietsub", "lồng tiếng", "cam++", "piper", "sensevoice", "whisper", "asr", "tts").any { it in blob }) {
            tags.add("AI Vietsub & Lồng tiếng")
        }
        if (listOf("opus-mt", "đa ngữ", "đa ngôn ngữ", "offline", "dịch neural", "marian").any { it in blob }) {
            tags.add("Dịch Offline Đa ngữ")
        }
        if (listOf("stremio", "vod", "phụ đề", "moviehash", "subsync", "storyboard", "okhttp").any { it in blob }) {
            tags.add("Phát VOD & Stremio")
        }
        if (listOf("logo", "iptv", "kênh", "1.155", "1,155", "epg").any { it in blob }) {
            tags.add("Kho kênh & Logo")
        }
        if (listOf("pin", "bảo mật", "dex", "tối ưu", "dung lượng", "smartstreamrouter", "lan companion").any { it in blob }) {
            tags.add("Bảo mật & Tối ưu")
        }
        if (listOf("sửa lỗi", "hotfix", "văng", "vá lỗi", "khắc phục").any { it in blob }) {
            tags.add("Sửa lỗi ổn định")
        }
        return tags.distinct().take(6)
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
