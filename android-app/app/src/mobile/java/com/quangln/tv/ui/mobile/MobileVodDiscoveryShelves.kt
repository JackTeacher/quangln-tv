package com.quangln.tv.ui.mobile

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.quangln.tv.core.vod.VodBentoTile
import com.quangln.tv.core.vod.VodCategory
import com.quangln.tv.core.vod.VodDecisionPace
import com.quangln.tv.core.vod.VodDecisionPref
import com.quangln.tv.core.vod.VodDecisionTimeBucket
import com.quangln.tv.core.vod.VodFavorite
import com.quangln.tv.core.vod.VodFollowedModel
import com.quangln.tv.core.vod.VodItem
import com.quangln.tv.core.vod.VodPinnedFilterShelf
import com.quangln.tv.core.vod.VodPortraitEntity
import com.quangln.tv.core.vod.VodTasteEngine
import com.quangln.tv.core.vod.VodTasteMatch
import com.quangln.tv.core.vod.VodWatchProgress
import com.quangln.tv.ui.theme.LocalQuanglnColors

internal fun LazyListScope.mobileVodDiscoveryItems(
    showFullDiscovery: Boolean,
    pinnedShelves: List<VodPinnedFilterShelf>,
    catalog: List<VodItem>,
    categories: List<VodCategory>,
    favorites: List<VodFavorite>,
    watchHistory: List<VodWatchProgress>,
    followedModels: List<VodFollowedModel>,
    accent: Color,
    isFavorite: (VodItem) -> Boolean,
    onToggleFavorite: (VodItem) -> Unit,
    onSelectItem: (VodItem) -> Unit,
    onSelectCategory: (String) -> Unit,
    onApplyPinnedShelf: (VodPinnedFilterShelf) -> Unit,
    onRemovePinnedShelf: (String) -> Unit,
    onSelectPortraitEntity: (VodPortraitEntity) -> Unit
) {
    if (pinnedShelves.isNotEmpty()) {
        item(key = "disc_pinned_shelves") {
            MobileVodPinnedShelvesSection(
                shelves = pinnedShelves,
                accent = accent,
                onApply = onApplyPinnedShelf,
                onRemove = onRemovePinnedShelf
            )
        }
    }
    if (!showFullDiscovery || catalog.size < 4) return

    item(key = "disc_taste_match") {
        val matches = remember(catalog, favorites, watchHistory, followedModels) {
            VodTasteEngine.recommendForProfile(
                catalog = catalog,
                favorites = favorites,
                watchHistory = watchHistory,
                followedModels = followedModels,
                limit = 10
            )
        }
        if (matches.isNotEmpty()) {
            MobileVodTasteMatchRail(
                matches = matches,
                accent = accent,
                onSelectItem = onSelectItem
            )
        }
    }

    item(key = "disc_decision_matrix") {
        MobileVodDecisionMatrixCard(
            catalog = catalog,
            watchHistory = watchHistory,
            accent = accent,
            onSelectItem = onSelectItem
        )
    }

    item(key = "disc_top10") {
        val top10 = remember(catalog) { catalog.take(10) }
        MobileVodTop10Rail(
            items = top10,
            accent = accent,
            onSelectItem = onSelectItem
        )
    }

    item(key = "disc_bento") {
        val tiles = remember(categories, catalog) {
            VodTasteEngine.buildBentoCollections(categories, catalog, limit = 5)
        }
        if (tiles.size >= 3) {
            MobileVodBentoCollections(
                tiles = tiles,
                accent = accent,
                onSelectCategory = onSelectCategory
            )
        }
    }

    item(key = "disc_spotlight") {
        val spotlight = remember(catalog) {
            catalog.firstOrNull { it.description.length > 24 && it.posterUrl.isNotBlank() }
                ?: catalog.getOrNull(1)
                ?: catalog.first()
        }
        MobileVodEditorialSpotlightCard(
            item = spotlight,
            isFav = isFavorite(spotlight),
            accent = accent,
            onToggleFavorite = { onToggleFavorite(spotlight) },
            onSelectItem = { onSelectItem(spotlight) }
        )
    }

    item(key = "disc_portraits") {
        val entities = remember(catalog, followedModels) {
            VodTasteEngine.extractPortraitEntities(catalog, followedModels, limit = 12)
        }
        if (entities.isNotEmpty()) {
            MobileVodPortraitRingsRail(
                entities = entities,
                accent = accent,
                onSelectEntity = onSelectPortraitEntity
            )
        }
    }
}

@Composable
private fun DiscoverySectionHeader(
    title: String,
    subtitle: String? = null,
    icon: ImageVector,
    accent: Color,
    trailing: String? = null
) {
    val colors = LocalQuanglnColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(17.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = colors.textPrimary,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = colors.textSecondary,
                    fontSize = 10.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (!trailing.isNullOrBlank()) {
            Text(
                text = trailing,
                color = accent,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun MobileVodPinnedShelvesSection(
    shelves: List<VodPinnedFilterShelf>,
    accent: Color,
    onApply: (VodPinnedFilterShelf) -> Unit,
    onRemove: (String) -> Unit
) {
    val colors = LocalQuanglnColors.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        DiscoverySectionHeader(
            title = "Kệ đã ghim của bạn",
            subtitle = "Chạm để áp dụng ngay bộ lọc đã lưu",
            icon = Icons.Rounded.PushPin,
            accent = accent,
            trailing = "${shelves.size} kệ"
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            items(shelves, key = { "pinned_${it.id}" }) { shelf ->
                Surface(
                    onClick = { onApply(shelf) },
                    color = colors.surface900,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
                    modifier = Modifier.width(214.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(11.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Rounded.PushPin, contentDescription = null, tint = accent, modifier = Modifier.size(14.dp))
                            Text(
                                text = shelf.label,
                                color = colors.textPrimary,
                                fontSize = 12.2.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Surface(
                                onClick = { onRemove(shelf.id) },
                                color = colors.surface800,
                                shape = CircleShape,
                                modifier = Modifier.size(22.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Gỡ kệ", tint = colors.textSecondary, modifier = Modifier.size(12.dp))
                                }
                            }
                        }
                        val tokens = shelf.summaryTokens().ifEmpty { listOf(shelf.sourceName.ifBlank { "Tất cả" }) }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            items(tokens.take(4)) { tok ->
                                Surface(
                                    color = accent.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = tok,
                                        color = accent,
                                        fontSize = 9.8.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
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

@Composable
private fun MobileVodTasteMatchRail(
    matches: List<VodTasteMatch>,
    accent: Color,
    onSelectItem: (VodItem) -> Unit
) {
    val colors = LocalQuanglnColors.current
    val context = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        DiscoverySectionHeader(
            title = "Gợi ý hợp gu trên máy",
            subtitle = "Phân tích 100% cục bộ từ Yêu thích & Lịch sử xem",
            icon = Icons.Rounded.AutoAwesome,
            accent = accent
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(matches, key = { "taste_${it.item.id}" }) { match ->
                val item = match.item
                Column(modifier = Modifier.width(122.dp)) {
                    Surface(
                        onClick = { onSelectItem(item) },
                        color = colors.surface800,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(0.68f)
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            PosterImage(item.posterUrl, item.referer, item.title, context, accent)
                            Surface(
                                color = accent,
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(6.dp)
                            ) {
                                Text(
                                    text = "${match.scorePercent}%",
                                    color = colors.onAccent,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(5.dp))
                    Text(
                        text = item.title,
                        color = colors.textPrimary,
                        fontSize = 11.4.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = match.reason,
                        color = accent,
                        fontSize = 9.8.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun MobileVodDecisionMatrixCard(
    catalog: List<VodItem>,
    watchHistory: List<VodWatchProgress>,
    accent: Color,
    onSelectItem: (VodItem) -> Unit
) {
    val colors = LocalQuanglnColors.current
    val context = LocalContext.current
    var expanded by remember { mutableStateOf(false) }
    var timeBucket by remember { mutableStateOf(VodDecisionTimeBucket.MOVIE) }
    var pace by remember { mutableStateOf(VodDecisionPace.BALANCED) }
    var pref by remember { mutableStateOf(VodDecisionPref.ANY) }

    val picks = remember(catalog, watchHistory, timeBucket, pace, pref) {
        VodTasteEngine.rankDecisionMatrix(catalog, watchHistory, timeBucket, pace, pref, limit = 3)
    }

    Surface(
        color = colors.surface900,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.28f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Surface(onClick = { expanded = !expanded }, color = Color.Transparent, modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        color = accent.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.size(34.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Tune, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Trợ lý chọn phim",
                            color = colors.textPrimary,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "${timeBucket.label} • ${pace.label} • ${pref.label}",
                            color = colors.textSecondary,
                            fontSize = 10.6.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                        contentDescription = null,
                        tint = accent
                    )
                }
            }

            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    MatrixAxisRow("Thời gian") {
                        VodDecisionTimeBucket.entries.forEach { opt ->
                            MatrixChip(opt.label, timeBucket == opt, accent) { timeBucket = opt }
                        }
                    }
                    MatrixAxisRow("Nhịp độ") {
                        VodDecisionPace.entries.forEach { opt ->
                            MatrixChip(opt.label, pace == opt, accent) { pace = opt }
                        }
                    }
                    MatrixAxisRow("Ưu tiên") {
                        VodDecisionPref.entries.forEach { opt ->
                            MatrixChip(opt.label, pref == opt, accent) { pref = opt }
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                picks.forEachIndexed { idx, match ->
                    Surface(
                        onClick = { onSelectItem(match.item) },
                        color = colors.surface800.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(11.dp),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.06f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(9.dp)
                        ) {
                            Text(
                                text = "${idx + 1}",
                                color = accent,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier.width(16.dp),
                                textAlign = TextAlign.Center
                            )
                            Box(
                                modifier = Modifier
                                    .size(width = 38.dp, height = 52.dp)
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(colors.background950)
                            ) {
                                PosterImage(match.item.posterUrl, match.item.referer, match.item.title, context, accent)
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = match.item.title,
                                    color = colors.textPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = match.reason,
                                    color = colors.textSecondary,
                                    fontSize = 10.2.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Surface(
                                color = accent.copy(alpha = 0.18f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = "${match.scorePercent}%",
                                    color = accent,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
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
private fun MatrixAxisRow(title: String, content: @Composable () -> Unit) {
    val colors = LocalQuanglnColors.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, color = colors.textSecondary, fontSize = 10.4.sp, fontWeight = FontWeight.Bold)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { content() }
            }
        }
    }
}

@Composable
private fun MatrixChip(label: String, selected: Boolean, accent: Color, onClick: () -> Unit) {
    val colors = LocalQuanglnColors.current
    Surface(
        onClick = onClick,
        color = if (selected) accent else colors.background950,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, if (selected) accent else Color.White.copy(alpha = 0.08f))
    ) {
        Text(
            text = label,
            color = if (selected) colors.onAccent else colors.textPrimary,
            fontSize = 10.8.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun MobileVodTop10Rail(
    items: List<VodItem>,
    accent: Color,
    onSelectItem: (VodItem) -> Unit
) {
    val colors = LocalQuanglnColors.current
    val context = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        DiscoverySectionHeader(
            title = "Top 10 thịnh hành",
            subtitle = "Xếp hạng nổi bật từ nguồn đang xem",
            icon = Icons.AutoMirrored.Rounded.TrendingUp,
            accent = accent
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            itemsIndexed(items, key = { idx, it -> "top10_${idx}_${it.id}" }) { idx, item ->
                Box(modifier = Modifier.width(128.dp).height(156.dp)) {
                    Text(
                        text = "${idx + 1}",
                        color = if (idx < 3) accent.copy(alpha = 0.36f) else Color.White.copy(alpha = 0.16f),
                        fontSize = 72.sp,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .offset(x = (-2).dp, y = 8.dp)
                    )
                    Surface(
                        onClick = { onSelectItem(item) },
                        color = colors.surface800,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .width(96.dp)
                            .height(142.dp)
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            PosterImage(item.posterUrl, item.referer, item.title, context, accent)
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .height(44.dp)
                                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.82f))))
                            )
                            Text(
                                text = item.title,
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                lineHeight = 12.sp,
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(6.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MobileVodBentoCollections(
    tiles: List<VodBentoTile>,
    accent: Color,
    onSelectCategory: (String) -> Unit
) {
    val context = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        DiscoverySectionHeader(
            title = "Bộ sưu tập chọn lọc",
            subtitle = "Chạm thẻ để mở ngay nhóm phim tương ứng",
            icon = Icons.Rounded.CollectionsBookmark,
            accent = accent
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(186.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BentoTileCard(
                    tile = tiles[0],
                    accent = accent,
                    context = context,
                    modifier = Modifier
                        .weight(1.15f)
                        .fillMaxSize(),
                    onClick = { onSelectCategory(tiles[0].categoryId) }
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BentoTileCard(
                        tile = tiles[1],
                        accent = accent,
                        context = context,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        onClick = { onSelectCategory(tiles[1].categoryId) }
                    )
                    BentoTileCard(
                        tile = tiles[2],
                        accent = accent,
                        context = context,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        onClick = { onSelectCategory(tiles[2].categoryId) }
                    )
                }
            }
            if (tiles.size >= 5) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(82.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BentoTileCard(
                        tile = tiles[3],
                        accent = accent,
                        context = context,
                        modifier = Modifier.weight(1f).fillMaxSize(),
                        onClick = { onSelectCategory(tiles[3].categoryId) }
                    )
                    BentoTileCard(
                        tile = tiles[4],
                        accent = accent,
                        context = context,
                        modifier = Modifier.weight(1f).fillMaxSize(),
                        onClick = { onSelectCategory(tiles[4].categoryId) }
                    )
                }
            }
        }
    }
}

@Composable
private fun BentoTileCard(
    tile: VodBentoTile,
    accent: Color,
    context: android.content.Context,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    Surface(
        onClick = onClick,
        color = colors.surface900,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.09f)),
        modifier = modifier
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            PosterImage(tile.previewPosterUrl, tile.previewReferer, tile.title, context, accent)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0x55020617), Color(0xBB020617), Color(0xEB020617))
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (tile.badge.isNotBlank()) {
                    Text(
                        text = tile.badge.uppercase(),
                        color = accent,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1
                    )
                }
                Text(
                    text = tile.title,
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = tile.subtitle,
                    color = Color(0xFFCBD5E1),
                    fontSize = 9.8.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun MobileVodEditorialSpotlightCard(
    item: VodItem,
    isFav: Boolean,
    accent: Color,
    onToggleFavorite: () -> Unit,
    onSelectItem: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    val context = LocalContext.current
    Surface(
        color = colors.surface900,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
    ) {
        Box(modifier = Modifier.fillMaxWidth().height(172.dp)) {
            PosterImage(item.posterUrl, item.referer, item.title, context, accent)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            colorStops = arrayOf(
                                0f to Color(0xF0020617),
                                0.58f to Color(0xDC020617),
                                1f to Color(0xA6020617)
                            )
                        )
                    )
            )
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = onSelectItem,
                    color = colors.surface800,
                    shape = RoundedCornerShape(11.dp),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
                    modifier = Modifier.size(width = 96.dp, height = 142.dp)
                ) {
                    PosterImage(item.posterUrl, item.referer, item.title, context, accent)
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "TIÊU ĐIỂM HÔM NAY",
                        color = accent,
                        fontSize = 9.8.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.7.sp
                    )
                    Text(
                        text = item.title,
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        lineHeight = 18.sp
                    )
                    val meta = item.displayMeta.ifBlank { item.description }.ifBlank { "Chạm để xem chi tiết & chọn nguồn phát" }
                    Text(
                        text = meta,
                        color = Color(0xFFCBD5E1),
                        fontSize = 10.8.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(7.dp), modifier = Modifier.padding(top = 2.dp)) {
                        Surface(
                            onClick = onSelectItem,
                            color = accent,
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = colors.onAccent, modifier = Modifier.size(15.dp))
                                Text("Xem", color = colors.onAccent, fontSize = 11.2.sp, fontWeight = FontWeight.ExtraBold)
                            }
                        }
                        Surface(
                            onClick = onToggleFavorite,
                            color = Color.White.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f))
                        ) {
                            Box(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                                Icon(
                                    imageVector = if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                    contentDescription = "Yêu thích",
                                    tint = if (isFav) Color(0xFFFB7185) else Color.White,
                                    modifier = Modifier.size(15.dp)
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
private fun MobileVodPortraitRingsRail(
    entities: List<VodPortraitEntity>,
    accent: Color,
    onSelectEntity: (VodPortraitEntity) -> Unit
) {
    val colors = LocalQuanglnColors.current
    val context = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        DiscoverySectionHeader(
            title = "Gương mặt & Chủ đề nổi bật",
            subtitle = "Chạm vòng tròn để lọc nhanh theo người hoặc chủ đề",
            icon = Icons.Rounded.Verified,
            accent = accent
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(entities, key = { "ring_${it.id}" }) { entity ->
                Surface(
                    onClick = { onSelectEntity(entity) },
                    color = Color.Transparent,
                    modifier = Modifier.width(74.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .background(
                                    Brush.linearGradient(listOf(accent, Color(0xFF38BDF8))),
                                    CircleShape
                                )
                                .padding(2.dp)
                                .clip(CircleShape)
                                .background(colors.surface800)
                        ) {
                            PosterImage(entity.avatarUrl, entity.referer, entity.name, context, accent)
                        }
                        Text(
                            text = entity.name,
                            color = colors.textPrimary,
                            fontSize = 10.6.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = entity.subtitle,
                            color = colors.textSecondary,
                            fontSize = 9.2.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun MobileVodCatalogGridHeader(
    title: String,
    trailing: String,
    showDensityToggle: Boolean,
    useDetailedGrid: Boolean,
    accent: Color,
    onToggleDensity: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(Icons.Rounded.GridView, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = colors.textPrimary,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (trailing.isNotBlank()) {
                Text(
                    text = trailing,
                    color = colors.textSecondary,
                    fontSize = 10.8.sp,
                    maxLines = 1
                )
            }
        }
        if (showDensityToggle) {
            Surface(
                onClick = onToggleDensity,
                color = colors.surface900,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = if (useDetailedGrid) Icons.Rounded.GridView else Icons.Rounded.ViewAgenda,
                        contentDescription = "Đổi bố cục lưới",
                        tint = accent,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = if (useDetailedGrid) "3 cột" else "2 cột",
                        color = colors.textPrimary,
                        fontSize = 10.8.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
internal fun MobileVodDetailedPosterCard(
    item: VodItem,
    accent: Color,
    isFavorite: Boolean,
    modifier: Modifier = Modifier,
    onToggleFavorite: () -> Unit,
    onClick: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    val context = LocalContext.current
    Surface(
        onClick = onClick,
        color = colors.surface900,
        shape = RoundedCornerShape(13.dp),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
        modifier = modifier
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.82f)
                    .background(colors.surface800)
            ) {
                PosterImage(item.posterUrl, item.referer, item.title, context, accent)
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(36.dp)
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))))
                )
                val rem = item.remarks.substringBefore(" • ").trim()
                if (rem.isNotBlank()) {
                    Surface(
                        color = Color(0xCC020617),
                        shape = RoundedCornerShape(5.dp),
                        modifier = Modifier.align(Alignment.TopStart).padding(6.dp)
                    ) {
                        Text(rem.take(14), color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp))
                    }
                }
                Surface(
                    onClick = onToggleFavorite,
                    color = if (isFavorite) Color(0xFFFB7185) else Color(0x99020617),
                    shape = CircleShape,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp).size(26.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = "Yêu thích",
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
            Column(
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = item.title,
                    color = colors.textPrimary,
                    fontSize = 12.2.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 15.sp
                )
                val meta = listOf(item.year, item.area, item.categoryName).filter { it.isNotBlank() }.take(2).joinToString(" • ")
                if (meta.isNotBlank()) {
                    Text(meta, color = accent, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                val desc = item.actors.joinToString(", ").ifBlank { item.description }
                if (desc.isNotBlank()) {
                    Text(desc, color = colors.textSecondary, fontSize = 9.8.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun PosterImage(
    url: String,
    referer: String,
    contentDescription: String,
    context: android.content.Context,
    accent: Color
) {
    if (url.isNotBlank()) {
        val req = remember(url, referer, context) {
            ImageRequest.Builder(context)
                .data(url)
                .apply { if (referer.isNotBlank()) addHeader("Referer", referer) }
                .crossfade(true)
                .build()
        }
        AsyncImage(
            model = req,
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
    } else {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Movie, contentDescription = null, tint = accent.copy(alpha = 0.7f), modifier = Modifier.size(26.dp))
        }
    }
}
