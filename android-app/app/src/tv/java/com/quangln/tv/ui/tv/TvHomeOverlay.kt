package com.quangln.tv.ui.tv

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Tv
import java.util.Calendar
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface as M3Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Surface as TvSurface
import com.quangln.tv.R
import com.quangln.tv.core.data.Channel
import com.quangln.tv.ui.shared.ChannelLogoBadge
import com.quangln.tv.ui.shared.ChannelQualityBadge
import com.quangln.tv.ui.shared.EpgProgressBar
import com.quangln.tv.ui.shared.LunarCalendarUtil
import com.quangln.tv.ui.shared.ProfileAvatarView
import com.quangln.tv.ui.shared.QuanglnViewModel
import com.quangln.tv.ui.shared.iconForGroup
import com.quangln.tv.ui.theme.LocalQuanglnColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun TvHomeOverlay(
    viewModel: QuanglnViewModel,
    activeChannel: Channel?,
    focusRestoreTick: Int = 0,
    onWatchFullscreen: () -> Unit,
    onSelectChannel: (Channel) -> Unit,
    onOpenGuide: () -> Unit,
    onOpenQuickMenu: () -> Unit,
    onOpenSettings: () -> Unit,
    onSelectCategory: (String) -> Unit = {},
    onOpenFootball: () -> Unit = {},
    onOpenVod: () -> Unit = {},
    onLaunchVoiceSearch: () -> Unit = {},
    onSwitchProfile: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    val allChannels by viewModel.allChannels.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val activeProfile by viewModel.activeProfile.collectAsStateWithLifecycle()
    val recentIds by viewModel.recentChannelIds.collectAsStateWithLifecycle()
    val liveWeather by viewModel.liveWeather.collectAsStateWithLifecycle()
    val epgTimeline by viewModel.epgTimeline.collectAsStateWithLifecycle()
    val lunar = remember { LunarCalendarUtil.getTodayLunar() }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000L)
            nowMs = System.currentTimeMillis()
        }
    }
    val clockStr = remember(nowMs) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(nowMs))
    }

    val heroChannel = activeChannel
        ?: allChannels.firstOrNull { it.id == activeProfile.lastChannelId }
        ?: allChannels.firstOrNull()
    val heroPrograms = remember(epgTimeline, heroChannel?.id) {
        heroChannel?.let { epgTimeline[it.id] }.orEmpty()
    }
    val currentProgram = remember(heroPrograms, nowMs) {
        heroPrograms.firstOrNull { it.isNow(nowMs) }
    }
    val nextProgram = remember(heroPrograms, nowMs) {
        heroPrograms.firstOrNull { it.isUpcoming(nowMs) }
    }
    val programProgress = remember(currentProgram, nowMs) {
        if (currentProgram == null) {
            0.45f
        } else {
            val span = (currentProgram.endTimeMs - currentProgram.startTimeMs).coerceAtLeast(1L)
            ((nowMs - currentProgram.startTimeMs).toFloat() / span.toFloat()).coerceIn(0.05f, 1f)
        }
    }
    val remainingMinutes = remember(currentProgram, nowMs) {
        currentProgram?.let { ((it.endTimeMs - nowMs) / 60_000L).coerceAtLeast(1L) }
    }
    val nextStartLabel = remember(nextProgram) {
        nextProgram?.let {
            SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(it.startTimeMs))
        }.orEmpty()
    }
    val greeting = remember {
        when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
            in 5..10 -> "Chào buổi sáng"
            in 11..13 -> "Chào buổi trưa"
            in 14..17 -> "Chào buổi chiều"
            else -> "Chào buổi tối"
        }
    }
    val popularChannels = remember(allChannels) {
        val preferred = listOf("vtv1", "vtv2", "vtv3", "vtv5", "htv7", "htv9", "thvl1", "hanoi1")
        val picked = preferred.mapNotNull { id -> allChannels.firstOrNull { it.id == id } }
        (picked + allChannels).distinctBy { it.id }.take(10)
    }
    val recentChannels = remember(allChannels, recentIds) {
        recentIds.mapNotNull { id -> allChannels.firstOrNull { it.id == id } }.take(10)
    }
    val favoriteChannels = remember(allChannels, settings.favoriteIds) {
        allChannels.filter { it.id in settings.favoriteIds }.ifEmpty { allChannels.take(8) }
    }
    val nationalNewsChannels = remember(allChannels) {
        allChannels.filter {
            it.group.contains("Quốc gia", true) ||
                it.group.contains("Thời sự", true) ||
                it.group.contains("Tin", true)
        }.ifEmpty { allChannels.take(10) }
    }
    val otherChannels = remember(allChannels, nationalNewsChannels) {
        val taken = nationalNewsChannels.mapTo(HashSet()) { it.id }
        allChannels.filterNot { it.id in taken }.take(12)
    }
    val groupCounts = remember(allChannels) {
        val matureCount = allChannels.count { it.isMature16Plus }
        val base = allChannels.groupingBy { it.group }.eachCount().entries
            .map { it.key to it.value }
            .filterNot { it.first == "Giải trí 16+" }
        if (matureCount > 0) listOf("Giải trí 16+" to matureCount) + base else base
    }

    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val heroScrollTopModifier = Modifier
        .onFocusChanged {
            if (it.isFocused) {
                coroutineScope.launch { listState.animateScrollToItem(0) }
            }
        }
        .onPreviewKeyEvent { keyEvent ->
            if (keyEvent.type == KeyEventType.KeyDown && keyEvent.key == Key.DirectionUp) {
                coroutineScope.launch { listState.animateScrollToItem(0) }
                true
            } else {
                false
            }
        }

    val firstFocus = remember { FocusRequester() }
    val railFallbackFocus = remember { FocusRequester() }
    LaunchedEffect(heroChannel != null, focusRestoreTick) {
        delay(80)
        if (heroChannel != null) {
            runCatching { firstFocus.requestFocus() }
        } else {
            runCatching { railFallbackFocus.requestFocus() }
        }
    }

    var railHasFocus by remember { mutableStateOf(false) }
    val isRailExpanded = railHasFocus || settings.seniorMode
    val railWidth by animateDpAsState(
        targetValue = if (isRailExpanded) 212.dp else 66.dp,
        animationSpec = tween(durationMillis = 190),
        label = "tv_left_rail_width"
    )
    val onPrimaryWatchClick: () -> Unit = {
        if (activeChannel == null && heroChannel != null) {
            onSelectChannel(heroChannel)
        } else {
            onWatchFullscreen()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        colors.background950.copy(alpha = 0.90f),
                        colors.background950.copy(alpha = 0.78f),
                        colors.background950.copy(alpha = 0.96f)
                    )
                )
            )
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 1. PINNED TOP TV HEADER (always visible regardless of scroll)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 24.dp, end = 32.dp, top = 16.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Image(
                        painter = painterResource(R.drawable.quangln_brand_logo),
                        contentDescription = "QUANGLN TV",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(11.dp))
                    )
                    Column {
                        Text(
                            text = "QUANGLN TV • TRANG CHỦ",
                            color = colors.textPrimary,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 18.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "$greeting, ${activeProfile.name} • ${allChannels.size} kênh trực tuyến",
                            color = colors.textSecondary,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ProfileAvatarView(
                        avatarId = activeProfile.avatarId,
                        size = 38.dp,
                        isKids = activeProfile.isKids,
                        borderColor = colors.accent,
                        borderWidth = 1.5.dp
                    )
                    M3Surface(
                        color = colors.surface900.copy(alpha = 0.90f),
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, colors.borderSubtle),
                        modifier = Modifier.widthIn(max = 400.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Rounded.NightsStay, contentDescription = null, tint = colors.warning, modifier = Modifier.size(16.dp))
                            Text(
                                text = "Âm lịch ${lunar.day}/${lunar.month} • ${liveWeather.cityName} ${liveWeather.tempDisplay}",
                                color = colors.warning,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Text(
                                text = clockStr,
                                color = colors.accent,
                                fontSize = 14.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                // 2a. LEFT VERTICAL NAVIGATION RAIL
                M3Surface(
                    color = colors.surface900.copy(alpha = if (isRailExpanded) 0.96f else 0.88f),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(
                        1.dp,
                        if (railHasFocus) colors.accent.copy(alpha = 0.45f) else colors.borderSubtle
                    ),
                    modifier = Modifier
                        .padding(start = 20.dp, top = 6.dp, bottom = 18.dp)
                        .width(railWidth)
                        .fillMaxHeight()
                        .onFocusChanged { railHasFocus = it.hasFocus }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 9.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TvLeftRailButton(
                            icon = Icons.Rounded.PlayArrow,
                            label = "Xem toàn màn hình",
                            expanded = isRailExpanded,
                            highlighted = true,
                            blockUp = true,
                            modifier = Modifier.focusRequester(railFallbackFocus),
                            onClick = onPrimaryWatchClick
                        )
                        TvLeftRailButton(
                            icon = Icons.Rounded.GridView,
                            label = "Lưới kênh",
                            expanded = isRailExpanded,
                            onClick = onOpenGuide
                        )
                        TvLeftRailButton(
                            icon = Icons.Rounded.SportsSoccer,
                            label = "Bóng đá",
                            expanded = isRailExpanded,
                            onClick = onOpenFootball
                        )
                        TvLeftRailButton(
                            icon = Icons.Rounded.Movie,
                            label = "Kho Phim",
                            expanded = isRailExpanded,
                            onClick = onOpenVod
                        )
                        TvLeftRailButton(
                            icon = Icons.Rounded.Mic,
                            label = "Tìm giọng nói",
                            expanded = isRailExpanded,
                            onClick = onLaunchVoiceSearch
                        )
                        TvLeftRailButton(
                            icon = Icons.Rounded.Tune,
                            label = "Tiện ích",
                            expanded = isRailExpanded,
                            onClick = onOpenQuickMenu
                        )
                        TvLeftRailButton(
                            icon = Icons.Rounded.Person,
                            label = "Đổi hồ sơ",
                            expanded = isRailExpanded,
                            onClick = onSwitchProfile
                        )

                        Spacer(modifier = Modifier.weight(1f))

                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                            thickness = 1.dp,
                            color = colors.borderSubtle
                        )

                        TvLeftRailButton(
                            icon = Icons.Rounded.Settings,
                            label = "Cài đặt",
                            expanded = isRailExpanded,
                            blockDown = true,
                            onClick = onOpenSettings
                        )
                    }
                }

                // 2b. RIGHT CONTENT AREA
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentPadding = PaddingValues(start = 18.dp, end = 32.dp, top = 6.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {

                    // HERO CURRENTLY PLAYING COMPACT CARD
                    if (heroChannel != null) {
                        item {
                            M3Surface(
                                color = colors.surface900.copy(alpha = 0.92f),
                                shape = RoundedCornerShape(18.dp),
                                border = BorderStroke(1.5.dp, colors.accent.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                val isHeroLive = activeChannel != null
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(
                                            Brush.horizontalGradient(
                                                listOf(
                                                    colors.accentSecondary.copy(alpha = if (colors.isDark) 0.22f else 0.12f),
                                                    colors.surface900.copy(alpha = 0.92f),
                                                    colors.accent.copy(alpha = if (colors.isDark) 0.14f else 0.08f)
                                                )
                                            )
                                        )
                                        .padding(horizontal = 18.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    // Cột 1: Logo + Thông tin kênh
                                    Row(
                                        modifier = Modifier.weight(0.95f),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                                    ) {
                                        M3Surface(
                                            color = colors.logoTileBg,
                                            shape = RoundedCornerShape(13.dp),
                                            border = BorderStroke(1.dp, colors.borderSubtle),
                                            modifier = Modifier.size(width = 88.dp, height = 54.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                ChannelLogoBadge(channel = heroChannel, width = 76.dp, height = 40.dp, showFrame = false)
                                            }
                                        }

                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                M3Surface(
                                                    color = if (isHeroLive) colors.danger else colors.accent.copy(alpha = 0.20f),
                                                    shape = RoundedCornerShape(999.dp)
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.5.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                                    ) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(6.dp)
                                                                .clip(CircleShape)
                                                                .background(if (isHeroLive) Color.White else colors.accent)
                                                        )
                                                        Text(
                                                            text = if (isHeroLive) "ĐANG PHÁT SÓNG" else "SẴN SÀNG PHÁT",
                                                            color = if (isHeroLive) Color.White else colors.accent,
                                                            fontSize = 10.sp,
                                                            fontWeight = FontWeight.ExtraBold,
                                                            maxLines = 1,
                                                            softWrap = false
                                                        )
                                                    }
                                                }
                                                ChannelQualityBadge(quality = heroChannel.quality)
                                            }

                                            Text(
                                                text = heroChannel.name,
                                                color = colors.textPrimary,
                                                fontSize = if (settings.seniorMode) 23.sp else 20.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${heroChannel.group} • ${heroChannel.streams.size} nguồn",
                                                color = colors.textSecondary,
                                                fontSize = 11.5.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }

                                    // Vạch ngăn dọc giữa thông tin kênh & EPG
                                    Box(
                                        modifier = Modifier
                                            .width(1.dp)
                                            .height(62.dp)
                                            .background(colors.borderSubtle)
                                    )

                                    // Cột 2: Lịch Đang phát & Sắp phát (EPG)
                                    Column(
                                        modifier = Modifier.weight(1.22f),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                                    modifier = Modifier.weight(1f, fill = false)
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(6.dp)
                                                            .clip(CircleShape)
                                                            .background(colors.success)
                                                    )
                                                    Text(
                                                        text = "ĐANG PHÁT",
                                                        color = colors.accent,
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        maxLines = 1,
                                                        softWrap = false
                                                    )
                                                    if (currentProgram != null && currentProgram.slotLabel.isNotBlank()) {
                                                        Text(
                                                            text = "• ${currentProgram.slotLabel}",
                                                            color = colors.textSecondary,
                                                            fontSize = 10.5.sp,
                                                            fontFamily = FontFamily.Monospace,
                                                            fontWeight = FontWeight.Bold,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                }
                                                if (remainingMinutes != null) {
                                                    M3Surface(
                                                        color = colors.accent.copy(alpha = 0.14f),
                                                        shape = RoundedCornerShape(999.dp)
                                                    ) {
                                                        Text(
                                                            text = "Còn ${remainingMinutes}p",
                                                            color = colors.accent,
                                                            fontSize = 10.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            maxLines = 1,
                                                            softWrap = false,
                                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.5.dp)
                                                        )
                                                    }
                                                }
                                            }

                                            Text(
                                                text = currentProgram?.title ?: "Phát sóng trực tiếp • ${heroChannel.group}",
                                                color = colors.textPrimary,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )

                                            EpgProgressBar(
                                                progress = programProgress,
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            M3Surface(
                                                color = colors.surface800,
                                                shape = RoundedCornerShape(5.dp)
                                            ) {
                                                Text(
                                                    text = "SẮP PHÁT",
                                                    color = colors.textSecondary,
                                                    fontSize = 9.5.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.5.dp)
                                                )
                                            }
                                            if (nextStartLabel.isNotEmpty()) {
                                                Text(
                                                    text = nextStartLabel,
                                                    color = colors.textSecondary,
                                                    fontSize = 10.5.sp,
                                                    fontFamily = FontFamily.Monospace,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                            }
                                            Text(
                                                text = nextProgram?.title ?: "Chương trình khung giờ kế tiếp",
                                                color = colors.textSecondary,
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }

                                    // Cột 3: Nút Xem toàn màn hình
                                    TvHomeActionButton(
                                        icon = Icons.Rounded.PlayArrow,
                                        label = "Xem toàn màn hình",
                                        primary = true,
                                        modifier = Modifier
                                            .focusRequester(firstFocus)
                                            .then(heroScrollTopModifier),
                                        onClick = onPrimaryWatchClick
                                    )
                                }
                            }
                        }
                    }

            // 3. POPULAR VN QUICK-ZAP RAIL
            if (popularChannels.isNotEmpty()) {
                item {
                    TvHomeRail(
                        icon = Icons.Rounded.Bolt,
                        title = "Kênh Phổ biến VN",
                        channels = popularChannels,
                        activeChannelId = activeChannel?.id,
                        seniorMode = settings.seniorMode,
                        onSelect = onSelectChannel
                    )
                }
            }

            // 3b. TV CATEGORIES STRIP (Thể loại truyền hình)
            if (groupCounts.isNotEmpty()) {
                item {
                    val displayedGroups = remember(groupCounts, settings.seniorMode) {
                        if (!settings.seniorMode) {
                            groupCounts
                        } else {
                            val core = listOf("Quốc gia", "Địa phương")
                            groupCounts.filter { it.first in core }.ifEmpty { groupCounts }
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Icon(Icons.Rounded.Category, contentDescription = null, tint = colors.accent, modifier = Modifier.size(18.dp))
                            Text(
                                text = "Thể loại truyền hình",
                                color = colors.textPrimary,
                                fontSize = if (settings.seniorMode) 18.sp else 15.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        LazyRow(
                            contentPadding = PaddingValues(start = 10.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(displayedGroups, key = { "tv_cat_${it.first}" }) { (group, count) ->
                                TvSurface(
                                    onClick = { onSelectCategory(group) },
                                    scale = ClickableSurfaceDefaults.scale(focusedScale = 1.06f),
                                    glow = rememberBrandFocusGlow(colors.accent),
                                    border = ClickableSurfaceDefaults.border(
                                        border = Border(
                                            BorderStroke(1.dp, colors.borderSubtle),
                                            shape = RoundedCornerShape(13.dp)
                                        ),
                                        focusedBorder = Border(
                                            BorderStroke(3.dp, colors.accent),
                                            shape = RoundedCornerShape(13.dp)
                                        )
                                    ),
                                    colors = ClickableSurfaceDefaults.colors(
                                        containerColor = colors.surface900.copy(alpha = 0.92f),
                                        focusedContainerColor = colors.surface800
                                    ),
                                    shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(13.dp))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(9.dp)
                                    ) {
                                        Icon(
                                            imageVector = iconForGroup(group),
                                            contentDescription = group,
                                            tint = colors.accent,
                                            modifier = Modifier.size(if (settings.seniorMode) 22.dp else 18.dp)
                                        )
                                        Text(
                                            text = group,
                                            color = colors.textPrimary,
                                            fontSize = if (settings.seniorMode) 15.5.sp else 13.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                        Text(
                                            text = count.toString(),
                                            color = colors.accent,
                                            fontSize = if (settings.seniorMode) 13.5.sp else 11.5.sp,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.ExtraBold,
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

            // 4. RECENTLY WATCHED RAIL
            if (recentChannels.isNotEmpty()) {
                item {
                    TvHomeRail(
                        icon = Icons.Rounded.History,
                        title = "Vừa xem gần đây",
                        channels = recentChannels,
                        activeChannelId = activeChannel?.id,
                        seniorMode = settings.seniorMode,
                        onSelect = onSelectChannel
                    )
                }
            }

            // 4. FAVORITES RAIL
            if (favoriteChannels.isNotEmpty()) {
                item {
                    TvHomeRail(
                        icon = Icons.Rounded.Favorite,
                        title = "Kênh Yêu thích",
                        channels = favoriteChannels,
                        activeChannelId = activeChannel?.id,
                        seniorMode = settings.seniorMode,
                        onSelect = onSelectChannel
                    )
                }
            }

            // 5. NATIONAL & NEWS RAIL
            if (nationalNewsChannels.isNotEmpty()) {
                item {
                    TvHomeRail(
                        icon = Icons.Rounded.LiveTv,
                        title = "Truyền hình Quốc gia & Thời sự",
                        channels = nationalNewsChannels,
                        activeChannelId = activeChannel?.id,
                        seniorMode = settings.seniorMode,
                        onSelect = onSelectChannel
                    )
                }
            }

            // 6. ENTERTAINMENT, REGIONAL & INTERNATIONAL RAIL
            if (otherChannels.isNotEmpty()) {
                item {
                    TvHomeRail(
                        icon = Icons.Rounded.Tv,
                        title = "Giải trí, Địa phương & Quốc tế",
                        channels = otherChannels,
                        activeChannelId = activeChannel?.id,
                        seniorMode = settings.seniorMode,
                        onSelect = onSelectChannel
                    )
                }
            }
                }
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun TvLeftRailButton(
    icon: ImageVector,
    label: String,
    expanded: Boolean,
    highlighted: Boolean = false,
    blockUp: Boolean = false,
    blockDown: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    var isItemFocused by remember { mutableStateOf(false) }
    val contentTint = when {
        isItemFocused -> colors.onAccent
        highlighted -> colors.accent
        else -> colors.textPrimary
    }

    TvSurface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
            .onFocusChanged { isItemFocused = it.isFocused }
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (keyEvent.key) {
                    Key.DirectionLeft -> true
                    Key.DirectionUp -> blockUp
                    Key.DirectionDown -> blockDown
                    else -> false
                }
            },
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.03f),
        border = ClickableSurfaceDefaults.border(
            border = Border(
                BorderStroke(
                    1.dp,
                    if (highlighted) colors.accent.copy(alpha = 0.45f) else Color.Transparent
                ),
                shape = RoundedCornerShape(12.dp)
            ),
            focusedBorder = Border(
                BorderStroke(2.5.dp, if (highlighted) colors.textPrimary else colors.accent),
                shape = RoundedCornerShape(12.dp)
            )
        ),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (highlighted) colors.accent.copy(alpha = 0.16f) else Color.Transparent,
            focusedContainerColor = colors.accent
        ),
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(12.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = contentTint,
                modifier = Modifier.size(20.dp)
            )
            if (expanded) {
                Text(
                    text = label,
                    color = contentTint,
                    fontSize = 13.sp,
                    fontWeight = if (isItemFocused || highlighted) FontWeight.ExtraBold else FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    softWrap = false
                )
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun TvHomeActionButton(
    icon: ImageVector,
    label: String,
    primary: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    TvSurface(
        onClick = onClick,
        modifier = modifier,
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.06f),
        border = ClickableSurfaceDefaults.border(
            border = Border(
                BorderStroke(1.dp, if (primary) colors.accent else colors.borderSubtle),
                shape = RoundedCornerShape(11.dp)
            ),
            focusedBorder = Border(
                BorderStroke(3.dp, if (primary) colors.textPrimary else colors.accent),
                shape = RoundedCornerShape(11.dp)
            )
        ),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (primary) colors.accent else colors.surface800,
            focusedContainerColor = if (primary) colors.accent else colors.surface800
        ),
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(11.dp))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (primary) colors.onAccent else colors.textPrimary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                color = if (primary) colors.onAccent else colors.textPrimary,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun TvHomeRail(
    icon: ImageVector,
    title: String,
    channels: List<Channel>,
    activeChannelId: String?,
    seniorMode: Boolean = false,
    onSelect: (Channel) -> Unit
) {
    val colors = LocalQuanglnColors.current
    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Icon(icon, contentDescription = null, tint = colors.accent, modifier = Modifier.size(18.dp))
            Text(
                text = title,
                color = colors.textPrimary,
                fontSize = if (seniorMode) 18.sp else 15.5.sp,
                fontWeight = FontWeight.Bold
            )
        }

        LazyRow(
            contentPadding = PaddingValues(start = 10.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(channels, key = { "tv_home_${title}_${it.id}" }) { ch ->
                val isPlaying = ch.id == activeChannelId
                val brandColor = parseChannelBrandColor(ch.color, colors.accent)
                TvSurface(
                    onClick = { onSelect(ch) },
                    scale = ClickableSurfaceDefaults.scale(focusedScale = 1.06f),
                    glow = rememberBrandFocusGlow(brandColor),
                    border = ClickableSurfaceDefaults.border(
                        border = Border(
                            BorderStroke(
                                if (isPlaying) 1.5.dp else 1.dp,
                                if (isPlaying) colors.accent else colors.borderSubtle
                            ),
                            shape = RoundedCornerShape(13.dp)
                        ),
                        focusedBorder = Border(
                            BorderStroke(3.dp, colors.accent),
                            shape = RoundedCornerShape(13.dp)
                        )
                    ),
                    colors = ClickableSurfaceDefaults.colors(
                        containerColor = if (isPlaying) colors.accent.copy(alpha = 0.16f) else colors.surface900.copy(alpha = 0.92f),
                        focusedContainerColor = colors.surface800
                    ),
                    shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(13.dp))
                ) {
                    Column(
                        modifier = Modifier
                            .width(152.dp)
                            .padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        M3Surface(
                            color = colors.logoTileBg,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.size(width = 96.dp, height = 50.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                ChannelLogoBadge(channel = ch, width = 84.dp, height = 42.dp, showFrame = false)
                            }
                        }
                        Text(
                            text = ch.name,
                            color = if (isPlaying) colors.accent else colors.textPrimary,
                            fontSize = if (seniorMode) 15.sp else 13.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!seniorMode) {
                            Text(
                                text = "${ch.quality} • ${ch.streams.size} nguồn",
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
}
