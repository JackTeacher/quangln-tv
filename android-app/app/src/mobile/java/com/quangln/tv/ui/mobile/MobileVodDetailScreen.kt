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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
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
import com.quangln.tv.core.vod.VodVideoPreviewResult
import com.quangln.tv.core.vod.formatVodPreviewTimestamp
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
    isModelFollowed: Boolean = false,
    onToggleFollowModel: () -> Unit = {},
    onOpenModelProfile: () -> Unit = {},
    onSelectTag: (String) -> Unit = {},
    onSelectActor: (String) -> Unit = {},
    onSelectChannel: (String) -> Unit = {},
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
    failedStreamUrls: Set<String> = emptySet(),
    autoFailoverNotice: String? = null,
    detailPreview: VodVideoPreviewResult? = null,
    detailPreviewLoading: Boolean = false,
    stremioConfigureUrl: String? = null,
    onOpenStremioConfigure: ((String) -> Unit)? = null,
    onRetryActiveEpisode: () -> Unit = {},
    onOpenActiveInWebView: () -> Unit = {},
    onSelectResolvedStream: (VodEpisode) -> Unit = {},
    onSwitchAlternative: (VodDetailAlternative) -> Unit = {},
    onSetVodFullscreen: (fullscreen: Boolean, preferPortrait: Boolean) -> Unit,
    onRotateVodOrientation: () -> Unit,
    onPlayEpisode: (VodEpisode) -> Unit,
    onPlayEpisodeAt: (VodEpisode, Long) -> Unit = { ep, _ -> onPlayEpisode(ep) },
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
    var webVideoVertical by remember(activeEpisode?.url) { mutableStateOf(false) }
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
                Modifier.fillMaxWidth().aspectRatio(16f / 9f).clipToBounds()
            }
            if (activeEpisodeIsExo) {
                MobileVodExoPlayerBox(
                    viewModel = viewModel,
                    title = item.title,
                    movieYear = item.year,
                    movieOriginalTitle = item.originalTitle,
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
                    onRetryPlayback = onRetryActiveEpisode,
                    onOpenInWebView = onOpenActiveInWebView,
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
                    onVideoAspectDetected = { w, h ->
                        if (w > 0 && h > 0) webVideoVertical = h > w
                    },
                    onToggleFullscreen = { next ->
                        onSetVodFullscreen(next, if (next) webVideoVertical else true)
                    },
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
                detailPreview = detailPreview,
                detailPreviewLoading = detailPreviewLoading,
                onPlayMain = { firstPlayable?.let(onPlayEpisode) },
                onPlayAtTimestamp = { tsMs -> firstPlayable?.let { onPlayEpisodeAt(it, tsMs) } },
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
                            if (item.remarks.isNotBlank() && !item.remarks.equals(modeBadge, ignoreCase = true)) {
                                add(item.remarks to false)
                            }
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
                        val canConfigureAddon = activeEpisode == null &&
                            firstPlayable == null &&
                            !detailLoading &&
                            !stremioConfigureUrl.isNullOrBlank() &&
                            onOpenStremioConfigure != null
                        Button(
                            onClick = {
                                when {
                                    activeEpisode != null -> {
                                        val slot = viewModel.coordinator.uiState.value.slotStates.firstOrNull()
                                        val isVert = if (activeEpisodeIsExo) {
                                            (slot?.videoHeight ?: 0) > (slot?.videoWidth ?: 0) &&
                                                (slot?.videoWidth ?: 0) > 0
                                        } else {
                                            webVideoVertical
                                        }
                                        onSetVodFullscreen(true, isVert)
                                    }
                                    canConfigureAddon -> onOpenStremioConfigure?.invoke(stremioConfigureUrl!!)
                                    else -> firstPlayable?.let(onPlayEpisode)
                                }
                            },
                            enabled = firstPlayable != null || activeEpisode != null || canConfigureAddon,
                            shape = RoundedCornerShape(999.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = accent,
                                contentColor = colors.onAccent,
                                disabledContainerColor = colors.surface800,
                                disabledContentColor = colors.textSecondary
                            ),
                            modifier = Modifier.weight(1f).height(42.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp)
                        ) {
                            Icon(
                                imageVector = when {
                                    activeEpisode != null -> Icons.Rounded.Fullscreen
                                    canConfigureAddon -> Icons.Rounded.Tune
                                    else -> Icons.Rounded.PlayArrow
                                },
                                contentDescription = null,
                                modifier = Modifier.size(19.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            val firstLbl = activeEpisodes.firstOrNull()?.shortLabel
                            Text(
                                text = when {
                                    activeEpisode != null -> "Toàn màn hình"
                                    detailLoading -> "Đang tải tập..."
                                    canConfigureAddon -> "Cấu hình Addon"
                                    firstLbl != null && item.episodes.size > 1 -> formatEpisodeActionLabel(firstLbl)
                                    firstLbl != null -> "Xem ngay"
                                    else -> "Chưa có nguồn"
                                },
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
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

            if (item.actors.isNotEmpty() || item.channelName.isNotBlank()) {
                item(key = "detail_vl_actors_and_channels") {
                    MobileVodDetailActorsAndChannelsBar(
                        item = item,
                        accent = accent,
                        onSelectActor = onSelectActor,
                        onSelectChannel = onSelectChannel,
                        onSelectTag = onSelectTag
                    )
                }
            } else if (item.modelSlug.isNotBlank() || item.tags.isNotEmpty()) {
                item(key = "detail_model_and_tags") {
                    MobileVodDetailTagsAndModelBar(
                        item = item,
                        isModelFollowed = isModelFollowed,
                        accent = accent,
                        onOpenModelProfile = onOpenModelProfile,
                        onToggleFollowModel = onToggleFollowModel,
                        onSelectTag = onSelectTag
                    )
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
                val epCount = item.episodes.size
                val tabLabels = listOf(
                    when {
                        epCount >= 100 -> "Tập ($epCount)"
                        epCount > 0 -> "Tập phim ($epCount)"
                        else -> "Tập phim"
                    },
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
                                if (!stremioConfigureUrl.isNullOrBlank() && onOpenStremioConfigure != null) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = { onOpenStremioConfigure(stremioConfigureUrl) },
                                            colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = colors.onAccent),
                                            shape = RoundedCornerShape(999.dp)
                                        ) {
                                            Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(5.dp))
                                            Text("Cấu hình Addon", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                                        }
                                        OutlinedButton(
                                            onClick = onReloadDetail,
                                            shape = RoundedCornerShape(999.dp)
                                        ) {
                                            Text("Thử tải lại", color = accent, fontSize = 12.5.sp)
                                        }
                                    }
                                    Text(
                                        text = "Sau khi đăng nhập / cài đặt trên web addon, bấm nút Install hoặc \"✓ Lưu cấu hình\" ở góc trên.",
                                        color = colors.textSecondary,
                                        fontSize = 11.5.sp
                                    )
                                } else {
                                    OutlinedButton(onClick = onReloadDetail) {
                                        Text("Thử tải lại", color = accent)
                                    }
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
                                    failedStreamUrls = failedStreamUrls,
                                    autoFailoverNotice = autoFailoverNotice,
                                    configureUrl = stremioConfigureUrl,
                                    onOpenConfigure = onOpenStremioConfigure,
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

                        val effectiveEpCols = when {
                            displayedEpisodes.size <= 1 -> 1
                            displayedEpisodes.size == 2 -> 2
                            else -> epCols
                        }
                        val rows = displayedEpisodes.chunked(effectiveEpCols)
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
                                repeat(effectiveEpCols - rowEps.size) {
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
    detailPreview: VodVideoPreviewResult? = null,
    detailPreviewLoading: Boolean = false,
    onPlayMain: () -> Unit,
    onPlayAtTimestamp: (Long) -> Unit = { onPlayMain() },
    onBack: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .background(Color.Black)
    ) {
        MobileVodPreviewBackdropContent(
            item = item,
            accent = accent,
            canPlay = canPlay,
            detailPreview = detailPreview,
            detailPreviewLoading = detailPreviewLoading,
            onPlayMain = onPlayMain,
            onPlayAtTimestamp = onPlayAtTimestamp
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
    }
}

@Composable
private fun MobileVodPreviewBackdropContent(
    item: VodItem,
    accent: Color,
    canPlay: Boolean,
    detailPreview: VodVideoPreviewResult?,
    detailPreviewLoading: Boolean,
    onPlayMain: () -> Unit,
    onPlayAtTimestamp: (Long) -> Unit
) {
    val colors = LocalQuanglnColors.current
    val context = LocalContext.current
    val frames = detailPreview?.frames.orEmpty()
    val storyboardUrl = detailPreview?.storyboardImageUrl.orEmpty()

    Box(modifier = Modifier.fillMaxSize()) {
        when {
            frames.isNotEmpty() -> {
                val rows = frames.take(6).chunked(3)
                Column(
                    modifier = Modifier.fillMaxSize().background(Color.Black),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    rows.forEach { rowFrames ->
                        Row(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            rowFrames.forEach { frame ->
                                val fReq = remember(frame.filePath, context) {
                                    ImageRequest.Builder(context)
                                        .data(java.io.File(frame.filePath))
                                        .crossfade(true)
                                        .build()
                                }
                                Surface(
                                    onClick = { if (canPlay) onPlayAtTimestamp(frame.timestampMs) },
                                    color = Color(0xFF0B1120),
                                    modifier = Modifier.weight(1f).fillMaxSize()
                                ) {
                                    Box(modifier = Modifier.fillMaxSize()) {
                                        AsyncImage(
                                            model = fReq,
                                            contentDescription = formatVodPreviewTimestamp(frame.timestampMs),
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                        Surface(
                                            color = Color(0xC8020617),
                                            shape = RoundedCornerShape(4.dp),
                                            modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp)
                                        ) {
                                            Text(
                                                text = formatVodPreviewTimestamp(frame.timestampMs),
                                                color = Color.White,
                                                fontSize = 9.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            repeat((3 - rowFrames.size).coerceAtLeast(0)) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
                Surface(
                    color = Color(0xCC020617),
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.align(Alignment.BottomStart).padding(start = 10.dp, bottom = 8.dp)
                ) {
                    Text(
                        text = "Xem trước 2×3 • Chạm ô để tua",
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            storyboardUrl.isNotBlank() -> {
                val sReq = remember(storyboardUrl, detailPreview?.storyboardReferer, context) {
                    ImageRequest.Builder(context)
                        .data(storyboardUrl)
                        .apply {
                            val ref = detailPreview?.storyboardReferer.orEmpty()
                            if (ref.isNotBlank()) addHeader("Referer", ref)
                        }
                        .crossfade(true)
                        .build()
                }
                AsyncImage(
                    model = sReq,
                    contentDescription = "Xem trước ${item.title}",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize().background(Color.Black)
                )
                Surface(
                    color = Color(0xCC020617),
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.align(Alignment.BottomEnd).padding(end = 10.dp, bottom = 8.dp)
                ) {
                    Text(
                        text = detailPreview?.sourceLabel?.ifBlank { "Xem trước" } ?: "Xem trước",
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            else -> {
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
                                listOf(Color(0x99020617), Color(0x26020617), colors.background950)
                            )
                        )
                )
                if (detailPreviewLoading) {
                    Surface(
                        color = Color(0xCC020617),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.align(Alignment.BottomEnd).padding(end = 10.dp, bottom = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            CircularProgressIndicator(color = accent, modifier = Modifier.size(11.dp), strokeWidth = 1.6.dp)
                            Text("Đang tạo xem trước...", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        if (canPlay && frames.isEmpty()) {
            Surface(
                onClick = onPlayMain,
                color = accent,
                shape = CircleShape,
                shadowElevation = 8.dp,
                border = BorderStroke(2.dp, Color.White.copy(alpha = 0.85f)),
                modifier = Modifier.align(Alignment.Center).size(56.dp)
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

private val STREAM_PREFIX_REGEX = Regex("^\\[([^\\]]+)\\]\\s*(.+)$")

private fun formatCleanAltRemark(raw: String): String {
    val clean = raw
        .substringBefore(" • ")
        .substringBefore(" (")
        .substringBefore("(")
        .trim()
    return clean.take(18).trimEnd(' ', '-', '•', ',', '/')
}

private fun parseVodStreamLabel(ep: VodEpisode): Pair<String, String> {
    val trimmed = ep.label.trim()
    val match = STREAM_PREFIX_REGEX.matchEntire(trimmed)
    return if (match != null) {
        val addon = match.groupValues[1].trim()
        val title = match.groupValues[2].trim().ifBlank { trimmed }
        addon to title
    } else {
        "" to trimmed
    }
}

private fun detectVodStreamFormatBadge(ep: VodEpisode): String = when {
    ep.isEmbed -> "WEB"
    ep.streamType.equals("hls", ignoreCase = true) || ".m3u8" in ep.url.lowercase() -> "HLS"
    ep.streamType.equals("mp4", ignoreCase = true) || ".mp4" in ep.url.lowercase() -> "MP4"
    else -> "HD"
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
    Surface(
        color = Color(0xFF0E1624),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Nguồn API khác",
                        color = colors.textPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Surface(
                        color = accent.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = "${alternatives.size + 1} nguồn",
                            color = accent,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
                if (searching && alternatives.isEmpty()) {
                    Text(
                        text = "Đang dò thêm...",
                        color = accent,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item(key = "alt_cur") {
                    Surface(
                        color = accent.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.85f))
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(1.dp)
                        ) {
                            Text(
                                text = "✓ $currentSourceName",
                                color = Color.White,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                            Text(
                                text = "Đang xem",
                                color = accent,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
                items(alternatives, key = { "alt_${it.source.id}_${it.item.id}" }) { alt ->
                    MobileVodAltSourceCard(alt = alt, onClick = { onSwitch(alt) })
                }
            }
        }
    }
}

@Composable
private fun MobileVodAltSourceCard(
    alt: VodDetailAlternative,
    onClick: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    val pingColor = when {
        alt.pingMs <= 0 -> colors.textSecondary
        alt.pingMs < 600 -> Color(0xFF34D399)
        alt.pingMs <= 1500 -> Color(0xFFFBBF24)
        else -> Color(0xFFFB7185)
    }
    val remark = remember(alt.item.remarks) { formatCleanAltRemark(alt.item.remarks) }
    Surface(
        onClick = onClick,
        color = colors.surface800,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "↻ ${alt.source.name}",
                    color = colors.textPrimary,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false
                )
                if (alt.pingMs > 0) {
                    Text(
                        text = "${alt.pingMs}ms",
                        color = pingColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
            if (remark.isNotBlank()) {
                Text(
                    text = remark,
                    color = colors.textSecondary,
                    fontSize = 9.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 150.dp)
                )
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
    failedStreamUrls: Set<String> = emptySet(),
    autoFailoverNotice: String? = null,
    configureUrl: String? = null,
    onOpenConfigure: ((String) -> Unit)? = null,
    accent: Color,
    onSelectStream: (VodEpisode) -> Unit
) {
    val colors = LocalQuanglnColors.current
    val listState = rememberLazyListState()
    val activeIdx = remember(resolvedStreams, activeStreamUrl) {
        if (activeStreamUrl.isNullOrBlank()) -1 else resolvedStreams.indexOfFirst { it.url == activeStreamUrl }
    }
    LaunchedEffect(activeIdx) {
        if (activeIdx >= 0) {
            listState.animateScrollToItem(activeIdx)
        }
    }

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
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = resolvedError,
                        color = colors.warning,
                        fontSize = 12.sp
                    )
                    if (!configureUrl.isNullOrBlank() && onOpenConfigure != null) {
                        Button(
                            onClick = { onOpenConfigure(configureUrl) },
                            colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = colors.onAccent),
                            shape = RoundedCornerShape(999.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.height(34.dp)
                        ) {
                            Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Cấu hình Addon", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
        if (resolvedStreams.size > 1) {
            Surface(
                color = Color(0xFF0E1624),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Luồng phát (${resolvedStreams.size})",
                                color = colors.textPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                            val deadCount = failedStreamUrls.count { url -> resolvedStreams.any { it.url == url } }
                            if (deadCount > 0) {
                                Surface(
                                    color = Color(0xFFFB7185).copy(alpha = 0.18f),
                                    shape = RoundedCornerShape(999.dp)
                                ) {
                                    Text(
                                        text = "$deadCount lỗi",
                                        color = Color(0xFFFB7185),
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.5.dp)
                                    )
                                }
                            }
                        }
                        val pillColor = if (autoFailoverNotice?.startsWith("✕") == true) {
                            Color(0xFFFB7185)
                        } else if (autoFailoverNotice != null) {
                            Color(0xFFFBBF24)
                        } else {
                            Color(0xFF34D399)
                        }
                        Surface(
                            color = pillColor.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = autoFailoverNotice ?: "⚡ Tự đổi khi lỗi",
                                color = pillColor,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .widthIn(max = 190.dp)
                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }

                    LazyRow(
                        state = listState,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        itemsIndexed(resolvedStreams, key = { idx, ep -> "mob_st_${idx}_${ep.url}" }) { idx, ep ->
                            val isActive = activeStreamUrl != null && activeStreamUrl == ep.url
                            val isFailed = ep.url in failedStreamUrls
                            MobileVodStreamCard(
                                index = idx,
                                episode = ep,
                                isActive = isActive,
                                isFailed = isFailed,
                                accent = accent,
                                onClick = { onSelectStream(ep) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MobileVodStreamCard(
    index: Int,
    episode: VodEpisode,
    isActive: Boolean,
    isFailed: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    val (addonTag, streamTitle) = remember(episode.label) { parseVodStreamLabel(episode) }
    val fmtBadge = remember(episode.url, episode.streamType) { detectVodStreamFormatBadge(episode) }
    val borderColor = when {
        isActive -> accent
        isFailed -> Color(0xFFFB7185).copy(alpha = 0.45f)
        else -> Color.White.copy(alpha = 0.10f)
    }
    val bgColor = when {
        isActive -> accent.copy(alpha = 0.20f)
        isFailed -> Color(0xFF2D1219).copy(alpha = 0.72f)
        else -> colors.surface800
    }
    val badgeColor = when {
        isActive -> accent
        isFailed -> Color(0xFFFB7185)
        fmtBadge == "HLS" -> Color(0xFF34D399)
        fmtBadge == "WEB" -> Color(0xFFFBBF24)
        else -> Color(0xFF67E8F9)
    }
    val badgeText = when {
        isActive -> "▶ Đang phát"
        isFailed -> "✕ Lỗi"
        else -> fmtBadge
    }

    Surface(
        onClick = onClick,
        color = bgColor,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(if (isActive) 1.5.dp else 1.dp, borderColor),
        modifier = Modifier.widthIn(min = 132.dp, max = 216.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "#${index + 1}",
                    color = if (isActive) accent else colors.textSecondary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    softWrap = false
                )
                if (addonTag.isNotBlank()) {
                    Text(
                        text = addonTag,
                        color = colors.textSecondary,
                        fontSize = 9.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 88.dp)
                    )
                }
                Spacer(Modifier.weight(1f, fill = true))
                Surface(
                    color = badgeColor.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(4.dp)
                ) {
                    Text(
                        text = badgeText,
                        color = badgeColor,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
            }
            Text(
                text = streamTitle,
                color = when {
                    isFailed -> colors.textSecondary.copy(alpha = 0.65f)
                    isActive -> Color.White
                    else -> colors.textPrimary
                },
                fontSize = 11.5.sp,
                fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold,
                textDecoration = if (isFailed) TextDecoration.LineThrough else TextDecoration.None,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
