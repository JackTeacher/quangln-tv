package com.quangln.tv.core.vod

import kotlinx.serialization.Serializable
import java.net.URI
import java.util.Locale

@Serializable
data class VodWatchProgress(
    val key: String,
    val itemId: String,
    val sourceId: String = "",
    val sourceName: String = "",
    val sourceBaseUrl: String = "",
    val referer: String = "",
    val title: String,
    val posterUrl: String = "",
    val categoryName: String = "",
    val episodeIndex: Int = 0,
    val episodeLabel: String = "",
    val episodeUrl: String = "",
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val updatedAtMs: Long = 0L
) {
    val progressFraction: Float
        get() = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f

    val remainingMs: Long
        get() = if (durationMs > 0L) (durationMs - positionMs).coerceAtLeast(0L) else 0L

    val isCompleted: Boolean
        get() = durationMs > 0L && positionMs >= (durationMs * VodWatchProgressRules.COMPLETED_RATIO).toLong()

    val isResumable: Boolean
        get() = positionMs >= VodWatchProgressRules.MIN_SAVE_POSITION_MS && !isCompleted

    fun isAdultContent(): Boolean =
        VodAdultContentFilter.isAdultText(categoryName) ||
            VodAdultContentFilter.isAdultText(title) ||
            VodAdultContentFilter.isAdultUrl(sourceBaseUrl) ||
            VodAdultContentFilter.isAdultUrl(referer)

    fun toVodItem(): VodItem = VodItem(
        id = itemId,
        sourceMode = VodSourceMode.CUSTOM_MACCMS,
        title = title,
        posterUrl = posterUrl,
        categoryName = categoryName,
        remarks = episodeLabel,
        episodes = emptyList(),
        referer = referer,
        sourceId = sourceId,
        sourceName = sourceName,
        sourceBaseUrl = sourceBaseUrl
    )

    fun formattedPositionSummary(): String {
        val posStr = formatClock(positionMs)
        val durStr = if (durationMs > 0L) formatClock(durationMs) else ""
        val epPrefix = episodeLabel.trim().takeIf { it.isNotEmpty() }?.let { "$it • " }.orEmpty()
        return if (durStr.isNotEmpty()) "$epPrefix$posStr / $durStr" else "$epPrefix$posStr"
    }

    companion object {
        internal fun formatClock(ms: Long): String {
            val totalSec = (ms.coerceAtLeast(0L) / 1000L).toInt()
            val h = totalSec / 3600
            val m = (totalSec % 3600) / 60
            val s = totalSec % 60
            return if (h > 0) {
                String.format(Locale.US, "%d:%02d:%02d", h, m, s)
            } else {
                String.format(Locale.US, "%02d:%02d", m, s)
            }
        }
    }
}

object VodWatchProgressRules {
    const val MIN_SAVE_POSITION_MS = 15_000L
    const val COMPLETED_RATIO = 0.93f
    const val MAX_HISTORY_ITEMS = 30
    const val UP_NEXT_TRIGGER_REMAINING_MS = 10_000L
    const val UP_NEXT_COUNTDOWN_SEC = 5

    private val QUALITY_MIRROR_LABEL_REGEX = Regex(
        """^(?:live\b|web\s*live|webview|\d{3,4}p\b|4k\b|2k\b|hd\b|sd\b|auto\b|server\b|nguồn\b)""",
        RegexOption.IGNORE_CASE
    )

    fun progressKey(item: VodItem): String = vodFavoriteKey(item)

    fun shouldSkipRecording(item: VodItem, durationMs: Long): Boolean {
        if (item.id.startsWith(VodStripchatAdapter.ITEM_ID_PREFIX)) return true
        if (durationMs <= 0L) return true
        return false
    }

    fun upsertProgress(
        existing: List<VodWatchProgress>,
        incoming: VodWatchProgress
    ): List<VodWatchProgress> {
        if (incoming.key.isBlank() || incoming.durationMs <= 0L) return existing
        if (incoming.isCompleted) {
            return existing.filterNot { it.key == incoming.key }
        }
        if (incoming.positionMs < MIN_SAVE_POSITION_MS) {
            return existing
        }
        val withoutOld = existing.filterNot { it.key == incoming.key }
        return (listOf(incoming) + withoutOld)
            .sortedByDescending { it.updatedAtMs }
            .take(MAX_HISTORY_ITEMS)
    }

    fun visibleWatchHistory(
        list: List<VodWatchProgress>,
        allowAdultContent: Boolean
    ): List<VodWatchProgress> =
        list.filter { it.isResumable && (allowAdultContent || !it.isAdultContent()) }
            .sortedByDescending { it.updatedAtMs }

    private fun normalizeSourceHost(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return ""
        val withScheme = if (trimmed.contains("://")) trimmed else "https://$trimmed"
        val host = runCatching { URI(withScheme).host }.getOrNull()?.trim().orEmpty()
        return host.lowercase(Locale.US).removePrefix("www.")
    }

    fun matchesSource(
        entry: VodWatchProgress,
        activeSourceId: String,
        activeSourceBaseUrl: String = "",
        activeSourceName: String = ""
    ): Boolean {
        val cleanActiveId = activeSourceId.trim()
        val cleanActiveBaseUrl = activeSourceBaseUrl.trim()
        val cleanActiveName = activeSourceName.trim()
        if (cleanActiveId.isEmpty() && cleanActiveBaseUrl.isEmpty() && cleanActiveName.isEmpty()) {
            return false
        }
        val cleanEntryId = entry.sourceId.trim()
        if (cleanActiveId.isNotEmpty() && cleanEntryId.isNotEmpty()) {
            return cleanEntryId.equals(cleanActiveId, ignoreCase = true)
        }
        val entryHost = normalizeSourceHost(entry.sourceBaseUrl.ifBlank { entry.referer })
        val activeHost = normalizeSourceHost(cleanActiveBaseUrl)
        if (entryHost.isNotEmpty() && activeHost.isNotEmpty()) {
            return entryHost == activeHost
        }
        val cleanEntryName = entry.sourceName.trim()
        if (cleanEntryName.isNotEmpty() && cleanActiveName.isNotEmpty()) {
            return cleanEntryName.equals(cleanActiveName, ignoreCase = true)
        }
        return false
    }

    fun visibleWatchHistoryForSource(
        list: List<VodWatchProgress>,
        allowAdultContent: Boolean,
        activeSourceId: String,
        activeSourceBaseUrl: String = "",
        activeSourceName: String = ""
    ): List<VodWatchProgress> =
        visibleWatchHistory(list, allowAdultContent)
            .filter { matchesSource(it, activeSourceId, activeSourceBaseUrl, activeSourceName) }

    /**
     * Returns the next episode `(index, VodEpisode)` for multi-episode series playback,
     * ignoring fallback WebView embeds or single-video quality mirrors (e.g. `1440p (MP4)`, `1080p (MP4)`).
     */
    fun computeUpNextEpisode(
        episodes: List<VodEpisode>,
        currentEpisodeUrl: String
    ): Pair<Int, VodEpisode>? {
        if (episodes.size <= 1 || currentEpisodeUrl.isBlank()) return null
        val nonFallback = episodes.filterNot {
            it.isEmbed && (it.label.contains("Dự phòng", ignoreCase = true) || it.label.contains("WebView", ignoreCase = true))
        }
        if (nonFallback.size <= 1) return null
        val allLookLikeQualityMirrors = nonFallback.all { QUALITY_MIRROR_LABEL_REGEX.containsMatchIn(it.label.trim()) }
        if (allLookLikeQualityMirrors) return null

        val curIdx = episodes.indexOfFirst { it.url == currentEpisodeUrl }
        if (curIdx < 0 || curIdx + 1 >= episodes.size) return null
        val next = episodes[curIdx + 1]
        if (next.isEmbed && (next.label.contains("Dự phòng", ignoreCase = true) || next.label.contains("WebView", ignoreCase = true))) {
            return null
        }
        if (QUALITY_MIRROR_LABEL_REGEX.containsMatchIn(next.label.trim())) return null
        return (curIdx + 1) to next
    }
}
