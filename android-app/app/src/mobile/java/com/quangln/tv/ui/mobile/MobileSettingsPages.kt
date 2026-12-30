package com.quangln.tv.ui.mobile

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.quangln.tv.BuildConfig
import com.quangln.tv.R
import com.quangln.tv.core.data.AccentTheme
import com.quangln.tv.core.data.FestiveTheme
import com.quangln.tv.core.data.FestiveThemeResolver
import com.quangln.tv.core.data.LogLevel
import com.quangln.tv.core.data.M3uParser
import com.quangln.tv.core.data.ProfileMode
import com.quangln.tv.core.data.ThemeMode
import com.quangln.tv.core.data.UpscaleMode
import com.quangln.tv.core.data.UserProfile
import com.quangln.tv.core.data.UserSettings
import com.quangln.tv.core.network.NetworkTransport
import com.quangln.tv.ui.shared.MobileSmartUpdateSettingsCard
import com.quangln.tv.ui.shared.ProfileAvatarView
import com.quangln.tv.ui.shared.QuanglnViewModel
import com.quangln.tv.ui.shared.festiveIconFor
import com.quangln.tv.ui.theme.AmberAccent
import com.quangln.tv.ui.theme.CrimsonAccent
import com.quangln.tv.ui.theme.CyanAccent
import com.quangln.tv.ui.theme.EmeraldAccent
import com.quangln.tv.ui.theme.IndigoAccent
import com.quangln.tv.ui.theme.LocalQuanglnColors
import com.quangln.tv.ui.theme.QuanglnExtendedColors
import com.quangln.tv.ui.theme.VioletAccent

@Composable
internal fun SettingsDetailPageScaffold(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    trailing: (@Composable () -> Unit)? = null,
    content: LazyListScope.() -> Unit
) {
    val colors = LocalQuanglnColors.current
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background950)
    ) {
        Surface(
            color = colors.surface900.copy(alpha = 0.96f),
            border = BorderStroke(1.dp, colors.borderSubtle.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    onClick = onBack,
                    color = colors.surface800,
                    shape = CircleShape,
                    border = BorderStroke(1.dp, colors.borderSubtle),
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Quay lại Cài đặt",
                            tint = colors.textPrimary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        color = colors.textPrimary,
                        fontSize = 16.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        color = colors.textSecondary,
                        fontSize = 11.2.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (trailing != null) {
                    trailing()
                }
            }
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            LazyColumn(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .widthIn(max = 860.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 148.dp + navBarBottom),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                content = content
            )
        }
    }
}

@Composable
internal fun SettingsSectionCard(
    icon: ImageVector,
    title: String,
    borderColor: Color? = null,
    content: @Composable () -> Unit
) {
    val colors = LocalQuanglnColors.current
    Surface(
        color = colors.surface900,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, borderColor ?: colors.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(color = colors.accent.copy(alpha = 0.16f), shape = RoundedCornerShape(8.dp)) {
                    Icon(icon, contentDescription = null, tint = colors.accent, modifier = Modifier.padding(5.dp).size(16.dp))
                }
                Text(
                    text = title,
                    color = colors.accent,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.8.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            content()
        }
    }
}

@Composable
internal fun SettingsMetricChip(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val colors = LocalQuanglnColors.current
    Surface(
        color = colors.surface900,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, colors.borderSubtle),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                color = accent,
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1
            )
            Text(
                text = label,
                color = colors.textSecondary,
                fontSize = 10.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = LocalQuanglnColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, color = colors.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            Text(subtitle, color = colors.textSecondary, fontSize = 11.sp, lineHeight = 15.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedTrackColor = colors.accent, checkedThumbColor = colors.onAccent)
        )
    }
}

@Composable
internal fun SettingsProfilePage(
    viewModel: QuanglnViewModel,
    settings: UserSettings,
    activeProfile: UserProfile,
    onBack: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    val isDeviceLocked = settings.lockedProfileId.isNotBlank()

    SettingsDetailPageScaffold(
        title = "Hồ sơ & Gia đình",
        subtitle = "${settings.profiles.size} hồ sơ • Chế độ hiện tại: ${activeProfile.resolvedMode.label}",
        onBack = onBack
    ) {
        item {
            SettingsSectionCard(Icons.Rounded.Person, "Hồ sơ đang sử dụng") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ProfileAvatarView(
                        avatarId = activeProfile.avatarId,
                        size = 54.dp,
                        isKids = activeProfile.isKids,
                        borderColor = colors.accent,
                        borderWidth = 2.dp
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = activeProfile.name,
                            color = colors.textPrimary,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 16.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Surface(color = colors.accent.copy(alpha = 0.16f), shape = RoundedCornerShape(6.dp)) {
                                Text(
                                    text = activeProfile.resolvedMode.label,
                                    color = colors.accent,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            if (isDeviceLocked) {
                                Surface(color = colors.warning.copy(alpha = 0.18f), shape = RoundedCornerShape(6.dp)) {
                                    Text(
                                        text = "Đã khóa thiết bị",
                                        color = colors.warning,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                    OutlinedButton(onClick = { viewModel.reopenProfilePicker() }) {
                        Text("Đổi hồ sơ", color = colors.accent, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SettingsMetricChip("Yêu thích", "${activeProfile.favoriteIds.size}", colors.accent, Modifier.weight(1f))
                    SettingsMetricChip("Vừa xem", "${activeProfile.recentChannelIds.size}", colors.success, Modifier.weight(1f))
                    SettingsMetricChip("Kệ ghim", "${activeProfile.vodPinnedShelves.size}", colors.warning, Modifier.weight(1f))
                }
            }
        }

        item {
            SettingsSectionCard(Icons.Rounded.Group, "Thành viên gia đình (${settings.profiles.size})") {
                settings.profiles.forEachIndexed { idx, prof ->
                    val isCurrent = prof.id == activeProfile.id
                    if (idx > 0) HorizontalDivider(color = colors.borderSubtle.copy(alpha = 0.6f))
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ProfileAvatarView(
                            avatarId = prof.avatarId,
                            size = 38.dp,
                            isKids = prof.resolvedMode == ProfileMode.KIDS,
                            borderColor = if (isCurrent) colors.accent else colors.borderSubtle,
                            borderWidth = if (isCurrent) 1.5.dp else 1.dp
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = prof.name,
                                color = colors.textPrimary,
                                fontWeight = if (isCurrent) FontWeight.ExtraBold else FontWeight.SemiBold,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${prof.resolvedMode.label} • ${prof.favoriteIds.size} yêu thích • ${prof.vodWatchHistory.size} phim đã xem",
                                color = colors.textSecondary,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (isCurrent) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = "Đang dùng", tint = colors.accent, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        item {
            SettingsSectionCard(Icons.Rounded.Tune, "Khởi động & Trợ năng") {
                SettingsSwitchRow(
                    title = "Hỏi chọn người dùng khi mở app",
                    subtitle = "Hiển thị màn hình Chọn hồ sơ mỗi lần khởi động ứng dụng",
                    checked = settings.askProfileOnLaunch,
                    onCheckedChange = { viewModel.setAskProfileOnLaunch(it) }
                )
                HorizontalDivider(color = colors.borderSubtle.copy(alpha = 0.55f))
                SettingsSwitchRow(
                    title = "Chế độ Người cao tuổi (Chữ to)",
                    subtitle = "Tăng cỡ chữ, ẩn thông số ms/bitrate, ưu tiên nhóm Quốc gia & Địa phương",
                    checked = settings.seniorMode,
                    onCheckedChange = { viewModel.setSeniorMode(it) }
                )
            }
        }
    }
}

@Composable
internal fun SettingsAppearancePlayerPage(
    viewModel: QuanglnViewModel,
    settings: UserSettings,
    onBack: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    val sleepRemaining by viewModel.sleepRemainingSeconds.collectAsStateWithLifecycle()

    SettingsDetailPageScaffold(
        title = "Giao diện & Trình phát",
        subtitle = buildString {
            if (settings.festiveTheme != FestiveTheme.NONE) {
                append(settings.festiveTheme.shortLabel)
                append(" • ")
            }
            append("${settings.themeMode.label} • ${settings.accentTheme.label} • Fail-Fast ${settings.failFastSeconds}s")
        },
        onBack = onBack
    ) {
        item {
            FestiveThemeSelectorCard(
                selectedTheme = settings.festiveTheme,
                onSelect = { viewModel.setFestiveTheme(it) }
            )
        }
        item {
            SettingsSectionCard(Icons.Rounded.DarkMode, "Chế độ giao diện & Màu nhấn") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Chế độ Sáng / Tối", color = colors.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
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

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Màu nhấn giao diện", color = colors.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    AccentTheme.entries.chunked(2).forEach { pair ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            pair.forEach { theme ->
                                val selected = settings.accentTheme == theme
                                val (dotPrimary, dotSecondary) = when (theme) {
                                    AccentTheme.CYAN -> CyanAccent to IndigoAccent
                                    AccentTheme.INDIGO -> Color(0xFF818CF8) to Color(0xFF38BDF8)
                                    AccentTheme.EMERALD -> EmeraldAccent to Color(0xFF06B6D4)
                                    AccentTheme.AMBER -> AmberAccent to Color(0xFFF97316)
                                    AccentTheme.CRIMSON -> CrimsonAccent to Color(0xFFF59E0B)
                                    AccentTheme.VIOLET -> VioletAccent to Color(0xFFEC4899)
                                }
                                Surface(
                                    onClick = { viewModel.setAccentTheme(theme) },
                                    color = if (selected) colors.accent.copy(alpha = 0.20f) else colors.surface800,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, if (selected) colors.accent else colors.borderSubtle.copy(alpha = 0.5f)),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(horizontalArrangement = Arrangement.spacedBy((-4).dp)) {
                                            Box(Modifier.size(12.dp).background(dotPrimary, CircleShape))
                                            Box(Modifier.size(12.dp).background(dotSecondary, CircleShape))
                                        }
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

                Surface(
                    color = colors.accent.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = buildString {
                            append("Đang áp dụng: ")
                            if (settings.festiveTheme != FestiveTheme.NONE) {
                                append("Lễ hội ")
                                append(settings.festiveTheme.shortLabel)
                                append(" • ")
                            }
                            append("${settings.themeMode.label} • Màu ${settings.accentTheme.label}")
                        },
                        color = colors.accent,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
        }

        item {
            SettingsSectionCard(Icons.Rounded.Tune, "Lõi phát Media3 ExoPlayer") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Ngưỡng Fail-Fast Timeout", color = colors.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Text("${settings.failFastSeconds} giây", color = colors.accent, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                    Slider(
                        value = settings.failFastSeconds.toFloat(),
                        onValueChange = { viewModel.setFailFastSeconds(it.toInt()) },
                        valueRange = 2f..10f,
                        steps = 7,
                        colors = SliderDefaults.colors(thumbColor = colors.accent, activeTrackColor = colors.accent)
                    )
                    Text(
                        text = "Khuyên dùng: 3–4s cho Wi-Fi ổn định • 6–8s cho 4G/5G yếu để tránh chuyển nguồn quá sớm.",
                        color = colors.textSecondary,
                        fontSize = 11.sp
                    )
                }
                HorizontalDivider(color = colors.borderSubtle.copy(alpha = 0.55f))
                SettingsSwitchRow(
                    title = "Giải mã phần cứng (Hardware GPU)",
                    subtitle = "Tối ưu phát 4K60 mượt và tiết kiệm pin hơn giải mã CPU",
                    checked = settings.hardwareDecode,
                    onCheckedChange = { viewModel.setHardwareDecode(it) }
                )
                HorizontalDivider(color = colors.borderSubtle.copy(alpha = 0.55f))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Hẹn giờ tắt tự động (Sleep Timer)", color = colors.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        if (sleepRemaining > 0) {
                            val mins = sleepRemaining / 60
                            val secs = sleepRemaining % 60
                            Text(
                                text = "Còn %d:%02d".format(mins, secs),
                                color = colors.warning,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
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
            }
        }
    }
}

@Composable
internal fun SettingsUpscalePage(
    viewModel: QuanglnViewModel,
    settings: UserSettings,
    onBack: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    val deviceUpscaleProfile by viewModel.deviceUpscaleProfile.collectAsStateWithLifecycle()
    val effectiveUpscaleMode = if (settings.upscaleMode == UpscaleMode.AUTO) {
        deviceUpscaleProfile.recommendedMode
    } else {
        settings.upscaleMode
    }

    SettingsDetailPageScaffold(
        title = "Nâng cấp hình ảnh GPU",
        subtitle = "Đang áp dụng: ${effectiveUpscaleMode.label} • Độ nét ${(settings.upscaleSharpness * 100).toInt()}%",
        onBack = onBack
    ) {
        item {
            SettingsSectionCard(Icons.Rounded.AutoAwesome, "Phần cứng GPU & Chế độ Upscale") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = deviceUpscaleProfile.summaryLine,
                            color = colors.accent,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.5.sp,
                            maxLines = 2,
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
                    fontSize = 11.2.sp
                )
            }
        }

        item {
            SettingsSectionCard(Icons.Rounded.Tune, "Tinh chỉnh độ sắc nét & hiệu năng") {
                SettingsSwitchRow(
                    title = "Tự bỏ qua kênh đã đạt chuẩn nét",
                    subtitle = "Bỏ qua shader khi kênh đã đạt 1080p (CAS/FSR) hoặc 4K (FSR 4K) để tiết kiệm pin",
                    checked = settings.upscaleAuto720pOnly,
                    onCheckedChange = { viewModel.setUpscaleAuto720pOnly(it) }
                )
                HorizontalDivider(color = colors.borderSubtle.copy(alpha = 0.55f))
                Column {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Độ sắc nét GPU (RCAS)", color = colors.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Text("${(settings.upscaleSharpness * 100).toInt()}%", color = colors.accent, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                    Slider(
                        value = settings.upscaleSharpness,
                        onValueChange = { viewModel.setUpscaleSharpness(it) },
                        valueRange = 0.2f..1.0f,
                        enabled = effectiveUpscaleMode != UpscaleMode.OFF,
                        colors = SliderDefaults.colors(thumbColor = colors.accent, activeTrackColor = colors.accent)
                    )
                    Text(
                        text = "Mức 55%–70% cho độ nét tự nhiên. Nếu máy nóng hoặc giật khung hình khi xem lâu, hãy chọn CAS hoặc Tắt.",
                        color = colors.textSecondary,
                        fontSize = 11.sp
                    )
                }
            }
        }
    }
}

@Composable
internal fun SettingsChannelSourcesPage(
    viewModel: QuanglnViewModel,
    settings: UserSettings,
    onChannelAdded: () -> Unit,
    onBack: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    val enabledCount = remember(settings.customChannelSources) {
        settings.customChannelSources.count { it.enabled }
    }
    val visibleCount = remember(settings.customChannels, settings.customChannelSources) {
        M3uParser.filterVisibleCustomChannels(settings.customChannels, settings.customChannelSources).size
    }

    SettingsDetailPageScaffold(
        title = "Quản lý nguồn kênh",
        subtitle = "Nhập Link / File M3U / Kênh lẻ & gắn nhãn 18+",
        onBack = onBack
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SettingsMetricChip(
                    label = "Nguồn bật",
                    value = "$enabledCount/${settings.customChannelSources.size}",
                    accent = colors.accent,
                    modifier = Modifier.weight(1f)
                )
                SettingsMetricChip(
                    label = "Kênh hiện",
                    value = "$visibleCount/${settings.customChannels.size}",
                    accent = colors.success,
                    modifier = Modifier.weight(1f)
                )
                SettingsMetricChip(
                    label = "Chế độ 18+",
                    value = if (settings.vodShowAdultContent) "Hiện" else "Ẩn",
                    accent = if (settings.vodShowAdultContent) Color(0xFFE11D48) else colors.textSecondary,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        item {
            MobileChannelSourceManagerCard(
                viewModel = viewModel,
                settings = settings,
                onChannelAdded = onChannelAdded
            )
        }
    }
}

@Composable
internal fun SettingsNetworkPage(
    viewModel: QuanglnViewModel,
    settings: UserSettings,
    onBack: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    val context = LocalContext.current
    val networkProfile by viewModel.networkProfile.collectAsStateWithLifecycle()
    val speedtestStatus by viewModel.speedtestStatus.collectAsStateWithLifecycle()
    val isSyncing by viewModel.isSyncing.collectAsStateWithLifecycle()
    var playlistUrlInput by remember(settings.playlistUrl) { mutableStateOf(settings.playlistUrl) }

    SettingsDetailPageScaffold(
        title = "Mạng, Multi-ISP & DNS",
        subtitle = "${networkProfile.summaryLabel} • DNS: ${settings.secureDnsMode.label}",
        onBack = onBack
    ) {
        item {
            SettingsSectionCard(Icons.Rounded.Router, "Smart Multi-ISP & 50fps Router") {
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
                HorizontalDivider(color = colors.borderSubtle.copy(alpha = 0.55f))
                SettingsSwitchRow(
                    title = "Định tuyến thông minh đa mạng",
                    subtitle = "Tự học độ ổn định (VNPT/FPT/Viettel/5G), tránh nguồn nghẽn & Happy Eyeballs",
                    checked = settings.smartRouterEnabled,
                    onCheckedChange = { viewModel.setSmartRouterEnabled(it) }
                )
                SettingsSwitchRow(
                    title = "Tự khớp tần số quét 50Hz/100Hz",
                    subtitle = "Chuyển màn hình sang 50Hz/100Hz khi xem kênh thể thao/VTV 50fps mượt hơn",
                    checked = settings.autoFrameRate50Hz,
                    onCheckedChange = { viewModel.setAutoFrameRate50Hz(it) }
                )
                SettingsSwitchRow(
                    title = "Tiết kiệm data 5G",
                    subtitle = "Giới hạn 720p (~3.5 Mbps) khi xem bằng mạng di động 4G/5G",
                    checked = settings.dataSaverOn5g,
                    onCheckedChange = { viewModel.setDataSaverOn5g(it) }
                )
                SettingsSwitchRow(
                    title = "Đẩy kênh lỗi xuống cuối danh sách",
                    subtitle = "Tự đưa kênh mất tín hiệu xuống cuối khi duyệt hoặc quét kênh",
                    checked = settings.demoteDeadChannels,
                    onCheckedChange = { viewModel.setDemoteDeadChannels(it) }
                )
            }
        }

        item {
            MobileSecureDnsCard(
                currentMode = settings.secureDnsMode,
                onSelectMode = { viewModel.setSecureDnsMode(it) }
            )
        }

        item {
            SettingsSectionCard(Icons.Rounded.CloudSync, "Đồng bộ Playlist CDN & Speedtest") {
                OutlinedTextField(
                    value = playlistUrlInput,
                    onValueChange = { playlistUrlInput = it },
                    label = { Text("URL channels.json (GitHub / Cloudflare)", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    singleLine = true,
                    colors = settingsFieldColors(colors),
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
}

@Composable
internal fun SettingsCloudSyncPage(
    viewModel: QuanglnViewModel,
    settings: UserSettings,
    onBack: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    val cfg = settings.cloudSyncConfig

    SettingsDetailPageScaffold(
        title = "Đồng bộ Đám mây E2EE",
        subtitle = if (cfg.isLoggedIn) "Đã kết nối: ${cfg.email}" else "Mã hóa AES-256-GCM • 100% miễn phí",
        onBack = onBack
    ) {
        item {
            MobileCloudSyncCard(
                viewModel = viewModel,
                settings = settings
            )
        }
        item {
            SettingsSectionCard(Icons.Rounded.Security, "Dữ liệu được mã hóa & đồng bộ") {
                val itemsList = listOf(
                    "Hồ sơ gia đình & cấu hình Trẻ em",
                    "Kênh yêu thích & lịch sử xem gần đây",
                    "Nguồn kênh M3U / File & nhãn 18+",
                    "Nguồn Kho Phim VOD & kệ đã ghim",
                    "Lịch sử xem tiếp (tiến độ từng tập/giây)",
                    "Cấu hình DNS bảo mật (DoH)"
                )
                itemsList.forEach { label ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = colors.success, modifier = Modifier.size(15.dp))
                        Text(label, color = colors.textPrimary, fontSize = 12.2.sp)
                    }
                }
                Text(
                    text = "Mọi dữ liệu được mã hóa đầu-cuối (AES-256-GCM) ngay trên thiết bị trước khi gửi lên máy chủ.",
                    color = colors.textSecondary,
                    fontSize = 11.sp
                )
            }
        }
    }
}

@Composable
internal fun SettingsSecurityPage(
    viewModel: QuanglnViewModel,
    settings: UserSettings,
    onBack: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    var newPinInput by remember { mutableStateOf("") }

    SettingsDetailPageScaffold(
        title = "Bảo mật, Khóa Trẻ em & 18+",
        subtitle = "PIN 4 số • Mật khẩu Kho Phim 6 số • Bảo vệ nội dung",
        onBack = onBack
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SettingsMetricChip("Kênh khóa", "${settings.lockedChannelIds.size}", colors.warning, Modifier.weight(1f))
                SettingsMetricChip("Khóa VOD", if (settings.vodLockEnabled) "Bật" else "Tắt", colors.accent, Modifier.weight(1f))
                SettingsMetricChip(
                    "Nội dung 18+",
                    if (settings.vodShowAdultContent) "Hiện" else "Ẩn",
                    if (settings.vodShowAdultContent) Color(0xFFE11D48) else colors.success,
                    Modifier.weight(1f)
                )
            }
        }
        item {
            SettingsSectionCard(Icons.Rounded.Lock, "Bảo vệ Khóa Trẻ em (PIN 4 số)") {
                Text(
                    text = "Mã PIN hiện tại: ${settings.parentalPin} • Yêu cầu khi mở ${settings.lockedChannelIds.size} kênh đang khóa hoặc thoát Hồ sơ Trẻ em.",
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
                        colors = settingsFieldColors(colors),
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
        item {
            SettingsSectionCard(
                icon = Icons.Rounded.Security,
                title = "Bảo mật Kho Phim VOD & 18+ (Mật khẩu 6 số)",
                borderColor = colors.accent.copy(alpha = 0.40f)
            ) {
                VodPinManagementContent(
                    viewModel = viewModel,
                    vodLockEnabled = settings.vodLockEnabled,
                    vodShowAdultContent = settings.vodShowAdultContent,
                    accent = colors.accent
                )
            }
        }
    }
}

@Composable
internal fun SettingsDiagnosticsPage(
    viewModel: QuanglnViewModel,
    onBack: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    val context = LocalContext.current
    val logs by viewModel.diagnosticLogs.collectAsStateWithLifecycle()
    var levelFilter by remember { mutableStateOf<LogLevel?>(null) }

    val okCount = remember(logs) { logs.count { it.level == LogLevel.OK } }
    val warnCount = remember(logs) { logs.count { it.level == LogLevel.WARN } }
    val errCount = remember(logs) { logs.count { it.level == LogLevel.ERROR } }
    val filteredLogs = remember(logs, levelFilter) {
        val base = if (levelFilter == null) logs else logs.filter { it.level == levelFilter }
        base.take(80)
    }

    SettingsDetailPageScaffold(
        title = "Chẩn đoán & Nhật ký Media3",
        subtitle = "${logs.size} dòng nhật ký • $errCount lỗi • $warnCount cảnh báo",
        onBack = onBack,
        trailing = {
            OutlinedButton(
                onClick = {
                    val dump = filteredLogs.joinToString("\n") { "[${it.timestamp}] [${it.level}] ${it.message}" }
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("quangln_logs", dump))
                    viewModel.showToast("Đã sao chép ${filteredLogs.size} dòng nhật ký")
                },
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Icon(Icons.Rounded.ContentCopy, contentDescription = null, tint = colors.accent, modifier = Modifier.size(14.dp))
                Spacer(Modifier.size(4.dp))
                Text("Chép", color = colors.accent, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
            }
        }
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SettingsMetricChip("OK", "$okCount", colors.success, Modifier.weight(1f))
                SettingsMetricChip("Cảnh báo", "$warnCount", colors.warning, Modifier.weight(1f))
                SettingsMetricChip("Lỗi", "$errCount", colors.danger, Modifier.weight(1f))
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val filters = listOf(null to "Tất cả (${logs.size})", LogLevel.OK to "OK ($okCount)", LogLevel.WARN to "Cảnh báo ($warnCount)", LogLevel.ERROR to "Lỗi ($errCount)", LogLevel.INFO to "Info")
                filters.forEach { (lv, lbl) ->
                    val selected = levelFilter == lv
                    Surface(
                        onClick = { levelFilter = lv },
                        color = if (selected) colors.accent else colors.surface900,
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, if (selected) colors.accent else colors.borderSubtle)
                    ) {
                        Text(
                            text = lbl,
                            color = if (selected) colors.onAccent else colors.textPrimary,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }
        item {
            SettingsSectionCard(Icons.Rounded.Terminal, "Nhật ký gần nhất (${filteredLogs.size})") {
                if (filteredLogs.isEmpty()) {
                    Text("Không có dòng nhật ký phù hợp bộ lọc.", color = colors.textSecondary, fontSize = 12.sp)
                }
            }
        }
        items(filteredLogs, key = { it.id }) { log ->
            val levelColor = when (log.level) {
                LogLevel.OK -> colors.success
                LogLevel.WARN -> colors.warning
                LogLevel.ERROR -> colors.danger
                LogLevel.INFO -> colors.textPrimary
            }
            Surface(
                color = colors.surface900,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, colors.borderSubtle.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "[${log.timestamp}] ${log.message}",
                    color = levelColor,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.6.sp,
                    lineHeight = 14.5.sp,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                )
            }
        }
    }
}

@Composable
internal fun SettingsAboutPage(
    viewModel: QuanglnViewModel,
    onBack: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    val context = LocalContext.current
    val updateCheckResult by viewModel.updateCheckResult.collectAsStateWithLifecycle()
    val isCheckingUpdate by viewModel.isCheckingUpdate.collectAsStateWithLifecycle()
    val otaDownload by viewModel.otaDownloadState.collectAsStateWithLifecycle()

    SettingsDetailPageScaffold(
        title = "Về ứng dụng & Cập nhật",
        subtitle = "QUANGLN TV • Phiên bản ${BuildConfig.VERSION_NAME}",
        onBack = onBack
    ) {
        item {
            SettingsSectionCard(Icons.Rounded.Info, "Thông tin ứng dụng") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        color = colors.logoTileBg,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, colors.borderSubtle),
                        modifier = Modifier.size(56.dp)
                    ) {
                        Image(
                            painter = painterResource(R.drawable.quangln_brand_logo),
                            contentDescription = "QUANGLN TV",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp))
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("QUANGLN TV", color = colors.textPrimary, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
                        Text("Phiên bản ${BuildConfig.VERSION_NAME}", color = colors.accent, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                        Text("Tác giả: Lương Ngọc Quảng", color = colors.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    }
                }

                Surface(
                    color = colors.surface800.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, colors.borderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SettingsDetailRow("Phiên bản", BuildConfig.VERSION_NAME)
                        SettingsDetailRow("Mã bản dựng", "${BuildConfig.VERSION_CODE}")
                        SettingsDetailRow("Nền tảng", "Android Mobile & Tablet")
                        SettingsDetailRow("Hệ điều hành", "Android API ${Build.VERSION.SDK_INT}")
                        SettingsDetailRow("Công nghệ lõi", "Media3 ExoPlayer • Multi-ISP Router")
                        Text(
                            text = "Ứng dụng xem truyền hình IPTV & VOD tối ưu tốc độ cao, tự động định tuyến đa nhà mạng (VNPT, FPT, Viettel, 5G) và hỗ trợ giao diện Sáng / Tối toàn diện.",
                            color = colors.textSecondary,
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp
                        )
                    }
                }

                OutlinedButton(
                    onClick = { viewModel.checkForAppUpdates(showNoUpdateToast = true) },
                    enabled = !isCheckingUpdate,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (isCheckingUpdate) "Đang kiểm tra..." else "Kiểm tra cập nhật OTA",
                        color = colors.accent,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                updateCheckResult?.let { upd ->
                    if (upd.hasUpdate && upd.downloadUrl.isNotBlank()) {
                        MobileSmartUpdateSettingsCard(
                            update = upd,
                            fallbackCurrentVersion = BuildConfig.VERSION_NAME,
                            otaDownload = otaDownload,
                            onDownload = { viewModel.downloadAndInstallOtaUpdate() },
                            onInstall = { viewModel.installDownloadedOtaApk() },
                            onOpenBrowser = {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(upd.downloadUrl)))
                                }
                            },
                            onOpenFullDetails = { viewModel.reopenUpdatePrompt() }
                        )
                    }
                }

                Text(
                    text = "© 2026 Lương Ngọc Quảng • QUANGLN TV",
                    color = colors.textSecondary,
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun SettingsDetailRow(label: String, value: String) {
    val colors = LocalQuanglnColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = colors.textSecondary, fontSize = 11.5.sp)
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
private fun FestiveThemeSelectorCard(
    selectedTheme: FestiveTheme,
    onSelect: (FestiveTheme) -> Unit
) {
    val colors = LocalQuanglnColors.current
    val resolvedAuto = remember { FestiveThemeResolver.resolveToday(FestiveTheme.AUTO) }
    val festiveCards = listOf(
        Triple(FestiveTheme.NEW_YEAR_2027, Color(0xFF0D1226), Color(0xFFFACC15) to Color(0xFF38BDF8)),
        Triple(FestiveTheme.TET_2027, Color(0xFF3E0A10), Color(0xFFFBBF24) to Color(0xFFFB7185)),
        Triple(FestiveTheme.CHRISTMAS, Color(0xFF0B291E), Color(0xFFEF4444) to Color(0xFF34D399))
    )

    SettingsSectionCard(Icons.Rounded.Celebration, "Giao diện Lễ hội & Năm mới 2027") {
        Text(
            text = "Đổi toàn bộ bảng màu, banner đếm ngược & hiệu ứng động trên Trang chủ, Màn hình chờ (tắt tự động khi xem TV toàn màn hình).",
            color = colors.textSecondary,
            fontSize = 11.5.sp,
            lineHeight = 16.sp
        )

        festiveCards.forEach { (theme, previewBg, dots) ->
            val selected = selectedTheme == theme
            Surface(
                onClick = { onSelect(theme) },
                color = if (selected) dots.first.copy(alpha = 0.16f) else colors.surface800,
                shape = RoundedCornerShape(13.dp),
                border = BorderStroke(
                    width = if (selected) 1.5.dp else 1.dp,
                    color = if (selected) dots.first else colors.borderSubtle.copy(alpha = 0.6f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .background(previewBg, RoundedCornerShape(11.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = festiveIconFor(theme),
                            contentDescription = theme.label,
                            tint = dots.first,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = theme.label,
                                color = if (selected) colors.textPrimary else colors.textPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Surface(
                                color = dots.first.copy(alpha = 0.22f),
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Text(
                                    text = theme.badgeText,
                                    color = if (colors.isDark) dots.first else colors.textPrimary,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.5.dp)
                                )
                            }
                        }
                        Text(
                            text = theme.subtitle,
                            color = colors.textSecondary,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy((-4).dp)) {
                        Box(Modifier.size(11.dp).background(dots.first, CircleShape))
                        Box(Modifier.size(11.dp).background(dots.second, CircleShape))
                    }
                    if (selected) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Đang chọn",
                            tint = dots.first,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(FestiveTheme.AUTO, FestiveTheme.NONE).forEach { mode ->
                val selected = selectedTheme == mode
                Surface(
                    onClick = { onSelect(mode) },
                    color = if (selected) colors.accent.copy(alpha = 0.20f) else colors.surface800,
                    shape = RoundedCornerShape(11.dp),
                    border = BorderStroke(
                        1.dp,
                        if (selected) colors.accent else colors.borderSubtle.copy(alpha = 0.55f)
                    ),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = if (mode == FestiveTheme.AUTO) "Tự động theo lịch" else "Mặc định",
                            color = if (selected) colors.accent else colors.textPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (mode == FestiveTheme.AUTO) {
                                "Hôm nay: ${resolvedAuto.shortLabel}"
                            } else {
                                "Tắt hiệu ứng lễ hội"
                            },
                            color = colors.textSecondary,
                            fontSize = 10.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun settingsFieldColors(colors: QuanglnExtendedColors) = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = colors.accent,
    unfocusedBorderColor = colors.borderSubtle,
    focusedTextColor = colors.textPrimary,
    unfocusedTextColor = colors.textPrimary,
    focusedLabelColor = colors.accent,
    unfocusedLabelColor = colors.textSecondary
)
