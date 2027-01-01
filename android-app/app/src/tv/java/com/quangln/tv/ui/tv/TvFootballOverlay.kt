package com.quangln.tv.ui.tv

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface as M3Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Surface as TvSurface
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.quangln.tv.core.data.Channel
import com.quangln.tv.core.data.FootballLeague
import com.quangln.tv.core.data.FootballMatch
import com.quangln.tv.core.data.FootballRepository
import com.quangln.tv.ui.shared.ChannelLogoBadge
import com.quangln.tv.ui.shared.ChannelQualityBadge
import com.quangln.tv.ui.shared.FootballLeagueEmblemBadge
import com.quangln.tv.ui.shared.QuanglnViewModel
import com.quangln.tv.ui.theme.LocalQuanglnColors
import kotlinx.coroutines.delay

private enum class TvFootballTab { MATCHES, STANDINGS, CHANNELS }

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun TvFootballLeaguePill(
    league: FootballLeague,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    TvSurface(
        onClick = onClick,
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.04f),
        border = ClickableSurfaceDefaults.border(
            border = Border(
                BorderStroke(1.dp, if (selected) colors.accent else colors.borderSubtle),
                shape = RoundedCornerShape(999.dp)
            ),
            focusedBorder = Border(
                BorderStroke(2.5.dp, colors.accent),
                shape = RoundedCornerShape(999.dp)
            )
        ),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (selected) colors.accent else colors.surface900,
            focusedContainerColor = if (selected) colors.accent else colors.surface800
        ),
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(999.dp))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FootballLeagueEmblemBadge(
                league = league,
                outerSize = 24.dp,
                selected = selected,
                ringWidth = 1.5.dp
            )
            Text(
                text = league.displayName,
                color = if (selected) colors.onAccent else colors.textPrimary,
                fontSize = 12.5.sp,
                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun TvFootballOverlay(
    viewModel: QuanglnViewModel,
    focusRestoreTick: Int = 0,
    onWatchChannel: (Channel) -> Unit,
    onClose: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    val selectedLeague by viewModel.footballSelectedLeague.collectAsStateWithLifecycle()
    val matches by viewModel.footballMatches.collectAsStateWithLifecycle()
    val standings by viewModel.footballStandings.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoadingFootball.collectAsStateWithLifecycle()
    val errorMsg by viewModel.footballError.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val allChannels by viewModel.allChannels.collectAsStateWithLifecycle()

    val footballChannels = remember(allChannels) { viewModel.getFootballLiveChannels() }
    val reminderKeys = remember(settings.reminders) { settings.reminders.mapTo(HashSet()) { it.key } }

    var activeTab by remember { mutableStateOf(TvFootballTab.MATCHES) }
    var focusedActionMatch by remember { mutableStateOf<FootballMatch?>(null) }
    val firstFocus = remember { FocusRequester() }
    val modalWatchFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        viewModel.loadFootballLeague()
    }

    LaunchedEffect(focusRestoreTick, activeTab, focusedActionMatch) {
        delay(80)
        if (focusedActionMatch != null) {
            runCatching { modalWatchFocus.requestFocus() }
        } else {
            runCatching { firstFocus.requestFocus() }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(colors.background950.copy(alpha = 0.96f), colors.background950.copy(alpha = 0.98f))
                )
            )
            .padding(horizontal = 34.dp, vertical = 22.dp)
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type == KeyEventType.KeyDown && (keyEvent.key == Key.Back || keyEvent.key == Key.Escape)) {
                    if (focusedActionMatch != null) {
                        focusedActionMatch = null
                        true
                    } else {
                        onClose()
                        true
                    }
                } else {
                    false
                }
            }
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. TOP HEADER BAR
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SportsSoccer,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(28.dp)
                    )
                    Column {
                        Text(
                            text = "TRUNG TÂM BÓNG ĐÁ",
                            color = colors.textPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "Lịch thi đấu • Tỉ số LIVE • Bảng xếp hạng • ${footballChannels.size} kênh thể thao",
                            color = colors.textSecondary,
                            fontSize = 11.5.sp
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    TvFocusButton(
                        label = "Lịch & Tỉ số",
                        selected = activeTab == TvFootballTab.MATCHES,
                        modifier = Modifier.focusRequester(firstFocus),
                        onClick = { activeTab = TvFootballTab.MATCHES }
                    )
                    TvFocusButton(
                        label = "Bảng xếp hạng",
                        selected = activeTab == TvFootballTab.STANDINGS,
                        onClick = { activeTab = TvFootballTab.STANDINGS }
                    )
                    TvFocusButton(
                        label = "Kênh 24/7",
                        selected = activeTab == TvFootballTab.CHANNELS,
                        onClick = { activeTab = TvFootballTab.CHANNELS }
                    )
                    TvFocusButton(
                        label = if (isLoading) "Đang tải..." else "Làm mới",
                        onClick = { viewModel.loadFootballLeague(selectedLeague, forceRefresh = true) }
                    )
                    TvFocusButton(
                        label = "Đóng",
                        onClick = onClose
                    )
                }
            }

            // 2. ALL 16 LEAGUES STRIP
            if (activeTab != TvFootballTab.CHANNELS) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(FootballRepository.supportedLeagues, key = { it.slug }) { lg ->
                        TvFootballLeaguePill(
                            league = lg,
                            selected = lg.slug == selectedLeague.slug,
                            onClick = { viewModel.loadFootballLeague(lg) }
                        )
                    }
                }
            }

            // 3. CONTENT BODY
            when (activeTab) {
                TvFootballTab.MATCHES -> {
                    when {
                        isLoading && matches.isEmpty() -> {
                            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    CircularProgressIndicator(color = colors.accent)
                                    Text("Đang tải lịch thi đấu & tỉ số trực tiếp...", color = colors.textSecondary, fontSize = 13.sp)
                                }
                            }
                        }
                        errorMsg != null && matches.isEmpty() -> {
                            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text(errorMsg.orEmpty(), color = colors.warning, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                    TvFocusButton(
                                        label = "Thử tải lại",
                                        onClick = { viewModel.loadFootballLeague(selectedLeague, forceRefresh = true) }
                                    )
                                }
                            }
                        }
                        matches.isEmpty() -> {
                            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Rounded.SportsSoccer, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(40.dp))
                                    Text(
                                        text = "Chưa có trận đấu hôm nay ở giải ${selectedLeague.displayName}",
                                        color = colors.textPrimary,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Chọn giải khác phía trên hoặc chuyển sang tab Kênh 24/7 để xem trực tiếp",
                                        color = colors.textSecondary,
                                        fontSize = 12.sp
                                    )
                                    TvFocusButton(
                                        label = "Tải lại",
                                        onClick = { viewModel.loadFootballLeague(selectedLeague, forceRefresh = true) }
                                    )
                                }
                            }
                        }
                        else -> {
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(2),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                items(matches, key = { it.id }) { match ->
                                    val suggestedCh = remember(allChannels, match.id) {
                                        viewModel.resolveChannelForMatch(match)
                                    }
                                    val hasReminder = "fb_${match.id}" in reminderKeys
                                    TvFootballMatchCard(
                                        match = match,
                                        suggestedChannelName = suggestedCh?.name ?: "Kênh thể thao",
                                        hasReminder = hasReminder,
                                        onClick = { focusedActionMatch = match }
                                    )
                                }
                            }
                        }
                    }
                }

                TvFootballTab.STANDINGS -> {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (selectedLeague.hasStandings) {
                                "Bảng xếp hạng: ${selectedLeague.displayName}"
                            } else {
                                "Bảng xếp hạng: Ngoại hạng Anh (giải đang chọn là cúp loại trực tiếp)"
                            },
                            color = colors.accent,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold
                        )

                        if (standings.isEmpty()) {
                            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                                if (isLoading) {
                                    CircularProgressIndicator(color = colors.accent)
                                } else {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text("Chưa có dữ liệu bảng xếp hạng cho giải này", color = colors.textSecondary, fontSize = 13.sp)
                                        TvFocusButton(
                                            label = "Tải lại",
                                            onClick = { viewModel.loadFootballLeague(selectedLeague, forceRefresh = true) }
                                        )
                                    }
                                }
                            }
                        } else {
                            M3Surface(
                                color = colors.surface900,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, colors.borderSubtle),
                                modifier = Modifier.weight(1f).fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.fillMaxSize()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(colors.surface800)
                                            .padding(horizontal = 16.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("#", color = colors.textSecondary, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(34.dp))
                                        Text("Đội bóng", color = colors.textSecondary, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                        Text("Trận", color = colors.textSecondary, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.width(52.dp))
                                        Text("T-H-B", color = colors.textSecondary, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.width(72.dp))
                                        Text("HS", color = colors.textSecondary, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.width(52.dp))
                                        Text("Điểm", color = colors.accent, fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.End, modifier = Modifier.width(54.dp))
                                    }

                                    LazyColumn(
                                        contentPadding = PaddingValues(vertical = 4.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        itemsIndexed(
                                            standings,
                                            key = { idx, row -> "${idx}_${row.groupName}_${row.rank}_${row.teamName}" }
                                        ) { idx, row ->
                                            val rankColor = if (row.rank <= 4) colors.accent else colors.textSecondary
                                            val showGroupHeader = row.groupName.isNotBlank() &&
                                                (idx == 0 || standings[idx - 1].groupName != row.groupName)
                                            Column(modifier = Modifier.fillMaxWidth()) {
                                                if (showGroupHeader) {
                                                    Text(
                                                        text = row.groupName,
                                                        color = colors.accent,
                                                        fontSize = 11.5.sp,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .background(colors.surface800.copy(alpha = 0.65f))
                                                            .padding(horizontal = 16.dp, vertical = 6.dp)
                                                    )
                                                }
                                                TvSurface(
                                                    onClick = {},
                                                    scale = ClickableSurfaceDefaults.scale(focusedScale = 1.015f),
                                                    border = ClickableSurfaceDefaults.border(
                                                        border = Border(BorderStroke(0.dp, Color.Transparent), shape = RoundedCornerShape(8.dp)),
                                                        focusedBorder = Border(BorderStroke(2.dp, colors.accent), shape = RoundedCornerShape(8.dp))
                                                    ),
                                                    colors = ClickableSurfaceDefaults.colors(
                                                        containerColor = Color.Transparent,
                                                        focusedContainerColor = colors.surface800
                                                    ),
                                                    shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(8.dp)),
                                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)
                                                ) {
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Text(
                                                            text = row.rank.toString(),
                                                            color = rankColor,
                                                            fontWeight = FontWeight.ExtraBold,
                                                            fontFamily = FontFamily.Monospace,
                                                            fontSize = 13.sp,
                                                            modifier = Modifier.width(34.dp)
                                                        )
                                                        Row(
                                                            modifier = Modifier.weight(1f),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                        ) {
                                                            TeamCrestIcon(url = row.teamLogo, fallback = row.teamName.take(3), size = 22.dp)
                                                            Text(
                                                                text = row.teamName,
                                                                color = colors.textPrimary,
                                                                fontWeight = FontWeight.SemiBold,
                                                                fontSize = 13.sp,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                        }
                                                        Text(row.played, color = colors.textSecondary, fontSize = 12.5.sp, textAlign = TextAlign.Center, modifier = Modifier.width(52.dp))
                                                        Text("${row.wins}-${row.draws}-${row.losses}", color = colors.textSecondary, fontSize = 12.5.sp, textAlign = TextAlign.Center, modifier = Modifier.width(72.dp))
                                                        Text(row.goalDiff, color = colors.textSecondary, fontSize = 12.5.sp, textAlign = TextAlign.Center, modifier = Modifier.width(52.dp))
                                                        Text(row.points, color = colors.accent, fontWeight = FontWeight.ExtraBold, fontSize = 13.5.sp, textAlign = TextAlign.End, modifier = Modifier.width(54.dp))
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

                TvFootballTab.CHANNELS -> {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        itemsIndexed(footballChannels, key = { _, ch -> "fb_ch_${ch.id}" }) { _, ch ->
                            val brandColor = parseChannelBrandColor(ch.color, colors.accent)
                            TvSurface(
                                onClick = { onWatchChannel(ch) },
                                scale = ClickableSurfaceDefaults.scale(focusedScale = 1.05f),
                                glow = rememberBrandFocusGlow(brandColor),
                                border = ClickableSurfaceDefaults.border(
                                    border = Border(BorderStroke(1.dp, colors.borderSubtle), shape = RoundedCornerShape(14.dp)),
                                    focusedBorder = Border(BorderStroke(3.dp, colors.accent), shape = RoundedCornerShape(14.dp))
                                ),
                                colors = ClickableSurfaceDefaults.colors(
                                    containerColor = colors.surface900,
                                    focusedContainerColor = colors.surface800
                                ),
                                shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(14.dp))
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    ChannelLogoBadge(channel = ch, width = 62.dp, height = 42.dp, cornerRadius = 9.dp)
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(
                                            text = ch.name,
                                            color = colors.textPrimary,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.5.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                            ChannelQualityBadge(ch.quality)
                                            Text(
                                                text = "${ch.streams.size} nguồn",
                                                color = colors.textSecondary,
                                                fontSize = 11.sp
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

        // MATCH ACTION MODAL OVERLAY (Watch Suggested Channel or Toggle Reminder)
        val picked = focusedActionMatch
        if (picked != null) {
            val suggestedCh = remember(allChannels, picked.id) { viewModel.resolveChannelForMatch(picked) }
            val hasRem = "fb_${picked.id}" in reminderKeys
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.68f)),
                contentAlignment = Alignment.Center
            ) {
                M3Surface(
                    color = colors.surface900,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(2.dp, colors.accent),
                    modifier = Modifier.widthIn(min = 380.dp, max = 520.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            text = "${picked.homeTeam} vs ${picked.awayTeam}",
                            color = colors.textPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${picked.leagueName} • ${picked.clockLabel}",
                            color = colors.accent,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (suggestedCh != null) {
                                TvFocusButton(
                                    label = "▶ Xem ngay trên ${suggestedCh.name}",
                                    selected = true,
                                    modifier = Modifier.fillMaxWidth().focusRequester(modalWatchFocus),
                                    onClick = {
                                        focusedActionMatch = null
                                        onWatchChannel(suggestedCh)
                                    }
                                )
                            }
                            TvFocusButton(
                                label = if (hasRem) "🔕 Hủy hẹn nhắc trận đấu" else "🔔 Hẹn nhắc trước giờ bóng lăn",
                                modifier = Modifier.fillMaxWidth().let {
                                    if (suggestedCh == null) it.focusRequester(modalWatchFocus) else it
                                },
                                onClick = {
                                    viewModel.toggleFootballMatchReminder(picked)
                                }
                            )
                            TvFocusButton(
                                label = "Mở danh sách Kênh Bóng đá 24/7",
                                modifier = Modifier.fillMaxWidth(),
                                onClick = {
                                    focusedActionMatch = null
                                    activeTab = TvFootballTab.CHANNELS
                                }
                            )
                            TvFocusButton(
                                label = "Đóng (BACK)",
                                modifier = Modifier.fillMaxWidth(),
                                onClick = { focusedActionMatch = null }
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
private fun TvFootballMatchCard(
    match: FootballMatch,
    suggestedChannelName: String,
    hasReminder: Boolean,
    onClick: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    TvSurface(
        onClick = onClick,
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.035f),
        glow = rememberBrandFocusGlow(colors.accent),
        border = ClickableSurfaceDefaults.border(
            border = Border(
                BorderStroke(
                    if (match.isLive) 1.5.dp else 1.dp,
                    if (match.isLive) colors.danger.copy(alpha = 0.65f) else colors.borderSubtle
                ),
                shape = RoundedCornerShape(15.dp)
            ),
            focusedBorder = Border(BorderStroke(3.dp, colors.accent), shape = RoundedCornerShape(15.dp))
        ),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = colors.surface900.copy(alpha = 0.94f),
            focusedContainerColor = colors.surface800
        ),
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(15.dp))
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = match.leagueName,
                    color = colors.textSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (hasReminder) {
                        Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = colors.warning, modifier = Modifier.size(14.dp))
                    }
                    M3Surface(
                        color = if (match.isLive) colors.danger.copy(alpha = 0.22f) else colors.surface800,
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            if (match.isLive) {
                                Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(colors.danger))
                            }
                            Text(
                                text = match.clockLabel,
                                color = if (match.isLive) colors.danger else colors.accent,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TeamCrestIcon(url = match.homeLogo, fallback = match.homeShort, size = 30.dp)
                    Text(
                        text = match.homeTeam,
                        color = colors.textPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                M3Surface(
                    color = colors.surface800,
                    shape = RoundedCornerShape(9.dp),
                    border = BorderStroke(1.dp, if (match.isLive) colors.danger.copy(alpha = 0.45f) else colors.borderSubtle)
                ) {
                    Text(
                        text = if (match.isScheduled) "vs" else "${match.homeScore} - ${match.awayScore}",
                        color = if (match.isLive) colors.textPrimary else colors.accent,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 15.sp,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }

                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
                ) {
                    Text(
                        text = match.awayTeam,
                        color = colors.textPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.5.sp,
                        textAlign = TextAlign.End,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    TeamCrestIcon(url = match.awayLogo, fallback = match.awayShort, size = 30.dp)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "▶ Kênh gợi ý: $suggestedChannelName",
                    color = colors.accent,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "OK: Tùy chọn",
                    color = colors.textSecondary,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Composable
private fun TeamCrestIcon(
    url: String,
    fallback: String,
    size: androidx.compose.ui.unit.Dp
) {
    val colors = LocalQuanglnColors.current
    val context = LocalContext.current
    if (url.isNotBlank()) {
        val req = remember(url, context) {
            ImageRequest.Builder(context)
                .data(url)
                .crossfade(true)
                .build()
        }
        AsyncImage(
            model = req,
            contentDescription = fallback,
            contentScale = ContentScale.Fit,
            modifier = Modifier.size(size)
        )
    } else {
        M3Surface(
            color = colors.surface800,
            shape = CircleShape,
            border = BorderStroke(1.dp, colors.borderSubtle),
            modifier = Modifier.size(size)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = fallback.take(3),
                    color = colors.accent,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }
    }
}
