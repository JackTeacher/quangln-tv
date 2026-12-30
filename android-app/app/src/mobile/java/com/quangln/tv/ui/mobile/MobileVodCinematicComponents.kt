package com.quangln.tv.ui.mobile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.quangln.tv.core.vod.DEFAULT_VOD_YEARS
import com.quangln.tv.core.vod.VideoLibraryFilterState
import com.quangln.tv.core.vod.VodApiSource
import com.quangln.tv.core.vod.VodVideoLibrarySort
import com.quangln.tv.core.vod.VodCategory
import com.quangln.tv.core.vod.VodCountryFilter
import com.quangln.tv.core.vod.VodHealthStatus
import com.quangln.tv.core.vod.VodItem
import com.quangln.tv.core.vod.VodSourceHealth
import com.quangln.tv.ui.theme.LocalQuanglnColors
import kotlinx.coroutines.delay

@Composable
internal fun MobileVodGlassTopBar(
    isKids: Boolean,
    activeSource: VodApiSource?,
    health: VodSourceHealth?,
    sourceCount: Int,
    vodLockEnabled: Boolean,
    accent: Color,
    onOpenQuickSource: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSourceDialog: () -> Unit,
    onOpenSecurityDialog: () -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dotColor = when (health?.status) {
        VodHealthStatus.ALIVE -> Color(0xFF34D399)
        VodHealthStatus.SLOW -> Color(0xFFFBBF24)
        VodHealthStatus.ERROR -> Color(0xFFFB7185)
        VodHealthStatus.CHECKING -> accent
        else -> if (activeSource != null) Color(0xFF34D399) else Color(0xFF94A3B8)
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xD8020617), Color(0x70020617), Color.Transparent)
                )
            )
            .statusBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            modifier = Modifier
                .weight(1f)
                .padding(end = 6.dp)
        ) {
            Surface(
                color = accent.copy(alpha = 0.20f),
                shape = RoundedCornerShape(9.dp),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                modifier = Modifier.size(30.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Movie,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            if (isKids) {
                Text(
                    text = "PHIM THIẾU NHI",
                    color = Color.White,
                    fontSize = 13.5.sp,
                    letterSpacing = (-0.2).sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            } else {
                val srcLabel = activeSource?.name?.substringBefore(" (")?.trim()?.ifBlank { "Chọn nguồn" } ?: "Chọn nguồn"
                Surface(
                    onClick = onOpenQuickSource,
                    color = Color(0x9E0F172A),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.20f))
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.padding(start = 9.dp, end = 6.dp, top = 5.dp, bottom = 5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(dotColor)
                        )
                        Text(
                            text = if (sourceCount > 1) "$srcLabel" else srcLabel,
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (health != null && health.pingMs > 0) {
                            Text(
                                text = "${health.pingMs}ms",
                                color = Color(0xFF94A3B8),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Đổi nguồn nhanh",
                            tint = Color(0xFFCBD5E1),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MobileVodGlassIconBtn(Icons.Rounded.Search, "Tìm kiếm", Color.White, onClick = onOpenSearch)
            if (!isKids) {
                MobileVodGlassIconBtn(Icons.Rounded.Tune, "Quản lý API", Color.White, onClick = onOpenSourceDialog)
            }
            MobileVodGlassIconBtn(
                icon = Icons.Rounded.Lock,
                contentDescription = "Khóa VOD",
                tint = if (vodLockEnabled) accent else Color.White,
                onClick = onOpenSecurityDialog
            )
            MobileVodGlassIconBtn(Icons.Rounded.Refresh, "Làm mới", Color.White, onClick = onRefresh)
        }
    }
}

@Composable
private fun MobileVodGlassIconBtn(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = Color(0x99020617),
        shape = CircleShape,
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.20f)),
        modifier = Modifier.size(31.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
internal fun MobileVodCinematicHeroCarousel(
    items: List<VodItem>,
    isTablet: Boolean,
    accent: Color,
    isFavorite: (VodItem) -> Boolean,
    onToggleFavorite: (VodItem) -> Unit,
    onSelectItem: (VodItem) -> Unit
) {
    val colors = LocalQuanglnColors.current
    val context = LocalContext.current
    val pagerState = rememberPagerState(pageCount = { items.size })

    LaunchedEffect(pagerState, items.size) {
        if (items.size > 1) {
            while (true) {
                delay(6500)
                val next = (pagerState.currentPage + 1) % items.size
                pagerState.animateScrollToPage(next)
            }
        }
    }

    val heroHeight = if (isTablet) 420.dp else 358.dp
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(heroHeight)
    ) {
        HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
            val hero = items[page]
            val fav = isFavorite(hero)
            Box(modifier = Modifier.fillMaxSize()) {
                if (hero.posterUrl.isNotBlank()) {
                    val req = remember(hero.posterUrl, hero.referer, context) {
                        ImageRequest.Builder(context)
                            .data(hero.posterUrl)
                            .apply { if (hero.referer.isNotBlank()) addHeader("Referer", hero.referer) }
                            .crossfade(true)
                            .build()
                    }
                    AsyncImage(
                        model = req,
                        contentDescription = hero.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(colors.surface900),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Movie, contentDescription = null, tint = accent, modifier = Modifier.size(54.dp))
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0f to Color(0x66020617),
                                    0.34f to Color.Transparent,
                                    0.64f to Color(0x9E020617),
                                    1f to colors.background950
                                )
                            )
                        )
                )

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    val yearArea = listOf(hero.year, hero.area).filter { it.isNotBlank() }.joinToString(" • ")
                    val firstRemark = hero.remarks.substringBefore(" • ").trim()
                    if (yearArea.isNotBlank() || firstRemark.isNotBlank()) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (yearArea.isNotBlank()) {
                                Surface(
                                    color = Color(0xB30F172A),
                                    shape = RoundedCornerShape(6.dp),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
                                ) {
                                    Text(
                                        text = yearArea,
                                        color = Color(0xFFE2E8F0),
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                            if (firstRemark.isNotBlank()) {
                                Surface(
                                    color = accent.copy(alpha = 0.22f),
                                    shape = RoundedCornerShape(6.dp),
                                    border = BorderStroke(1.dp, accent.copy(alpha = 0.55f))
                                ) {
                                    Text(
                                        text = firstRemark.take(18),
                                        color = accent,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = hero.title,
                        color = Color.White,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        lineHeight = 25.sp
                    )

                    val subtitle = hero.categoryName.ifBlank { hero.description }
                    if (subtitle.isNotBlank()) {
                        Text(
                            text = subtitle,
                            color = Color(0xFFCBD5E1),
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                onClick = { onSelectItem(hero) },
                                color = accent,
                                shape = RoundedCornerShape(999.dp),
                                shadowElevation = 4.dp
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = null,
                                        tint = colors.onAccent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Xem ngay",
                                        color = colors.onAccent,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }

                            Surface(
                                onClick = { onToggleFavorite(hero) },
                                color = if (fav) Color(0xFFFB7185).copy(alpha = 0.24f) else Color(0x990F172A),
                                shape = RoundedCornerShape(999.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (fav) Color(0xFFFB7185).copy(alpha = 0.72f) else Color.White.copy(alpha = 0.24f)
                                )
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp)
                                ) {
                                    Icon(
                                        imageVector = if (fav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                        contentDescription = null,
                                        tint = if (fav) Color(0xFFFB7185) else Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = if (fav) "Đã thích" else "Yêu thích",
                                        color = if (fav) Color(0xFFFFE4E6) else Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        if (items.size > 1) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                repeat(items.size) { idx ->
                                    val active = idx == pagerState.currentPage
                                    Box(
                                        modifier = Modifier
                                            .size(width = if (active) 16.dp else 5.dp, height = 5.dp)
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(if (active) accent else Color.White.copy(alpha = 0.35f))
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
internal fun MobileVodCountryFilterStrip(
    countries: List<VodCountryFilter>,
    selectedCountrySlug: String,
    selectedYear: String,
    accent: Color,
    onOpenAdvancedFilter: () -> Unit,
    onSelectCountry: (String) -> Unit,
    onClearYear: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    val activeFilterCount = (if (selectedCountrySlug != "all") 1 else 0) + (if (selectedYear != "all") 1 else 0)

    Box(modifier = Modifier.fillMaxWidth()) {
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            contentPadding = PaddingValues(start = 14.dp, end = 30.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            item(key = "filter_btn") {
                Surface(
                    onClick = onOpenAdvancedFilter,
                    color = if (activeFilterCount > 0) accent.copy(alpha = 0.18f) else colors.surface900,
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(
                        1.dp,
                        if (activeFilterCount > 0) accent.copy(alpha = 0.72f) else colors.borderSubtle
                    )
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FilterList,
                            contentDescription = "Bộ lọc nâng cao",
                            tint = if (activeFilterCount > 0) accent else colors.textPrimary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (activeFilterCount > 0) "Lọc ($activeFilterCount)" else "Lọc",
                            color = if (activeFilterCount > 0) accent else colors.textPrimary,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            if (selectedYear != "all") {
                item(key = "active_year_chip") {
                    Surface(
                        onClick = onClearYear,
                        color = accent.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.65f))
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.5.dp)
                        ) {
                            Text(
                                text = "Năm $selectedYear",
                                color = accent,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Bỏ lọc năm",
                                tint = accent,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                }
            }

            items(countries, key = { "country_${it.slug}" }) { country ->
                val selected = country.slug == selectedCountrySlug
                Surface(
                    onClick = { onSelectCountry(country.slug) },
                    color = if (selected) accent.copy(alpha = 0.20f) else colors.surface900.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(
                        1.dp,
                        if (selected) accent else Color.White.copy(alpha = 0.10f)
                    )
                ) {
                    Text(
                        text = country.shortLabel,
                        color = if (selected) accent else colors.textSecondary,
                        fontSize = 11.5.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.5.dp)
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .width(24.dp)
                .height(30.dp)
                .background(Brush.horizontalGradient(listOf(Color.Transparent, colors.background950)))
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MobileVodAdvancedFilterDialog(
    categories: List<VodCategory>,
    countries: List<VodCountryFilter>,
    selectedCategoryId: String,
    selectedCountrySlug: String,
    selectedYear: String,
    accent: Color,
    videoLibraryFilter: VideoLibraryFilterState? = null,
    onSearchActorQueryChange: (String) -> Unit = {},
    onApplyVideoLibrary: ((
        categoryId: String,
        countrySlug: String,
        year: String,
        only4k: Boolean,
        sort: VodVideoLibrarySort,
        actorSlug: String,
        actorName: String,
        channelSlug: String,
        channelName: String,
        networkSlug: String,
        networkName: String
    ) -> Unit)? = null,
    onApply: (categoryId: String, countrySlug: String, year: String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    var tempCat by remember(selectedCategoryId) { mutableStateOf(selectedCategoryId) }
    var tempCountry by remember(selectedCountrySlug) { mutableStateOf(selectedCountrySlug) }
    var tempYear by remember(selectedYear) { mutableStateOf(selectedYear) }
    var tempOnly4k by remember(videoLibraryFilter?.only4k) { mutableStateOf(videoLibraryFilter?.only4k == true) }
    var tempSort by remember(videoLibraryFilter?.sort) { mutableStateOf(videoLibraryFilter?.sort ?: VodVideoLibrarySort.LATEST) }
    var tempActorSlug by remember(videoLibraryFilter?.selectedActorSlug) { mutableStateOf(videoLibraryFilter?.selectedActorSlug.orEmpty()) }
    var tempActorName by remember(videoLibraryFilter?.selectedActorName) { mutableStateOf(videoLibraryFilter?.selectedActorName.orEmpty()) }
    var tempChannelSlug by remember(videoLibraryFilter?.selectedChannelSlug) { mutableStateOf(videoLibraryFilter?.selectedChannelSlug.orEmpty()) }
    var tempChannelName by remember(videoLibraryFilter?.selectedChannelName) { mutableStateOf(videoLibraryFilter?.selectedChannelName.orEmpty()) }
    var tempNetworkSlug by remember(videoLibraryFilter?.selectedNetworkSlug) { mutableStateOf(videoLibraryFilter?.selectedNetworkSlug.orEmpty()) }
    var tempNetworkName by remember(videoLibraryFilter?.selectedNetworkName) { mutableStateOf(videoLibraryFilter?.selectedNetworkName.orEmpty()) }

    val maxSheetHeight = (LocalConfiguration.current.screenHeightDp * 0.78f).dp.coerceAtLeast(340.dp)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.55f))
                .statusBarsPadding(),
            contentAlignment = Alignment.BottomCenter
        ) {
            Surface(
                color = colors.surface900,
                shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = maxSheetHeight)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .imePadding()
                        .navigationBarsPadding()
                        .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.FilterList, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                            Text(
                                text = "Bộ lọc phim",
                                color = colors.textPrimary,
                                fontSize = 16.5.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(
                                onClick = {
                                    tempCat = "all"
                                    tempCountry = "all"
                                    tempYear = "all"
                                    tempOnly4k = false
                                    tempSort = VodVideoLibrarySort.LATEST
                                    tempActorSlug = ""
                                    tempActorName = ""
                                    tempChannelSlug = ""
                                    tempChannelName = ""
                                    tempNetworkSlug = ""
                                    tempNetworkName = ""
                                }
                            ) {
                                Text("Đặt lại", color = accent, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                            }
                            IconButton(onClick = onDismiss, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.Rounded.Close, contentDescription = "Đóng", tint = colors.textSecondary)
                            }
                        }
                    }

                    HorizontalDivider(color = colors.borderSubtle)

                    Column(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        if (videoLibraryFilter?.enabled == true) {
                            MobileVodVideoLibraryFilterSections(
                                filterState = videoLibraryFilter,
                                tempOnly4k = tempOnly4k,
                                tempSort = tempSort,
                                tempActorSlug = tempActorSlug,
                                tempActorName = tempActorName,
                                tempChannelSlug = tempChannelSlug,
                                tempChannelName = tempChannelName,
                                tempNetworkSlug = tempNetworkSlug,
                                tempNetworkName = tempNetworkName,
                                accent = accent,
                                onToggle4k = { tempOnly4k = !tempOnly4k },
                                onSelectSort = { tempSort = it },
                                onSearchActorQueryChange = onSearchActorQueryChange,
                                onPickActor = { slug, name ->
                                    tempActorSlug = slug
                                    tempActorName = name
                                    if (slug.isNotBlank()) {
                                        tempChannelSlug = ""; tempChannelName = ""
                                        tempNetworkSlug = ""; tempNetworkName = ""
                                    }
                                },
                                onPickChannel = { slug, name ->
                                    tempChannelSlug = slug
                                    tempChannelName = name
                                    if (slug.isNotBlank()) {
                                        tempActorSlug = ""; tempActorName = ""
                                        tempNetworkSlug = ""; tempNetworkName = ""
                                    }
                                },
                                onPickNetwork = { slug, name ->
                                    tempNetworkSlug = slug
                                    tempNetworkName = name
                                    if (slug.isNotBlank()) {
                                        tempActorSlug = ""; tempActorName = ""
                                        tempChannelSlug = ""; tempChannelName = ""
                                    }
                                }
                            )
                        }

                        FilterSectionHeader("Quốc gia")
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            verticalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            countries.forEach { c ->
                                VodFilterModalChip(
                                    label = c.label,
                                    selected = tempCountry == c.slug,
                                    accent = accent,
                                    onClick = { tempCountry = c.slug }
                                )
                            }
                        }

                        FilterSectionHeader("Năm phát hành")
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            verticalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            DEFAULT_VOD_YEARS.forEach { yr ->
                                VodFilterModalChip(
                                    label = if (yr == "all") "Tất cả" else yr,
                                    selected = tempYear == yr,
                                    accent = accent,
                                    onClick = { tempYear = yr }
                                )
                            }
                        }

                        FilterSectionHeader("Danh mục & Thể loại")
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            verticalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            categories.forEach { cat ->
                                VodFilterModalChip(
                                    label = cat.name,
                                    selected = tempCat == cat.id,
                                    accent = accent,
                                    onClick = { tempCat = cat.id }
                                )
                            }
                        }
                    }

                    Button(
                        onClick = {
                            if (videoLibraryFilter?.enabled == true && onApplyVideoLibrary != null) {
                                onApplyVideoLibrary(
                                    tempCat, tempCountry, tempYear,
                                    tempOnly4k, tempSort,
                                    tempActorSlug, tempActorName,
                                    tempChannelSlug, tempChannelName,
                                    tempNetworkSlug, tempNetworkName
                                )
                            } else {
                                onApply(tempCat, tempCountry, tempYear)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = colors.onAccent),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                    ) {
                        Text("Áp dụng bộ lọc", fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun FilterSectionHeader(title: String) {
    val colors = LocalQuanglnColors.current
    Text(
        text = title,
        color = colors.textPrimary,
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold
    )
}

@Composable
private fun VodFilterModalChip(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    Surface(
        onClick = onClick,
        color = if (selected) accent.copy(alpha = 0.22f) else colors.surface800,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, if (selected) accent else colors.borderSubtle)
    ) {
        Text(
            text = label,
            color = if (selected) accent else colors.textPrimary,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.5.dp)
        )
    }
}

@Composable
internal fun MobileVodCinematicPosterCard(
    item: VodItem,
    accent: Color,
    modifier: Modifier = Modifier,
    isFavorite: Boolean = false,
    sourceMissing: Boolean = false,
    onToggleFavorite: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    val context = LocalContext.current

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
    ) {
        Surface(
            onClick = onClick,
            color = colors.surface800,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.68f)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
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
                        Icon(Icons.Rounded.Movie, contentDescription = null, tint = accent, modifier = Modifier.size(30.dp))
                    }
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(38.dp)
                        .background(
                            Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f)))
                        )
                )

                when {
                    sourceMissing -> {
                        Surface(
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
                        Surface(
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
                            Surface(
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
                    Surface(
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

                if (onToggleFavorite != null) {
                    Surface(
                        onClick = onToggleFavorite,
                        color = if (isFavorite) Color(0xFFFB7185) else Color(0xA6020617),
                        shape = CircleShape,
                        border = BorderStroke(
                            1.dp,
                            if (isFavorite) Color(0xFFFFE4E6).copy(alpha = 0.85f) else Color.White.copy(alpha = 0.28f)
                        ),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(6.dp)
                            .size(28.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = if (isFavorite) "Bỏ yêu thích" else "Thêm yêu thích",
                                tint = Color.White,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(5.dp))
        Surface(
            onClick = onClick,
            color = Color.Transparent,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = item.title,
                color = colors.textPrimary,
                fontSize = 11.8.sp,
                fontWeight = FontWeight.SemiBold,
                minLines = 2,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 14.8.sp,
                modifier = Modifier.padding(horizontal = 2.dp)
            )
        }
    }
}
