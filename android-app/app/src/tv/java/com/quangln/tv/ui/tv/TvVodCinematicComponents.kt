package com.quangln.tv.ui.tv

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface as M3Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import com.quangln.tv.core.vod.DEFAULT_VOD_YEARS
import com.quangln.tv.core.vod.VodApiSource
import com.quangln.tv.core.vod.VodCategory
import com.quangln.tv.core.vod.VodCountryFilter
import com.quangln.tv.core.vod.VodItem
import com.quangln.tv.ui.theme.LocalQuanglnColors
import kotlinx.coroutines.delay

@Composable
internal fun TvVodCinematicHeaderBar(
    isKids: Boolean,
    activeSourceLabel: String,
    totalItems: Int,
    keyword: String,
    selectedCountryLabel: String,
    selectedYear: String,
    loading: Boolean,
    enabledSources: List<VodApiSource>,
    activeSource: VodApiSource?,
    accent: Color,
    topFocus: FocusRequester,
    onOpenSearch: () -> Unit,
    onClearSearch: () -> Unit,
    onQuickSwitchSource: (String) -> Unit,
    onOpenSourceManager: () -> Unit,
    onOpenSecurity: () -> Unit,
    onRefresh: () -> Unit,
    onClose: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .weight(1f)
                .padding(end = 10.dp)
        ) {
            M3Surface(
                color = accent.copy(alpha = 0.18f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                modifier = Modifier.size(34.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Movie,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
            Column {
                Text(
                    text = if (isKids) "KHO PHIM THIẾU NHI" else "KHO PHIM VOD",
                    color = colors.textPrimary,
                    fontSize = 17.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1
                )
                val metaParts = buildList {
                    add(activeSourceLabel.substringBefore(" (").trim().ifBlank { activeSourceLabel })
                    add("$totalItems phim")
                    if (selectedCountryLabel != "Tất cả") add(selectedCountryLabel)
                    if (selectedYear != "all") add(selectedYear)
                    if (keyword.isNotBlank()) add("Tìm: \"$keyword\"")
                }
                Text(
                    text = metaParts.joinToString(" • "),
                    color = colors.textSecondary,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TvFocusButton(
                label = if (keyword.isBlank()) "Tìm kiếm" else "Tìm: ${keyword.take(8)}",
                modifier = Modifier.focusRequester(topFocus),
                onClick = onOpenSearch
            )
            if (keyword.isNotBlank()) {
                TvFocusButton(label = "Xóa tìm", onClick = onClearSearch)
            }
            if (!isKids && enabledSources.size > 1 && activeSource != null) {
                val curIdx = enabledSources.indexOfFirst { it.id == activeSource.id }.coerceAtLeast(0)
                val nextSrc = enabledSources[(curIdx + 1) % enabledSources.size]
                val nextShort = nextSrc.name.substringBefore(" (").trim().take(10)
                TvFocusButton(
                    label = "⇄ $nextShort",
                    onClick = { onQuickSwitchSource(nextSrc.id) }
                )
            }
            if (!isKids) {
                TvFocusButton(label = "Nguồn API", onClick = onOpenSourceManager)
            }
            TvFocusButton(label = "Khóa", onClick = onOpenSecurity)
            TvFocusButton(label = if (loading) "Đang tải..." else "Làm mới", onClick = onRefresh)
            TvFocusButton(label = "Đóng", onClick = onClose)
        }
    }
}

@Composable
internal fun TvVodCinematicSidebar(
    categories: List<VodCategory>,
    selectedCategoryId: String,
    favoritesCount: Int,
    favoritesOnly: Boolean,
    showFollowingTab: Boolean = false,
    followingCount: Int = 0,
    followingOnly: Boolean = false,
    onSelectFavoritesOnly: (Boolean) -> Unit,
    onSelectFollowingOnly: (Boolean) -> Unit = {},
    onSelectCategory: (String) -> Unit
) {
    val colors = LocalQuanglnColors.current
    val hasExplicitGroups = remember(categories) {
        categories.any { it.id.startsWith("list:") || it.id.startsWith("genre:") }
    }
    val primaryCats = remember(categories, hasExplicitGroups) {
        if (hasExplicitGroups) {
            categories.filter { it.id == "all" || it.id.startsWith("list:") }
        } else {
            categories.take(5)
        }
    }
    val genreCats = remember(categories, primaryCats) {
        val primaryIds = primaryCats.mapTo(HashSet()) { it.id }
        categories.filterNot { it.id in primaryIds }
    }

    M3Surface(
        color = colors.surface900.copy(alpha = 0.80f),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
        modifier = Modifier
            .width(196.dp)
            .fillMaxHeight()
    ) {
        LazyColumn(
            contentPadding = PaddingValues(10.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            item(key = "tv_sec_explore") {
                Text(
                    text = "KHÁM PHÁ",
                    color = colors.textSecondary.copy(alpha = 0.78f),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.8.sp,
                    modifier = Modifier.padding(start = 6.dp, top = 2.dp, bottom = 2.dp)
                )
            }
            item(key = "tv_cat_favorites") {
                TvFocusButton(
                    label = "♥ Yêu thích ($favoritesCount)",
                    selected = favoritesOnly,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { onSelectFavoritesOnly(true) }
                )
            }
            if (showFollowingTab) {
                item(key = "tv_cat_following") {
                    TvFocusButton(
                        label = "★ Đã theo dõi ($followingCount)",
                        selected = followingOnly,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { onSelectFollowingOnly(true) }
                    )
                }
            }
            items(primaryCats, key = { "pri_${it.id}" }) { cat ->
                TvFocusButton(
                    label = cat.name,
                    selected = !favoritesOnly && !followingOnly && cat.id == selectedCategoryId,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { onSelectCategory(cat.id) }
                )
            }
            if (genreCats.isNotEmpty()) {
                item(key = "tv_sec_genres") {
                    Text(
                        text = "THỂ LOẠI",
                        color = colors.textSecondary.copy(alpha = 0.78f),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.8.sp,
                        modifier = Modifier.padding(start = 6.dp, top = 8.dp, bottom = 2.dp)
                    )
                }
                items(genreCats, key = { "gen_${it.id}" }) { cat ->
                    TvFocusButton(
                        label = cat.name,
                        selected = !favoritesOnly && !followingOnly && cat.id == selectedCategoryId,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { onSelectCategory(cat.id) }
                    )
                }
            }
        }
    }
}

@Composable
internal fun TvVodAmbientHero(
    item: VodItem,
    activeSourceLabel: String,
    isFavorite: Boolean,
    accent: Color,
    tasteBadge: String? = null,
    onOpenDetail: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    val context = LocalContext.current
    val req = remember(item.posterUrl, item.referer, context) {
        if (item.posterUrl.isNotBlank()) {
            ImageRequest.Builder(context)
                .data(item.posterUrl)
                .apply { if (item.referer.isNotBlank()) addHeader("Referer", item.referer) }
                .crossfade(true)
                .build()
        } else {
            null
        }
    }

    M3Surface(
        color = colors.surface900,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
        modifier = Modifier
            .fillMaxWidth()
            .height(170.dp)
    ) {
        Box(
            modifier = Modifier.fillMaxSize()
        ) {
        if (req != null) {
            AsyncImage(
                model = req,
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        colorStops = arrayOf(
                            0f to colors.background950.copy(alpha = 0.96f),
                            0.46f to colors.background950.copy(alpha = 0.88f),
                            0.72f to colors.background950.copy(alpha = 0.56f),
                            1f to colors.background950.copy(alpha = 0.25f)
                        )
                    )
                )
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, colors.background950.copy(alpha = 0.62f))
                    )
                )
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Transparent)
        )

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val srcShort = activeSourceLabel.substringBefore(" (").trim().ifBlank { activeSourceLabel }
                    M3Surface(
                        color = Color(0xB30F172A),
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
                    ) {
                        Text(
                            text = srcShort,
                            color = Color(0xFFE2E8F0),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.5.dp)
                        )
                    }
                    val yearArea = listOf(item.year, item.area).filter { it.isNotBlank() }.joinToString(" • ")
                    if (yearArea.isNotBlank()) {
                        M3Surface(
                            color = Color(0xB30F172A),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = yearArea,
                                color = Color(0xFFCBD5E1),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.5.dp)
                            )
                        }
                    }
                    if (!tasteBadge.isNullOrBlank()) {
                        M3Surface(
                            color = accent.copy(alpha = 0.24f),
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.65f))
                        ) {
                            Text(
                                text = tasteBadge.take(28),
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.5.dp)
                            )
                        }
                    }
                    val firstRemark = item.remarks.substringBefore(" • ").trim()
                    if (firstRemark.isNotBlank()) {
                        M3Surface(
                            color = accent.copy(alpha = 0.22f),
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.55f))
                        ) {
                            Text(
                                text = firstRemark.take(18),
                                color = accent,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.5.dp)
                            )
                        }
                    }
                }

                Text(
                    text = item.title,
                    color = Color.White,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = item.description.ifBlank {
                        item.categoryName.ifBlank { "Nhấn OK để xem chi tiết & chọn tập" }
                    },
                    color = Color(0xFFCBD5E1),
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = 2.dp)
                ) {
                    TvFocusButton(
                        label = "Xem ngay",
                        selected = true,
                        onClick = onOpenDetail
                    )
                    TvFocusButton(
                        label = if (isFavorite) "Đã thích" else "Yêu thích",
                        selected = isFavorite,
                        onClick = onToggleFavorite
                    )
                }
            }

            M3Surface(
                color = colors.surface800,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                modifier = Modifier.size(width = 86.dp, height = 124.dp)
            ) {
                if (req != null) {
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
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
internal fun TvVodCountryFilterRibbon(
    countries: List<VodCountryFilter>,
    selectedCountrySlug: String,
    selectedYear: String,
    hasActiveFilters: Boolean,
    accent: Color,
    onSelectCountry: (String) -> Unit,
    onOpenYearCombobox: () -> Unit,
    onResetFilters: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    M3Surface(
        color = colors.surface900.copy(alpha = 0.78f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Quốc gia:",
                color = colors.textSecondary,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            LazyRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(end = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items(countries, key = { "tv_c_${it.slug}" }) { country ->
                    TvVodFilterChip(
                        label = country.shortLabel,
                        selected = country.slug == selectedCountrySlug,
                        accent = accent,
                        onClick = { onSelectCountry(country.slug) }
                    )
                }
            }
            TvVodYearComboboxButton(
                selectedYear = selectedYear,
                accent = accent,
                onClick = onOpenYearCombobox
            )
            if (hasActiveFilters) {
                TvVodFilterChip(
                    label = "Xóa lọc",
                    selected = false,
                    accent = Color(0xFFFB7185),
                    isDanger = true,
                    onClick = onResetFilters
                )
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun TvVodYearComboboxButton(
    selectedYear: String,
    accent: Color,
    onClick: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    val isActive = selectedYear != "all"
    var isFocused by remember { mutableStateOf(false) }

    val containerColor = when {
        isFocused -> accent
        isActive -> accent.copy(alpha = 0.22f)
        else -> colors.surface800.copy(alpha = 0.94f)
    }
    val borderColor = when {
        isFocused -> Color.White.copy(alpha = 0.92f)
        isActive -> accent
        else -> Color.White.copy(alpha = 0.22f)
    }
    val fgColor = when {
        isFocused -> colors.onAccent
        isActive -> accent
        else -> colors.textPrimary
    }

    TvSurface(
        onClick = onClick,
        modifier = Modifier.onFocusChanged { isFocused = it.isFocused },
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.05f),
        glow = rememberBrandFocusGlow(accent),
        border = ClickableSurfaceDefaults.border(
            border = Border(BorderStroke(1.dp, borderColor), shape = RoundedCornerShape(10.dp)),
            focusedBorder = Border(BorderStroke(2.dp, borderColor), shape = RoundedCornerShape(10.dp))
        ),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = containerColor,
            focusedContainerColor = accent
        ),
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(10.dp))
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.DateRange,
                contentDescription = null,
                tint = fgColor,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = if (isActive) "Năm: $selectedYear" else "Năm: Tất cả",
                color = fgColor,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false
            )
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = "Mở danh sách năm",
                tint = fgColor,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
internal fun TvVodYearComboboxModal(
    selectedYear: String,
    accent: Color,
    onSelectYear: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    val initialFocus = remember { FocusRequester() }
    val yearRows = remember { DEFAULT_VOD_YEARS.chunked(3) }

    LaunchedEffect(Unit) {
        delay(60)
        runCatching { initialFocus.requestFocus() }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.65f)),
        contentAlignment = Alignment.Center
    ) {
        M3Surface(
            color = colors.surface900,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.5.dp, accent.copy(alpha = 0.55f)),
            modifier = Modifier.width(430.dp)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DateRange,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Chọn năm phát hành",
                            color = colors.textPrimary,
                            fontSize = 16.5.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    Text(
                        text = "Nhấn OK để chọn • Nhấn Back để đóng",
                        color = colors.textSecondary,
                        fontSize = 11.5.sp
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    yearRows.forEachIndexed { rIdx, row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            row.forEachIndexed { cIdx, yr ->
                                val isSel = yr == selectedYear
                                val attachFocus = isSel || (selectedYear !in DEFAULT_VOD_YEARS && rIdx == 0 && cIdx == 0)
                                val label = if (yr == "all") "Tất cả" else yr
                                TvFocusButton(
                                    label = if (isSel) "✓ $label" else label,
                                    selected = isSel,
                                    modifier = Modifier
                                        .weight(1f)
                                        .then(if (attachFocus) Modifier.focusRequester(initialFocus) else Modifier),
                                    onClick = { onSelectYear(yr) }
                                )
                            }
                            repeat(3 - row.size) {
                                Box(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TvFocusButton(label = "Đóng", onClick = onDismiss)
                }
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun TvVodFilterChip(
    label: String,
    selected: Boolean,
    accent: Color,
    isDanger: Boolean = false,
    onClick: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    var isFocused by remember { mutableStateOf(false) }

    val containerColor = when {
        isFocused && isDanger -> Color(0xFFE11D48)
        isFocused -> accent
        isDanger -> Color(0xFFFB7185).copy(alpha = 0.16f)
        selected -> accent.copy(alpha = 0.24f)
        else -> colors.surface800.copy(alpha = 0.92f)
    }
    val borderColor = when {
        isFocused -> Color.White.copy(alpha = 0.92f)
        isDanger -> Color(0xFFFB7185).copy(alpha = 0.65f)
        selected -> accent
        else -> Color.White.copy(alpha = 0.18f)
    }
    val textColor = when {
        isFocused && isDanger -> Color.White
        isFocused -> colors.onAccent
        isDanger -> Color(0xFFFDA4AF)
        selected -> accent
        else -> colors.textPrimary
    }

    TvSurface(
        onClick = onClick,
        modifier = Modifier.onFocusChanged { isFocused = it.isFocused },
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.06f),
        glow = rememberBrandFocusGlow(if (isDanger) Color(0xFFFB7185) else accent),
        border = ClickableSurfaceDefaults.border(
            border = Border(
                BorderStroke(width = 1.dp, color = borderColor),
                shape = RoundedCornerShape(999.dp)
            ),
            focusedBorder = Border(
                BorderStroke(width = 2.dp, color = borderColor),
                shape = RoundedCornerShape(999.dp)
            )
        ),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = containerColor,
            focusedContainerColor = if (isDanger) Color(0xFFE11D48) else accent
        ),
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(999.dp))
    ) {
        Text(
            text = label,
            color = textColor,
            fontSize = 11.5.sp,
            fontWeight = if (selected || isFocused || isDanger) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.5.dp)
        )
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
internal fun TvVodCinematicPosterCard(
    item: VodItem,
    accent: Color,
    isFavorite: Boolean = false,
    sourceMissing: Boolean = false,
    onFocused: () -> Unit = {},
    onClick: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    val context = LocalContext.current
    TvSurface(
        onClick = onClick,
        modifier = Modifier.onFocusChanged { if (it.isFocused) onFocused() },
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.055f),
        glow = rememberBrandFocusGlow(accent),
        border = ClickableSurfaceDefaults.border(
            border = Border(BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)), shape = RoundedCornerShape(12.dp)),
            focusedBorder = Border(BorderStroke(2.5.dp, accent), shape = RoundedCornerShape(12.dp))
        ),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = colors.surface900,
            focusedContainerColor = colors.surface800
        ),
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(12.dp))
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.69f)
                    .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
                    .background(colors.surface800)
            ) {
                if (item.posterUrl.isNotBlank()) {
                    val req = remember(item.posterUrl, item.referer, context) {
                        ImageRequest.Builder(context)
                            .data(item.posterUrl)
                            .apply {
                                if (item.referer.isNotBlank()) addHeader("Referer", item.referer)
                            }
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
                        Icon(Icons.Rounded.Movie, contentDescription = null, tint = accent, modifier = Modifier.size(32.dp))
                    }
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(34.dp)
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.68f))))
                )

                when {
                    sourceMissing -> {
                        M3Surface(
                            color = Color(0xDD7F1D1D),
                            shape = RoundedCornerShape(5.dp),
                            border = BorderStroke(1.dp, Color(0xFFFCA5A5).copy(alpha = 0.55f)),
                            modifier = Modifier.align(Alignment.TopStart).padding(6.dp)
                        ) {
                            Text(
                                text = "Nguồn đã xóa",
                                color = Color(0xFFFEE2E2),
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                            )
                        }
                    }
                    item.altSources.isNotEmpty() -> {
                        M3Surface(
                            color = Color(0xE6F59E0B),
                            shape = RoundedCornerShape(5.dp),
                            modifier = Modifier.align(Alignment.TopStart).padding(6.dp)
                        ) {
                            Text(
                                text = "✦ ${item.altSources.size + 1} nguồn",
                                color = Color(0xFF0B1120),
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                            )
                        }
                    }
                    else -> {
                        val remarkToken = item.remarks.substringBefore(" • ").trim()
                        if (remarkToken.isNotBlank()) {
                            M3Surface(
                                color = Color(0xBD020617),
                                shape = RoundedCornerShape(5.dp),
                                modifier = Modifier.align(Alignment.TopStart).padding(6.dp)
                            ) {
                                Text(
                                    text = remarkToken.take(12),
                                    color = Color(0xFFF1F5F9),
                                    fontSize = 8.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }

                if (item.year.isNotBlank()) {
                    M3Surface(
                        color = Color(0xBD020617),
                        shape = RoundedCornerShape(5.dp),
                        modifier = Modifier.align(Alignment.TopEnd).padding(6.dp)
                    ) {
                        Text(
                            text = item.year.take(6),
                            color = accent,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                    }
                }

                if (isFavorite) {
                    M3Surface(
                        color = Color(0xE6FB7185),
                        shape = CircleShape,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(6.dp)
                            .size(22.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Favorite,
                                contentDescription = "Đã thích",
                                tint = Color.White,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                }
            }

            Text(
                text = item.title,
                color = colors.textPrimary,
                fontSize = 11.8.sp,
                fontWeight = FontWeight.SemiBold,
                minLines = 2,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 14.5.sp,
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 6.dp)
            )
        }
    }
}
