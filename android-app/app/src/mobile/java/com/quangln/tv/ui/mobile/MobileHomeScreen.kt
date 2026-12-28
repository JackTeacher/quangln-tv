package com.quangln.tv.ui.mobile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.quangln.tv.R
import com.quangln.tv.core.data.Channel
import com.quangln.tv.core.data.M3uParser
import com.quangln.tv.core.data.ProfileMode
import com.quangln.tv.core.data.UserProfile
import com.quangln.tv.ui.shared.ChannelLogoBadge
import com.quangln.tv.ui.shared.ChannelQualityBadge
import com.quangln.tv.ui.shared.LivePulseDot
import com.quangln.tv.ui.shared.LunarCalendarUtil
import com.quangln.tv.ui.shared.ProfileAvatarView
import com.quangln.tv.ui.shared.QuanglnViewModel
import com.quangln.tv.ui.shared.iconForGroup
import com.quangln.tv.ui.theme.LocalQuanglnColors
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MobileHomeScreen(
    viewModel: QuanglnViewModel,
    onWatchChannel: (Channel) -> Unit,
    onOpenCategory: (String) -> Unit,
    onOpenLiveSearch: () -> Unit,
    onOpenFavorites: () -> Unit,
    onOpenUtilities: () -> Unit,
    onOpenFootball: () -> Unit = {},
    onOpenVod: () -> Unit = {}
) {
    val colors = LocalQuanglnColors.current
    val isCompactWidth = LocalConfiguration.current.screenWidthDp < 520
    val allChannels by viewModel.allChannels.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val activeProfile by viewModel.activeProfile.collectAsStateWithLifecycle()
    val recentIds by viewModel.recentChannelIds.collectAsStateWithLifecycle()
    val uiState by viewModel.coordinator.uiState.collectAsStateWithLifecycle()
    val liveWeather by viewModel.liveWeather.collectAsStateWithLifecycle()
    val sleepRemaining by viewModel.sleepRemainingSeconds.collectAsStateWithLifecycle()
    val lunar = remember { LunarCalendarUtil.getTodayLunar() }

    val greeting = remember {
        when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
            in 5..10 -> "Chào buổi sáng"
            in 11..13 -> "Chào buổi trưa"
            in 14..17 -> "Chào buổi chiều"
            else -> "Chào buổi tối"
        }
    }

    var homeQuery by rememberSaveable { mutableStateOf("") }
    val searchMatches = remember(allChannels, homeQuery) {
        val norm = M3uParser.normalizeVietnamese(homeQuery.trim())
        if (norm.isBlank()) {
            emptyList()
        } else {
            allChannels.filter { ch ->
                M3uParser.normalizeVietnamese(ch.name).contains(norm) ||
                    M3uParser.normalizeVietnamese(ch.group).contains(norm) ||
                    M3uParser.normalizeVietnamese(ch.id).contains(norm)
            }.take(18)
        }
    }

    val quickZapChannels = remember(allChannels) {
        val preferred = listOf("vtv1", "vtv2", "vtv3", "vtv5", "htv7", "htv9", "thvl1", "hanoi1")
        val picked = preferred.mapNotNull { id -> allChannels.firstOrNull { it.id == id } }
        (picked + allChannels).distinctBy { it.id }.take(8)
    }
    var heroOffset by rememberSaveable { mutableIntStateOf(0) }
    val activeSlot = uiState.slotStates.firstOrNull()
    val activeChannel = activeSlot?.channel
    val preferredLast = remember(allChannels, activeProfile.lastChannelId) {
        allChannels.firstOrNull { it.id == activeProfile.lastChannelId }
    }
    val heroChannel = activeChannel?.takeIf { activeSlot?.isPaused == false }
        ?: quickZapChannels.getOrNull(heroOffset.mod(quickZapChannels.size.coerceAtLeast(1)))
            ?.takeIf { heroOffset > 0 }
        ?: preferredLast
        ?: allChannels.firstOrNull()

    val recentChannels = remember(allChannels, recentIds) {
        recentIds.mapNotNull { id -> allChannels.firstOrNull { it.id == id } }.take(10)
    }

    val favoriteChannels = remember(allChannels, settings.favoriteIds) {
        allChannels.filter { it.id in settings.favoriteIds }
    }

    val groupCounts = remember(allChannels) {
        val adult18Count = allChannels.count { it.isAdult18Plus }
        val matureCount = allChannels.count { it.isMature16Plus }
        val base = allChannels.groupingBy { it.group }.eachCount().entries
            .map { it.key to it.value }
            .filterNot { it.first == "Giải trí 16+" || it.first == "Nội dung 18+" }
        buildList {
            if (adult18Count > 0) add("Nội dung 18+" to adult18Count)
            if (matureCount > 0) add("Giải trí 16+" to matureCount)
            addAll(base)
        }
    }

    val newsIntlChannels = remember(allChannels) {
        val preferred = listOf("nhk", "dw", "france24", "aljazeera", "bloomberg", "cnn", "bbc", "antv", "qpvn", "vtv4")
        val picked = preferred.mapNotNull { id -> allChannels.firstOrNull { it.id == id } }
        val extra = allChannels.filter {
            it.group.contains("Quốc tế", true) || it.group.contains("Tin", true)
        }
        (picked + extra).distinctBy { it.id }.take(12)
    }

    val configuration = LocalConfiguration.current
    val isWideScreen = configuration.screenWidthDp >= 600
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    var showQuickProfileSheet by remember { mutableStateOf(false) }
    var pinSwitchTarget by remember { mutableStateOf<UserProfile?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background950)
    ) {
        LazyColumn(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .widthIn(max = 920.dp)
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(top = 10.dp, bottom = 116.dp + navBarBottom),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
        // 1. GREETING HEADER & LIVE WEATHER PILL
        item {
            if (isCompactWidth) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Image(
                            painter = painterResource(R.drawable.quangln_brand_logo),
                            contentDescription = "QUANGLN TV",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "$greeting, ${activeProfile.name}",
                                color = colors.accent,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "QUANGLN TV",
                                color = colors.textPrimary,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 17.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        ProfileAvatarView(
                            avatarId = activeProfile.avatarId,
                            size = 36.dp,
                            isKids = activeProfile.resolvedMode == ProfileMode.KIDS,
                            borderColor = colors.accent,
                            borderWidth = 1.5.dp,
                            modifier = Modifier.clickable { showQuickProfileSheet = true }
                        )
                    }

                    Surface(
                        onClick = onOpenUtilities,
                        color = colors.surface900,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, colors.borderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f).padding(end = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.WbSunny,
                                    contentDescription = null,
                                    tint = colors.warning,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "${liveWeather.cityName} • ${liveWeather.tempDisplay}",
                                    color = colors.textPrimary,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = "${lunar.day}/${lunar.month} ÂL",
                                color = colors.accent,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(9.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Image(
                            painter = painterResource(R.drawable.quangln_brand_logo),
                            contentDescription = "QUANGLN TV",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                        )
                        Column {
                            Text(
                                text = "$greeting, ${activeProfile.name}",
                                color = colors.accent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "QUANGLN TV",
                                color = colors.textPrimary,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 15.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(Modifier.width(8.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Surface(
                            onClick = onOpenUtilities,
                            color = colors.surface900,
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(1.dp, colors.borderSubtle)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Rounded.WbSunny, contentDescription = null, tint = colors.warning, modifier = Modifier.size(13.dp))
                                Text(
                                    text = "${liveWeather.tempDisplay} • ${lunar.day}/${lunar.month} ÂL",
                                    color = colors.textPrimary,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }

                        ProfileAvatarView(
                            avatarId = activeProfile.avatarId,
                            size = 34.dp,
                            isKids = activeProfile.isKids,
                            borderColor = colors.accent,
                            borderWidth = 1.5.dp,
                            modifier = Modifier.clickable { viewModel.reopenProfilePicker() }
                        )
                    }
                }
            }
        }

        // 2. INSTANT INLINE CHANNEL SEARCH BAR
        item {
            OutlinedTextField(
                value = homeQuery,
                onValueChange = { homeQuery = it },
                placeholder = {
                    Text(
                        text = "Tìm nhanh kênh VTV1, HTV7, THVL, NHK (${allChannels.size} kênh)...",
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                leadingIcon = {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = colors.accent, modifier = Modifier.size(20.dp))
                },
                trailingIcon = {
                    if (homeQuery.isNotEmpty()) {
                        IconButton(onClick = { homeQuery = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Xóa", tint = colors.textSecondary)
                        }
                    } else {
                        Surface(
                            onClick = onOpenLiveSearch,
                            color = colors.accent.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.padding(end = 6.dp)
                        ) {
                            Text(
                                text = "Mở TV",
                                color = colors.accent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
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
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            )
        }

        // LIVE INLINE SEARCH RESULTS (when user types)
        if (homeQuery.isNotBlank()) {
            item {
                Text(
                    text = "Kết quả tìm kiếm (${searchMatches.size})",
                    color = colors.accent,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
            if (searchMatches.isEmpty()) {
                item {
                    Surface(
                        color = colors.surface900,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, colors.borderSubtle),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                    ) {
                        Text(
                            text = "Không tìm thấy kênh phù hợp với \"$homeQuery\".",
                            color = colors.textSecondary,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(searchMatches, key = { "search_${it.id}" }) { ch ->
                    Surface(
                        onClick = { onWatchChannel(ch) },
                        color = colors.surface900,
                        shape = RoundedCornerShape(13.dp),
                        border = BorderStroke(1.dp, colors.borderSubtle),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                color = colors.logoTileBg,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.size(width = 64.dp, height = 40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    ChannelLogoBadge(
                                        channel = ch,
                                        width = 56.dp,
                                        height = 34.dp,
                                        showFrame = false
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = ch.name,
                                    color = colors.textPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${ch.group} • ${ch.quality} • ${ch.streams.size} nguồn",
                                    color = colors.textSecondary,
                                    fontSize = 11.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Surface(
                                color = colors.accent,
                                shape = CircleShape,
                                modifier = Modifier.size(34.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = "Xem", tint = colors.onAccent, modifier = Modifier.size(20.dp))
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // 3. CINEMATIC HERO SPOTLIGHT CARD
            if (heroChannel != null) {
                item {
                    val isFav = heroChannel.id in settings.favoriteIds
                    val brandTint = remember(heroChannel.color) {
                        runCatching { Color(android.graphics.Color.parseColor(heroChannel.color)) }
                            .getOrDefault(colors.accent)
                    }
                    Surface(
                        onClick = { onWatchChannel(heroChannel) },
                        shape = RoundedCornerShape(20.dp),
                        color = colors.surface900,
                        border = BorderStroke(1.2.dp, colors.accent.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.linearGradient(
                                        listOf(
                                            brandTint.copy(alpha = if (colors.isDark) 0.24f else 0.14f),
                                            colors.surface900,
                                            colors.accentSecondary.copy(alpha = if (colors.isDark) 0.16f else 0.10f)
                                        )
                                    )
                                )
                                .padding(16.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(color = colors.danger, shape = RoundedCornerShape(999.dp)) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            val isHeroLive = activeChannel != null && activeSlot?.isPaused == false
                                            LivePulseDot(isLive = activeSlot?.isReady == true || !isHeroLive)
                                            Text(
                                                text = if (isHeroLive) "Đang phát sóng" else "Sẵn sàng phát",
                                                color = Color.White,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }

                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        if (!settings.seniorMode) {
                                            val latencyMs = activeSlot?.activeStream?.latencyMs
                                                ?: heroChannel.streams.minOfOrNull { it.latencyMs } ?: 0
                                            Text(
                                                text = "${latencyMs}ms",
                                                color = colors.success,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                            ChannelQualityBadge(quality = heroChannel.quality)
                                        }
                                    }
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    Surface(
                                        color = colors.logoTileBg,
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(1.dp, colors.borderSubtle),
                                        modifier = Modifier.size(width = 104.dp, height = 58.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            ChannelLogoBadge(
                                                channel = heroChannel,
                                                width = 88.dp,
                                                height = 44.dp,
                                                showFrame = false
                                            )
                                        }
                                    }

                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(
                                            text = heroChannel.name,
                                            color = colors.textPrimary,
                                            fontSize = if (settings.seniorMode) 23.sp else 20.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = if (settings.seniorMode) heroChannel.group else "${heroChannel.group} • ${heroChannel.streams.size} nguồn phát ổn định",
                                            color = colors.textSecondary,
                                            fontSize = if (settings.seniorMode) 13.5.sp else 12.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Button(
                                        onClick = { onWatchChannel(heroChannel) },
                                        colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
                                        shape = RoundedCornerShape(12.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Xem ngay", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, softWrap = false)
                                    }

                                    Surface(
                                        onClick = {
                                            if (activeChannel != null && activeSlot?.isPaused == false) {
                                                viewModel.zapRelative(1)
                                            } else {
                                                heroOffset += 1
                                            }
                                        },
                                        color = colors.surface800,
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, colors.borderSubtle)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(Icons.Rounded.SkipNext, contentDescription = null, tint = colors.textPrimary, modifier = Modifier.size(18.dp))
                                            Text("Đổi kênh", color = colors.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                        }
                                    }

                                    Surface(
                                        onClick = { viewModel.toggleFavorite(heroChannel.id) },
                                        color = colors.surface800,
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, colors.borderSubtle)
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.size(42.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                                contentDescription = "Yêu thích",
                                                tint = if (isFav) colors.danger else colors.textPrimary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 3b. FOOTBALL HUB QUICK ENTRY CARD
            item {
                Surface(
                    onClick = onOpenFootball,
                    color = colors.surface900,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.40f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        colors.accent.copy(alpha = if (colors.isDark) 0.16f else 0.08f),
                                        colors.surface900
                                    )
                                )
                            )
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            color = colors.accent.copy(alpha = 0.18f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.SportsSoccer, contentDescription = null, tint = colors.accent, modifier = Modifier.size(22.dp))
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Trung tâm Bóng đá • Tỉ số LIVE",
                                color = colors.textPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Ngoại hạng Anh, C1, La Liga, ASEAN Cup & Kênh 24/7",
                                color = colors.textSecondary,
                                fontSize = 11.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = colors.accent)
                    }
                }
            }

            // 3c. KHO PHIM VOD (Đa nguồn API & Việt hóa tự động)
            item {
                val vodAccent = colors.accent
                Surface(
                    onClick = onOpenVod,
                    color = colors.surface900,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, vodAccent.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        vodAccent.copy(alpha = if (colors.isDark) 0.20f else 0.09f),
                                        colors.surface900
                                    )
                                )
                            )
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            color = vodAccent.copy(alpha = 0.18f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Movie, contentDescription = null, tint = vodAccent, modifier = Modifier.size(22.dp))
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Kho Phim VOD • Phim lẻ & Phim bộ",
                                color = colors.textPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Đa nguồn API (KKPhim, NguonC, OPhim) & Việt hóa tự động",
                                color = colors.textSecondary,
                                fontSize = 11.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = vodAccent)
                    }
                }
            }

            // 4. QUICK-ZAP 4x2 POPULAR GRID ("Chạm là mở")
            if (quickZapChannels.isNotEmpty()) {
                item {
                    HomeSectionHeader(
                        icon = Icons.Rounded.Bolt,
                        title = "Xem nhanh — Chạm là mở",
                        actionLabel = "Tất cả",
                        onAction = { onOpenCategory("Tất cả") }
                    )
                    Spacer(Modifier.height(10.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val quickCols = if (isWideScreen) 8 else 4
                        quickZapChannels.chunked(quickCols).forEach { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                rowItems.forEach { ch ->
                                    val playing = ch.id == activeChannel?.id
                                    Surface(
                                        onClick = { onWatchChannel(ch) },
                                        color = if (playing) colors.accent.copy(alpha = 0.16f) else colors.surface900,
                                        shape = RoundedCornerShape(13.dp),
                                        border = BorderStroke(
                                            if (playing) 1.5.dp else 1.dp,
                                            if (playing) colors.accent else colors.borderSubtle
                                        ),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 9.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Surface(
                                                color = colors.logoTileBg,
                                                shape = RoundedCornerShape(9.dp),
                                                border = if (!colors.isDark) BorderStroke(1.dp, colors.borderSubtle.copy(alpha = 0.7f)) else null,
                                                modifier = Modifier.fillMaxWidth().height(38.dp)
                                            ) {
                                                Box(modifier = Modifier.fillMaxSize()) {
                                                    ChannelLogoBadge(
                                                        channel = ch,
                                                        modifier = Modifier.align(Alignment.Center),
                                                        width = 58.dp,
                                                        height = 32.dp,
                                                        cornerRadius = 7.dp,
                                                        showFrame = false
                                                    )
                                                    if (playing) {
                                                        LivePulseDot(
                                                            isLive = true,
                                                            modifier = Modifier
                                                                .align(Alignment.TopEnd)
                                                                .padding(3.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            Text(
                                                text = ch.displayShort,
                                                color = if (playing) colors.accent else colors.textPrimary,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                softWrap = false,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }
                                }
                                repeat(quickCols - rowItems.size) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }

            // 5. ICON-BADGED CATEGORY STRIP
            if (groupCounts.isNotEmpty()) {
                item {
                    HomeSectionHeader(
                        icon = Icons.Rounded.Category,
                        title = "Thể loại truyền hình",
                        actionLabel = null,
                        onAction = {}
                    )
                    Spacer(Modifier.height(8.dp))
                    val seniorGroups = remember(groupCounts, settings.seniorMode) {
                        if (!settings.seniorMode) {
                            groupCounts
                        } else {
                            val core = listOf("Quốc gia", "Địa phương")
                            groupCounts.filter { it.first in core }.ifEmpty { groupCounts }
                        }
                    }
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(seniorGroups, key = { it.first }) { (group, count) ->
                            Surface(
                                onClick = { onOpenCategory(group) },
                                color = colors.surface900,
                                shape = RoundedCornerShape(13.dp),
                                border = BorderStroke(1.dp, colors.borderSubtle)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = iconForGroup(group),
                                        contentDescription = null,
                                        tint = colors.accent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = group,
                                        color = colors.textPrimary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.5.sp,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                    Text(
                                        text = count.toString(),
                                        color = colors.textSecondary,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 6. RECENTLY WATCHED LANDSCAPE RAIL
            if (recentChannels.isNotEmpty()) {
                item {
                    HomeSectionHeader(
                        icon = Icons.Rounded.History,
                        title = "Vừa xem gần đây",
                        actionLabel = "Xem thêm",
                        onAction = { onOpenCategory("Vừa xem") }
                    )
                    Spacer(Modifier.height(8.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(recentChannels, key = { "rec_${it.id}" }) { ch ->
                            val playing = ch.id == activeChannel?.id
                            Surface(
                                onClick = { onWatchChannel(ch) },
                                color = if (playing) colors.accent.copy(alpha = 0.14f) else colors.surface900,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(
                                    if (playing) 1.5.dp else 1.dp,
                                    if (playing) colors.accent else colors.borderSubtle
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .width(196.dp)
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Surface(
                                        color = colors.logoTileBg,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.size(width = 62.dp, height = 40.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            ChannelLogoBadge(
                                                channel = ch,
                                                width = 54.dp,
                                                height = 32.dp,
                                                showFrame = false
                                            )
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = ch.name,
                                            color = if (playing) colors.accent else colors.textPrimary,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${ch.group} • ${ch.quality}",
                                            color = colors.textSecondary,
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 7. FAVORITE CHANNELS RAIL
            item {
                HomeSectionHeader(
                    icon = Icons.Rounded.Favorite,
                    title = "Kênh Yêu thích của bạn",
                    actionLabel = "Quản lý",
                    onAction = onOpenFavorites
                )
                Spacer(Modifier.height(8.dp))
                if (favoriteChannels.isEmpty()) {
                    Surface(
                        onClick = onOpenFavorites,
                        color = colors.surface900,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, colors.borderSubtle),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(Icons.Rounded.FavoriteBorder, contentDescription = null, tint = colors.danger, modifier = Modifier.size(22.dp))
                            Text(
                                text = "Nhấn biểu tượng tim ♡ ở kênh bất kỳ để ghim vào danh sách xem nhanh.",
                                color = colors.textSecondary,
                                fontSize = 12.5.sp,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                } else {
                    HomeUnframedRail(
                        channels = favoriteChannels,
                        activeChannelId = activeChannel?.id,
                        onClickChannel = onWatchChannel
                    )
                }
            }

            // 8. NEWS & INTERNATIONAL RAIL
            if (newsIntlChannels.isNotEmpty()) {
                item {
                    HomeSectionHeader(
                        icon = Icons.Rounded.Public,
                        title = "Tin tức & Quốc tế",
                        actionLabel = "Mở nhóm",
                        onAction = { onOpenCategory("Quốc tế") }
                    )
                    Spacer(Modifier.height(8.dp))
                    HomeUnframedRail(
                        channels = newsIntlChannels,
                        activeChannelId = activeChannel?.id,
                        onClickChannel = onWatchChannel
                    )
                }
            }

            // 9. UNIFIED DAILY UTILITY SUMMARY CARD (Weather + Lunar + Quick Actions)
            item {
                Surface(
                    color = colors.surface900,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, colors.borderSubtle),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Rounded.NightsStay, contentDescription = null, tint = colors.warning, modifier = Modifier.size(15.dp))
                                    Text(
                                        text = "Âm lịch ${lunar.day}/${lunar.month} năm ${lunar.canChiYear}",
                                        color = colors.warning,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                val humiditySuffix = liveWeather.humidityPercent?.let { " • Ẩm $it%" }.orEmpty()
                                Text(
                                    text = "${liveWeather.cityName} • ${liveWeather.description}$humiditySuffix",
                                    color = colors.textSecondary,
                                    fontSize = 11.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = liveWeather.tempDisplay,
                                color = colors.accent,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Black,
                                maxLines = 1,
                                softWrap = false
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val sleepText = if (sleepRemaining > 0) "${(sleepRemaining + 59) / 60} phút" else "Đang tắt"
                            HomeQuickUtilityTile(
                                icon = Icons.Rounded.Bedtime,
                                title = "Hẹn giờ ngủ",
                                subtitle = sleepText,
                                tint = colors.warning,
                                modifier = Modifier.weight(1f),
                                onClick = onOpenUtilities
                            )
                            HomeQuickUtilityTile(
                                icon = Icons.Rounded.Speed,
                                title = "Đo mạng",
                                subtitle = "Speedtest",
                                tint = colors.accent,
                                modifier = Modifier.weight(1f),
                                onClick = onOpenUtilities
                            )
                            HomeQuickUtilityTile(
                                icon = Icons.Rounded.FiberManualRecord,
                                title = "Kho DVR",
                                subtitle = "${settings.dvrRecords.size} tệp",
                                tint = colors.danger,
                                modifier = Modifier.weight(1f),
                                onClick = onOpenUtilities
                            )
                        }
                    }
                }
            }
        }
        }
    }

    if (showQuickProfileSheet) {
        ModalBottomSheet(
            onDismissRequest = { showQuickProfileSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = colors.surface900
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Đổi nhanh hồ sơ gia đình",
                        color = colors.textPrimary,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 16.sp
                    )
                    TextButton(
                        onClick = {
                            showQuickProfileSheet = false
                            viewModel.reopenProfilePicker()
                        }
                    ) {
                        Text("Quản lý ▶", color = colors.accent, fontWeight = FontWeight.Bold)
                    }
                }
                settings.profiles.forEach { profile ->
                    val isCur = profile.id == activeProfile.id
                    Surface(
                        onClick = {
                            showQuickProfileSheet = false
                            if (viewModel.requiresPinToSwitchTo(profile)) {
                                pinSwitchTarget = profile
                            } else {
                                viewModel.selectProfile(profile)
                            }
                        },
                        color = if (isCur) colors.accent.copy(alpha = 0.14f) else colors.surface800,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, if (isCur) colors.accent else colors.borderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            ProfileAvatarView(
                                avatarId = profile.avatarId,
                                size = 42.dp,
                                isKids = profile.resolvedMode == ProfileMode.KIDS,
                                borderColor = if (isCur) colors.accent else colors.borderSubtle,
                                borderWidth = 1.5.dp
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = profile.name,
                                    color = colors.textPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${profile.resolvedMode.label} • ${profile.favoriteIds.size} kênh thích",
                                    color = colors.textSecondary,
                                    fontSize = 11.5.sp
                                )
                            }
                            if (profile.pin.isNotBlank()) {
                                Icon(Icons.Rounded.Lock, contentDescription = null, tint = colors.warning, modifier = Modifier.size(16.dp))
                            } else if (isCur) {
                                Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.accent, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
        }
    }

    pinSwitchTarget?.let { target ->
        var pinInput by remember(target.id) { mutableStateOf("") }
        val exitingKids = activeProfile.resolvedMode == ProfileMode.KIDS &&
            target.id != activeProfile.id &&
            target.pin.isBlank()
        AlertDialog(
            onDismissRequest = { pinSwitchTarget = null },
            containerColor = colors.surface900,
            title = {
                Text(
                    text = if (exitingKids) "Thoát chế độ Trẻ em" else "Mở khóa ${target.name}",
                    color = colors.textPrimary,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (exitingKids) {
                            "Nhập mã PIN phụ huynh để chuyển sang ${target.name}"
                        } else {
                            "Nhập mã PIN riêng 4 số của hồ sơ ${target.name}"
                        },
                        color = colors.textSecondary,
                        fontSize = 13.sp
                    )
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
                            unfocusedTextColor = colors.textPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (viewModel.selectProfile(target, pinInput)) {
                            pinSwitchTarget = null
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)
                ) {
                    Text("Mở khóa", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pinSwitchTarget = null }) {
                    Text("Hủy", color = colors.textSecondary)
                }
            }
        )
    }
}

@Composable
private fun HomeSectionHeader(
    icon: ImageVector,
    title: String,
    actionLabel: String?,
    onAction: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(icon, contentDescription = null, tint = colors.accent, modifier = Modifier.size(18.dp))
            Text(
                text = title,
                color = colors.textPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (actionLabel != null) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onAction)
                    .padding(horizontal = 6.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = actionLabel,
                    color = colors.accent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false
                )
                Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = colors.accent, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun HomeUnframedRail(
    channels: List<Channel>,
    activeChannelId: String?,
    onClickChannel: (Channel) -> Unit
) {
    val colors = LocalQuanglnColors.current
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(channels, key = { it.id }) { ch ->
            val playing = ch.id == activeChannelId
            Surface(
                onClick = { onClickChannel(ch) },
                color = if (playing) colors.accent.copy(alpha = 0.14f) else colors.surface900,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(
                    if (playing) 1.5.dp else 1.dp,
                    if (playing) colors.accent else colors.borderSubtle
                )
            ) {
                Column(
                    modifier = Modifier
                        .width(128.dp)
                        .padding(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Surface(
                        color = colors.logoTileBg,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.size(width = 96.dp, height = 52.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            ChannelLogoBadge(
                                channel = ch,
                                width = 82.dp,
                                height = 40.dp,
                                showFrame = false
                            )
                        }
                    }
                    Text(
                        text = ch.name,
                        color = if (playing) colors.accent else colors.textPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${ch.quality} • ${ch.streams.size} nguồn",
                        color = colors.textSecondary,
                        fontSize = 10.5.sp,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeQuickUtilityTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    Surface(
        onClick = onClick,
        color = colors.surface800,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, colors.borderSubtle),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(icon, contentDescription = title, tint = tint, modifier = Modifier.size(18.dp))
            Text(
                text = title,
                color = colors.textPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 11.5.sp,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                color = colors.textSecondary,
                fontSize = 10.5.sp,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
