package com.quangln.tv.ui.mobile

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.quangln.tv.BuildConfig
import com.quangln.tv.R
import com.quangln.tv.core.data.AccentTheme
import com.quangln.tv.core.data.LogLevel
import com.quangln.tv.core.data.ThemeMode
import com.quangln.tv.core.data.UpscaleMode
import com.quangln.tv.core.network.NetworkTransport
import com.quangln.tv.ui.shared.ProfileAvatarView
import com.quangln.tv.ui.shared.QuanglnViewModel
import com.quangln.tv.ui.theme.AmberAccent
import com.quangln.tv.ui.theme.CyanAccent
import com.quangln.tv.ui.theme.EmeraldAccent
import com.quangln.tv.ui.theme.IndigoAccent
import com.quangln.tv.ui.theme.LocalQuanglnColors
import com.quangln.tv.ui.theme.QuanglnExtendedColors

@Composable
fun MobileSettingsScreen(
    viewModel: QuanglnViewModel,
    onChannelAdded: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val networkProfile by viewModel.networkProfile.collectAsStateWithLifecycle()
    val deviceUpscaleProfile by viewModel.deviceUpscaleProfile.collectAsStateWithLifecycle()
    val updateCheckResult by viewModel.updateCheckResult.collectAsStateWithLifecycle()
    val isCheckingUpdate by viewModel.isCheckingUpdate.collectAsStateWithLifecycle()
    val otaDownload by viewModel.otaDownloadState.collectAsStateWithLifecycle()
    val logs by viewModel.diagnosticLogs.collectAsStateWithLifecycle()
    val speedtestStatus by viewModel.speedtestStatus.collectAsStateWithLifecycle()
    val isSyncing by viewModel.isSyncing.collectAsStateWithLifecycle()
    val activeProfile by viewModel.activeProfile.collectAsStateWithLifecycle()

    var playlistUrlInput by remember(settings.playlistUrl) { mutableStateOf(settings.playlistUrl) }
    var customName by remember { mutableStateOf("") }
    var customUrl by remember { mutableStateOf("") }
    var customGroup by remember { mutableStateOf("Cá nhân") }
    var customReferer by remember { mutableStateOf("") }
    var customUa by remember { mutableStateOf("") }
    var customIspTag by remember { mutableStateOf("") }
    var m3uImportUrl by remember { mutableStateOf("") }
    var newPinInput by remember { mutableStateOf("") }
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background950)
    ) {
        LazyColumn(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .widthIn(max = 860.dp)
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 148.dp + navBarBottom),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
        item {
            Column {
                Text(
                    text = "Cài Đặt & Hệ Thống",
                    color = colors.textPrimary,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "Media3 Fail-Fast • Giao diện • PIN Trẻ em • Nguồn M3U8",
                    color = colors.textSecondary,
                    fontSize = 12.sp
                )
            }
        }

        // User Profile Card
        item {
            Surface(
                color = colors.surface900,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, colors.borderSubtle)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(Icons.Rounded.Person, "Hồ sơ người dùng")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ProfileAvatarView(
                            avatarId = activeProfile.avatarId,
                            size = 48.dp,
                            isKids = activeProfile.isKids,
                            borderColor = colors.accent,
                            borderWidth = 1.5.dp
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = activeProfile.name,
                                color = colors.textPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${settings.profiles.size} hồ sơ gia đình",
                                color = colors.textSecondary,
                                fontSize = 11.5.sp
                            )
                        }
                        OutlinedButton(onClick = { viewModel.reopenProfilePicker() }) {
                            Text("Đổi hồ sơ", color = colors.accent, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Hỏi chọn người dùng khi mở app", color = colors.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text("Hiển thị màn hình Chọn người dùng lúc khởi động", color = colors.textSecondary, fontSize = 11.sp)
                        }
                        Switch(
                            checked = settings.askProfileOnLaunch,
                            onCheckedChange = { viewModel.setAskProfileOnLaunch(it) },
                            colors = SwitchDefaults.colors(checkedTrackColor = colors.accent, checkedThumbColor = colors.onAccent)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text("Chế độ Người cao tuổi (Chữ to)", color = colors.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text("Tăng cỡ chữ, ẩn thông số ms/bitrate, ưu tiên Quốc gia & Địa phương", color = colors.textSecondary, fontSize = 11.sp)
                        }
                        Switch(
                            checked = settings.seniorMode,
                            onCheckedChange = { viewModel.setSeniorMode(it) },
                            colors = SwitchDefaults.colors(checkedTrackColor = colors.accent, checkedThumbColor = colors.onAccent)
                        )
                    }
                }
            }
        }
        // Engine & Accent Card
        item {
            Surface(
                color = colors.surface900,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, colors.borderSubtle)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionHeader(Icons.Rounded.Tune, "Lõi Media3 ExoPlayer & Giao diện")

                    Column {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Ngưỡng Fail-Fast Timeout", color = colors.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text("${settings.failFastSeconds} giây", color = colors.accent, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, softWrap = false)
                        }
                        Slider(
                            value = settings.failFastSeconds.toFloat(),
                            onValueChange = { viewModel.setFailFastSeconds(it.toInt()) },
                            valueRange = 2f..10f,
                            steps = 7,
                            colors = SliderDefaults.colors(thumbColor = colors.accent, activeTrackColor = colors.accent)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text("Giải mã phần cứng (Hardware GPU)", color = colors.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text("Tối ưu 4K60 và tiết kiệm pin", color = colors.textSecondary, fontSize = 11.sp)
                        }
                        Switch(
                            checked = settings.hardwareDecode,
                            onCheckedChange = { viewModel.setHardwareDecode(it) },
                            colors = SwitchDefaults.colors(checkedThumbColor = colors.onAccent, checkedTrackColor = colors.accent)
                        )
                    }

                    // Equal-width 4-segment Sleep Timer
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Hẹn giờ tắt tự động (Sleep Timer)", color = colors.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(0 to "Tắt", 15 to "15p", 30 to "30p", 60 to "60p").forEach { (mins, label) ->
                                val selected = settings.sleepTimerMinutes == mins
                                Surface(
                                    onClick = { viewModel.setSleepTimer(mins) },
                                    color = if (selected) colors.accent else colors.surface800,
                                    shape = RoundedCornerShape(9.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = label,
                                        color = if (selected) colors.onAccent else colors.textPrimary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                                    )
                                }
                            }
                        }
                    }

                    // 3-segment Comprehensive Light/Dark/System Theme Mode Selector
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Chế độ giao diện (Sáng / Tối)", color = colors.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ThemeMode.entries.forEach { mode ->
                                val selected = settings.themeMode == mode
                                val modeIcon = when (mode) {
                                    ThemeMode.DARK -> Icons.Rounded.DarkMode
                                    ThemeMode.LIGHT -> Icons.Rounded.LightMode
                                    ThemeMode.SYSTEM -> Icons.Rounded.BrightnessAuto
                                }
                                Surface(
                                    onClick = { viewModel.setThemeMode(mode) },
                                    color = if (selected) colors.accent.copy(alpha = 0.20f) else colors.surface800,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, if (selected) colors.accent else Color.Transparent),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally)
                                    ) {
                                        Icon(
                                            imageVector = modeIcon,
                                            contentDescription = mode.label,
                                            tint = if (selected) colors.accent else colors.textSecondary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = mode.label,
                                            color = if (selected) colors.accent else colors.textPrimary,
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

                    // 2x2 Equal-width Accent Theme Grid
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Màu nhấn giao diện", color = colors.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        listOf(
                            AccentTheme.entries.take(2),
                            AccentTheme.entries.drop(2)
                        ).forEach { pair ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                pair.forEach { theme ->
                                    val selected = settings.accentTheme == theme
                                    val dotColor = when (theme) {
                                        AccentTheme.CYAN -> CyanAccent
                                        AccentTheme.INDIGO -> IndigoAccent
                                        AccentTheme.EMERALD -> EmeraldAccent
                                        AccentTheme.AMBER -> AmberAccent
                                    }
                                    Surface(
                                        onClick = { viewModel.setAccentTheme(theme) },
                                        color = if (selected) colors.accent.copy(alpha = 0.20f) else colors.surface800,
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, if (selected) colors.accent else Color.Transparent),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Box(Modifier.size(11.dp).background(dotColor, CircleShape))
                                            Text(
                                                text = theme.label,
                                                color = if (selected) colors.accent else colors.textPrimary,
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Smart Multi-ISP & 50fps Router
        item {
            Surface(
                color = colors.surface900,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, colors.borderSubtle)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(Icons.Rounded.Router, "Smart Multi-ISP & 50fps Router")

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = "Mạng hiện tại: ${networkProfile.summaryLabel}",
                                color = colors.accent,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (networkProfile.transport == NetworkTransport.CELLULAR && !networkProfile.hasVpn) {
                                    "Đang dùng 4G/5G: chặn luồng LAN nội bộ trừ khi bật VPN"
                                } else {
                                    "Ưu tiên nguồn khớp ISP, 50fps & Full HD"
                                },
                                color = colors.textSecondary,
                                fontSize = 11.sp
                            )
                        }
                        OutlinedButton(onClick = { viewModel.refreshNetworkContext() }) {
                            Text("Định vị mạng", color = colors.accent, fontSize = 12.sp, maxLines = 1, softWrap = false)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text("Định tuyến thông minh đa mạng (VNPT/FPT/Viettel/5G)", color = colors.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text("Tự học độ ổn định, tránh nguồn nghẽn (Circuit Breaker) & Happy Eyeballs", color = colors.textSecondary, fontSize = 11.sp)
                        }
                        Switch(
                            checked = settings.smartRouterEnabled,
                            onCheckedChange = { viewModel.setSmartRouterEnabled(it) },
                            colors = SwitchDefaults.colors(checkedThumbColor = colors.onAccent, checkedTrackColor = colors.accent)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text("Tự khớp tần số quét 50Hz/100Hz", color = colors.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text("Chuyển màn hình sang 50Hz/100Hz khi xem VTV 50fps mượt hơn", color = colors.textSecondary, fontSize = 11.sp)
                        }
                        Switch(
                            checked = settings.autoFrameRate50Hz,
                            onCheckedChange = { viewModel.setAutoFrameRate50Hz(it) },
                            colors = SwitchDefaults.colors(checkedThumbColor = colors.onAccent, checkedTrackColor = colors.accent)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text("Tiết kiệm data 5G", color = colors.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text("Giới hạn 720p (~3.5 Mbps) khi xem bằng 4G/5G", color = colors.textSecondary, fontSize = 11.sp)
                        }
                        Switch(
                            checked = settings.dataSaverOn5g,
                            onCheckedChange = { viewModel.setDataSaverOn5g(it) },
                            colors = SwitchDefaults.colors(checkedThumbColor = colors.onAccent, checkedTrackColor = colors.accent)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text("Đẩy kênh lỗi xuống cuối danh sách", color = colors.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text("Tự đưa kênh mất tín hiệu xuống cuối khi duyệt hoặc quét kênh", color = colors.textSecondary, fontSize = 11.sp)
                        }
                        Switch(
                            checked = settings.demoteDeadChannels,
                            onCheckedChange = { viewModel.setDemoteDeadChannels(it) },
                            colors = SwitchDefaults.colors(checkedThumbColor = colors.onAccent, checkedTrackColor = colors.accent)
                        )
                    }
                }
            }
        }

        // GPU Video Upscaler (Level 2: Auto + CAS + AMD FSR 1.0)
        item {
            val effectiveUpscaleMode = if (settings.upscaleMode == UpscaleMode.AUTO) {
                deviceUpscaleProfile.recommendedMode
            } else {
                settings.upscaleMode
            }
            Surface(
                color = colors.surface900,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, colors.borderSubtle)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(Icons.Rounded.AutoAwesome, "Nâng cấp hình ảnh GPU (Upscale Mức 2)")

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = "Phần cứng: ${deviceUpscaleProfile.summaryLine}",
                                color = colors.accent,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Đề xuất tự động: ${deviceUpscaleProfile.recommendedMode.label} (${deviceUpscaleProfile.reason})",
                                color = colors.textSecondary,
                                fontSize = 11.sp
                            )
                        }
                        OutlinedButton(onClick = { viewModel.refreshDeviceUpscaleProfile() }) {
                            Text("Quét lại", color = colors.accent, fontSize = 12.sp, maxLines = 1, softWrap = false)
                        }
                    }

                    val autoSelected = settings.upscaleMode == UpscaleMode.AUTO
                    Surface(
                        onClick = { viewModel.setUpscaleMode(UpscaleMode.AUTO) },
                        color = if (autoSelected) colors.accent else colors.surface800,
                        shape = RoundedCornerShape(10.dp),
                        border = if (autoSelected) null else BorderStroke(1.dp, colors.borderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Tự động (Đang chọn: ${deviceUpscaleProfile.recommendedMode.label})",
                            color = if (autoSelected) colors.onAccent else colors.textPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.5.sp,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 10.dp)
                        )
                    }

                    val manualModes = UpscaleMode.entries.filter { it != UpscaleMode.AUTO }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        manualModes.chunked(2).forEach { rowModes ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                rowModes.forEach { mode ->
                                    val selected = settings.upscaleMode == mode
                                    Surface(
                                        onClick = { viewModel.setUpscaleMode(mode) },
                                        color = if (selected) colors.accent else colors.surface800,
                                        shape = RoundedCornerShape(9.dp),
                                        border = if (selected) null else BorderStroke(1.dp, colors.borderSubtle),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(
                                            text = mode.label,
                                            color = if (selected) colors.onAccent else colors.textPrimary,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
                                            textAlign = TextAlign.Center,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 9.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Text(
                        text = if (settings.upscaleMode == UpscaleMode.AUTO) {
                            "${UpscaleMode.AUTO.description} — Đang áp dụng: ${effectiveUpscaleMode.label}"
                        } else {
                            settings.upscaleMode.description
                        },
                        color = colors.textSecondary,
                        fontSize = 11.sp
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text("Tự bỏ qua kênh đã đạt chuẩn nét", color = colors.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text("Tự bỏ qua khi kênh đã đạt độ phân giải đích (1080p cho CAS/FSR, 4K cho FSR 4K)", color = colors.textSecondary, fontSize = 11.sp)
                        }
                        Switch(
                            checked = settings.upscaleAuto720pOnly,
                            onCheckedChange = { viewModel.setUpscaleAuto720pOnly(it) },
                            colors = SwitchDefaults.colors(checkedThumbColor = colors.onAccent, checkedTrackColor = colors.accent)
                        )
                    }

                    Column {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Độ sắc nét GPU (RCAS)", color = colors.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text(
                                text = "${(settings.upscaleSharpness * 100).toInt()}%",
                                color = colors.accent,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        Slider(
                            value = settings.upscaleSharpness,
                            onValueChange = { viewModel.setUpscaleSharpness(it) },
                            valueRange = 0.2f..1.0f,
                            enabled = effectiveUpscaleMode != UpscaleMode.OFF,
                            colors = SliderDefaults.colors(thumbColor = colors.accent, activeTrackColor = colors.accent)
                        )
                    }
                }
            }
        }

        // CDN Sync & Speedtest
        item {
            Surface(
                color = colors.surface900,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, colors.borderSubtle)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(Icons.Rounded.CloudSync, "Đồng bộ Playlist CDN & Speedtest")
                    OutlinedTextField(
                        value = playlistUrlInput,
                        onValueChange = { playlistUrlInput = it },
                        label = { Text("URL channels.json (GitHub / Cloudflare)", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        singleLine = true,
                        colors = fieldColors(colors),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { viewModel.setPlaylistUrl(playlistUrlInput) },
                            enabled = !isSyncing,
                            colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = if (isSyncing) "Đang tải..." else "Đồng bộ CDN",
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                val exported = viewModel.exportChannelsJsonString()
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("channels.json", exported))
                                viewModel.showToast("Đã sao chép channels.json vào Clipboard")
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Xuất JSON", color = colors.accent, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(onClick = { viewModel.runSpeedtest() }) {
                            Icon(Icons.Rounded.Speed, contentDescription = null, tint = colors.accent, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.size(4.dp))
                            Text("Đo mạng", color = colors.accent, maxLines = 1, softWrap = false)
                        }
                        Text(
                            text = speedtestStatus,
                            color = colors.textSecondary,
                            fontSize = 11.5.sp,
                            modifier = Modifier.weight(1f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Add Custom M3U8 / M3U
        item {
            Surface(
                color = colors.surface900,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, colors.borderSubtle)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader(Icons.Rounded.AddCircleOutline, "Thêm nguồn M3U8 / YouTube / M3U")
                    OutlinedTextField(
                        value = customName,
                        onValueChange = { customName = it },
                        label = { Text("Tên kênh hiển thị") },
                        singleLine = true,
                        colors = fieldColors(colors),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = customUrl,
                        onValueChange = { customUrl = it },
                        label = { Text("URL (.m3u8 hoặc YouTube Live)") },
                        singleLine = true,
                        colors = fieldColors(colors),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = customGroup,
                            onValueChange = { customGroup = it },
                            label = { Text("Nhóm") },
                            singleLine = true,
                            colors = fieldColors(colors),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = customReferer,
                            onValueChange = { customReferer = it },
                            label = { Text("Referer Header") },
                            singleLine = true,
                            colors = fieldColors(colors),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = customUa,
                        onValueChange = { customUa = it },
                        label = { Text("User-Agent Header (tùy chọn)") },
                        singleLine = true,
                        colors = fieldColors(colors),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Gắn nhãn nhà mạng / server cho link sắp thêm:",
                            color = colors.textSecondary,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                "" to "Mọi mạng",
                                "vnpt" to "VNPT",
                                "fpt" to "FPT",
                                "viettel" to "Viettel",
                                "home_lan" to "LAN nhà"
                            ).forEach { (tag, label) ->
                                val selected = customIspTag == tag
                                Surface(
                                    onClick = { customIspTag = tag },
                                    color = if (selected) colors.accent else colors.surface800,
                                    shape = RoundedCornerShape(9.dp),
                                    border = if (selected) null else BorderStroke(1.dp, colors.borderSubtle)
                                ) {
                                    Text(
                                        text = label,
                                        color = if (selected) colors.onAccent else colors.textPrimary,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }

                    Button(
                        onClick = {
                            viewModel.addCustomChannel(customName, customUrl, customGroup, customReferer, customUa, customIspTag)
                            customName = ""
                            customUrl = ""
                            customReferer = ""
                            customUa = ""
                            onChannelAdded()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Thêm vào danh sách & Phát ngay", fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                    }
                    Spacer(Modifier.height(2.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = m3uImportUrl,
                            onValueChange = { m3uImportUrl = it },
                            label = { Text("Link danh sách .m3u") },
                            singleLine = true,
                            colors = fieldColors(colors),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(onClick = {
                            viewModel.importM3uFromUrl(m3uImportUrl, customIspTag)
                            m3uImportUrl = ""
                        }) {
                            Text("Nhập M3U", color = colors.accent, maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }

        // Parental PIN Lock Card
        item {
            Surface(
                color = colors.surface900,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, colors.borderSubtle)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader(Icons.Rounded.Lock, "Bảo vệ Khóa Trẻ em (PIN)")
                    Text(
                        text = "Mã PIN hiện tại: ${settings.parentalPin} • Yêu cầu khi mở kênh đang khóa.",
                        color = colors.textSecondary,
                        fontSize = 12.sp
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = newPinInput,
                            onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) newPinInput = it },
                            label = { Text("Mã PIN mới (4 số)") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            colors = fieldColors(colors),
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                viewModel.updateParentalPin(newPinInput)
                                newPinInput = ""
                            },
                            enabled = newPinInput.length == 4,
                            colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)
                        ) {
                            Text("Đổi PIN", fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }

        // VOD 6-digit Password Lock Card
        item {
            Surface(
                color = colors.surface900,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.40f))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader(Icons.Rounded.Lock, "Bảo mật Kho Phim VOD (Mật khẩu 6 số)")
                    VodPinManagementContent(
                        viewModel = viewModel,
                        vodLockEnabled = settings.vodLockEnabled,
                        vodShowAdultContent = settings.vodShowAdultContent,
                        accent = colors.accent
                    )
                }
            }
        }

        // Diagnostic Console
        item {
            Surface(
                color = colors.surface900,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, colors.borderSubtle)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SectionHeader(Icons.Rounded.Terminal, "Nhật ký Chẩn đoán Media3 & Failover")
                    logs.take(25).forEach { log ->
                        val levelColor = when (log.level) {
                            LogLevel.OK -> colors.success
                            LogLevel.WARN -> colors.warning
                            LogLevel.ERROR -> colors.danger
                            LogLevel.INFO -> colors.textPrimary
                        }
                        Text(
                            text = "[${log.timestamp}] ${log.message}",
                            color = levelColor,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.5.sp
                        )
                    }
                }
            }
        }

        // About Section
        item {
            Surface(
                color = colors.surface900,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, colors.borderSubtle)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(Icons.Rounded.Info, "Về ứng dụng")

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            color = colors.logoTileBg,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, colors.borderSubtle),
                            modifier = Modifier.size(52.dp)
                        ) {
                            Image(
                                painter = painterResource(R.drawable.quangln_brand_logo),
                                contentDescription = "QUANGLN TV",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(12.dp))
                            )
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "QUANGLN TV",
                                color = colors.textPrimary,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 16.sp
                            )
                            Text(
                                text = "Phiên bản ${BuildConfig.VERSION_NAME}",
                                color = colors.accent,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                            Text(
                                text = "Tác giả: Lương Ngọc Quảng",
                                color = colors.textPrimary,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp
                            )
                        }
                    }

                    Surface(
                        color = colors.surface800.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, colors.borderSubtle)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            AboutDetailRow("Tác giả phát triển", "Lương Ngọc Quảng")
                            AboutDetailRow("Nền tảng", "Android Mobile & Tablet")
                            AboutDetailRow("Công nghệ lõi", "Media3 ExoPlayer • Smart Multi-ISP & 50fps Router")
                            Text(
                                text = "Ứng dụng xem truyền hình trực tuyến IPTV tối ưu tốc độ cao, tự động định tuyến đa nhà mạng (VNPT, FPT, Viettel, 5G) và hỗ trợ giao diện Sáng / Tối toàn diện.",
                                color = colors.textSecondary,
                                fontSize = 11.5.sp,
                                lineHeight = 16.sp
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { viewModel.checkForAppUpdates(showNoUpdateToast = true) },
                            enabled = !isCheckingUpdate,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (isCheckingUpdate) "Đang kiểm tra..." else "Kiểm tra cập nhật",
                                color = colors.accent,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        Text(
                            text = "© 2026 Lương Ngọc Quảng • QUANGLN TV",
                            color = colors.textSecondary,
                            fontSize = 11.sp
                        )
                    }

                    updateCheckResult?.let { upd ->
                        if (upd.hasUpdate && upd.downloadUrl.isNotBlank()) {
                            Surface(
                                color = colors.accent.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.45f))
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "Có bản mới v${upd.latestVersionName}",
                                        color = colors.accent,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.5.sp
                                    )
                                    if (upd.releaseNotes.isNotBlank()) {
                                        Text(upd.releaseNotes, color = colors.textSecondary, fontSize = 11.sp)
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
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                    otaDownload.error?.let { err ->
                                        Text(
                                            text = "Lỗi tải OTA: $err",
                                            color = colors.danger,
                                            fontSize = 11.sp
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = {
                                                if (otaDownload.downloadedFilePath != null) {
                                                    viewModel.installDownloadedOtaApk()
                                                } else {
                                                    viewModel.downloadAndInstallOtaUpdate()
                                                }
                                            },
                                            enabled = !otaDownload.isDownloading,
                                            colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text(
                                                text = when {
                                                    otaDownload.downloadedFilePath != null -> "Cài đặt ngay"
                                                    otaDownload.isDownloading -> "Đang tải ${otaDownload.progressPercent}%..."
                                                    else -> "Cập nhật ngay"
                                                },
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 11.5.sp,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                runCatching {
                                                    context.startActivity(
                                                        Intent(Intent.ACTION_VIEW, Uri.parse(upd.downloadUrl))
                                                    )
                                                }
                                            }
                                        ) {
                                            Text("Trình duyệt", color = colors.accent, fontSize = 11.5.sp, maxLines = 1, softWrap = false)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun SectionHeader(icon: ImageVector, title: String) {
    val colors = LocalQuanglnColors.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(color = colors.accent.copy(alpha = 0.16f), shape = RoundedCornerShape(8.dp)) {
            Icon(icon, contentDescription = null, tint = colors.accent, modifier = Modifier.padding(5.dp).size(16.dp))
        }
        Text(
            text = title,
            color = colors.accent,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun AboutDetailRow(label: String, value: String) {
    val colors = LocalQuanglnColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = colors.textSecondary,
            fontSize = 11.5.sp
        )
        Text(
            text = value,
            color = colors.textPrimary,
            fontWeight = FontWeight.SemiBold,
            fontSize = 11.5.sp,
            textAlign = TextAlign.End,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 12.dp)
        )
    }
}

@Composable
private fun fieldColors(colors: QuanglnExtendedColors) = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = colors.accent,
    unfocusedBorderColor = colors.borderSubtle,
    focusedTextColor = colors.textPrimary,
    unfocusedTextColor = colors.textPrimary,
    focusedLabelColor = colors.accent,
    unfocusedLabelColor = colors.textSecondary
)
