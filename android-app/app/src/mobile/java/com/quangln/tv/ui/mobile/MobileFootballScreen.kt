package com.quangln.tv.ui.mobile

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.quangln.tv.core.data.Channel
import com.quangln.tv.core.data.FootballRepository
import com.quangln.tv.ui.shared.FootballLeagueEmblemBadge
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
    val listBottomPad = if (showBackButton) 24.dp else 148.dp + navBarBottom

    val selectedLeague by viewModel.footballSelectedLeague.collectAsStateWithLifecycle()
    val matches by viewModel.footballMatches.collectAsStateWithLifecycle()
    val standings by viewModel.footballStandings.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoadingFootball.collectAsStateWithLifecycle()
    val errorMsg by viewModel.footballError.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val allChannels by viewModel.allChannels.collectAsStateWithLifecycle()

    val footballChannels = remember(allChannels) { viewModel.getFootballLiveChannels() }
    val reminderKeys = remember(settings.reminders) { settings.reminders.mapTo(HashSet()) { it.key } }

    var activeTabName by rememberSaveable { mutableStateOf(MobileFootballTab.MATCHES.name) }
    val activeTab = remember(activeTabName) {
        MobileFootballTab.entries.firstOrNull { it.name == activeTabName } ?: MobileFootballTab.MATCHES
    }
    var statusFilter by rememberSaveable { mutableStateOf("ALL") }
    var showAddLinkDialog by remember { mutableStateOf(false) }
    var customMatchName by remember { mutableStateOf("") }
    var customMatchUrl by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        viewModel.loadFootballLeague()
    }

    BackHandler(enabled = activeTab != MobileFootballTab.MATCHES) {
        activeTabName = MobileFootballTab.MATCHES.name
    }

    val liveCount = remember(matches) { matches.count { it.isLive } }
    val heroMatch = remember(matches) {
        matches.firstOrNull { it.isLive }
            ?: matches.firstOrNull { it.isScheduled }
            ?: matches.firstOrNull()
    }
    val heroSuggestedChannel = remember(allChannels, heroMatch?.id) {
        heroMatch?.let { viewModel.resolveChannelForMatch(it) }
    }
    val filteredMatches = remember(matches, heroMatch?.id, statusFilter) {
        val base = when (statusFilter) {
            "LIVE" -> matches.filter { it.isLive }
            "PRE" -> matches.filter { it.isScheduled }
            "POST" -> matches.filter { it.isFinished }
            else -> matches
        }
        if (statusFilter == "ALL" && heroMatch != null) {
            base.filterNot { it.id == heroMatch.id }
        } else {
            base
        }
    }
    val liveGroup = remember(filteredMatches) { filteredMatches.filter { it.isLive } }
    val otherGroup = remember(filteredMatches) { filteredMatches.filterNot { it.isLive } }
    val standingsLeague = remember(selectedLeague) {
        if (selectedLeague.hasStandings) selectedLeague
        else FootballRepository.findLeagueBySlug("eng.1") ?: selectedLeague
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background950)
    ) {
        LazyColumn(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .widthIn(max = 880.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(bottom = listBottomPad),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. F7 FULL-BLEED CHAMPIONS NIGHT POSTER + OVERLAPPING ACTION DOCK
            item(key = "f7_poster") {
                FootballChampionsNightPoster(
                    heroMatch = heroMatch,
                    suggestedChannel = heroSuggestedChannel,
                    liveCount = liveCount,
                    isLoading = isLoading,
                    hasReminder = heroMatch != null && "fb_${heroMatch.id}" in reminderKeys,
                    showBackButton = showBackButton,
                    onBack = onBack,
                    onAddLink = { showAddLinkDialog = true },
                    onRefresh = { viewModel.loadFootballLeague(selectedLeague, forceRefresh = true) },
                    onWatch = onWatchChannel,
                    onOpenChannels247 = { activeTabName = MobileFootballTab.CHANNELS.name },
                    onToggleReminder = { heroMatch?.let { viewModel.toggleFootballMatchReminder(it) } },
                    onCastTv = { ch -> viewModel.castChannelToLastTv(ch) }
                )
            }

            // 2. LEAGUE STORY RINGS
            item(key = "f7_leagues") {
                FootballLeagueStoryStrip(
                    selectedSlug = selectedLeague.slug,
                    onSelectLeague = { lg -> viewModel.loadFootballLeague(lg) }
                )
            }

            // 3. CONTENT BY ACTIVE VIEW
            when (activeTab) {
                MobileFootballTab.MATCHES -> {
                    if (matches.isNotEmpty()) {
                        item(key = "f7_status_filter") {
                            val opts = listOf(
                                "ALL" to "Tất cả",
                                "LIVE" to "Đang đá ($liveCount)",
                                "PRE" to "Sắp đá",
                                "POST" to "Kết thúc"
                            )
                            FootballQuickFilterChips(
                                selectedKey = statusFilter,
                                options = opts,
                                onSelect = { statusFilter = it }
                            )
                        }
                    }

                    when {
                        isLoading && matches.isEmpty() -> {
                            item(key = "f7_loading") {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 42.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    CircularProgressIndicator(color = colors.accent)
                                    Text("Đang tải lịch thi đấu...", color = colors.textSecondary, fontSize = 13.sp)
                                }
                            }
                        }
                        errorMsg != null && matches.isEmpty() -> {
                            item(key = "f7_error") {
                                Surface(
                                    color = colors.surface900,
                                    shape = RoundedCornerShape(16.dp),
                                    border = BorderStroke(1.dp, colors.borderSubtle),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(22.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(errorMsg.orEmpty(), color = colors.warning, fontSize = 13.sp, textAlign = TextAlign.Center)
                                        OutlinedButton(onClick = { viewModel.loadFootballLeague(selectedLeague, forceRefresh = true) }) {
                                            Text("Thử lại", color = colors.accent)
                                        }
                                    }
                                }
                            }
                        }
                        matches.isEmpty() -> {
                            item(key = "f7_empty") {
                                Surface(
                                    color = colors.surface900,
                                    shape = RoundedCornerShape(16.dp),
                                    border = BorderStroke(1.dp, colors.borderSubtle),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(22.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(Icons.Rounded.SportsSoccer, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(34.dp))
                                        Text(
                                            text = "Chưa có trận đấu hôm nay ở ${selectedLeague.displayName}",
                                            color = colors.textPrimary,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            textAlign = TextAlign.Center
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedButton(onClick = { activeTabName = MobileFootballTab.STANDINGS.name }) {
                                                Text("Bảng XH", color = colors.accent)
                                            }
                                            OutlinedButton(onClick = { activeTabName = MobileFootballTab.CHANNELS.name }) {
                                                Text("Kênh 24/7", color = colors.textPrimary)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        else -> {
                            if (liveGroup.isNotEmpty()) {
                                item(key = "f7_live_group") {
                                    FootballMatchGroupCard(
                                        title = "● Đang diễn ra (${liveGroup.size})",
                                        actionLabel = "BXH",
                                        highlightHeader = true,
                                        matches = liveGroup,
                                        reminderKeys = reminderKeys,
                                        resolveChannel = { viewModel.resolveChannelForMatch(it) },
                                        onAction = { activeTabName = MobileFootballTab.STANDINGS.name },
                                        onWatch = onWatchChannel,
                                        onToggleReminder = { viewModel.toggleFootballMatchReminder(it) },
                                        onCastTv = { ch -> viewModel.castChannelToLastTv(ch) }
                                    )
                                }
                            }
                            if (otherGroup.isNotEmpty()) {
                                item(key = "f7_other_group") {
                                    val grpTitle = when (statusFilter) {
                                        "PRE" -> "Sắp diễn ra (${otherGroup.size})"
                                        "POST" -> "Kết quả (${otherGroup.size})"
                                        else -> "Sắp đá & Kết quả (${otherGroup.size})"
                                    }
                                    FootballMatchGroupCard(
                                        title = grpTitle,
                                        actionLabel = "Kênh 24/7",
                                        highlightHeader = false,
                                        matches = otherGroup,
                                        reminderKeys = reminderKeys,
                                        resolveChannel = { viewModel.resolveChannelForMatch(it) },
                                        onAction = { activeTabName = MobileFootballTab.CHANNELS.name },
                                        onWatch = onWatchChannel,
                                        onToggleReminder = { viewModel.toggleFootballMatchReminder(it) },
                                        onCastTv = { ch -> viewModel.castChannelToLastTv(ch) }
                                    )
                                }
                            } else if (liveGroup.isEmpty() && statusFilter != "ALL") {
                                item(key = "f7_filter_empty") {
                                    Text(
                                        text = "Không có trận nào ở bộ lọc này.",
                                        color = colors.textSecondary,
                                        fontSize = 13.sp,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 24.dp)
                                    )
                                }
                            }

                            // Quick shortcut cards at the bottom for effortless discovery
                            item(key = "f7_shortcuts") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp),
                                    horizontalArrangement = Arrangement.spacedBy(9.dp)
                                ) {
                                    Surface(
                                        onClick = { activeTabName = MobileFootballTab.STANDINGS.name },
                                        color = colors.surface900,
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(1.dp, colors.borderSubtle),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(9.dp)
                                        ) {
                                            FootballLeagueEmblemBadge(
                                                league = standingsLeague,
                                                outerSize = 28.dp,
                                                selected = true,
                                                ringWidth = 1.5.dp
                                            )
                                            Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.weight(1f)) {
                                                Text("Bảng xếp hạng", color = colors.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                                                Text(
                                                    text = standingsLeague.displayName,
                                                    color = colors.accent,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                    Surface(
                                        onClick = { activeTabName = MobileFootballTab.CHANNELS.name },
                                        color = colors.surface900,
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(1.dp, colors.borderSubtle),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text("Kênh 24/7", color = colors.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                                            Text(
                                                text = "${footballChannels.size} kênh thể thao",
                                                color = colors.accent,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                MobileFootballTab.STANDINGS -> {
                    item(key = "f7_standings") {
                        FootballStandingsSection(
                            leagueTitle = standingsLeague.displayName,
                            standings = standings,
                            isLoading = isLoading,
                            onRetry = { viewModel.loadFootballLeague(selectedLeague, forceRefresh = true) },
                            onBackToMatches = { activeTabName = MobileFootballTab.MATCHES.name },
                            league = standingsLeague
                        )
                    }
                }

                MobileFootballTab.CHANNELS -> {
                    item(key = "f7_channels") {
                        FootballChannels247Section(
                            channels = footballChannels,
                            cols = channelCols,
                            onWatchChannel = onWatchChannel,
                            onCastTv = { ch -> viewModel.castChannelToLastTv(ch) },
                            onBackToMatches = { activeTabName = MobileFootballTab.MATCHES.name }
                        )
                    }
                }
            }

            item(key = "f7_spacer") { Spacer(Modifier.height(8.dp)) }
        }
    }

    if (showAddLinkDialog) {
        FootballAddLinkDialog(
            customMatchName = customMatchName,
            customMatchUrl = customMatchUrl,
            onNameChange = { customMatchName = it },
            onUrlChange = { customMatchUrl = it },
            onConfirm = {
                val added = viewModel.addCustomFootballStreamAndPlay(customMatchName, customMatchUrl)
                if (added != null) {
                    showAddLinkDialog = false
                    customMatchName = ""
                    customMatchUrl = ""
                    onWatchChannel(added)
                }
            },
            onDismiss = { showAddLinkDialog = false }
        )
    }
}
