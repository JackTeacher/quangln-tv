package com.quangln.tv.ui.mobile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddLink
import androidx.compose.material.icons.rounded.CastConnected
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.quangln.tv.core.data.Channel
import com.quangln.tv.core.data.FootballMatch
import com.quangln.tv.core.data.FootballRepository
import com.quangln.tv.ui.shared.ChannelLogoBadge
import com.quangln.tv.ui.shared.ChannelQualityBadge
import com.quangln.tv.ui.shared.QuanglnViewModel
import com.quangln.tv.ui.theme.LocalQuanglnColors

private enum class MobileFootballTab { MATCHES, STANDINGS, CHANNELS }

@Composable
fun MobileFootballScreen(
    viewModel: QuanglnViewModel,
    onWatchChannel: (Channel) -> Unit,
    onBack: () -> Unit,
    showBackButton: Boolean = true
) {
    val colors = LocalQuanglnColors.current
    val configuration = LocalConfiguration.current
    val channelCols = if (configuration.screenWidthDp >= 640) 3 else 2
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val listBottomPad = if (showBackButton) 16.dp else 136.dp + navBarBottom

    val selectedLeague by viewModel.footballSelectedLeague.collectAsStateWithLifecycle()
    val matches by viewModel.footballMatches.collectAsStateWithLifecycle()
    val standings by viewModel.footballStandings.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoadingFootball.collectAsStateWithLifecycle()
    val errorMsg by viewModel.footballError.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val allChannels by viewModel.allChannels.collectAsStateWithLifecycle()

    val footballChannels = remember(allChannels) { viewModel.getFootballLiveChannels() }
    val reminderKeys = remember(settings.reminders) { settings.reminders.mapTo(HashSet()) { it.key } }

    var activeTab by remember { mutableStateOf(MobileFootballTab.MATCHES) }
    var showAddLinkDialog by remember { mutableStateOf(false) }
    var customMatchName by remember { mutableStateOf("") }
    var customMatchUrl by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        viewModel.loadFootballLeague()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background950)
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .widthIn(max = 860.dp)
                .fillMaxSize()
                .statusBarsPadding()
                .then(if (showBackButton) Modifier.navigationBarsPadding() else Modifier)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // 1. TOP HEADER BAR
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (showBackButton) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Quay lại", tint = colors.textPrimary)
                        }
                    }
                    Icon(Icons.Rounded.SportsSoccer, contentDescription = null, tint = colors.accent, modifier = Modifier.size(22.dp))
                    Column {
                        Text(
                            text = "Trung tâm Bóng đá",
                            color = colors.textPrimary,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 17.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Lịch đấu • Tỉ số LIVE • ${footballChannels.size} kênh thể thao",
                            color = colors.textSecondary,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Surface(
                        onClick = { showAddLinkDialog = true },
                        color = colors.accent.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(9.dp),
                        border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Rounded.AddLink, contentDescription = null, tint = colors.accent, modifier = Modifier.size(15.dp))
                            Text("Link trận", color = colors.accent, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    IconButton(onClick = { viewModel.loadFootballLeague(selectedLeague, forceRefresh = true) }) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Làm mới", tint = colors.textPrimary)
                    }
                }
            }

            // 2. MODE TABS
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MobileTabChip(
                    label = "Lịch & Tỉ số",
                    selected = activeTab == MobileFootballTab.MATCHES,
                    modifier = Modifier.weight(1f),
                    onClick = { activeTab = MobileFootballTab.MATCHES }
                )
                MobileTabChip(
                    label = "Bảng XH",
                    selected = activeTab == MobileFootballTab.STANDINGS,
                    modifier = Modifier.weight(1f),
                    onClick = { activeTab = MobileFootballTab.STANDINGS }
                )
                MobileTabChip(
                    label = "Kênh 24/7",
                    selected = activeTab == MobileFootballTab.CHANNELS,
                    modifier = Modifier.weight(1f),
                    onClick = { activeTab = MobileFootballTab.CHANNELS }
                )
            }

            // 3. ALL 16 LEAGUES FILTER STRIP
            if (activeTab != MobileFootballTab.CHANNELS) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    contentPadding = PaddingValues(vertical = 2.dp)
                ) {
                    items(FootballRepository.supportedLeagues, key = { it.slug }) { lg ->
                        val selected = lg.slug == selectedLeague.slug
                        Surface(
                            onClick = { viewModel.loadFootballLeague(lg) },
                            color = if (selected) colors.accent else colors.surface900,
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(1.dp, if (selected) colors.accent else colors.borderSubtle)
                        ) {
                            Text(
                                text = lg.displayName,
                                color = if (selected) colors.onAccent else colors.textPrimary,
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            // 4. CONTENT AREA
            when (activeTab) {
                MobileFootballTab.MATCHES -> {
                    when {
                        isLoading && matches.isEmpty() -> {
                            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    CircularProgressIndicator(color = colors.accent)
                                    Text("Đang tải lịch thi đấu...", color = colors.textSecondary, fontSize = 13.sp)
                                }
                            }
                        }
                        errorMsg != null && matches.isEmpty() -> {
                            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(errorMsg.orEmpty(), color = colors.warning, fontSize = 13.sp, textAlign = TextAlign.Center)
                                    OutlinedButton(onClick = { viewModel.loadFootballLeague(selectedLeague, forceRefresh = true) }) {
                                        Text("Thử lại", color = colors.accent)
                                    }
                                }
                            }
                        }
                        matches.isEmpty() -> {
                            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Rounded.SportsSoccer, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(36.dp))
                                    Text(
                                        text = "Chưa có trận đấu hôm nay ở ${selectedLeague.displayName}",
                                        color = colors.textPrimary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        textAlign = TextAlign.Center
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(onClick = { viewModel.loadFootballLeague(selectedLeague, forceRefresh = true) }) {
                                            Text("Tải lại", color = colors.accent)
                                        }
                                        OutlinedButton(onClick = { activeTab = MobileFootballTab.CHANNELS }) {
                                            Text("Xem Kênh 24/7", color = colors.textPrimary)
                                        }
                                    }
                                }
                            }
                        }
                        else -> {
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                contentPadding = PaddingValues(bottom = listBottomPad),
                                modifier = Modifier.weight(1f)
                            ) {
                                items(matches, key = { it.id }) { match ->
                                    val suggestedCh = remember(allChannels, match.id) {
                                        viewModel.resolveChannelForMatch(match)
                                    }
                                    val hasReminder = "fb_${match.id}" in reminderKeys
                                    MobileMatchCard(
                                        match = match,
                                        suggestedChannel = suggestedCh,
                                        hasReminder = hasReminder,
                                        onWatch = { ch -> onWatchChannel(ch) },
                                        onToggleReminder = { viewModel.toggleFootballMatchReminder(match) },
                                        onCastTv = { ch -> viewModel.castChannelToLastTv(ch) }
                                    )
                                }
                            }
                        }
                    }
                }

                MobileFootballTab.STANDINGS -> {
                    Column(modifier = Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = if (selectedLeague.hasStandings) {
                                "Bảng xếp hạng: ${selectedLeague.displayName}"
                            } else {
                                "Bảng xếp hạng: Ngoại hạng Anh"
                            },
                            color = colors.accent,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )

                        if (standings.isEmpty()) {
                            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                                if (isLoading) {
                                    CircularProgressIndicator(color = colors.accent)
                                } else {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text("Chưa có dữ liệu bảng xếp hạng", color = colors.textSecondary, fontSize = 13.sp)
                                        OutlinedButton(onClick = { viewModel.loadFootballLeague(selectedLeague, forceRefresh = true) }) {
                                            Text("Tải lại", color = colors.accent)
                                        }
                                    }
                                }
                            }
                        } else {
                            Surface(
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
                                            .padding(horizontal = 12.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("#", color = colors.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(26.dp))
                                        Text("Đội bóng", color = colors.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                        Text("Tr", color = colors.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.width(30.dp))
                                        Text("HS", color = colors.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.width(38.dp))
                                        Text("Đ", color = colors.accent, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.End, modifier = Modifier.width(34.dp))
                                    }
                                    LazyColumn(
                                        contentPadding = PaddingValues(bottom = listBottomPad),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        itemsIndexed(
                                            standings,
                                            key = { idx, row -> "${idx}_${row.groupName}_${row.rank}_${row.teamName}" }
                                        ) { idx, row ->
                                            val showGroupHeader = row.groupName.isNotBlank() &&
                                                (idx == 0 || standings[idx - 1].groupName != row.groupName)
                                            Column(modifier = Modifier.fillMaxWidth()) {
                                                if (showGroupHeader) {
                                                    Text(
                                                        text = row.groupName,
                                                        color = colors.accent,
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .background(colors.surface800.copy(alpha = 0.65f))
                                                            .padding(horizontal = 12.dp, vertical = 5.dp)
                                                    )
                                                }
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        text = row.rank.toString(),
                                                        color = if (row.rank <= 4) colors.accent else colors.textSecondary,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        fontFamily = FontFamily.Monospace,
                                                        fontSize = 12.5.sp,
                                                        modifier = Modifier.width(26.dp)
                                                    )
                                                    Row(
                                                        modifier = Modifier.weight(1f),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                                                    ) {
                                                        MobileClubCrest(url = row.teamLogo, fallback = row.teamName.take(3), size = 20.dp)
                                                        Text(
                                                            text = row.teamName,
                                                            color = colors.textPrimary,
                                                            fontWeight = FontWeight.SemiBold,
                                                            fontSize = 12.5.sp,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                    Text(row.played, color = colors.textSecondary, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.width(30.dp))
                                                    Text(row.goalDiff, color = colors.textSecondary, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.width(38.dp))
                                                    Text(row.points, color = colors.accent, fontWeight = FontWeight.ExtraBold, fontSize = 12.5.sp, textAlign = TextAlign.End, modifier = Modifier.width(34.dp))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                MobileFootballTab.CHANNELS -> {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(channelCols),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = listBottomPad),
                        modifier = Modifier.weight(1f)
                    ) {
                        items(footballChannels, key = { "mob_fb_ch_${it.id}" }) { ch ->
                            Surface(
                                onClick = { onWatchChannel(ch) },
                                color = colors.surface900,
                                shape = RoundedCornerShape(13.dp),
                                border = BorderStroke(1.dp, colors.borderSubtle)
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    ChannelLogoBadge(channel = ch, width = 62.dp, height = 40.dp, cornerRadius = 8.dp)
                                    Text(
                                        text = ch.name,
                                        color = colors.textPrimary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        ChannelQualityBadge(ch.quality)
                                        Text("${ch.streams.size} nguồn", color = colors.textSecondary, fontSize = 10.5.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddLinkDialog) {
        AlertDialog(
            onDismissRequest = { showAddLinkDialog = false },
            containerColor = colors.surface900,
            titleContentColor = colors.textPrimary,
            textContentColor = colors.textSecondary,
            title = { Text("Thêm link xem trận đấu", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = customMatchName,
                        onValueChange = { customMatchName = it },
                        label = { Text("Tên trận đấu (tùy chọn)") },
                        placeholder = { Text("VD: Arsenal vs Liverpool") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = colors.accent,
                            unfocusedBorderColor = colors.borderSubtle,
                            focusedTextColor = colors.textPrimary,
                            unfocusedTextColor = colors.textPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = customMatchUrl,
                        onValueChange = { customMatchUrl = it },
                        label = { Text("Link HLS (.m3u8)") },
                        placeholder = { Text("https://.../stream.m3u8") },
                        singleLine = true,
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
                        val added = viewModel.addCustomFootballStreamAndPlay(customMatchName, customMatchUrl)
                        if (added != null) {
                            showAddLinkDialog = false
                            customMatchName = ""
                            customMatchUrl = ""
                            onWatchChannel(added)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)
                ) {
                    Text("Xem ngay", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddLinkDialog = false }) {
                    Text("Đóng", color = colors.textSecondary)
                }
            }
        )
    }
}

@Composable
private fun MobileTabChip(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    Surface(
        onClick = onClick,
        color = if (selected) colors.accent else colors.surface900,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, if (selected) colors.accent else colors.borderSubtle),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier.padding(vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                color = if (selected) colors.onAccent else colors.textPrimary,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun MobileMatchCard(
    match: FootballMatch,
    suggestedChannel: Channel?,
    hasReminder: Boolean,
    onWatch: (Channel) -> Unit,
    onToggleReminder: () -> Unit,
    onCastTv: (Channel) -> Unit
) {
    val colors = LocalQuanglnColors.current
    Surface(
        color = colors.surface900,
        shape = RoundedCornerShape(15.dp),
        border = BorderStroke(
            if (match.isLive) 1.3.dp else 1.dp,
            if (match.isLive) colors.danger.copy(alpha = 0.6f) else colors.borderSubtle
        )
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = match.leagueName,
                    color = colors.textSecondary,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    color = if (match.isLive) colors.danger.copy(alpha = 0.18f) else colors.surface800,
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
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    MobileClubCrest(url = match.homeLogo, fallback = match.homeShort, size = 32.dp)
                    Text(
                        text = match.homeTeam,
                        color = colors.textPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.5.sp,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    color = colors.surface800,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, colors.borderSubtle)
                ) {
                    Text(
                        text = if (match.isScheduled) "vs" else "${match.homeScore} - ${match.awayScore}",
                        color = if (match.isLive) colors.textPrimary else colors.accent,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 15.sp,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    MobileClubCrest(url = match.awayLogo, fallback = match.awayShort, size = 32.dp)
                    Text(
                        text = match.awayTeam,
                        color = colors.textPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.5.sp,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (suggestedChannel != null) {
                    Button(
                        onClick = { onWatch(suggestedChannel) },
                        colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f).height(36.dp)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = suggestedChannel.name,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                OutlinedButton(
                    onClick = onToggleReminder,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.height(36.dp)
                ) {
                    Icon(
                        imageVector = if (hasReminder) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsNone,
                        contentDescription = "Nhắc",
                        tint = if (hasReminder) colors.warning else colors.textPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                }
                if (suggestedChannel != null) {
                    OutlinedButton(
                        onClick = { onCastTv(suggestedChannel) },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.height(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CastConnected,
                            contentDescription = "Phát lên TV",
                            tint = colors.accent,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MobileClubCrest(
    url: String,
    fallback: String,
    size: Dp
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
        Surface(
            color = colors.surface800,
            shape = CircleShape,
            border = BorderStroke(1.dp, colors.borderSubtle),
            modifier = Modifier.size(size)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = fallback.take(3),
                    color = colors.accent,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }
    }
}
