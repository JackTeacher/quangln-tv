package com.quangln.tv.core.data

import com.quangln.tv.core.vod.VodApiSource
import com.quangln.tv.core.vod.VodFavorite
import com.quangln.tv.core.vod.VodFollowedModel
import com.quangln.tv.core.vod.VodPinnedFilterShelf
import com.quangln.tv.core.vod.VodRepoSubscription
import com.quangln.tv.core.vod.VodWatchProgress
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class PlaylistPayload(
    @SerialName("updated_at") val updatedAt: String = "",
    @SerialName("schema_version") val schemaVersion: String = "3.0",
    val pipeline: String = "",
    @SerialName("channel_count") val channelCount: Int = 0,
    val channels: List<Channel> = emptyList()
)

@Serializable
data class Channel(
    val id: String,
    val name: String,
    val short: String = "",
    val group: String = "Quốc gia",
    val quality: String = "1080p",
    @SerialName("epg_id") val epgId: String = "",
    val color: String = "#0891B2",
    val logo: String = "",
    @SerialName("age_rating") val ageRating: String = "",
    val sourceId: String = "",
    val locked: Boolean = false,
    val catchup: Boolean = true,
    val streams: List<StreamSource> = emptyList()
) {
    val isAdult18Plus: Boolean
        get() = ageRating.equals("18+", ignoreCase = true)

    val isMature16Plus: Boolean
        get() = ageRating.equals("16+", ignoreCase = true)

    val isMatureOrAdult: Boolean
        get() = isMature16Plus || isAdult18Plus

    val ageBadgeLabel: String
        get() = when {
            isAdult18Plus -> "18+"
            isMature16Plus -> "16+"
            else -> ""
        }

    val displayShort: String
        get() = short.ifBlank {
            name.split(" ")
                .filter { it.isNotBlank() && it.uppercase() !in setOf("HD", "FHD", "SD", "4K", "TV") }
                .take(2)
                .joinToString("") { it.take(2).uppercase() }
                .ifBlank { name.take(4).uppercase() }
        }
}

@Serializable
data class StreamSource(
    val type: String = "hls", // "hls", "mpegts", or "youtube"
    val label: String = "",
    val url: String,
    val headers: Map<String, String> = emptyMap(),
    @SerialName("latency_ms") val latencyMs: Int = 50,
    @SerialName("video_id") val videoId: String? = null,
    val fps: Float = 0f,
    val height: Int = 0,
    @SerialName("bitrate_kbps") val bitrateKbps: Int = 0,
    @SerialName("isp_tags") val ispTags: List<String> = emptyList(),
    @SerialName("lan_only") val lanOnly: Boolean = false
)

@Serializable
data class EpgProgram(
    val channelId: String,
    val title: String,
    val description: String = "",
    val startTimeMs: Long,
    val endTimeMs: Long,
    val slotLabel: String = "",
    val catchupSupported: Boolean = false
) {
    fun isNow(nowMs: Long): Boolean = nowMs in startTimeMs..endTimeMs
    fun isPast(nowMs: Long): Boolean = nowMs > endTimeMs
    fun isUpcoming(nowMs: Long): Boolean = nowMs < startTimeMs
}

data class MultiViewPreset(
    val id: String,
    val name: String,
    val description: String,
    val layoutSlotCount: Int,
    val channelIds: List<String>
)

enum class LogLevel {
    INFO,
    OK,
    WARN,
    ERROR
}

data class DiagnosticLog(
    val id: Long,
    val timestamp: String,
    val level: LogLevel,
    val message: String
)

@Serializable
data class DvrRecord(
    val id: String,
    val channelId: String,
    val channelName: String,
    val title: String,
    val filePath: String,
    val durationSec: Int,
    val sizeBytes: Long,
    val createdAt: String
)

data class SnapshotItem(
    val id: String,
    val channelId: String,
    val channelName: String,
    val programTitle: String,
    val filePathOrUri: String,
    val createdAt: String
)

@Serializable
data class ProgramReminder(
    val key: String,
    val channelId: String,
    val channelName: String,
    val title: String,
    val slotLabel: String,
    val timeHHmm: String = "",
    val autoSwitch: Boolean = true
)

@Serializable
data class QuickNote(
    val id: String,
    val channelName: String,
    val timeLabel: String,
    val text: String
)

enum class AccentTheme(val id: String, val label: String) {
    CYAN("cyan", "Cyan"),
    INDIGO("indigo", "Indigo"),
    EMERALD("emerald", "Emerald"),
    AMBER("amber", "Amber"),
    CRIMSON("crimson", "Crimson"),
    VIOLET("violet", "Violet");

    companion object {
        fun fromId(id: String): AccentTheme =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: CYAN
    }
}

enum class FestiveTheme(
    val id: String,
    val label: String,
    val shortLabel: String,
    val subtitle: String,
    val badgeText: String
) {
    NONE("none", "Mặc định", "Mặc định", "Dùng bảng màu nhấn tiêu chuẩn", ""),
    AUTO("auto", "Tự động theo lịch lễ", "Tự động", "Tự đổi Noel, Năm Mới 2027 & Tết Đinh Mùi", "AUTO"),
    NEW_YEAR_2027("new_year_2027", "Happy New Year 2027", "New Year 2027", "Pháo hoa giao thừa • Đêm Champagne Vàng Gold", "2027"),
    TET_2027("tet_2027", "Tết Cổ Truyền 2027", "Tết Đinh Mùi", "Hoa mai & hoa đào rơi • Đỏ son Hoàng Kim", "Đinh Mùi"),
    CHRISTMAS("christmas", "Giáng Sinh An Lành", "Giáng Sinh", "Tuyết rơi lung linh • Xanh thông & Đỏ Noel", "Noel");

    companion object {
        fun fromId(id: String): FestiveTheme =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: NONE
    }
}

enum class ThemeMode(val id: String, val label: String) {
    DARK("dark", "Tối"),
    LIGHT("light", "Sáng"),
    SYSTEM("system", "Hệ thống");

    companion object {
        fun fromId(id: String): ThemeMode =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: DARK
    }
}

enum class UpscaleMode(
    val id: String,
    val label: String,
    val shortLabel: String,
    val description: String
) {
    AUTO("auto", "Tự động", "Auto", "Tự chấm điểm màn hình 4K/1080p, RAM, GPU & nhiệt độ để chọn mức mượt nhất"),
    OFF("off", "Tắt", "Gốc", "Phát nguyên bản, không tốn thêm GPU"),
    CAS("cas", "Tăng nét CAS", "CAS Nét", "Contrast Adaptive Sharpening 1-pass siêu nhẹ, mượt 50/60fps cả trên TV Box"),
    FSR("fsr", "FSR 1080p", "FSR ↑1080p", "Phóng to cạnh EASU lên 1080p + làm nét RCAS chống răng cưa & nhiễu khối"),
    FSR_4K("fsr4k", "FSR 4K", "FSR ↑4K", "Phóng to EASU lên 4K (2160p) + RCAS — dành cho TV 4K / TV Box cấu hình mạnh");

    companion object {
        fun fromId(id: String): UpscaleMode =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: AUTO
    }
}

@Serializable
data class WeatherInfo(
    val id: String = "current",
    val cityName: String = "Đang định vị khu vực...",
    val tempC: Int? = null,
    val feelsLikeC: Int? = null,
    val description: String = "Đang cập nhật thời tiết khu vực hiện tại",
    val humidityPercent: Int? = null,
    val windKmh: Int? = null,
    val aqiLabel: String = "Định vị tự động"
) {
    val tempDisplay: String
        get() = tempC?.let { "${it}°C" } ?: "--°C"
}

enum class ProfileMode(val id: String, val label: String, val description: String) {
    STANDARD("standard", "Tiêu chuẩn", "Đầy đủ nhóm kênh & tinh chỉnh"),
    SENIOR("senior", "Cao tuổi", "Chữ lớn, tối giản, ưu tiên VTV & Địa phương"),
    KIDS("kids", "Trẻ em", "Chỉ Thiếu nhi/VTV7, giới hạn giờ xem & khóa thoát"),
    GUEST("guest", "Khách", "Xem tự do, không lưu lịch sử xem");

    companion object {
        fun fromId(id: String, fallbackKids: Boolean = false): ProfileMode =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) }
                ?: if (fallbackKids) KIDS else STANDARD
    }
}

enum class KidsLockReason {
    NONE,
    DAILY_QUOTA,
    BEDTIME
}

@Serializable
data class UserProfile(
    val id: String,
    val name: String,
    val avatarId: String = "brand",
    val isKids: Boolean = false,
    val pin: String = "",
    val favoriteIds: List<String> = listOf("vtv1", "vtv3", "htv7", "nhk"),
    val vodFavorites: List<VodFavorite> = emptyList(),
    val vodFollowedModels: List<VodFollowedModel> = emptyList(),
    val vodWatchHistory: List<VodWatchProgress> = emptyList(),
    val vodPinnedShelves: List<VodPinnedFilterShelf> = emptyList(),
    val vodWebFollowingUrl: String = "",
    val recentChannelIds: List<String> = listOf("vtv1", "vtv3", "htv7", "htv9", "thvl1"),
    val lastChannelId: String = "vtv1",
    val mode: String = "",
    val startupMode: String = "home",
    val dailyQuotaMinutes: Int = 0,
    val watchedMinutesToday: Int = 0,
    val watchedDateKey: String = "",
    val bedtimeEnabled: Boolean = false,
    val bedtimeStartHHmm: String = "21:30",
    val bedtimeBonusMinutes: Int = 0,
    val updatedAtMs: Long = 0L
) {
    val resolvedMode: ProfileMode
        get() = ProfileMode.fromId(mode, fallbackKids = isKids)
}

enum class VideoAspectMode(val id: String, val label: String) {
    FIT("fit", "Vừa màn"),
    FILL("fill", "Phóng kín"),
    ZOOM("zoom", "Zoom 16:9"),
    RATIO_4_3("ratio_4_3", "4:3");

    companion object {
        fun fromId(id: String): VideoAspectMode =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: FIT
    }
}

enum class VideoQualityCap(val id: String, val label: String, val maxHeight: Int, val maxBitrate: Int) {
    HIGHEST("highest", "Cao nhất", Int.MAX_VALUE, Int.MAX_VALUE),
    AUTO("auto", "Tự động", Int.MAX_VALUE, Int.MAX_VALUE),
    P1080("1080p", "1080p", 1080, 10_000_000),
    P720("720p", "720p", 720, 4_500_000),
    P480("480p", "480p", 480, 2_000_000);

    companion object {
        fun fromId(id: String): VideoQualityCap =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: AUTO
    }
}

enum class ChannelHealth {
    UNKNOWN,
    ALIVE,
    DEAD
}

@Serializable
data class AppVersionHistoryEntry(
    val versionCode: Int = 0,
    val versionName: String = "",
    val date: String = "",
    val title: String = "",
    val category: String = "",
    val highlights: List<String> = emptyList(),
    val notes: String = ""
)

@Serializable
data class AppVersionInfo(
    val versionCode: Int = 4,
    val versionName: String = "4.0.0",
    val releaseNotes: String = "",
    val mobileApkUrl: String = "",
    val tvApkUrl: String = "",
    val releasedAt: String = "",
    val mobileSizeBytes: Long = 0L,
    val tvSizeBytes: Long = 0L,
    val history: List<AppVersionHistoryEntry> = emptyList()
)

@Serializable
data class CustomChannelSource(
    val id: String,
    val name: String,
    val kind: String = "url", // "url" or "file"
    val url: String = "",
    val fileName: String = "",
    val ispTag: String = "",
    val isAdult18Plus: Boolean = false,
    val enabled: Boolean = true,
    val channelCount: Int = 0,
    val updatedAtMs: Long = 0L
)

@Serializable
data class CompanionSyncPayload(
    val favoriteIds: List<String> = emptyList(),
    val parentalPin: String = "",
    val customChannels: List<Channel> = emptyList(),
    val customChannelSources: List<CustomChannelSource> = emptyList(),
    val seniorMode: Boolean? = null,
    val themeModeId: String? = null,
    val festiveThemeId: String? = null,
    val profiles: List<UserProfile> = emptyList(),
    val vodSources: List<VodApiSource> = emptyList(),
    val activeVodSourceId: String? = null,
    val savedVodRepos: List<VodRepoSubscription> = emptyList(),
    val vodDubbingConfig: com.quangln.tv.core.vod.VodDubbingConfig? = null,
    val vodShowAdultContent: Boolean? = null,
    val liveTvVietsubConfig: com.quangln.tv.core.player.LiveTvVietsubConfig? = null,
    val secureDnsModeId: String? = null,
    val deletedProfileIds: List<String> = emptyList(),
    val deletedCustomChannelIds: List<String> = emptyList(),
    val deletedCustomChannelSourceIds: List<String> = emptyList()
)

@Serializable
data class CastChannelPayload(
    val channel: Channel,
    val streamIndex: Int = 0
)
