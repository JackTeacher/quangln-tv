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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.quangln.tv.core.data.Channel
import com.quangln.tv.ui.shared.ChannelLogoBadge
import com.quangln.tv.ui.shared.ChannelQualityBadge
import com.quangln.tv.ui.shared.QuanglnViewModel
import com.quangln.tv.ui.theme.LocalQuanglnColors

@Composable
fun MobileFavoritesScreen(
    viewModel: QuanglnViewModel,
    onWatchChannel: (Channel) -> Unit,
    onBack: (() -> Unit)? = null
) {
    val colors = LocalQuanglnColors.current
    val configuration = LocalConfiguration.current
    val favCols = if (configuration.screenWidthDp >= 600) 5 else 3
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val allChannels by viewModel.allChannels.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val recentIds by viewModel.recentChannelIds.collectAsStateWithLifecycle()
    val uiState by viewModel.coordinator.uiState.collectAsStateWithLifecycle()
    val activeId = uiState.slotStates.firstOrNull()?.channel?.id

    val favoriteChannels = remember(allChannels, settings.favoriteIds) {
        allChannels.filter { it.id in settings.favoriteIds }
    }
    val recentChannels = remember(allChannels, recentIds) {
        recentIds.mapNotNull { id -> allChannels.firstOrNull { it.id == id } }
    }
    val recommendedChannels = remember(allChannels, settings.favoriteIds) {
        val preferredIds = listOf("vtv1", "vtv3", "htv7", "thvl1", "vtv24", "nhk", "bloomberg")
        val picks = preferredIds.mapNotNull { id -> allChannels.firstOrNull { it.id == id && it.id !in settings.favoriteIds } }
        (picks + allChannels.filter { it.id !in settings.favoriteIds }).distinctBy { it.id }.take(8)
    }
    val lockedChannels = remember(allChannels, settings.lockedChannelIds) {
        allChannels.filter { it.locked || it.id in settings.lockedChannelIds }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background950)
    ) {
        if (onBack != null) {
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
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.size(38.dp)) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Quay lại",
                            tint = colors.textPrimary
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Yêu Thích & Cá Nhân",
                            color = colors.textPrimary,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${favoriteChannels.size} kênh yêu thích • ${recentChannels.size} kênh vừa xem",
                            color = colors.textSecondary,
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            LazyColumn(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .widthIn(max = 860.dp)
                    .fillMaxSize()
                    .then(if (onBack == null) Modifier.statusBarsPadding() else Modifier),
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 148.dp + navBarBottom),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
            if (onBack == null) {
                item {
                    Column {
                        Text(
                            text = "Yêu Thích & Cá Nhân",
                            color = colors.textPrimary,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "${favoriteChannels.size} kênh yêu thích • ${recentChannels.size} kênh vừa xem",
                            color = colors.textSecondary,
                            fontSize = 12.sp
                        )
                    }
                }
            }

        // FAVORITES LOGO GRID
        item {
            Surface(
                color = colors.surface900,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, colors.borderSubtle)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Rounded.Star, contentDescription = null, tint = colors.warning, modifier = Modifier.size(18.dp))
                        Text(
                            text = "Kênh Yêu thích (${favoriteChannels.size})",
                            color = colors.accent,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }

                    if (favoriteChannels.isEmpty()) {
                        Text(
                            text = "Chưa có kênh yêu thích nào. Chạm biểu tượng ngôi sao ở danh sách bên dưới để ghim kênh bạn hay xem nhất.",
                            color = colors.textSecondary,
                            fontSize = 12.sp
                        )
                    } else {
                        favoriteChannels.chunked(favCols).forEach { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                rowItems.forEach { ch ->
                                    val playing = ch.id == activeId
                                    Surface(
                                        onClick = { onWatchChannel(ch) },
                                        color = if (playing) colors.accent.copy(alpha = 0.16f) else colors.surface800,
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(
                                            if (playing) 1.5.dp else 1.dp,
                                            if (playing) colors.accent else colors.borderSubtle
                                        ),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(8.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Box(modifier = Modifier.fillMaxWidth()) {
                                                Surface(
                                                    color = colors.logoTileBg,
                                                    shape = RoundedCornerShape(10.dp),
                                                    modifier = Modifier
                                                        .align(Alignment.Center)
                                                        .size(width = 72.dp, height = 44.dp)
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        ChannelLogoBadge(
                                                            channel = ch,
                                                            width = 62.dp,
                                                            height = 36.dp,
                                                            cornerRadius = 8.dp,
                                                            showFrame = false
                                                        )
                                                    }
                                                }
                                                IconButton(
                                                    onClick = { viewModel.toggleFavorite(ch.id) },
                                                    modifier = Modifier
                                                        .align(Alignment.TopEnd)
                                                        .size(22.dp)
                                                ) {
                                                    Icon(
                                                        Icons.Rounded.Star,
                                                        contentDescription = "Bỏ thích",
                                                        tint = colors.warning,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                }
                                            }
                                            Text(
                                                text = ch.name,
                                                color = if (playing) colors.accent else colors.textPrimary,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 11.5.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }
                                }
                                repeat(favCols - rowItems.size) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }

        // RECENTLY WATCHED LIST
        item {
            Surface(
                color = colors.surface900,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, colors.borderSubtle)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Rounded.History, contentDescription = null, tint = colors.accent, modifier = Modifier.size(18.dp))
                        Text(
                            text = "Lịch sử Vừa xem",
                            color = colors.accent,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }

                    recentChannels.forEach { ch ->
                        val isFav = ch.id in settings.favoriteIds
                        Surface(
                            onClick = { onWatchChannel(ch) },
                            color = colors.surface800,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    color = colors.logoTileBg,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.size(width = 50.dp, height = 34.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        ChannelLogoBadge(
                                            channel = ch,
                                            width = 44.dp,
                                            height = 28.dp,
                                            cornerRadius = 6.dp,
                                            showFrame = false
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = ch.name,
                                        color = colors.textPrimary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${ch.group} • ${ch.quality} • ${ch.streams.size} nguồn",
                                        color = colors.textSecondary,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                ChannelQualityBadge(quality = ch.quality)
                                IconButton(
                                    onClick = { viewModel.toggleFavorite(ch.id) },
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isFav) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                        contentDescription = "Yêu thích",
                                        tint = if (isFav) colors.warning else colors.textSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // POPULAR RECOMMENDATIONS
        item {
            Surface(
                color = colors.surface900,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, colors.borderSubtle)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = colors.accent, modifier = Modifier.size(18.dp))
                        Text(
                            text = "Gợi ý Kênh Phổ biến",
                            color = colors.accent,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(recommendedChannels, key = { "pop_${it.id}" }) { ch ->
                            Surface(
                                onClick = { onWatchChannel(ch) },
                                color = colors.surface800,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, colors.borderSubtle)
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Surface(
                                        color = colors.logoTileBg,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.size(width = 72.dp, height = 44.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            ChannelLogoBadge(
                                                channel = ch,
                                                width = 62.dp,
                                                height = 36.dp,
                                                cornerRadius = 8.dp,
                                                showFrame = false
                                            )
                                        }
                                    }
                                    Text(
                                        text = ch.name,
                                        color = colors.textPrimary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.5.sp,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Surface(
                                            onClick = { onWatchChannel(ch) },
                                            color = colors.accent,
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Icon(
                                                Icons.Rounded.PlayArrow,
                                                contentDescription = "Xem",
                                                tint = colors.onAccent,
                                                modifier = Modifier
                                                    .padding(4.dp)
                                                    .size(14.dp)
                                            )
                                        }
                                        Surface(
                                            onClick = { viewModel.toggleFavorite(ch.id) },
                                            color = colors.surface900,
                                            shape = RoundedCornerShape(8.dp),
                                            border = BorderStroke(1.dp, colors.warning.copy(alpha = 0.65f))
                                        ) {
                                            Icon(
                                                Icons.Rounded.StarBorder,
                                                contentDescription = "Thêm Yêu thích",
                                                tint = colors.warning,
                                                modifier = Modifier
                                                    .padding(4.dp)
                                                    .size(14.dp)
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

        // PARENTAL LOCKED CHANNELS MANAGER
        item {
            Surface(
                color = colors.surface900,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, colors.borderSubtle)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = colors.warning, modifier = Modifier.size(18.dp))
                        Text(
                            text = "Kênh Khóa Trẻ em (${lockedChannels.size})",
                            color = colors.textPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }
                    Text(
                        text = "Mã PIN hiện tại: ${settings.parentalPin} • Có thể bật/tắt khóa ngay trong Công cụ khi đang phát kênh hoặc đổi PIN trong tab Cài đặt.",
                        color = colors.textSecondary,
                        fontSize = 11.5.sp
                    )
                    lockedChannels.forEach { ch ->
                        Surface(color = colors.surface800, shape = RoundedCornerShape(10.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    color = colors.logoTileBg,
                                    shape = RoundedCornerShape(7.dp),
                                    modifier = Modifier.size(width = 44.dp, height = 30.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        ChannelLogoBadge(
                                            channel = ch,
                                            width = 38.dp,
                                            height = 24.dp,
                                            cornerRadius = 5.dp,
                                            showFrame = false
                                        )
                                    }
                                }
                                Text(
                                    text = ch.name,
                                    color = colors.textPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.5.sp,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                IconButton(
                                    onClick = { viewModel.toggleChannelLock(ch.id) },
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.LockOpen,
                                        contentDescription = "Gỡ khóa",
                                        tint = colors.warning,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }
}
