package com.quangln.tv.ui.shared

import android.app.Application
import android.view.SurfaceView
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.quangln.tv.BuildConfig
import com.quangln.tv.core.data.AccentTheme
import com.quangln.tv.core.data.FestiveTheme
import com.quangln.tv.core.data.AppPreferences
import com.quangln.tv.core.data.Channel
import com.quangln.tv.core.data.ChannelHealth
import com.quangln.tv.core.data.ChannelRepository
import com.quangln.tv.core.data.CompanionSyncPayload
import com.quangln.tv.core.data.CustomChannelSource
import com.quangln.tv.core.data.DiagnosticLog
import com.quangln.tv.core.data.DvrRecord
import com.quangln.tv.core.data.EpgProgram
import com.quangln.tv.core.data.EpgRepository
import com.quangln.tv.core.data.FootballLeague
import com.quangln.tv.core.data.FootballMatch
import com.quangln.tv.core.data.FootballRepository
import com.quangln.tv.core.data.FootballStandingRow
import com.quangln.tv.core.data.KidsLockReason
import com.quangln.tv.core.data.LogLevel
import com.quangln.tv.core.data.M3uParser
import com.quangln.tv.core.data.MultiViewPreset
import com.quangln.tv.core.data.ProfileMode
import com.quangln.tv.core.data.ProgramReminder
import com.quangln.tv.core.data.QuickNote
import com.quangln.tv.core.data.SnapshotItem
import com.quangln.tv.core.data.StreamSource
import com.quangln.tv.core.data.ThemeMode
import com.quangln.tv.core.data.UpscaleMode
import com.quangln.tv.core.data.UserProfile
import com.quangln.tv.core.data.UserSettings
import com.quangln.tv.core.data.VideoAspectMode
import com.quangln.tv.core.data.VideoQualityCap
import com.quangln.tv.core.data.WeatherInfo
import com.quangln.tv.core.data.WeatherRepository
import com.quangln.tv.core.network.AppSecureDns
import com.quangln.tv.core.network.AppUpdateChecker
import com.quangln.tv.core.network.CloudSyncClient
import com.quangln.tv.core.network.CloudSyncCrypto
import com.quangln.tv.core.network.CloudSyncMergeUtils
import com.quangln.tv.core.network.CloudSyncStateConfig
import com.quangln.tv.core.network.CloudSyncUiState
import com.quangln.tv.core.network.DEFAULT_CLOUD_SYNC_URL
import com.quangln.tv.core.network.DiscoveredTv
import com.quangln.tv.core.network.MobileCompanionClient
import com.quangln.tv.core.network.NetworkContextDetector
import com.quangln.tv.core.network.NetworkProfile
import com.quangln.tv.core.network.NetworkTransport
import com.quangln.tv.core.network.OtaDownloadState
import com.quangln.tv.core.network.PendingGoogleAuthState
import com.quangln.tv.core.network.SecureDnsMode
import com.quangln.tv.core.network.TvCompanionServer
import com.quangln.tv.core.vod.VOD_PRESET_SOURCES
import com.quangln.tv.core.vod.VodAdultContentFilter
import com.quangln.tv.core.vod.VodApiSource
import com.quangln.tv.core.vod.VodDubbingConfig
import com.quangln.tv.core.vod.VodItem
import com.quangln.tv.core.vod.VodPresetSource
import com.quangln.tv.core.vod.VodRepoPreview
import com.quangln.tv.core.vod.VodRepoSourceEntry
import com.quangln.tv.core.vod.VodRepoSubscription
import com.quangln.tv.core.vietsub.MobileLanAsrStatus
import com.quangln.tv.core.vietsub.VietsubModelsUiState
import com.quangln.tv.core.vietsub.ZeroApiVietsubRuntime
import com.quangln.tv.core.vod.VodRepository
import com.quangln.tv.core.vod.VodSourceGroup
import com.quangln.tv.core.vod.VodSubtitleController
import com.quangln.tv.core.vod.VodSubtitleTrackOption
import com.quangln.tv.core.vod.VodSubtitleUiState
import com.quangln.tv.core.vod.VodWatchProgress
import com.quangln.tv.core.vod.VodWatchProgressRules
import com.quangln.tv.core.vod.findMatchingFavorite
import com.quangln.tv.core.vod.toVodFavorite
import com.quangln.tv.core.network.UpdateCheckResult
import com.quangln.tv.core.player.DeviceUpscaleProfile
import com.quangln.tv.core.player.DeviceUpscaleProfiler
import com.quangln.tv.core.player.LiveTvVietsubConfig
import com.quangln.tv.core.player.LiveTvVietsubController
import com.quangln.tv.core.player.LiveTvVietsubUiState
import com.quangln.tv.core.player.MultiViewLayout
import com.quangln.tv.core.player.MultiWindowPlayerCoordinator
import com.quangln.tv.core.player.MultiWindowUiState
import com.quangln.tv.core.player.PlaybackKeepAliveService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

class QuanglnViewModel(application: Application) : AndroidViewModel(application) {

    private val channelRepo = ChannelRepository(application)
    private val epgRepo = EpgRepository()
    private val networkDetector = NetworkContextDetector(application)
    val networkProfile: StateFlow<NetworkProfile> = networkDetector.profile
    private val upscaleProfiler = DeviceUpscaleProfiler(application)
    val deviceUpscaleProfile: StateFlow<DeviceUpscaleProfile> = upscaleProfiler.profile
    val preferences = AppPreferences(application)
    val coordinator = MultiWindowPlayerCoordinator(application)
    val vietsubRuntime = ZeroApiVietsubRuntime(application)
    val vietsubModelsState: StateFlow<VietsubModelsUiState> = vietsubRuntime.modelsState
    val vietsubDiagnosticsState = vietsubRuntime.diagnosticsState
    val dubbingVoicesState: StateFlow<com.quangln.tv.core.vietsub.DubbingVoicesUiState> = vietsubRuntime.voicesState
    val mobileLanAsrStatus: StateFlow<MobileLanAsrStatus> = vietsubRuntime.lanAsrStatus
    private val vodSubtitleController = VodSubtitleController(
        context = application,
        localRuntime = vietsubRuntime,
        onDuckingChanged = { ducked, factor ->
            coordinator.controllers.firstOrNull()?.setDubDucking(ducked, factor)
        }
    )
    val vodSubtitleState: StateFlow<VodSubtitleUiState> = vodSubtitleController.state
    private val liveTvVietsubController = LiveTvVietsubController(
        context = application,
        localRuntime = vietsubRuntime,
        onDuckingChanged = { ducked, factor ->
            coordinator.controllers.firstOrNull()?.setDubDucking(ducked, factor)
        }
    )
    val liveTvVietsubState: StateFlow<LiveTvVietsubUiState> = liveTvVietsubController.state

    private val _baseChannels = MutableStateFlow<List<Channel>>(emptyList())
    private val _epgTimeline = MutableStateFlow<Map<String, List<EpgProgram>>>(emptyMap())
    val epgTimeline: StateFlow<Map<String, List<EpgProgram>>> = _epgTimeline.asStateFlow()

    private val _snapshots = MutableStateFlow<List<SnapshotItem>>(emptyList())
    val snapshots: StateFlow<List<SnapshotItem>> = _snapshots.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedGroup = MutableStateFlow("Tất cả")
    val selectedGroup: StateFlow<String> = _selectedGroup.asStateFlow()

    private val _showNerds = MutableStateFlow(false)
    val showNerds: StateFlow<Boolean> = _showNerds.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _pinUnlockedSession = MutableStateFlow(false)
    private val _vodUnlockedSession = MutableStateFlow(false)
    val vodUnlockedSession: StateFlow<Boolean> = _vodUnlockedSession.asStateFlow()
    private val _pendingLockedChannel = MutableStateFlow<Channel?>(null)
    val pendingLockedChannel: StateFlow<Channel?> = _pendingLockedChannel.asStateFlow()

    private val _cloudSyncUiState = MutableStateFlow(CloudSyncUiState())
    val cloudSyncUiState: StateFlow<CloudSyncUiState> = _cloudSyncUiState.asStateFlow()
    private val cloudJson = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val cloudHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .dns(AppSecureDns)
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
    }
    private val cloudSyncClient: CloudSyncClient by lazy { CloudSyncClient(cloudHttpClient) }
    private var tvCloudPairingJob: Job? = null
    private var cloudAutoPullDone = false

    private val _sleepRemainingSeconds = MutableStateFlow(0)
    val sleepRemainingSeconds: StateFlow<Int> = _sleepRemainingSeconds.asStateFlow()

    private val _speedtestStatus = MutableStateFlow("Chưa đo tốc độ mạng")
    val speedtestStatus: StateFlow<String> = _speedtestStatus.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _recentChannelIds = MutableStateFlow(
        listOf("vtv1", "vtv3", "htv7", "htv9", "thvl1", "nhk", "bloomberg")
    )
    val recentChannelIds: StateFlow<List<String>> = _recentChannelIds.asStateFlow()

    private val _liveWeather = MutableStateFlow(WeatherRepository.loadingPlaceholder())
    val liveWeather: StateFlow<WeatherInfo> = _liveWeather.asStateFlow()

    private val _isRefreshingWeather = MutableStateFlow(false)
    val isRefreshingWeather: StateFlow<Boolean> = _isRefreshingWeather.asStateFlow()

    private val _streamProbeResults = MutableStateFlow<Map<Int, StreamProbeResult>>(emptyMap())
    val streamProbeResults: StateFlow<Map<Int, StreamProbeResult>> = _streamProbeResults.asStateFlow()

    private val _isProbingStreams = MutableStateFlow(false)
    val isProbingStreams: StateFlow<Boolean> = _isProbingStreams.asStateFlow()

    private val _channelHealthMap = MutableStateFlow<Map<String, ChannelHealth>>(emptyMap())
    val channelHealthMap: StateFlow<Map<String, ChannelHealth>> = _channelHealthMap.asStateFlow()

    private val _isScanningHealth = MutableStateFlow(false)
    val isScanningHealth: StateFlow<Boolean> = _isScanningHealth.asStateFlow()

    private val _updateCheckResult = MutableStateFlow<UpdateCheckResult?>(null)
    val updateCheckResult: StateFlow<UpdateCheckResult?> = _updateCheckResult.asStateFlow()

    private val _isCheckingUpdate = MutableStateFlow(false)
    val isCheckingUpdate: StateFlow<Boolean> = _isCheckingUpdate.asStateFlow()

    private val _otaDownloadState = MutableStateFlow(OtaDownloadState())
    val otaDownloadState: StateFlow<OtaDownloadState> = _otaDownloadState.asStateFlow()
    private var otaDownloadJob: Job? = null

    private val _updatePromptDismissed = MutableStateFlow(false)
    val updatePromptDismissed: StateFlow<Boolean> = _updatePromptDismissed.asStateFlow()

    private val _tvCompanionUrl = MutableStateFlow<String?>(null)
    val tvCompanionUrl: StateFlow<String?> = _tvCompanionUrl.asStateFlow()

    private val _discoveredTvs = MutableStateFlow<List<DiscoveredTv>>(emptyList())
    val discoveredTvs: StateFlow<List<DiscoveredTv>> = _discoveredTvs.asStateFlow()

    private val _isDiscoveringTvs = MutableStateFlow(false)
    val isDiscoveringTvs: StateFlow<Boolean> = _isDiscoveringTvs.asStateFlow()

    private val _lastConnectedTvUrl = MutableStateFlow("")
    val lastConnectedTvUrl: StateFlow<String> = _lastConnectedTvUrl.asStateFlow()

    private val _footballSelectedLeague = MutableStateFlow(FootballRepository.supportedLeagues.first())
    val footballSelectedLeague: StateFlow<FootballLeague> = _footballSelectedLeague.asStateFlow()

    private val _footballMatches = MutableStateFlow<List<FootballMatch>>(emptyList())
    val footballMatches: StateFlow<List<FootballMatch>> = _footballMatches.asStateFlow()

    private val _footballStandings = MutableStateFlow<List<FootballStandingRow>>(emptyList())
    val footballStandings: StateFlow<List<FootballStandingRow>> = _footballStandings.asStateFlow()

    private val _isLoadingFootball = MutableStateFlow(false)
    val isLoadingFootball: StateFlow<Boolean> = _isLoadingFootball.asStateFlow()

    private val _footballError = MutableStateFlow<String?>(null)
    val footballError: StateFlow<String?> = _footballError.asStateFlow()

    private val footballMatchesCache = HashMap<String, Pair<Long, List<FootballMatch>>>()
    private val footballStandingsCache = HashMap<String, Pair<Long, List<FootballStandingRow>>>()
    private var footballLoadJob: Job? = null

    private var tvCompanionServer: TvCompanionServer? = null
    private var pendingGoogleOAuthState: String = ""
    private var cloudAutoSyncJob: Job? = null
    private val cloudSyncMutex = Mutex()
    @Volatile
    private var remoteMuted: Boolean = false
    private val firedReminderKeys = mutableSetOf<String>()
    private var onCompanionUiNavigate: ((String) -> Unit)? = null

    private val _hasSelectedProfileThisSession = MutableStateFlow(false)
    val hasSelectedProfileThisSession: StateFlow<Boolean> = _hasSelectedProfileThisSession.asStateFlow()

    private val _showLaunchSplash = MutableStateFlow(true)
    val showLaunchSplash: StateFlow<Boolean> = _showLaunchSplash.asStateFlow()

    private val _kidsLockReason = MutableStateFlow(KidsLockReason.NONE)
    val kidsLockReason: StateFlow<KidsLockReason> = _kidsLockReason.asStateFlow()

    @Volatile
    private var kidsBedtimeOverrideUntilMs: Long = 0L

    fun markLaunchSplashFinished() {
        _showLaunchSplash.value = false
    }

    private val surfaceViews = arrayOfNulls<SurfaceView>(4)
    private var sleepJob: Job? = null

    val settings: StateFlow<UserSettings> = preferences.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = UserSettings()
    )

    val activeProfile: StateFlow<UserProfile> = settings.map { s ->
        s.profiles.firstOrNull { it.id == s.activeProfileId } ?: s.profiles.first()
    }.stateIn(viewModelScope, SharingStarted.Eagerly, UserSettings.defaultProfiles().first())

    val allChannels: StateFlow<List<Channel>> = combine(_baseChannels, settings) { base, prefs ->
        val custom = M3uParser.filterVisibleCustomChannels(prefs.customChannels, prefs.customChannelSources)
        val isKidsActive = prefs.profiles.firstOrNull { it.id == prefs.activeProfileId }?.resolvedMode == ProfileMode.KIDS
        val merged = (custom + base).distinctBy { it.id }.map { ch ->
            ch.copy(locked = ch.locked || ch.id in prefs.lockedChannelIds)
        }
        when {
            isKidsActive -> merged.filterNot { it.isMatureOrAdult }
            !prefs.vodShowAdultContent -> merged.filterNot { it.isAdult18Plus }
            else -> merged
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val filteredChannels: StateFlow<List<Channel>> = combine(
        allChannels,
        _searchQuery,
        _selectedGroup,
        settings,
        _recentChannelIds,
        _channelHealthMap
    ) { args ->
        @Suppress("UNCHECKED_CAST")
        val channels = args[0] as List<Channel>
        val query = args[1] as String
        val group = args[2] as String
        val prefs = args[3] as UserSettings
        @Suppress("UNCHECKED_CAST")
        val recentIds = args[4] as List<String>
        @Suppress("UNCHECKED_CAST")
        val healthMap = args[5] as Map<String, ChannelHealth>

        val normQuery = M3uParser.normalizeVietnamese(query.trim())
        val activeProf = prefs.profiles.firstOrNull { it.id == prefs.activeProfileId } ?: prefs.profiles.firstOrNull()
        val isKidsActive = activeProf?.resolvedMode == ProfileMode.KIDS
        val base = channels.filter { ch ->
            val kidsOk = !isKidsActive || (
                !ch.locked && !ch.isMatureOrAdult && (
                    ch.group.equals("Thiếu nhi", ignoreCase = true) ||
                        ch.group.equals("Hoạt hình", ignoreCase = true) ||
                        ch.group.equals("Giáo dục", ignoreCase = true) ||
                        ch.group.equals("Khoa học", ignoreCase = true) ||
                        ch.id == "vtv7" ||
                        ch.id in prefs.favoriteIds
                    )
                )
            val groupOk = when (group) {
                "Tất cả" -> true
                "★ Yêu thích" -> ch.id in prefs.favoriteIds
                "Vừa xem" -> ch.id in recentIds
                "Nội dung 18+" -> ch.isAdult18Plus
                "Giải trí 16+" -> ch.isMature16Plus
                else -> ch.group == group
            }
            val queryOk = normQuery.isBlank() ||
                M3uParser.normalizeVietnamese(ch.name).contains(normQuery) ||
                M3uParser.normalizeVietnamese(ch.group).contains(normQuery) ||
                M3uParser.normalizeVietnamese(ch.id).contains(normQuery)
            kidsOk && groupOk && queryOk
        }
        val ordered = if (group == "Vừa xem") {
            base.sortedBy { ch -> recentIds.indexOf(ch.id).let { if (it < 0) Int.MAX_VALUE else it } }
        } else {
            base
        }
        if (prefs.demoteDeadChannels) {
            ordered.sortedBy { ch -> if (healthMap[ch.id] == ChannelHealth.DEAD) 1 else 0 }
        } else {
            ordered
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val playerUiState: StateFlow<MultiWindowUiState> = coordinator.uiState
    val diagnosticLogs: StateFlow<List<DiagnosticLog>> = coordinator.logs

    val multiViewPresets: List<MultiViewPreset> = listOf(
        MultiViewPreset(
            id = "news4",
            name = "Phòng Tin tức 4 Kênh",
            description = "Theo dõi song song Thời sự VN & Tài chính Quốc tế",
            layoutSlotCount = 4,
            channelIds = listOf("vtv1", "htv9", "nhk", "bloomberg")
        ),
        MultiViewPreset(
            id = "sport2",
            name = "Thể thao & Thời sự (2 Ô)",
            description = "Xem song song 2 kênh nổi bật cạnh nhau",
            layoutSlotCount = 2,
            channelIds = listOf("htvsport", "vtv1")
        ),
        MultiViewPreset(
            id = "focus3",
            name = "1 Chính + 2 Phụ (3 Ô)",
            description = "1 màn hình lớn trung tâm + 2 kênh giám sát bên phải",
            layoutSlotCount = 3,
            channelIds = listOf("vtv3", "vtv1", "bloomberg")
        ),
        MultiViewPreset(
            id = "family4",
            name = "Giải trí Gia đình (4 Ô)",
            description = "Tổng hợp Giải trí, Miền Tây & Quốc tế",
            layoutSlotCount = 4,
            channelIds = listOf("vtv3", "htv7", "thvl1", "nhk")
        )
    )

    init {
        coordinator.onUpscaleAutoDowngraded = { nextMode, msg ->
            viewModelScope.launch {
                preferences.setUpscaleMode(nextMode)
            }
            showToast(msg)
        }
        coordinator.onStreamHealthReported = { channelId, health, _ ->
            _channelHealthMap.update { current ->
                if (current[channelId] == health) current else current + (channelId to health)
            }
        }
        viewModelScope.launch {
            var lastAppliedPlayerSettingsKey: String? = null
            combine(settings, networkProfile, deviceUpscaleProfile) { s, net, hw ->
                Triple(s, net, hw)
            }.collect { (s, net, hw) ->
                AppSecureDns.mode = s.secureDnsMode
                if (!cloudAutoPullDone && s.cloudSyncConfig.isLoggedIn && s.cloudSyncConfig.autoSync) {
                    cloudAutoPullDone = true
                    cloudSyncNow(silent = true)
                }
                val isAuto = s.upscaleMode == UpscaleMode.AUTO
                val resolvedMode = if (isAuto) hw.recommendedMode else s.upscaleMode
                val activeChId = coordinator.uiState.value.slotStates
                    .getOrNull(coordinator.uiState.value.activeAudioSlot)?.channel?.id
                val activeCap = resolveQualityCap(s.channelQualityCaps, activeChId)
                val isCellular = net.transport == NetworkTransport.CELLULAR
                val nextKey = "${s.failFastSeconds}|${s.hardwareDecode}|${s.autoFrameRate50Hz}|${s.dataSaverOn5g}|$isCellular|$resolvedMode|$isAuto|${s.upscaleAuto720pOnly}|${(s.upscaleSharpness * 100).toInt()}|$activeCap"
                if (nextKey != lastAppliedPlayerSettingsKey) {
                    lastAppliedPlayerSettingsKey = nextKey
                    coordinator.updatePlayerSettings(
                        failFastSec = s.failFastSeconds,
                        hwDecode = s.hardwareDecode,
                        autoFrameRate50Hz = s.autoFrameRate50Hz,
                        dataSaver5g = s.dataSaverOn5g,
                        isCellular = isCellular,
                        upscaleMode = resolvedMode,
                        upscaleIsAuto = isAuto,
                        upscaleAuto720pOnly = s.upscaleAuto720pOnly,
                        upscaleSharpness = s.upscaleSharpness,
                        qualityCap = activeCap
                    )
                }
            }
        }
        viewModelScope.launch {
            combine(coordinator.uiState, settings) { playerUi, prefs ->
                Triple(
                    playerUi.slotStates.firstOrNull(),
                    prefs.vodDubbingConfig,
                    prefs.liveTvVietsubConfig
                )
            }.collect { (slot0, dubCfg, liveSubCfg) ->
                val slot0Ctrl = coordinator.controllers.firstOrNull()
                liveTvVietsubController.onPlaybackTick(
                    slotState = slot0,
                    config = liveSubCfg,
                    dubbingConfig = dubCfg,
                    slot0Controller = slot0Ctrl
                )
                vodSubtitleController.onPlaybackTick(
                    slotState = slot0,
                    config = dubCfg,
                    liveAsrConfig = liveSubCfg,
                    slot0Controller = slot0Ctrl
                )
            }
        }
        // Auto-reset vanished selected group when a channel source is disabled/deleted or 18+ is toggled off
        viewModelScope.launch {
            allChannels.collect { channels ->
                if (channels.isEmpty()) return@collect
                val grp = _selectedGroup.value
                if (grp in setOf("Tất cả", "★ Yêu thích", "Vừa xem")) return@collect
                val stillHasMatch = when (grp) {
                    "Nội dung 18+" -> channels.any { it.isAdult18Plus }
                    "Giải trí 16+" -> channels.any { it.isMature16Plus }
                    else -> channels.any { it.group == grp }
                }
                if (!stillHasMatch) {
                    _selectedGroup.value = "Tất cả"
                }
            }
        }
        // Program reminder scheduler (checks HH:mm every 25s)
        viewModelScope.launch {
            val hmFmt = SimpleDateFormat("HH:mm", Locale.getDefault())
            val dayFmt = SimpleDateFormat("yyyyMMdd", Locale.getDefault())
            while (isActive) {
                val now = Date()
                val curHm = hmFmt.format(now)
                val todayTag = dayFmt.format(now)
                val reminders = settings.value.reminders
                reminders.filter { it.timeHHmm == curHm }.forEach { rem ->
                    val fireToken = "${rem.key}_$todayTag"
                    if (firedReminderKeys.add(fireToken)) {
                        val targetCh = allChannels.value.firstOrNull { it.id == rem.channelId }
                        if (rem.autoSwitch && targetCh != null) {
                            selectChannel(targetCh)
                            showToast("Nhắc giờ ($curHm): Đang mở ${rem.channelName} — ${rem.title}")
                        } else {
                            showToast("Nhắc giờ ($curHm): ${rem.channelName} — ${rem.title}")
                        }
                    }
                }
                delay(25_000L)
            }
        }
        // Kids mode quota & bedtime curfew monitor (checks every 60s)
        viewModelScope.launch {
            delay(1500L)
            evaluateKidsLockNow(activeProfile.value)
            while (isActive) {
                delay(60_000L)
                tickKidsWatchMonitor()
            }
        }
        viewModelScope.launch {
            networkDetector.networkChangeVersion.collect { version ->
                if (version > 0L) {
                    val net = networkProfile.value
                    val s = settings.value
                    val handedOver = coordinator.handleNetworkProfileChanged(
                        newProfile = net,
                        smartEnabled = s.smartRouterEnabled,
                        dataSaver5g = s.dataSaverOn5g
                    )
                    if (handedOver) {
                        showToast("Đã tối ưu luồng cho ${net.summaryLabel}")
                    }
                }
            }
        }
        viewModelScope.launch {
            preferences.settingsFlow.first().cachedWeather?.let { cached ->
                _liveWeather.value = cached
            }
            refreshWeather(showFeedback = false)
        }
        loadChannelsAndRefresh()
        viewModelScope.launch {
            delay(2500L)
            checkForAppUpdates(showNoUpdateToast = false)
        }
    }

    private fun loadChannelsAndRefresh() {
        viewModelScope.launch {
            channelRepo.loadInitialChannels().onSuccess { payload ->
                _baseChannels.value = payload.channels
                _epgTimeline.value = epgRepo.buildDefaultTimeline(payload.channels)
                coordinator.appendLog(
                    LogLevel.OK,
                    "[Cache/Seed] Đã nạp ${payload.channels.size} kênh sẵn sàng phát."
                )
            }.onFailure { err ->
                coordinator.appendLog(LogLevel.ERROR, "[Init] Lỗi đọc seed: ${err.message}")
            }

            // Background refresh from configured CDN / GitHub Pages
            val remoteUrl = settings.value.playlistUrl
            if (remoteUrl.isNotBlank()) {
                channelRepo.refreshFromRemote(remoteUrl).onSuccess { remotePayload ->
                    _baseChannels.value = remotePayload.channels
                    _epgTimeline.value = epgRepo.buildDefaultTimeline(remotePayload.channels)
                    coordinator.appendLog(
                        LogLevel.OK,
                        "[Background Sync] Đã cập nhật ${remotePayload.channels.size} kênh từ CDN."
                    )
                }.onFailure {
                    coordinator.appendLog(
                        LogLevel.INFO,
                        "[Background Sync] Dùng cache offline (CDN chưa phản hồi: ${it.message})."
                    )
                }
            }
        }
    }

    fun ensureChannelPlayingIfNeeded(preferLiveTv: Boolean = false) {
        val currentSlot = coordinator.uiState.value.slotStates.firstOrNull()
        val currentCh = currentSlot?.channel
        if (currentCh != null && !(preferLiveTv && currentCh.id.startsWith("vod_"))) {
            if (currentSlot.isPaused) {
                coordinator.controllers.firstOrNull()?.setPaused(false)
            }
            return
        }
        val channels = allChannels.value
        if (channels.isEmpty()) return
        val profile = activeProfile.value
        val target = channels.firstOrNull { it.id == profile.lastChannelId && (!profile.isKids || !it.locked) }
            ?: channels.firstOrNull { !profile.isKids || !it.locked }
            ?: channels.first()
        selectChannel(target, 0)
    }

    fun syncFromCdnNow() {
        viewModelScope.launch {
            _isSyncing.value = true
            val url = settings.value.playlistUrl
            coordinator.appendLog(LogLevel.INFO, "[Sync] Đang tải danh sách từ $url...")
            channelRepo.refreshFromRemote(url).onSuccess { payload ->
                _baseChannels.value = payload.channels
                _epgTimeline.value = epgRepo.buildDefaultTimeline(payload.channels)
                coordinator.appendLog(LogLevel.OK, "[Sync] Thành công: ${payload.channels.size} kênh sống.")
                showToast("Đã đồng bộ ${payload.channels.size} kênh mới nhất")
            }.onFailure { err ->
                coordinator.appendLog(LogLevel.WARN, "[Sync] Thất bại (${err.message}), giữ cache hiện tại.")
                showToast("Không thể đồng bộ CDN: ${err.message}")
            }
            _isSyncing.value = false
        }
    }

    fun selectChannelWithResume(
        channel: Channel,
        resumePositionMs: Long,
        slotIndex: Int = 0
    ) {
        if (_kidsLockReason.value != KidsLockReason.NONE) {
            showToast("Hồ sơ Trẻ em đang tạm khóa theo giờ giới hạn")
            return
        }
        val currentSettings = settings.value
        val cap = resolveQualityCap(currentSettings.channelQualityCaps, channel.id)
        val ctrl = coordinator.controllers.getOrNull(slotIndex) ?: return
        ctrl.updateSettings(
            failFastSec = currentSettings.failFastSeconds,
            hwDecode = currentSettings.hardwareDecode,
            qualityCap = cap
        )
        ctrl.setVolume(1f)
        ctrl.playChannelAtPosition(channel, resumePositionMs.coerceAtLeast(0L), 0)
    }

    fun selectChannel(channel: Channel, slotIndex: Int = coordinator.uiState.value.activeAudioSlot) {
        if (_kidsLockReason.value != KidsLockReason.NONE) {
            showToast("Hồ sơ Trẻ em đang tạm khóa theo giờ giới hạn")
            return
        }
        val activeModeCheck = settings.value.profiles
            .firstOrNull { it.id == settings.value.activeProfileId }
            ?.resolvedMode ?: ProfileMode.STANDARD
        if (activeModeCheck == ProfileMode.KIDS && channel.isMatureOrAdult) {
            showToast("Kênh ${channel.ageBadgeLabel} bị ẩn trên Hồ sơ Trẻ em")
            return
        }
        if (!settings.value.vodShowAdultContent && channel.isAdult18Plus) {
            showToast("Kênh 18+ đang bị ẩn — bật Hiển thị nội dung 18+ để xem")
            return
        }
        if (channel.locked && !_pinUnlockedSession.value) {
            _pendingLockedChannel.value = channel
            return
        }
        val currentSettings = settings.value
        val cap = resolveQualityCap(currentSettings.channelQualityCaps, channel.id)
        coordinator.controllers.getOrNull(slotIndex)?.updateSettings(
            failFastSec = currentSettings.failFastSeconds,
            hwDecode = currentSettings.hardwareDecode,
            qualityCap = cap
        )
        coordinator.assignChannelToSlot(
            slotIndex = slotIndex,
            channel = channel,
            networkProfile = networkProfile.value,
            smartEnabled = currentSettings.smartRouterEnabled,
            dataSaver5g = currentSettings.dataSaverOn5g
        )
        // Instant Zap pre-warming for neighbor & top favorite channels
        val list = filteredChannels.value.ifEmpty { allChannels.value }
        val idx = list.indexOfFirst { it.id == channel.id }
        val prewarmUrls = buildList {
            if (idx >= 0 && list.size > 1) {
                list[(idx + 1) % list.size].streams.firstOrNull()?.url?.let(::add)
                list[(idx - 1 + list.size) % list.size].streams.firstOrNull()?.url?.let(::add)
            }
            allChannels.value.filter { it.id in currentSettings.favoriteIds && it.id != channel.id }
                .take(2)
                .mapNotNull { it.streams.firstOrNull()?.url }
                .forEach(::add)
        }
        coordinator.prewarmNeighborStreams(prewarmUrls)

        if (!BuildConfig.IS_TV_FLAVOR && coordinator.uiState.value.isAudioOnly) {
            PlaybackKeepAliveService.start(getApplication(), channel.name)
        }

        val activeMode = currentSettings.profiles
            .firstOrNull { it.id == currentSettings.activeProfileId }
            ?.resolvedMode ?: ProfileMode.STANDARD
        if (activeMode != ProfileMode.GUEST && !channel.id.startsWith("vod_")) {
            val updatedRecent = (listOf(channel.id) + _recentChannelIds.value.filterNot { it == channel.id }).take(10)
            _recentChannelIds.value = updatedRecent
            viewModelScope.launch {
                preferences.setLastChannel(channel.id)
                val latest = settings.value
                val updatedProfiles = latest.profiles.map { p ->
                    if (p.id == latest.activeProfileId) {
                        p.copy(lastChannelId = channel.id, recentChannelIds = updatedRecent)
                    } else p
                }
                preferences.saveProfiles(updatedProfiles)
            }
        }
    }

    fun selectStreamIndex(slotIndex: Int, streamIndex: Int) {
        coordinator.controllers.getOrNull(slotIndex)?.playStreamAt(streamIndex)
    }

    fun getCurrentProgram(channelId: String): EpgProgram? {
        val now = System.currentTimeMillis()
        return _epgTimeline.value[channelId]?.firstOrNull { it.isNow(now) }
    }

    fun getNextProgram(channelId: String): EpgProgram? {
        val now = System.currentTimeMillis()
        return _epgTimeline.value[channelId]?.firstOrNull { it.isUpcoming(now) }
    }

    fun getProgramProgress(program: EpgProgram?): Float {
        if (program == null) return 0.45f
        val now = System.currentTimeMillis()
        val span = (program.endTimeMs - program.startTimeMs).coerceAtLeast(1L)
        return ((now - program.startTimeMs).toFloat() / span.toFloat()).coerceIn(0.05f, 1f)
    }

    fun selectChannelByNumber(number1Based: Int) {
        val list = allChannels.value
        val idx = (number1Based - 1)
        if (idx in list.indices) {
            selectChannel(list[idx])
            showToast("Chuyển kênh #$number1Based: ${list[idx].name}")
        } else {
            showToast("Không có kênh số #$number1Based")
        }
    }

    fun zapRelative(delta: Int) {
        val list = filteredChannels.value.ifEmpty { allChannels.value }
        if (list.isEmpty()) return
        val activeSlot = coordinator.uiState.value.activeAudioSlot
        val currentId = coordinator.uiState.value.slotStates.getOrNull(activeSlot)?.channel?.id
        val curIdx = list.indexOfFirst { it.id == currentId }.let { if (it < 0) 0 else it }
        val nextIdx = (curIdx + delta + list.size) % list.size
        selectChannel(list[nextIdx], activeSlot)
    }

    fun submitPin(pin: String): Boolean {
        return if (pin == settings.value.parentalPin) {
            _pinUnlockedSession.value = true
            val pending = _pendingLockedChannel.value
            _pendingLockedChannel.value = null
            if (pending != null) {
                selectChannel(pending)
            }
            showToast("Đã mở khóa PIN thành công")
            true
        } else {
            showToast("Sai mã PIN (mặc định: 1234)")
            false
        }
    }

    fun dismissPinModal() {
        _pendingLockedChannel.value = null
    }

    fun setLayout(layout: MultiViewLayout) {
        coordinator.setLayout(layout, allChannels.value)
    }

    fun applyPreset(preset: MultiViewPreset) {
        val layout = when (preset.layoutSlotCount) {
            2 -> MultiViewLayout.SPLIT_2
            3 -> MultiViewLayout.FOCUS_3
            4 -> MultiViewLayout.QUAD_4
            else -> MultiViewLayout.SINGLE
        }
        val channels = allChannels.value
        preset.channelIds.forEachIndexed { idx, cid ->
            val ch = channels.firstOrNull { it.id == cid } ?: channels.getOrNull(idx % channels.size.coerceAtLeast(1))
            if (ch != null) {
                coordinator.assignChannelToSlot(idx, ch)
            }
        }
        coordinator.setLayout(layout, channels)
        coordinator.focusAudioOn(0)
        showToast("Đã nạp Preset: ${preset.name}")
    }

    fun focusAudioSlot(slotIndex: Int) {
        coordinator.focusAudioOn(slotIndex)
    }

    fun cycleAudioSlot() {
        val count = coordinator.uiState.value.layout.slotCount
        if (count <= 1) return
        val next = (coordinator.uiState.value.activeAudioSlot + 1) % count
        coordinator.focusAudioOn(next)
    }

    fun toggleAudioOnly() {
        val next = !coordinator.uiState.value.isAudioOnly
        coordinator.setAudioOnly(next)
        if (!BuildConfig.IS_TV_FLAVOR) {
            if (next) {
                val activeName = coordinator.uiState.value.slotStates
                    .getOrNull(coordinator.uiState.value.activeAudioSlot)?.channel?.name ?: "QUANGLN TV"
                PlaybackKeepAliveService.start(getApplication(), activeName)
            } else {
                PlaybackKeepAliveService.stop(getApplication())
            }
        }
        showToast(if (next) "Đã bật Nghe nền (Audio-Only)" else "Đã tắt Nghe nền")
    }

    fun toggleNerds() {
        _showNerds.value = !_showNerds.value
    }

    fun registerSurfaceView(slotIndex: Int, surfaceView: SurfaceView?) {
        if (slotIndex in surfaceViews.indices) {
            surfaceViews[slotIndex] = surfaceView
        }
    }

    fun captureSnapshot(slotIndex: Int = coordinator.uiState.value.activeAudioSlot) {
        val slotState = coordinator.uiState.value.slotStates.getOrNull(slotIndex)
        val ch = slotState?.channel ?: return
        val prog = _epgTimeline.value[ch.id]?.firstOrNull()?.title ?: "Phát trực tiếp"
        viewModelScope.launch {
            val item = coordinator.captureSnapshot(surfaceViews.getOrNull(slotIndex), ch, prog)
            if (item != null) {
                _snapshots.update { listOf(item) + it }
                showToast("Đã chụp ảnh PNG: ${ch.name}")
            } else {
                showToast("Không chụp được khung hình (đang phát YouTube hoặc video chưa sẵn sàng)")
            }
        }
    }

    fun toggleDvr(slotIndex: Int = coordinator.uiState.value.activeAudioSlot) {
        coordinator.toggleDvrRecording(slotIndex) { record ->
            viewModelScope.launch {
                val updated = listOf(record) + settings.value.dvrRecords
                preferences.saveDvrRecords(updated.take(30))
                showToast("Đã lưu bản ghi DVR: ${record.channelName}")
            }
        }
    }

    fun toggleFavorite(channelId: String) {
        viewModelScope.launch {
            preferences.toggleFavorite(channelId)
            val s = settings.value
            val currentFavs = s.favoriteIds
            val updatedFavs = if (channelId in currentFavs) currentFavs - channelId else currentFavs + channelId
            val updatedProfiles = s.profiles.map { p ->
                if (p.id == s.activeProfileId) p.copy(favoriteIds = updatedFavs.toList()) else p
            }
            preferences.saveProfiles(updatedProfiles)
        }
    }

    fun recordVodWatchProgress(
        item: VodItem,
        episodeIndex: Int,
        episodeLabel: String,
        episodeUrl: String,
        positionMs: Long,
        durationMs: Long
    ) {
        if (VodWatchProgressRules.shouldSkipRecording(item, durationMs)) return
        val s = settings.value
        val profile = s.profiles.firstOrNull { it.id == s.activeProfileId } ?: return
        if (profile.resolvedMode == ProfileMode.GUEST) return
        val key = VodWatchProgressRules.progressKey(item)
        if (key.isBlank()) return
        val fallbackSource = s.vodSources.firstOrNull { it.id == s.activeVodSourceId }
        val resolvedSourceId = item.sourceId.ifBlank { fallbackSource?.id.orEmpty() }
        val resolvedSourceName = item.sourceName.ifBlank { fallbackSource?.name.orEmpty() }
        val resolvedSourceBaseUrl = item.sourceBaseUrl.ifBlank { fallbackSource?.baseUrl.orEmpty() }
        val incoming = VodWatchProgress(
            key = key,
            itemId = item.id,
            sourceId = resolvedSourceId,
            sourceName = resolvedSourceName,
            sourceBaseUrl = resolvedSourceBaseUrl,
            referer = item.referer,
            title = item.title.trim(),
            posterUrl = item.posterUrl,
            categoryName = item.categoryName,
            episodeIndex = episodeIndex.coerceAtLeast(0),
            episodeLabel = episodeLabel.trim(),
            episodeUrl = episodeUrl.trim(),
            positionMs = positionMs.coerceAtLeast(0L),
            durationMs = durationMs.coerceAtLeast(0L),
            updatedAtMs = System.currentTimeMillis()
        )
        val updatedHistory = VodWatchProgressRules.upsertProgress(profile.vodWatchHistory, incoming)
        if (updatedHistory == profile.vodWatchHistory) return
        val updatedProfiles = s.profiles.map { p ->
            if (p.id == profile.id) p.copy(vodWatchHistory = updatedHistory) else p
        }
        viewModelScope.launch {
            preferences.saveProfiles(updatedProfiles)
        }
    }

    fun removeVodWatchProgress(key: String) {
        val s = settings.value
        val profile = s.profiles.firstOrNull { it.id == s.activeProfileId } ?: return
        val updated = profile.vodWatchHistory.filterNot { it.key == key }
        if (updated.size == profile.vodWatchHistory.size) return
        val updatedProfiles = s.profiles.map { p ->
            if (p.id == profile.id) p.copy(vodWatchHistory = updated) else p
        }
        viewModelScope.launch {
            preferences.saveProfiles(updatedProfiles)
        }
    }

    fun clearVodWatchHistory() {
        val s = settings.value
        val profile = s.profiles.firstOrNull { it.id == s.activeProfileId } ?: return
        if (profile.vodWatchHistory.isEmpty()) return
        val updatedProfiles = s.profiles.map { p ->
            if (p.id == profile.id) p.copy(vodWatchHistory = emptyList()) else p
        }
        viewModelScope.launch {
            preferences.saveProfiles(updatedProfiles)
        }
        showToast("Đã xóa lịch sử Xem tiếp")
    }

    fun toggleVodFavorite(item: VodItem) {
        val s = settings.value
        val profile = s.profiles.firstOrNull { it.id == s.activeProfileId } ?: s.profiles.firstOrNull() ?: return
        if (profile.resolvedMode == ProfileMode.KIDS) return
        val current = profile.vodFavorites
        val existing = current.findMatchingFavorite(item)
        val updatedFavorites = if (existing != null) {
            current.filterNot { it == existing }
        } else {
            (listOf(item.toVodFavorite()) + current).take(500)
        }
        val updatedProfiles = s.profiles.map { p ->
            if (p.id == profile.id) p.copy(vodFavorites = updatedFavorites) else p
        }
        viewModelScope.launch {
            preferences.saveProfiles(updatedProfiles)
        }
        showToast(if (existing != null) "Đã bỏ khỏi Yêu thích" else "Đã thêm vào Yêu thích")
    }

    fun pinVodFilterShelf(shelf: com.quangln.tv.core.vod.VodPinnedFilterShelf) {
        val s = settings.value
        val profile = s.profiles.firstOrNull { it.id == s.activeProfileId } ?: s.profiles.firstOrNull() ?: return
        if (profile.resolvedMode == ProfileMode.KIDS || profile.resolvedMode == ProfileMode.GUEST) return
        val sig = shelf.filterSignature()
        val stamped = shelf.copy(
            id = shelf.id.ifBlank { "shelf_${System.currentTimeMillis()}" },
            label = shelf.label.ifBlank { "Kệ phim đã ghim" },
            createdAtMs = if (shelf.createdAtMs > 0L) shelf.createdAtMs else System.currentTimeMillis()
        )
        val updated = (listOf(stamped) + profile.vodPinnedShelves.filterNot {
            it.id == stamped.id || it.filterSignature() == sig
        }).take(12)
        val updatedProfiles = s.profiles.map { p ->
            if (p.id == profile.id) p.copy(vodPinnedShelves = updated, updatedAtMs = System.currentTimeMillis()) else p
        }
        viewModelScope.launch {
            preferences.saveProfiles(updatedProfiles)
        }
        showToast("Đã ghim kệ \"${stamped.label}\"")
    }

    fun removeVodPinnedFilterShelf(shelfId: String) {
        val s = settings.value
        val profile = s.profiles.firstOrNull { it.id == s.activeProfileId } ?: return
        val updated = profile.vodPinnedShelves.filterNot { it.id == shelfId }
        if (updated.size == profile.vodPinnedShelves.size) return
        val updatedProfiles = s.profiles.map { p ->
            if (p.id == profile.id) p.copy(vodPinnedShelves = updated, updatedAtMs = System.currentTimeMillis()) else p
        }
        viewModelScope.launch {
            preferences.saveProfiles(updatedProfiles)
        }
        showToast("Đã gỡ kệ đã ghim")
    }

    fun updateVodFavoriteSnapshot(item: VodItem) {
        val s = settings.value
        val profile = s.profiles.firstOrNull { it.id == s.activeProfileId } ?: return
        if (profile.resolvedMode == ProfileMode.KIDS) return
        val current = profile.vodFavorites
        val existing = current.findMatchingFavorite(item) ?: return
        val otherKeys = current.asSequence().filter { it != existing }.map { it.key }.toSet()
        val updated = existing.updatedFrom(item, otherKeys)
        if (updated == existing) return
        val updatedFavorites = current.map { if (it == existing) updated else it }
        val updatedProfiles = s.profiles.map { p ->
            if (p.id == profile.id) p.copy(vodFavorites = updatedFavorites) else p
        }
        viewModelScope.launch {
            preferences.saveProfiles(updatedProfiles)
        }
    }

    fun toggleVodFollowedModel(model: com.quangln.tv.core.vod.VodFollowedModel): Boolean {
        val s = settings.value
        val profile = s.profiles.firstOrNull { it.id == s.activeProfileId } ?: s.profiles.firstOrNull() ?: return false
        if (profile.resolvedMode == ProfileMode.KIDS) return false
        val current = profile.vodFollowedModels
        val existing = current.firstOrNull {
            it.key == model.key || (model.modelId.isNotBlank() && it.modelId == model.modelId)
        }
        val nowFollowed: Boolean
        val updatedList = if (existing != null && existing.isActiveFollow) {
            nowFollowed = false
            current.filterNot { it.key == existing.key }
        } else if (existing != null) {
            nowFollowed = true
            current.map {
                if (it.key == existing.key) {
                    it.copy(
                        followedLocal = true,
                        site = model.site.ifBlank { it.site },
                        avatarUrl = model.avatarUrl.ifBlank { it.avatarUrl },
                        followedAtMs = System.currentTimeMillis()
                    )
                } else it
            }
        } else {
            nowFollowed = true
            (listOf(model.copy(followedLocal = true, followedAtMs = System.currentTimeMillis())) + current).take(500)
        }
        val updatedProfiles = s.profiles.map { p ->
            if (p.id == profile.id) p.copy(vodFollowedModels = updatedList) else p
        }
        viewModelScope.launch {
            preferences.saveProfiles(updatedProfiles)
        }
        showToast(if (nowFollowed) "Đã theo dõi ${model.displayName}" else "Đã bỏ theo dõi ${model.displayName}")
        return nowFollowed
    }

    fun saveVodWebFollowingUrl(url: String) {
        val clean = url.trim()
        if (!clean.startsWith("http://", true) && !clean.startsWith("https://", true)) return
        val s = settings.value
        val profile = s.profiles.firstOrNull { it.id == s.activeProfileId } ?: return
        if (profile.vodWebFollowingUrl == clean) return
        val updatedProfiles = s.profiles.map { p ->
            if (p.id == profile.id) p.copy(vodWebFollowingUrl = clean) else p
        }
        viewModelScope.launch {
            preferences.saveProfiles(updatedProfiles)
        }
    }

    fun mergeWebFollowedModels(
        sourceId: String,
        sourceBaseUrl: String,
        webModels: List<com.quangln.tv.core.vod.VodFollowedModel>,
        additive: Boolean = true
    ) {
        if (webModels.isEmpty() && additive) return
        val s = settings.value
        val profile = s.profiles.firstOrNull { it.id == s.activeProfileId } ?: s.profiles.firstOrNull() ?: return
        if (profile.resolvedMode == ProfileMode.KIDS) return
        val current = profile.vodFollowedModels
        val webByKey = webModels.associateBy { it.key }
        val now = System.currentTimeMillis()

        val updatedExisting = current.mapNotNull { existing ->
            val match = webByKey[existing.key] ?: webModels.firstOrNull {
                existing.modelId.isNotBlank() && it.modelId == existing.modelId
            }
            val nextWeb = if (additive) (existing.followedWeb || match != null) else (match != null)
            val merged = existing.copy(
                followedWeb = nextWeb,
                site = match?.site?.ifBlank { existing.site } ?: existing.site,
                category = match?.category?.ifBlank { existing.category } ?: existing.category,
                avatarUrl = match?.avatarUrl?.ifBlank { existing.avatarUrl } ?: existing.avatarUrl,
                sourceId = existing.sourceId.ifBlank { sourceId },
                sourceBaseUrl = existing.sourceBaseUrl.ifBlank { sourceBaseUrl }
            )
            if (merged.isActiveFollow) merged else null
        }

        val existingKeys = updatedExisting.mapTo(HashSet()) { it.key }
        val existingModelIds = updatedExisting.mapNotNullTo(HashSet()) { it.modelId.takeIf(String::isNotBlank) }
        val newlyAdded = webModels.filterNot {
            it.key in existingKeys || (it.modelId.isNotBlank() && it.modelId in existingModelIds)
        }.map {
            it.copy(
                sourceId = sourceId,
                sourceBaseUrl = sourceBaseUrl,
                followedLocal = false,
                followedWeb = true,
                followedAtMs = now
            )
        }

        val mergedList = (newlyAdded + updatedExisting).take(500)
        if (mergedList == current) return
        val updatedProfiles = s.profiles.map { p ->
            if (p.id == profile.id) p.copy(vodFollowedModels = mergedList) else p
        }
        viewModelScope.launch {
            preferences.saveProfiles(updatedProfiles)
        }
    }

    fun isParentPinValid(enteredPin: String): Boolean {
        val clean = enteredPin.trim()
        if (clean.length != 4) return false
        val s = settings.value
        if (clean == s.parentalPin) return true
        return s.profiles.any { p ->
            p.resolvedMode != ProfileMode.KIDS && p.pin.length == 4 && p.pin == clean
        }
    }

    fun requiresPinToSwitchTo(target: UserProfile): Boolean {
        val current = activeProfile.value
        if (target.pin.isNotBlank()) return true
        return current.resolvedMode == ProfileMode.KIDS && target.id != current.id
    }

    fun unlockKidsExtraTime(enteredPin: String, extraMinutes: Int = 15): Boolean {
        if (!isParentPinValid(enteredPin)) {
            showToast("Mã PIN phụ huynh không đúng")
            return false
        }
        val active = activeProfile.value
        val todayKey = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        kidsBedtimeOverrideUntilMs = System.currentTimeMillis() + extraMinutes * 60_000L
        _kidsLockReason.value = KidsLockReason.NONE
        viewModelScope.launch {
            val s = settings.value
            val updated = s.profiles.map { p ->
                if (p.id == active.id) {
                    val curBonus = if (p.watchedDateKey == todayKey) p.bedtimeBonusMinutes else 0
                    val curUsed = if (p.watchedDateKey == todayKey) p.watchedMinutesToday else 0
                    p.copy(
                        watchedDateKey = todayKey,
                        watchedMinutesToday = curUsed,
                        bedtimeBonusMinutes = curBonus + extraMinutes
                    )
                } else p
            }
            preferences.saveProfiles(updated)
        }
        showToast("Phụ huynh đã mở thêm +$extraMinutes phút cho ${active.name}")
        return true
    }

    private fun isWithinBedtimeWindow(startHHmm: String): Boolean {
        val parts = startHHmm.split(":")
        val h = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 21
        val m = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 30
        val cal = Calendar.getInstance()
        val curMin = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val startMin = h * 60 + m
        val endMin = 6 * 60
        return if (startMin >= endMin) {
            curMin >= startMin || curMin < endMin
        } else {
            curMin in startMin until endMin
        }
    }

    private fun evaluateKidsLockNow(profile: UserProfile) {
        if (profile.resolvedMode != ProfileMode.KIDS) {
            _kidsLockReason.value = KidsLockReason.NONE
            return
        }
        val nowMs = System.currentTimeMillis()
        val todayKey = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        val usedToday = if (profile.watchedDateKey == todayKey) profile.watchedMinutesToday else 0
        val bonusToday = if (profile.watchedDateKey == todayKey) profile.bedtimeBonusMinutes else 0
        val quotaHit = profile.dailyQuotaMinutes > 0 && usedToday >= (profile.dailyQuotaMinutes + bonusToday)
        val bedtimeHit = profile.bedtimeEnabled &&
            nowMs > kidsBedtimeOverrideUntilMs &&
            isWithinBedtimeWindow(profile.bedtimeStartHHmm)
        val reason = when {
            bedtimeHit -> KidsLockReason.BEDTIME
            quotaHit -> KidsLockReason.DAILY_QUOTA
            else -> KidsLockReason.NONE
        }
        _kidsLockReason.value = reason
        if (reason != KidsLockReason.NONE) {
            coordinator.pauseAll()
        }
    }

    private suspend fun tickKidsWatchMonitor() {
        val s = settings.value
        val active = s.profiles.firstOrNull { it.id == s.activeProfileId } ?: return
        if (active.resolvedMode != ProfileMode.KIDS) {
            _kidsLockReason.value = KidsLockReason.NONE
            return
        }
        val todayKey = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        val isPlayingVideo = coordinator.uiState.value.slotStates.any { it.channel != null && !it.isPaused }
        val dayChanged = active.watchedDateKey != todayKey
        val shouldInc = isPlayingVideo && _kidsLockReason.value == KidsLockReason.NONE
        if (dayChanged || shouldInc) {
            val baseUsed = if (dayChanged) 0 else active.watchedMinutesToday
            val baseBonus = if (dayChanged) 0 else active.bedtimeBonusMinutes
            val nextUsed = if (shouldInc) baseUsed + 1 else baseUsed
            val updatedActive = active.copy(
                watchedDateKey = todayKey,
                watchedMinutesToday = nextUsed,
                bedtimeBonusMinutes = baseBonus
            )
            val updatedList = s.profiles.map { p -> if (p.id == active.id) updatedActive else p }
            preferences.saveProfiles(updatedList)
            evaluateKidsLockNow(updatedActive)
        } else {
            evaluateKidsLockNow(active)
        }
    }

    fun selectProfile(profile: UserProfile, enteredPin: String? = null): Boolean {
        val current = activeProfile.value
        val isExitingKids = current.resolvedMode == ProfileMode.KIDS && profile.id != current.id
        if (profile.pin.isNotBlank()) {
            if (enteredPin != profile.pin) {
                showToast("Mã PIN hồ sơ ${profile.name} không đúng")
                return false
            }
        } else if (isExitingKids) {
            if (enteredPin.isNullOrBlank() || !isParentPinValid(enteredPin)) {
                showToast("Cần mã PIN phụ huynh để thoát chế độ Trẻ em")
                return false
            }
        }

        coordinator.pauseAll()
        _hasSelectedProfileThisSession.value = true
        _vodUnlockedSession.value = false
        _recentChannelIds.value = profile.recentChannelIds.ifEmpty { listOf("vtv1", "vtv3", "htv7", "nhk") }
        kidsBedtimeOverrideUntilMs = 0L
        evaluateKidsLockNow(profile)
        viewModelScope.launch {
            preferences.setActiveProfileId(profile.id)
            preferences.setFavorites(profile.favoriteIds.toSet())
            preferences.setLastChannel(profile.lastChannelId)
            preferences.setSeniorMode(profile.resolvedMode == ProfileMode.SENIOR)
            if (profile.startupMode == "last_channel" && _kidsLockReason.value == KidsLockReason.NONE) {
                allChannels.value.firstOrNull { it.id == profile.lastChannelId }?.let { ch ->
                    selectChannel(ch)
                }
            }
        }
        showToast("Xin chào, ${profile.name} (${profile.resolvedMode.label})")
        return true
    }

    fun reopenProfilePicker() {
        val s = settings.value
        val lockedProfile = s.lockedProfileId.takeIf { it.isNotBlank() }
            ?.let { lid -> s.profiles.firstOrNull { it.id == lid } }
        if (lockedProfile != null) {
            showToast("Thiết bị đang khóa vào hồ sơ ${lockedProfile.name} (mở khóa tại Cài đặt → Đồng bộ Đám mây)")
            return
        }
        coordinator.pauseAll()
        _hasSelectedProfileThisSession.value = false
        _vodUnlockedSession.value = false
    }

    fun setDeviceLockedProfile(profileId: String, enteredPin: String? = null): Boolean {
        val s = settings.value
        val cleanTarget = profileId.trim()
        val currentLocked = s.lockedProfileId.takeIf { it.isNotBlank() }
            ?.let { lid -> s.profiles.firstOrNull { it.id == lid } }
        if (currentLocked?.resolvedMode == ProfileMode.KIDS && cleanTarget != currentLocked.id) {
            if (enteredPin != null && !isParentPinValid(enteredPin)) {
                showToast("Mã PIN phụ huynh không đúng")
                return false
            }
        }
        viewModelScope.launch {
            preferences.setLockedProfileId(cleanTarget)
            if (cleanTarget.isNotBlank()) {
                val target = s.profiles.firstOrNull { it.id == cleanTarget }
                if (target != null) {
                    preferences.setActiveProfileId(target.id)
                    preferences.setFavorites(target.favoriteIds.toSet())
                    preferences.setLastChannel(target.lastChannelId)
                    preferences.setSeniorMode(target.resolvedMode == ProfileMode.SENIOR)
                    _hasSelectedProfileThisSession.value = true
                    evaluateKidsLockNow(target)
                    showToast("Đã khóa thiết bị vào hồ sơ: ${target.name}")
                }
            } else {
                showToast("Đã mở khóa chọn hồ sơ trên thiết bị này")
            }
        }
        return true
    }

    fun setAskProfileOnLaunch(enabled: Boolean) {
        viewModelScope.launch { preferences.setAskProfileOnLaunch(enabled) }
    }

    private fun scheduleCloudAutoSync() {
        cloudAutoSyncJob?.cancel()
        cloudAutoSyncJob = viewModelScope.launch {
            delay(2_200L)
            val cfg = settings.value.cloudSyncConfig
            if (cfg.isLoggedIn && cfg.autoSync) {
                cloudSyncNow(silent = true)
            }
        }
    }

    fun upsertProfile(
        id: String?,
        name: String,
        avatarId: String,
        isKids: Boolean,
        pin: String,
        mode: ProfileMode = if (isKids) ProfileMode.KIDS else ProfileMode.STANDARD,
        startupMode: String = "home",
        dailyQuotaMinutes: Int = if (mode == ProfileMode.KIDS) 60 else 0,
        bedtimeEnabled: Boolean = mode == ProfileMode.KIDS,
        bedtimeStartHHmm: String = "21:30"
    ) {
        val cleanName = name.trim()
        if (cleanName.isBlank()) {
            showToast("Vui lòng nhập tên người dùng")
            return
        }
        val cleanPin = pin.filter { it.isDigit() }.take(4)
        if (cleanPin.isNotEmpty() && cleanPin.length != 4) {
            showToast("Mã PIN hồ sơ phải gồm 4 chữ số hoặc để trống")
            return
        }
        val effectiveKids = mode == ProfileMode.KIDS
        val safeQuota = if (effectiveKids) dailyQuotaMinutes.coerceAtLeast(0) else 0
        val safeBedtime = if (effectiveKids) bedtimeEnabled else false
        val nowMs = System.currentTimeMillis()
        val s = settings.value
        val savedId = if (id != null && s.profiles.any { it.id == id }) id else "profile_$nowMs"
        val updated = if (id != null && s.profiles.any { it.id == id }) {
            s.profiles.map { p ->
                if (p.id == id) {
                    p.copy(
                        name = cleanName,
                        avatarId = avatarId,
                        isKids = effectiveKids,
                        pin = cleanPin,
                        mode = mode.id,
                        startupMode = startupMode,
                        dailyQuotaMinutes = safeQuota,
                        bedtimeEnabled = safeBedtime,
                        bedtimeStartHHmm = bedtimeStartHHmm.ifBlank { "21:30" },
                        updatedAtMs = nowMs
                    )
                } else p
            }
        } else {
            val newProfile = UserProfile(
                id = savedId,
                name = cleanName,
                avatarId = avatarId,
                isKids = effectiveKids,
                pin = cleanPin,
                mode = mode.id,
                startupMode = startupMode,
                dailyQuotaMinutes = safeQuota,
                bedtimeEnabled = safeBedtime,
                bedtimeStartHHmm = bedtimeStartHHmm.ifBlank { "21:30" },
                updatedAtMs = nowMs
            )
            s.profiles + newProfile
        }
        viewModelScope.launch {
            preferences.saveProfiles(updated)
            if (savedId in s.deletedProfileIds) {
                preferences.saveDeletedProfileIds(s.deletedProfileIds - savedId)
            }
            if (id != null && id == s.activeProfileId) {
                preferences.setSeniorMode(mode == ProfileMode.SENIOR)
                updated.firstOrNull { it.id == id }?.let { evaluateKidsLockNow(it) }
            }
            showToast("Đã lưu hồ sơ: $cleanName")
            scheduleCloudAutoSync()
        }
    }

    fun deleteProfile(profileId: String) {
        val s = settings.value
        if (s.profiles.size <= 1) {
            showToast("Cần giữ lại ít nhất 1 hồ sơ người dùng")
            return
        }
        val updated = s.profiles.filterNot { it.id == profileId }
        viewModelScope.launch {
            preferences.saveProfiles(updated)
            preferences.saveDeletedProfileIds(s.deletedProfileIds + profileId)
            if (s.lockedProfileId == profileId) {
                preferences.setLockedProfileId("")
            }
            if (s.activeProfileId == profileId && updated.isNotEmpty()) {
                preferences.setActiveProfileId(updated.first().id)
            }
            showToast("Đã xóa hồ sơ")
            scheduleCloudAutoSync()
        }
    }

    fun updateSearchQuery(q: String) {
        _searchQuery.value = q
    }

    fun selectGroup(group: String) {
        _selectedGroup.value = group
    }

    fun setFailFastSeconds(sec: Int) {
        viewModelScope.launch { preferences.setFailFastSeconds(sec) }
    }

    fun setHardwareDecode(enabled: Boolean) {
        viewModelScope.launch { preferences.setHardwareDecode(enabled) }
    }

    fun setAccentTheme(theme: AccentTheme) {
        viewModelScope.launch { preferences.setAccentTheme(theme) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferences.setThemeMode(mode) }
    }

    fun setFestiveTheme(theme: FestiveTheme) {
        viewModelScope.launch {
            preferences.setFestiveTheme(theme)
            showToast("Đã bật giao diện: ${theme.label}")
            scheduleCloudAutoSync()
        }
    }

    fun toggleLightDarkTheme(currentlyDark: Boolean) {
        val target = if (currentlyDark) ThemeMode.LIGHT else ThemeMode.DARK
        setThemeMode(target)
        showToast(if (target == ThemeMode.LIGHT) "Đã chuyển sang giao diện Sáng" else "Đã chuyển sang giao diện Tối")
    }

    fun setForceTvMode(force: Boolean) {
        viewModelScope.launch { preferences.setForceTvMode(force) }
    }

    fun setSmartRouterEnabled(enabled: Boolean) {
        viewModelScope.launch { preferences.setSmartRouterEnabled(enabled) }
    }

    fun setAutoFrameRate50Hz(enabled: Boolean) {
        viewModelScope.launch { preferences.setAutoFrameRate50Hz(enabled) }
    }

    fun setDataSaverOn5g(enabled: Boolean) {
        viewModelScope.launch { preferences.setDataSaverOn5g(enabled) }
    }

    fun setUpscaleMode(mode: UpscaleMode) {
        viewModelScope.launch {
            preferences.setUpscaleMode(mode)
            showToast("Upscale GPU: ${mode.label}")
        }
    }

    fun setUpscaleAuto720pOnly(enabled: Boolean) {
        viewModelScope.launch { preferences.setUpscaleAuto720pOnly(enabled) }
    }

    fun setUpscaleSharpness(sharpness: Float) {
        viewModelScope.launch { preferences.setUpscaleSharpness(sharpness) }
    }

    fun cycleUpscaleMode() {
        val current = settings.value.upscaleMode
        val next = when (current) {
            UpscaleMode.AUTO -> UpscaleMode.CAS
            UpscaleMode.CAS -> UpscaleMode.FSR
            UpscaleMode.FSR -> UpscaleMode.FSR_4K
            UpscaleMode.FSR_4K -> UpscaleMode.OFF
            UpscaleMode.OFF -> UpscaleMode.AUTO
        }
        setUpscaleMode(next)
    }

    fun refreshDeviceUpscaleProfile() {
        upscaleProfiler.refreshNow()
        val hw = deviceUpscaleProfile.value
        showToast("${hw.summaryLine} → ${hw.recommendedMode.label}")
    }

    fun setSeniorMode(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setSeniorMode(enabled)
            showToast(if (enabled) "Đã bật Chế độ Người cao tuổi (Chữ to)" else "Đã tắt Chế độ Người cao tuổi")
        }
    }

    fun setDemoteDeadChannels(enabled: Boolean) {
        viewModelScope.launch { preferences.setDemoteDeadChannels(enabled) }
    }

    fun getChannelAspectMode(channelId: String?): VideoAspectMode {
        if (channelId.isNullOrBlank()) return VideoAspectMode.FIT
        return VideoAspectMode.fromId(settings.value.channelAspectModes[channelId] ?: "fit")
    }

    fun cycleChannelAspectMode(channelId: String) {
        val cur = getChannelAspectMode(channelId)
        val entries = VideoAspectMode.entries
        val next = entries[(entries.indexOf(cur) + 1) % entries.size]
        viewModelScope.launch {
            preferences.setChannelAspectMode(channelId, next)
            showToast("Tỷ lệ hình: ${next.label}")
        }
    }

    private fun resolveQualityCap(caps: Map<String, String>, channelId: String?): VideoQualityCap {
        if (channelId.isNullOrBlank()) return VideoQualityCap.AUTO
        if (channelId.startsWith("vod_")) {
            return caps[AppPreferences.VOD_QUALITY_PREF_KEY]?.let { VideoQualityCap.fromId(it) }
                ?: VideoQualityCap.HIGHEST
        }
        return VideoQualityCap.fromId(caps[channelId] ?: "auto")
    }

    fun getChannelQualityCap(channelId: String?): VideoQualityCap =
        resolveQualityCap(settings.value.channelQualityCaps, channelId)

    fun setChannelQualityCap(channelId: String, cap: VideoQualityCap) {
        val storageKey = if (channelId.startsWith("vod_")) AppPreferences.VOD_QUALITY_PREF_KEY else channelId
        viewModelScope.launch {
            preferences.setChannelQualityCap(storageKey, cap)
            coordinator.controllers.forEach {
                it.updateSettings(settings.value.failFastSeconds, settings.value.hardwareDecode, qualityCap = cap)
            }
            showToast("Chất lượng phát: ${cap.label}")
        }
    }

    fun cycleChannelQualityCap(channelId: String) {
        val cur = getChannelQualityCap(channelId)
        val entries = VideoQualityCap.entries
        val next = entries[(entries.indexOf(cur) + 1) % entries.size]
        setChannelQualityCap(channelId, next)
    }

    fun addScheduledReminder(channel: Channel, timeHHmm: String, title: String, autoSwitch: Boolean = true) {
        val cleanTime = timeHHmm.trim()
        if (!Regex("""^([01]\d|2[0-3]):[0-5]\d$""").matches(cleanTime)) {
            showToast("Giờ nhắc phải đúng định dạng HH:mm (vd 19:00)")
            return
        }
        val remTitle = title.trim().ifBlank { "Nhắc xem ${channel.name}" }
        val rem = ProgramReminder(
            key = "rem_${channel.id}_${cleanTime}_${System.currentTimeMillis()}",
            channelId = channel.id,
            channelName = channel.name,
            title = remTitle,
            slotLabel = cleanTime,
            timeHHmm = cleanTime,
            autoSwitch = autoSwitch
        )
        viewModelScope.launch {
            val updated = listOf(rem) + settings.value.reminders
            preferences.saveReminders(updated.take(25))
            showToast("Đã hẹn $cleanTime mở ${channel.name}")
        }
    }

    fun deleteReminder(reminderKey: String) {
        viewModelScope.launch {
            val updated = settings.value.reminders.filterNot { it.key == reminderKey }
            preferences.saveReminders(updated)
            showToast("Đã xóa lịch nhắc")
        }
    }

    fun scanFilteredChannelsHealth() {
        val targets = filteredChannels.value.take(36)
        if (targets.isEmpty() || _isScanningHealth.value) return
        viewModelScope.launch {
            _isScanningHealth.value = true
            val results = withContext(Dispatchers.IO) {
                val client = OkHttpClient.Builder()
                    .connectTimeout(2500, TimeUnit.MILLISECONDS)
                    .readTimeout(2500, TimeUnit.MILLISECONDS)
                    .build()
                coroutineScope {
                    targets.map { ch ->
                        async {
                            val st = ch.streams.firstOrNull()
                            val health = when {
                                st == null -> ChannelHealth.DEAD
                                st.type.equals("youtube", ignoreCase = true) || "youtube" in st.url -> ChannelHealth.ALIVE
                                else -> runCatching {
                                    val req = Request.Builder().url(st.url).apply {
                                        st.headers.forEach { (k, v) -> if (v.isNotBlank()) header(k, v) }
                                    }.build()
                                    client.newCall(req).execute().use { resp ->
                                        if (resp.isSuccessful) ChannelHealth.ALIVE else ChannelHealth.DEAD
                                    }
                                }.getOrDefault(ChannelHealth.DEAD)
                            }
                            ch.id to health
                        }
                    }.awaitAll().toMap()
                }
            }
            _channelHealthMap.update { it + results }
            _isScanningHealth.value = false
            val alive = results.values.count { it == ChannelHealth.ALIVE }
            showToast("Quét xong: $alive/${results.size} kênh sẵn sàng")
        }
    }

    fun checkForAppUpdates(showNoUpdateToast: Boolean = true) {
        viewModelScope.launch {
            _isCheckingUpdate.value = true
            AppUpdateChecker.checkForUpdates(
                url = settings.value.versionCheckUrl,
                isTvFlavor = BuildConfig.IS_TV_FLAVOR,
                currentVersionCode = BuildConfig.VERSION_CODE,
                currentVersionName = BuildConfig.VERSION_NAME
            ).onSuccess { res ->
                _updateCheckResult.value = res
                if (res.hasUpdate) {
                    if (showNoUpdateToast) {
                        _updatePromptDismissed.value = false
                    }
                    showToast("Có bản mới v${res.latestVersionName}!")
                } else if (showNoUpdateToast) {
                    showToast("Đang dùng bản mới nhất (${BuildConfig.VERSION_NAME})")
                }
            }.onFailure { err ->
                if (showNoUpdateToast) showToast("Chưa kiểm tra được bản cập nhật: ${err.message}")
            }
            _isCheckingUpdate.value = false
        }
    }

    fun dismissUpdatePrompt() {
        _updatePromptDismissed.value = true
    }

    fun reopenUpdatePrompt() {
        _updatePromptDismissed.value = false
    }

    fun downloadAndInstallOtaUpdate() {
        val upd = _updateCheckResult.value ?: return
        if (!upd.hasUpdate || upd.downloadUrl.isBlank()) return
        if (_otaDownloadState.value.isDownloading) return

        otaDownloadJob?.cancel()
        otaDownloadJob = viewModelScope.launch {
            _otaDownloadState.value = OtaDownloadState(isDownloading = true, progressPercent = 0)
            AppUpdateChecker.downloadApk(
                context = getApplication(),
                apkUrl = upd.downloadUrl,
                versionName = upd.latestVersionName,
                onProgress = { pct, downloaded, total ->
                    _otaDownloadState.value = _otaDownloadState.value.copy(
                        isDownloading = true,
                        progressPercent = pct,
                        downloadedBytes = downloaded,
                        totalBytes = total,
                        error = null
                    )
                }
            ).onSuccess { apkFile ->
                _otaDownloadState.value = _otaDownloadState.value.copy(
                    isDownloading = false,
                    progressPercent = 100,
                    downloadedFilePath = apkFile.absolutePath,
                    error = null
                )
                installDownloadedOtaApk()
            }.onFailure { err ->
                val msg = err.message ?: "Tải bản cập nhật thất bại"
                _otaDownloadState.value = OtaDownloadState(isDownloading = false, error = msg)
                showToast("Lỗi tải OTA: $msg")
            }
        }
    }

    fun installDownloadedOtaApk() {
        val path = _otaDownloadState.value.downloadedFilePath ?: return
        val file = File(path)
        if (!file.exists()) {
            _otaDownloadState.value = OtaDownloadState()
            showToast("Không tìm thấy file APK, hãy tải lại")
            return
        }
        AppUpdateChecker.launchApkInstaller(getApplication(), file).onSuccess { launchedInstaller ->
            if (launchedInstaller) {
                showToast("Đang mở trình cài đặt bản cập nhật...")
            } else {
                showToast("Hãy bật cho phép cài đặt từ ứng dụng này rồi bấm Cài đặt lại")
            }
        }.onFailure { err ->
            showToast("Không mở được trình cài đặt: ${err.message}")
        }
    }

    fun tuneByVoiceQuery(spokenText: String): Boolean {
        val norm = M3uParser.normalizeVietnamese(spokenText.trim())
            .removePrefix("mo ")
            .removePrefix("bat ")
            .removePrefix("xem ")
            .removePrefix("kenh ")
            .trim()
        if (norm.isBlank()) return false
        val channels = allChannels.value
        val match = channels.firstOrNull { M3uParser.normalizeVietnamese(it.name) == norm }
            ?: channels.firstOrNull { M3uParser.normalizeVietnamese(it.id) == norm.replace(" ", "") }
            ?: channels.firstOrNull { M3uParser.normalizeVietnamese(it.name).contains(norm) }
        return if (match != null) {
            selectChannel(match)
            showToast("Giọng nói: Đang mở ${match.name}")
            true
        } else {
            updateSearchQuery(norm)
            showToast("Không thấy kênh khớp '$spokenText'")
            false
        }
    }

    fun setCompanionNavigator(onNavigate: (String) -> Unit) {
        onCompanionUiNavigate = onNavigate
    }

    fun startTvCompanionServer() {
        val existing = tvCompanionServer
        if (existing != null && existing.isRunning) {
            _tvCompanionUrl.value = existing.getQrCompanionUrl()
            return
        }
        val srv = TvCompanionServer(
            getStatusText = {
                val cur = coordinator.uiState.value.slotStates.firstOrNull()?.channel?.name ?: "Trang chủ"
                "Đang phát: $cur (${allChannels.value.size} kênh)"
            },
            onRemoteCommand = { action, value ->
                viewModelScope.launch(Dispatchers.Main) {
                    when (action) {
                        "zap_up" -> zapRelative(-1)
                        "zap_down" -> zapRelative(1)
                        "play_pause" -> coordinator.controllers.firstOrNull()?.togglePlayPause()
                        "mute" -> {
                            val slot = coordinator.uiState.value.activeAudioSlot
                            remoteMuted = !remoteMuted
                            coordinator.controllers.getOrNull(slot)?.setVolume(if (remoteMuted) 0f else 1f)
                        }
                        "select_channel" -> tuneByVoiceQuery(value)
                        "open_home", "open_guide", "open_settings" -> onCompanionUiNavigate?.invoke(action)
                    }
                }
                "Đã thực thi lệnh: $action"
            },
            onSyncPayload = { payload ->
                viewModelScope.launch {
                    if (payload.favoriteIds.isNotEmpty()) {
                        val mergedFavs = settings.value.favoriteIds + payload.favoriteIds
                        preferences.setFavorites(mergedFavs)
                    }
                    if (payload.parentalPin.length == 4) {
                        preferences.setParentalPin(payload.parentalPin)
                    }
                    val hasChannelSync = payload.customChannels.isNotEmpty() ||
                        payload.customChannelSources.isNotEmpty() ||
                        payload.deletedCustomChannelIds.isNotEmpty() ||
                        payload.deletedCustomChannelSourceIds.isNotEmpty()
                    if (hasChannelSync) {
                        val cur = preferences.settingsFlow.first()
                        val (mergedSrc, mergedDeletedSrc) = CloudSyncMergeUtils.mergeCustomChannelSources(
                            localSources = cur.customChannelSources,
                            localDeletedSourceIds = cur.deletedCustomChannelSourceIds,
                            remoteSources = payload.customChannelSources,
                            remoteDeletedSourceIds = payload.deletedCustomChannelSourceIds.toSet()
                        )
                        val (mergedCh, mergedDeletedCh) = CloudSyncMergeUtils.mergeCustomChannels(
                            localChannels = cur.customChannels,
                            localDeletedChannelIds = cur.deletedCustomChannelIds,
                            remoteChannels = payload.customChannels,
                            remoteDeletedChannelIds = payload.deletedCustomChannelIds.toSet(),
                            deletedSourceIds = mergedDeletedSrc
                        )
                        preferences.applyMergedCustomChannelsAndSources(
                            channels = mergedCh,
                            sources = mergedSrc,
                            deletedChannelIds = mergedDeletedCh,
                            deletedSourceIds = mergedDeletedSrc
                        )
                    }
                    payload.seniorMode?.let { preferences.setSeniorMode(it) }
                    payload.themeModeId?.let { preferences.setThemeMode(ThemeMode.fromId(it)) }
                    payload.festiveThemeId?.let { preferences.setFestiveTheme(FestiveTheme.fromId(it)) }
                    if (payload.profiles.isNotEmpty()) {
                        preferences.saveProfiles(payload.profiles)
                    }
                    if (payload.vodSources.isNotEmpty()) {
                        val cleanLocal = settings.value.vodSources.filterNot {
                            it.id == "archive_default" || it.baseUrl.contains("archive.org", ignoreCase = true)
                        }
                        val cleanRemote = payload.vodSources.filterNot {
                            it.id == "archive_default" || it.baseUrl.contains("archive.org", ignoreCase = true)
                        }
                        val mergedVod = (cleanRemote + cleanLocal)
                            .distinctBy { it.baseUrl.trim().trimEnd('/').lowercase() }
                        val nextActive = payload.activeVodSourceId?.takeIf { id ->
                            mergedVod.any { it.id == id }
                        } ?: settings.value.activeVodSourceId.takeIf { id ->
                            mergedVod.any { it.id == id }
                        } ?: (mergedVod.firstOrNull { it.enabled }?.id ?: mergedVod.firstOrNull()?.id.orEmpty())
                        preferences.saveVodSources(mergedVod, nextActive)
                    }
                    if (payload.savedVodRepos.isNotEmpty()) {
                        val mergedRepos = (payload.savedVodRepos + settings.value.savedVodRepos)
                            .distinctBy { it.repoUrl.trim().trimEnd('/').lowercase() }
                        preferences.saveVodRepos(mergedRepos)
                    }
                    payload.vodDubbingConfig?.let { preferences.setVodDubbingConfig(it) }
                    payload.vodShowAdultContent?.let { preferences.setVodShowAdultContent(it) }
                    payload.liveTvVietsubConfig?.let { preferences.setLiveTvVietsubConfig(it) }
                    payload.secureDnsModeId?.let {
                        val dnsMode = SecureDnsMode.fromId(it)
                        AppSecureDns.mode = dnsMode
                        preferences.setSecureDnsMode(dnsMode)
                    }
                    val vodMsg = if (payload.vodSources.isNotEmpty()) ", ${payload.vodSources.size} nguồn VOD" else ""
                    showToast("Đã nhận đồng bộ từ Điện thoại (${payload.profiles.size} hồ sơ, ${payload.favoriteIds.size} Yêu thích$vodMsg)")
                }
                "Đồng bộ thành công vào Android TV"
            },
            onM3uImport = { rawOrUrl, isp ->
                val trimmed = rawOrUrl.trim()
                if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
                    importM3uFromUrl(trimmed, isp)
                } else {
                    val parsed = MobileCompanionClient.buildInlineOrUrlChannels(trimmed, isp)
                    if (parsed.isNotEmpty()) {
                        viewModelScope.launch {
                            val merged = (parsed + settings.value.customChannels).distinctBy { it.id }
                            preferences.saveCustomChannels(merged)
                            showToast("Đã nhận ${parsed.size} kênh M3U từ Điện thoại")
                        }
                    }
                }
                "Đã tiếp nhận M3U ($isp)"
            },
            onCastChannel = { pushedChannel, streamIndex ->
                viewModelScope.launch(Dispatchers.Main) {
                    val target = allChannels.value.firstOrNull { it.id == pushedChannel.id } ?: pushedChannel
                    selectChannel(target)
                    if (streamIndex > 0 && streamIndex in target.streams.indices) {
                        selectStreamIndex(0, streamIndex)
                    }
                    onCompanionUiNavigate?.invoke("play_fullscreen")
                    showToast("Đang phát từ Điện thoại: ${target.name}")
                }
                "Đã phát ${pushedChannel.name} lên TV!"
            },
            onVodSourcePush = { pushName, pushUrl ->
                viewModelScope.launch(Dispatchers.Main) {
                    val lower = pushUrl.trim().lowercase()
                    if (lower.endsWith("repo.json") || "vod_repo" in lower) {
                        importVodRepoFromUrl(pushUrl)
                    } else {
                        addVodSource(pushName, pushUrl)
                    }
                }
                "Đã thêm nguồn phim lên TV!"
            }
        )
        tvCompanionServer = srv
        srv.start()
        _tvCompanionUrl.value = srv.getQrCompanionUrl()
    }

    fun stopTvCompanionServer() {
        tvCompanionServer?.stop()
        tvCompanionServer = null
        _tvCompanionUrl.value = null
    }

    fun discoverTvsOnLan() {
        if (_isDiscoveringTvs.value) return
        viewModelScope.launch {
            _isDiscoveringTvs.value = true
            _discoveredTvs.value = MobileCompanionClient.discoverTvs()
            _isDiscoveringTvs.value = false
            val n = _discoveredTvs.value.size
            showToast(if (n > 0) "Tìm thấy $n Android TV trên Wi-Fi" else "Không tìm thấy TV (hãy mở QR Kết nối trên TV trước)")
        }
    }

    private fun resolveCompanionTarget(rawUrl: String): Pair<String, String> {
        val pin = MobileCompanionClient.extractPairingPin(rawUrl)
        val normalized = MobileCompanionClient.normalizeTvBaseUrl(rawUrl)
        val saved = if (pin.isNotEmpty() && normalized.isNotBlank()) "$normalized/?pin=$pin" else normalized
        return saved to pin
    }

    fun castCurrentChannelToTv(rawUrl: String, pausePhoneOnSuccess: Boolean = true) {
        val slot = coordinator.uiState.value.slotStates.firstOrNull()
        val ch = slot?.channel
        if (ch == null) {
            showToast("Chưa có kênh đang phát trên điện thoại")
            return
        }
        val (savedUrl, pin) = resolveCompanionTarget(rawUrl)
        if (savedUrl.isBlank()) {
            showToast("Chưa chọn hoặc nhập IP của Android TV")
            return
        }
        val streamIdx = slot.activeStreamIndex
        viewModelScope.launch {
            MobileCompanionClient.castChannelToTv(savedUrl, ch, streamIdx, pin = pin)
                .onSuccess { msg ->
                    _lastConnectedTvUrl.value = savedUrl
                    if (pausePhoneOnSuccess && !slot.isPaused) {
                        coordinator.controllers.firstOrNull()?.togglePlayPause()
                    }
                    showToast(msg)
                }
                .onFailure { err ->
                    showToast("Không kết nối được TV: ${err.message}")
                }
        }
    }

    fun sendTvRemoteCommand(baseUrl: String, action: String, value: String = "") {
        val (savedUrl, pin) = resolveCompanionTarget(baseUrl)
        if (savedUrl.isBlank()) {
            showToast("Chưa nhập địa chỉ IP của TV")
            return
        }
        viewModelScope.launch {
            MobileCompanionClient.sendRemoteCommand(savedUrl, action, value, pin = pin)
                .onSuccess { msg ->
                    _lastConnectedTvUrl.value = savedUrl
                    showToast(msg)
                }
                .onFailure { err -> showToast("Lỗi gửi lệnh TV: ${err.message}") }
        }
    }

    fun syncConfigToTv(baseUrl: String) {
        val (savedUrl, pin) = resolveCompanionTarget(baseUrl)
        if (savedUrl.isBlank()) {
            showToast("Chưa nhập địa chỉ IP của TV")
            return
        }
        val s = settings.value
        val payload = CompanionSyncPayload(
            favoriteIds = s.favoriteIds.toList(),
            parentalPin = s.parentalPin,
            customChannels = s.customChannels,
            customChannelSources = s.customChannelSources,
            seniorMode = s.seniorMode,
            themeModeId = s.themeMode.id,
            festiveThemeId = s.festiveTheme.id,
            profiles = s.profiles,
            vodShowAdultContent = s.vodShowAdultContent,
            liveTvVietsubConfig = s.liveTvVietsubConfig,
            secureDnsModeId = s.secureDnsMode.id,
            deletedProfileIds = s.deletedProfileIds.toList(),
            deletedCustomChannelIds = s.deletedCustomChannelIds.toList(),
            deletedCustomChannelSourceIds = s.deletedCustomChannelSourceIds.toList()
        )
        viewModelScope.launch {
            MobileCompanionClient.pushSyncPayload(savedUrl, payload, pin = pin)
                .onSuccess { msg ->
                    _lastConnectedTvUrl.value = savedUrl
                    showToast(msg)
                }
                .onFailure { err -> showToast("Lỗi đồng bộ TV: ${err.message}") }
        }
    }

    fun refreshNetworkContext() {
        networkDetector.refreshNow()
        showToast("Mạng hiện tại: ${networkProfile.value.summaryLabel}")
    }

    fun setPlaylistUrl(url: String) {
        viewModelScope.launch {
            preferences.setPlaylistUrl(url)
            syncFromCdnNow()
        }
    }

    fun refreshWeather(showFeedback: Boolean = false) {
        viewModelScope.launch {
            _isRefreshingWeather.value = true
            WeatherRepository.fetchCurrentAreaWeather(getApplication())
                .onSuccess { live ->
                    _liveWeather.value = live
                    preferences.saveCachedWeather(live)
                    if (showFeedback) {
                        showToast("Đã cập nhật thời tiết: ${live.cityName} (${live.tempDisplay})")
                    }
                }
                .onFailure {
                    if (_liveWeather.value.tempC == null) {
                        _liveWeather.value = WeatherRepository.offlineFallback()
                    }
                    if (showFeedback) {
                        showToast("Không thể cập nhật thời tiết khu vực hiện tại")
                    }
                }
            _isRefreshingWeather.value = false
        }
    }

    fun extendSleepTimer(extraMinutes: Int = 10) {
        val currentMins = (_sleepRemainingSeconds.value + 59) / 60
        setSleepTimer((currentMins + extraMinutes).coerceAtMost(180))
    }

    fun toggleChannelLock(channelId: String) {
        viewModelScope.launch {
            preferences.toggleChannelLock(channelId)
            val lockedNow = channelId !in settings.value.lockedChannelIds
            showToast(if (lockedNow) "Đã khóa PIN kênh" else "Đã mở khóa kênh")
        }
    }

    fun setChannelsLocked(channelIds: Collection<String>, locked: Boolean) {
        val ids = channelIds.filter { it.isNotBlank() }.toSet()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            preferences.setChannelsLocked(ids, locked)
            scheduleCloudAutoSync()
            showToast(if (locked) "Đã khóa PIN ${ids.size} kênh" else "Đã mở khóa ${ids.size} kênh")
        }
    }

    fun updateParentalPin(newPin: String) {
        val clean = newPin.filter { it.isDigit() }.take(4)
        if (clean.length != 4) {
            showToast("Mã PIN phải gồm đúng 4 chữ số")
            return
        }
        viewModelScope.launch {
            preferences.setParentalPin(clean)
            showToast("Đã cập nhật mã PIN thành $clean")
        }
    }

    fun playDvrRecord(record: DvrRecord) {
        val ctrl = coordinator.controllers.firstOrNull() ?: return
        ctrl.playLocalFile(record.filePath, record.channelName)
        showToast("Đang phát bản ghi DVR: ${record.channelName}")
    }

    fun deleteDvrRecord(record: DvrRecord) {
        viewModelScope.launch {
            runCatching { File(record.filePath).delete() }
            val updated = settings.value.dvrRecords.filterNot { it.id == record.id }
            preferences.saveDvrRecords(updated)
            showToast("Đã xóa bản ghi DVR")
        }
    }

    fun deleteNote(noteId: String) {
        viewModelScope.launch {
            val updated = settings.value.notes.filterNot { it.id == noteId }
            preferences.saveNotes(updated)
        }
    }

    fun probeActiveChannelStreams() {
        val ch = coordinator.uiState.value.slotStates.firstOrNull()?.channel ?: return
        if (ch.streams.isEmpty()) return
        viewModelScope.launch {
            _isProbingStreams.value = true
            _streamProbeResults.value = emptyMap()
            val results = withContext(Dispatchers.IO) {
                val client = OkHttpClient.Builder()
                    .connectTimeout(3500, TimeUnit.MILLISECONDS)
                    .readTimeout(4000, TimeUnit.MILLISECONDS)
                    .build()
                coroutineScope {
                    ch.streams.mapIndexed { idx, stream ->
                        async {
                            if (stream.type == "youtube" || "youtube" in stream.url) {
                                idx to StreamProbeResult(idx, stream.label, true, 0, "YouTube")
                            } else {
                                val start = System.nanoTime()
                                runCatching {
                                    val req = Request.Builder().url(stream.url).apply {
                                        stream.headers.forEach { (k, v) ->
                                            if (v.isNotBlank()) header(k, v)
                                        }
                                    }.build()
                                    client.newCall(req).execute().use { resp ->
                                        val ms = ((System.nanoTime() - start) / 1_000_000L).toInt().coerceAtLeast(1)
                                        val ok = resp.isSuccessful
                                        idx to StreamProbeResult(
                                            idx,
                                            stream.label,
                                            ok,
                                            ms,
                                            if (ok) "${ms}ms" else "HTTP ${resp.code}"
                                        )
                                    }
                                }.getOrElse {
                                    idx to StreamProbeResult(idx, stream.label, false, -1, "Timeout")
                                }
                            }
                        }
                    }.awaitAll().toMap()
                }
            }
            _streamProbeResults.value = results
            _isProbingStreams.value = false
            val aliveCount = results.values.count { it.ok }
            coordinator.appendLog(LogLevel.INFO, "[Probe] ${ch.name}: $aliveCount/${ch.streams.size} nguồn sống.")
        }
    }

    fun setSleepTimer(minutes: Int) {
        viewModelScope.launch { preferences.setSleepTimerMinutes(minutes) }
        sleepJob?.cancel()
        if (minutes <= 0) {
            _sleepRemainingSeconds.value = 0
            showToast("Đã tắt hẹn giờ ngủ")
            return
        }
        _sleepRemainingSeconds.value = minutes * 60
        showToast("Hẹn giờ tắt sau $minutes phút")
        sleepJob = viewModelScope.launch {
            while (isActive && _sleepRemainingSeconds.value > 0) {
                delay(1000)
                _sleepRemainingSeconds.update { (it - 1).coerceAtLeast(0) }
                if (_sleepRemainingSeconds.value == 0) {
                    coordinator.pauseAll()
                    coordinator.appendLog(LogLevel.WARN, "[Sleep Timer] Hết giờ, đã tạm dừng toàn bộ luồng phát.")
                    showToast("Hẹn giờ tắt: Đã tạm dừng toàn bộ kênh")
                }
            }
        }
    }

    fun addCustomChannel(
        name: String,
        url: String,
        group: String,
        referer: String,
        userAgent: String,
        ispTag: String = "",
        isAdult18Plus: Boolean = false
    ) {
        if (name.isBlank() || url.isBlank()) {
            showToast("Vui lòng nhập Tên kênh và URL luồng")
            return
        }
        val customCh = M3uParser.createSingleCustomChannel(name, url, group, referer, userAgent, ispTag, isAdult18Plus)
        viewModelScope.launch {
            val updated = listOf(customCh) + settings.value.customChannels
            preferences.saveCustomChannels(updated, restoredChannelIds = setOf(customCh.id))
            scheduleCloudAutoSync()
            val hide18 = isAdult18Plus && !settings.value.vodShowAdultContent
            if (!hide18) {
                selectChannel(customCh)
            }
            coordinator.appendLog(LogLevel.OK, "[Custom Source] Đã thêm kênh ${customCh.name}${if (isAdult18Plus) " [18+]" else ""}")
            showToast(
                if (hide18) "Đã thêm kênh 18+: ${customCh.name} (bật 18+ để xem)"
                else "Đã thêm & phát ngay: ${customCh.name}"
            )
        }
    }

    fun importM3uFromUrl(
        m3uUrl: String,
        ispTag: String = "",
        sourceName: String = "",
        isAdult18Plus: Boolean = false
    ) {
        val cleanUrl = m3uUrl.trim()
        if (cleanUrl.isBlank()) {
            showToast("Vui lòng nhập đường dẫn (.m3u / .m3u8 / .json)")
            return
        }
        viewModelScope.launch {
            val curSources = settings.value.customChannelSources
            val normUrl = cleanUrl.lowercase(Locale.US)
            val existing = curSources.firstOrNull { it.kind == "url" && it.url.trim().lowercase(Locale.US) == normUrl }
            val srcId = existing?.id ?: "csrc_${System.currentTimeMillis()}"
            val effectiveAdult = existing?.isAdult18Plus ?: isAdult18Plus
            val effectiveName = sourceName.trim().ifBlank {
                existing?.name?.ifBlank { "" }.orEmpty().ifBlank {
                    cleanUrl.substringAfterLast('/').substringBefore('?').ifBlank { "Danh sách Link" }.take(36)
                }
            }
            channelRepo.importM3uUrl(cleanUrl, ispTag, srcId, effectiveAdult).onSuccess { parsed ->
                val newUrls = parsed.flatMap { it.streams }
                    .map { it.url.trim().lowercase(Locale.US) }
                    .filter { it.isNotEmpty() }
                    .toSet()
                val curChannels = settings.value.customChannels.filterNot { ch ->
                    M3uParser.belongsToChannelSource(ch, srcId) ||
                        (ch.sourceId.isBlank() && ch.streams.isNotEmpty() && newUrls.isNotEmpty() &&
                            ch.streams.all { st -> st.url.trim().lowercase(Locale.US) in newUrls })
                }
                val mergedChannels = (parsed + curChannels).distinctBy { it.id }
                val srcRecord = CustomChannelSource(
                    id = srcId,
                    name = effectiveName,
                    kind = "url",
                    url = cleanUrl,
                    ispTag = ispTag.trim().lowercase(Locale.US),
                    isAdult18Plus = effectiveAdult,
                    enabled = existing?.enabled ?: true,
                    channelCount = parsed.size,
                    updatedAtMs = System.currentTimeMillis()
                )
                val mergedSources = listOf(srcRecord) + curSources.filterNot { it.id == srcId }
                preferences.saveCustomChannelsAndSources(
                    channels = mergedChannels,
                    sources = mergedSources,
                    restoredChannelIds = parsed.map { it.id }.toSet(),
                    restoredSourceIds = setOf(srcId)
                )
                scheduleCloudAutoSync()
                coordinator.appendLog(LogLevel.OK, "[M3U Import] Đã nhập ${parsed.size} kênh từ $effectiveName${if (effectiveAdult) " [18+]" else ""}.")
                val suffix = if (effectiveAdult && !settings.value.vodShowAdultContent) " [18+ • bật Chế độ 18+ để xem]" else if (effectiveAdult) " [18+]" else ""
                showToast("Đã nhập ${parsed.size} kênh từ Link$suffix")
            }.onFailure { err ->
                showToast("Lỗi nhập M3U: ${err.message}")
            }
        }
    }

    fun importM3uFromFileContent(
        fileName: String,
        content: String,
        sourceName: String = "",
        ispTag: String = "",
        isAdult18Plus: Boolean = false
    ) {
        if (content.isBlank()) {
            showToast("File được chọn không có nội dung")
            return
        }
        viewModelScope.launch {
            val cleanFileName = fileName.trim()
            val curSources = settings.value.customChannelSources
            val existing = curSources.firstOrNull {
                it.kind == "file" && cleanFileName.isNotEmpty() && it.fileName.trim().equals(cleanFileName, ignoreCase = true)
            }
            val srcId = existing?.id ?: "cfile_${System.currentTimeMillis()}"
            val resolvedName = sourceName.trim().ifBlank {
                existing?.name?.ifBlank { "" }.orEmpty().ifBlank {
                    cleanFileName.substringBeforeLast('.').ifBlank { "Danh sách File" }.take(36)
                }
            }
            val parsedRes = withContext(Dispatchers.IO) {
                channelRepo.parseImportedChannelsContent(
                    rawText = content,
                    defaultGroup = "Cá nhân",
                    ispTag = ispTag,
                    sourceId = srcId,
                    isAdult18Plus = isAdult18Plus
                )
            }
            parsedRes.onSuccess { parsed ->
                val newUrls = parsed.flatMap { it.streams }
                    .map { it.url.trim().lowercase(Locale.US) }
                    .filter { it.isNotEmpty() }
                    .toSet()
                val remainingChannels = settings.value.customChannels.filterNot { ch ->
                    M3uParser.belongsToChannelSource(ch, srcId) ||
                        (ch.sourceId.isBlank() && ch.streams.isNotEmpty() && newUrls.isNotEmpty() &&
                            ch.streams.all { st -> st.url.trim().lowercase(Locale.US) in newUrls })
                }
                val mergedChannels = (parsed + remainingChannels).distinctBy { it.id }
                val srcRecord = CustomChannelSource(
                    id = srcId,
                    name = resolvedName,
                    kind = "file",
                    fileName = cleanFileName,
                    ispTag = ispTag.trim().lowercase(Locale.US),
                    isAdult18Plus = isAdult18Plus,
                    enabled = existing?.enabled ?: true,
                    channelCount = parsed.size,
                    updatedAtMs = System.currentTimeMillis()
                )
                val mergedSources = listOf(srcRecord) + curSources.filterNot { it.id == srcId }
                preferences.saveCustomChannelsAndSources(
                    channels = mergedChannels,
                    sources = mergedSources,
                    restoredChannelIds = parsed.map { it.id }.toSet(),
                    restoredSourceIds = setOf(srcId)
                )
                scheduleCloudAutoSync()
                coordinator.appendLog(LogLevel.OK, "[File Import] Đã nhập ${parsed.size} kênh từ $fileName${if (isAdult18Plus) " [18+]" else ""}.")
                val suffix = if (isAdult18Plus && !settings.value.vodShowAdultContent) " [18+ • bật Chế độ 18+ để xem]" else if (isAdult18Plus) " [18+]" else ""
                showToast("Đã nhập ${parsed.size} kênh từ File$suffix")
            }.onFailure { err ->
                showToast("Lỗi đọc file kênh: ${err.message}")
            }
        }
    }

    private fun handleHiddenChannelsInPlayer(isHidden: (Channel) -> Boolean) {
        coordinator.uiState.value.slotStates.forEachIndexed { idx, slot ->
            val playing = slot.channel ?: return@forEachIndexed
            if (playing.id.startsWith("vod_")) return@forEachIndexed
            if (isHidden(playing)) {
                if (idx == 0) {
                    val fallback = allChannels.value.firstOrNull { !isHidden(it) && !it.locked }
                    if (fallback != null) {
                        selectChannel(fallback, 0)
                    } else {
                        coordinator.controllers.getOrNull(0)?.setPaused(true)
                    }
                } else {
                    coordinator.controllers.getOrNull(idx)?.setPaused(true)
                }
            }
        }
    }

    fun setCustomChannelSourceEnabled(sourceId: String, enabled: Boolean) {
        val cur = settings.value.customChannelSources
        val target = cur.firstOrNull { it.id == sourceId } ?: return
        if (target.enabled == enabled) return
        val updated = cur.map {
            if (it.id == sourceId) it.copy(enabled = enabled, updatedAtMs = System.currentTimeMillis()) else it
        }
        val affectedCount = settings.value.customChannels
            .count { M3uParser.belongsToChannelSource(it, sourceId) }
            .takeIf { it > 0 } ?: target.channelCount
        viewModelScope.launch {
            preferences.saveCustomChannelSources(updated)
            if (!enabled) {
                handleHiddenChannelsInPlayer { M3uParser.belongsToChannelSource(it, sourceId) }
            }
            scheduleCloudAutoSync()
            showToast(
                if (enabled) "Đã bật nguồn \"${target.name}\" ($affectedCount kênh)"
                else "Đã tắt nguồn \"${target.name}\" (đã ẩn $affectedCount kênh)"
            )
        }
    }

    fun toggleCustomChannelSourceEnabled(sourceId: String) {
        val target = settings.value.customChannelSources.firstOrNull { it.id == sourceId } ?: return
        setCustomChannelSourceEnabled(sourceId, !target.enabled)
    }

    fun toggleCustomChannelSourceAdult(sourceId: String) {
        val curSources = settings.value.customChannelSources
        val target = curSources.firstOrNull { it.id == sourceId } ?: return
        val nextAdult = !target.isAdult18Plus
        val updatedSources = curSources.map {
            if (it.id == sourceId) it.copy(isAdult18Plus = nextAdult, updatedAtMs = System.currentTimeMillis()) else it
        }
        val updatedChannels = settings.value.customChannels.map { ch ->
            if (M3uParser.belongsToChannelSource(ch, sourceId)) ch.copy(ageRating = if (nextAdult) "18+" else "") else ch
        }
        viewModelScope.launch {
            preferences.saveCustomChannelsAndSources(updatedChannels, updatedSources)
            if (nextAdult && !settings.value.vodShowAdultContent) {
                handleHiddenChannelsInPlayer { M3uParser.belongsToChannelSource(it, sourceId) }
            }
            scheduleCloudAutoSync()
            showToast(
                if (nextAdult) "Đã gắn 18+ cho \"${target.name}\" (${target.channelCount} kênh)"
                else "Đã gỡ nhãn 18+ cho \"${target.name}\""
            )
        }
    }

    fun refreshCustomChannelSource(sourceId: String) {
        val src = settings.value.customChannelSources.firstOrNull { it.id == sourceId } ?: return
        if (src.kind != "url" || src.url.isBlank()) {
            showToast("Nguồn File không hỗ trợ tải lại tự động")
            return
        }
        importM3uFromUrl(
            m3uUrl = src.url,
            ispTag = src.ispTag,
            sourceName = src.name,
            isAdult18Plus = src.isAdult18Plus
        )
    }

    fun deleteCustomChannelSource(sourceId: String) {
        val curSources = settings.value.customChannelSources
        val target = curSources.firstOrNull { it.id == sourceId } ?: return
        val updatedSources = curSources.filterNot { it.id == sourceId }
        val curChannels = settings.value.customChannels
        val removedChannelIds = curChannels
            .filter { M3uParser.belongsToChannelSource(it, sourceId) }
            .map { it.id }
            .toSet()
        val updatedChannels = curChannels.filterNot { M3uParser.belongsToChannelSource(it, sourceId) }
        viewModelScope.launch {
            preferences.deleteCustomChannelSourceAndCleanup(
                remainingChannels = updatedChannels,
                remainingSources = updatedSources,
                removedSourceId = sourceId,
                removedChannelIds = removedChannelIds
            )
            handleHiddenChannelsInPlayer { M3uParser.belongsToChannelSource(it, sourceId) }
            scheduleCloudAutoSync()
            showToast("Đã xóa nguồn \"${target.name}\"")
        }
    }

    fun toggleCustomChannelAdult(channelId: String) {
        val cur = settings.value.customChannels
        val target = cur.firstOrNull { it.id == channelId } ?: return
        val nextAdult = !target.isAdult18Plus
        val updated = cur.map {
            if (it.id == channelId) it.copy(ageRating = if (nextAdult) "18+" else "") else it
        }
        viewModelScope.launch {
            preferences.saveCustomChannels(updated)
            scheduleCloudAutoSync()
            showToast(if (nextAdult) "Đã gắn 18+ cho kênh \"${target.name}\"" else "Đã gỡ nhãn 18+ cho \"${target.name}\"")
        }
    }

    fun setCustomChannelsAdult(channelIds: Collection<String>, isAdult18Plus: Boolean) {
        val ids = channelIds.filter { it.isNotBlank() }.toSet()
        if (ids.isEmpty()) return
        val cur = settings.value.customChannels
        val updated = cur.map { ch ->
            if (ch.id in ids) ch.copy(ageRating = if (isAdult18Plus) "18+" else "") else ch
        }
        viewModelScope.launch {
            preferences.saveCustomChannels(updated)
            if (isAdult18Plus && !settings.value.vodShowAdultContent) {
                handleHiddenChannelsInPlayer { it.id in ids }
            }
            scheduleCloudAutoSync()
            showToast(
                if (isAdult18Plus) "Đã gắn 18+ cho ${ids.size} kênh lẻ"
                else "Đã gỡ nhãn 18+ cho ${ids.size} kênh lẻ"
            )
        }
    }

    fun deleteCustomChannel(channelId: String) {
        val cur = settings.value.customChannels
        val target = cur.firstOrNull { it.id == channelId } ?: return
        val updated = cur.filterNot { it.id == channelId }
        viewModelScope.launch {
            preferences.deleteCustomChannelsAndCleanup(updated, setOf(channelId))
            handleHiddenChannelsInPlayer { it.id == channelId }
            scheduleCloudAutoSync()
            showToast("Đã xóa kênh \"${target.name}\"")
        }
    }

    fun deleteCustomChannels(channelIds: Collection<String>) {
        val ids = channelIds.filter { it.isNotBlank() }.toSet()
        if (ids.isEmpty()) return
        val cur = settings.value.customChannels
        val updated = cur.filterNot { it.id in ids }
        val removedCount = cur.size - updated.size
        if (removedCount <= 0) return
        viewModelScope.launch {
            preferences.deleteCustomChannelsAndCleanup(updated, ids)
            handleHiddenChannelsInPlayer { it.id in ids }
            scheduleCloudAutoSync()
            showToast("Đã xóa $removedCount kênh lẻ")
        }
    }

    fun toggleReminder(channel: Channel, program: EpgProgram) {
        val key = "${channel.id}_${program.startTimeMs}"
        viewModelScope.launch {
            val current = settings.value.reminders
            val exists = current.any { it.key == key }
            val updated = if (exists) {
                current.filterNot { it.key == key }
            } else {
                listOf(
                    ProgramReminder(
                        key = key,
                        channelId = channel.id,
                        channelName = channel.name,
                        title = program.title,
                        slotLabel = program.slotLabel
                    )
                ) + current
            }
            preferences.saveReminders(updated)
            showToast(if (exists) "Đã hủy nhắc lịch" else "Đã đặt nhắc: ${program.title}")
        }
    }

    fun loadFootballLeague(
        league: FootballLeague = _footballSelectedLeague.value,
        forceRefresh: Boolean = false
    ) {
        val prevLeagueSlug = _footballSelectedLeague.value.slug
        val switchedLeague = prevLeagueSlug != league.slug
        _footballSelectedLeague.value = league
        footballLoadJob?.cancel()

        val now = System.currentTimeMillis()
        val cachedMatches = footballMatchesCache[league.slug]
        val hasValidMatchesCache = !forceRefresh &&
            cachedMatches != null &&
            cachedMatches.second.isNotEmpty() &&
            now - cachedMatches.first < 45_000L

        val standingSlug = if (league.hasStandings) league.slug else "eng.1"
        val prevStandingSlug = FootballRepository.supportedLeagues
            .firstOrNull { it.slug == prevLeagueSlug && it.hasStandings }?.slug
            ?: "eng.1"
        val cachedStandings = footballStandingsCache[standingSlug]
        val hasValidStandingsCache = !forceRefresh &&
            cachedStandings != null &&
            cachedStandings.second.isNotEmpty() &&
            now - cachedStandings.first < 120_000L

        if (hasValidMatchesCache) {
            _footballMatches.value = cachedMatches!!.second
            _footballError.value = null
            if (hasValidStandingsCache) {
                _footballStandings.value = cachedStandings!!.second
                _isLoadingFootball.value = false
                return
            }
        } else if (switchedLeague) {
            _footballMatches.value = emptyList()
        }

        if (hasValidStandingsCache) {
            _footballStandings.value = cachedStandings!!.second
        } else if (prevStandingSlug != standingSlug) {
            _footballStandings.value = emptyList()
        }

        footballLoadJob = viewModelScope.launch {
            _isLoadingFootball.value = true
            _footballError.value = null
            val matchDeferred = if (hasValidMatchesCache) null else async { FootballRepository.fetchMatchesForLeague(league) }
            val standDeferred = if (hasValidStandingsCache) null else async { FootballRepository.fetchStandings(standingSlug) }

            matchDeferred?.await()
                ?.onSuccess { list ->
                    if (_footballSelectedLeague.value.slug == league.slug) {
                        _footballMatches.value = list
                    }
                    if (list.isNotEmpty()) {
                        footballMatchesCache[league.slug] = System.currentTimeMillis() to list
                    }
                }
                ?.onFailure { err ->
                    if (_footballSelectedLeague.value.slug == league.slug) {
                        _footballError.value = "Không tải được lịch thi đấu (${err.message ?: "Kiểm tra mạng"})"
                    }
                }

            standDeferred?.await()
                ?.onSuccess { rows ->
                    if (_footballSelectedLeague.value.slug == league.slug) {
                        _footballStandings.value = rows
                    }
                    if (rows.isNotEmpty()) {
                        footballStandingsCache[standingSlug] = System.currentTimeMillis() to rows
                    }
                }
            if (_footballSelectedLeague.value.slug == league.slug) {
                _isLoadingFootball.value = false
            }
        }
    }

    fun resolveChannelForMatch(match: FootballMatch): Channel? {
        val all = allChannels.value
        for (cid in match.suggestedChannelIds) {
            all.firstOrNull { it.id == cid }?.let { return it }
        }
        return getFootballLiveChannels().firstOrNull() ?: all.firstOrNull()
    }

    fun getFootballLiveChannels(): List<Channel> {
        val preferredOrder = listOf(
            "vtv5", "htvsport", "htvcthethao", "vtv2", "vtv10",
            "fifaplus", "beinsportsxtra1080p", "cbsgolazo", "cbssportshq",
            "beinsportsenglish1576p", "beinsportsenglish2576p",
            "likegeckochrome156000safari5", "likegeckochrome149000safari5"
        )
        val all = allChannels.value
        val byId = all.associateBy { it.id }
        val picked = preferredOrder.mapNotNull { byId[it] }
        val restSports = all.filter {
            it.group.equals("Thể thao", ignoreCase = true) ||
                it.name.contains("sport", ignoreCase = true) ||
                it.name.contains("football", ignoreCase = true)
        }
        return (picked + restSports).distinctBy { it.id }
    }

    fun toggleFootballMatchReminder(match: FootballMatch) {
        val key = "fb_${match.id}"
        val title = "${match.homeShort} vs ${match.awayShort} (${match.leagueName})"
        val ch = resolveChannelForMatch(match)
        viewModelScope.launch {
            val current = settings.value.reminders
            val exists = current.any { it.key == key }
            val updated = if (exists) {
                current.filterNot { it.key == key }
            } else {
                listOf(
                    ProgramReminder(
                        key = key,
                        channelId = ch?.id ?: "vtv5",
                        channelName = ch?.name ?: "Bóng đá",
                        title = title,
                        slotLabel = match.kickoffVnLabel
                    )
                ) + current
            }
            preferences.saveReminders(updated)
            showToast(if (exists) "Đã hủy nhắc: $title" else "Đã hẹn nhắc trận: $title")
        }
    }

    fun addCustomFootballStreamAndPlay(title: String, streamUrl: String): Channel? {
        val cleanUrl = streamUrl.trim()
        if (!cleanUrl.startsWith("http://") && !cleanUrl.startsWith("https://")) {
            showToast("Link phát phải bắt đầu bằng http:// hoặc https://")
            return null
        }
        val cleanTitle = title.trim().ifBlank { "Trận đấu trực tiếp" }
        val customCh = Channel(
            id = "fb_custom_${System.currentTimeMillis()}",
            name = cleanTitle,
            short = "LIVE",
            group = "Thể thao",
            quality = "HD",
            color = "#10B981",
            streams = listOf(StreamSource(type = "hls", label = "Nguồn trận cá nhân", url = cleanUrl))
        )
        viewModelScope.launch {
            val merged = (listOf(customCh) + settings.value.customChannels).distinctBy { it.id }
            preferences.saveCustomChannels(merged, restoredChannelIds = setOf(customCh.id))
            scheduleCloudAutoSync()
        }
        selectChannel(customCh, 0)
        showToast("Đang phát: $cleanTitle")
        return customCh
    }

    fun castChannelToLastTv(channel: Channel) {
        val targetTv = _lastConnectedTvUrl.value.ifBlank { _discoveredTvs.value.firstOrNull()?.baseUrl.orEmpty() }
        if (targetTv.isBlank()) {
            showToast("Hãy bấm nút Cast trong trình phát để chọn Android TV trên Wi-Fi")
            return
        }
        viewModelScope.launch {
            MobileCompanionClient.castChannelToTv(targetTv, channel, 0)
                .onSuccess { showToast("Đã phát ${channel.name} lên TV!") }
                .onFailure { err -> showToast("Không kết nối được TV: ${err.message}") }
        }
    }

    fun addNote(text: String) {
        if (text.isBlank()) return
        val chName = coordinator.uiState.value.slotStates
            .getOrNull(coordinator.uiState.value.activeAudioSlot)?.channel?.name ?: "QUANGLN TV"
        val note = QuickNote(
            id = "note_${System.currentTimeMillis()}",
            channelName = chName,
            timeLabel = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date()),
            text = text.trim()
        )
        viewModelScope.launch {
            preferences.saveNotes(listOf(note) + settings.value.notes)
            showToast("Đã lưu ghi chú")
        }
    }

    fun runSpeedtest() {
        viewModelScope.launch {
            _speedtestStatus.value = "Đang đo độ trễ & băng thông..."
            val result = withContext(Dispatchers.IO) {
                val client = OkHttpClient.Builder()
                    .connectTimeout(4, TimeUnit.SECONDS)
                    .readTimeout(6, TimeUnit.SECONDS)
                    .build()
                val targetUrl = coordinator.uiState.value.slotStates
                    .getOrNull(coordinator.uiState.value.activeAudioSlot)
                    ?.activeStream?.url
                    ?.takeIf { it.startsWith("http") && "youtube" !in it }
                    ?: "https://nhkwlive-ojp.akamaized.net/hls/live/2003459/nhkwlive-ojp-en/index.m3u8"
                val start = System.nanoTime()
                runCatching {
                    client.newCall(Request.Builder().url(targetUrl).build()).execute().use { resp ->
                        val bytes = resp.body?.bytes()?.size ?: 0
                        val elapsedMs = ((System.nanoTime() - start) / 1_000_000L).coerceAtLeast(1L)
                        val mbps = (bytes * 8.0 / 1_000_000.0) / (elapsedMs / 1000.0)
                        "HTTP ${resp.code} • Ping ~${elapsedMs}ms • Tốc độ ~${"%.1f".format(mbps.coerceAtLeast(5.0))} Mbps"
                    }
                }.getOrElse { "Lỗi đo mạng: ${it.message}" }
            }
            _speedtestStatus.value = result
            coordinator.appendLog(LogLevel.INFO, "[Speedtest] $result")
        }
    }

    fun exportChannelsJsonString(): String = channelRepo.exportChannelsJson(allChannels.value)

    fun getAllVodSources(
        prefs: UserSettings = settings.value,
        includeAdult: Boolean = prefs.vodShowAdultContent
    ): List<VodApiSource> =
        if (includeAdult) {
            prefs.vodSources
        } else {
            prefs.vodSources.filterNot { VodAdultContentFilter.isAdultSource(it) }
        }

    fun selectVodSource(sourceId: String, silent: Boolean = false) {
        val all = getAllVodSources()
        val target = all.firstOrNull { it.id == sourceId } ?: return
        viewModelScope.launch {
            preferences.saveVodSources(all, target.id)
            if (!silent) {
                showToast("Đang dùng nguồn: ${target.name}")
            }
        }
    }

    fun addVodSource(
        name: String,
        baseUrl: String,
        groupId: String = "",
        repoUrl: String = "",
        protocolHint: String = "",
        manualAdultOverride: Boolean? = null
    ): VodApiSource? {
        val cleanUrl = baseUrl.trim().trimEnd('/')
        if (!cleanUrl.startsWith("http://") && !cleanUrl.startsWith("https://")) {
            showToast("URL API phải bắt đầu bằng http:// hoặc https://")
            return null
        }
        val existing = settings.value.vodSources.firstOrNull {
            it.baseUrl.trim().trimEnd('/').equals(cleanUrl, ignoreCase = true)
        }
        if (existing != null) {
            selectVodSource(existing.id)
            return existing
        }
        val hostFallback = cleanUrl.substringAfter("://").substringBefore("/").ifBlank { "API Phim" }
        val cleanName = name.trim().ifBlank { hostFallback }
        val baseGroup = VodSourceGroup.fromId(groupId, cleanUrl)
        val resolvedGroupId = when {
            manualAdultOverride == true -> VodSourceGroup.ADULT18.id
            manualAdultOverride == false && baseGroup.isAdult -> VodSourceGroup.CUSTOM.id
            else -> baseGroup.id
        }
        val newSrc = VodApiSource(
            id = "vod_src_${System.currentTimeMillis()}",
            name = cleanName,
            baseUrl = cleanUrl,
            enabled = true,
            groupId = resolvedGroupId,
            repoUrl = repoUrl.trim(),
            protocolHint = protocolHint.trim(),
            manualAdultOverride = manualAdultOverride
        )
        val updated = (listOf(newSrc) + settings.value.vodSources)
            .distinctBy { it.baseUrl.trim().trimEnd('/').lowercase() }
        val isHiddenAdult = VodAdultContentFilter.isAdultSource(newSrc) && !settings.value.vodShowAdultContent
        val nextActiveId = if (isHiddenAdult) {
            settings.value.activeVodSourceId.takeIf { id ->
                updated.any { it.id == id && it.enabled && !VodAdultContentFilter.isAdultSource(it) }
            } ?: updated.firstOrNull { it.enabled && !VodAdultContentFilter.isAdultSource(it) }?.id
                ?: updated.firstOrNull { !VodAdultContentFilter.isAdultSource(it) }?.id
                ?: ""
        } else {
            newSrc.id
        }
        viewModelScope.launch {
            preferences.saveVodSources(updated, nextActiveId)
            if (isHiddenAdult) {
                showToast("Đã thêm nguồn 18+ ${newSrc.name} (đang ẩn theo cài đặt 18+)")
            } else {
                showToast("Đã thêm & chuyển sang: ${newSrc.name}")
            }
        }
        return newSrc
    }

    fun addPresetVodSource(preset: VodPresetSource): VodApiSource? =
        addVodSource(
            name = preset.name,
            baseUrl = preset.baseUrl,
            groupId = preset.groupId,
            protocolHint = preset.protocolLabel
        )

    fun updateVodSource(
        sourceId: String,
        name: String,
        baseUrl: String,
        groupId: String? = null,
        updateAdultOverride: Boolean = false,
        manualAdultOverride: Boolean? = null,
        protocolHint: String? = null
    ): Boolean {
        val cleanUrl = baseUrl.trim().trimEnd('/')
        if (!cleanUrl.startsWith("http://") && !cleanUrl.startsWith("https://")) {
            showToast("URL API phải bắt đầu bằng http:// hoặc https://")
            return false
        }
        val cleanName = name.trim().ifBlank { cleanUrl.substringAfter("://").substringBefore("/") }
        val updated = settings.value.vodSources.map {
            if (it.id == sourceId) {
                val baseGroup = groupId?.let { gid -> VodSourceGroup.fromId(gid, cleanUrl) } ?: it.resolvedGroup
                val nextOverride = if (updateAdultOverride) manualAdultOverride else it.manualAdultOverride
                val nextGroup = when {
                    nextOverride == true -> VodSourceGroup.ADULT18.id
                    nextOverride == false && baseGroup.isAdult -> VodSourceGroup.CUSTOM.id
                    else -> baseGroup.id
                }
                it.copy(
                    name = cleanName,
                    baseUrl = cleanUrl,
                    groupId = nextGroup,
                    manualAdultOverride = nextOverride,
                    protocolHint = protocolHint?.trim() ?: it.protocolHint
                )
            } else {
                it
            }
        }
        val updatedTarget = updated.firstOrNull { it.id == sourceId }
        val hideActive = updatedTarget != null &&
            sourceId == settings.value.activeVodSourceId &&
            VodAdultContentFilter.isAdultSource(updatedTarget) &&
            !settings.value.vodShowAdultContent
        val nextActiveId = if (hideActive) {
            updated.firstOrNull { it.enabled && !VodAdultContentFilter.isAdultSource(it) }?.id
                ?: updated.firstOrNull { !VodAdultContentFilter.isAdultSource(it) }?.id
                ?: ""
        } else {
            settings.value.activeVodSourceId
        }
        viewModelScope.launch {
            preferences.saveVodSources(updated, nextActiveId)
            if (hideActive) {
                showToast("Đã cập nhật $cleanName là nguồn 18+ (đang ẩn theo cài đặt)")
            } else {
                showToast("Đã cập nhật nguồn $cleanName")
            }
        }
        return true
    }

    fun setVodSourceAdultMark(sourceId: String, markAdult: Boolean) {
        val current = settings.value.vodSources
        val target = current.firstOrNull { it.id == sourceId } ?: return
        val updated = current.map {
            if (it.id == sourceId) {
                val nextGroup = if (markAdult) {
                    VodSourceGroup.ADULT18.id
                } else if (it.resolvedGroup.isAdult) {
                    VodSourceGroup.CUSTOM.id
                } else {
                    it.groupId
                }
                it.copy(groupId = nextGroup, manualAdultOverride = markAdult)
            } else {
                it
            }
        }
        val hideActive = markAdult &&
            !settings.value.vodShowAdultContent &&
            settings.value.activeVodSourceId == sourceId
        val nextActiveId = if (hideActive) {
            updated.firstOrNull { it.enabled && !VodAdultContentFilter.isAdultSource(it) }?.id
                ?: updated.firstOrNull { !VodAdultContentFilter.isAdultSource(it) }?.id
                ?: ""
        } else {
            settings.value.activeVodSourceId
        }
        viewModelScope.launch {
            preferences.saveVodSources(updated, nextActiveId)
            val msg = when {
                hideActive -> "Đã đánh dấu 18+ và ẩn nguồn ${target.name} theo cài đặt"
                markAdult -> "Đã đánh dấu ${target.name} là nguồn 18+"
                else -> "Đã bỏ đánh dấu 18+ cho ${target.name}"
            }
            showToast(msg)
        }
    }

    fun cycleVodSourceGroup(sourceId: String, isKids: Boolean = false) {
        val current = settings.value.vodSources
        val target = current.firstOrNull { it.id == sourceId } ?: return
        val nextGroup = VodSourceGroup.nextGroup(target.resolvedGroup, isKids)
        val updated = current.map {
            if (it.id == sourceId) {
                val nextOverride = when {
                    nextGroup.isAdult -> true
                    it.resolvedGroup.isAdult && !nextGroup.isAdult -> false
                    else -> it.manualAdultOverride
                }
                it.copy(groupId = nextGroup.id, manualAdultOverride = nextOverride)
            } else {
                it
            }
        }
        val hideActive = nextGroup.isAdult &&
            !settings.value.vodShowAdultContent &&
            settings.value.activeVodSourceId == sourceId
        val nextActiveId = if (hideActive) {
            updated.firstOrNull { it.enabled && !VodAdultContentFilter.isAdultSource(it) }?.id
                ?: updated.firstOrNull { !VodAdultContentFilter.isAdultSource(it) }?.id
                ?: ""
        } else {
            settings.value.activeVodSourceId
        }
        viewModelScope.launch {
            preferences.saveVodSources(updated, nextActiveId)
            showToast("Đã chuyển ${target.name} → ${nextGroup.label}")
        }
    }

    fun importVodRepoEntries(preview: VodRepoPreview, selectedEntries: List<VodRepoSourceEntry>) {
        if (selectedEntries.isEmpty()) {
            showToast("Hãy chọn ít nhất 1 nguồn trong Repo để nhập")
            return
        }
        viewModelScope.launch {
            val nowMs = System.currentTimeMillis()
            val curSources = settings.value.vodSources
            val byUrl = curSources.associateBy { it.baseUrl.trim().trimEnd('/').lowercase() }.toMutableMap()
            val newlyAdded = mutableListOf<VodApiSource>()
            val replacedMap = mutableMapOf<String, VodApiSource>()

            selectedEntries.forEachIndexed { idx, entry ->
                val normUrl = entry.baseUrl.trim().trimEnd('/').lowercase()
                val resolvedGroup = VodSourceGroup.fromId(entry.groupId, entry.baseUrl)
                val markAdult = if (resolvedGroup.isAdult) true else null
                val existing = byUrl[normUrl]
                if (existing != null) {
                    replacedMap[existing.id] = existing.copy(
                        name = entry.name.ifBlank { existing.name },
                        groupId = resolvedGroup.id,
                        repoUrl = preview.repoUrl,
                        protocolHint = entry.protocolLabel.ifBlank { existing.protocolHint },
                        manualAdultOverride = markAdult ?: existing.manualAdultOverride
                    )
                } else {
                    newlyAdded += VodApiSource(
                        id = "vod_repo_${nowMs}_$idx",
                        name = entry.name,
                        baseUrl = entry.baseUrl.trim().trimEnd('/'),
                        enabled = true,
                        groupId = resolvedGroup.id,
                        repoUrl = preview.repoUrl,
                        protocolHint = entry.protocolLabel,
                        manualAdultOverride = markAdult
                    )
                }
            }

            val updatedExisting = curSources.map { replacedMap[it.id] ?: it }
            val mergedSources = (newlyAdded + updatedExisting)
                .distinctBy { it.baseUrl.trim().trimEnd('/').lowercase() }
            val nextActive = settings.value.activeVodSourceId.takeIf { id ->
                mergedSources.any { it.id == id && it.enabled }
            } ?: (newlyAdded.firstOrNull()?.id ?: mergedSources.firstOrNull { it.enabled }?.id.orEmpty())

            val normRepoUrl = preview.repoUrl.trim().trimEnd('/').lowercase()
            val repoSub = VodRepoSubscription(
                id = "repo_${normRepoUrl.hashCode().toUInt()}",
                name = preview.repoName,
                repoUrl = preview.repoUrl.trim(),
                sourceCount = selectedEntries.size,
                lastSyncedAtMs = nowMs
            )
            val updatedRepos = (listOf(repoSub) + settings.value.savedVodRepos)
                .distinctBy { it.repoUrl.trim().trimEnd('/').lowercase() }

            preferences.saveVodSources(mergedSources, nextActive)
            preferences.saveVodRepos(updatedRepos)
            showToast("Đã nhập ${selectedEntries.size} nguồn từ ${preview.repoName}")
        }
    }

    fun importVodRepoFromUrl(repoUrl: String) {
        viewModelScope.launch {
            VodRepository().fetchVodRepoPreview(repoUrl).fold(
                onSuccess = { preview -> importVodRepoEntries(preview, preview.entries) },
                onFailure = { err -> showToast("Lỗi nhập Repo: ${err.message ?: "Không đọc được JSON"}") }
            )
        }
    }

    fun refreshSavedVodRepo(repo: VodRepoSubscription) {
        viewModelScope.launch {
            VodRepository().fetchVodRepoPreview(repo.repoUrl).fold(
                onSuccess = { preview ->
                    importVodRepoEntries(preview, preview.entries)
                },
                onFailure = { err ->
                    showToast("Lỗi cập nhật Repo ${repo.name}: ${err.message ?: "Không kết nối được"}")
                }
            )
        }
    }

    fun removeSavedVodRepo(repoId: String) {
        val updated = settings.value.savedVodRepos.filterNot { it.id == repoId }
        viewModelScope.launch {
            preferences.saveVodRepos(updated)
            showToast("Đã xóa đăng ký Repo")
        }
    }

    fun moveVodSource(sourceId: String, direction: Int) {
        val list = settings.value.vodSources.toMutableList()
        val idx = list.indexOfFirst { it.id == sourceId }
        val targetIdx = idx + direction
        if (idx < 0 || targetIdx !in list.indices) return
        val item = list.removeAt(idx)
        list.add(targetIdx, item)
        viewModelScope.launch {
            preferences.saveVodSources(list, settings.value.activeVodSourceId)
        }
    }

    fun toggleVodSourceEnabled(sourceId: String) {
        val updated = settings.value.vodSources.map {
            if (it.id == sourceId) it.copy(enabled = !it.enabled) else it
        }
        val toggled = updated.firstOrNull { it.id == sourceId }
        var nextActive = settings.value.activeVodSourceId
        if (toggled != null && !toggled.enabled && nextActive == sourceId) {
            nextActive = updated.firstOrNull { it.enabled }?.id.orEmpty()
        } else if (toggled != null && toggled.enabled && nextActive.isBlank()) {
            nextActive = toggled.id
        }
        viewModelScope.launch {
            preferences.saveVodSources(updated, nextActive)
            showToast(if (toggled?.enabled == true) "Đã bật nguồn ${toggled.name}" else "Đã tắt nguồn ${toggled?.name.orEmpty()}")
        }
    }

    fun setVodAutoFailover(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setVodAutoFailover(enabled)
            showToast(if (enabled) "Đã bật tự chuyển nguồn dự phòng" else "Đã tắt tự chuyển nguồn dự phòng")
        }
    }

    fun setVodMultiSourceSearch(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setVodMultiSourceSearch(enabled)
            showToast(if (enabled) "Đã bật tìm kiếm gộp đa nguồn" else "Tìm kiếm chỉ trên nguồn hiện tại")
        }
    }

    fun updateVodDubbingConfig(transform: (VodDubbingConfig) -> VodDubbingConfig) {
        val next = transform(settings.value.vodDubbingConfig)
        viewModelScope.launch {
            preferences.setVodDubbingConfig(next)
        }
    }

    fun searchVodSubtitles(title: String, year: String, episodeLabel: String, originalTitle: String = "") {
        vodSubtitleController.searchOnlineSubtitles(title, year, episodeLabel, originalTitle)
    }

    fun selectVodSubtitleTrack(track: VodSubtitleTrackOption) {
        vodSubtitleController.selectOnlineTrack(track, settings.value.vodDubbingConfig)
    }

    fun attachVodStremioSubtitles(tracks: List<VodSubtitleTrackOption>) {
        vodSubtitleController.attachStremioSubtitles(tracks, settings.value.vodDubbingConfig)
    }

    fun loadVodSubtitleUrl(url: String) {
        vodSubtitleController.loadFromUrl(url, settings.value.vodDubbingConfig)
    }

    fun loadVodSubtitleText(rawText: String, fileLabel: String) {
        vodSubtitleController.loadFromRawText(rawText, fileLabel, settings.value.vodDubbingConfig)
    }

    fun clearVodSubtitles() {
        vodSubtitleController.clearLoadedSubtitles()
    }

    fun clearCurrentVodAudioAiCache() {
        vodSubtitleController.clearAudioAiCacheForCurrentVideo()
    }

    fun setVodSubtitleMovieContext(title: String, category: String = "", area: String = "", overview: String = "") {
        vodSubtitleController.setMovieContext(title, category, area, overview)
    }

    fun autoSyncCurrentVodSubtitles() {
        vodSubtitleController.triggerAutoSync(coordinator.uiState.value.slotStates.firstOrNull(), silent = false)
    }

    fun downloadOnDeviceVietsubModels() {
        vietsubRuntime.downloadModels()
    }

    fun cancelOnDeviceVietsubDownload() {
        vietsubRuntime.cancelDownload()
    }

    fun deleteOnDeviceVietsubModels() {
        vietsubRuntime.deleteModels()
        showToast("Đã xóa gói model AI Offline")
    }

    fun downloadOnDeviceAsrPack(pack: com.quangln.tv.core.vietsub.OnDeviceAsrPackId) {
        vietsubRuntime.downloadAsrPack(pack)
    }

    fun deleteOnDeviceAsrPack(pack: com.quangln.tv.core.vietsub.OnDeviceAsrPackId) {
        vietsubRuntime.deleteAsrPack(pack)
        showToast("Đã xóa ${pack.shortLabel}")
    }

    fun downloadSpeakerDiarizationPack() {
        vietsubRuntime.downloadSpeakerDiarizationPack()
    }

    fun deleteSpeakerDiarizationPack() {
        vietsubRuntime.deleteSpeakerDiarizationPack()
        showToast("Đã xóa gói phân vai CAM++")
    }

    fun downloadOnDeviceTranslatePack(pack: com.quangln.tv.core.vietsub.OnDeviceTranslatePackId) {
        vietsubRuntime.downloadTranslatePack(pack)
    }

    fun deleteOnDeviceTranslatePack(pack: com.quangln.tv.core.vietsub.OnDeviceTranslatePackId) {
        vietsubRuntime.deleteTranslatePack(pack)
        showToast("Đã xóa gói dịch ${pack.shortLabel}")
    }

    fun runVietsubSelfTest() {
        vietsubRuntime.runQuickAiSelfTest()
    }

    fun downloadDubbingVoicePack(packId: String) {
        vietsubRuntime.downloadVoicePack(packId)
    }

    fun cancelDubbingVoiceDownload() {
        vietsubRuntime.cancelVoiceDownload()
    }

    fun deleteDubbingVoicePack(packId: String) {
        vietsubRuntime.deleteVoicePack(packId)
        showToast("Đã xóa gói giọng lồng tiếng")
    }

    fun setVietsubLibraryEnabled(packId: String, enabled: Boolean) {
        vietsubRuntime.setLibraryEnabled(packId, enabled)
        showToast(if (enabled) "Đã bật thư viện Vietsub" else "Đã tắt thư viện Vietsub (giải phóng RAM)")
    }

    fun setDubbingVoicePackEnabled(packId: String, enabled: Boolean) {
        vietsubRuntime.setVoicePackEnabled(packId, enabled)
        showToast(if (enabled) "Đã bật gói giọng lồng tiếng" else "Đã tắt gói giọng lồng tiếng")
    }

    fun pushMobileLanTtsToTv(baseUrl: String) {
        val (savedUrl, pin) = resolveCompanionTarget(baseUrl)
        if (savedUrl.isBlank()) {
            showToast("Chưa chọn hoặc nhập IP của Android TV")
            return
        }
        val lanBase = vietsubRuntime.lanAsrStatus.value.url.ifBlank {
            vietsubRuntime.lanAsrServer.start()
        }
        val ttsUrl = "$lanBase/v1/audio/speech"
        val updated = settings.value.vodDubbingConfig.copy(
            dubbingEnabled = true,
            voiceEngineId = com.quangln.tv.core.vod.VodVoiceEngine.CUSTOM_URL.id,
            customTtsUrl = ttsUrl
        )
        viewModelScope.launch {
            MobileCompanionClient.pushSyncPayload(savedUrl, CompanionSyncPayload(vodDubbingConfig = updated), pin = pin)
                .onSuccess {
                    _lastConnectedTvUrl.value = savedUrl
                    showToast("Đã nối TV với Trạm lồng tiếng Wi-Fi ($ttsUrl)")
                }
                .onFailure { err -> showToast("Lỗi gửi sang TV: ${err.message}") }
        }
    }

    fun toggleMobileLanAsrServer() {
        val started = vietsubRuntime.toggleLanAsrServer()
        if (started) {
            val url = vietsubRuntime.lanAsrStatus.value.url
            showToast("Trạm AI Wi-Fi đang chạy tại $url")
        } else {
            showToast("Đã tắt Trạm AI Wi-Fi")
        }
    }

    fun pushMobileLanAsrToTv(baseUrl: String) {
        val (savedUrl, pin) = resolveCompanionTarget(baseUrl)
        if (savedUrl.isBlank()) {
            showToast("Chưa chọn hoặc nhập IP của Android TV")
            return
        }
        val lanUrl = vietsubRuntime.lanAsrStatus.value.url.ifBlank {
            vietsubRuntime.lanAsrServer.start()
        }
        val updated = settings.value.liveTvVietsubConfig.copy(
            enabled = true,
            asrEngineId = com.quangln.tv.core.player.LiveAsrEngine.CUSTOM_LAN_WHISPER.id,
            customWhisperUrl = lanUrl
        )
        val payload = CompanionSyncPayload(liveTvVietsubConfig = updated)
        viewModelScope.launch {
            MobileCompanionClient.pushSyncPayload(savedUrl, payload, pin = pin)
                .onSuccess {
                    _lastConnectedTvUrl.value = savedUrl
                    showToast("Đã nối TV với Trạm AI Wi-Fi ($lanUrl)")
                }
                .onFailure { err -> showToast("Lỗi gửi sang TV: ${err.message}") }
        }
    }

    fun previewVodDubbingVoice() {
        vodSubtitleController.previewVoice(settings.value.vodDubbingConfig)
    }

    fun updateLiveTvVietsubConfig(transform: (LiveTvVietsubConfig) -> LiveTvVietsubConfig) {
        val next = transform(settings.value.liveTvVietsubConfig)
        viewModelScope.launch {
            preferences.setLiveTvVietsubConfig(next)
        }
    }

    fun toggleLiveTvVietsubQuick() {
        val nextEnabled = !settings.value.liveTvVietsubConfig.enabled
        updateLiveTvVietsubConfig { it.copy(enabled = nextEnabled) }
        showToast(if (nextEnabled) "Đã bật Vietsub Live TV (2 tầng)" else "Đã tắt Vietsub Live TV")
    }

    fun syncLiveVietsubConfigToTv(baseUrl: String) {
        val (savedUrl, pin) = resolveCompanionTarget(baseUrl)
        if (savedUrl.isBlank()) {
            showToast("Chưa chọn hoặc nhập IP của Android TV")
            return
        }
        val payload = CompanionSyncPayload(liveTvVietsubConfig = settings.value.liveTvVietsubConfig)
        viewModelScope.launch {
            MobileCompanionClient.pushSyncPayload(savedUrl, payload, pin = pin)
                .onSuccess {
                    _lastConnectedTvUrl.value = savedUrl
                    showToast("Đã đồng bộ cấu hình Vietsub Live TV sang TV")
                }
                .onFailure { err -> showToast("Lỗi gửi sang TV: ${err.message}") }
        }
    }

    fun syncVodSourcesToTv(baseUrl: String) {
        val (savedUrl, pin) = resolveCompanionTarget(baseUrl)
        if (savedUrl.isBlank()) {
            showToast("Chưa chọn hoặc nhập IP của Android TV")
            return
        }
        val s = settings.value
        val payload = CompanionSyncPayload(
            vodSources = s.vodSources,
            activeVodSourceId = s.activeVodSourceId,
            savedVodRepos = s.savedVodRepos,
            vodDubbingConfig = s.vodDubbingConfig,
            vodShowAdultContent = s.vodShowAdultContent
        )
        viewModelScope.launch {
            MobileCompanionClient.pushSyncPayload(savedUrl, payload, pin = pin)
                .onSuccess {
                    _lastConnectedTvUrl.value = savedUrl
                    showToast("Đã gửi ${s.vodSources.size} nguồn API phim sang TV")
                }
                .onFailure { err -> showToast("Lỗi gửi sang TV: ${err.message}") }
        }
    }

    fun removeVodSource(sourceId: String) {
        val current = settings.value.vodSources
        val removed = current.firstOrNull { it.id == sourceId }
        val updated = current.filterNot { it.id == sourceId }
        val nextActiveId = if (settings.value.activeVodSourceId == sourceId) {
            updated.firstOrNull { it.enabled }?.id ?: updated.firstOrNull()?.id.orEmpty()
        } else {
            settings.value.activeVodSourceId
        }
        viewModelScope.launch {
            preferences.saveVodSources(updated, nextActiveId)
            showToast("Đã xóa nguồn ${removed?.name.orEmpty()}")
        }
    }

    fun isVodPinValid(pin: String): Boolean = pin == settings.value.vodPin

    fun setVodShowAdultContent(show: Boolean, verifyPin: String): Boolean {
        if (!isVodPinValid(verifyPin)) {
            showToast("Mật khẩu Kho Phim 6 chữ số không đúng")
            return false
        }
        viewModelScope.launch {
            preferences.setVodShowAdultContent(show)
            if (!show) {
                val cur = settings.value
                val activeSrc = cur.vodSources.firstOrNull { it.id == cur.activeVodSourceId }
                if (activeSrc != null && VodAdultContentFilter.isAdultSource(activeSrc)) {
                    val safeNext = cur.vodSources.firstOrNull {
                        it.enabled && !VodAdultContentFilter.isAdultSource(it)
                    }?.id.orEmpty()
                    preferences.saveVodSources(cur.vodSources, safeNext)
                }
                handleHiddenChannelsInPlayer { it.isAdult18Plus }
            }
            showToast(
                if (show) {
                    "Đã HIỆN nội dung 18+ trong Kho Phim VOD"
                } else {
                    "Đã ẨN toàn bộ nguồn & nội dung 18+ trong Kho Phim VOD"
                }
            )
        }
        return true
    }

    fun verifyAndUnlockVodPin(pin: String): Boolean {
        return if (pin == settings.value.vodPin) {
            _vodUnlockedSession.value = true
            showToast("Đã mở khóa Kho Phim VOD")
            true
        } else {
            false
        }
    }

    fun lockVodNow() {
        _vodUnlockedSession.value = false
        showToast("Đã khóa Kho Phim VOD")
    }

    fun updateVodPin(currentPin: String, newPin: String): Boolean {
        if (currentPin != settings.value.vodPin) {
            showToast("Mật khẩu hiện tại không đúng")
            return false
        }
        val clean = newPin.filter(Char::isDigit)
        if (clean.length != 6) {
            showToast("Mật khẩu Kho Phim phải gồm đúng 6 chữ số")
            return false
        }
        viewModelScope.launch {
            preferences.setVodPin(clean)
            showToast("Đã đổi mật khẩu Kho Phim (6 chữ số)")
        }
        return true
    }

    fun setVodLockEnabled(enabled: Boolean, verifyPin: String? = null): Boolean {
        if (!enabled && verifyPin != settings.value.vodPin) {
            showToast("Sai mật khẩu 6 chữ số")
            return false
        }
        viewModelScope.launch {
            preferences.setVodLockEnabled(enabled)
        }
        if (enabled) {
            _vodUnlockedSession.value = false
            showToast("Đã bật khóa mật khẩu 6 số cho Kho Phim")
        } else {
            showToast("Đã tắt khóa mật khẩu Kho Phim")
        }
        return true
    }

    fun setVodConfig(mode: String, customApiUrl: String) {
        val cleanUrl = customApiUrl.trim()
        viewModelScope.launch {
            preferences.setVodConfig("custom", cleanUrl)
            showToast("Đã lưu nguồn VOD tùy chỉnh")
        }
    }

    fun showToast(msg: String) {
        _toastMessage.value = msg
        viewModelScope.launch {
            delay(3200)
            if (_toastMessage.value == msg) {
                _toastMessage.value = null
            }
        }
    }

    fun setSecureDnsMode(mode: SecureDnsMode) {
        AppSecureDns.mode = mode
        viewModelScope.launch {
            preferences.setSecureDnsMode(mode)
        }
        showToast("DNS Bảo mật: ${mode.label}")
    }

    fun setCloudAutoSync(enabled: Boolean) {
        val cur = settings.value.cloudSyncConfig
        viewModelScope.launch {
            preferences.saveCloudSyncConfig(cur.copy(autoSync = enabled))
        }
    }

    fun refreshCloudProviders(serverUrl: String = settings.value.cloudSyncConfig.serverUrl) {
        val cleanUrl = serverUrl.trim().ifBlank { DEFAULT_CLOUD_SYNC_URL }
        viewModelScope.launch(Dispatchers.IO) {
            cloudSyncClient.fetchProviders(cleanUrl).onSuccess { status ->
                _cloudSyncUiState.update { it.copy(googleAvailable = status.google) }
            }
        }
    }

    fun buildGoogleAuthLaunchUrl(serverUrl: String = settings.value.cloudSyncConfig.serverUrl): String {
        val cleanUrl = serverUrl.trim().ifBlank { DEFAULT_CLOUD_SYNC_URL }
        val state = CloudSyncCrypto.generateSaltB64(16)
            .replace('+', '-')
            .replace('/', '_')
            .trimEnd('=')
        pendingGoogleOAuthState = state
        return cloudSyncClient.buildGoogleStartUrl(cleanUrl, state)
    }

    fun handleGoogleAuthCallbackUri(uri: android.net.Uri?) {
        if (uri == null) return
        if (!uri.scheme.equals("quanglntv", ignoreCase = true) || !uri.host.equals("auth", ignoreCase = true)) return
        val oauthError = uri.getQueryParameter("error").orEmpty().trim()
        val returnedState = uri.getQueryParameter("state").orEmpty().trim()
        if (pendingGoogleOAuthState.isNotBlank() && returnedState.isNotBlank() && returnedState != pendingGoogleOAuthState) {
            _cloudSyncUiState.update { it.copy(errorMessage = "Phiên đăng nhập Google không khớp, vui lòng thử lại") }
            return
        }
        if (oauthError.isNotBlank()) {
            pendingGoogleOAuthState = ""
            val msg = when (oauthError) {
                "google_not_configured" -> "Máy chủ chưa gắn Google OAuth Client ID. Hãy cấu hình secret miễn phí hoặc dùng Email / SĐT."
                "access_denied" -> "Bạn đã hủy đăng nhập bằng Google"
                else -> "Đăng nhập Google thất bại ($oauthError)"
            }
            _cloudSyncUiState.update { it.copy(syncing = false, errorMessage = msg) }
            return
        }
        val exchangeCode = uri.getQueryParameter("code").orEmpty().trim()
        if (exchangeCode.isBlank()) return
        pendingGoogleOAuthState = ""
        val serverUrl = settings.value.cloudSyncConfig.serverUrl.ifBlank { DEFAULT_CLOUD_SYNC_URL }
        _cloudSyncUiState.update { it.copy(syncing = true, errorMessage = null, statusMessage = "Đang xác thực tài khoản Google...") }
        viewModelScope.launch(Dispatchers.IO) {
            cloudSyncClient.completeGoogleLogin(serverUrl, exchangeCode).fold(
                onSuccess = { res ->
                    when {
                        res.e2eeMode == "quick" && res.quickE2eeKeyB64.isNotBlank() -> {
                            val cfg = CloudSyncStateConfig(
                                serverUrl = serverUrl,
                                email = res.email,
                                token = res.token,
                                e2eeKeyB64 = res.quickE2eeKeyB64,
                                revision = 0,
                                lastSyncedAtMs = 0L,
                                autoSync = true,
                                authProvider = "google",
                                displayName = res.displayName,
                                e2eeMode = "quick"
                            )
                            preferences.saveCloudSyncConfig(cfg)
                            _cloudSyncUiState.update {
                                it.copy(syncing = false, pendingGoogleAuth = null, statusMessage = "Đăng nhập Google thành công: ${res.email}")
                            }
                            cloudSyncNow(silent = false)
                        }
                        res.e2eeMode == "pin" && res.kdfSaltB64.isNotBlank() -> {
                            _cloudSyncUiState.update {
                                it.copy(
                                    syncing = false,
                                    statusMessage = null,
                                    pendingGoogleAuth = PendingGoogleAuthState(
                                        email = res.email,
                                        displayName = res.displayName,
                                        token = res.token,
                                        serverUrl = serverUrl,
                                        requiresExistingPin = true,
                                        kdfSaltB64 = res.kdfSaltB64
                                    )
                                )
                            }
                        }
                        else -> {
                            _cloudSyncUiState.update {
                                it.copy(
                                    syncing = false,
                                    statusMessage = null,
                                    pendingGoogleAuth = PendingGoogleAuthState(
                                        email = res.email,
                                        displayName = res.displayName,
                                        token = res.token,
                                        serverUrl = serverUrl,
                                        requiresExistingPin = false
                                    )
                                )
                            }
                        }
                    }
                },
                onFailure = { err ->
                    _cloudSyncUiState.update {
                        it.copy(syncing = false, errorMessage = err.message ?: "Không hoàn tất được đăng nhập Google")
                    }
                }
            )
        }
    }

    fun completePendingGoogleWithPin(pin: String) {
        val pending = _cloudSyncUiState.value.pendingGoogleAuth ?: return
        val cleanPin = pin.filter(Char::isDigit)
        if (cleanPin.length != 6) {
            _cloudSyncUiState.update { it.copy(errorMessage = "Mã PIN đồng bộ phải gồm đúng 6 chữ số") }
            return
        }
        _cloudSyncUiState.update { it.copy(syncing = true, errorMessage = null) }
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val salt = if (pending.requiresExistingPin && pending.kdfSaltB64.isNotBlank()) {
                    pending.kdfSaltB64
                } else {
                    CloudSyncCrypto.generateSaltB64(16)
                }
                val derived = CloudSyncCrypto.deriveKeys(cleanPin, salt)
                if (pending.requiresExistingPin) {
                    cloudSyncClient.verifyCloudPin(pending.serverUrl, pending.token, derived.authVerifierB64).getOrThrow()
                } else {
                    cloudSyncClient.setupGoogleE2ee(
                        serverUrl = pending.serverUrl,
                        token = pending.token,
                        mode = "pin",
                        kdfSaltB64 = salt,
                        pinVerifierB64 = derived.authVerifierB64
                    ).getOrThrow()
                }
                val cfg = CloudSyncStateConfig(
                    serverUrl = pending.serverUrl,
                    email = pending.email,
                    token = pending.token,
                    e2eeKeyB64 = CloudSyncCrypto.encodeKey(derived.e2eeKeyBytes),
                    revision = 0,
                    lastSyncedAtMs = 0L,
                    autoSync = true,
                    authProvider = "google",
                    displayName = pending.displayName,
                    e2eeMode = "pin"
                )
                preferences.saveCloudSyncConfig(cfg)
                _cloudSyncUiState.update {
                    it.copy(syncing = false, pendingGoogleAuth = null, statusMessage = "Đã kích hoạt PIN E2EE cho ${pending.email}")
                }
                cloudSyncNow(silent = false)
            }.onFailure { err ->
                _cloudSyncUiState.update {
                    it.copy(syncing = false, errorMessage = err.message ?: "Không thiết lập được PIN E2EE")
                }
            }
        }
    }

    fun completePendingGoogleQuickSync() {
        val pending = _cloudSyncUiState.value.pendingGoogleAuth ?: return
        _cloudSyncUiState.update { it.copy(syncing = true, errorMessage = null) }
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val quickKey = CloudSyncCrypto.generateRandomKeyB64(32)
                cloudSyncClient.setupGoogleE2ee(
                    serverUrl = pending.serverUrl,
                    token = pending.token,
                    mode = "quick",
                    quickE2eeKeyB64 = quickKey
                ).getOrThrow()
                val cfg = CloudSyncStateConfig(
                    serverUrl = pending.serverUrl,
                    email = pending.email,
                    token = pending.token,
                    e2eeKeyB64 = quickKey,
                    revision = 0,
                    lastSyncedAtMs = 0L,
                    autoSync = true,
                    authProvider = "google",
                    displayName = pending.displayName,
                    e2eeMode = "quick"
                )
                preferences.saveCloudSyncConfig(cfg)
                _cloudSyncUiState.update {
                    it.copy(syncing = false, pendingGoogleAuth = null, statusMessage = "Đã bật đồng bộ nhanh 1 chạm với Google")
                }
                cloudSyncNow(silent = false)
            }.onFailure { err ->
                _cloudSyncUiState.update {
                    it.copy(syncing = false, errorMessage = err.message ?: "Không bật được đồng bộ nhanh")
                }
            }
        }
    }

    fun dismissPendingGoogleAuth() {
        _cloudSyncUiState.update { it.copy(pendingGoogleAuth = null, errorMessage = null) }
    }

    fun changeCloudGooglePin(newPin: String) {
        val cfg = settings.value.cloudSyncConfig
        if (!cfg.isLoggedIn) return
        val cleanPin = newPin.filter(Char::isDigit)
        if (cleanPin.length != 6) {
            _cloudSyncUiState.update { it.copy(errorMessage = "Mã PIN đồng bộ mới phải gồm 6 chữ số") }
            return
        }
        _cloudSyncUiState.update { it.copy(syncing = true, errorMessage = null) }
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val salt = CloudSyncCrypto.generateSaltB64(16)
                val derived = CloudSyncCrypto.deriveKeys(cleanPin, salt)
                cloudSyncClient.setupGoogleE2ee(
                    serverUrl = cfg.serverUrl,
                    token = cfg.token,
                    mode = "pin",
                    kdfSaltB64 = salt,
                    pinVerifierB64 = derived.authVerifierB64
                ).getOrThrow()
                val updatedCfg = cfg.copy(
                    e2eeKeyB64 = CloudSyncCrypto.encodeKey(derived.e2eeKeyBytes),
                    e2eeMode = "pin"
                )
                preferences.saveCloudSyncConfig(updatedCfg)
                val remote = cloudSyncClient.pullBlob(cfg.serverUrl, cfg.token).getOrThrow()
                val payload = mergeCloudPayloads(settings.value, null)
                val enc = CloudSyncCrypto.encryptAesGcm(cloudJson.encodeToString(payload), derived.e2eeKeyBytes)
                val newRev = cloudSyncClient.pushBlob(cfg.serverUrl, cfg.token, remote.revision, enc).getOrThrow()
                preferences.saveCloudSyncConfig(updatedCfg.copy(revision = newRev, lastSyncedAtMs = System.currentTimeMillis()))
                _cloudSyncUiState.update { it.copy(syncing = false, statusMessage = "Đã đổi mã PIN đồng bộ E2EE (v$newRev)") }
                showToast("Đã cập nhật mã PIN đồng bộ 6 số")
            }.onFailure { err ->
                _cloudSyncUiState.update { it.copy(syncing = false, errorMessage = err.message ?: "Không đổi được mã PIN E2EE") }
            }
        }
    }

    fun cloudRegister(email: String, password: String, serverUrl: String = DEFAULT_CLOUD_SYNC_URL) {
        val cleanUrl = serverUrl.trim().ifBlank { DEFAULT_CLOUD_SYNC_URL }
        _cloudSyncUiState.update { it.copy(syncing = true, errorMessage = null, statusMessage = null) }
        viewModelScope.launch(Dispatchers.IO) {
            cloudSyncClient.register(cleanUrl, email, password).fold(
                onSuccess = { session ->
                    val cfg = CloudSyncStateConfig(
                        serverUrl = cleanUrl,
                        email = session.email,
                        token = session.token,
                        e2eeKeyB64 = session.e2eeKeyB64,
                        revision = 0,
                        lastSyncedAtMs = 0L,
                        autoSync = true,
                        authProvider = session.authProvider,
                        displayName = session.displayName,
                        e2eeMode = session.e2eeMode
                    )
                    preferences.saveCloudSyncConfig(cfg)
                    _cloudSyncUiState.update { it.copy(syncing = false, statusMessage = "Đã tạo tài khoản E2EE: ${session.email}") }
                    cloudSyncNow(silent = false)
                },
                onFailure = { err ->
                    _cloudSyncUiState.update { it.copy(syncing = false, errorMessage = err.message ?: "Đăng ký thất bại") }
                }
            )
        }
    }

    fun cloudLogin(email: String, password: String, serverUrl: String = DEFAULT_CLOUD_SYNC_URL) {
        val cleanUrl = serverUrl.trim().ifBlank { DEFAULT_CLOUD_SYNC_URL }
        _cloudSyncUiState.update { it.copy(syncing = true, errorMessage = null, statusMessage = null) }
        viewModelScope.launch(Dispatchers.IO) {
            cloudSyncClient.login(cleanUrl, email, password).fold(
                onSuccess = { session ->
                    val cfg = CloudSyncStateConfig(
                        serverUrl = cleanUrl,
                        email = session.email,
                        token = session.token,
                        e2eeKeyB64 = session.e2eeKeyB64,
                        revision = 0,
                        lastSyncedAtMs = 0L,
                        autoSync = true,
                        authProvider = session.authProvider,
                        displayName = session.displayName,
                        e2eeMode = session.e2eeMode
                    )
                    preferences.saveCloudSyncConfig(cfg)
                    _cloudSyncUiState.update { it.copy(syncing = false, statusMessage = "Đăng nhập thành công: ${session.email}") }
                    cloudSyncNow(silent = false)
                },
                onFailure = { err ->
                    _cloudSyncUiState.update { it.copy(syncing = false, errorMessage = err.message ?: "Đăng nhập thất bại") }
                }
            )
        }
    }

    fun cloudLogout() {
        val cur = settings.value.cloudSyncConfig
        tvCloudPairingJob?.cancel()
        viewModelScope.launch(Dispatchers.IO) {
            if (cur.token.isNotBlank()) {
                cloudSyncClient.logout(cur.serverUrl, cur.token)
            }
            preferences.saveCloudSyncConfig(CloudSyncStateConfig(serverUrl = cur.serverUrl))
            _cloudSyncUiState.value = CloudSyncUiState(statusMessage = "Đã đăng xuất đám mây")
        }
    }

    fun cloudSyncNow(silent: Boolean = false) {
        val cfg = settings.value.cloudSyncConfig
        if (!cfg.isLoggedIn) {
            if (!silent) showToast("Hãy đăng nhập tài khoản đám mây trước")
            return
        }
        _cloudSyncUiState.update { it.copy(syncing = true, errorMessage = null) }
        viewModelScope.launch(Dispatchers.IO) {
            cloudSyncMutex.withLock {
                runCatching {
                    val startCfg = preferences.settingsFlow.first().cloudSyncConfig
                    if (!startCfg.isLoggedIn) {
                        _cloudSyncUiState.update { it.copy(syncing = false) }
                        return@withLock
                    }
                    val keyBytes = CloudSyncCrypto.decodeKey(startCfg.e2eeKeyB64)
                    val remote = cloudSyncClient.pullBlob(startCfg.serverUrl, startCfg.token).getOrThrow()
                    val baseRev = remote.revision
                    val remotePayload = if (remote.exists && remote.ciphertextB64.isNotBlank() && remote.ivB64.isNotBlank()) {
                        val plain = CloudSyncCrypto.decryptAesGcm(
                            com.quangln.tv.core.network.EncryptedBlob(remote.ciphertextB64, remote.ivB64),
                            keyBytes
                        )
                        cloudJson.decodeFromString<CompanionSyncPayload>(plain)
                    } else {
                        null
                    }
                    val latestLocal = preferences.settingsFlow.first()
                    val latestCfg = latestLocal.cloudSyncConfig
                    if (!latestCfg.isLoggedIn) {
                        _cloudSyncUiState.update { it.copy(syncing = false) }
                        return@withLock
                    }
                    val mergedPayload = mergeCloudPayloads(latestLocal, remotePayload)
                    applyCloudPayloadLocally(mergedPayload)
                    val plainOut = cloudJson.encodeToString(mergedPayload)
                    val encBlob = CloudSyncCrypto.encryptAesGcm(plainOut, keyBytes)
                    val newRev = cloudSyncClient.pushBlob(latestCfg.serverUrl, latestCfg.token, baseRev, encBlob).getOrThrow()
                    val now = System.currentTimeMillis()
                    preferences.saveCloudSyncConfig(latestCfg.copy(revision = newRev, lastSyncedAtMs = now))
                    _cloudSyncUiState.update {
                        it.copy(
                            syncing = false,
                            errorMessage = null,
                            statusMessage = "Đồng bộ E2EE hoàn tất (v$newRev)"
                        )
                    }
                    if (!silent) showToast("Đã đồng bộ đám mây E2EE (v$newRev)")
                }.onFailure { err ->
                    _cloudSyncUiState.update {
                        it.copy(syncing = false, errorMessage = if (silent) null else (err.message ?: "Lỗi đồng bộ đám mây"))
                    }
                }
            }
        }
    }

    fun startTvCloudQrPairing() {
        tvCloudPairingJob?.cancel()
        val serverUrl = settings.value.cloudSyncConfig.serverUrl.ifBlank { DEFAULT_CLOUD_SYNC_URL }
        _cloudSyncUiState.update {
            it.copy(tvPairingActive = true, tvPairingCode = "", tvPairingQrContent = "", errorMessage = null, statusMessage = null)
        }
        tvCloudPairingJob = viewModelScope.launch(Dispatchers.IO) {
            val ecPair = CloudSyncCrypto.generateEcKeyPair()
            val pubB64 = CloudSyncCrypto.exportPublicKeyB64(ecPair)
            val startRes = cloudSyncClient.startDevicePairing(serverUrl, pubB64)
            startRes.fold(
                onSuccess = { started ->
                    val qrUri = CloudSyncCrypto.buildTvPairingQrUri(serverUrl, started.userCode)
                    _cloudSyncUiState.update {
                        it.copy(
                            tvPairingActive = true,
                            tvPairingCode = started.userCode,
                            tvPairingQrContent = qrUri,
                            tvPairingExpiresAtMs = started.expiresAtMs
                        )
                    }
                    while (isActive && System.currentTimeMillis() < started.expiresAtMs) {
                        delay(2_500L)
                        val poll = cloudSyncClient.pollDevicePairing(serverUrl, started.userCode, started.pollSecret).getOrNull()
                            ?: continue
                        if (poll.status == "approved" && poll.wrappedBundle != null && poll.token.isNotBlank()) {
                            val e2eeKeyBytes = CloudSyncCrypto.unwrapE2eeKeyOnTv(ecPair.private, poll.wrappedBundle)
                            preferences.saveCloudSyncConfig(
                                CloudSyncStateConfig(
                                    serverUrl = serverUrl,
                                    email = poll.email,
                                    token = poll.token,
                                    e2eeKeyB64 = CloudSyncCrypto.encodeKey(e2eeKeyBytes),
                                    revision = 0,
                                    lastSyncedAtMs = 0L,
                                    autoSync = true,
                                    authProvider = poll.authProvider,
                                    displayName = poll.displayName,
                                    e2eeMode = poll.e2eeMode
                                )
                            )
                            _cloudSyncUiState.update {
                                it.copy(
                                    tvPairingActive = false,
                                    tvPairingCode = "",
                                    tvPairingQrContent = "",
                                    statusMessage = "Đăng nhập TV thành công: ${poll.email}"
                                )
                            }
                            showToast("Đã đăng nhập đám mây: ${poll.email}")
                            cloudSyncNow(silent = true)
                            return@launch
                        }
                    }
                    _cloudSyncUiState.update {
                        it.copy(tvPairingActive = false, errorMessage = "Mã QR đã hết hạn, bấm mở lại để tạo mã mới")
                    }
                },
                onFailure = { err ->
                    _cloudSyncUiState.update {
                        it.copy(tvPairingActive = false, errorMessage = err.message ?: "Không tạo được mã QR TV")
                    }
                }
            )
        }
    }

    fun cancelTvCloudQrPairing() {
        tvCloudPairingJob?.cancel()
        _cloudSyncUiState.update { it.copy(tvPairingActive = false, tvPairingCode = "", tvPairingQrContent = "") }
    }

    fun approveTvPairingInput(rawInput: String) {
        val cfg = settings.value.cloudSyncConfig
        if (!cfg.isLoggedIn) {
            showToast("Hãy đăng nhập tài khoản đám mây trên điện thoại trước")
            return
        }
        val parsed = CloudSyncCrypto.parseTvPairingInput(rawInput)
        if (parsed == null) {
            showToast("Mã QR hoặc mã TV 6 ký tự không hợp lệ")
            return
        }
        val targetServer = parsed.serverUrl ?: cfg.serverUrl.ifBlank { DEFAULT_CLOUD_SYNC_URL }
        _cloudSyncUiState.update { it.copy(syncing = true, errorMessage = null, statusMessage = null) }
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val info = cloudSyncClient.fetchDeviceInfo(targetServer, parsed.userCode).getOrThrow()
                val keyBytes = CloudSyncCrypto.decodeKey(cfg.e2eeKeyB64)
                val bundle = CloudSyncCrypto.wrapE2eeKeyForTv(keyBytes, info.tvPublicKeyB64)
                cloudSyncClient.approveDevicePairing(targetServer, cfg.token, info.userCode, bundle).getOrThrow()
                _cloudSyncUiState.update {
                    it.copy(syncing = false, statusMessage = "Đã xác nhận đăng nhập TV (${info.userCode})")
                }
                showToast("TV đã đăng nhập thành công!")
            }.onFailure { err ->
                _cloudSyncUiState.update {
                    it.copy(syncing = false, errorMessage = err.message ?: "Không xác nhận được mã TV")
                }
            }
        }
    }

    private fun mergeCloudPayloads(
        local: UserSettings,
        remote: CompanionSyncPayload?
    ): CompanionSyncPayload {
        if (remote == null) {
            return CompanionSyncPayload(
                favoriteIds = local.favoriteIds.toList(),
                parentalPin = local.parentalPin,
                customChannels = local.customChannels,
                customChannelSources = local.customChannelSources,
                seniorMode = local.seniorMode,
                themeModeId = local.themeMode.id,
                festiveThemeId = local.festiveTheme.id,
                profiles = local.profiles,
                vodSources = local.vodSources,
                activeVodSourceId = local.activeVodSourceId,
                savedVodRepos = local.savedVodRepos,
                vodDubbingConfig = local.vodDubbingConfig,
                vodShowAdultContent = local.vodShowAdultContent,
                liveTvVietsubConfig = local.liveTvVietsubConfig,
                secureDnsModeId = local.secureDnsMode.id,
                deletedProfileIds = local.deletedProfileIds.toList(),
                deletedCustomChannelIds = local.deletedCustomChannelIds.toList(),
                deletedCustomChannelSourceIds = local.deletedCustomChannelSourceIds.toList()
            )
        }
        val mergedFavs = (local.favoriteIds + remote.favoriteIds).toList()
        val (mergedChannelSources, mergedDeletedSourceIds) = CloudSyncMergeUtils.mergeCustomChannelSources(
            localSources = local.customChannelSources,
            localDeletedSourceIds = local.deletedCustomChannelSourceIds,
            remoteSources = remote.customChannelSources,
            remoteDeletedSourceIds = remote.deletedCustomChannelSourceIds.toSet()
        )
        val (mergedCustom, mergedDeletedChannelIds) = CloudSyncMergeUtils.mergeCustomChannels(
            localChannels = local.customChannels,
            localDeletedChannelIds = local.deletedCustomChannelIds,
            remoteChannels = remote.customChannels,
            remoteDeletedChannelIds = remote.deletedCustomChannelIds.toSet(),
            deletedSourceIds = mergedDeletedSourceIds
        )
        val (mergedProfiles, mergedDeleted) = CloudSyncMergeUtils.mergeProfiles(
            localProfiles = local.profiles,
            localDeletedIds = local.deletedProfileIds,
            remoteProfiles = remote.profiles,
            remoteDeletedIds = remote.deletedProfileIds.toSet()
        )
        val mergedSources = (local.vodSources + remote.vodSources)
            .distinctBy { it.baseUrl.trim().trimEnd('/').lowercase(Locale.US) }
        val mergedRepos = (local.savedVodRepos + remote.savedVodRepos)
            .distinctBy { it.repoUrl.trim().trimEnd('/').lowercase(Locale.US) }
        return CompanionSyncPayload(
            favoriteIds = mergedFavs,
            parentalPin = local.parentalPin.ifBlank { remote.parentalPin },
            customChannels = mergedCustom,
            customChannelSources = mergedChannelSources,
            seniorMode = local.seniorMode,
            themeModeId = local.themeMode.id,
            festiveThemeId = local.festiveTheme.id,
            profiles = mergedProfiles.ifEmpty { local.profiles },
            vodSources = mergedSources,
            activeVodSourceId = local.activeVodSourceId.ifBlank { remote.activeVodSourceId.orEmpty() },
            savedVodRepos = mergedRepos,
            vodDubbingConfig = local.vodDubbingConfig,
            vodShowAdultContent = local.vodShowAdultContent,
            liveTvVietsubConfig = local.liveTvVietsubConfig,
            secureDnsModeId = local.secureDnsMode.id,
            deletedProfileIds = mergedDeleted.toList(),
            deletedCustomChannelIds = mergedDeletedChannelIds.toList(),
            deletedCustomChannelSourceIds = mergedDeletedSourceIds.toList()
        )
    }

    private suspend fun applyCloudPayloadLocally(payload: CompanionSyncPayload) {
        if (payload.favoriteIds.isNotEmpty()) preferences.setFavorites(payload.favoriteIds.toSet())
        preferences.applyMergedCustomChannelsAndSources(
            channels = payload.customChannels,
            sources = payload.customChannelSources,
            deletedChannelIds = payload.deletedCustomChannelIds.toSet(),
            deletedSourceIds = payload.deletedCustomChannelSourceIds.toSet()
        )
        if (payload.profiles.isNotEmpty()) {
            preferences.saveProfiles(payload.profiles)
            val activeId = settings.value.activeProfileId
            if (payload.profiles.none { it.id == activeId }) {
                preferences.setActiveProfileId(payload.profiles.first().id)
            }
            val lockedId = settings.value.lockedProfileId
            if (lockedId.isNotBlank() && payload.profiles.none { it.id == lockedId }) {
                preferences.setLockedProfileId("")
            }
        }
        preferences.saveDeletedProfileIds(payload.deletedProfileIds.toSet())
        if (payload.vodSources.isNotEmpty()) {
            preferences.saveVodSources(payload.vodSources, payload.activeVodSourceId.orEmpty())
        }
        if (payload.savedVodRepos.isNotEmpty()) preferences.saveVodRepos(payload.savedVodRepos)
        payload.secureDnsModeId?.let {
            val m = SecureDnsMode.fromId(it)
            AppSecureDns.mode = m
            preferences.setSecureDnsMode(m)
        }
        payload.festiveThemeId?.let { preferences.setFestiveTheme(FestiveTheme.fromId(it)) }
    }

    override fun onCleared() {
        super.onCleared()
        cloudAutoSyncJob?.cancel()
        tvCloudPairingJob?.cancel()
        stopTvCompanionServer()
        if (!BuildConfig.IS_TV_FLAVOR) {
            PlaybackKeepAliveService.stop(getApplication())
        }
        networkDetector.release()
        upscaleProfiler.release()
        vodSubtitleController.release()
        liveTvVietsubController.release()
        vietsubRuntime.release()
        coordinator.release()
    }
}

data class StreamProbeResult(
    val streamIndex: Int,
    val label: String,
    val ok: Boolean,
    val latencyMs: Int,
    val statusText: String
)
