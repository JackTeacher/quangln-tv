package com.quangln.tv.ui.mobile

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.quangln.tv.BuildConfig
import com.quangln.tv.core.data.Channel
import com.quangln.tv.core.data.LogLevel
import com.quangln.tv.core.data.M3uParser
import com.quangln.tv.core.data.UpscaleMode
import com.quangln.tv.ui.shared.ProfileAvatarView
import com.quangln.tv.ui.shared.QuanglnViewModel
import com.quangln.tv.ui.theme.LocalQuanglnColors

enum class SettingsPage {
    HUB,
    FAVORITES,
    UTILITIES,
    PROFILE,
    APPEARANCE,
    UPSCALE,
    CHANNEL_SOURCES,
    NETWORK,
    CLOUD_SYNC,
    SECURITY,
    DIAGNOSTICS,
    ABOUT
}

private data class SettingsHubEntry(
    val page: SettingsPage,
    val title: String,
    val summary: String,
    val icon: ImageVector,
    val iconTint: Color,
    val badgeText: String = "",
    val badgeColor: Color = Color.Transparent,
    val keywords: String = ""
)

@Composable
fun MobileSettingsScreen(
    viewModel: QuanglnViewModel,
    onChannelAdded: () -> Unit,
    onWatchChannel: (Channel) -> Unit = {},
    onOpenPlayer: () -> Unit = onChannelAdded,
    initialPageRequest: SettingsPage? = null,
    onConsumeInitialPageRequest: () -> Unit = {}
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val activeProfile by viewModel.activeProfile.collectAsStateWithLifecycle()

    var activePageName by rememberSaveable { mutableStateOf(SettingsPage.HUB.name) }
    val activePage = remember(activePageName) {
        SettingsPage.entries.firstOrNull { it.name == activePageName } ?: SettingsPage.HUB
    }
    val goHub: () -> Unit = { activePageName = SettingsPage.HUB.name }

    LaunchedEffect(initialPageRequest) {
        if (initialPageRequest != null) {
            activePageName = initialPageRequest.name
            onConsumeInitialPageRequest()
        }
    }

    BackHandler(enabled = activePage != SettingsPage.HUB) { goHub() }

    AnimatedContent(
        targetState = activePage,
        transitionSpec = {
            if (targetState == SettingsPage.HUB) {
                (slideInHorizontally(tween(220)) { -it / 4 } + fadeIn(tween(180)))
                    .togetherWith(slideOutHorizontally(tween(220)) { it / 4 } + fadeOut(tween(150)))
            } else {
                (slideInHorizontally(tween(220)) { it / 4 } + fadeIn(tween(180)))
                    .togetherWith(slideOutHorizontally(tween(220)) { -it / 4 } + fadeOut(tween(150)))
            }
        },
        label = "mobile_settings_page"
    ) { page ->
        when (page) {
            SettingsPage.HUB -> SettingsHubPage(
                viewModel = viewModel,
                onOpenPage = { target -> activePageName = target.name }
            )
            SettingsPage.FAVORITES -> MobileFavoritesScreen(
                viewModel = viewModel,
                onWatchChannel = onWatchChannel,
                onBack = goHub
            )
            SettingsPage.UTILITIES -> MobileUtilitiesScreen(
                viewModel = viewModel,
                onOpenPlayer = onOpenPlayer,
                onBack = goHub
            )
            SettingsPage.PROFILE -> SettingsProfilePage(
                viewModel = viewModel,
                settings = settings,
                activeProfile = activeProfile,
                onBack = goHub
            )
            SettingsPage.APPEARANCE -> SettingsAppearancePlayerPage(
                viewModel = viewModel,
                settings = settings,
                onBack = goHub
            )
            SettingsPage.UPSCALE -> SettingsUpscalePage(
                viewModel = viewModel,
                settings = settings,
                onBack = goHub
            )
            SettingsPage.CHANNEL_SOURCES -> SettingsChannelSourcesPage(
                viewModel = viewModel,
                settings = settings,
                onChannelAdded = onChannelAdded,
                onBack = goHub
            )
            SettingsPage.NETWORK -> SettingsNetworkPage(
                viewModel = viewModel,
                settings = settings,
                onBack = goHub
            )
            SettingsPage.CLOUD_SYNC -> SettingsCloudSyncPage(
                viewModel = viewModel,
                settings = settings,
                onBack = goHub
            )
            SettingsPage.SECURITY -> SettingsSecurityPage(
                viewModel = viewModel,
                settings = settings,
                onBack = goHub
            )
            SettingsPage.DIAGNOSTICS -> SettingsDiagnosticsPage(
                viewModel = viewModel,
                onBack = goHub
            )
            SettingsPage.ABOUT -> SettingsAboutPage(
                viewModel = viewModel,
                onBack = goHub
            )
        }
    }
}

@Composable
private fun SettingsHubPage(
    viewModel: QuanglnViewModel,
    onOpenPage: (SettingsPage) -> Unit
) {
    val colors = LocalQuanglnColors.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val activeProfile by viewModel.activeProfile.collectAsStateWithLifecycle()
    val networkProfile by viewModel.networkProfile.collectAsStateWithLifecycle()
    val deviceUpscaleProfile by viewModel.deviceUpscaleProfile.collectAsStateWithLifecycle()
    val updateCheckResult by viewModel.updateCheckResult.collectAsStateWithLifecycle()
    val logs by viewModel.diagnosticLogs.collectAsStateWithLifecycle()
    val recentIds by viewModel.recentChannelIds.collectAsStateWithLifecycle()
    val liveWeather by viewModel.liveWeather.collectAsStateWithLifecycle()
    val sleepRemaining by viewModel.sleepRemainingSeconds.collectAsStateWithLifecycle()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    var searchQuery by rememberSaveable { mutableStateOf("") }

    val effectiveUpscale = if (settings.upscaleMode == UpscaleMode.AUTO) {
        deviceUpscaleProfile.recommendedMode
    } else {
        settings.upscaleMode
    }
    val enabledSources = remember(settings.customChannelSources) {
        settings.customChannelSources.count { it.enabled }
    }
    val visibleCustom = remember(settings.customChannels, settings.customChannelSources) {
        M3uParser.filterVisibleCustomChannels(settings.customChannels, settings.customChannelSources).size
    }
    val hasAdultChannels = remember(settings.customChannelSources, settings.customChannels) {
        settings.customChannelSources.any { it.isAdult18Plus } || settings.customChannels.any { it.isAdult18Plus }
    }
    val errCount = remember(logs) { logs.count { it.level == LogLevel.ERROR } }
    val hasUpdate = updateCheckResult?.hasUpdate == true

    val groups = remember(
        settings,
        activeProfile,
        networkProfile.summaryLabel,
        effectiveUpscale,
        enabledSources,
        visibleCustom,
        hasAdultChannels,
        logs.size,
        errCount,
        hasUpdate,
        recentIds.size,
        liveWeather.tempDisplay,
        sleepRemaining
    ) {
        val quickFeatures = listOf(
            SettingsHubEntry(
                page = SettingsPage.FAVORITES,
                title = "Yêu thích & Cá nhân",
                summary = "${settings.favoriteIds.size} kênh yêu thích • ${recentIds.size} kênh vừa xem",
                icon = Icons.Rounded.Favorite,
                iconTint = Color(0xFFF43F5E),
                badgeText = if (settings.favoriteIds.isNotEmpty()) "${settings.favoriteIds.size}" else "",
                badgeColor = Color(0xFFF43F5E),
                keywords = "yeu thich favorite sao tim vua xem gan day kenh khoa"
            ),
            SettingsHubEntry(
                page = SettingsPage.UTILITIES,
                title = "Trung tâm Tiện ích",
                summary = "${liveWeather.tempDisplay} • ${if (sleepRemaining > 0) "Hẹn ngủ ${(sleepRemaining + 59) / 60}p" else "Thời tiết, Speedtest, DVR, Điều khiển TV"}",
                icon = Icons.Rounded.Bolt,
                iconTint = Color(0xFFF59E0B),
                badgeText = if (sleepRemaining > 0) "${(sleepRemaining + 59) / 60}p" else "",
                badgeColor = colors.warning,
                keywords = "tien ich thoi tiet am lich hen gio ngu sleep timer speedtest do mang dvr ghi hinh chup anh dieu khien tv qr"
            )
        )
        val personal = listOf(
            SettingsHubEntry(
                page = SettingsPage.PROFILE,
                title = "Hồ sơ & Gia đình",
                summary = "${activeProfile.name} • ${settings.profiles.size} hồ sơ${if (settings.seniorMode) " • Chữ to" else ""}",
                icon = Icons.Rounded.Person,
                iconTint = colors.accent,
                keywords = "ho so gia dinh profile tre em nguoi cao tuoi chu to khoi dong"
            ),
            SettingsHubEntry(
                page = SettingsPage.APPEARANCE,
                title = "Giao diện & Trình phát",
                summary = buildString {
                    if (settings.festiveTheme.id != "none") {
                        append(settings.festiveTheme.shortLabel)
                        append(" • ")
                    }
                    append("${settings.themeMode.label} • ${settings.accentTheme.label} • Fail-Fast ${settings.failFastSeconds}s")
                },
                icon = Icons.Rounded.Tune,
                iconTint = Color(0xFF6366F1),
                keywords = "giao dien mau sang toi theme accent le hoi tet 2027 dinh mui giang sinh noel happy new year phao hoa hoa mai hoa dao media3 exoplayer gpu fail fast sleep timer hen gio tat"
            ),
            SettingsHubEntry(
                page = SettingsPage.UPSCALE,
                title = "Nâng cấp hình ảnh GPU",
                summary = "${settings.upscaleMode.label} → ${effectiveUpscale.label} • Nét ${(settings.upscaleSharpness * 100).toInt()}%",
                icon = Icons.Rounded.AutoAwesome,
                iconTint = Color(0xFFF59E0B),
                keywords = "upscale gpu cas fsr rcas sac net hinh anh 4k"
            )
        )
        val connectivity = listOf(
            SettingsHubEntry(
                page = SettingsPage.CHANNEL_SOURCES,
                title = "Quản lý nguồn kênh",
                summary = if (settings.customChannelSources.isNotEmpty()) {
                    "$enabledSources/${settings.customChannelSources.size} nguồn bật • $visibleCustom/${settings.customChannels.size} kênh hiện"
                } else {
                    "${settings.customChannels.size} kênh tự thêm • Nhập Link / File / Kênh lẻ"
                },
                icon = Icons.Rounded.LiveTv,
                iconTint = Color(0xFF06B6D4),
                badgeText = if (hasAdultChannels) "18+" else "",
                badgeColor = Color(0xFFE11D48),
                keywords = "nguon kenh m3u m3u8 json file link kenh le 18+ iptv"
            ),
            SettingsHubEntry(
                page = SettingsPage.NETWORK,
                title = "Mạng, Multi-ISP & DNS",
                summary = "${networkProfile.summaryLabel} • DNS: ${settings.secureDnsMode.label}",
                icon = Icons.Rounded.Router,
                iconTint = Color(0xFF10B981),
                keywords = "mang multi isp vnpt fpt viettel 5g 50hz dns doh cloudflare google cdn speedtest json"
            ),
            SettingsHubEntry(
                page = SettingsPage.CLOUD_SYNC,
                title = "Đồng bộ Đám mây E2EE",
                summary = if (settings.cloudSyncConfig.isLoggedIn) {
                    "Đã kết nối • ${settings.cloudSyncConfig.email}"
                } else {
                    "Chưa đăng nhập • Mã hóa AES-256-GCM"
                },
                icon = Icons.Rounded.CloudDone,
                iconTint = Color(0xFF3B82F6),
                badgeText = if (settings.cloudSyncConfig.isLoggedIn) "Bật" else "",
                badgeColor = colors.success,
                keywords = "cloud sync dam may e2ee google email sdt qr tv dong bo"
            )
        )
        val system = listOf(
            SettingsHubEntry(
                page = SettingsPage.SECURITY,
                title = "Bảo mật, Khóa Trẻ em & 18+",
                summary = "PIN 4 số • VOD: ${if (settings.vodLockEnabled) "Khóa" else "Mở"} • 18+: ${if (settings.vodShowAdultContent) "Hiện" else "Ẩn"}",
                icon = Icons.Rounded.Lock,
                iconTint = Color(0xFFEC4899),
                keywords = "bao mat pin khoa tre em 18+ vod mat khau"
            ),
            SettingsHubEntry(
                page = SettingsPage.DIAGNOSTICS,
                title = "Chẩn đoán & Nhật ký Media3",
                summary = "${logs.size} dòng nhật ký • $errCount lỗi",
                icon = Icons.Rounded.Terminal,
                iconTint = Color(0xFF94A3B8),
                badgeText = if (errCount > 0) "$errCount lỗi" else "",
                badgeColor = colors.danger,
                keywords = "nhat ky log chan doan media3 failover loi debug"
            ),
            SettingsHubEntry(
                page = SettingsPage.ABOUT,
                title = "Về ứng dụng & Cập nhật",
                summary = "Phiên bản ${BuildConfig.VERSION_NAME} • Lương Ngọc Quảng",
                icon = Icons.Rounded.Info,
                iconTint = colors.accent,
                badgeText = if (hasUpdate) "Mới" else "",
                badgeColor = colors.success,
                keywords = "ve ung dung cap nhat ota phien ban tac gia"
            )
        )
        listOf(
            "Yêu thích & Tiện ích" to quickFeatures,
            "Cá nhân & Hiển thị" to personal,
            "Nguồn kênh & Kết nối" to connectivity,
            "Bảo mật & Hệ thống" to system
        )
    }

    val normQuery = remember(searchQuery) { M3uParser.normalizeVietnamese(searchQuery.trim()) }
    val filteredEntries = remember(groups, normQuery) {
        if (normQuery.isBlank()) emptyList()
        else groups.flatMap { it.second }.filter { entry ->
            M3uParser.normalizeVietnamese(entry.title).contains(normQuery) ||
                M3uParser.normalizeVietnamese(entry.summary).contains(normQuery) ||
                entry.keywords.contains(normQuery)
        }
    }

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
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Cài Đặt & Hệ Thống",
                        color = colors.textPrimary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "Chọn từng mục riêng để quản lý gọn gàng và chi tiết",
                        color = colors.textSecondary,
                        fontSize = 12.sp
                    )
                }
            }

            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Tìm cài đặt (Yêu thích, Tiện ích, PIN, 18+, M3U, DNS...)", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = colors.accent, modifier = Modifier.size(18.dp)) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Xóa", tint = colors.textSecondary, modifier = Modifier.size(18.dp))
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.accent,
                        unfocusedBorderColor = colors.borderSubtle,
                        focusedContainerColor = colors.surface900,
                        unfocusedContainerColor = colors.surface900,
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary,
                        focusedPlaceholderColor = colors.textSecondary,
                        unfocusedPlaceholderColor = colors.textSecondary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (normQuery.isBlank()) {
                item {
                    Surface(
                        color = colors.surface900,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, colors.borderSubtle),
                        modifier = Modifier.fillMaxWidth().clickable { onOpenPage(SettingsPage.PROFILE) }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            ProfileAvatarView(
                                avatarId = activeProfile.avatarId,
                                size = 46.dp,
                                isKids = activeProfile.isKids,
                                borderColor = colors.accent,
                                borderWidth = 1.5.dp
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = activeProfile.name,
                                    color = colors.textPrimary,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 15.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${activeProfile.resolvedMode.label} • ${settings.profiles.size} hồ sơ gia đình",
                                    color = colors.textSecondary,
                                    fontSize = 11.5.sp
                                )
                            }
                            OutlinedButton(onClick = { viewModel.reopenProfilePicker() }) {
                                Text("Đổi hồ sơ", color = colors.accent, fontSize = 11.8.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }

                updateCheckResult?.takeIf { it.hasUpdate }?.let { upd ->
                    item {
                        Surface(
                            onClick = { onOpenPage(SettingsPage.ABOUT) },
                            color = colors.accent.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.55f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Rounded.SystemUpdate, contentDescription = null, tint = colors.accent, modifier = Modifier.size(20.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Có bản cập nhật mới v${upd.latestVersionName}",
                                        color = colors.textPrimary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    Text(
                                        text = "Chạm để mở chi tiết & tải về OTA",
                                        color = colors.textSecondary,
                                        fontSize = 11.sp
                                    )
                                }
                                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = colors.accent)
                            }
                        }
                    }
                }

                groups.forEach { (sectionTitle, entries) ->
                    item(key = "sec_$sectionTitle") {
                        SettingsHubGroupCard(
                            title = sectionTitle,
                            entries = entries,
                            onSelect = onOpenPage
                        )
                    }
                }
            } else {
                item(key = "search_results") {
                    if (filteredEntries.isEmpty()) {
                        Surface(
                            color = colors.surface900,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, colors.borderSubtle),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Không tìm thấy mục cài đặt nào khớp \"$searchQuery\".",
                                color = colors.textSecondary,
                                fontSize = 12.5.sp,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    } else {
                        SettingsHubGroupCard(
                            title = "Kết quả tìm kiếm (${filteredEntries.size})",
                            entries = filteredEntries,
                            onSelect = onOpenPage
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsHubGroupCard(
    title: String,
    entries: List<SettingsHubEntry>,
    onSelect: (SettingsPage) -> Unit
) {
    val colors = LocalQuanglnColors.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = title.uppercase(),
            color = colors.textSecondary,
            fontSize = 10.8.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.6.sp,
            modifier = Modifier.padding(start = 4.dp)
        )
        Surface(
            color = colors.surface900,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, colors.borderSubtle),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                entries.forEachIndexed { idx, entry ->
                    if (idx > 0) {
                        HorizontalDivider(
                            color = colors.borderSubtle.copy(alpha = 0.55f),
                            modifier = Modifier.padding(start = 62.dp)
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(entry.page) }
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            color = entry.iconTint.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = entry.icon,
                                    contentDescription = entry.title,
                                    tint = entry.iconTint,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = entry.title,
                                    color = colors.textPrimary,
                                    fontSize = 13.8.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (entry.badgeText.isNotBlank()) {
                                    Surface(
                                        color = entry.badgeColor,
                                        shape = RoundedCornerShape(5.dp)
                                    ) {
                                        Text(
                                            text = entry.badgeText,
                                            color = Color.White,
                                            fontSize = 9.2.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            maxLines = 1,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = entry.summary,
                                color = colors.textSecondary,
                                fontSize = 11.4.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = colors.textSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}
