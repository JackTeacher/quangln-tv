package com.quangln.tv.ui.tv

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface as M3Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Surface as TvSurface
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.quangln.tv.core.data.UpscaleMode
import com.quangln.tv.core.data.VideoQualityCap
import com.quangln.tv.core.vod.VodApiSource
import com.quangln.tv.core.vod.VodDetailAlternative
import com.quangln.tv.core.vod.VodEpisode
import com.quangln.tv.core.vod.VodItem
import com.quangln.tv.core.vod.VodVideoPreviewResult
import com.quangln.tv.core.vod.formatVodPreviewTimestamp
import com.quangln.tv.ui.theme.LocalQuanglnColors
import kotlinx.coroutines.delay

data class TvVodPlaybackSession(
    val item: VodItem,
    val serverName: String,
    val episodes: List<VodEpisode>,
    val currentIndex: Int,
    val isMultiStreamMirror: Boolean = false,
    val resumePositionMs: Long = 0L
)

internal data class TvVodEpisodeDisplay(
    val episode: VodEpisode,
    val shortLabel: String
)

internal data class TvVodServerGroup(
    val serverName: String,
    val episodes: List<TvVodEpisodeDisplay>
)

private val TV_VOD_SERVER_PREFIX_REGEX = Regex("^\\[([^\\]]+)]\\s*(.+)$")

internal fun groupTvVodEpisodesByServer(episodes: List<VodEpisode>): List<TvVodServerGroup> {
    if (episodes.isEmpty()) return emptyList()
    val grouped = LinkedHashMap<String, MutableList<TvVodEpisodeDisplay>>()
    episodes.forEach { ep ->
        val m = TV_VOD_SERVER_PREFIX_REGEX.matchEntire(ep.label.trim())
        val serverName = m?.groupValues?.getOrNull(1)?.trim()?.ifBlank { "Mặc định" } ?: "Mặc định"
        val rawEp = m?.groupValues?.getOrNull(2)?.trim() ?: ep.label.trim()
        val shortLabel = rawEp
            .replace(Regex("\\s*\\((Web|HLS|MP4|Play)\\)\\s*$", RegexOption.IGNORE_CASE), "")
            .trim()
            .ifBlank { rawEp }
        grouped.getOrPut(serverName) { mutableListOf() }
            .add(TvVodEpisodeDisplay(episode = ep, shortLabel = shortLabel))
    }
    return grouped.map { (srv, list) -> TvVodServerGroup(srv, list) }
}

internal fun formatTvVodActionLabel(rawLabel: String): String {
    val clean = rawLabel.trim()
    val lower = clean.lowercase()
    return if (lower.startsWith("tập") || lower.startsWith("full") || lower.startsWith("hd") || lower.startsWith("vietsub")) {
        "Xem $clean"
    } else {
        "Xem tập $clean"
    }
}

@Composable
fun TvVodHeroSpotlight(
    item: VodItem,
    activeSourceLabel: String,
    accent: Color,
    onOpenDetail: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    val context = LocalContext.current
    M3Surface(
        color = colors.surface900,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 112.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        listOf(accent.copy(alpha = 0.20f), colors.surface900, colors.background950)
                    )
                )
                .padding(horizontal = 16.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    M3Surface(
                        color = accent,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = activeSourceLabel,
                            color = colors.onAccent,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                    if (item.displayMeta.isNotBlank()) {
                        Text(
                            text = item.displayMeta,
                            color = Color(0xFFCBD5E1),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Text(
                    text = item.title,
                    color = Color.White,
                    fontSize = 16.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = item.description.ifBlank { item.categoryName.ifBlank { "Nhấn OK để xem chi tiết & chọn tập" } },
                    color = Color(0xFFCBD5E1),
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 15.sp
                )
                TvFocusButton(
                    label = "▶ Xem / Chi tiết",
                    selected = true,
                    onClick = onOpenDetail
                )
            }

            Box(
                modifier = Modifier
                    .size(width = 74.dp, height = 100.dp)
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
                        Icon(Icons.Rounded.Movie, contentDescription = null, tint = accent, modifier = Modifier.size(30.dp))
                    }
                }
            }
        }
    }
}

private val TV_SEASON_EP_REGEX = Regex("(?i)\\bS(\\d+)E(\\d+)\\b")

private fun detectTvVodEpisodeSeason(ep: VodEpisode): Int {
    if (ep.season > 0) return ep.season
    if (ep.isLazyStremio && ep.season == 0) return 0
    val m = TV_SEASON_EP_REGEX.find(ep.label)
    return m?.groupValues?.getOrNull(1)?.toIntOrNull() ?: -1
}

private fun formatTvEpisodeGridLabel(epDisp: TvVodEpisodeDisplay, seasonFiltered: Boolean): String {
    if (seasonFiltered && epDisp.episode.episodeNumber > 0) {
        return if (epDisp.episode.season > 0) "Tập ${epDisp.episode.episodeNumber}" else "ĐB ${epDisp.episode.episodeNumber}"
    }
    return epDisp.shortLabel
}

@Composable
fun TvVodDetailOverlay(
    item: VodItem,
    detailLoading: Boolean,
    detailError: String?,
    activeSourceLabel: String,
    activeEpisodeUrl: String?,
    relatedItems: List<VodItem>,
    detailAlternatives: List<VodDetailAlternative> = emptyList(),
    searchingAlternatives: Boolean = false,
    resolvingEpisodeVideoId: String? = null,
    resolvingEpisodeLabel: String = "",
    resolvedEpisodeStreams: List<VodEpisode> = emptyList(),
    resolvedEpisodeError: String? = null,
    detailPreview: VodVideoPreviewResult? = null,
    detailPreviewLoading: Boolean = false,
    stremioConfigureUrl: String? = null,
    onOpenStremioConfigure: ((String) -> Unit)? = null,
    onSelectResolvedStream: (VodEpisode) -> Unit = {},
    isFavorite: Boolean = false,
    onToggleFavorite: () -> Unit = {},
    isModelFollowed: Boolean = false,
    onToggleFollowModel: () -> Unit = {},
    onOpenModelProfile: () -> Unit = {},
    onSelectTag: (String) -> Unit = {},
    onSelectActor: (String) -> Unit = {},
    onSelectChannel: (String) -> Unit = {},
    accent: Color,
    firstFocusRequester: FocusRequester,
    onPlayEpisode: (item: VodItem, serverName: String, serverEpisodes: List<VodEpisode>, episodeIndex: Int) -> Unit,
    onSwitchAlternative: (VodDetailAlternative) -> Unit = {},
    onSelectRelated: (VodItem) -> Unit,
    onReloadDetail: () -> Unit,
    onClose: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    val serverGroups = remember(item.id, item.episodes) {
        groupTvVodEpisodesByServer(item.episodes)
    }
    var selectedServerIdx by remember(item.id) { mutableIntStateOf(0) }
    val safeServerIdx = selectedServerIdx.coerceIn(0, (serverGroups.size - 1).coerceAtLeast(0))
    val activeServer = serverGroups.getOrNull(safeServerIdx)
    val activeEpisodes = activeServer?.episodes.orEmpty()
    val availableSeasons = remember(activeEpisodes) {
        val detected = activeEpisodes.map { detectTvVodEpisodeSeason(it.episode) }.distinct()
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
            activeEpisodes.filter { detectTvVodEpisodeSeason(it.episode) == selectedSeason }
        }
    }
    val firstEpDisp = displayedEpisodes.firstOrNull() ?: activeEpisodes.firstOrNull()
    val relatedList = remember(relatedItems, item.id) {
        relatedItems.filter { it.id != item.id }.take(12)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xF5050814), Color(0xFA020617))
                )
            )
            .padding(horizontal = 28.dp, vertical = 20.dp)
            .onPreviewKeyEvent { ev ->
                if (ev.type == KeyEventType.KeyDown && (ev.key == Key.Back || ev.key == Key.Escape)) {
                    onClose()
                    true
                } else {
                    false
                }
            }
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "tv_detail_header") {
                TvVodDetailHeaderSection(
                    item = item,
                    detailLoading = detailLoading,
                    activeSourceLabel = activeSourceLabel,
                    firstEpisodeLabel = firstEpDisp?.shortLabel,
                    isFavorite = isFavorite,
                    onToggleFavorite = onToggleFavorite,
                    accent = accent,
                    firstFocusRequester = firstFocusRequester,
                    onPlayFirst = {
                        if (firstEpDisp != null && activeServer != null) {
                            onPlayEpisode(
                                item,
                                activeServer.serverName,
                                displayedEpisodes.map { it.episode },
                                0
                            )
                        }
                    },
                    onReloadDetail = onReloadDetail,
                    onClose = onClose
                )
            }

            if (detailPreview?.hasPreview == true || detailPreviewLoading) {
                item(key = "tv_detail_preview") {
                    TvVodDetailPreviewSection(
                        itemTitle = item.title,
                        preview = detailPreview,
                        loading = detailPreviewLoading,
                        accent = accent,
                        onPlayFirst = {
                            if (firstEpDisp != null && activeServer != null) {
                                onPlayEpisode(
                                    item,
                                    activeServer.serverName,
                                    displayedEpisodes.map { it.episode },
                                    0
                                )
                            }
                        }
                    )
                }
            }

            if (item.actors.isNotEmpty() || item.channelName.isNotBlank()) {
                item(key = "tv_detail_vl_actors_and_channels") {
                    TvVodDetailActorsAndChannelsRow(
                        item = item,
                        accent = accent,
                        onSelectActor = onSelectActor,
                        onSelectChannel = onSelectChannel,
                        onSelectTag = onSelectTag
                    )
                }
            } else if (item.modelSlug.isNotBlank() || item.tags.isNotEmpty()) {
                item(key = "tv_detail_model_follow") {
                    TvVodDetailModelFollowRow(
                        item = item,
                        isModelFollowed = isModelFollowed,
                        onOpenModelProfile = onOpenModelProfile,
                        onToggleFollowModel = onToggleFollowModel,
                        onSelectTag = onSelectTag
                    )
                }
            }

            if (detailAlternatives.isNotEmpty() || searchingAlternatives) {
                item(key = "tv_detail_alts") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Nguồn API khác:",
                            color = colors.textSecondary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                        if (searchingAlternatives && detailAlternatives.isEmpty()) {
                            Text("Đang tìm nguồn thay thế...", color = accent, fontSize = 12.sp)
                        } else {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                item(key = "tv_alt_cur") {
                                    TvFocusButton(
                                        label = "✓ $activeSourceLabel",
                                        selected = true,
                                        onClick = {}
                                    )
                                }
                                items(detailAlternatives, key = { "tv_alt_${it.source.id}_${it.item.id}" }) { alt ->
                                    val pingPart = if (alt.pingMs > 0) " (${alt.pingMs}ms)" else ""
                                    TvFocusButton(
                                        label = "↻ ${alt.source.name}$pingPart",
                                        onClick = { onSwitchAlternative(alt) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (serverGroups.size > 1) {
                item(key = "tv_detail_servers") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Server phát:",
                            color = colors.textSecondary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            itemsIndexed(serverGroups) { idx, grp ->
                                TvFocusButton(
                                    label = "${grp.serverName} (${grp.episodes.size})",
                                    selected = idx == safeServerIdx,
                                    onClick = { selectedServerIdx = idx }
                                )
                            }
                        }
                    }
                }
            }

            item(key = "tv_detail_ep_title") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (activeEpisodes.isNotEmpty()) {
                            "Chọn tập phim (${activeEpisodes.size} tập)"
                        } else {
                            "Danh sách tập phim"
                        },
                        color = colors.textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    if (activeServer != null && activeEpisodes.isNotEmpty()) {
                        Text(
                            text = activeServer.serverName,
                            color = accent,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            when {
                detailLoading -> {
                    item(key = "tv_ep_loading") {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(vertical = 8.dp)
                        ) {
                            CircularProgressIndicator(color = accent, modifier = Modifier.size(22.dp))
                            Text("Đang lấy danh sách tập...", color = colors.textPrimary, fontSize = 13.sp)
                        }
                    }
                }
                detailError != null && item.episodes.isEmpty() -> {
                    item(key = "tv_ep_err") {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(detailError, color = colors.warning, fontSize = 13.sp, modifier = Modifier.weight(1f, fill = false))
                            if (!stremioConfigureUrl.isNullOrBlank() && onOpenStremioConfigure != null) {
                                TvFocusButton(
                                    label = "Cấu hình Addon",
                                    selected = true,
                                    onClick = { onOpenStremioConfigure(stremioConfigureUrl) }
                                )
                            }
                            TvFocusButton(label = "Thử tải lại", onClick = onReloadDetail)
                        }
                    }
                }
                activeEpisodes.isEmpty() -> {
                    item(key = "tv_ep_empty") {
                        Text(
                            text = "Không tìm thấy tập / luồng phát khả dụng.",
                            color = colors.warning,
                            fontSize = 13.sp
                        )
                    }
                }
                else -> {
                    val rows = displayedEpisodes.chunked(6)
                    if (resolvingEpisodeVideoId != null || resolvedEpisodeError != null || resolvedEpisodeStreams.size > 1) {
                        item(key = "tv_stremio_stream_status") {
                            TvVodStremioStreamBar(
                                resolvingVideoId = resolvingEpisodeVideoId,
                                resolvingLabel = resolvingEpisodeLabel,
                                resolvedStreams = resolvedEpisodeStreams,
                                resolvedError = resolvedEpisodeError,
                                activeStreamUrl = activeEpisodeUrl,
                                configureUrl = stremioConfigureUrl,
                                onOpenConfigure = onOpenStremioConfigure,
                                accent = accent,
                                onSelectStream = onSelectResolvedStream
                            )
                        }
                    }
                    if (hasSeasonPicker) {
                        item(key = "tv_ep_seasons") {
                            TvVodSeasonPickerRow(
                                seasons = availableSeasons,
                                selectedSeason = selectedSeason,
                                onSelectSeason = { selectedSeason = it }
                            )
                        }
                    }
                    itemsIndexed(rows, key = { rIdx, _ -> "tv_ep_row_${safeServerIdx}_${selectedSeason}_$rIdx" }) { rIdx, rowEps ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowEps.forEachIndexed { cIdx, epDisp ->
                                val epIdx = rIdx * 6 + cIdx
                                val isPlaying = activeEpisodeUrl != null && activeEpisodeUrl == epDisp.episode.url
                                val isResolvingThis = resolvingEpisodeVideoId != null && resolvingEpisodeVideoId == epDisp.episode.stremioVideoId
                                TvFocusButton(
                                    label = if (isResolvingThis) "Đang tải..." else formatTvEpisodeGridLabel(epDisp, hasSeasonPicker),
                                    selected = isPlaying || isResolvingThis || (activeEpisodeUrl == null && epIdx == 0),
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        onPlayEpisode(
                                            item,
                                            activeServer?.serverName ?: "Mặc định",
                                            displayedEpisodes.map { it.episode },
                                            epIdx
                                        )
                                    }
                                )
                            }
                            repeat(6 - rowEps.size) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            if (relatedList.isNotEmpty()) {
                item(key = "tv_detail_related") {
                    TvVodRelatedRail(
                        items = relatedList,
                        accent = accent,
                        onSelectRelated = onSelectRelated
                    )
                }
            }
        }
    }
}

@Composable
private fun TvVodDetailHeaderSection(
    item: VodItem,
    detailLoading: Boolean,
    activeSourceLabel: String,
    firstEpisodeLabel: String?,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    accent: Color,
    firstFocusRequester: FocusRequester,
    onPlayFirst: () -> Unit,
    onReloadDetail: () -> Unit,
    onClose: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    val context = LocalContext.current
    val modeBadge = when {
        item.episodes.isEmpty() -> "VOD"
        item.episodes.any { it.isLazyStremio } -> "Stremio"
        item.episodes.all { it.isEmbed } -> "WebView"
        item.episodes.any { it.streamType == "auto" } -> "HTTP • Auto"
        item.episodes.any { it.streamType == "hls" } -> "HLS • HD"
        else -> "MP4"
    }

    M3Surface(
        color = colors.surface900,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        listOf(accent.copy(alpha = 0.20f), colors.surface900, colors.background950)
                    )
                )
                .padding(18.dp),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(width = 114.dp, height = 158.dp)
                    .clip(RoundedCornerShape(12.dp))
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
                        Icon(Icons.Rounded.Movie, contentDescription = null, tint = accent, modifier = Modifier.size(38.dp))
                    }
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TvFocusButton(
                        label = "← Quay lại",
                        modifier = if (firstEpisodeLabel == null) Modifier.focusRequester(firstFocusRequester) else Modifier,
                        onClick = onClose
                    )
                    M3Surface(color = accent, shape = RoundedCornerShape(6.dp)) {
                        Text(
                            text = modeBadge,
                            color = colors.onAccent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    M3Surface(
                        color = colors.surface800,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, colors.borderSubtle)
                    ) {
                        Text(
                            text = activeSourceLabel,
                            color = colors.textPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                Text(
                    text = item.title,
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                if (item.displayMeta.isNotBlank()) {
                    Text(
                        text = item.displayMeta,
                        color = accent,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (item.description.isNotBlank()) {
                    Text(
                        text = item.description,
                        color = Color(0xFFCBD5E1),
                        fontSize = 12.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        lineHeight = 16.sp
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (firstEpisodeLabel != null) {
                        TvFocusButton(
                            label = "▶ ${formatTvVodActionLabel(firstEpisodeLabel)}",
                            selected = true,
                            modifier = Modifier.focusRequester(firstFocusRequester),
                            onClick = onPlayFirst
                        )
                    } else if (detailLoading) {
                        TvFocusButton(
                            label = "Đang tải tập...",
                            onClick = {}
                        )
                    }
                    TvFocusButton(
                        label = if (isFavorite) "♥ Đã yêu thích" else "♡ Yêu thích",
                        selected = isFavorite,
                        onClick = onToggleFavorite
                    )
                    TvFocusButton(
                        label = "Tải lại",
                        onClick = onReloadDetail
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun TvVodDetailPreviewSection(
    itemTitle: String,
    preview: VodVideoPreviewResult?,
    loading: Boolean,
    accent: Color,
    onPlayFirst: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    val context = LocalContext.current
    val frames = preview?.frames.orEmpty()
    val storyboardUrl = preview?.storyboardImageUrl.orEmpty()

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (frames.isNotEmpty()) "Xem trước khung hình (2×3)" else "Xem trước khung hình",
                color = colors.textPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.ExtraBold
            )
            if (loading) {
                CircularProgressIndicator(color = accent, modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                Text("Đang tạo xem trước...", color = colors.textSecondary, fontSize = 11.5.sp)
            }
        }
        when {
            frames.isNotEmpty() -> {
                val rows = frames.take(6).chunked(3)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    rows.forEach { rowFrames ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowFrames.forEach { frame ->
                                val req = remember(frame.filePath, context) {
                                    ImageRequest.Builder(context)
                                        .data(java.io.File(frame.filePath))
                                        .crossfade(true)
                                        .build()
                                }
                                TvSurface(
                                    onClick = onPlayFirst,
                                    shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(10.dp)),
                                    colors = ClickableSurfaceDefaults.colors(
                                        containerColor = colors.surface900,
                                        focusedContainerColor = colors.surface800
                                    ),
                                    border = ClickableSurfaceDefaults.border(
                                        border = Border(BorderStroke(1.dp, colors.borderSubtle), shape = RoundedCornerShape(10.dp)),
                                        focusedBorder = Border(BorderStroke(2.dp, accent), shape = RoundedCornerShape(10.dp))
                                    ),
                                    modifier = Modifier.weight(1f).aspectRatio(16f / 9f)
                                ) {
                                    Box(modifier = Modifier.fillMaxSize()) {
                                        AsyncImage(
                                            model = req,
                                            contentDescription = formatVodPreviewTimestamp(frame.timestampMs),
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                        M3Surface(
                                            color = Color(0xCC020617),
                                            shape = RoundedCornerShape(5.dp),
                                            modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp)
                                        ) {
                                            Text(
                                                text = formatVodPreviewTimestamp(frame.timestampMs),
                                                color = Color.White,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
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
            }
            storyboardUrl.isNotBlank() -> {
                val req = remember(storyboardUrl, preview?.storyboardReferer, context) {
                    ImageRequest.Builder(context)
                        .data(storyboardUrl)
                        .apply {
                            val ref = preview?.storyboardReferer.orEmpty()
                            if (ref.isNotBlank()) addHeader("Referer", ref)
                        }
                        .crossfade(true)
                        .build()
                }
                TvSurface(
                    onClick = onPlayFirst,
                    shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(12.dp)),
                    colors = ClickableSurfaceDefaults.colors(
                        containerColor = Color.Black,
                        focusedContainerColor = Color(0xFF0B1120)
                    ),
                    border = ClickableSurfaceDefaults.border(
                        border = Border(BorderStroke(1.dp, colors.borderSubtle), shape = RoundedCornerShape(12.dp)),
                        focusedBorder = Border(BorderStroke(2.dp, accent), shape = RoundedCornerShape(12.dp))
                    ),
                    modifier = Modifier.fillMaxWidth().height(200.dp)
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        AsyncImage(
                            model = req,
                            contentDescription = "Xem trước $itemTitle",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                        M3Surface(
                            color = Color(0xCC020617),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp)
                        ) {
                            Text(
                                text = preview?.sourceLabel?.ifBlank { "Xem trước" } ?: "Xem trước",
                                color = Color.White,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TvVodRelatedRail(
    items: List<VodItem>,
    accent: Color,
    onSelectRelated: (VodItem) -> Unit
) {
    val colors = LocalQuanglnColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "Phim đề xuất liên quan",
            color = colors.textPrimary,
            fontSize = 15.sp,
            fontWeight = FontWeight.ExtraBold
        )
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(end = 12.dp)
        ) {
            items(items, key = { "tv_rel_${it.id}" }) { rel ->
                TvVodRelatedCard(
                    item = rel,
                    accent = accent,
                    onClick = { onSelectRelated(rel) }
                )
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun TvVodRelatedCard(
    item: VodItem,
    accent: Color,
    onClick: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    val context = LocalContext.current
    TvSurface(
        onClick = onClick,
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.05f),
        glow = rememberBrandFocusGlow(accent),
        border = ClickableSurfaceDefaults.border(
            border = Border(BorderStroke(1.dp, colors.borderSubtle), shape = RoundedCornerShape(12.dp)),
            focusedBorder = Border(BorderStroke(3.dp, accent), shape = RoundedCornerShape(12.dp))
        ),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = colors.surface900,
            focusedContainerColor = colors.surface800
        ),
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(12.dp)),
        modifier = Modifier.width(126.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.72f)
                    .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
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
                        Icon(Icons.Rounded.Movie, contentDescription = null, tint = accent, modifier = Modifier.size(28.dp))
                    }
                }
                val badge = item.year.ifBlank { item.remarks }
                if (badge.isNotBlank()) {
                    M3Surface(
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
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            Text(
                text = item.title,
                color = colors.textPrimary,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 14.sp,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
fun TvVodQuickEpisodeOverlay(
    session: TvVodPlaybackSession,
    accent: Color,
    onSelectEpisodeIndex: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    val initialFocus = remember { FocusRequester() }
    val cleanLabels = remember(session.episodes) {
        session.episodes.map { ep ->
            val raw = ep.label.trim().substringAfter("] ").trim()
            raw.replace(Regex("\\s*\\((Web|HLS|MP4|Play)\\)\\s*$", RegexOption.IGNORE_CASE), "").trim().ifBlank { ep.label }
        }
    }

    LaunchedEffect(session.item.id, session.currentIndex) {
        delay(60)
        runCatching { initialFocus.requestFocus() }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f))
            .onPreviewKeyEvent { ev ->
                if (ev.type == KeyEventType.KeyDown && (ev.key == Key.Back || ev.key == Key.Escape)) {
                    onDismiss()
                    true
                } else {
                    false
                }
            },
        contentAlignment = Alignment.Center
    ) {
        M3Surface(
            color = colors.surface900.copy(alpha = 0.96f),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(2.dp, accent),
            modifier = Modifier.widthIn(min = 560.dp, max = 780.dp)
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Chọn tập — ${session.item.title}",
                            color = colors.textPrimary,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${session.serverName} • Tập ${session.currentIndex + 1} / ${session.episodes.size}",
                            color = accent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    TvFocusButton(
                        label = "Đóng (BACK)",
                        onClick = onDismiss
                    )
                }

                val rows = cleanLabels.chunked(6)
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 280.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(rows, key = { rIdx, _ -> "qep_row_$rIdx" }) { rIdx, rowLabels ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowLabels.forEachIndexed { cIdx, lbl ->
                                val epIdx = rIdx * 6 + cIdx
                                val isCur = epIdx == session.currentIndex
                                TvFocusButton(
                                    label = lbl,
                                    selected = isCur,
                                    modifier = if (isCur) {
                                        Modifier.weight(1f).focusRequester(initialFocus)
                                    } else {
                                        Modifier.weight(1f)
                                    },
                                    onClick = { onSelectEpisodeIndex(epIdx) }
                                )
                            }
                            repeat(6 - rowLabels.size) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TvVodQualityOverlay(
    realQualityBadge: String,
    availableVideoHeights: List<Int>,
    upscaleBadge: String,
    selectedQualityCap: VideoQualityCap,
    selectedUpscaleMode: UpscaleMode,
    accent: Color,
    onSelectQualityCap: (VideoQualityCap) -> Unit,
    onSelectUpscaleMode: (UpscaleMode) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    val initialFocus = remember { FocusRequester() }
    val trackSummary = remember(availableVideoHeights) {
        when {
            availableVideoHeights.size > 1 ->
                "Luồng hỗ trợ: ${availableVideoHeights.joinToString(" / ") { "${it}p" }}"
            availableVideoHeights.size == 1 ->
                "Nguồn đơn ${availableVideoHeights.first()}p • Bật Tăng nét GPU bên dưới để ảnh sắc nét hơn"
            else ->
                "Đang nhận diện luồng video từ máy chủ..."
        }
    }

    LaunchedEffect(Unit) {
        delay(60)
        runCatching { initialFocus.requestFocus() }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f))
            .onPreviewKeyEvent { ev ->
                if (ev.type == KeyEventType.KeyDown && (ev.key == Key.Back || ev.key == Key.Escape)) {
                    onDismiss()
                    true
                } else {
                    false
                }
            },
        contentAlignment = Alignment.Center
    ) {
        M3Surface(
            color = colors.surface900.copy(alpha = 0.96f),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(2.dp, accent),
            modifier = Modifier.widthIn(min = 580.dp, max = 820.dp)
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = "Chất lượng & Tăng nét hình ảnh",
                            color = colors.textPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = if (upscaleBadge.isNotBlank()) {
                                "Đang phát: $realQualityBadge • $upscaleBadge"
                            } else {
                                "Đang phát: $realQualityBadge"
                            },
                            color = accent,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    TvFocusButton(
                        label = "Đóng (BACK)",
                        onClick = onDismiss
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "1. Độ phân giải luồng (Mặc định Cao nhất trên Wi-Fi/LAN)",
                        color = colors.textPrimary,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = trackSummary,
                        color = colors.textSecondary,
                        fontSize = 12.sp
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        VideoQualityCap.entries.forEach { cap ->
                            val selected = selectedQualityCap == cap
                            TvFocusButton(
                                label = cap.label,
                                selected = selected,
                                modifier = if (selected) {
                                    Modifier.weight(1f).focusRequester(initialFocus)
                                } else {
                                    Modifier.weight(1f)
                                },
                                onClick = { onSelectQualityCap(cap) }
                            )
                        }
                    }
                }

                HorizontalDivider(color = colors.borderSubtle)

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "2. Tăng nét GPU (Upscaler GLES)",
                        color = colors.textPrimary,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        UpscaleMode.entries.forEach { mode ->
                            val selected = selectedUpscaleMode == mode
                            TvFocusButton(
                                label = mode.label,
                                selected = selected,
                                modifier = Modifier.weight(1f),
                                onClick = { onSelectUpscaleMode(mode) }
                            )
                        }
                    }
                    Text(
                        text = selectedUpscaleMode.description,
                        color = colors.textSecondary,
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun TvVodFieldTrigger(
    label: String,
    value: String,
    placeholder: String,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    TvSurface(
        onClick = onClick,
        modifier = modifier,
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.02f),
        glow = rememberBrandFocusGlow(accent),
        border = ClickableSurfaceDefaults.border(
            border = Border(BorderStroke(1.dp, colors.borderSubtle), shape = RoundedCornerShape(10.dp)),
            focusedBorder = Border(BorderStroke(3.dp, accent), shape = RoundedCornerShape(10.dp))
        ),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = colors.background950,
            focusedContainerColor = colors.surface800
        ),
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(10.dp))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                color = accent,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value.ifBlank { placeholder },
                color = if (value.isBlank()) colors.textSecondary else colors.textPrimary,
                fontSize = 13.sp,
                fontWeight = if (value.isBlank()) FontWeight.Normal else FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TvVodSeasonPickerRow(
    seasons: List<Int>,
    selectedSeason: Int,
    onSelectSeason: (Int) -> Unit
) {
    val colors = LocalQuanglnColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "Chọn mùa:",
            color = colors.textSecondary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(seasons, key = { "tv_season_$it" }) { s ->
                TvFocusButton(
                    label = if (s > 0) "Mùa $s" else "Đặc biệt",
                    selected = s == selectedSeason,
                    onClick = { onSelectSeason(s) }
                )
            }
        }
    }
}

@Composable
private fun TvVodStremioStreamBar(
    resolvingVideoId: String?,
    resolvingLabel: String,
    resolvedStreams: List<VodEpisode>,
    resolvedError: String?,
    activeStreamUrl: String?,
    failedStreamUrls: Set<String> = emptySet(),
    configureUrl: String? = null,
    onOpenConfigure: ((String) -> Unit)? = null,
    accent: Color,
    onSelectStream: (VodEpisode) -> Unit
) {
    val colors = LocalQuanglnColors.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (resolvingVideoId != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(vertical = 4.dp)
            ) {
                CircularProgressIndicator(color = accent, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                Text(
                    text = "Đang tìm nguồn phát cho ${resolvingLabel.ifBlank { "tập này" }} từ các Stremio Addon...",
                    color = accent,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
        if (resolvedError != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = resolvedError,
                    color = colors.warning,
                    fontSize = 12.5.sp,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (!configureUrl.isNullOrBlank() && onOpenConfigure != null) {
                    TvFocusButton(
                        label = "Cấu hình Addon",
                        selected = true,
                        onClick = { onOpenConfigure(configureUrl) }
                    )
                }
            }
        }
        if (resolvedStreams.size > 1) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Luồng phát (${resolvedStreams.size}) • ⚡ Tự đổi khi lỗi:",
                    color = colors.textSecondary,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(resolvedStreams, key = { idx, ep -> "tv_st_${idx}_${ep.url}" }) { idx, ep ->
                        val isFailed = ep.url in failedStreamUrls
                        val cleanLabel = TV_VOD_SERVER_PREFIX_REGEX.matchEntire(ep.label.trim())
                            ?.groupValues?.getOrNull(2)?.trim()?.ifBlank { ep.label } ?: ep.label
                        val prefix = if (isFailed) "✕ Lỗi • " else ""
                        TvFocusButton(
                            label = "$prefix#${idx + 1} ${cleanLabel.take(22)}",
                            selected = activeStreamUrl != null && activeStreamUrl == ep.url,
                            onClick = { onSelectStream(ep) }
                        )
                    }
                }
            }
        }
    }
}
