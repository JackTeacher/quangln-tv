package com.quangln.tv.ui.mobile

import android.app.Activity
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.TimerOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.quangln.tv.BuildConfig
import com.quangln.tv.core.data.KidsLockReason
import com.quangln.tv.core.vod.VodViewModel
import com.quangln.tv.ui.shared.ChannelLogoBadge
import com.quangln.tv.ui.shared.LivePulseDot
import com.quangln.tv.ui.shared.QuanglnViewModel
import com.quangln.tv.ui.shared.VideoSlotSurface
import com.quangln.tv.ui.theme.LocalQuanglnColors

private data class MobileTab(val label: String, val icon: ImageVector)

private val mobileTabs = listOf(
    MobileTab("Trang chủ", Icons.Rounded.Home),
    MobileTab("TV", Icons.Rounded.LiveTv),
    MobileTab("Phim", Icons.Rounded.Movie),
    MobileTab("Yêu thích", Icons.Rounded.Favorite),
    MobileTab("Tiện ích", Icons.Rounded.Bolt),
    MobileTab("Cài đặt", Icons.Rounded.Person)
)

@Composable
fun MobileRootScreen(
    viewModel: QuanglnViewModel,
    isInPipMode: Boolean,
    onEnterPip: () -> Unit,
    onToggleImmersive: (Boolean) -> Unit,
    onPipEligibilityChanged: (Boolean) -> Unit = {},
    getVodViewModel: () -> VodViewModel = { VodViewModel() }
) {
    val colors = LocalQuanglnColors.current
    val context = LocalContext.current
    val activity = context as? Activity
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var isFullscreenVideo by rememberSaveable { mutableStateOf(false) }
    var openSearchOnLive by remember { mutableStateOf(false) }
    var showFootballHub by rememberSaveable { mutableStateOf(false) }
    var isVodFullOverlayOpen by remember { mutableStateOf(false) }
    var isVodFullscreen by remember { mutableStateOf(false) }
    var isVodPlayingEmbed by remember { mutableStateOf(false) }

    val uiState by viewModel.coordinator.uiState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val hasSelectedProfileThisSession by viewModel.hasSelectedProfileThisSession.collectAsStateWithLifecycle()
    val pendingLockedChannel by viewModel.pendingLockedChannel.collectAsStateWithLifecycle()
    val toastMsg by viewModel.toastMessage.collectAsStateWithLifecycle()
    val kidsLockReason by viewModel.kidsLockReason.collectAsStateWithLifecycle()
    val activeProfile by viewModel.activeProfile.collectAsStateWithLifecycle()
    val updateCheckResult by viewModel.updateCheckResult.collectAsStateWithLifecycle()
    val otaDownload by viewModel.otaDownloadState.collectAsStateWithLifecycle()
    val updatePromptDismissed by viewModel.updatePromptDismissed.collectAsStateWithLifecycle()
    var showKidsPinUnlockDialog by remember { mutableStateOf(false) }

    val activeSlot = uiState.slotStates.firstOrNull()
    val isWatchingLiveVideo = (selectedTab == 1 || (selectedTab == 2 && isVodPlayingEmbed)) &&
        activeSlot?.channel != null && !activeSlot.isPaused
    val effectiveFullscreen = isInPipMode ||
        isFullscreenVideo ||
        isVodFullscreen ||
        (isLandscape && (selectedTab == 1 || (selectedTab == 2 && isVodPlayingEmbed)))

    LaunchedEffect(isWatchingLiveVideo) {
        onPipEligibilityChanged(isWatchingLiveVideo)
    }

    LaunchedEffect(effectiveFullscreen) {
        onToggleImmersive(effectiveFullscreen)
    }

    DisposableEffect(Unit) {
        onDispose {
            onPipEligibilityChanged(false)
            onToggleImmersive(false)
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    if (isInPipMode) {
        val controller = viewModel.coordinator.controllers.first()
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            if (activeSlot != null) {
                VideoSlotSurface(
                    controller = controller,
                    slotState = activeSlot,
                    isActiveAudio = true,
                    showNerds = false,
                    edgeToEdge = true,
                    showOverlayChrome = false,
                    isPipMode = true,
                    modifier = Modifier.fillMaxSize(),
                    onSurfaceReady = { viewModel.registerSurfaceView(0, it) }
                )
            }
        }
        return
    }

    if (settings.askProfileOnLaunch && !hasSelectedProfileThisSession) {
        MobileProfilePickerScreen(viewModel = viewModel)
        return
    }

    LaunchedEffect(selectedTab) {
        if (selectedTab == 1) {
            viewModel.ensureChannelPlayingIfNeeded(preferLiveTv = true)
        } else {
            isFullscreenVideo = false
            if (!isVodFullscreen) {
                activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
        if (selectedTab == 2) {
            viewModel.coordinator.controllers.forEach { it.setPaused(true) }
        } else {
            isVodFullOverlayOpen = false
            isVodPlayingEmbed = false
            isVodFullscreen = false
            if (!isFullscreenVideo) {
                activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
    }

    BackHandler(enabled = showFootballHub || (selectedTab == 1 && effectiveFullscreen) || selectedTab != 0) {
        when {
            showFootballHub -> showFootballHub = false
            selectedTab == 1 && effectiveFullscreen -> {
                isFullscreenVideo = false
                activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            }
            else -> {
                activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                selectedTab = 0
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background950)
    ) {
        if (showFootballHub) {
            MobileFootballScreen(
                viewModel = viewModel,
                onWatchChannel = { ch ->
                    showFootballHub = false
                    viewModel.selectChannel(ch, 0)
                    selectedTab = 1
                },
                onBack = { showFootballHub = false }
            )
        } else {
            when (selectedTab) {
                0 -> MobileHomeScreen(
                    viewModel = viewModel,
                    onWatchChannel = { ch ->
                        viewModel.selectChannel(ch, 0)
                        selectedTab = 1
                    },
                    onOpenCategory = { grp ->
                        viewModel.selectGroup(grp)
                        selectedTab = 1
                    },
                    onOpenLiveSearch = {
                        openSearchOnLive = true
                        selectedTab = 1
                    },
                    onOpenFavorites = { selectedTab = 3 },
                    onOpenUtilities = { selectedTab = 4 },
                    onOpenFootball = { showFootballHub = true },
                    onOpenVod = { selectedTab = 2 }
                )
                1 -> MobileLiveScreen(
                    viewModel = viewModel,
                    isFullscreen = effectiveFullscreen,
                    isInPipMode = isInPipMode,
                    initialShowSearch = openSearchOnLive,
                    onConsumeInitialSearch = { openSearchOnLive = false },
                    onBackToHome = { selectedTab = 0 },
                    onEnterPip = onEnterPip,
                    onToggleFullscreen = { next ->
                        isFullscreenVideo = next
                        activity?.requestedOrientation = if (next) {
                            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                        } else {
                            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                        }
                    },
                    onRotateOrientation = {
                        isFullscreenVideo = true
                        activity?.requestedOrientation = if (isLandscape) {
                            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                        } else {
                            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                        }
                    },
                    onOpenUtilitiesTab = { selectedTab = 4 }
                )
                2 -> {
                    val lazyVodVm = remember { getVodViewModel() }
                    MobileVodScreen(
                        viewModel = viewModel,
                        vodViewModel = lazyVodVm,
                        isLandscape = isLandscape,
                        isEmbedFullscreen = isVodFullscreen,
                        onSetVodFullscreen = { fullscreen, preferPortrait ->
                            isVodFullscreen = fullscreen
                            activity?.requestedOrientation = when {
                                fullscreen && preferPortrait -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                                fullscreen -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                                else -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                            }
                        },
                        onRotateVodOrientation = {
                            isVodFullscreen = true
                            activity?.requestedOrientation = if (isLandscape) {
                                ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                            } else {
                                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                            }
                        },
                        onEmbedPlayingChanged = { playing ->
                            isVodPlayingEmbed = playing
                            if (!playing) {
                                isVodFullscreen = false
                                activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                            }
                        },
                        onBack = { selectedTab = 0 },
                        onOverlayVisibilityChanged = { isVodFullOverlayOpen = it }
                    )
                }
                3 -> MobileFavoritesScreen(
                    viewModel = viewModel,
                    onWatchChannel = { ch ->
                        viewModel.selectChannel(ch, 0)
                        selectedTab = 1
                    }
                )
                4 -> MobileUtilitiesScreen(
                    viewModel = viewModel,
                    onOpenPlayer = { selectedTab = 1 }
                )
                else -> MobileSettingsScreen(
                    viewModel = viewModel,
                    onChannelAdded = { selectedTab = 1 }
                )
            }
        }

        // FLOATING MINI-PLAYER + FLOATING CAPSULE BOTTOM NAVIGATION BAR
        if (!effectiveFullscreen && !showFootballHub && !isVodFullOverlayOpen) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val miniChannel = activeSlot?.channel
                if (selectedTab in listOf(3, 4, 5) && miniChannel != null && !miniChannel.id.startsWith("vod_")) {
                    Surface(
                        color = colors.surface900.copy(alpha = 0.96f),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.45f)),
                        shadowElevation = 8.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedTab = 1 }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ChannelLogoBadge(
                                channel = miniChannel,
                                width = 44.dp,
                                height = 30.dp,
                                cornerRadius = 8.dp
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    LivePulseDot(isLive = activeSlot.isReady)
                                    Text(
                                        text = miniChannel.name,
                                        color = colors.textPrimary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = if (uiState.isAudioOnly) "Nghe nền (Audio-Only)" else miniChannel.group,
                                    color = colors.textSecondary,
                                    fontSize = 10.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = { viewModel.coordinator.controllers.firstOrNull()?.togglePlayPause() },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = if (activeSlot.isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                    contentDescription = "Phát/Tạm dừng",
                                    tint = colors.accent
                                )
                            }
                            IconButton(
                                onClick = { viewModel.zapRelative(1) },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SkipNext,
                                    contentDescription = "Kênh tiếp",
                                    tint = colors.textPrimary
                                )
                            }
                            IconButton(
                                onClick = { selectedTab = 1 },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.OpenInFull,
                                    contentDescription = "Mở trình phát",
                                    tint = colors.accent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                // Floating Rounded Capsule Navigation Bar
                Surface(
                    color = colors.navBarBg,
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, colors.borderSubtle),
                    shadowElevation = 10.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        mobileTabs.forEachIndexed { index, tab ->
                            val selected = selectedTab == index
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(if (selected) colors.navActivePill else Color.Transparent)
                                    .clickable { selectedTab = index }
                                    .padding(
                                        horizontal = if (selected) 11.dp else 8.dp,
                                        vertical = 8.dp
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = tab.icon,
                                        contentDescription = tab.label,
                                        tint = if (selected) colors.navActiveContent else colors.textSecondary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    if (selected) {
                                        Text(
                                            text = tab.label,
                                            color = colors.navActiveContent,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (!toastMsg.isNullOrBlank() && !isInPipMode) {
            Snackbar(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 16.dp, vertical = 84.dp),
                containerColor = colors.surface900,
                contentColor = colors.accent
            ) {
                Text(
                    text = toastMsg.orEmpty(),
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (kidsLockReason != KidsLockReason.NONE) {
            val isBedtime = kidsLockReason == KidsLockReason.BEDTIME
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xF2060913))
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier.widthIn(max = 380.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = if (isBedtime) Icons.Rounded.Bedtime else Icons.Rounded.TimerOff,
                        contentDescription = null,
                        tint = Color(0xFFA5B4FC),
                        modifier = Modifier.size(54.dp)
                    )
                    Text(
                        text = if (isBedtime) {
                            "Đã tới giờ đi ngủ (${activeProfile.bedtimeStartHHmm} – 06:00)!"
                        } else {
                            "Đã hết thời lượng xem hôm nay!"
                        },
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 20.sp,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = if (isBedtime) {
                            "Hồ sơ ${activeProfile.name} tự động tạm khóa vào ban đêm để bé nghỉ ngơi."
                        } else {
                            "Hồ sơ ${activeProfile.name} đã xem đủ ${activeProfile.watchedMinutesToday}/${activeProfile.dailyQuotaMinutes + activeProfile.bedtimeBonusMinutes} phút hôm nay."
                        },
                        color = Color(0xFFC7D2FE),
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                    Button(
                        onClick = { showKidsPinUnlockDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = colors.warning, contentColor = Color.Black),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Phụ huynh mở thêm +15p (PIN)", fontWeight = FontWeight.ExtraBold)
                    }
                    OutlinedButton(
                        onClick = { viewModel.reopenProfilePicker() },
                        border = BorderStroke(1.dp, Color(0xFF818CF8)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Đổi hồ sơ khác", color = Color(0xFFC7D2FE), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    if (showKidsPinUnlockDialog) {
        var pinInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showKidsPinUnlockDialog = false },
            containerColor = colors.surface900,
            title = {
                Text("Mở thêm +15 phút cho ${activeProfile.name}", color = colors.textPrimary, fontWeight = FontWeight.Bold)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Nhập mã PIN phụ huynh hoặc mã PIN gia đình", color = colors.textSecondary, fontSize = 13.sp)
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) pinInput = it },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        label = { Text("Mã PIN 4 số") },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = colors.accent,
                            unfocusedBorderColor = colors.borderSubtle,
                            focusedTextColor = colors.textPrimary,
                            unfocusedTextColor = colors.textPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (viewModel.unlockKidsExtraTime(pinInput, 15)) {
                            showKidsPinUnlockDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)
                ) {
                    Text("Mở thêm 15p", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showKidsPinUnlockDialog = false }) {
                    Text("Hủy", color = colors.textSecondary)
                }
            }
        )
    }

    val startupUpdate = updateCheckResult?.takeIf {
        it.hasUpdate && it.downloadUrl.isNotBlank() && !updatePromptDismissed && !isInPipMode
    }
    if (startupUpdate != null) {
        AlertDialog(
            onDismissRequest = { viewModel.dismissUpdatePrompt() },
            containerColor = colors.surface900,
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SystemUpdate,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = "Có bản mới v${startupUpdate.latestVersionName}",
                        color = colors.textPrimary,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Phiên bản hiện tại: v${BuildConfig.VERSION_NAME}",
                        color = colors.accent,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (startupUpdate.releaseNotes.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 220.dp)
                                .verticalScroll(rememberScrollState())
                        ) {
                            Text(
                                text = startupUpdate.releaseNotes,
                                color = colors.textSecondary,
                                fontSize = 12.5.sp,
                                lineHeight = 18.sp
                            )
                        }
                    }
                    if (otaDownload.isDownloading) {
                        LinearProgressIndicator(
                            progress = { (otaDownload.progressPercent / 100f).coerceIn(0f, 1f) },
                            color = colors.accent,
                            trackColor = colors.surface800,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            text = "Đang tải APK: ${otaDownload.progressPercent}%",
                            color = colors.textPrimary,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    otaDownload.error?.let { err ->
                        Text(
                            text = "Lỗi tải OTA: $err",
                            color = colors.danger,
                            fontSize = 11.5.sp
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (otaDownload.downloadedFilePath != null) {
                            viewModel.installDownloadedOtaApk()
                        } else {
                            viewModel.downloadAndInstallOtaUpdate()
                        }
                    },
                    enabled = !otaDownload.isDownloading,
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)
                ) {
                    Text(
                        text = when {
                            otaDownload.downloadedFilePath != null -> "Cài đặt ngay"
                            otaDownload.isDownloading -> "Đang tải ${otaDownload.progressPercent}%..."
                            else -> "Cập nhật ngay"
                        },
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissUpdatePrompt() }) {
                    Text("Để sau", color = colors.textSecondary)
                }
            }
        )
    }

    pendingLockedChannel?.let { lockedChannel ->
        var pinInput by remember(lockedChannel.id) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { viewModel.dismissPinModal() },
            containerColor = colors.surface900,
            title = {
                Text(
                    text = "Mở khóa kênh ${lockedChannel.name}",
                    color = colors.textPrimary,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Nhập mã PIN 4 số (mặc định: 1234)", color = colors.textSecondary, fontSize = 13.sp)
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) pinInput = it },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        label = { Text("Mã PIN") },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = colors.accent,
                            unfocusedBorderColor = colors.borderSubtle,
                            focusedTextColor = colors.textPrimary,
                            unfocusedTextColor = colors.textPrimary,
                            focusedLabelColor = colors.accent,
                            unfocusedLabelColor = colors.textSecondary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.submitPin(pinInput) },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)
                ) {
                    Text("Mở khóa", fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissPinModal() }) {
                    Text("Hủy", color = colors.textSecondary, maxLines = 1, softWrap = false)
                }
            }
        )
    }
}
