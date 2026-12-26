package com.quangln.tv.ui.mobile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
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
internal fun MobileVodVideoLibraryQuickBar(
    filterState: VideoLibraryFilterState,
    accent: Color,
    onToggle4k: () -> Unit,
    onSelectSort: (VodVideoLibrarySort) -> Unit,
    onClearActor: () -> Unit,
    onClearChannel: () -> Unit,
    onClearNetwork: () -> Unit,
    onOpenFilterModal: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 2.dp, bottom = 6.dp),
        contentPadding = PaddingValues(horizontal = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        item(key = "vl_4k") {
            MobileVlChip(
                label = "4K",
                selected = filterState.only4k,
                accent = accent,
                onClick = onToggle4k
            )
        }
        items(VodVideoLibrarySort.entries, key = { "vl_sort_${it.id}" }) { sort ->
            MobileVlChip(
                label = sort.label,
                selected = filterState.sort == sort,
                accent = accent,
                onClick = { onSelectSort(sort) }
            )
        }
        item(key = "vl_facet_btn") {
            val activeCount = listOf(
                filterState.selectedActorSlug,
                filterState.selectedChannelSlug,
                filterState.selectedNetworkSlug
            ).count { it.isNotBlank() }
            Surface(
                onClick = onOpenFilterModal,
                color = if (activeCount > 0) accent.copy(alpha = 0.2f) else colors.surface800,
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, if (activeCount > 0) accent else colors.borderSubtle)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Person,
                        contentDescription = null,
                        tint = if (activeCount > 0) accent else colors.textSecondary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = if (activeCount > 0) "Model / Kênh ($activeCount)" else "Model / Kênh",
                        color = if (activeCount > 0) accent else colors.textPrimary,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
        if (filterState.selectedActorSlug.isNotBlank()) {
            item(key = "vl_active_actor") {
                MobileActiveFacetPill(
                    text = "★ ${filterState.selectedActorName.ifBlank { filterState.selectedActorSlug }}",
                    accent = accent,
                    onClear = onClearActor
                )
            }
        }
        if (filterState.selectedChannelSlug.isNotBlank()) {
            item(key = "vl_active_channel") {
                MobileActiveFacetPill(
                    text = "▶ ${filterState.selectedChannelName.ifBlank { filterState.selectedChannelSlug }}",
                    accent = accent,
                    onClear = onClearChannel
                )
            }
        }
        if (filterState.selectedNetworkSlug.isNotBlank()) {
            item(key = "vl_active_network") {
                MobileActiveFacetPill(
                    text = "◈ ${filterState.selectedNetworkName.ifBlank { filterState.selectedNetworkSlug }}",
                    accent = accent,
                    onClear = onClearNetwork
                )
            }
        }
    }
}

@Composable
private fun MobileVlChip(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    Surface(
        onClick = onClick,
        color = if (selected) accent else colors.surface800,
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(1.dp, if (selected) accent else colors.borderSubtle)
    ) {
        Text(
            text = label,
            color = if (selected) colors.onAccent else colors.textSecondary,
            fontSize = 11.5.sp,
            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun MobileActiveFacetPill(
    text: String,
    accent: Color,
    onClear: () -> Unit
) {
    Surface(
        onClick = onClear,
        color = accent.copy(alpha = 0.22f),
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(1.dp, accent)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = text,
                color = Color.White,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Bỏ lọc",
                tint = Color.White,
                modifier = Modifier.size(13.dp)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MobileVodVideoLibraryFilterSections(
    filterState: VideoLibraryFilterState,
    tempOnly4k: Boolean,
    tempSort: VodVideoLibrarySort,
    tempActorSlug: String,
    tempActorName: String,
    tempChannelSlug: String,
    tempChannelName: String,
    tempNetworkSlug: String,
    tempNetworkName: String,
    accent: Color,
    onToggle4k: () -> Unit,
    onSelectSort: (VodVideoLibrarySort) -> Unit,
    onSearchActorQueryChange: (String) -> Unit,
    onPickActor: (slug: String, name: String) -> Unit,
    onPickChannel: (slug: String, name: String) -> Unit,
    onPickNetwork: (slug: String, name: String) -> Unit
) {
    val colors = LocalQuanglnColors.current
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = "Sắp xếp & Chất lượng 4K",
            color = colors.textPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Surface(
                onClick = onToggle4k,
                color = if (tempOnly4k) accent else colors.surface800,
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, if (tempOnly4k) accent else colors.borderSubtle)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.HighQuality,
                        contentDescription = null,
                        tint = if (tempOnly4k) colors.onAccent else accent,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Chỉ 4K",
                        color = if (tempOnly4k) colors.onAccent else colors.textPrimary,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            VodVideoLibrarySort.entries.forEach { sort ->
                MobileVlChip(
                    label = sort.label,
                    selected = tempSort == sort,
                    accent = accent,
                    onClick = { onSelectSort(sort) }
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (tempActorSlug.isNotBlank()) "Model / Diễn viên: ${tempActorName.ifBlank { tempActorSlug }}" else "Model / Diễn viên",
                color = colors.textPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (filterState.facetLoading || filterState.actorSearching) {
                CircularProgressIndicator(
                    color = accent,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        OutlinedTextField(
            value = filterState.actorSearchQuery,
            onValueChange = onSearchActorQueryChange,
            singleLine = true,
            placeholder = { Text("Tìm tên model / diễn viên...", fontSize = 12.sp, color = colors.textSecondary) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp)) },
            trailingIcon = {
                if (filterState.actorSearchQuery.isNotEmpty()) {
                    Surface(onClick = { onSearchActorQueryChange("") }, color = Color.Transparent) {
                        Icon(Icons.Rounded.Close, contentDescription = "Xóa", tint = colors.textSecondary, modifier = Modifier.size(16.dp))
                    }
                }
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = accent,
                unfocusedBorderColor = colors.borderSubtle,
                focusedTextColor = colors.textPrimary,
                unfocusedTextColor = colors.textPrimary,
                cursorColor = accent
            ),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
        )
        val displayActors = if (filterState.actorSearchQuery.trim().isNotEmpty()) {
            filterState.actorSearchResults
        } else {
            filterState.actors
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            item(key = "vl_actor_all") {
                MobileVlChip(
                    label = "Tất cả",
                    selected = tempActorSlug.isBlank(),
                    accent = accent,
                    onClick = { onPickActor("", "") }
                )
            }
            items(displayActors.take(40), key = { "vl_actor_${it.slug}" }) { opt ->
                val lbl = if (opt.count > 0) "${opt.name} (${opt.count})" else opt.name
                MobileVlChip(
                    label = lbl,
                    selected = tempActorSlug == opt.slug,
                    accent = accent,
                    onClick = { onPickActor(opt.slug, opt.name) }
                )
            }
        }

        if (filterState.channels.isNotEmpty()) {
            Text(
                text = if (tempChannelSlug.isNotBlank()) "Kênh / Studio: ${tempChannelName.ifBlank { tempChannelSlug }}" else "Kênh / Studio",
                color = colors.textPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                item(key = "vl_chan_all") {
                    MobileVlChip(
                        label = "Tất cả",
                        selected = tempChannelSlug.isBlank(),
                        accent = accent,
                        onClick = { onPickChannel("", "") }
                    )
                }
                items(filterState.channels.take(40), key = { "vl_chan_${it.slug}" }) { opt ->
                    val lbl = if (opt.count > 0) "${opt.name} (${opt.count})" else opt.name
                    MobileVlChip(
                        label = lbl,
                        selected = tempChannelSlug == opt.slug,
                        accent = accent,
                        onClick = { onPickChannel(opt.slug, opt.name) }
                    )
                }
            }
        }

        if (filterState.networks.isNotEmpty()) {
            Text(
                text = if (tempNetworkSlug.isNotBlank()) "Network: ${tempNetworkName.ifBlank { tempNetworkSlug }}" else "Hệ thống (Networks)",
                color = colors.textPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                item(key = "vl_net_all") {
                    MobileVlChip(
                        label = "Tất cả",
                        selected = tempNetworkSlug.isBlank(),
                        accent = accent,
                        onClick = { onPickNetwork("", "") }
                    )
                }
                items(filterState.networks.take(30), key = { "vl_net_${it.slug}" }) { opt ->
                    val lbl = if (opt.count > 0) "${opt.name} (${opt.count})" else opt.name
                    MobileVlChip(
                        label = lbl,
                        selected = tempNetworkSlug == opt.slug,
                        accent = accent,
                        onClick = { onPickNetwork(opt.slug, opt.name) }
                    )
                }
            }
        }
    }
}

@Composable
internal fun MobileVodDetailActorsAndChannelsBar(
    item: VodItem,
    accent: Color,
    onSelectActor: (String) -> Unit,
    onSelectChannel: (String) -> Unit,
    onSelectTag: (String) -> Unit
) {
    val colors = LocalQuanglnColors.current
    if (item.actors.isEmpty() && item.channelName.isBlank() && item.tags.isEmpty()) return
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (item.channelName.isNotBlank()) {
            Surface(
                onClick = { onSelectChannel(item.channelName) },
                color = accent.copy(alpha = 0.16f),
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.7f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Rounded.Tv, contentDescription = null, tint = accent, modifier = Modifier.size(13.dp))
                    Text(
                        text = item.channelName,
                        color = Color.White,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
        item.actors.take(10).forEach { actor ->
            Surface(
                onClick = { onSelectActor(actor) },
                color = colors.surface800,
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Rounded.Person, contentDescription = null, tint = accent, modifier = Modifier.size(13.dp))
                    Text(
                        text = actor,
                        color = colors.textPrimary,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
        item.tags.take(12).forEach { tag ->
            Surface(
                onClick = { onSelectTag(tag) },
                color = colors.surface800,
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, colors.borderSubtle)
            ) {
                Text(
                    text = "#$tag",
                    color = colors.textSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                )
            }
        }
    }
}
