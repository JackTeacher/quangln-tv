package com.quangln.tv.ui.tv

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface as M3Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.quangln.tv.BuildConfig
import com.quangln.tv.core.data.AccentTheme
import com.quangln.tv.core.data.FestiveTheme
import com.quangln.tv.core.data.LogLevel
import com.quangln.tv.core.data.ThemeMode
import com.quangln.tv.core.data.UpscaleMode
import com.quangln.tv.core.network.NetworkTransport
import com.quangln.tv.core.network.QrCodeHelper
import com.quangln.tv.ui.shared.QuanglnViewModel
import com.quangln.tv.ui.theme.LocalQuanglnColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun TvSettingsOverlay(
    viewModel: QuanglnViewModel,
    focusRestoreTick: Int = 0,
    onSwitchProfile: () -> Unit,
    onClose: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val networkProfile by viewModel.networkProfile.collectAsStateWithLifecycle()
    val deviceUpscaleProfile by viewModel.deviceUpscaleProfile.collectAsStateWithLifecycle()
    val activeProfile by viewModel.activeProfile.collectAsStateWithLifecycle()
    val logs by viewModel.diagnosticLogs.collectAsStateWithLifecycle()
    val speedtestStatus by viewModel.speedtestStatus.collectAsStateWithLifecycle()
    val liveWeather by viewModel.liveWeather.collectAsStateWithLifecycle()
    val isRefreshingWeather by viewModel.isRefreshingWeather.collectAsStateWithLifecycle()
    val updateCheckResult by viewModel.updateCheckResult.collectAsStateWithLifecycle()
    val isCheckingUpdate by viewModel.isCheckingUpdate.collectAsStateWithLifecycle()
    val otaDownload by viewModel.otaDownloadState.collectAsStateWithLifecycle()
    val tvCompanionUrl by viewModel.tvCompanionUrl.collectAsStateWithLifecycle()

    var showQrModal by remember { mutableStateOf(false) }
    var showCloudQrModal by remember { mutableStateOf(false) }
    var vodPinFlow by remember { mutableStateOf<String?>(null) }
    val firstFocus = remember { FocusRequester() }
    val modalCloseFocus = remember { FocusRequester() }
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val scrollTopOnFocus = Modifier.onFocusChanged {
        if (it.isFocused) {
            coroutineScope.launch { listState.animateScrollToItem(0) }
        }
    }

    BackHandler(enabled = showQrModal || showCloudQrModal || vodPinFlow != null) {
        when {
            vodPinFlow != null -> vodPinFlow = null
            showCloudQrModal -> {
                viewModel.cancelTvCloudQrPairing()
                showCloudQrModal = false
            }
            showQrModal -> showQrModal = false
        }
    }

    LaunchedEffect(focusRestoreTick) {
        delay(80)
        runCatching { firstFocus.requestFocus() }
    }

    LaunchedEffect(showQrModal, vodPinFlow) {
        if (showQrModal) {
            viewModel.startTvCompanionServer()
            delay(80)
            runCatching { modalCloseFocus.requestFocus() }
        } else if (vodPinFlow == null) {
            delay(80)
            runCatching { firstFocus.requestFocus() }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background950.copy(alpha = 0.90f))
            .padding(36.dp),
        contentAlignment = Alignment.Center
    ) {
        M3Surface(
            color = colors.surface900,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.5.dp, colors.accent),
            modifier = Modifier
                .fillMaxWidth(0.84f)
                .widthIn(max = 780.dp)
                .fillMaxHeight(0.90f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Rounded.Settings, contentDescription = null, tint = colors.accent, modifier = Modifier.size(20.dp))
                        Text("CÀI ĐẶT ANDROID TV", color = colors.accent, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                    }
                    TvFocusButton(
                        label = "Quay lại",
                        onClick = onClose,
                        modifier = Modifier
                            .focusRequester(firstFocus)
                            .then(scrollTopOnFocus)
                    )
                }

                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        TvMenuActionRow(
                            title = "Đổi hồ sơ người dùng (Đang dùng: ${activeProfile.name})",
                            subtitle = "Nhấn OK để chọn hoặc chỉnh sửa hồ sơ gia đình",
                            icon = Icons.Rounded.Person,
                            modifier = scrollTopOnFocus,
                            onClick = onSwitchProfile
                        )
                    }

                item {
                    TvMenuActionRow(
                        title = "Hỏi chọn người dùng khi mở app: ${if (settings.askProfileOnLaunch) "BẬT" else "TẮT"}",
                        subtitle = "Nhấn OK để bật/tắt màn hình Chọn người dùng lúc khởi động",
                        icon = Icons.Rounded.Person,
                        onClick = { viewModel.setAskProfileOnLaunch(!settings.askProfileOnLaunch) }
                    )
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Ngưỡng Watchdog Fail-Fast (${settings.failFastSeconds}s)", color = colors.textPrimary, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(2, 4, 6, 8, 10).forEach { sec ->
                                TvFocusButton(
                                    label = "${sec}s",
                                    onClick = { viewModel.setFailFastSeconds(sec) },
                                    modifier = Modifier.weight(1f),
                                    selected = settings.failFastSeconds == sec
                                )
                            }
                        }
                    }
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Chế độ giao diện (Sáng / Tối)", color = colors.textPrimary, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ThemeMode.entries.forEach { mode ->
                                TvFocusButton(
                                    label = mode.label,
                                    onClick = { viewModel.setThemeMode(mode) },
                                    modifier = Modifier.weight(1f),
                                    selected = settings.themeMode == mode
                                )
                            }
                        }
                    }
                }

                item {
                    TvFestiveThemeSelectorSection(
                        selectedTheme = settings.festiveTheme,
                        onSelect = { viewModel.setFestiveTheme(it) }
                    )
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Màu nhấn giao diện", color = colors.textPrimary, fontWeight = FontWeight.Bold)
                        AccentTheme.entries.chunked(3).forEach { rowThemes ->
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                rowThemes.forEach { theme ->
                                    TvFocusButton(
                                        label = theme.label,
                                        onClick = { viewModel.setAccentTheme(theme) },
                                        modifier = Modifier.weight(1f),
                                        selected = settings.accentTheme == theme
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    TvMenuActionRow(
                        title = "Thời tiết khu vực hiện tại: ${liveWeather.cityName} (${liveWeather.tempDisplay})",
                        subtitle = if (isRefreshingWeather) {
                            "Đang định vị và cập nhật thời tiết..."
                        } else {
                            "${liveWeather.description} • ${liveWeather.aqiLabel} • Nhấn OK cập nhật lại"
                        },
                        icon = Icons.Rounded.MyLocation,
                        onClick = { viewModel.refreshWeather(showFeedback = true) }
                    )
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Hẹn giờ tắt tự động (Sleep Timer)", color = colors.textPrimary, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(0 to "Tắt", 15 to "15p", 30 to "30p", 60 to "60p").forEach { (mins, lbl) ->
                                TvFocusButton(
                                    label = lbl,
                                    onClick = { viewModel.setSleepTimer(mins) },
                                    modifier = Modifier.weight(1f),
                                    selected = settings.sleepTimerMinutes == mins
                                )
                            }
                        }
                    }
                }

                item {
                    TvMenuActionRow(
                        title = "Mạng hiện tại: ${networkProfile.summaryLabel}",
                        subtitle = if (networkProfile.transport == NetworkTransport.CELLULAR && !networkProfile.hasVpn) {
                            "Đang dùng 4G/5G: chặn luồng LAN trừ khi bật VPN • Nhấn OK định vị lại"
                        } else {
                            "Smart Router ưu tiên nguồn khớp ISP, 50fps & Full HD • Nhấn OK định vị lại"
                        },
                        icon = Icons.Rounded.Router,
                        onClick = { viewModel.refreshNetworkContext() }
                    )
                }
                item {
                    TvMenuActionRow(
                        title = "Smart Multi-ISP Router: ${if (settings.smartRouterEnabled) "BẬT" else "TẮT"}",
                        subtitle = "Tự định tuyến VNPT / FPT / Viettel / 5G, Circuit Breaker & Happy Eyeballs",
                        icon = Icons.Rounded.Router,
                        selected = settings.smartRouterEnabled,
                        onClick = { viewModel.setSmartRouterEnabled(!settings.smartRouterEnabled) }
                    )
                }
                item {
                    TvMenuActionRow(
                        title = "Tự khớp tần số quét 50Hz/100Hz: ${if (settings.autoFrameRate50Hz) "BẬT" else "TẮT"}",
                        subtitle = "Chuyển HDMI/màn hình về 50Hz/100Hz mượt cho kênh VTV 50fps",
                        icon = Icons.Rounded.Tune,
                        selected = settings.autoFrameRate50Hz,
                        onClick = { viewModel.setAutoFrameRate50Hz(!settings.autoFrameRate50Hz) }
                    )
                }
                item {
                    TvMenuActionRow(
                        title = "Tiết kiệm data 5G: ${if (settings.dataSaverOn5g) "BẬT" else "TẮT"}",
                        subtitle = "Giới hạn 720p (~3.5 Mbps) khi xem qua mạng di động 4G/5G",
                        icon = Icons.Rounded.Speed,
                        selected = settings.dataSaverOn5g,
                        onClick = { viewModel.setDataSaverOn5g(!settings.dataSaverOn5g) }
                    )
                }
                item {
                    TvMenuActionRow(
                        title = "Tự nhận diện phần cứng GPU: ${deviceUpscaleProfile.recommendedMode.label}",
                        subtitle = "${deviceUpscaleProfile.summaryLine} • Nhấn OK quét lại",
                        icon = Icons.Rounded.AutoAwesome,
                        onClick = { viewModel.refreshDeviceUpscaleProfile() }
                    )
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Nâng cấp hình ảnh GPU (Upscale Mức 2)", color = colors.textPrimary, fontWeight = FontWeight.Bold)
                        TvFocusButton(
                            label = "Tự động (${deviceUpscaleProfile.recommendedMode.shortLabel})",
                            onClick = { viewModel.setUpscaleMode(UpscaleMode.AUTO) },
                            modifier = Modifier.fillMaxWidth(),
                            selected = settings.upscaleMode == UpscaleMode.AUTO
                        )
                        val manualModes = UpscaleMode.entries.filter { it != UpscaleMode.AUTO }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            manualModes.forEach { mode ->
                                TvFocusButton(
                                    label = mode.shortLabel,
                                    onClick = { viewModel.setUpscaleMode(mode) },
                                    modifier = Modifier.weight(1f),
                                    selected = settings.upscaleMode == mode
                                )
                            }
                        }
                        Text(
                            text = if (settings.upscaleMode == UpscaleMode.AUTO) {
                                deviceUpscaleProfile.reason
                            } else {
                                settings.upscaleMode.description
                            },
                            color = colors.textSecondary,
                            fontSize = 11.5.sp
                        )
                    }
                }
                item {
                    TvMenuActionRow(
                        title = "Tự bỏ qua kênh đã đạt chuẩn nét: ${if (settings.upscaleAuto720pOnly) "BẬT" else "TẮT"}",
                        subtitle = "Tự bỏ qua khi kênh đã đạt độ phân giải đích (1080p hoặc 4K)",
                        icon = Icons.Rounded.AutoAwesome,
                        selected = settings.upscaleAuto720pOnly,
                        onClick = { viewModel.setUpscaleAuto720pOnly(!settings.upscaleAuto720pOnly) }
                    )
                }
                item {
                    val sharpPct = (settings.upscaleSharpness * 100f).roundToInt()
                    TvMenuActionRow(
                        title = "Độ sắc nét GPU (RCAS): $sharpPct%",
                        subtitle = "Nhấn OK để chuyển nhanh mức Vừa (40%) → Chuẩn (65%) → Mạnh (90%)",
                        icon = Icons.Rounded.Tune,
                        onClick = {
                            val next = when {
                                sharpPct < 55 -> 0.65f
                                sharpPct < 80 -> 0.90f
                                else -> 0.40f
                            }
                            viewModel.setUpscaleSharpness(next)
                        }
                    )
                }
                item {
                    TvMenuActionRow(
                        title = "Giải mã phần cứng (Hardware GPU): ${if (settings.hardwareDecode) "BẬT" else "TẮT"}",
                        subtitle = "Nhấn OK để bật/tắt",
                        icon = Icons.Rounded.Tune,
                        onClick = { viewModel.setHardwareDecode(!settings.hardwareDecode) }
                    )
                }

                item {
                    TvMenuActionRow(
                        title = "Đồng bộ danh sách kênh mới nhất từ CDN",
                        subtitle = settings.playlistUrl,
                        icon = Icons.Rounded.CloudSync,
                        onClick = { viewModel.syncFromCdnNow() }
                    )
                }

                item {
                    TvMenuActionRow(
                        title = "Mã PIN Khóa Trẻ em hiện tại: ${settings.parentalPin}",
                        subtitle = "Đổi mã PIN chi tiết trên điện thoại hoặc mở khóa bằng D-Pad",
                        icon = Icons.Rounded.Lock,
                        onClick = { viewModel.showToast("Mã PIN hiện tại: ${settings.parentalPin}") }
                    )
                }

                item {
                    TvMenuActionRow(
                        title = "Khóa mật khẩu Kho Phim VOD (6 chữ số): ${if (settings.vodLockEnabled) "BẬT" else "TẮT"}",
                        subtitle = "Mật khẩu riêng 6 số bảo vệ Kho Phim • Nhấn OK để đổi mật khẩu hoặc bật/tắt",
                        icon = Icons.Rounded.Lock,
                        selected = settings.vodLockEnabled,
                        onClick = { vodPinFlow = "menu" }
                    )
                }

                item {
                    TvMenuActionRow(
                        title = "Nội dung 18+ trong Kho Phim VOD: ${if (settings.vodShowAdultContent) "ĐANG HIỆN" else "ĐANG ẨN"}",
                        subtitle = "Tự lọc nguồn, thể loại & kết quả dịch 18+ • Nhấn OK & nhập mật khẩu 6 số",
                        icon = Icons.Rounded.Visibility,
                        selected = settings.vodShowAdultContent,
                        onClick = { vodPinFlow = "toggle_adult_verify" }
                    )
                }

                item {
                    TvMenuActionRow(
                        title = "Đo tốc độ mạng (Speedtest)",
                        subtitle = speedtestStatus,
                        icon = Icons.Rounded.Speed,
                        onClick = { viewModel.runSpeedtest() }
                    )
                }

                item {
                    TvMenuActionRow(
                        title = "Chế độ Người cao tuổi (chữ lớn, tối giản): ${if (settings.seniorMode) "BẬT" else "TẮT"}",
                        subtitle = "Phóng to tên kênh, ẩn thông số kỹ thuật phức tạp trên Home, Lưới kênh & OSD",
                        icon = Icons.Rounded.Visibility,
                        selected = settings.seniorMode,
                        onClick = { viewModel.setSeniorMode(!settings.seniorMode) }
                    )
                }

                item {
                    TvMenuActionRow(
                        title = "Đẩy kênh lỗi xuống cuối danh sách: ${if (settings.demoteDeadChannels) "BẬT" else "TẮT"}",
                        subtitle = "Khi quét kênh sống, các kênh mất tín hiệu tự động xếp xuống dưới",
                        icon = Icons.Rounded.Tune,
                        selected = settings.demoteDeadChannels,
                        onClick = { viewModel.setDemoteDeadChannels(!settings.demoteDeadChannels) }
                    )
                }

                item {
                    TvSecureDnsSection(
                        currentMode = settings.secureDnsMode,
                        onSelectMode = { viewModel.setSecureDnsMode(it) }
                    )
                }

                item {
                    TvCloudSyncSection(
                        viewModel = viewModel,
                        settings = settings,
                        onOpenQrLogin = { showCloudQrModal = true }
                    )
                }

                item {
                    TvMenuActionRow(
                        title = "Kết nối Điện thoại (Mã QR & Remote Wi-Fi)",
                        subtitle = "Quét QR hoặc nhập IP từ điện thoại cùng Wi-Fi để điều khiển D-Pad & đồng bộ Yêu thích",
                        icon = Icons.Rounded.QrCode2,
                        onClick = { showQrModal = true }
                    )
                }

                item {
                    val upd = updateCheckResult
                    val updateSubtitle = when {
                        isCheckingUpdate -> "Đang kiểm tra máy chủ phát hành..."
                        upd != null && upd.hasUpdate -> "Có bản mới v${upd.latestVersionName} — ${upd.releaseNotes.ifBlank { "Sẵn sàng nâng cấp" }}"
                        upd != null -> "Đang ở phiên bản mới nhất (v${upd.latestVersionName})"
                        else -> "Nhấn OK để kiểm tra phiên bản mới từ version.json"
                    }
                    TvMenuActionRow(
                        title = if (isCheckingUpdate) "Đang kiểm tra cập nhật..." else "Kiểm tra cập nhật ứng dụng (OTA)",
                        subtitle = updateSubtitle,
                        icon = Icons.Rounded.SystemUpdate,
                        selected = upd?.hasUpdate == true,
                        onClick = { viewModel.checkForAppUpdates(showNoUpdateToast = true) }
                    )
                    if (upd != null && upd.hasUpdate && upd.downloadUrl.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        M3Surface(
                            color = colors.accent.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                com.quangln.tv.ui.shared.SmartUpdateJourneyHeader(
                                    update = upd,
                                    fallbackCurrentVersion = com.quangln.tv.BuildConfig.VERSION_NAME,
                                    accent = colors.accent
                                )
                                val latest = upd.pendingEntries.firstOrNull()
                                if (latest != null) {
                                    Text(
                                        text = latest.title,
                                        color = colors.textPrimary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.5.sp
                                    )
                                    latest.highlights.take(3).forEach { b ->
                                        Text(
                                            text = "• $b",
                                            color = colors.textSecondary,
                                            fontSize = 11.5.sp
                                        )
                                    }
                                }
                                com.quangln.tv.ui.shared.SmartUpdateProgressBlock(
                                    otaDownload = otaDownload,
                                    estimatedBytes = upd.estimatedApkBytes,
                                    accent = colors.accent
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    TvFocusButton(
                                        label = when {
                                            otaDownload.downloadedFilePath != null -> "Cài đặt ngay v${upd.latestVersionName}"
                                            otaDownload.isDownloading -> "Đang tải... ${otaDownload.progressPercent}%"
                                            else -> "Cập nhật ngay v${upd.latestVersionName}"
                                        },
                                        selected = true,
                                        modifier = Modifier.weight(1f),
                                        onClick = {
                                            when {
                                                otaDownload.downloadedFilePath != null -> viewModel.installDownloadedOtaApk()
                                                otaDownload.isDownloading -> Unit
                                                else -> viewModel.downloadAndInstallOtaUpdate()
                                            }
                                        }
                                    )
                                    if (upd.pendingEntries.isNotEmpty()) {
                                        TvFocusButton(
                                            label = if (upd.pendingEntries.size > 1) "Xem đủ ${upd.pendingEntries.size} bản" else "Chi tiết",
                                            onClick = { viewModel.reopenUpdatePrompt() }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    TvMenuActionRow(
                        title = "Về ứng dụng: QUANGLN TV (v${BuildConfig.VERSION_NAME})",
                        subtitle = "Tác giả: Lương Ngọc Quảng • Media3 ExoPlayer & Smart Multi-ISP Router • © 2026",
                        icon = Icons.Rounded.Info,
                        onClick = { viewModel.showToast("QUANGLN TV v${BuildConfig.VERSION_NAME} — Tác giả: Lương Ngọc Quảng") }
                    )
                }

                item {
                    Text("Nhật ký chẩn đoán gần nhất", color = colors.accent, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Spacer(Modifier.height(4.dp))
                    logs.take(8).forEach { log ->
                        val c = when (log.level) {
                            LogLevel.OK -> colors.success
                            LogLevel.WARN -> colors.warning
                            LogLevel.ERROR -> colors.danger
                            LogLevel.INFO -> colors.textSecondary
                        }
                        Text(
                            text = "[${log.timestamp}] ${log.message}",
                            color = c,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            }
        }

        if (showCloudQrModal) {
            TvCloudQrLoginDialog(
                viewModel = viewModel,
                isLoggedIn = settings.cloudSyncConfig.isLoggedIn,
                onClose = { showCloudQrModal = false }
            )
        }

        if (showQrModal) {
            val qrBitmap = remember(tvCompanionUrl) {
                tvCompanionUrl?.let { QrCodeHelper.generateQrBitmap(it, 420) }
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.background950.copy(alpha = 0.88f)),
                contentAlignment = Alignment.Center
            ) {
                M3Surface(
                    color = colors.surface900,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(2.dp, colors.accent),
                    modifier = Modifier.widthIn(min = 380.dp, max = 500.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.QrCode2, contentDescription = null, tint = colors.accent, modifier = Modifier.size(22.dp))
                            Text(
                                text = "Kết nối Điện thoại (QR & Remote Wi-Fi)",
                                color = colors.accent,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 16.sp
                            )
                        }
                        if (qrBitmap != null) {
                            M3Surface(
                                color = Color.White,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .size(200.dp)
                                    .clip(RoundedCornerShape(14.dp))
                            ) {
                                Image(
                                    bitmap = qrBitmap,
                                    contentDescription = "Mã QR kết nối TV",
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(10.dp)
                                )
                            }
                        } else {
                            Text(
                                text = "Đang khởi tạo máy chủ Wi-Fi LAN...",
                                color = colors.textSecondary,
                                fontSize = 13.sp
                            )
                        }
                        Text(
                            text = tvCompanionUrl ?: "Chờ địa chỉ IP Wi-Fi...",
                            color = colors.textPrimary,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.5.sp
                        )
                        Text(
                            text = "Mở QUANGLN TV trên điện thoại cùng Wi-Fi → Tiện ích → Remote & Đồng bộ sang TV.",
                            color = colors.textSecondary,
                            fontSize = 12.sp
                        )
                        TvFocusButton(
                            label = "Đóng",
                            onClick = { showQrModal = false },
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(modalCloseFocus),
                            selected = true
                        )
                    }
                }
            }
        }

        vodPinFlow?.let { currentFlow ->
            TvVodPinFlowModal(
                flowState = currentFlow,
                vodLockEnabled = settings.vodLockEnabled,
                vodShowAdultContent = settings.vodShowAdultContent,
                viewModel = viewModel,
                onFlowChange = { vodPinFlow = it },
                onDismiss = { vodPinFlow = null }
            )
        }
    }
}

@Composable
fun TvVodPinFlowModal(
    flowState: String,
    vodLockEnabled: Boolean,
    vodShowAdultContent: Boolean = false,
    viewModel: QuanglnViewModel,
    onFlowChange: (String?) -> Unit,
    onDismiss: () -> Unit,
    showLockNowAction: Boolean = false,
    onLockNow: () -> Unit = {}
) {
    val colors = LocalQuanglnColors.current
    val vodAccent = colors.accent
    var pendingCurrentPin by remember { mutableStateOf("") }
    var pendingNewPin by remember { mutableStateOf("") }
    val menuFocus = remember { FocusRequester() }

    LaunchedEffect(flowState) {
        if (flowState == "menu") {
            delay(80)
            runCatching { menuFocus.requestFocus() }
        }
    }

    when (flowState) {
        "menu" -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.background950.copy(alpha = 0.88f))
                    .onPreviewKeyEvent { ev ->
                        if (ev.type == KeyEventType.KeyDown && (ev.key == Key.Back || ev.key == Key.Escape)) {
                            onDismiss()
                            true
                        } else {
                            false
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                M3Surface(
                    color = colors.surface900,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(2.dp, vodAccent),
                    modifier = Modifier
                        .fillMaxWidth(0.50f)
                        .widthIn(min = 380.dp, max = 500.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Lock, contentDescription = null, tint = vodAccent, modifier = Modifier.size(20.dp))
                            Text(
                                text = "BẢO MẬT KHO PHIM VOD (6 SỐ)",
                                color = colors.textPrimary,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 16.sp
                            )
                        }
                        Text(
                            text = "Trạng thái khóa: ${if (vodLockEnabled) "ĐANG BẬT" else "ĐANG TẮT"} • Độc lập với PIN Trẻ em 4 số (mặc định: 000000)",
                            color = colors.textSecondary,
                            fontSize = 12.sp
                        )
                        if (showLockNowAction && vodLockEnabled) {
                            TvFocusButton(
                                label = "Khóa Kho Phim ngay",
                                selected = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusRequester(menuFocus),
                                onClick = {
                                    onLockNow()
                                    onDismiss()
                                }
                            )
                        }
                        TvFocusButton(
                            label = "Đổi mật khẩu 6 chữ số",
                            modifier = if (!showLockNowAction || !vodLockEnabled) {
                                Modifier
                                    .fillMaxWidth()
                                    .focusRequester(menuFocus)
                            } else {
                                Modifier.fillMaxWidth()
                            },
                            onClick = {
                                pendingCurrentPin = ""
                                pendingNewPin = ""
                                onFlowChange("change_current")
                            }
                        )
                        if (vodLockEnabled) {
                            TvFocusButton(
                                label = "Tắt khóa mật khẩu Kho Phim",
                                modifier = Modifier.fillMaxWidth(),
                                onClick = { onFlowChange("disable_verify") }
                            )
                        } else {
                            TvFocusButton(
                                label = "Bật khóa mật khẩu Kho Phim",
                                modifier = Modifier.fillMaxWidth(),
                                onClick = {
                                    viewModel.setVodLockEnabled(true)
                                    onDismiss()
                                }
                            )
                        }
                        TvFocusButton(
                            label = if (vodShowAdultContent) "Nội dung 18+: Đang HIỆN → Ẩn" else "Nội dung 18+: Đang ẨN → Hiện",
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { onFlowChange("toggle_adult_verify") }
                        )
                        TvFocusButton(
                            label = "Đóng (BACK)",
                            modifier = Modifier.fillMaxWidth(),
                            onClick = onDismiss
                        )
                    }
                }
            }
        }
        "change_current" -> {
            TvPinModal(
                channelName = "Kho Phim VOD",
                titleOverride = "Đổi MK Kho Phim (Bước 1/3)",
                subtitleOverride = "Nhập mật khẩu 6 số hiện tại (mặc định: 000000)",
                pinLength = 6,
                accentOverride = vodAccent,
                autoSubmitOnFull = true,
                onSubmitPin = { entered ->
                    if (viewModel.isVodPinValid(entered)) {
                        pendingCurrentPin = entered
                        onFlowChange("change_new")
                        true
                    } else {
                        false
                    }
                },
                onDismiss = { onFlowChange("menu") }
            )
        }
        "change_new" -> {
            TvPinModal(
                channelName = "Kho Phim VOD",
                titleOverride = "Đổi MK Kho Phim (Bước 2/3)",
                subtitleOverride = "Nhập mật khẩu MỚI gồm đúng 6 chữ số",
                pinLength = 6,
                accentOverride = vodAccent,
                autoSubmitOnFull = true,
                onSubmitPin = { entered ->
                    if (entered.length == 6 && entered.all(Char::isDigit)) {
                        pendingNewPin = entered
                        onFlowChange("change_confirm")
                        true
                    } else {
                        false
                    }
                },
                onDismiss = { onFlowChange("menu") }
            )
        }
        "change_confirm" -> {
            TvPinModal(
                channelName = "Kho Phim VOD",
                titleOverride = "Đổi MK Kho Phim (Bước 3/3)",
                subtitleOverride = "Nhập lại mật khẩu mới 6 số để xác nhận",
                pinLength = 6,
                accentOverride = vodAccent,
                autoSubmitOnFull = true,
                onSubmitPin = { entered ->
                    if (entered != pendingNewPin) {
                        viewModel.showToast("Mật khẩu xác nhận không khớp")
                        false
                    } else {
                        val ok = viewModel.updateVodPin(pendingCurrentPin, entered)
                        if (ok) {
                            onDismiss()
                        }
                        ok
                    }
                },
                onDismiss = { onFlowChange("change_new") }
            )
        }
        "disable_verify" -> {
            TvPinModal(
                channelName = "Kho Phim VOD",
                titleOverride = "Xác nhận tắt khóa Kho Phim",
                subtitleOverride = "Nhập mật khẩu 6 chữ số hiện tại để tắt khóa",
                pinLength = 6,
                accentOverride = vodAccent,
                autoSubmitOnFull = true,
                onSubmitPin = { entered ->
                    val ok = viewModel.setVodLockEnabled(false, verifyPin = entered)
                    if (ok) {
                        onDismiss()
                    }
                    ok
                },
                onDismiss = { onFlowChange("menu") }
            )
        }
        "toggle_adult_verify" -> {
            val targetShow = !vodShowAdultContent
            TvPinModal(
                channelName = "Kho Phim VOD",
                titleOverride = if (targetShow) "Xác nhận HIỆN nội dung 18+" else "Xác nhận ẨN nội dung 18+",
                subtitleOverride = if (targetShow) {
                    "Nhập mật khẩu Kho Phim 6 chữ số để HIỆN nguồn & nội dung 18+"
                } else {
                    "Nhập mật khẩu Kho Phim 6 chữ số để ẨN toàn bộ nguồn & kết quả dịch 18+"
                },
                pinLength = 6,
                accentOverride = vodAccent,
                autoSubmitOnFull = true,
                onSubmitPin = { entered ->
                    val ok = viewModel.setVodShowAdultContent(targetShow, verifyPin = entered)
                    if (ok) {
                        onDismiss()
                    }
                    ok
                },
                onDismiss = onDismiss
            )
        }
    }
}

@Composable
fun TvPinModal(
    channelName: String,
    onSubmitPin: (String) -> Boolean,
    onDismiss: () -> Unit,
    titleOverride: String? = null,
    subtitleOverride: String? = null,
    pinLength: Int = 4,
    accentOverride: Color? = null,
    autoSubmitOnFull: Boolean = false
) {
    val colors = LocalQuanglnColors.current
    val activeAccent = accentOverride ?: colors.accent
    var pin by remember(titleOverride, pinLength) { mutableStateOf("") }
    var isError by remember(titleOverride, pinLength) { mutableStateOf(false) }
    val firstFocus = remember { FocusRequester() }
    LaunchedEffect(titleOverride, pinLength) {
        delay(80)
        runCatching { firstFocus.requestFocus() }
    }

    fun appendDigitChar(digit: String) {
        if (pin.length >= pinLength) return
        isError = false
        val next = pin + digit
        pin = next
        if (autoSubmitOnFull && next.length == pinLength) {
            if (!onSubmitPin(next)) {
                isError = true
                pin = ""
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background950.copy(alpha = 0.88f))
            .onPreviewKeyEvent { ev ->
                if (ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                val digit = when (ev.key) {
                    Key.Zero, Key.NumPad0 -> "0"
                    Key.One, Key.NumPad1 -> "1"
                    Key.Two, Key.NumPad2 -> "2"
                    Key.Three, Key.NumPad3 -> "3"
                    Key.Four, Key.NumPad4 -> "4"
                    Key.Five, Key.NumPad5 -> "5"
                    Key.Six, Key.NumPad6 -> "6"
                    Key.Seven, Key.NumPad7 -> "7"
                    Key.Eight, Key.NumPad8 -> "8"
                    Key.Nine, Key.NumPad9 -> "9"
                    else -> null
                }
                when {
                    digit != null -> {
                        appendDigitChar(digit)
                        true
                    }
                    ev.key == Key.Backspace -> {
                        isError = false
                        pin = pin.dropLast(1)
                        true
                    }
                    ev.key == Key.Back || ev.key == Key.Escape -> {
                        onDismiss()
                        true
                    }
                    else -> false
                }
            },
        contentAlignment = Alignment.Center
    ) {
        M3Surface(
            color = colors.surface900,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(2.dp, if (isError) colors.danger else activeAccent),
            modifier = Modifier
                .fillMaxWidth(0.50f)
                .widthIn(
                    min = if (pinLength > 4) 390.dp else 340.dp,
                    max = if (pinLength > 4) 470.dp else 420.dp
                )
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = if (isError) colors.danger else activeAccent, modifier = Modifier.size(18.dp))
                    Text(
                        text = titleOverride ?: "Khóa Trẻ em: $channelName",
                        color = colors.textPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                }
                Text(
                    text = subtitleOverride ?: "Nhập mã PIN bằng D-Pad (mặc định: 1234)",
                    color = colors.textSecondary,
                    fontSize = 12.sp
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(pinLength) { idx ->
                        val filled = idx < pin.length
                        val isCurrent = idx == pin.length
                        M3Surface(
                            color = colors.background950,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(
                                width = if (isCurrent || filled) 2.dp else 1.dp,
                                color = when {
                                    isError -> colors.danger
                                    isCurrent -> activeAccent
                                    filled -> activeAccent.copy(alpha = 0.75f)
                                    else -> colors.borderSubtle
                                }
                            ),
                            modifier = Modifier.size(width = 40.dp, height = 46.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = if (filled) "•" else "",
                                    color = if (isError) colors.danger else activeAccent,
                                    fontSize = 24.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                    }
                }
                if (isError) {
                    Text(
                        text = "Mật khẩu không đúng, vui lòng thử lại",
                        color = colors.danger,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                val rows = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9"),
                    listOf("Xóa", "0", "OK")
                )
                rows.forEachIndexed { rIdx, row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEachIndexed { cIdx, key ->
                            val mod = if (rIdx == 0 && cIdx == 0) {
                                Modifier.weight(1f).focusRequester(firstFocus)
                            } else Modifier.weight(1f)
                            TvFocusButton(
                                label = key,
                                onClick = {
                                    isError = false
                                    when (key) {
                                        "Xóa" -> pin = pin.dropLast(1)
                                        "OK" -> {
                                            if (pin.length < pinLength || !onSubmitPin(pin)) {
                                                isError = true
                                                pin = ""
                                            }
                                        }
                                        else -> appendDigitChar(key)
                                    }
                                },
                                modifier = mod
                            )
                        }
                    }
                }
                TvFocusButton(label = "Hủy", onClick = onDismiss, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun TvFestiveThemeSelectorSection(
    selectedTheme: FestiveTheme,
    onSelect: (FestiveTheme) -> Unit
) {
    val colors = LocalQuanglnColors.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Giao diện Lễ hội & Năm mới 2027", color = colors.textPrimary, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(FestiveTheme.NONE, FestiveTheme.AUTO).forEach { theme ->
                TvFocusButton(
                    label = theme.shortLabel,
                    onClick = { onSelect(theme) },
                    modifier = Modifier.weight(1f),
                    selected = selectedTheme == theme
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(FestiveTheme.NEW_YEAR_2027, FestiveTheme.TET_2027, FestiveTheme.CHRISTMAS).forEach { theme ->
                TvFocusButton(
                    label = theme.shortLabel,
                    onClick = { onSelect(theme) },
                    modifier = Modifier.weight(1f),
                    selected = selectedTheme == theme
                )
            }
        }
    }
}
