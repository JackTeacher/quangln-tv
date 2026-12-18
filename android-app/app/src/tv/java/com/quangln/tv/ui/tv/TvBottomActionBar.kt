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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.ElectricBolt
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface as M3Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.quangln.tv.core.data.Channel
import com.quangln.tv.core.data.VideoAspectMode
import com.quangln.tv.core.data.VideoQualityCap
import com.quangln.tv.core.player.SlotPlaybackState
import com.quangln.tv.ui.shared.ChannelLogoBadge
import com.quangln.tv.ui.shared.LunarCalendarUtil
import com.quangln.tv.ui.shared.QuanglnViewModel
import com.quangln.tv.ui.theme.LocalQuanglnColors

private enum class TvSubStrip {
    NONE,
    SOURCES,
    SLEEP,
    FAVORITES
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun TvBottomActionBar(
    viewModel: QuanglnViewModel,
    allChannels: List<Channel>,
    favoriteIds: Set<String>,
    activeChannel: Channel?,
    activeSlotState: SlotPlaybackState,
    isAudioOnly: Boolean,
    showNerds: Boolean,
    liveVietsubEnabled: Boolean = false,
    firstFocusRequester: FocusRequester,
    onOpenHome: () -> Unit,
    onOpenGuide: () -> Unit,
    onOpenLiveVietsub: () -> Unit = {},
    onOpenSettings: () -> Unit,
    onClose: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    val activeController = viewModel.coordinator.controllers.first()
    val lunar = remember { LunarCalendarUtil.getTodayLunar() }
    val liveWeather by viewModel.liveWeather.collectAsStateWithLifecycle()
    val sleepRemaining by viewModel.sleepRemainingSeconds.collectAsStateWithLifecycle()
    val recentIds by viewModel.recentChannelIds.collectAsStateWithLifecycle()
    val probeResults by viewModel.streamProbeResults.collectAsStateWithLifecycle()
    val isProbing by viewModel.isProbingStreams.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val activeAspectMode = remember(activeChannel?.id, settings.channelAspectModes) {
        viewModel.getChannelAspectMode(activeChannel?.id)
    }
    val activeQualityCap = remember(activeChannel?.id, settings.channelQualityCaps) {
        viewModel.getChannelQualityCap(activeChannel?.id)
    }

    val quickChannels = remember(allChannels, favoriteIds, recentIds) {
        val fav = allChannels.filter { it.id in favoriteIds }
        val rec = recentIds.mapNotNull { id -> allChannels.firstOrNull { it.id == id } }
        (fav + rec + allChannels).distinctBy { it.id }.take(10)
    }
    var subStrip by remember { mutableStateOf(TvSubStrip.NONE) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color.Transparent, colors.background950.copy(alpha = 0.55f), colors.background950.copy(alpha = 0.96f))
                )
            )
            .padding(horizontal = 36.dp, vertical = 28.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Contextual Sub-Strip (Sources / Sleep Timer / Favorites & Recent Channels)
            if (subStrip != TvSubStrip.NONE) {
                M3Surface(
                    color = colors.surface900.copy(alpha = 0.96f),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        when (subStrip) {
                            TvSubStrip.SOURCES -> {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Chọn nguồn phát cho ${activeChannel?.name ?: "kênh"}",
                                        color = colors.accent,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    TvFocusButton(
                                        label = if (isProbing) "Đang kiểm tra..." else "Đo tất cả nguồn",
                                        onClick = { viewModel.probeActiveChannelStreams() }
                                    )
                                }
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    val streams = activeChannel?.streams.orEmpty()
                                    itemsIndexed(streams) { idx, st ->
                                        val selected = idx == activeSlotState.activeStreamIndex
                                        val probe = probeResults[idx]
                                        val sub = if (probe != null) {
                                            "${st.type.uppercase()} • ${probe.statusText}"
                                        } else {
                                            "${st.type.uppercase()} • ${st.latencyMs}ms"
                                        }
                                        TvStripPill(
                                            title = "Nguồn #${idx + 1}: ${st.label.ifBlank { st.type.uppercase() }}",
                                            subtitle = sub,
                                            subtitleColor = when {
                                                probe == null -> colors.textSecondary
                                                probe.ok -> colors.success
                                                else -> colors.danger
                                            },
                                            selected = selected,
                                            onClick = {
                                                viewModel.selectStreamIndex(0, idx)
                                                onClose()
                                            }
                                        )
                                    }
                                }
                            }
                            TvSubStrip.SLEEP -> {
                                Text(
                                    text = if (sleepRemaining > 0) {
                                        "Hẹn giờ tắt tự động (Còn ${(sleepRemaining + 59) / 60} phút)"
                                    } else {
                                        "Hẹn giờ tắt tự động (Sleep Timer)"
                                    },
                                    color = colors.warning,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    items(listOf(0 to "Tắt", 15 to "15 phút", 30 to "30 phút", 45 to "45 phút", 60 to "60 phút", 90 to "90 phút")) { (mins, lbl) ->
                                        val sel = settings.sleepTimerMinutes == mins && (mins == 0 || sleepRemaining > 0)
                                        TvStripPill(
                                            title = lbl,
                                            subtitle = if (mins == 0) "Hủy hẹn giờ" else "Tạm dừng sau ${mins}p",
                                            selected = sel,
                                            onClick = { viewModel.setSleepTimer(mins) }
                                        )
                                    }
                                }
                            }
                            TvSubStrip.FAVORITES -> {
                                Text(
                                    text = "Chuyển nhanh Yêu thích & Vừa xem",
                                    color = colors.accent,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    items(quickChannels, key = { "hub_fav_${it.id}" }) { ch ->
                                        val isCur = ch.id == activeChannel?.id
                                        TvSurface(
                                            onClick = {
                                                viewModel.selectChannel(ch)
                                                onClose()
                                            },
                                            scale = ClickableSurfaceDefaults.scale(focusedScale = 1.06f),
                                            border = ClickableSurfaceDefaults.border(
                                                border = Border(
                                                    BorderStroke(1.dp, if (isCur) colors.accent else Color.Transparent),
                                                    shape = RoundedCornerShape(12.dp)
                                                ),
                                                focusedBorder = Border(
                                                    BorderStroke(3.dp, colors.accent),
                                                    shape = RoundedCornerShape(12.dp)
                                                )
                                            ),
                                            colors = ClickableSurfaceDefaults.colors(
                                                containerColor = colors.surface800,
                                                focusedContainerColor = colors.surface800
                                            ),
                                            shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(12.dp))
                                        ) {
                                            Column(
                                                modifier = Modifier.width(110.dp).padding(10.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                M3Surface(
                                                    color = colors.logoTileBg,
                                                    shape = RoundedCornerShape(9.dp),
                                                    modifier = Modifier.size(width = 72.dp, height = 44.dp)
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        ChannelLogoBadge(channel = ch, width = 62.dp, height = 36.dp, cornerRadius = 7.dp, showFrame = false)
                                                    }
                                                }
                                                Text(
                                                    text = ch.name,
                                                    color = if (isCur) colors.accent else colors.textPrimary,
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            TvSubStrip.NONE -> Unit
                        }
                    }
                }
            }

            // Header strip: Active Channel Logo + Live Weather & Lunar Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    activeChannel?.let {
                        ChannelLogoBadge(channel = it, width = 48.dp, height = 34.dp, cornerRadius = 8.dp, showFrame = false)
                    }
                    Column {
                        Text(
                            text = activeChannel?.name ?: "QUANGLN TV",
                            color = colors.textPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Thanh điều khiển & Tiện ích (◀ ▶ chọn • BACK đóng)",
                            color = colors.textSecondary,
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                M3Surface(
                    color = colors.surface900.copy(alpha = 0.92f),
                    shape = RoundedCornerShape(99.dp),
                    border = if (colors.isDark) null else BorderStroke(1.dp, colors.borderSubtle),
                    modifier = Modifier.widthIn(max = 420.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Rounded.NightsStay, contentDescription = null, tint = colors.warning, modifier = Modifier.size(14.dp))
                        Text(
                            text = "Âm lịch ${lunar.day}/${lunar.month} • ${liveWeather.cityName} ${liveWeather.tempDisplay} (${liveWeather.description})",
                            color = colors.warning,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Main Horizontal Action Strip (VTVgo / FPT Play TV utilities)
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(vertical = 4.dp)
            ) {
                item {
                    TvActionTile(
                        icon = Icons.Rounded.Home,
                        label = "Trang chủ",
                        modifier = Modifier.focusRequester(firstFocusRequester),
                        onClick = onOpenHome
                    )
                }
                item {
                    TvActionTile(
                        icon = Icons.Rounded.GridView,
                        label = "Lưới kênh",
                        onClick = onOpenGuide
                    )
                }
                item {
                    TvActionTile(
                        icon = Icons.Rounded.SwapHoriz,
                        label = "Nguồn (${activeSlotState.activeStreamIndex + 1}/${activeChannel?.streams?.size ?: 1})",
                        selected = subStrip == TvSubStrip.SOURCES,
                        onClick = {
                            subStrip = if (subStrip == TvSubStrip.SOURCES) TvSubStrip.NONE else TvSubStrip.SOURCES
                        }
                    )
                }
                item {
                    TvActionTile(
                        icon = Icons.Rounded.Favorite,
                        label = "Kênh nhanh",
                        selected = subStrip == TvSubStrip.FAVORITES,
                        onClick = {
                            subStrip = if (subStrip == TvSubStrip.FAVORITES) TvSubStrip.NONE else TvSubStrip.FAVORITES
                        }
                    )
                }
                item {
                    val sleepLbl = if (sleepRemaining > 0) "Ngủ ${(sleepRemaining + 59) / 60}p" else "Hẹn giờ ngủ"
                    TvActionTile(
                        icon = Icons.Rounded.Bedtime,
                        label = sleepLbl,
                        selected = subStrip == TvSubStrip.SLEEP || sleepRemaining > 0,
                        onClick = {
                            subStrip = if (subStrip == TvSubStrip.SLEEP) TvSubStrip.NONE else TvSubStrip.SLEEP
                        }
                    )
                }
                item {
                    val isFav = activeChannel != null && activeChannel.id in favoriteIds
                    TvActionTile(
                        icon = if (isFav) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                        label = if (isFav) "Đã thích" else "Yêu thích",
                        selected = isFav,
                        onClick = { activeChannel?.let { viewModel.toggleFavorite(it.id) } }
                    )
                }
                item {
                    TvActionTile(
                        icon = Icons.Rounded.Headphones,
                        label = "Nghe nền",
                        selected = isAudioOnly,
                        onClick = { viewModel.toggleAudioOnly() }
                    )
                }
                item {
                    TvActionTile(
                        icon = Icons.Rounded.AspectRatio,
                        label = activeAspectMode.label,
                        selected = activeAspectMode != VideoAspectMode.FIT,
                        onClick = { activeChannel?.let { viewModel.cycleChannelAspectMode(it.id) } }
                    )
                }
                item {
                    TvActionTile(
                        icon = Icons.Rounded.HighQuality,
                        label = activeQualityCap.label,
                        selected = activeQualityCap != VideoQualityCap.AUTO,
                        onClick = { activeChannel?.let { viewModel.cycleChannelQualityCap(it.id) } }
                    )
                }
                if (!activeSlotState.isVodPlayback) {
                    item {
                        TvActionTile(
                            icon = Icons.Rounded.ClosedCaption,
                            label = if (liveVietsubEnabled) "Vietsub: BẬT" else "Vietsub Live",
                            selected = liveVietsubEnabled,
                            onClick = onOpenLiveVietsub
                        )
                    }
                }
                item {
                    TvActionTile(
                        icon = Icons.Rounded.Speed,
                        label = "Đo mạng",
                        onClick = {
                            viewModel.runSpeedtest()
                            viewModel.showToast("Đang đo tốc độ mạng...")
                        }
                    )
                }
                item {
                    TvActionTile(
                        icon = Icons.Rounded.FiberManualRecord,
                        label = if (activeSlotState.isRecording) "Dừng REC" else "Ghi DVR",
                        selected = activeSlotState.isRecording,
                        danger = activeSlotState.isRecording,
                        onClick = { viewModel.toggleDvr(0) }
                    )
                }
                item {
                    TvActionTile(
                        icon = Icons.Rounded.CameraAlt,
                        label = "Chụp PNG",
                        onClick = { viewModel.captureSnapshot(0) }
                    )
                }
                item {
                    TvActionTile(
                        icon = Icons.Rounded.ElectricBolt,
                        label = "Failover",
                        onClick = {
                            activeController.triggerManualFailoverTest()
                            onClose()
                        }
                    )
                }
                item {
                    TvActionTile(
                        icon = Icons.Rounded.Info,
                        label = "Nerds",
                        selected = showNerds,
                        onClick = { viewModel.toggleNerds() }
                    )
                }
                item {
                    TvActionTile(
                        icon = if (colors.isDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                        label = if (colors.isDark) "Giao diện Sáng" else "Giao diện Tối",
                        onClick = { viewModel.toggleLightDarkTheme(colors.isDark) }
                    )
                }
                item {
                    TvActionTile(
                        icon = Icons.Rounded.Settings,
                        label = "Cài đặt",
                        onClick = onOpenSettings
                    )
                }
                item {
                    TvActionTile(
                        icon = Icons.Rounded.Close,
                        label = "Đóng",
                        onClick = onClose
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun TvActionTile(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    danger: Boolean = false,
    onClick: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    val activeTint = when {
        danger -> colors.danger
        selected -> colors.accent
        else -> colors.textPrimary
    }
    TvSurface(
        onClick = onClick,
        modifier = modifier.width(106.dp),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.07f),
        border = ClickableSurfaceDefaults.border(
            border = Border(
                BorderStroke(
                    if (selected) 1.5.dp else if (colors.isDark) 0.dp else 1.dp,
                    if (selected) activeTint else if (colors.isDark) Color.Transparent else colors.borderSubtle
                ),
                shape = RoundedCornerShape(14.dp)
            ),
            focusedBorder = Border(
                BorderStroke(3.dp, colors.accent),
                shape = RoundedCornerShape(14.dp)
            )
        ),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (selected) activeTint.copy(alpha = 0.2f) else colors.surface900.copy(alpha = 0.94f),
            focusedContainerColor = colors.surface800
        ),
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(14.dp))
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, contentDescription = label, tint = activeTint, modifier = Modifier.size(22.dp))
            Text(
                text = label,
                color = if (selected) activeTint else colors.textPrimary,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun TvStripPill(
    title: String,
    subtitle: String,
    selected: Boolean,
    subtitleColor: Color? = null,
    onClick: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    TvSurface(
        onClick = onClick,
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.05f),
        border = ClickableSurfaceDefaults.border(
            border = Border(
                BorderStroke(1.dp, if (selected) colors.accent else Color.Transparent),
                shape = RoundedCornerShape(11.dp)
            ),
            focusedBorder = Border(
                BorderStroke(3.dp, colors.accent),
                shape = RoundedCornerShape(11.dp)
            )
        ),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (selected) colors.accent.copy(alpha = 0.2f) else colors.surface800,
            focusedContainerColor = colors.surface800
        ),
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(11.dp))
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)) {
            Text(
                text = title,
                color = if (selected) colors.accent else colors.textPrimary,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = subtitleColor ?: colors.textSecondary,
                fontSize = 10.5.sp,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}
