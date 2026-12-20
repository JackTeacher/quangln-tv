package com.quangln.tv.ui.mobile

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.quangln.tv.core.data.Channel
import com.quangln.tv.core.vod.VodDetailAlternative
import com.quangln.tv.core.vod.VodEmbedRequest
import com.quangln.tv.core.vod.VodEpisode
import com.quangln.tv.core.vod.VodItem
import com.quangln.tv.ui.shared.QuanglnViewModel
import com.quangln.tv.ui.shared.VodEmbedPlayerOverlay
import com.quangln.tv.ui.theme.LocalQuanglnColors

private data class VodEpisodeDisplay(
    val episode: VodEpisode,
    val shortLabel: String
)

private data class VodEpisodeServerGroup(
    val serverName: String,
    val episodes: List<VodEpisodeDisplay>
)

private val SERVER_PREFIX_REGEX = Regex("^\\[([^\\]]+)]\\s*(.+)$")
private val SEASON_EP_REGEX = Regex("(?i)\\bS(\\d+)E(\\d+)\\b")

private fun detectVodEpisodeSeason(ep: VodEpisode): Int {
    if (ep.season > 0) return ep.season
    if (ep.isLazyStremio && ep.season == 0) return 0
    val m = SEASON_EP_REGEX.find(ep.label)
    return m?.groupValues?.getOrNull(1)?.toIntOrNull() ?: -1
}

private fun formatMobileEpisodeButtonLabel(epDisp: VodEpisodeDisplay, seasonFiltered: Boolean): String {
    if (seasonFiltered && epDisp.episode.episodeNumber > 0) {
        return if (epDisp.episode.season > 0) "Tập ${epDisp.episode.episodeNumber}" else "ĐB ${epDisp.episode.episodeNumber}"
    }
    return epDisp.shortLabel
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MobileVodDetailScreen(
    viewModel: QuanglnViewModel,
    item: VodItem,
    detailLoading: Boolean,
    detailError: String?,
    activeSourceLabel: String,
    relatedItems: List<VodItem>,
    isFavorite: Boolean = false,
    onToggleFavorite: () -> Unit = {},
    accent: Color,
    isLandscape: Boolean,
    isEmbedFullscreen: Boolean,
    activeEpisode: VodEpisode?,
    activeEpisodeIsExo: Boolean,
    detailAlternatives: List<VodDetailAlternative> = emptyList(),
    searchingAlternatives: Boolean = false,
    resolvingEpisodeVideoId: String? = null,
    resolvingEpisodeLabel: String = "",
    resolvedEpisodeStreams: List<VodEpisode> = emptyList(),
    resolvedEpisodeError: String? = null,
    onSelectResolvedStream: (VodEpisode) -> Unit = {},
    onSwitchAlternative: (VodDetailAlternative) -> Unit = {},
    onSetVodFullscreen: (fullscreen: Boolean, preferPortrait: Boolean) -> Unit,
    onRotateVodOrientation: () -> Unit,
    onPlayEpisode: (VodEpisode) -> Unit,
    onStopPlayback: () -> Unit,
    onSwitchEmbedToExoPlayer: (Channel) -> Unit,
    onSelectRelated: (VodItem) -> Unit,
    onReloadDetail: () -> Unit,
    onBack: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val epCols = if (configuration.screenWidthDp >= 640) 6 else 4

    val effectivePlayerFullscreen = activeEpisode != null && (isEmbedFullscreen || isLandscape)

    BackHandler {
        if (effectivePlayerFullscreen) {
            onSetVodFullscreen(false, true)
        } else {
            onBack()
        }
    }

    val serverGroups = remember(item.id, item.episodes) {
        groupVodEpisodesByServer(item.episodes)
    }
    var selectedServerIdx by remember(item.id) { mutableIntStateOf(0) }
    val safeServerIdx = selectedServerIdx.coerceIn(0, (serverGroups.size - 1).coerceAtLeast(0))
    val activeServer = serverGroups.getOrNull(safeServerIdx)
    val activeEpisodes = activeServer?.episodes.orEmpty()
    val availableSeasons = remember(activeEpisodes) {
        val detected = activeEpisodes.map { detectVodEpisodeSeason(it.episode) }.distinct()
        if (detected.any { it > 0 }) {
            detected.filter { it >= 0 }.sortedWith(compareBy<Int> { if (it > 0) 0 else 1 }.thenBy { it })
        } else {
            emptyList()
        }
    }
    var selectedSeason by remember(item.id, safeServerIdx, availableSeasons) {
        mutableIntStateOf(availableSeasons.firstOrNull { it > 0 } ?: availableSeasons.firstOrNull() ?: -1)
    }
    val hasSeasonPicker = availableSeasons.size > 1
    val displayedEpisodes = remember(activeEpisodes, hasSeasonPicker, selectedSeason) {
        if (!hasSeasonPicker) {
            activeEpisodes
        } else {
            activeEpisodes.filter { detectVodEpisodeSeason(it.episode) == selectedSeason }
        }
    }
    val firstPlayable = displayedEpisodes.firstOrNull()?.episode ?: activeEpisodes.firstOrNull()?.episode ?: item.episodes.firstOrNull()
    val playingIdx = displayedEpisodes.indexOfFirst {
        (activeEpisode?.url?.isNotBlank() == true && it.episode.url == activeEpisode.url) ||
            (activeEpisode?.stremioVideoId?.isNotBlank() == true && it.episode.stremioVideoId == activeEpisode.stremioVideoId)
    }
    val playingEpLabel = displayedEpisodes.getOrNull(playingIdx)?.shortLabel ?: activeEpisode?.label
    val prevEpisode = if (playingIdx > 0) displayedEpisodes[playingIdx - 1].episode else null
    val nextEpisode = if (playingIdx >= 0 && playingIdx < displayedEpisodes.lastIndex) displayedEpisodes[playingIdx + 1].episode else null

    var selectedDetailTab by remember(item.id) { mutableIntStateOf(0) }
    val relatedList = remember(relatedItems, item.id) {
        relatedItems.filter { it.id != item.id }.take(15)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background950)
    ) {
        if (!effectivePlayerFullscreen && activeEpisode != null) {
            Spacer(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.Black)
                    .statusBarsPadding()
            )
        }

        if (activeEpisode != null) {
            val playerModifier = if (effectivePlayerFullscreen) {
                Modifier.fillMaxSize()
            } else {
                Modifier.fillMaxWidth().aspectRatio(16f / 9f)
            }
            if (activeEpisodeIsExo) {
                MobileVodExoPlayerBox(
                    viewModel = viewModel,
                    title = item.title,
                    movieYear = item.year,
                    episodeLabel = playingEpLabel ?: activeEpisode.label,
                    accent = accent,
                    isFullscreen = effectivePlayerFullscreen,
                    hasPrevEpisode = prevEpisode != null,
                    hasNextEpisode = nextEpisode != null,
                    onPrevEpisode = { prevEpisode?.let(onPlayEpisode) },
                    onNextEpisode = { nextEpisode?.let(onPlayEpisode) },
                    onEnterFullscreen = { preferPortrait -> onSetVodFullscreen(true, preferPortrait) },
                    onExitFullscreen = { onSetVodFullscreen(false, true) },
                    onRotateOrientation = onRotateVodOrientation,
                    onBack = {
                        if (effectivePlayerFullscreen) {
                            onSetVodFullscreen(false, true)
                        } else {
                            onBack()
                        }
                    },
                    modifier = playerModifier
                )
            } else {
                VodEmbedPlayerOverlay(
                    request = VodEmbedRequest(item, activeEpisode),
                    isTv = false,
                    isFullscreen = effectivePlayerFullscreen,
                    modifier = playerModifier,
                    onToggleFullscreen = { next -> onSetVodFullscreen(next, !next) },
                    onRotateOrientation = onRotateVodOrientation,
                    onSwitchToExoPlayer = onSwitchEmbedToExoPlayer,
                    onClose = {
                        if (effectivePlayerFullscreen) {
                            onSetVodFullscreen(false, true)
                        } else {
                            onStopPlayback()
                        }
                    }
                )
            }
        } else {
            MobileVodDetailBackdrop(
                item = item,
                activeSourceLabel = activeSourceLabel,
                accent = accent,
                canPlay = firstPlayable != null,
                onPlayMain = { firstPlayable?.let(onPlayEpisode) },
                onBack = onBack
            )
        }

        if (!effectivePlayerFullscreen) {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(bottom = 28.dp)
            ) {
                item(key = "detail_meta") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (activeEpisode != null) {
                                Surface(
                                    onClick = onBack,
                                    color = colors.surface800,
                                    shape = CircleShape,
                                    border = BorderStroke(1.dp, colors.borderSubtle),
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.AutoMirrored.Rounded.ArrowBack,
                                            contentDescription = "Quay lại danh sách",
                                            tint = colors.textPrimary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = item.title,
                                color = colors.textPrimary,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                lineHeight = 25.sp,
                                modifier = Modifier.weight(1f)
                            )
                        }

                    val modeBadge = when {
                        item.episodes.isEmpty() -> "VOD"
                        item.episodes.any { it.isLazyStremio } -> "Stremio"
                        item.episodes.all { it.isEmbed } -> "WebView"
                        item.episodes.any { it.streamType == "auto" } -> "HTTP • Auto"
                        item.episodes.any { it.streamType == "hls" } -> "HLS • HD"
                        else -> "MP4"
                    }
                    val metaTags = remember(item, modeBadge) {
                        buildList {
                            add(modeBadge to true)
                            if (item.year.isNotBlank()) add(item.year to false)
                            if (item.area.isNotBlank()) add(item.area to false)
                            if (item.remarks.isNotBlank()) add(item.remarks to false)
                        }
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        metaTags.forEach { (label, isHighlight) ->
                            Surface(
                                color = if (isHighlight) accent else colors.surface800,
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(1.dp, if (isHighlight) accent else colors.borderSubtle)
                            ) {
                                Text(
                                    text = label,
                                    color = if (isHighlight) colors.onAccent else colors.textPrimary,
                                    fontSize = 11.sp,
                                    fontWeight = if (isHighlight) FontWeight.Bold else FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    if (item.categoryName.isNotBlank()) {
                        Text(
                            text = item.categoryName,
                            color = colors.textSecondary,
                            fontSize = 12.5.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = {
                                if (activeEpisode != null) {
                                    val slot = viewModel.coordinator.uiState.value.slotStates.firstOrNull()
                                    val isVert = activeEpisodeIsExo &&
                                        (slot?.videoHeight ?: 0) > (slot?.videoWidth ?: 0) &&
                                        (slot?.videoWidth ?: 0) > 0
                                    onSetVodFullscreen(true, isVert)
                                } else {
                                    firstPlayable?.let(onPlayEpisode)
                                }
                            },
                            enabled = firstPlayable != null || activeEpisode != null,
                            shape = RoundedCornerShape(999.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = accent,
                                contentColor = colors.onAccent,
                                disabledContainerColor = colors.surface800,
                                disabledContentColor = colors.textSecondary
                            ),
                            modifier = Modifier.weight(1f).height(42.dp)
                        ) {
                            Icon(
                                imageVector = if (activeEpisode != null) Icons.Rounded.Fullscreen else Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            val firstLbl = activeEpisodes.firstOrNull()?.shortLabel
                            Text(
                                text = when {
                                    playingEpLabel != null -> "Toàn màn hình • $playingEpLabel"
                                    detailLoading -> "Đang tải tập..."
                                    firstLbl != null && item.episodes.size > 1 -> formatEpisodeActionLabel(firstLbl)
                                    firstLbl != null -> "Xem ngay"
                                    else -> "Chưa có nguồn phát"
                                },
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Surface(
                            onClick = onToggleFavorite,
                            color = if (isFavorite) Color(0xFFFB7185).copy(alpha = 0.22f) else colors.surface800,
                            shape = CircleShape,
                            border = BorderStroke(1.dp, if (isFavorite) Color(0xFFFB7185) else colors.borderSubtle),
                            modifier = Modifier.size(42.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                    contentDescription = if (isFavorite) "Bỏ yêu thích" else "Thêm yêu thích",
                                    tint = if (isFavorite) Color(0xFFFB7185) else colors.textPrimary,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }

                        Surface(
                            onClick = {
                                val shareText = buildString {
                                    append(item.title)
                                    if (item.year.isNotBlank()) append(" (${item.year})")
                                    if (item.displayMeta.isNotBlank()) append("\n${item.displayMeta}")
                                }
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, shareText)
                                }
                                context.startActivity(Intent.createChooser(sendIntent, "Chia sẻ phim"))
                            },
                            color = colors.surface800,
                            shape = CircleShape,
                            border = BorderStroke(1.dp, colors.borderSubtle),
                            modifier = Modifier.size(42.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Share, contentDescription = "Chia sẻ", tint = colors.textPrimary, modifier = Modifier.size(18.dp))
                            }
                        }

                        Surface(
                            onClick = onReloadDetail,
                            color = colors.surface800,
                            shape = CircleShape,
                            border = BorderStroke(1.dp, colors.borderSubtle),
                            modifier = Modifier.size(42.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Refresh, contentDescription = "Tải lại", tint = colors.textPrimary, modifier = Modifier.size(19.dp))
                            }
                        }
                    }
                }
            }

            if (detailAlternatives.isNotEmpty() || searchingAlternatives) {
                item(key = "detail_alt_sources") {
                    MobileVodAltSourcesBar(
                        currentSourceName = activeSourceLabel,
                        alternatives = detailAlternatives,
                        searching = searchingAlternatives,
                        accent = accent,
                        onSwitch = onSwitchAlternative
                    )
                }
            }

            item(key = "detail_tabs") {
                val tabLabels = listOf(
                    if (item.episodes.isNotEmpty()) "Tập phim (${item.episodes.size})" else "Tập phim",
                    "Thông tin",
                    "Liên quan (${relatedList.size})"
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    tabLabels.forEachIndexed { idx, label ->
                        val active = idx == selectedDetailTab
                        Surface(
                            onClick = { selectedDetailTab = idx },
                            color = if (active) Color.White else colors.surface800,
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(1.dp, if (active) Color.White else colors.borderSubtle),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = label,
                                color = if (active) Color(0xFF0B1120) else colors.textSecondary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 6.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }

            when (selectedDetailTab) {
                0 -> {
                    if (detailLoading) {
                        item(key = "ep_loading") {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 18.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(color = accent, modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                                Text("Đang lấy danh sách tập...", color = colors.textSecondary, fontSize = 13.sp)
                            }
                        }
                    } else if (detailError != null && item.episodes.isEmpty()) {
                        item(key = "ep_error") {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(detailError, color = colors.warning, fontSize = 13.sp)
                                OutlinedButton(onClick = onReloadDetail) {
                                    Text("Thử tải lại", color = accent)
                                }
                            }
                        }
                    } else if (serverGroups.isEmpty()) {
                        item(key = "ep_empty") {
                            Text(
                                text = "Phim hiện chưa có tập phát khả dụng.",
                                color = colors.textSecondary,
                                fontSize = 13.sp,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp)
                            )
                        }
                    } else {
                        if (serverGroups.size > 1) {
                            item(key = "ep_servers") {
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    itemsIndexed(serverGroups) { idx, grp ->
                                        val active = idx == safeServerIdx
                                        Surface(
                                            onClick = { selectedServerIdx = idx },
                                            color = if (active) accent.copy(alpha = 0.22f) else colors.surface900,
                                            shape = RoundedCornerShape(10.dp),
                                            border = BorderStroke(1.dp, if (active) accent else colors.borderSubtle)
                                        ) {
                                            Text(
                                                text = "${grp.serverName} (${grp.episodes.size})",
                                                color = if (active) accent else colors.textSecondary,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                softWrap = false,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (resolvingEpisodeVideoId != null || resolvedEpisodeError != null || resolvedEpisodeStreams.size > 1) {
                            item(key = "stremio_stream_status") {
                                MobileVodStremioStreamBar(
                                    resolvingVideoId = resolvingEpisodeVideoId,
                                    resolvingLabel = resolvingEpisodeLabel,
                                    resolvedStreams = resolvedEpisodeStreams,
                                    resolvedError = resolvedEpisodeError,
                                    activeStreamUrl = activeEpisode?.url,
                                    accent = accent,
                                    onSelectStream = onSelectResolvedStream
                                )
                            }
                        }

                        if (hasSeasonPicker) {
                            item(key = "ep_seasons") {
                                MobileVodSeasonPickerRow(
                                    seasons = availableSeasons,
                                    selectedSeason = selectedSeason,
                                    accent = accent,
                                    onSelectSeason = { selectedSeason = it }
                                )
                            }
                        }

                        val rows = displayedEpisodes.chunked(epCols)
                        itemsIndexed(rows, key = { rIdx, _ -> "ep_row_${safeServerIdx}_${selectedSeason}_$rIdx" }) { rIdx, rowEps ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                rowEps.forEachIndexed { cIdx, epDisp ->
                                    val isPlaying = (activeEpisode?.url?.isNotBlank() == true && activeEpisode.url == epDisp.episode.url) ||
                                        (activeEpisode?.stremioVideoId?.isNotBlank() == true && activeEpisode.stremioVideoId == epDisp.episode.stremioVideoId)
                                    val isResolvingThis = resolvingEpisodeVideoId != null && resolvingEpisodeVideoId == epDisp.episode.stremioVideoId
                                    val isFirstHighlight = activeEpisode == null && !isResolvingThis && rIdx == 0 && cIdx == 0
                                    Surface(
                                        onClick = { onPlayEpisode(epDisp.episode) },
                                        color = when {
                                            isPlaying -> accent
                                            isResolvingThis || isFirstHighlight -> accent.copy(alpha = 0.20f)
                                            else -> colors.surface800
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(
                                            1.dp,
                                            if (isPlaying || isResolvingThis || isFirstHighlight) accent else colors.borderSubtle
                                        ),
                                        modifier = Modifier.weight(1f).height(42.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
                                            Text(
                                                text = if (isResolvingThis) "..." else formatMobileEpisodeButtonLabel(epDisp, hasSeasonPicker),
                                                color = when {
                                                    isPlaying -> colors.onAccent
                                                    isResolvingThis || isFirstHighlight -> accent
                                                    else -> colors.textPrimary
                                                },
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                                repeat(epCols - rowEps.size) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }

                    if (relatedList.isNotEmpty()) {
                        item(key = "detail_suggested_rail") {
                            MobileVodDetailSuggestedRail(
                                items = relatedList.take(10),
                                accent = accent,
                                onSelectItem = onSelectRelated,
                                onViewAll = { selectedDetailTab = 2 }
                            )
                        }
                    }
                }

                1 -> {
                    item(key = "info_body") {
                        MobileVodDetailInfoSection(
                            item = item,
                            activeSourceLabel = activeSourceLabel
                        )
                    }
                }

                else -> {
                    if (relatedList.isEmpty()) {
                        item(key = "related_empty") {
                            Text(
                                text = "Chưa có phim liên quan trong danh sách hiện tại.",
                                color = colors.textSecondary,
                                fontSize = 13.sp,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp)
                            )
                        }
                    } else {
                        items(relatedList, key = { "rel_${it.id}" }) { rel ->
                            MobileVodRelatedRow(
                                item = rel,
                                accent = accent,
                                onClick = { onSelectRelated(rel) }
                            )
                        }
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun MobileVodDetailBackdrop(
    item: VodItem,
    activeSourceLabel: String,
    accent: Color,
    canPlay: Boolean,
    onPlayMain: () -> Unit,
    onBack: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    val context = LocalContext.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .background(colors.surface900)
    ) {
        if (item.posterUrl.isNotBlank()) {
            val req = remember(item.posterUrl, item.referer, context) {
                ImageRequest.Builder(context)
                    .data(item.posterUrl)
                    .apply { if (item.referer.isNotBlank()) addHeader("Referer", item.referer) }
                    .crossfade(true)
                    .build()
            }
            AsyncImage(
                model = req,
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Movie, contentDescription = null, tint = accent, modifier = Modifier.size(48.dp))
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0x99020617),
                            Color(0x26020617),
                            colors.background950
                        )
                    )
                )
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                onClick = onBack,
                color = Color.Black.copy(alpha = 0.56f),
                shape = CircleShape,
                modifier = Modifier.size(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Quay lại", tint = Color.White, modifier = Modifier.size(20.dp))
                }
            }

            Surface(
                color = Color.Black.copy(alpha = 0.56f),
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f))
            ) {
                Text(
                    text = activeSourceLabel,
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }

        if (canPlay) {
            Surface(
                onClick = onPlayMain,
                color = accent,
                shape = CircleShape,
                shadowElevation = 8.dp,
                border = BorderStroke(2.dp, Color.White.copy(alpha = 0.85f)),
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(56.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = "Phát phim", tint = colors.onAccent, modifier = Modifier.size(32.dp))
                }
            }
        }
    }
}

@Composable
private fun MobileVodDetailInfoSection(
    item: VodItem,
    activeSourceLabel: String
) {
    val colors = LocalQuanglnColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            color = colors.surface900,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, colors.borderSubtle),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Nội dung phim", color = colors.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Text(
                    text = item.description.ifBlank { "Chưa có mô tả chi tiết cho phim này." },
                    color = colors.textSecondary,
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                )
            }
        }

        Surface(
            color = colors.surface900,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, colors.borderSubtle),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val infoRows = listOf(
                    "Năm phát hành" to item.year.ifBlank { "Đang cập nhật" },
                    "Quốc gia" to item.area.ifBlank { "Đang cập nhật" },
                    "Thể loại" to item.categoryName.ifBlank { "Đang cập nhật" },
                    "Trạng thái" to item.remarks.ifBlank { "Đang cập nhật" },
                    "Tổng số tập / luồng" to "${item.episodes.size}",
                    "Nguồn API" to activeSourceLabel
                )
                infoRows.forEachIndexed { idx, (k, v) ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(k, color = colors.textSecondary, fontSize = 12.5.sp, modifier = Modifier.weight(0.38f))
                        Text(v, color = colors.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(0.62f))
                    }
                    if (idx < infoRows.lastIndex) {
                        HorizontalDivider(color = colors.borderSubtle.copy(alpha = 0.5f))
                    }
                }
            }
        }
    }
}

@Composable
private fun MobileVodRelatedRow(
    item: VodItem,
    accent: Color,
    onClick: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    val context = LocalContext.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(width = 128.dp, height = 74.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.surface800)
        ) {
            if (item.posterUrl.isNotBlank()) {
                val req = remember(item.posterUrl, item.referer, context) {
                    ImageRequest.Builder(context)
                        .data(item.posterUrl)
                        .apply { if (item.referer.isNotBlank()) addHeader("Referer", item.referer) }
                        .crossfade(true)
                        .build()
                }
                AsyncImage(
                    model = req,
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Movie, contentDescription = null, tint = accent, modifier = Modifier.size(26.dp))
                }
            }
            val badge = item.year.ifBlank { item.remarks }
            if (badge.isNotBlank()) {
                Surface(
                    color = Color.Black.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(5.dp),
                    modifier = Modifier.align(Alignment.TopEnd).padding(4.dp)
                ) {
                    Text(
                        text = badge.take(10),
                        color = Color.White,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                    )
                }
            }
        }

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = item.title,
                color = colors.textPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (item.displayMeta.isNotBlank()) {
                Text(
                    text = item.displayMeta,
                    color = colors.textSecondary,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private fun groupVodEpisodesByServer(episodes: List<VodEpisode>): List<VodEpisodeServerGroup> {
    if (episodes.isEmpty()) return emptyList()
    val grouped = LinkedHashMap<String, MutableList<VodEpisodeDisplay>>()
    episodes.forEach { ep ->
        val m = SERVER_PREFIX_REGEX.matchEntire(ep.label.trim())
        val serverName = m?.groupValues?.getOrNull(1)?.trim()?.ifBlank { "Mặc định" } ?: "Mặc định"
        val rawEp = m?.groupValues?.getOrNull(2)?.trim() ?: ep.label.trim()
        val shortLbl = rawEp.removeSuffix(" (Web)").trim().ifBlank { rawEp }
        grouped.getOrPut(serverName) { mutableListOf() }.add(VodEpisodeDisplay(ep, shortLbl))
    }
    return grouped.map { (srv, list) -> VodEpisodeServerGroup(srv, list) }
}

private fun formatEpisodeActionLabel(rawLabel: String): String {
    val clean = rawLabel.trim()
    val lower = clean.lowercase()
    return if (lower.startsWith("tập") || lower.startsWith("full") || lower.startsWith("hd") || lower.startsWith("vietsub")) {
        "Xem $clean"
    } else {
        "Xem tập $clean"
    }
}

@Composable
private fun MobileVodDetailSuggestedRail(
    items: List<VodItem>,
    accent: Color,
    onSelectItem: (VodItem) -> Unit,
    onViewAll: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    val context = LocalContext.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Phim đề xuất",
                color = colors.textPrimary,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = "Xem tất cả",
                color = accent,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.clickable(onClick = onViewAll)
            )
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(items, key = { "sug_${it.id}" }) { sug ->
                Column(
                    modifier = Modifier
                        .width(108.dp)
                        .clickable { onSelectItem(sug) },
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(0.68f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.surface800)
                    ) {
                        if (sug.posterUrl.isNotBlank()) {
                            val req = remember(sug.posterUrl, sug.referer, context) {
                                ImageRequest.Builder(context)
                                    .data(sug.posterUrl)
                                    .apply { if (sug.referer.isNotBlank()) addHeader("Referer", sug.referer) }
                                    .crossfade(true)
                                    .build()
                            }
                            AsyncImage(
                                model = req,
                                contentDescription = sug.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Movie, contentDescription = null, tint = accent, modifier = Modifier.size(26.dp))
                            }
                        }
                        val badge = sug.year.ifBlank { sug.remarks }
                        if (badge.isNotBlank()) {
                            Surface(
                                color = Color(0xCC020617),
                                shape = RoundedCornerShape(5.dp),
                                border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
                                modifier = Modifier.align(Alignment.TopEnd).padding(5.dp)
                            ) {
                                Text(
                                    text = badge.take(8),
                                    color = accent,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = sug.title,
                        color = colors.textPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        lineHeight = 15.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun MobileVodAltSourcesBar(
    currentSourceName: String,
    alternatives: List<VodDetailAlternative>,
    searching: Boolean,
    accent: Color,
    onSwitch: (VodDetailAlternative) -> Unit
) {
    val colors = LocalQuanglnColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Đổi nguồn phát:",
                color = colors.textSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
            if (searching && alternatives.isEmpty()) {
                Text(
                    text = "Đang kiểm tra nguồn khác...",
                    color = accent,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item(key = "alt_cur") {
                Surface(
                    color = accent.copy(alpha = 0.2f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, accent)
                ) {
                    Text(
                        text = "✓ $currentSourceName",
                        color = colors.textPrimary,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
            items(alternatives, key = { "alt_${it.source.id}_${it.item.id}" }) { alt ->
                val pingPart = if (alt.pingMs > 0) " • ${alt.pingMs}ms" else ""
                val qualPart = alt.item.remarks.takeIf { it.isNotBlank() }?.let { " • ${it.take(10)}" } ?: ""
                Surface(
                    onClick = { onSwitch(alt) },
                    color = colors.surface800,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, colors.borderSubtle)
                ) {
                    Text(
                        text = "↻ ${alt.source.name}$pingPart$qualPart",
                        color = colors.textPrimary,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun MobileVodSeasonPickerRow(
    seasons: List<Int>,
    selectedSeason: Int,
    accent: Color,
    onSelectSeason: (Int) -> Unit
) {
    val colors = LocalQuanglnColors.current
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(seasons, key = { "mob_season_$it" }) { s ->
            val active = s == selectedSeason
            val label = if (s > 0) "Mùa $s" else "Đặc biệt"
            Surface(
                onClick = { onSelectSeason(s) },
                color = if (active) accent.copy(alpha = 0.22f) else colors.surface900,
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, if (active) accent else colors.borderSubtle)
            ) {
                Text(
                    text = label,
                    color = if (active) accent else colors.textSecondary,
                    fontSize = 12.sp,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 6.5.dp)
                )
            }
        }
    }
}

@Composable
private fun MobileVodStremioStreamBar(
    resolvingVideoId: String?,
    resolvingLabel: String,
    resolvedStreams: List<VodEpisode>,
    resolvedError: String?,
    activeStreamUrl: String?,
    accent: Color,
    onSelectStream: (VodEpisode) -> Unit
) {
    val colors = LocalQuanglnColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (resolvingVideoId != null) {
            Surface(
                color = accent.copy(alpha = 0.14f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(color = accent, modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Text(
                        text = "Đang tìm nguồn phát cho ${resolvingLabel.ifBlank { "tập này" }} từ các Stremio Addon...",
                        color = accent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
        if (resolvedError != null) {
            Surface(
                color = colors.warning.copy(alpha = 0.12f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, colors.warning.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = resolvedError,
                    color = colors.warning,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                )
            }
        }
        if (resolvedStreams.size > 1) {
            Text(
                text = "Chọn nguồn phát (${resolvedStreams.size}):",
                color = colors.textSecondary,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                itemsIndexed(resolvedStreams, key = { idx, ep -> "mob_st_${idx}_${ep.url}" }) { _, ep ->
                    val active = activeStreamUrl != null && activeStreamUrl == ep.url
                    Surface(
                        onClick = { onSelectStream(ep) },
                        color = if (active) accent.copy(alpha = 0.22f) else colors.surface800,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, if (active) accent else colors.borderSubtle)
                    ) {
                        Text(
                            text = ep.label,
                            color = if (active) accent else colors.textPrimary,
                            fontSize = 11.5.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }
    }
}
