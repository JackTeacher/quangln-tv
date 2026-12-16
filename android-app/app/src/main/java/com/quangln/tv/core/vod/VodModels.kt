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
    val modeId: String = VodSourceMode.CUSTOM_MACCMS.id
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
    val referer: String = ""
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
