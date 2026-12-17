package com.quangln.tv.core.vod

import com.quangln.tv.core.data.Channel
import com.quangln.tv.core.data.StreamSource
import kotlinx.serialization.Serializable

const val BUILTIN_ARCHIVE_ID = "archive_default"

enum class VodSourceMode(val id: String, val label: String) {
    ARCHIVE_ORG("archive", "Kho công cộng (Archive.org)"),
    CUSTOM_MACCMS("custom", "API tùy chỉnh (MacCMS / REST)");

    companion object {
        fun fromId(id: String): VodSourceMode =
            entries.firstOrNull { it.id == id } ?: ARCHIVE_ORG
    }
}

enum class CustomVodProtocol {
    MACCMS,
    KKPHIM_REST,
    NGUONC_REST
}

@Serializable
data class VodApiSource(
    val id: String,
    val name: String,
    val baseUrl: String,
    val modeId: String = VodSourceMode.CUSTOM_MACCMS.id,
    val enabled: Boolean = true
) {
    val isBuiltIn: Boolean
        get() = id == BUILTIN_ARCHIVE_ID

    val resolvedMode: VodSourceMode
        get() = if (isBuiltIn || modeId == VodSourceMode.ARCHIVE_ORG.id) {
            VodSourceMode.ARCHIVE_ORG
        } else {
            VodSourceMode.CUSTOM_MACCMS
        }
}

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
    val checkedAtMs: Long = 0L
)

data class VodUrlProbeResult(
    val url: String,
    val ok: Boolean,
    val protocolLabel: String,
    val suggestedName: String,
    val pingMs: Int = -1,
    val totalItems: Int = 0,
    val categoryCount: Int = 0,
    val errorMessage: String? = null
)

data class VodPresetSource(
    val name: String,
    val baseUrl: String,
    val protocolLabel: String,
    val tags: List<String>
)

val VOD_PRESET_SOURCES: List<VodPresetSource> = listOf(
    VodPresetSource("KKPhim", "https://phimapi.com", "KKPhim", listOf("Vietsub", "Thuyết minh", "FHD")),
    VodPresetSource("Nguồn C (NguonC)", "https://phim.nguonc.com/api", "NguonC", listOf("Vietsub", "4K", "Phim bộ")),
    VodPresetSource("OPhim", "https://ophim1.com", "OPhim", listOf("Vietsub", "FHD", "Đa server"))
)

data class VodDetailAlternative(
    val source: VodApiSource,
    val item: VodItem,
    val pingMs: Int = -1
)

val BUILTIN_ARCHIVE_SOURCE = VodApiSource(
    id = BUILTIN_ARCHIVE_ID,
    name = "Archive.org (Công cộng)",
    baseUrl = "https://archive.org",
    modeId = VodSourceMode.ARCHIVE_ORG.id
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
            color = "#8B5CF6",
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

val ARCHIVE_VOD_CATEGORIES: List<VodCategory> = listOf(
    VodCategory("all", "Nổi bật", "collection:(feature_films OR animationandcartoons)", kidsSafe = false),
    VodCategory("feature_films", "Phim Điện ảnh", "collection:(feature_films)", kidsSafe = false),
    VodCategory("animation", "Hoạt hình & Thiếu nhi", "collection:(animationandcartoons)", kidsSafe = true),
    VodCategory("comedy", "Phim Hài cổ điển", "collection:(Comedy_Films)", kidsSafe = true),
    VodCategory("scifi", "Viễn tưởng & Bí ẩn", "collection:(SciFi_Horror)", kidsSafe = false),
    VodCategory("noir", "Trinh thám & Noir", "collection:(Film_Noir)", kidsSafe = false),
    VodCategory("classic_tv", "Phim Truyền hình", "collection:(classic_tv)", kidsSafe = false),
    VodCategory("docs", "Tài liệu & Khoa học", "collection:(prelinger OR nasa)", kidsSafe = true)
)
