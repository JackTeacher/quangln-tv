package com.quangln.tv.ui.tv

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Star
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Surface as TvSurface
import com.quangln.tv.core.data.Channel
import com.quangln.tv.ui.shared.ChannelLogoBadge
import com.quangln.tv.ui.shared.ChannelQualityBadge
import com.quangln.tv.ui.shared.EpgProgressBar
import com.quangln.tv.ui.shared.LivePulseDot
import com.quangln.tv.ui.shared.QuanglnViewModel
import com.quangln.tv.ui.theme.LocalQuanglnColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun TvChannelGuideOverlay(
    viewModel: QuanglnViewModel,
    channels: List<Channel>,
    allChannels: List<Channel>,
    activeChannelId: String?,
    selectedGroup: String,
    favoriteIds: Set<String>,
    firstFocusRequester: FocusRequester,
    focusRestoreTick: Int = 0,
    onSelectGroup: (String) -> Unit,
    onSelectChannel: (Channel) -> Unit,
    onLaunchVoiceSearch: () -> Unit = {},
    onClose: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    var isGridView by remember { mutableStateOf(true) }
    val recentIds by viewModel.recentChannelIds.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val channelHealthMap by viewModel.channelHealthMap.collectAsStateWithLifecycle()
    val isScanningHealth by viewModel.isScanningHealth.collectAsStateWithLifecycle()
    val epgTimeline by viewModel.epgTimeline.collectAsStateWithLifecycle()
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000L)
            nowMs = System.currentTimeMillis()
        }
    }

    val groups = remember(allChannels, favoriteIds, recentIds) {
        val counts = allChannels.groupingBy { it.group }.eachCount()
        val favCount = allChannels.count { it.id in favoriteIds }
        val recCount = allChannels.count { it.id in recentIds }
        val adult18Count = allChannels.count { it.isAdult18Plus }
        val matureCount = allChannels.count { it.isMature16Plus }
        buildList {
            add("Tất cả" to allChannels.size)
            add("★ Yêu thích" to favCount)
            add("Vừa xem" to recCount)
            if (adult18Count > 0) add("Nội dung 18+" to adult18Count)
            if (matureCount > 0) add("Giải trí 16+" to matureCount)
            counts.entries.forEach { add(it.key to it.value) }
        }
    }
    val listState = rememberLazyListState()
    val gridState = rememberLazyGridState()
    val coroutineScope = rememberCoroutineScope()
    val scrollTopOnFocus = Modifier.onFocusChanged {
        if (it.isFocused) {
            coroutineScope.launch {
                if (isGridView) gridState.animateScrollToItem(0) else listState.animateScrollToItem(0)
            }
        }
    }

    val targetFocusIdx = remember(channels, activeChannelId) {
        channels.indexOfFirst { it.id == activeChannelId }.takeIf { it >= 0 } ?: 0
    }
    LaunchedEffect(channels, activeChannelId, isGridView, focusRestoreTick) {
        if (channels.isNotEmpty()) {
            if (isGridView) gridState.scrollToItem(targetFocusIdx)
            else listState.scrollToItem(targetFocusIdx)
            delay(90)
            runCatching { firstFocusRequester.requestFocus() }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.horizontalGradient(
                    listOf(colors.background950.copy(alpha = 0.96f), colors.background950.copy(alpha = 0.86f), Color.Transparent)
                )
            )
            .padding(start = 32.dp, end = 32.dp, top = 28.dp, bottom = 28.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxHeight(),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Left Pane: Category Rail
            M3Surface(
                color = colors.surface900.copy(alpha = 0.94f),
                shape = RoundedCornerShape(16.dp),
                border = if (colors.isDark) null else BorderStroke(1.dp, colors.borderSubtle),
                modifier = Modifier.width(205.dp).fillMaxHeight()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("QUANGLN TV", color = colors.accent, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                    Text("Danh mục kênh", color = colors.textSecondary, fontSize = 11.5.sp)
                    Spacer(Modifier.height(10.dp))

                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        items(groups, key = { it.first }) { (group, count) ->
                            val selected = group == selectedGroup
                            TvSurface(
                                onClick = { onSelectGroup(group) },
                                scale = ClickableSurfaceDefaults.scale(focusedScale = 1.04f),
                                border = ClickableSurfaceDefaults.border(
                                    border = Border(
                                        BorderStroke(1.dp, if (selected) colors.accent else Color.Transparent),
                                        shape = RoundedCornerShape(10.dp)
                                    ),
                                    focusedBorder = Border(
                                        BorderStroke(3.dp, colors.accent),
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                ),
                                colors = ClickableSurfaceDefaults.colors(
                                    containerColor = if (selected) colors.accent.copy(alpha = 0.2f) else Color.Transparent,
                                    focusedContainerColor = colors.surface800
                                ),
                                shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(10.dp)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = group,
                                        color = if (selected) colors.accent else colors.textPrimary,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = count.toString(),
                                        color = colors.textSecondary,
                                        fontSize = 11.sp,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    TvFocusButton(label = "Đóng (BACK)", onClick = onClose, modifier = Modifier.fillMaxWidth())
                }
            }

            // Main Pane: VTVgo / FPT Play 3-Column Visual Logo Grid OR Detailed EPG List
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column {
                        Text(
                            text = "$selectedGroup • ${channels.size} kênh",
                            color = colors.textPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "◀ Chọn nhóm • OK Mở kênh • ▲ Quay về nút trên",
                            color = colors.textSecondary,
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp)
                    ) {
                        item {
                            TvFocusButton(
                                label = if (isScanningHealth) "Đang quét..." else "Quét kênh sống",
                                modifier = scrollTopOnFocus,
                                onClick = { viewModel.scanFilteredChannelsHealth() }
                            )
                        }
                        item {
                            TvFocusButton(
                                label = "Giọng nói",
                                modifier = scrollTopOnFocus,
                                onClick = onLaunchVoiceSearch
                            )
                        }
                        item {
                            TvFocusButton(
                                label = if (isGridView) "Xem Danh sách" else "Xem Lưới Logo",
                                modifier = scrollTopOnFocus,
                                onClick = { isGridView = !isGridView }
                            )
                        }
                    }
                }

                if (isGridView) {
                    LazyVerticalGrid(
                        state = gridState,
                        columns = GridCells.Fixed(3),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        gridItemsIndexed(channels, key = { _, ch -> ch.id }) { index, ch ->
                            val isPlaying = ch.id == activeChannelId
                            val isFav = ch.id in favoriteIds
                            val brandColor = parseChannelBrandColor(ch.color, colors.accent)
                            val epg = remember(epgTimeline, ch.id, nowMs) {
                                resolveTvEpgSnapshot(epgTimeline[ch.id], ch.group, nowMs)
                            }
                            val itemMod = if (index == targetFocusIdx) Modifier.focusRequester(firstFocusRequester) else Modifier

                            TvSurface(
                                onClick = { onSelectChannel(ch) },
                                modifier = itemMod,
                                scale = ClickableSurfaceDefaults.scale(focusedScale = 1.06f),
                                glow = rememberBrandFocusGlow(brandColor),
                                border = ClickableSurfaceDefaults.border(
                                    border = Border(
                                        BorderStroke(
                                            if (isPlaying) 1.5.dp else if (colors.isDark) 0.dp else 1.dp,
                                            if (isPlaying) colors.accent else if (colors.isDark) Color.Transparent else colors.borderSubtle
                                        ),
                                        shape = RoundedCornerShape(14.dp)
                                    ),
                                    focusedBorder = Border(
                                        BorderStroke(3.dp, colors.accent),
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                ),
                                colors = ClickableSurfaceDefaults.colors(
                                    containerColor = if (isPlaying) colors.accent.copy(alpha = 0.16f) else colors.surface900.copy(alpha = 0.94f),
                                    focusedContainerColor = colors.surface800
                                ),
                                shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(14.dp))
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "%02d".format(index + 1),
                                            color = if (isPlaying) colors.accent else colors.textSecondary,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                            TvChannelHealthDot(health = channelHealthMap[ch.id])
                                            if (isFav) Icon(Icons.Rounded.Star, contentDescription = null, tint = colors.warning, modifier = Modifier.size(13.dp))
                                            if (isPlaying) LivePulseDot(isLive = true, modifier = Modifier.size(7.dp))
                                        }
                                    }

                                    M3Surface(
                                        color = colors.logoTileBg,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.size(width = 88.dp, height = 46.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            ChannelLogoBadge(channel = ch, width = 76.dp, height = 38.dp, cornerRadius = 8.dp, showFrame = false)
                                        }
                                    }

                                    Text(
                                        text = ch.name,
                                        color = if (isPlaying) colors.accent else colors.textPrimary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = if (settings.seniorMode) 15.sp else 13.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center
                                    )

                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(5.dp)
                                                    .clip(CircleShape)
                                                    .background(colors.success)
                                            )
                                            Text(
                                                text = epg.nowTitle,
                                                color = colors.textPrimary,
                                                fontSize = if (settings.seniorMode) 12.sp else 10.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        EpgProgressBar(
                                            progress = epg.progress,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        if (!settings.seniorMode) {
                                            Text(
                                                text = if (epg.nextStart.isNotEmpty()) {
                                                    "Tiếp ${epg.nextStart} • ${epg.nextTitle}"
                                                } else {
                                                    "Tiếp • ${epg.nextTitle}"
                                                },
                                                color = colors.textSecondary,
                                                fontSize = 9.5.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        itemsIndexed(channels, key = { _, ch -> ch.id }) { index, ch ->
                            val isPlaying = ch.id == activeChannelId
                            val isFav = ch.id in favoriteIds
                            val fastestMs = ch.streams.minOfOrNull { it.latencyMs } ?: 0
                            val brandColor = parseChannelBrandColor(ch.color, colors.accent)
                            val epg = remember(epgTimeline, ch.id, nowMs) {
                                resolveTvEpgSnapshot(epgTimeline[ch.id], ch.group, nowMs)
                            }
                            val itemMod = if (index == targetFocusIdx) {
                                Modifier.fillMaxWidth().focusRequester(firstFocusRequester)
                            } else {
                                Modifier.fillMaxWidth()
                            }

                            TvSurface(
                                onClick = { onSelectChannel(ch) },
                                modifier = itemMod,
                                scale = ClickableSurfaceDefaults.scale(focusedScale = 1.035f),
                                glow = rememberBrandFocusGlow(brandColor),
                                border = ClickableSurfaceDefaults.border(
                                    border = Border(
                                        BorderStroke(
                                            if (isPlaying) 1.5.dp else if (colors.isDark) 0.dp else 1.dp,
                                            if (isPlaying) colors.accent else if (colors.isDark) Color.Transparent else colors.borderSubtle
                                        ),
                                        shape = RoundedCornerShape(13.dp)
                                    ),
                                    focusedBorder = Border(
                                        BorderStroke(3.dp, colors.accent),
                                        shape = RoundedCornerShape(13.dp)
                                    )
                                ),
                                colors = ClickableSurfaceDefaults.colors(
                                    containerColor = if (isPlaying) colors.accent.copy(alpha = 0.16f) else colors.surface900.copy(alpha = 0.94f),
                                    focusedContainerColor = colors.surface800
                                ),
                                shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(13.dp))
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Text(
                                        text = "%02d".format(index + 1),
                                        color = if (isPlaying) colors.accent else colors.textSecondary,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    )

                                    ChannelLogoBadge(channel = ch, width = 52.dp, height = 36.dp, cornerRadius = 9.dp)

                                    Column(modifier = Modifier.weight(0.90f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = ch.name,
                                                color = colors.textPrimary,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = if (settings.seniorMode) 17.sp else 14.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            if (ch.locked) {
                                                Icon(Icons.Rounded.Lock, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(13.dp))
                                            }
                                            ChannelQualityBadge(ch.quality)
                                        }
                                        Text(
                                            text = if (settings.seniorMode) {
                                                "${ch.group} • ${ch.quality}"
                                            } else {
                                                "${ch.group} • ${ch.quality} • ${ch.streams.size} nguồn • ${fastestMs}ms"
                                            },
                                            color = colors.textSecondary,
                                            fontSize = if (settings.seniorMode) 13.sp else 11.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    Box(
                                        modifier = Modifier
                                            .width(1.dp)
                                            .height(42.dp)
                                            .background(colors.borderSubtle)
                                    )

                                    Column(
                                        modifier = Modifier.weight(1.25f),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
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
                                                        .size(5.5.dp)
                                                        .clip(CircleShape)
                                                        .background(colors.success)
                                                )
                                                Text(
                                                    text = "ĐANG PHÁT",
                                                    color = colors.accent,
                                                    fontSize = 9.5.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                                if (epg.nowSlot.isNotBlank()) {
                                                    Text(
                                                        text = "• ${epg.nowSlot}",
                                                        color = colors.textSecondary,
                                                        fontSize = 10.sp,
                                                        fontFamily = FontFamily.Monospace,
                                                        fontWeight = FontWeight.Bold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                            if (epg.remainingMinutes != null) {
                                                Text(
                                                    text = "Còn ${epg.remainingMinutes}p",
                                                    color = colors.accent,
                                                    fontSize = 9.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                            }
                                        }

                                        Text(
                                            text = epg.nowTitle,
                                            color = colors.textPrimary,
                                            fontSize = if (settings.seniorMode) 13.5.sp else 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )

                                        EpgProgressBar(
                                            progress = epg.progress,
                                            modifier = Modifier.fillMaxWidth()
                                        )

                                        if (!settings.seniorMode) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                                            ) {
                                                M3Surface(
                                                    color = colors.surface800,
                                                    shape = RoundedCornerShape(4.dp)
                                                ) {
                                                    Text(
                                                        text = "SẮP PHÁT",
                                                        color = colors.textSecondary,
                                                        fontSize = 9.sp,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        maxLines = 1,
                                                        softWrap = false,
                                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                                    )
                                                }
                                                if (epg.nextStart.isNotEmpty()) {
                                                    Text(
                                                        text = epg.nextStart,
                                                        color = colors.textSecondary,
                                                        fontSize = 10.sp,
                                                        fontFamily = FontFamily.Monospace,
                                                        fontWeight = FontWeight.Bold,
                                                        maxLines = 1,
                                                        softWrap = false
                                                    )
                                                }
                                                Text(
                                                    text = epg.nextTitle,
                                                    color = colors.textSecondary,
                                                    fontSize = 10.5.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                        }
                                    }

                                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            TvChannelHealthDot(health = channelHealthMap[ch.id])
                                            if (isFav) Icon(Icons.Rounded.Star, contentDescription = null, tint = colors.warning, modifier = Modifier.size(15.dp))
                                        }
                                        if (isPlaying) {
                                            Text("LIVE", color = colors.success, fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, softWrap = false)
                                        } else {
                                            Text("${ch.streams.size} nguồn", color = colors.textSecondary, fontSize = 10.sp, maxLines = 1, softWrap = false)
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
