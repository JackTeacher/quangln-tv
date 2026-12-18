package com.quangln.tv.core.vod

import com.quangln.tv.core.data.Channel
import com.quangln.tv.core.data.StreamSource
import kotlinx.serialization.Serializable

enum class VodSourceMode(val id: String, val label: String) {
    CUSTOM_MACCMS("custom", "API phim (MacCMS / REST)");

    companion object {
        fun fromId(id: String): VodSourceMode = CUSTOM_MACCMS
    }
}

enum class CustomVodProtocol {
    MACCMS,
    KKPHIM_REST,
    NGUONC_REST,
    STREMIO_ADDON
}

enum class VodSourceGroup(
    val id: String,
    val label: String,
    val shortLabel: String,
    val isAdult: Boolean = false
) {
    VIETSUB("vietsub", "Phim Vietsub", "Vietsub"),
    ANIME("anime", "Anime & Hoạt hình", "Anime"),
    TVSHOW("tvshow", "TV Show & Tài liệu", "TV Show"),
    ADDON("addon", "Stremio Addon", "Addon"),
    CUSTOM("custom", "MacCMS / Tổng hợp", "MacCMS"),
    ADULT18("adult18", "Nội dung 18+", "18+", isAdult = true);

    companion object {
        fun inferForUrl(url: String): VodSourceGroup {
            val lower = url.trim().lowercase()
            return when {
                VodAdultContentFilter.isAdultUrl(lower) -> ADULT18
                "manifest.json" in lower || "stremio" in lower -> ADDON
                "phimapi.com" in lower || "nguonc" in lower || "ophim" in lower -> VIETSUB
                "anime" in lower || "hoathinh" in lower || "hoat-hinh" in lower -> ANIME
                "tvshow" in lower || "tv-show" in lower -> TVSHOW
                else -> CUSTOM
            }
        }

        fun fromId(id: String, fallbackUrl: String = ""): VodSourceGroup {
            val clean = id.trim()
            if (clean.isNotEmpty()) {
                entries.firstOrNull { it.id.equals(clean, ignoreCase = true) }?.let { return it }
            }
            return inferForUrl(fallbackUrl)
        }

        fun visibleGroups(isKids: Boolean): List<VodSourceGroup> =
            if (isKids) entries.filterNot { it.isAdult } else entries.toList()

        fun nextGroup(current: VodSourceGroup, isKids: Boolean): VodSourceGroup {
            val visible = visibleGroups(isKids)
            val idx = visible.indexOf(current)
            return if (idx < 0 || visible.isEmpty()) VIETSUB else visible[(idx + 1) % visible.size]
        }
    }
}

@Serializable
data class VodApiSource(
    val id: String,
    val name: String,
    val baseUrl: String,
    val modeId: String = VodSourceMode.CUSTOM_MACCMS.id,
    val enabled: Boolean = true,
    val groupId: String = "",
    val repoUrl: String = "",
    val protocolHint: String = ""
) {
    val resolvedMode: VodSourceMode
        get() = VodSourceMode.CUSTOM_MACCMS

    val resolvedGroup: VodSourceGroup
        get() = VodSourceGroup.fromId(groupId, baseUrl)
}

@Serializable
data class VodRepoSubscription(
    val id: String,
    val name: String,
    val repoUrl: String,
    val sourceCount: Int = 0,
    val lastSyncedAtMs: Long = 0L
)

data class VodRepoSourceEntry(
    val name: String,
    val baseUrl: String,
    val groupId: String,
    val protocolLabel: String,
    val tags: List<String> = emptyList()
)

data class VodRepoPreview(
    val repoName: String,
    val repoUrl: String,
    val entries: List<VodRepoSourceEntry>
)

const val DEFAULT_SAMPLE_VOD_REPO_URL = "https://jackteacher.github.io/quangln-tv/vod_repo_sample.json"

enum class VodHealthStatus {
    UNKNOWN,
    CHECKING,
    ALIVE,
    SLOW,
    ERROR
}

data class VodSourceHealth(
    val sourceId: String,
    val status: VodHealthStatus = VodHealthStatus.UNKNOWN,
    val pingMs: Int = -1,
    val protocolLabel: String = "",
    val totalItems: Int = 0,
    val categoryCount: Int = 0,
    val errorMessage: String? = null,
    val checkedAtMs: Long = 0L,
    val isAdultSampled: Boolean = false
)

data class VodUrlProbeResult(
    val url: String,
    val ok: Boolean,
    val protocolLabel: String,
    val suggestedName: String,
    val pingMs: Int = -1,
    val totalItems: Int = 0,
    val categoryCount: Int = 0,
    val errorMessage: String? = null,
    val suggestedGroupId: String = VodSourceGroup.CUSTOM.id,
    val isRepoUrl: Boolean = false,
    val isAdultDetected: Boolean = false
)

data class VodPresetSource(
    val name: String,
    val baseUrl: String,
    val protocolLabel: String,
    val tags: List<String>,
    val groupId: String = VodSourceGroup.VIETSUB.id
)

val VOD_PRESET_SOURCES: List<VodPresetSource> = listOf(
    VodPresetSource("KKPhim", "https://phimapi.com", "KKPhim", listOf("Vietsub", "Thuyết minh", "FHD"), VodSourceGroup.VIETSUB.id),
    VodPresetSource("Nguồn C (NguonC)", "https://phim.nguonc.com/api", "NguonC", listOf("Vietsub", "4K", "Phim bộ"), VodSourceGroup.VIETSUB.id),
    VodPresetSource("OPhim", "https://ophim1.com", "OPhim", listOf("Vietsub", "FHD", "Đa server"), VodSourceGroup.VIETSUB.id)
)

data class VodDetailAlternative(
    val source: VodApiSource,
    val item: VodItem,
    val pingMs: Int = -1
)

data class VodCategory(
    val id: String,
    val name: String,
    val queryFilter: String = "",
    val kidsSafe: Boolean = false
)

data class VodEpisode(
    val label: String,
    val url: String,
    val streamType: String = "hls"
) {
    val isEmbed: Boolean
        get() = streamType == "embed"
}

data class VodEmbedRequest(
    val item: VodItem,
    val episode: VodEpisode
)

data class VodItem(
    val id: String,
    val sourceMode: VodSourceMode,
    val title: String,
    val posterUrl: String,
    val year: String = "",
    val area: String = "",
    val categoryName: String = "",
    val remarks: String = "",
    val description: String = "",
    val episodes: List<VodEpisode> = emptyList(),
    val referer: String = "",
    val sourceId: String = "",
    val sourceName: String = "",
    val sourceBaseUrl: String = "",
    val altSources: List<VodItem> = emptyList()
) {
    val displayMeta: String
        get() = listOf(year, area, categoryName, remarks)
            .filter { it.isNotBlank() }
            .joinToString(" • ")

    fun toPlaybackChannel(episode: VodEpisode, overrideReferer: String? = null): Channel {
        val safeTitle = if (episodes.size > 1) "$title - ${episode.label}" else title
        val effectiveReferer = overrideReferer ?: referer
        return Channel(
            id = "vod_${id.take(40)}",
            name = safeTitle,
            short = "VOD",
            group = "Kho Phim",
            quality = "HD",
            color = "#22D3EE",
            logo = posterUrl,
            catchup = false,
            streams = listOf(
                StreamSource(
                    type = episode.streamType,
                    label = episode.label,
                    url = episode.url,
                    headers = if (effectiveReferer.isNotBlank()) mapOf("Referer" to effectiveReferer) else emptyMap()
                )
            )
        )
    }
}

data class VodPage(
    val items: List<VodItem>,
    val page: Int,
    val pageCount: Int,
    val total: Int,
    val dynamicCategories: List<VodCategory> = emptyList()
)
