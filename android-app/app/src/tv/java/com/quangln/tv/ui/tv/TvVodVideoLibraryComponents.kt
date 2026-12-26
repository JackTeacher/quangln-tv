package com.quangln.tv.ui.tv

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface as M3Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quangln.tv.core.vod.VideoLibraryFilterState
import com.quangln.tv.core.vod.VodItem
import com.quangln.tv.core.vod.VodVideoLibrarySort
import com.quangln.tv.ui.theme.LocalQuanglnColors

@Composable
internal fun TvVodVideoLibraryFilterRibbon(
    filterState: VideoLibraryFilterState,
    accent: Color,
    onToggle4k: () -> Unit,
    onSelectSort: (VodVideoLibrarySort) -> Unit,
    onOpenFacetPicker: (String) -> Unit,
    onClearFacet: (String) -> Unit
) {
    val colors = LocalQuanglnColors.current
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        item(key = "tv_vl_4k") {
            TvFocusButton(
                label = if (filterState.only4k) "✓ Chỉ 4K" else "4K",
                selected = filterState.only4k,
                onClick = onToggle4k
            )
        }
        items(VodVideoLibrarySort.entries, key = { "tv_vl_sort_${it.id}" }) { sort ->
            TvFocusButton(
                label = sort.label,
                selected = filterState.sort == sort,
                onClick = { onSelectSort(sort) }
            )
        }
        item(key = "tv_vl_actor_btn") {
            val active = filterState.selectedActorSlug.isNotBlank()
            TvFocusButton(
                label = if (active) "★ ${filterState.selectedActorName.ifBlank { filterState.selectedActorSlug }} ×" else "Model / Diễn viên",
                selected = active,
                onClick = {
                    if (active) onClearFacet("actor") else onOpenFacetPicker("actor")
                }
            )
        }
        item(key = "tv_vl_chan_btn") {
            val active = filterState.selectedChannelSlug.isNotBlank()
            TvFocusButton(
                label = if (active) "▶ ${filterState.selectedChannelName.ifBlank { filterState.selectedChannelSlug }} ×" else "Kênh / Studio",
                selected = active,
                onClick = {
                    if (active) onClearFacet("channel") else onOpenFacetPicker("channel")
                }
            )
        }
        item(key = "tv_vl_net_btn") {
            val active = filterState.selectedNetworkSlug.isNotBlank()
            TvFocusButton(
                label = if (active) "◈ ${filterState.selectedNetworkName.ifBlank { filterState.selectedNetworkSlug }} ×" else "Network",
                selected = active,
                onClick = {
                    if (active) onClearFacet("network") else onOpenFacetPicker("network")
                }
            )
        }
        if (filterState.facetLoading) {
            item(key = "tv_vl_loading") {
                Text(
                    text = "Đang tải danh sách...",
                    color = accent,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
        }
        if (filterState.selectedActorSlug.isBlank() && filterState.selectedChannelSlug.isBlank() && colors.textSecondary != Color.Transparent) {
            // Keep focus row clean
        }
    }
}

@Composable
internal fun TvVodVideoLibraryFacetDialog(
    mode: String,
    filterState: VideoLibraryFilterState,
    accent: Color,
    onSelectActor: (slug: String, name: String) -> Unit,
    onSelectChannel: (slug: String, name: String) -> Unit,
    onSelectNetwork: (slug: String, name: String) -> Unit,
    onOpenActorKeyboard: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    BackHandler { onDismiss() }

    val (title, options, selectedSlug) = when (mode) {
        "channel" -> Triple("Chọn Kênh / Studio", filterState.channels, filterState.selectedChannelSlug)
        "network" -> Triple("Chọn Hệ thống (Network)", filterState.networks, filterState.selectedNetworkSlug)
        else -> {
            val list = if (filterState.actorSearchQuery.trim().isNotEmpty()) {
                filterState.actorSearchResults
            } else {
                filterState.actors
            }
            Triple("Chọn Model / Diễn viên", list, filterState.selectedActorSlug)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xB8020617)),
        contentAlignment = Alignment.Center
    ) {
        M3Surface(
            color = colors.surface900,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
            modifier = Modifier
                .widthIn(min = 520.dp, max = 820.dp)
                .heightIn(max = 520.dp)
                .padding(horizontal = 24.dp)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        color = colors.textPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (mode == "actor") {
                            TvFocusButton(
                                label = "🔎 Tìm tên",
                                onClick = onOpenActorKeyboard
                            )
                        }
                        TvFocusButton(label = "Đóng", onClick = onDismiss)
                    }
                }
                if (options.isEmpty()) {
                    Text(
                        text = if (filterState.facetLoading || filterState.actorSearching) {
                            "Đang tải danh sách..."
                        } else {
                            "Chưa có dữ liệu mục này"
                        },
                        color = colors.textSecondary,
                        fontSize = 13.sp
                    )
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        contentPadding = PaddingValues(vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f, fill = false)
                    ) {
                        item(key = "tv_facet_clear") {
                            TvFocusButton(
                                label = "Tất cả",
                                selected = selectedSlug.isBlank(),
                                onClick = {
                                    when (mode) {
                                        "channel" -> onSelectChannel("", "")
                                        "network" -> onSelectNetwork("", "")
                                        else -> onSelectActor("", "")
                                    }
                                    onDismiss()
                                }
                            )
                        }
                        items(options.take(60), key = { "tv_facet_${mode}_${it.slug}" }) { opt ->
                            val lbl = if (opt.count > 0) "${opt.name} (${opt.count})" else opt.name
                            TvFocusButton(
                                label = lbl,
                                selected = selectedSlug == opt.slug,
                                onClick = {
                                    when (mode) {
                                        "channel" -> onSelectChannel(opt.slug, opt.name)
                                        "network" -> onSelectNetwork(opt.slug, opt.name)
                                        else -> onSelectActor(opt.slug, opt.name)
                                    }
                                    onDismiss()
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun TvVodDetailActorsAndChannelsRow(
    item: VodItem,
    accent: Color,
    onSelectActor: (String) -> Unit,
    onSelectChannel: (String) -> Unit,
    onSelectTag: (String) -> Unit
) {
    if (item.actors.isEmpty() && item.channelName.isBlank() && item.tags.isEmpty()) return
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "Model / Kênh:",
            color = accent,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (item.channelName.isNotBlank()) {
                item(key = "tv_vl_det_chan") {
                    TvFocusButton(
                        label = "▶ ${item.channelName}",
                        selected = true,
                        onClick = { onSelectChannel(item.channelName) }
                    )
                }
            }
            items(item.actors.take(10), key = { "tv_vl_det_act_$it" }) { actor ->
                TvFocusButton(
                    label = "★ $actor",
                    onClick = { onSelectActor(actor) }
                )
            }
            items(item.tags.take(10), key = { "tv_vl_det_tag_$it" }) { tag ->
                TvFocusButton(
                    label = "#$tag",
                    onClick = { onSelectTag(tag) }
                )
            }
        }
    }
}
