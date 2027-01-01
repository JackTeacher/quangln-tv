package com.quangln.tv.core.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import com.quangln.tv.core.network.CloudSyncStateConfig
import com.quangln.tv.core.network.SecureDnsMode
import com.quangln.tv.core.player.LiveTvVietsubConfig
import com.quangln.tv.core.vod.VodApiSource
import com.quangln.tv.core.vod.VodDubbingConfig
import com.quangln.tv.core.vod.VodRepoSubscription

private val Context.quanglnDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "quangln_tv_prefs",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() }
)

data class UserSettings(
    val favoriteIds: Set<String> = setOf("vtv1", "vtv3", "htvsport", "htv7", "nhk"),
    val lastChannelId: String = "vtv1",
    val failFastSeconds: Int = 4,
    val hardwareDecode: Boolean = true,
    val sleepTimerMinutes: Int = 0,
    val accentTheme: AccentTheme = AccentTheme.CYAN,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val festiveTheme: FestiveTheme = FestiveTheme.NONE,
    val parentalPin: String = "1234",
    val lockedChannelIds: Set<String> = emptySet(),
    val forceTvMode: Boolean = false,
    val playlistUrl: String = DEFAULT_PLAYLIST_URL,
    val cachedWeather: WeatherInfo? = null,
    val customChannels: List<Channel> = emptyList(),
    val customChannelSources: List<CustomChannelSource> = emptyList(),
    val notes: List<QuickNote> = emptyList(),
    val reminders: List<ProgramReminder> = emptyList(),
    val dvrRecords: List<DvrRecord> = emptyList(),
    val profiles: List<UserProfile> = defaultProfiles(),
    val activeProfileId: String = "profile_default",
    val askProfileOnLaunch: Boolean = true,
    val smartRouterEnabled: Boolean = true,
    val autoFrameRate50Hz: Boolean = true,
    val dataSaverOn5g: Boolean = false,
    val upscaleMode: UpscaleMode = UpscaleMode.AUTO,
    val upscaleAuto720pOnly: Boolean = true,
    val upscaleSharpness: Float = 0.65f,
    val seniorMode: Boolean = false,
    val demoteDeadChannels: Boolean = true,
    val channelAspectModes: Map<String, String> = emptyMap(),
    val channelQualityCaps: Map<String, String> = emptyMap(),
    val versionCheckUrl: String = DEFAULT_VERSION_CHECK_URL,
    val vodSourceMode: String = "custom",
    val customVodApiUrl: String = "",
    val vodSources: List<VodApiSource> = emptyList(),
    val activeVodSourceId: String = "",
    val savedVodRepos: List<VodRepoSubscription> = emptyList(),
    val vodLockEnabled: Boolean = true,
    val vodPin: String = "000000",
    val vodAutoFailover: Boolean = true,
    val vodMultiSourceSearch: Boolean = true,
    val vodDubbingConfig: VodDubbingConfig = VodDubbingConfig(),
    val vodShowAdultContent: Boolean = false,
    val liveTvVietsubConfig: LiveTvVietsubConfig = LiveTvVietsubConfig(),
    val secureDnsMode: SecureDnsMode = SecureDnsMode.OFF,
    val cloudSyncConfig: CloudSyncStateConfig = CloudSyncStateConfig(),
    val deletedProfileIds: Set<String> = emptySet(),
    val deletedCustomChannelIds: Set<String> = emptySet(),
    val deletedCustomChannelSourceIds: Set<String> = emptySet(),
    val lockedProfileId: String = ""
) {
    companion object {
        const val DEFAULT_PLAYLIST_URL =
            "https://jackteacher.github.io/quangln-tv/channels.json"
        const val DEFAULT_VERSION_CHECK_URL =
            "https://jackteacher.github.io/quangln-tv/version.json"
        const val LEGACY_PLAYLIST_URL =
            "https://quangln.github.io/quangln-tv/channels.json"
        const val LEGACY_VERSION_CHECK_URL =
            "https://quangln.github.io/quangln-tv/version.json"

        fun defaultProfiles(): List<UserProfile> = listOf(
            UserProfile(
                id = "profile_default",
                name = "Người Dùng",
                avatarId = "brand",
                isKids = false,
                pin = "",
                favoriteIds = listOf("vtv1", "vtv3", "htvsport", "htv7", "nhk"),
                recentChannelIds = listOf("vtv1", "vtv3", "htv7", "htv9", "thvl1", "nhk"),
                lastChannelId = "vtv1"
            ),
            UserProfile(
                id = "profile_quang",
                name = "Quang LN",
                avatarId = "shiba",
                isKids = false,
                pin = "",
                favoriteIds = listOf("vtv1", "vtv2", "vtv3", "bloomberg", "nhk"),
                recentChannelIds = listOf("vtv1", "bloomberg", "nhk", "vtv3"),
                lastChannelId = "vtv1"
            ),
            UserProfile(
                id = "profile_kids",
                name = "Trẻ em",
                avatarId = "girl",
                isKids = true,
                pin = "",
                favoriteIds = listOf("vtv7", "vtv5", "htv7"),
                recentChannelIds = listOf("vtv7", "vtv5", "htv7"),
                lastChannelId = "vtv7",
                mode = ProfileMode.KIDS.id,
                dailyQuotaMinutes = 60,
                bedtimeEnabled = true,
                bedtimeStartHHmm = "21:30"
            ),
            UserProfile(
                id = "profile_family",
                name = "Gia đình",
                avatarId = "grandpa",
                isKids = false,
                pin = "",
                favoriteIds = listOf("vtv1", "vtv2", "thvl1", "htv9"),
                recentChannelIds = listOf("vtv1", "vtv2", "thvl1", "htv9"),
                lastChannelId = "vtv1"
            ),
            UserProfile(
                id = "profile_guest",
                name = "Khách",
                avatarId = "boy",
                isKids = false,
                pin = "",
                favoriteIds = listOf("vtv1", "vtv3", "nhk"),
                recentChannelIds = listOf("vtv1", "vtv3", "nhk"),
                lastChannelId = "vtv1",
                mode = ProfileMode.GUEST.id
            )
        )
    }
}

class AppPreferences(private val context: Context) {

    companion object {
        const val VOD_QUALITY_PREF_KEY = "__vod_default__"
    }

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private object Keys {
        val FAVORITES = stringSetPreferencesKey("favorite_ids")
        val LAST_CHANNEL = stringPreferencesKey("last_channel_id")
        val FAIL_FAST_SEC = intPreferencesKey("fail_fast_seconds")
        val HW_DECODE = booleanPreferencesKey("hardware_decode")
        val SLEEP_MINUTES = intPreferencesKey("sleep_timer_minutes")
        val ACCENT_THEME = stringPreferencesKey("accent_theme")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val FESTIVE_THEME = stringPreferencesKey("festive_theme")
        val PARENTAL_PIN = stringPreferencesKey("parental_pin")
        val LOCKED_CHANNELS = stringSetPreferencesKey("locked_channel_ids")
        val FORCE_TV_MODE = booleanPreferencesKey("force_tv_mode")
        val PLAYLIST_URL = stringPreferencesKey("playlist_url")
        val CACHED_WEATHER_JSON = stringPreferencesKey("cached_weather_json")
        val CUSTOM_CHANNELS = stringPreferencesKey("custom_channels_json")
        val CUSTOM_CHANNEL_SOURCES = stringPreferencesKey("custom_channel_sources")
        val NOTES = stringPreferencesKey("quick_notes_json")
        val REMINDERS = stringPreferencesKey("reminders_json")
        val DVR_RECORDS = stringPreferencesKey("dvr_records_json")
        val PROFILES_JSON = stringPreferencesKey("user_profiles_json")
        val ACTIVE_PROFILE_ID = stringPreferencesKey("active_profile_id")
        val ASK_PROFILE_ON_LAUNCH = booleanPreferencesKey("ask_profile_on_launch")
        val SMART_ROUTER_ENABLED = booleanPreferencesKey("smart_router_enabled")
        val AUTO_FRAME_RATE_50HZ = booleanPreferencesKey("auto_frame_rate_50hz")
        val DATA_SAVER_5G = booleanPreferencesKey("data_saver_5g")
        val UPSCALE_MODE = stringPreferencesKey("upscale_mode")
        val UPSCALE_AUTO_720P = booleanPreferencesKey("upscale_auto_720p")
        val UPSCALE_SHARPNESS = floatPreferencesKey("upscale_sharpness")
        val SENIOR_MODE = booleanPreferencesKey("senior_mode")
        val DEMOTE_DEAD_CHANNELS = booleanPreferencesKey("demote_dead_channels")
        val CHANNEL_ASPECT_MODES = stringPreferencesKey("channel_aspect_modes_json")
        val CHANNEL_QUALITY_CAPS = stringPreferencesKey("channel_quality_caps_json")
        val VERSION_CHECK_URL = stringPreferencesKey("version_check_url")
        val VOD_SOURCE_MODE = stringPreferencesKey("vod_source_mode")
        val CUSTOM_VOD_API_URL = stringPreferencesKey("custom_vod_api_url")
        val VOD_SOURCES_JSON = stringPreferencesKey("vod_sources_json")
        val ACTIVE_VOD_SOURCE_ID = stringPreferencesKey("active_vod_source_id")
        val VOD_REPOS_JSON = stringPreferencesKey("vod_repos_json")
        val VOD_LOCK_ENABLED = booleanPreferencesKey("vod_lock_enabled")
        val VOD_PIN = stringPreferencesKey("vod_pin_6")
        val VOD_AUTO_FAILOVER = booleanPreferencesKey("vod_auto_failover")
        val VOD_MULTI_SOURCE_SEARCH = booleanPreferencesKey("vod_multi_source_search")
        val VOD_DUBBING_CONFIG_JSON = stringPreferencesKey("vod_dubbing_config_json")
        val VOD_SHOW_ADULT_CONTENT = booleanPreferencesKey("vod_show_adult_content")
        val LIVE_TV_VIETSUB_JSON = stringPreferencesKey("live_tv_vietsub_json")
        val SECURE_DNS_MODE = stringPreferencesKey("secure_dns_mode")
        val CLOUD_SYNC_CONFIG_JSON = stringPreferencesKey("cloud_sync_config_json")
        val DELETED_PROFILE_IDS = stringSetPreferencesKey("deleted_profile_ids")
        val DELETED_CUSTOM_CHANNEL_IDS = stringSetPreferencesKey("deleted_custom_channel_ids")
        val DELETED_CUSTOM_CHANNEL_SOURCE_IDS = stringSetPreferencesKey("deleted_custom_channel_source_ids")
        val LOCKED_PROFILE_ID = stringPreferencesKey("locked_profile_id")
    }

    val settingsFlow: Flow<UserSettings> = context.quanglnDataStore.data
        .catch { emit(emptyPreferences()) }
        .map { prefs ->
            runCatching {
                val legacyVodUrl = (prefs[Keys.CUSTOM_VOD_API_URL] ?: "").trim()
                val validLegacyUrl = legacyVodUrl.takeIf {
                    (it.startsWith("http://") || it.startsWith("https://")) &&
                        !it.contains("archive.org", ignoreCase = true)
                }.orEmpty()
                val decodedVodSources = decodeList<VodApiSource>(prefs[Keys.VOD_SOURCES_JSON])
                    .filterNot { it.id == "archive_default" || it.baseUrl.contains("archive.org", ignoreCase = true) }
                val resolvedVodSources = if (decodedVodSources.isEmpty() && validLegacyUrl.isNotBlank()) {
                    listOf(VodApiSource(id = "vod_legacy", name = "API tùy chỉnh", baseUrl = validLegacyUrl, modeId = "custom"))
                } else {
                    decodedVodSources
                }
                val storedActiveVodId = prefs[Keys.ACTIVE_VOD_SOURCE_ID].orEmpty()
                val resolvedActiveVodId = storedActiveVodId.takeIf { id ->
                    resolvedVodSources.any { it.id == id }
                } ?: (resolvedVodSources.firstOrNull { it.enabled }?.id ?: resolvedVodSources.firstOrNull()?.id.orEmpty())
                val rawVodPin = prefs[Keys.VOD_PIN].orEmpty().filter(Char::isDigit)
                val resolvedVodPin = if (rawVodPin.length == 6) rawVodPin else "000000"
                val storedPlaylist = prefs[Keys.PLAYLIST_URL]
                val resolvedPlaylistUrl = if (storedPlaylist.isNullOrBlank() || storedPlaylist == UserSettings.LEGACY_PLAYLIST_URL) {
                    UserSettings.DEFAULT_PLAYLIST_URL
                } else {
                    storedPlaylist
                }
                val storedVersionUrl = prefs[Keys.VERSION_CHECK_URL]
                val resolvedVersionCheckUrl = if (storedVersionUrl.isNullOrBlank() || storedVersionUrl == UserSettings.LEGACY_VERSION_CHECK_URL) {
                    UserSettings.DEFAULT_VERSION_CHECK_URL
                } else {
                    storedVersionUrl
                }

                UserSettings(
                    favoriteIds = prefs[Keys.FAVORITES] ?: setOf("vtv1", "vtv3", "htvsport", "htv7", "nhk"),
                    lastChannelId = prefs[Keys.LAST_CHANNEL] ?: "vtv1",
                    failFastSeconds = (prefs[Keys.FAIL_FAST_SEC] ?: 4).coerceIn(2, 10),
                    hardwareDecode = prefs[Keys.HW_DECODE] ?: true,
                    sleepTimerMinutes = prefs[Keys.SLEEP_MINUTES] ?: 0,
                    accentTheme = AccentTheme.fromId(prefs[Keys.ACCENT_THEME] ?: "cyan"),
                    themeMode = ThemeMode.fromId(prefs[Keys.THEME_MODE] ?: "dark"),
                    festiveTheme = FestiveTheme.fromId(prefs[Keys.FESTIVE_THEME] ?: "none"),
                    parentalPin = prefs[Keys.PARENTAL_PIN] ?: "1234",
                    lockedChannelIds = prefs[Keys.LOCKED_CHANNELS] ?: emptySet(),
                    forceTvMode = prefs[Keys.FORCE_TV_MODE] ?: false,
                    playlistUrl = resolvedPlaylistUrl,
                    cachedWeather = prefs[Keys.CACHED_WEATHER_JSON]?.let { raw ->
                        runCatching { json.decodeFromString<WeatherInfo>(raw) }.getOrNull()
                    },
                    customChannels = decodeList(prefs[Keys.CUSTOM_CHANNELS]),
                    customChannelSources = decodeList(prefs[Keys.CUSTOM_CHANNEL_SOURCES]),
                    notes = decodeList(prefs[Keys.NOTES]),
                    reminders = decodeList(prefs[Keys.REMINDERS]),
                    dvrRecords = decodeList(prefs[Keys.DVR_RECORDS]),
                    profiles = decodeList<UserProfile>(prefs[Keys.PROFILES_JSON]).ifEmpty { UserSettings.defaultProfiles() },
                    activeProfileId = prefs[Keys.ACTIVE_PROFILE_ID] ?: "profile_default",
                    askProfileOnLaunch = prefs[Keys.ASK_PROFILE_ON_LAUNCH] ?: true,
                    smartRouterEnabled = prefs[Keys.SMART_ROUTER_ENABLED] ?: true,
                    autoFrameRate50Hz = prefs[Keys.AUTO_FRAME_RATE_50HZ] ?: true,
                    dataSaverOn5g = prefs[Keys.DATA_SAVER_5G] ?: false,
                    upscaleMode = UpscaleMode.fromId(prefs[Keys.UPSCALE_MODE] ?: "auto"),
                    upscaleAuto720pOnly = prefs[Keys.UPSCALE_AUTO_720P] ?: true,
                    upscaleSharpness = (prefs[Keys.UPSCALE_SHARPNESS] ?: 0.65f).coerceIn(0.2f, 1.0f),
                    seniorMode = prefs[Keys.SENIOR_MODE] ?: false,
                    demoteDeadChannels = prefs[Keys.DEMOTE_DEAD_CHANNELS] ?: true,
                    channelAspectModes = decodeMap(prefs[Keys.CHANNEL_ASPECT_MODES]),
                    channelQualityCaps = decodeMap(prefs[Keys.CHANNEL_QUALITY_CAPS]),
                    versionCheckUrl = resolvedVersionCheckUrl,
                    vodSourceMode = "custom",
                    customVodApiUrl = validLegacyUrl,
                    vodSources = resolvedVodSources,
                    activeVodSourceId = resolvedActiveVodId,
                    savedVodRepos = decodeList(prefs[Keys.VOD_REPOS_JSON]),
                    vodLockEnabled = prefs[Keys.VOD_LOCK_ENABLED] ?: true,
                    vodPin = resolvedVodPin,
                    vodAutoFailover = prefs[Keys.VOD_AUTO_FAILOVER] ?: true,
                    vodMultiSourceSearch = prefs[Keys.VOD_MULTI_SOURCE_SEARCH] ?: true,
                    vodDubbingConfig = prefs[Keys.VOD_DUBBING_CONFIG_JSON]?.let { raw ->
                        runCatching { json.decodeFromString<VodDubbingConfig>(raw) }.getOrNull()
                    } ?: VodDubbingConfig(),
                    vodShowAdultContent = prefs[Keys.VOD_SHOW_ADULT_CONTENT] ?: false,
                    liveTvVietsubConfig = prefs[Keys.LIVE_TV_VIETSUB_JSON]?.let { raw ->
                        runCatching { json.decodeFromString<LiveTvVietsubConfig>(raw) }.getOrNull()
                    } ?: LiveTvVietsubConfig(),
                    secureDnsMode = SecureDnsMode.fromId(prefs[Keys.SECURE_DNS_MODE] ?: "off"),
                    cloudSyncConfig = prefs[Keys.CLOUD_SYNC_CONFIG_JSON]?.let { raw ->
                        runCatching { json.decodeFromString<CloudSyncStateConfig>(raw) }.getOrNull()
                    } ?: CloudSyncStateConfig(),
                    deletedProfileIds = prefs[Keys.DELETED_PROFILE_IDS] ?: emptySet(),
                    deletedCustomChannelIds = prefs[Keys.DELETED_CUSTOM_CHANNEL_IDS] ?: emptySet(),
                    deletedCustomChannelSourceIds = prefs[Keys.DELETED_CUSTOM_CHANNEL_SOURCE_IDS] ?: emptySet(),
                    lockedProfileId = prefs[Keys.LOCKED_PROFILE_ID].orEmpty()
                )
            }.getOrElse { UserSettings() }
        }

    suspend fun toggleFavorite(channelId: String) {
        context.quanglnDataStore.edit { prefs ->
            val current = prefs[Keys.FAVORITES] ?: setOf("vtv1", "vtv3", "htvsport", "htv7", "nhk")
            prefs[Keys.FAVORITES] = if (channelId in current) current - channelId else current + channelId
        }
    }

    suspend fun setLastChannel(channelId: String) {
        context.quanglnDataStore.edit { prefs ->
            prefs[Keys.LAST_CHANNEL] = channelId
        }
    }

    suspend fun setFailFastSeconds(seconds: Int) {
        context.quanglnDataStore.edit { prefs ->
            prefs[Keys.FAIL_FAST_SEC] = seconds.coerceIn(2, 10)
        }
    }

    suspend fun setHardwareDecode(enabled: Boolean) {
        context.quanglnDataStore.edit { prefs ->
            prefs[Keys.HW_DECODE] = enabled
        }
    }

    suspend fun setSleepTimerMinutes(minutes: Int) {
        context.quanglnDataStore.edit { prefs ->
            prefs[Keys.SLEEP_MINUTES] = minutes.coerceAtLeast(0)
        }
    }

    suspend fun setAccentTheme(theme: AccentTheme) {
        context.quanglnDataStore.edit { prefs ->
            prefs[Keys.ACCENT_THEME] = theme.id
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.quanglnDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.id
        }
    }

    suspend fun setFestiveTheme(theme: FestiveTheme) {
        context.quanglnDataStore.edit { prefs ->
            prefs[Keys.FESTIVE_THEME] = theme.id
        }
    }

    suspend fun setParentalPin(pin: String) {
        context.quanglnDataStore.edit { prefs ->
            prefs[Keys.PARENTAL_PIN] = pin
        }
    }

    suspend fun toggleChannelLock(channelId: String) {
        context.quanglnDataStore.edit { prefs ->
            val current = prefs[Keys.LOCKED_CHANNELS] ?: emptySet()
            prefs[Keys.LOCKED_CHANNELS] = if (channelId in current) current - channelId else current + channelId
        }
    }

    suspend fun setChannelsLocked(channelIds: Set<String>, locked: Boolean) {
        if (channelIds.isEmpty()) return
        context.quanglnDataStore.edit { prefs ->
            val current = prefs[Keys.LOCKED_CHANNELS] ?: emptySet()
            prefs[Keys.LOCKED_CHANNELS] = if (locked) current + channelIds else current - channelIds
        }
    }

    private fun normalizeTombstones(ids: Collection<String>, maxCount: Int): Set<String> {
        val cleaned = ids.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        return if (cleaned.size > maxCount) cleaned.takeLast(maxCount).toSet() else cleaned.toSet()
    }

    suspend fun deleteCustomChannelsAndCleanup(remainingChannels: List<Channel>, removedIds: Set<String>) {
        context.quanglnDataStore.edit { prefs ->
            prefs[Keys.CUSTOM_CHANNELS] = json.encodeToString(remainingChannels)
            val cleanedRemoved = removedIds.map { it.trim() }.filter { it.isNotEmpty() }.toSet()
            if (cleanedRemoved.isNotEmpty()) {
                val currentLocked = prefs[Keys.LOCKED_CHANNELS] ?: emptySet()
                prefs[Keys.LOCKED_CHANNELS] = currentLocked - cleanedRemoved
                val currentDeleted = prefs[Keys.DELETED_CUSTOM_CHANNEL_IDS] ?: emptySet()
                prefs[Keys.DELETED_CUSTOM_CHANNEL_IDS] = normalizeTombstones(currentDeleted + cleanedRemoved, 1000)
            }
        }
    }

    suspend fun deleteCustomChannelSourceAndCleanup(
        remainingChannels: List<Channel>,
        remainingSources: List<CustomChannelSource>,
        removedSourceId: String,
        removedChannelIds: Set<String>
    ) {
        context.quanglnDataStore.edit { prefs ->
            prefs[Keys.CUSTOM_CHANNELS] = json.encodeToString(remainingChannels)
            prefs[Keys.CUSTOM_CHANNEL_SOURCES] = json.encodeToString(remainingSources)
            val cleanedRemovedChannels = removedChannelIds.map { it.trim() }.filter { it.isNotEmpty() }.toSet()
            if (cleanedRemovedChannels.isNotEmpty()) {
                val currentLocked = prefs[Keys.LOCKED_CHANNELS] ?: emptySet()
                prefs[Keys.LOCKED_CHANNELS] = currentLocked - cleanedRemovedChannels
            }
            val cleanSourceId = removedSourceId.trim()
            if (cleanSourceId.isNotEmpty()) {
                val currentDeletedSources = prefs[Keys.DELETED_CUSTOM_CHANNEL_SOURCE_IDS] ?: emptySet()
                prefs[Keys.DELETED_CUSTOM_CHANNEL_SOURCE_IDS] = normalizeTombstones(currentDeletedSources + cleanSourceId, 200)
            }
        }
    }

    suspend fun setForceTvMode(force: Boolean) {
        context.quanglnDataStore.edit { prefs ->
            prefs[Keys.FORCE_TV_MODE] = force
        }
    }

    suspend fun setPlaylistUrl(url: String) {
        context.quanglnDataStore.edit { prefs ->
            prefs[Keys.PLAYLIST_URL] = url.trim()
        }
    }

    suspend fun saveCachedWeather(info: WeatherInfo) {
        context.quanglnDataStore.edit { prefs ->
            prefs[Keys.CACHED_WEATHER_JSON] = json.encodeToString(info)
        }
    }

    suspend fun saveCustomChannels(
        channels: List<Channel>,
        restoredChannelIds: Set<String> = emptySet()
    ) {
        context.quanglnDataStore.edit { prefs ->
            prefs[Keys.CUSTOM_CHANNELS] = json.encodeToString(channels)
            val restored = restoredChannelIds.map { it.trim() }.filter { it.isNotEmpty() }.toSet()
            if (restored.isNotEmpty()) {
                val currentDeleted = prefs[Keys.DELETED_CUSTOM_CHANNEL_IDS] ?: emptySet()
                prefs[Keys.DELETED_CUSTOM_CHANNEL_IDS] = currentDeleted - restored
            }
        }
    }

    suspend fun saveCustomChannelSources(sources: List<CustomChannelSource>) {
        context.quanglnDataStore.edit { prefs ->
            prefs[Keys.CUSTOM_CHANNEL_SOURCES] = json.encodeToString(sources)
        }
    }

    suspend fun saveCustomChannelsAndSources(
        channels: List<Channel>,
        sources: List<CustomChannelSource>,
        restoredChannelIds: Set<String> = emptySet(),
        restoredSourceIds: Set<String> = emptySet()
    ) {
        context.quanglnDataStore.edit { prefs ->
            prefs[Keys.CUSTOM_CHANNELS] = json.encodeToString(channels)
            prefs[Keys.CUSTOM_CHANNEL_SOURCES] = json.encodeToString(sources)
            val restoredCh = restoredChannelIds.map { it.trim() }.filter { it.isNotEmpty() }.toSet()
            if (restoredCh.isNotEmpty()) {
                val currentDeleted = prefs[Keys.DELETED_CUSTOM_CHANNEL_IDS] ?: emptySet()
                prefs[Keys.DELETED_CUSTOM_CHANNEL_IDS] = currentDeleted - restoredCh
            }
            val restoredSrc = restoredSourceIds.map { it.trim() }.filter { it.isNotEmpty() }.toSet()
            if (restoredSrc.isNotEmpty()) {
                val currentDeletedSrc = prefs[Keys.DELETED_CUSTOM_CHANNEL_SOURCE_IDS] ?: emptySet()
                prefs[Keys.DELETED_CUSTOM_CHANNEL_SOURCE_IDS] = currentDeletedSrc - restoredSrc
            }
        }
    }

    suspend fun applyMergedCustomChannelsAndSources(
        channels: List<Channel>,
        sources: List<CustomChannelSource>,
        deletedChannelIds: Set<String>,
        deletedSourceIds: Set<String>
    ) {
        val cleanDeletedCh = normalizeTombstones(deletedChannelIds, 1000)
        val cleanDeletedSrc = normalizeTombstones(deletedSourceIds, 200)
        context.quanglnDataStore.edit { prefs ->
            prefs[Keys.CUSTOM_CHANNELS] = json.encodeToString(channels)
            prefs[Keys.CUSTOM_CHANNEL_SOURCES] = json.encodeToString(sources)
            prefs[Keys.DELETED_CUSTOM_CHANNEL_IDS] = cleanDeletedCh
            prefs[Keys.DELETED_CUSTOM_CHANNEL_SOURCE_IDS] = cleanDeletedSrc
            if (cleanDeletedCh.isNotEmpty()) {
                val currentLocked = prefs[Keys.LOCKED_CHANNELS] ?: emptySet()
                prefs[Keys.LOCKED_CHANNELS] = currentLocked - cleanDeletedCh
            }
        }
    }

    suspend fun saveNotes(notes: List<QuickNote>) {
        context.quanglnDataStore.edit { prefs ->
            prefs[Keys.NOTES] = json.encodeToString(notes)
        }
    }

    suspend fun saveReminders(reminders: List<ProgramReminder>) {
        context.quanglnDataStore.edit { prefs ->
            prefs[Keys.REMINDERS] = json.encodeToString(reminders)
        }
    }

    suspend fun saveDvrRecords(records: List<DvrRecord>) {
        context.quanglnDataStore.edit { prefs ->
            prefs[Keys.DVR_RECORDS] = json.encodeToString(records)
        }
    }

    suspend fun saveProfiles(profiles: List<UserProfile>) {
        context.quanglnDataStore.edit { prefs ->
            prefs[Keys.PROFILES_JSON] = json.encodeToString(profiles)
        }
    }

    suspend fun setActiveProfileId(profileId: String) {
        context.quanglnDataStore.edit { prefs ->
            prefs[Keys.ACTIVE_PROFILE_ID] = profileId
        }
    }

    suspend fun setAskProfileOnLaunch(enabled: Boolean) {
        context.quanglnDataStore.edit { prefs ->
            prefs[Keys.ASK_PROFILE_ON_LAUNCH] = enabled
        }
    }

    suspend fun saveDeletedProfileIds(ids: Set<String>) {
        context.quanglnDataStore.edit { prefs ->
            prefs[Keys.DELETED_PROFILE_IDS] = ids.map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        }
    }

    suspend fun setLockedProfileId(profileId: String) {
        context.quanglnDataStore.edit { prefs ->
            prefs[Keys.LOCKED_PROFILE_ID] = profileId.trim()
        }
    }

    suspend fun setSmartRouterEnabled(enabled: Boolean) {
        context.quanglnDataStore.edit { prefs ->
            prefs[Keys.SMART_ROUTER_ENABLED] = enabled
        }
    }

    suspend fun setAutoFrameRate50Hz(enabled: Boolean) {
        context.quanglnDataStore.edit { prefs ->
            prefs[Keys.AUTO_FRAME_RATE_50HZ] = enabled
        }
    }

    suspend fun setDataSaverOn5g(enabled: Boolean) {
        context.quanglnDataStore.edit { prefs ->
            prefs[Keys.DATA_SAVER_5G] = enabled
        }
    }

    suspend fun setUpscaleMode(mode: UpscaleMode) {
        context.quanglnDataStore.edit { prefs ->
            prefs[Keys.UPSCALE_MODE] = mode.id
        }
    }

    suspend fun setUpscaleAuto720pOnly(enabled: Boolean) {
        context.quanglnDataStore.edit { prefs ->
            prefs[Keys.UPSCALE_AUTO_720P] = enabled
        }
    }

    suspend fun setUpscaleSharpness(sharpness: Float) {
        context.quanglnDataStore.edit { prefs ->
            prefs[Keys.UPSCALE_SHARPNESS] = sharpness.coerceIn(0.2f, 1.0f)
        }
    }

    suspend fun setFavorites(ids: Set<String>) {
        context.quanglnDataStore.edit { prefs ->
            prefs[Keys.FAVORITES] = ids
        }
    }

    suspend fun setSeniorMode(enabled: Boolean) {
        context.quanglnDataStore.edit { prefs ->
            prefs[Keys.SENIOR_MODE] = enabled
        }
    }

    suspend fun setDemoteDeadChannels(enabled: Boolean) {
        context.quanglnDataStore.edit { prefs ->
            prefs[Keys.DEMOTE_DEAD_CHANNELS] = enabled
        }
    }

    suspend fun setChannelAspectMode(channelId: String, mode: VideoAspectMode) {
        context.quanglnDataStore.edit { prefs ->
            val map = decodeMap(prefs[Keys.CHANNEL_ASPECT_MODES]).toMutableMap()
            if (mode == VideoAspectMode.FIT) map.remove(channelId) else map[channelId] = mode.id
            prefs[Keys.CHANNEL_ASPECT_MODES] = json.encodeToString(map)
        }
    }

    suspend fun setChannelQualityCap(channelId: String, cap: VideoQualityCap) {
        context.quanglnDataStore.edit { prefs ->
            val map = decodeMap(prefs[Keys.CHANNEL_QUALITY_CAPS]).toMutableMap()
            val defaultCap = if (channelId == VOD_QUALITY_PREF_KEY) VideoQualityCap.HIGHEST else VideoQualityCap.AUTO
            if (cap == defaultCap) map.remove(channelId) else map[channelId] = cap.id
            prefs[Keys.CHANNEL_QUALITY_CAPS] = json.encodeToString(map)
        }
    }

    suspend fun setVodConfig(mode: String, customApiUrl: String) {
        context.quanglnDataStore.edit { prefs ->
            prefs[Keys.VOD_SOURCE_MODE] = mode.trim().ifBlank { "custom" }
            prefs[Keys.CUSTOM_VOD_API_URL] = customApiUrl.trim()
        }
    }

    suspend fun saveVodSources(sources: List<VodApiSource>, activeId: String) {
        context.quanglnDataStore.edit { prefs ->
            val cleaned = sources
                .filterNot { it.id == "archive_default" || it.baseUrl.contains("archive.org", ignoreCase = true) }
                .distinctBy { it.id }
            prefs[Keys.VOD_SOURCES_JSON] = json.encodeToString(cleaned)
            val resolvedId = activeId.takeIf { id -> cleaned.any { it.id == id } }
                ?: (cleaned.firstOrNull { it.enabled }?.id ?: cleaned.firstOrNull()?.id.orEmpty())
            prefs[Keys.ACTIVE_VOD_SOURCE_ID] = resolvedId
            val activeSrc = cleaned.firstOrNull { it.id == resolvedId }
            prefs[Keys.VOD_SOURCE_MODE] = "custom"
            prefs[Keys.CUSTOM_VOD_API_URL] = activeSrc?.baseUrl.orEmpty()
        }
    }

    suspend fun setActiveVodSource(activeId: String) {
        context.quanglnDataStore.edit { prefs ->
            val current = decodeList<VodApiSource>(prefs[Keys.VOD_SOURCES_JSON])
                .filterNot { it.id == "archive_default" || it.baseUrl.contains("archive.org", ignoreCase = true) }
            val resolvedId = activeId.takeIf { id -> current.any { it.id == id } }
                ?: (current.firstOrNull { it.enabled }?.id ?: current.firstOrNull()?.id.orEmpty())
            prefs[Keys.ACTIVE_VOD_SOURCE_ID] = resolvedId
            val activeSrc = current.firstOrNull { it.id == resolvedId }
            prefs[Keys.VOD_SOURCE_MODE] = "custom"
            prefs[Keys.CUSTOM_VOD_API_URL] = activeSrc?.baseUrl.orEmpty()
        }
    }

    suspend fun setVodPin(pin: String) {
        val clean = pin.filter(Char::isDigit)
        if (clean.length != 6) return
        context.quanglnDataStore.edit { prefs ->
            prefs[Keys.VOD_PIN] = clean
        }
    }

    suspend fun setVodLockEnabled(enabled: Boolean) {
        context.quanglnDataStore.edit { prefs ->
            prefs[Keys.VOD_LOCK_ENABLED] = enabled
        }
    }

    suspend fun setVodAutoFailover(enabled: Boolean) {
        context.quanglnDataStore.edit { prefs ->
            prefs[Keys.VOD_AUTO_FAILOVER] = enabled
        }
    }

    suspend fun setVodMultiSourceSearch(enabled: Boolean) {
        context.quanglnDataStore.edit { prefs ->
            prefs[Keys.VOD_MULTI_SOURCE_SEARCH] = enabled
        }
    }

    suspend fun setVodDubbingConfig(config: VodDubbingConfig) {
        context.quanglnDataStore.edit { prefs ->
            prefs[Keys.VOD_DUBBING_CONFIG_JSON] = json.encodeToString(config)
        }
    }

    suspend fun saveVodRepos(repos: List<VodRepoSubscription>) {
        context.quanglnDataStore.edit { prefs ->
            val cleaned = repos.distinctBy { it.repoUrl.trim().trimEnd('/').lowercase() }
            prefs[Keys.VOD_REPOS_JSON] = json.encodeToString(cleaned)
        }
    }

    suspend fun setLiveTvVietsubConfig(config: LiveTvVietsubConfig) {
        context.quanglnDataStore.edit { prefs ->
            prefs[Keys.LIVE_TV_VIETSUB_JSON] = json.encodeToString(config)
        }
    }

    suspend fun setVodShowAdultContent(show: Boolean) {
        context.quanglnDataStore.edit { prefs ->
            prefs[Keys.VOD_SHOW_ADULT_CONTENT] = show
        }
    }

    suspend fun setSecureDnsMode(mode: SecureDnsMode) {
        context.quanglnDataStore.edit { prefs ->
            prefs[Keys.SECURE_DNS_MODE] = mode.id
        }
    }

    suspend fun saveCloudSyncConfig(config: CloudSyncStateConfig) {
        context.quanglnDataStore.edit { prefs ->
            prefs[Keys.CLOUD_SYNC_CONFIG_JSON] = json.encodeToString(config)
        }
    }

    private inline fun <reified T> decodeList(raw: String?): List<T> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching { json.decodeFromString<List<T>>(raw) }.getOrDefault(emptyList())
    }

    private fun decodeMap(raw: String?): Map<String, String> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching { json.decodeFromString<Map<String, String>>(raw) }.getOrDefault(emptyMap())
    }
}
