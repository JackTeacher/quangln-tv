package com.quangln.tv.ui.mobile

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.quangln.tv.R
import com.quangln.tv.core.data.Channel
import com.quangln.tv.core.data.FestiveTheme
import com.quangln.tv.core.data.FestiveThemeResolver
import com.quangln.tv.core.data.M3uParser
import com.quangln.tv.core.data.ProfileMode
import com.quangln.tv.core.data.UserProfile
import com.quangln.tv.ui.shared.ChannelLogoBadge
import com.quangln.tv.ui.shared.FestiveEditorialStageCard
import com.quangln.tv.ui.shared.FestiveHeaderBadge
import com.quangln.tv.ui.shared.FestiveTetLuckyEnvelopeDialog
import com.quangln.tv.ui.shared.FestiveTopCanopy
import com.quangln.tv.ui.shared.LunarCalendarUtil
import com.quangln.tv.ui.shared.ProfileAvatarView
import com.quangln.tv.ui.shared.QuanglnViewModel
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
    onOpenVod: () -> Unit = {},
    onOpenAppearance: () -> Unit = {},
    onTriggerFestiveBurst: () -> Unit = {}
) {
    val colors = LocalQuanglnColors.current
    val allChannels by viewModel.allChannels.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val activeProfile by viewModel.activeProfile.collectAsStateWithLifecycle()
    val recentIds by viewModel.recentChannelIds.collectAsStateWithLifecycle()
    val uiState by viewModel.coordinator.uiState.collectAsStateWithLifecycle()
    val liveWeather by viewModel.liveWeather.collectAsStateWithLifecycle()
    val sleepRemaining by viewModel.sleepRemainingSeconds.collectAsStateWithLifecycle()
    val epgTimeline by viewModel.epgTimeline.collectAsStateWithLifecycle()
    val footballMatches by viewModel.footballMatches.collectAsStateWithLifecycle()
    val lunar = remember { LunarCalendarUtil.getTodayLunar() }

    val baseGreeting = remember {
        when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
            in 5..10 -> "Chào buổi sáng"
            in 11..13 -> "Chào buổi trưa"
            in 14..17 -> "Chào buổi chiều"
            else -> "Chào buổi tối"
        }
    }
    val greeting = FestiveThemeResolver.greetingPrefix(colors.festiveTheme, baseGreeting)
    val hasFestive = colors.festiveTheme != FestiveTheme.NONE && colors.festiveTheme != FestiveTheme.AUTO

    var isSearchExpanded by rememberSaveable { mutableStateOf(false) }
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
    val seniorGroups = remember(groupCounts, settings.seniorMode) {
        if (!settings.seniorMode) {
            groupCounts
        } else {
            val core = listOf("Quốc gia", "Địa phương")
            groupCounts.filter { it.first in core }.ifEmpty { groupCounts }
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

    val isWideScreen = LocalConfiguration.current.screenWidthDp >= 600
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    var showQuickProfileSheet by remember { mutableStateOf(false) }
    var pinSwitchTarget by remember { mutableStateOf<UserProfile?>(null) }
    var activeLuckyWish by remember { mutableStateOf<FestiveThemeResolver.TetLuckyWish?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(if (hasFestive) Color.Transparent else colors.background950)
    ) {
        LazyColumn(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .widthIn(max = 920.dp)
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(top = if (hasFestive) 0.dp else 10.dp, bottom = 116.dp + navBarBottom),
            verticalArrangement = Arrangement.spacedBy(if (hasFestive) 12.dp else 15.dp)
        ) {
            // 0. CLEAN TOP FESTIVE CANOPY (Safely BELOW statusBarsPadding(), never covers clock/battery!)
            if (hasFestive) {
                item(key = "festive_top_canopy") {
                    FestiveTopCanopy(festiveTheme = colors.festiveTheme)
                }
            }

            // 1. G2-B FINAL COMPACT HEADER (Logo + Greeting + Search Toggle + Profile Avatar)
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Image(
                        painter = painterResource(R.drawable.quangln_brand_logo),
                        contentDescription = "QUANGLN TV",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(11.dp))
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "$greeting, ${activeProfile.name}",
                            color = colors.accent,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "QUANGLN TV",
                                color = colors.textPrimary,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 16.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (hasFestive) {
                                FestiveHeaderBadge(festiveTheme = colors.festiveTheme)
                            }
                        }
                    }

                    // Circular search toggle button (opens inline search only when tapped)
                    Surface(
                        onClick = {
                            if (isSearchExpanded) {
                                homeQuery = ""
                                isSearchExpanded = false
                            } else {
                                isSearchExpanded = true
                            }
                        },
                        color = if (isSearchExpanded) colors.accent else colors.surface900,
                        shape = CircleShape,
                        border = BorderStroke(
                            1.dp,
                            if (isSearchExpanded) colors.accent else colors.borderSubtle
                        ),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isSearchExpanded) Icons.Rounded.Close else Icons.Rounded.Search,
                                contentDescription = if (isSearchExpanded) "Đóng tìm kiếm" else "Tìm kiếm kênh",
                                tint = if (isSearchExpanded) colors.onAccent else colors.textPrimary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }

                    // Profile avatar with active online dot
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clickable { showQuickProfileSheet = true }
                    ) {
                        ProfileAvatarView(
                            avatarId = activeProfile.avatarId,
                            size = 38.dp,
                            isKids = activeProfile.resolvedMode == ProfileMode.KIDS,
                            borderColor = colors.accent,
                            borderWidth = 1.5.dp,
                            modifier = Modifier.align(Alignment.Center)
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(11.dp)
                                .background(colors.success, CircleShape)
                                .border(2.dp, colors.background950, CircleShape)
                        )
                    }
                }
            }

            // COLLAPSIBLE INLINE SEARCH BAR (shown only when search icon is tapped)
            item {
                AnimatedVisibility(
                    visible = isSearchExpanded,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    OutlinedTextField(
                        value = homeQuery,
                        onValueChange = { homeQuery = it },
                        placeholder = {
                            Text(
                                text = "Tìm nhanh VTV1, HTV7, NHK (${allChannels.size} kênh)...",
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
                                    color = colors.accent.copy(alpha = 0.16f),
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
            }

            // LIVE INLINE SEARCH RESULTS (when user types)
            if (isSearchExpanded && homeQuery.isNotBlank()) {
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
                                        Icon(
                                            Icons.Rounded.PlayArrow,
                                            contentDescription = "Xem",
                                            tint = colors.onAccent,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // 1b. SEASONAL FESTIVE EDITORIAL STAGE (Nano Banana artwork + Lottie + Countdown + Interactive CTA)
                if (hasFestive) {
                    item(key = "festive_home_banner") {
                        FestiveEditorialStageCard(
                            festiveTheme = colors.festiveTheme,
                            onTriggerCelebration = {
                                onTriggerFestiveBurst()
                                if (colors.festiveTheme == FestiveTheme.TET_2027) {
                                    activeLuckyWish = FestiveThemeResolver.TET_LUCKY_WISHES.random()
                                }
                            },
                            onChangeTheme = onOpenAppearance,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }

                // 2. ANIMATED WEATHER & SOLAR/LUNAR CALENDAR RIBBON
                item {
                    HomeAnimatedWeatherRibbon(
                        liveWeather = liveWeather,
                        lunar = lunar,
                        onClick = onOpenUtilities
                    )
                }

                // 3. G2 SPLIT 2-COLUMN BROADCAST HERO
                if (heroChannel != null) {
                    item {
                        val nowMs = System.currentTimeMillis()
                        val heroPrograms = epgTimeline[heroChannel.id].orEmpty()
                        val nowProgram = heroPrograms.firstOrNull { it.isNow(nowMs) }
                        val nextProgram = heroPrograms.firstOrNull { it.isUpcoming(nowMs) }
                        val isHeroLive = activeChannel != null && activeSlot?.isPaused == false && activeChannel.id == heroChannel.id
                        val latencyMs = activeSlot?.takeIf { isHeroLive }?.activeStream?.latencyMs
                            ?: heroChannel.streams.minOfOrNull { it.latencyMs }
                        HomeSplitBroadcastHero(
                            channel = heroChannel,
                            nowProgram = nowProgram,
                            nextProgram = nextProgram,
                            latencyMs = latencyMs,
                            isPlayingNow = isHeroLive,
                            isFavorite = heroChannel.id in settings.favoriteIds,
                            seniorMode = settings.seniorMode,
                            onWatch = { onWatchChannel(heroChannel) },
                            onNextChannel = {
                                if (activeChannel != null && activeSlot?.isPaused == false) {
                                    viewModel.zapRelative(1)
                                } else {
                                    heroOffset += 1
                                }
                            },
                            onToggleFavorite = { viewModel.toggleFavorite(heroChannel.id) }
                        )
                    }
                }

                // 4. VIVID 50/50 BENTO CARDS (BÓNG ĐÁ & KHO PHIM VOD)
                item {
                    HomeFeatureBentoRow(
                        footballMatches = footballMatches,
                        onOpenFootball = onOpenFootball,
                        onOpenVod = onOpenVod
                    )
                }

                // 5. QUICK-ZAP 4x2 POPULAR GRID ("Xem nhanh — Chạm là mở")
                if (quickZapChannels.isNotEmpty()) {
                    item {
                        HomeSectionHeader(
                            icon = Icons.Rounded.Bolt,
                            title = "Xem nhanh — Chạm là mở",
                            actionLabel = "Tất cả",
                            onAction = { onOpenCategory("Tất cả") }
                        )
                        Spacer(Modifier.height(9.dp))
                        HomeQuickZapGrid(
                            channels = quickZapChannels,
                            activeChannelId = activeChannel?.id,
                            isWideScreen = isWideScreen,
                            onWatchChannel = onWatchChannel
                        )
                    }
                }

                // 6. COLORFUL CATEGORY STRIP
                if (seniorGroups.isNotEmpty()) {
                    item {
                        HomeSectionHeader(
                            icon = Icons.Rounded.Category,
                            title = "Thể loại truyền hình",
                            actionLabel = null,
                            onAction = {}
                        )
                        Spacer(Modifier.height(8.dp))
                        HomeColorfulCategoryStrip(
                            groupCounts = seniorGroups,
                            onOpenCategory = onOpenCategory
                        )
                    }
                }

                // 7. RECENTLY WATCHED RAIL WITH LIVE PROGRESS BAR
                if (recentChannels.isNotEmpty()) {
                    item {
                        HomeSectionHeader(
                            icon = Icons.Rounded.History,
                            title = "Vừa xem gần đây",
                            actionLabel = "Xem thêm",
                            onAction = { onOpenCategory("Vừa xem") }
                        )
                        Spacer(Modifier.height(8.dp))
                        HomeRecentChannelRail(
                            channels = recentChannels,
                            activeChannelId = activeChannel?.id,
                            epgTimeline = epgTimeline,
                            onWatchChannel = onWatchChannel
                        )
                    }
                }

                // 8. FAVORITE CHANNELS RAIL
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
                                Icon(
                                    Icons.Rounded.FavoriteBorder,
                                    contentDescription = null,
                                    tint = colors.danger,
                                    modifier = Modifier.size(22.dp)
                                )
                                Text(
                                    text = "Nhấn biểu tượng tim ♡ ở kênh bất kỳ để ghim vào danh sách xem nhanh.",
                                    color = colors.textSecondary,
                                    fontSize = 12.5.sp,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    } else {
                        HomeChannelCardRail(
                            channels = favoriteChannels,
                            activeChannelId = activeChannel?.id,
                            showFavoriteBadge = true,
                            onClickChannel = onWatchChannel
                        )
                    }
                }

                // 9. NEWS & INTERNATIONAL RAIL
                if (newsIntlChannels.isNotEmpty()) {
                    item {
                        HomeSectionHeader(
                            icon = Icons.Rounded.Public,
                            title = "Tin tức & Quốc tế",
                            actionLabel = "Mở nhóm",
                            onAction = { onOpenCategory("Quốc tế") }
                        )
                        Spacer(Modifier.height(8.dp))
                        HomeChannelCardRail(
                            channels = newsIntlChannels,
                            activeChannelId = activeChannel?.id,
                            showFavoriteBadge = false,
                            onClickChannel = onWatchChannel
                        )
                    }
                }

                // 10. COMPACT QUICK UTILITIES ROW (No duplicate Weather/Lunar!)
                item {
                    HomeCompactUtilitiesRow(
                        sleepRemainingSeconds = sleepRemaining,
                        dvrCount = settings.dvrRecords.size,
                        onOpenUtilities = onOpenUtilities
                    )
                }
            }
        }
    }

    activeLuckyWish?.let { wish ->
        FestiveTetLuckyEnvelopeDialog(
            wish = wish,
            onDrawAnother = {
                onTriggerFestiveBurst()
                val others = FestiveThemeResolver.TET_LUCKY_WISHES.filter { it.badge != wish.badge }
                activeLuckyWish = (if (others.isNotEmpty()) others else FestiveThemeResolver.TET_LUCKY_WISHES).random()
            },
            onDismiss = { activeLuckyWish = null }
        )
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
