package com.quangln.tv.ui.mobile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddLink
import androidx.compose.material.icons.rounded.CastConnected
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.quangln.tv.core.data.Channel
import com.quangln.tv.core.data.FootballLeague
import com.quangln.tv.core.data.FootballMatch
import com.quangln.tv.core.data.FootballRepository
import com.quangln.tv.core.data.FootballStandingRow
import com.quangln.tv.ui.shared.ChannelLogoBadge
import com.quangln.tv.ui.shared.ChannelQualityBadge
import com.quangln.tv.ui.shared.LivePulseDot
import com.quangln.tv.ui.theme.LocalQuanglnColors
import kotlin.math.abs

private val FALLBACK_CLUB_COLORS = listOf(
    Color(0xFFEF4444),
    Color(0xFF2563EB),
    Color(0xFF10B981),
    Color(0xFFF59E0B),
    Color(0xFF8B5CF6),
    Color(0xFF06B6D4),
    Color(0xFFEC4899)
)

internal fun footballClubColor(teamName: String, fallback: Color = Color(0xFF38BDF8)): Color {
    val t = teamName.lowercase()
    return when {
        "arsenal" in t || "liverpool" in t || "manchester united" in t || "man utd" in t ||
            "bayern" in t || "atletico" in t || "vietnam" in t || "việt nam" in t || "roma" in t -> Color(0xFFEF4444)
        "man city" in t || "manchester city" in t || "napoli" in t -> Color(0xFF38BDF8)
        "chelsea" in t || "inter" in t || "thailand" in t || "thái lan" in t || "psg" in t || "paris" in t -> Color(0xFF2563EB)
        "barcelona" in t || "barca" in t -> Color(0xFF1D4ED8)
        "real madrid" in t || "dortmund" in t || "borussia" in t || "juventus" in t -> Color(0xFFF59E0B)
        "sporting" in t || "betis" in t || "celtic" in t || "saudi" in t -> Color(0xFF10B981)
        "tottenham" in t || "spurs" in t || "newcastle" in t || "ac milan" in t -> Color(0xFF64748B)
        "aston villa" in t || "west ham" in t -> Color(0xFF9F1239)
        t.isBlank() -> fallback
        else -> FALLBACK_CLUB_COLORS[abs(t.hashCode()) % FALLBACK_CLUB_COLORS.size]
    }
}

internal fun footballLeagueRingColors(slug: String): List<Color> = when (slug) {
    "live" -> listOf(Color(0xFFEF4444), Color(0xFFF59E0B))
    "eng.1" -> listOf(Color(0xFF8B5CF6), Color(0xFFEC4899))
    "uefa.champions" -> listOf(Color(0xFF38BDF8), Color(0xFF6366F1))
    "esp.1" -> listOf(Color(0xFFF97316), Color(0xFFEF4444))
    "ita.1" -> listOf(Color(0xFF10B981), Color(0xFF06B6D4))
    "ger.1" -> listOf(Color(0xFFEF4444), Color(0xFFFBBF24))
    "fra.1" -> listOf(Color(0xFF3B82F6), Color(0xFFEF4444))
    "uefa.europa" -> listOf(Color(0xFFF97316), Color(0xFFF59E0B))
    "uefa.europa.conf" -> listOf(Color(0xFF22C55E), Color(0xFF10B981))
    "aff.championship" -> listOf(Color(0xFFEF4444), Color(0xFFFACC15))
    "afc.champions", "afc.asian.cup" -> listOf(Color(0xFF06B6D4), Color(0xFF3B82F6))
    "ksa.1" -> listOf(Color(0xFF10B981), Color(0xFF34D399))
    "usa.1" -> listOf(Color(0xFF2563EB), Color(0xFFEF4444))
    "eng.fa" -> listOf(Color(0xFFEC4899), Color(0xFFEF4444))
    "fifa.world" -> listOf(Color(0xFFFBBF24), Color(0xFF10B981))
    else -> listOf(Color(0xFF22D3EE), Color(0xFF6366F1))
}

internal fun footballLeagueCircleBg(slug: String): Color = when (slug) {
    "live" -> Color(0xFF7F1D1D)
    "eng.1" -> Color(0xFF3B0764)
    "uefa.champions" -> Color(0xFF0F172A)
    "esp.1" -> Color(0xFF7C2D12)
    "ita.1", "ksa.1" -> Color(0xFF064E3B)
    "ger.1" -> Color(0xFF450A0A)
    "fra.1", "usa.1" -> Color(0xFF1E3A8A)
    "aff.championship" -> Color(0xFF991B1B)
    "uefa.europa" -> Color(0xFF7C2D12)
    "uefa.europa.conf" -> Color(0xFF14532D)
    "fifa.world" -> Color(0xFF422006)
    else -> Color(0xFF0C1E35)
}

internal fun footballShortLeagueLabel(league: FootballLeague): String = when (league.slug) {
    "live" -> "Nổi bật"
    "eng.1" -> "Ngoại hạng"
    "uefa.champions" -> "Cúp C1"
    "esp.1" -> "La Liga"
    "ita.1" -> "Serie A"
    "ger.1" -> "Bundesliga"
    "fra.1" -> "Ligue 1"
    "uefa.europa" -> "Cúp C2"
    "uefa.europa.conf" -> "Cúp C3"
    "aff.championship" -> "ASEAN"
    "afc.champions" -> "AFC C1"
    "afc.asian.cup" -> "Asian Cup"
    "ksa.1" -> "Saudi"
    "usa.1" -> "MLS"
    "eng.fa" -> "FA Cup"
    "fifa.world" -> "World Cup"
    else -> league.displayName
}

@Composable
internal fun FootballChampionsNightPoster(
    heroMatch: FootballMatch?,
    suggestedChannel: Channel?,
    liveCount: Int,
    isLoading: Boolean,
    hasReminder: Boolean,
    showBackButton: Boolean,
    onBack: () -> Unit,
    onAddLink: () -> Unit,
    onRefresh: () -> Unit,
    onWatch: (Channel) -> Unit,
    onOpenChannels247: () -> Unit,
    onToggleReminder: () -> Unit,
    onCastTv: (Channel) -> Unit
) {
    val colors = LocalQuanglnColors.current
    val homeGlow = remember(heroMatch?.homeTeam) {
        heroMatch?.let { footballClubColor(it.homeTeam, Color(0xFFEF4444)) } ?: Color(0xFFEF4444)
    }
    val awayGlow = remember(heroMatch?.awayTeam) {
        heroMatch?.let { footballClubColor(it.awayTeam, Color(0xFF38BDF8)) } ?: Color(0xFF38BDF8)
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Box(modifier = Modifier.fillMaxWidth()) {
            // Full-bleed Stadium Canvas background
            Canvas(modifier = Modifier.matchParentSize()) {
                val w = size.width
                val h = size.height
                drawRect(
                    brush = Brush.verticalGradient(
                        listOf(Color(0xFF0A1024), Color(0xFF060C18), Color(0xFF050A14))
                    )
                )
                // Club ambient corner glows
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(homeGlow.copy(alpha = 0.40f), Color.Transparent),
                        center = Offset(w * 0.14f, h * 0.16f),
                        radius = w * 0.56f
                    ),
                    radius = w * 0.56f,
                    center = Offset(w * 0.14f, h * 0.16f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(awayGlow.copy(alpha = 0.36f), Color.Transparent),
                        center = Offset(w * 0.86f, h * 0.16f),
                        radius = w * 0.56f
                    ),
                    radius = w * 0.56f,
                    center = Offset(w * 0.86f, h * 0.16f)
                )
                // Emerald stadium turf glow
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(Color(0xFF10B981).copy(alpha = 0.28f), Color.Transparent),
                        center = Offset(w * 0.5f, h * 0.96f),
                        radius = w * 0.65f
                    ),
                    radius = w * 0.65f,
                    center = Offset(w * 0.5f, h * 0.96f)
                )
                // Dual floodlight beams
                val leftBeam = Path().apply {
                    moveTo(0f, 0f)
                    lineTo(w * 0.28f, 0f)
                    lineTo(w * 0.54f, h)
                    lineTo(w * 0.08f, h)
                    close()
                }
                drawPath(
                    leftBeam,
                    brush = Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.09f), Color.Transparent))
                )
                val rightBeam = Path().apply {
                    moveTo(w, 0f)
                    lineTo(w * 0.72f, 0f)
                    lineTo(w * 0.46f, h)
                    lineTo(w * 0.92f, h)
                    close()
                }
                drawPath(
                    rightBeam,
                    brush = Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.09f), Color.Transparent))
                )
                // Subtle football pitch lines
                val lineCol = Color.White.copy(alpha = 0.13f)
                drawLine(lineCol, Offset(w * 0.5f, 0f), Offset(w * 0.5f, h), strokeWidth = 1.6f)
                drawCircle(lineCol, radius = h * 0.25f, center = Offset(w * 0.5f, h * 0.58f), style = Stroke(1.6f))
                drawCircle(lineCol, radius = 3.5f, center = Offset(w * 0.5f, h * 0.58f))
                val boxH = h * 0.46f
                val boxW = w * 0.11f
                drawRect(lineCol, topLeft = Offset(0f, h * 0.35f), size = Size(boxW, boxH), style = Stroke(1.5f))
                drawRect(lineCol, topLeft = Offset(w - boxW, h * 0.35f), size = Size(boxW, boxH), style = Stroke(1.5f))
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 36.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Floating Overlay Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        if (showBackButton) {
                            Surface(
                                onClick = onBack,
                                color = Color.White.copy(alpha = 0.14f),
                                shape = CircleShape,
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                                modifier = Modifier.size(34.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Quay lại", tint = Color.White, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                        Icon(Icons.Rounded.SportsSoccer, contentDescription = null, tint = Color(0xFF6EE7B7), modifier = Modifier.size(20.dp))
                        Text(
                            text = "Bóng đá",
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1
                        )
                        if (liveCount > 0) {
                            Surface(
                                color = Color(0xFFEF4444),
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    LivePulseDot(isLive = true)
                                    Text(
                                        text = "$liveCount LIVE",
                                        color = Color.White,
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            onClick = onAddLink,
                            color = Color.White.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Rounded.AddLink, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                                Text("Link", color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                            }
                        }
                        Surface(
                            onClick = onRefresh,
                            color = Color.White.copy(alpha = 0.14f),
                            shape = CircleShape,
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)),
                            modifier = Modifier.size(32.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (isLoading) {
                                    CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(15.dp))
                                } else {
                                    Icon(Icons.Rounded.Refresh, contentDescription = "Làm mới", tint = Color.White, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }

                // Centered Hero Matchup
                if (heroMatch != null) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "★ TRẬN CẦU TÂM ĐIỂM • ${heroMatch.leagueName.uppercase()}",
                            color = Color(0xFF6EE7B7),
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.9.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FootballClubCrest(
                                    url = heroMatch.homeLogo,
                                    fallback = heroMatch.homeShort,
                                    teamName = heroMatch.homeTeam,
                                    size = 50.dp
                                )
                                Text(
                                    text = heroMatch.homeTeam,
                                    color = Color.White,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center
                                )
                            }

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(horizontal = 8.dp)
                            ) {
                                Text(
                                    text = if (heroMatch.isScheduled) "VS" else "${heroMatch.homeScore}:${heroMatch.awayScore}",
                                    color = Color.White,
                                    fontSize = 32.sp,
                                    fontWeight = FontWeight.Black,
                                    fontFamily = FontFamily.Monospace,
                                    letterSpacing = 1.sp
                                )
                                Surface(
                                    color = if (heroMatch.isLive) Color(0xFFEF4444) else Color.White.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(999.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        if (heroMatch.isLive) LivePulseDot(isLive = true)
                                        Text(
                                            text = if (heroMatch.isLive) "${heroMatch.clockLabel} LIVE" else heroMatch.clockLabel,
                                            color = Color.White,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FootballClubCrest(
                                    url = heroMatch.awayLogo,
                                    fallback = heroMatch.awayShort,
                                    teamName = heroMatch.awayTeam,
                                    size = 50.dp
                                )
                                Text(
                                    text = heroMatch.awayTeam,
                                    color = Color.White,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Sân cỏ trực tiếp 24/7",
                            color = Color.White,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "Chọn giải đấu bên dưới hoặc mở ngay kênh thể thao trực tiếp",
                            color = Color.White.copy(alpha = 0.78f),
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }

        // Overlapping Glass Action Dock (clean negative offset over stadium edge)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .offset(y = (-22).dp)
                .padding(horizontal = 14.dp)
        ) {
            Surface(
                color = colors.surface900,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.45f)),
                shadowElevation = 10.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(7.dp),
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = {
                            if (suggestedChannel != null) onWatch(suggestedChannel) else onOpenChannels247()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.accent,
                            contentColor = colors.onAccent
                        ),
                        shape = RoundedCornerShape(11.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (suggestedChannel != null) {
                                "Xem ${suggestedChannel.name} • ${suggestedChannel.quality}"
                            } else {
                                "Mở Kênh Thể thao 24/7"
                            },
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (heroMatch != null) {
                        Surface(
                            onClick = onToggleReminder,
                            color = if (hasReminder) colors.warning.copy(alpha = 0.18f) else colors.surface800,
                            shape = RoundedCornerShape(11.dp),
                            border = BorderStroke(1.dp, if (hasReminder) colors.warning.copy(alpha = 0.55f) else colors.borderSubtle),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (hasReminder) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsNone,
                                    contentDescription = "Nhắc lịch",
                                    tint = if (hasReminder) colors.warning else colors.textPrimary,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }

                    if (suggestedChannel != null) {
                        Surface(
                            onClick = { onCastTv(suggestedChannel) },
                            color = colors.surface800,
                            shape = RoundedCornerShape(11.dp),
                            border = BorderStroke(1.dp, colors.borderSubtle),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.CastConnected,
                                    contentDescription = "Phát lên TV",
                                    tint = colors.accent,
                                    modifier = Modifier.size(18.dp)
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
internal fun FootballLeagueStoryStrip(
    selectedSlug: String,
    onSelectLeague: (FootballLeague) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalQuanglnColors.current
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(11.dp)
    ) {
        items(FootballRepository.supportedLeagues, key = { it.slug }) { league ->
            val selected = league.slug == selectedSlug
            val ringColors = remember(league.slug) { footballLeagueRingColors(league.slug) }
            val innerBg = remember(league.slug) { footballLeagueCircleBg(league.slug) }
            val shortLabel = remember(league.slug) { footballShortLeagueLabel(league) }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier
                    .width(60.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onSelectLeague(league) }
                    .padding(vertical = 2.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(
                            if (selected) Brush.linearGradient(ringColors)
                            else Brush.linearGradient(listOf(colors.borderSubtle, colors.borderSubtle))
                        )
                        .padding(2.5.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(47.dp)
                            .clip(CircleShape)
                            .background(innerBg)
                            .border(2.dp, colors.background950, CircleShape)
                    ) {
                        Text(
                            text = league.badge,
                            color = if (league.slug == "aff.championship") Color(0xFFFEF08A) else Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
                Text(
                    text = shortLabel,
                    color = if (selected) colors.accent else colors.textSecondary,
                    fontSize = 10.5.sp,
                    fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
internal fun FootballQuickFilterChips(
    selectedKey: String,
    options: List<Pair<String, String>>,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalQuanglnColors.current
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        items(options, key = { it.first }) { (key, label) ->
            val selected = key == selectedKey
            Surface(
                onClick = { onSelect(key) },
                color = if (selected) colors.accent else colors.surface900,
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, if (selected) colors.accent else colors.borderSubtle)
            ) {
                Text(
                    text = label,
                    color = if (selected) colors.onAccent else colors.textSecondary,
                    fontSize = 11.5.sp,
                    fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
internal fun FootballMatchGroupCard(
    title: String,
    actionLabel: String?,
    highlightHeader: Boolean,
    matches: List<FootballMatch>,
    reminderKeys: Set<String>,
    resolveChannel: (FootballMatch) -> Channel?,
    onAction: () -> Unit,
    onWatch: (Channel) -> Unit,
    onToggleReminder: (FootballMatch) -> Unit,
    onCastTv: (Channel) -> Unit
) {
    val colors = LocalQuanglnColors.current
    Surface(
        color = colors.surface900,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            1.dp,
            if (highlightHeader) colors.accent.copy(alpha = 0.36f) else colors.borderSubtle
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        if (highlightHeader) {
                            Brush.horizontalGradient(
                                listOf(colors.accent.copy(alpha = if (colors.isDark) 0.16f else 0.10f), Color.Transparent)
                            )
                        } else {
                            Brush.horizontalGradient(listOf(colors.surface800.copy(alpha = 0.5f), Color.Transparent))
                        }
                    )
                    .padding(horizontal = 13.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    color = colors.textPrimary,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (actionLabel != null) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onAction)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = actionLabel,
                            color = colors.accent,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = colors.accent, modifier = Modifier.size(15.dp))
                    }
                }
            }

            matches.forEachIndexed { idx, match ->
                if (idx > 0 || matches.isNotEmpty()) {
                    HorizontalDivider(color = colors.borderSubtle.copy(alpha = 0.55f), thickness = 1.dp)
                }
                val ch = resolveChannel(match)
                val hasRem = "fb_${match.id}" in reminderKeys
                FootballCompactMatchRow(
                    match = match,
                    suggestedChannel = ch,
                    hasReminder = hasRem,
                    onWatch = onWatch,
                    onToggleReminder = { onToggleReminder(match) },
                    onCastTv = onCastTv
                )
            }
        }
    }
}

@Composable
private fun FootballCompactMatchRow(
    match: FootballMatch,
    suggestedChannel: Channel?,
    hasReminder: Boolean,
    onWatch: (Channel) -> Unit,
    onToggleReminder: () -> Unit,
    onCastTv: (Channel) -> Unit
) {
    val colors = LocalQuanglnColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = suggestedChannel != null) { suggestedChannel?.let(onWatch) }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Home
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End
            ) {
                Text(
                    text = match.homeTeam,
                    color = colors.textPrimary,
                    fontSize = 12.sp,
                    fontWeight = if (match.isLive) FontWeight.ExtraBold else FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Spacer(Modifier.width(7.dp))
                FootballClubCrest(match.homeLogo, match.homeShort, match.homeTeam, 24.dp)
            }

            // Score / Clock center
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.width(66.dp)
            ) {
                Surface(
                    color = colors.surface800,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = if (match.isScheduled) match.clockLabel.take(5) else "${match.homeScore} : ${match.awayScore}",
                        color = if (match.isLive) colors.textPrimary else if (match.isScheduled) colors.accent else colors.textSecondary,
                        fontSize = if (match.isScheduled) 11.5.sp else 13.5.sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
                Text(
                    text = if (match.isLive) "● ${match.clockLabel}" else if (match.isFinished) "FT" else match.kickoffVnLabel.substringAfter("• ").trim().ifBlank { match.leagueName },
                    color = if (match.isLive) colors.danger else colors.textSecondary,
                    fontSize = 9.5.sp,
                    fontWeight = if (match.isLive) FontWeight.ExtraBold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Away
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Start
            ) {
                FootballClubCrest(match.awayLogo, match.awayShort, match.awayTeam, 24.dp)
                Spacer(Modifier.width(7.dp))
                Text(
                    text = match.awayTeam,
                    color = colors.textPrimary,
                    fontSize = 12.sp,
                    fontWeight = if (match.isLive) FontWeight.ExtraBold else FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
            }
        }

        // Slim Footer
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (suggestedChannel != null) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { onWatch(suggestedChannel) }
                        .padding(vertical = 1.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = colors.accent, modifier = Modifier.size(13.dp))
                    Text(
                        text = "${suggestedChannel.name} (${suggestedChannel.quality})",
                        color = colors.accent,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else {
                Text(
                    text = match.leagueName,
                    color = colors.textSecondary,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (hasReminder) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsNone,
                    contentDescription = "Nhắc lịch",
                    tint = if (hasReminder) colors.warning else colors.textSecondary,
                    modifier = Modifier
                        .size(16.dp)
                        .clickable(onClick = onToggleReminder)
                )
                if (suggestedChannel != null) {
                    Icon(
                        imageVector = Icons.Rounded.CastConnected,
                        contentDescription = "Phát lên TV",
                        tint = colors.accent,
                        modifier = Modifier
                            .size(16.dp)
                            .clickable { onCastTv(suggestedChannel) }
                    )
                }
            }
        }
    }
}

@Composable
internal fun FootballStandingsSection(
    leagueTitle: String,
    standings: List<FootballStandingRow>,
    isLoading: Boolean,
    onRetry: () -> Unit,
    onBackToMatches: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Bảng xếp hạng: $leagueTitle",
                color = colors.textPrimary,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Surface(
                onClick = onBackToMatches,
                color = colors.surface900,
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, colors.borderSubtle)
            ) {
                Text(
                    text = "← Lịch đấu",
                    color = colors.accent,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }

        if (standings.isEmpty()) {
            Surface(
                color = colors.surface900,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, colors.borderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(color = colors.accent)
                    } else {
                        Text("Chưa có dữ liệu bảng xếp hạng", color = colors.textSecondary, fontSize = 13.sp)
                        TextButton(onClick = onRetry) { Text("Tải lại", color = colors.accent, fontWeight = FontWeight.Bold) }
                    }
                }
            }
        } else {
            val hasGroups = standings.any { it.groupName.isNotBlank() }
            Surface(
                color = colors.surface900,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, colors.borderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.surface800)
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("#", color = colors.textSecondary, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(26.dp))
                        Text("Đội bóng", color = colors.textSecondary, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Text("Tr", color = colors.textSecondary, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.width(28.dp))
                        Text("HS", color = colors.textSecondary, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.width(36.dp))
                        Text("Đ", color = colors.accent, fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.End, modifier = Modifier.width(32.dp))
                    }

                    standings.forEachIndexed { idx, row ->
                        val showGroupHeader = row.groupName.isNotBlank() &&
                            (idx == 0 || standings[idx - 1].groupName != row.groupName)
                        val zoneColor = when {
                            hasGroups -> if (row.rank <= 2) Color(0xFF10B981) else Color.Transparent
                            row.rank <= 4 -> Color(0xFF10B981)
                            row.rank in 5..6 -> Color(0xFFF59E0B)
                            standings.size >= 12 && row.rank > standings.size - 3 -> Color(0xFFEF4444)
                            else -> Color.Transparent
                        }
                        if (showGroupHeader) {
                            Text(
                                text = row.groupName,
                                color = colors.accent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(colors.surface800.copy(alpha = 0.6f))
                                    .padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        } else if (idx > 0) {
                            HorizontalDivider(color = colors.borderSubtle.copy(alpha = 0.45f), thickness = 1.dp)
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(end = 12.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(3.5.dp)
                                    .height(22.dp)
                                    .background(zoneColor, RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp))
                            )
                            Spacer(Modifier.width(7.dp))
                            Text(
                                text = row.rank.toString(),
                                color = if (row.rank <= 4) colors.accent else colors.textSecondary,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp,
                                modifier = Modifier.width(20.dp)
                            )
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                FootballClubCrest(row.teamLogo, row.teamName.take(3), row.teamName, 20.dp)
                                Text(
                                    text = row.teamName,
                                    color = colors.textPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(row.played, color = colors.textSecondary, fontSize = 11.5.sp, textAlign = TextAlign.Center, modifier = Modifier.width(28.dp))
                            val gdColor = when {
                                row.goalDiff.startsWith("+") -> Color(0xFF10B981)
                                row.goalDiff.startsWith("-") -> Color(0xFFEF4444)
                                else -> colors.textSecondary
                            }
                            Text(row.goalDiff, color = gdColor, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.width(36.dp))
                            Text(row.points, color = colors.accent, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace, fontSize = 12.5.sp, textAlign = TextAlign.End, modifier = Modifier.width(32.dp))
                        }
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 2.dp)
            ) {
                FootballZoneLegendDot(Color(0xFF10B981), if (hasGroups) "Đi tiếp" else "Cúp C1 (1–4)")
                if (!hasGroups) {
                    FootballZoneLegendDot(Color(0xFFF59E0B), "Cúp C2 (5–6)")
                    FootballZoneLegendDot(Color(0xFFEF4444), "Xuống hạng")
                }
            }
        }
    }
}

@Composable
private fun FootballZoneLegendDot(color: Color, label: String) {
    val colors = LocalQuanglnColors.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(Modifier.size(8.dp).background(color, RoundedCornerShape(2.dp)))
        Text(label, color = colors.textSecondary, fontSize = 10.5.sp, maxLines = 1, softWrap = false)
    }
}

@Composable
internal fun FootballChannels247Section(
    channels: List<Channel>,
    cols: Int,
    onWatchChannel: (Channel) -> Unit,
    onCastTv: (Channel) -> Unit,
    onBackToMatches: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Kênh Thể thao 24/7 (${channels.size})",
                color = colors.textPrimary,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Surface(
                onClick = onBackToMatches,
                color = colors.surface900,
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, colors.borderSubtle)
            ) {
                Text(
                    text = "← Lịch đấu",
                    color = colors.accent,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }

        channels.chunked(cols).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                rowItems.forEach { ch ->
                    val brandColor = remember(ch.color, colors.accent) { parseChannelBrandColor(ch.color, colors.accent) }
                    Surface(
                        onClick = { onWatchChannel(ch) },
                        color = colors.surface900,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, colors.borderSubtle),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(3.5.dp)
                                    .background(brandColor)
                            )
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                ChannelLogoBadge(channel = ch, width = 66.dp, height = 40.dp, cornerRadius = 8.dp)
                                Text(
                                    text = ch.name,
                                    color = colors.textPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    ChannelQualityBadge(ch.quality)
                                    Text("${ch.streams.size} nguồn", color = colors.textSecondary, fontSize = 10.sp)
                                    Icon(
                                        Icons.Rounded.CastConnected,
                                        contentDescription = "Phát TV",
                                        tint = colors.accent,
                                        modifier = Modifier
                                            .size(15.dp)
                                            .clickable { onCastTv(ch) }
                                    )
                                }
                            }
                        }
                    }
                }
                repeat(cols - rowItems.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
internal fun FootballClubCrest(
    url: String,
    fallback: String,
    teamName: String,
    size: Dp
) {
    val context = LocalContext.current
    val tint = remember(teamName) { footballClubColor(teamName) }
    if (url.isNotBlank()) {
        val req = remember(url, context) {
            ImageRequest.Builder(context)
                .data(url)
                .crossfade(true)
                .build()
        }
        AsyncImage(
            model = req,
            contentDescription = fallback,
            contentScale = ContentScale.Fit,
            modifier = Modifier.size(size)
        )
    } else {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(tint, Color(0xFF090D16))))
                .border(1.2.dp, Color.White.copy(alpha = 0.28f), CircleShape)
        ) {
            Text(
                text = fallback.take(3).uppercase(),
                color = Color.White,
                fontSize = (size.value * 0.28f).coerceIn(7.5f, 13f).sp,
                fontWeight = FontWeight.Black,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
internal fun FootballAddLinkDialog(
    customMatchName: String,
    customMatchUrl: String,
    onNameChange: (String) -> Unit,
    onUrlChange: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface900,
        titleContentColor = colors.textPrimary,
        textContentColor = colors.textSecondary,
        title = { Text("Thêm link xem trận đấu", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FootballDialogTextField(
                    value = customMatchName,
                    onValueChange = onNameChange,
                    label = "Tên trận đấu (tùy chọn)",
                    placeholder = "VD: Arsenal vs Liverpool"
                )
                FootballDialogTextField(
                    value = customMatchUrl,
                    onValueChange = onUrlChange,
                    label = "Link HLS (.m3u8)",
                    placeholder = "https://.../stream.m3u8"
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)
            ) {
                Text("Xem ngay", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Đóng", color = colors.textSecondary)
            }
        }
    )
}

@Composable
private fun FootballDialogTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String
) {
    val colors = LocalQuanglnColors.current
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        placeholder = { Text(placeholder) },
        singleLine = true,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = colors.accent,
            unfocusedBorderColor = colors.borderSubtle,
            focusedTextColor = colors.textPrimary,
            unfocusedTextColor = colors.textPrimary
        ),
        modifier = Modifier.fillMaxWidth()
    )
}
