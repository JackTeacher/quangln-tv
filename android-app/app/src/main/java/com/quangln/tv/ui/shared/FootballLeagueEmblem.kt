package com.quangln.tv.ui.shared

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.material3.Icon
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.quangln.tv.core.data.FootballLeague
import com.quangln.tv.ui.theme.LocalQuanglnColors

fun footballLeagueRingColors(slug: String): List<Color> = when (slug) {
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

fun footballLeagueFallbackBg(slug: String): Color = when (slug) {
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

@Composable
fun FootballLeagueEmblemBadge(
    league: FootballLeague?,
    outerSize: Dp = 52.dp,
    selected: Boolean = true,
    ringWidth: Dp = if (selected) 2.5.dp else 1.5.dp,
    borderBgColor: Color? = null,
    modifier: Modifier = Modifier
) {
    val colors = LocalQuanglnColors.current
    val ctx = LocalContext.current
    val slug = league?.slug ?: "live"
    val logoUrl = league?.logoUrl.orEmpty()
    val ringColors = remember(slug) { footballLeagueRingColors(slug) }
    val ringBrush = remember(selected, ringColors, colors.borderSubtle) {
        if (selected) Brush.linearGradient(ringColors)
        else Brush.linearGradient(listOf(colors.borderSubtle, colors.borderSubtle))
    }
    var loadFailed by remember(logoUrl) { mutableStateOf(false) }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(outerSize)
            .clip(CircleShape)
            .background(ringBrush)
            .padding(ringWidth)
    ) {
        val innerMod = Modifier
            .fillMaxSize()
            .clip(CircleShape)
            .let { m -> if (borderBgColor != null) m.border(1.5.dp, borderBgColor, CircleShape) else m }

        when {
            league == null || slug == "live" -> {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = innerMod.background(
                        Brush.radialGradient(listOf(Color(0xFFEF4444), Color(0xFF991B1B)))
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Whatshot,
                        contentDescription = league?.displayName ?: "Nổi bật",
                        tint = Color.White,
                        modifier = Modifier.size((outerSize * 0.46f).coerceAtLeast(11.dp))
                    )
                }
            }
            logoUrl.isNotBlank() && !loadFailed -> {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = innerMod.background(
                        Brush.linearGradient(listOf(Color(0xFFFFFFFF), Color(0xFFEEF2F7)))
                    )
                ) {
                    AsyncImage(
                        model = ImageRequest.Builder(ctx)
                            .data(logoUrl)
                            .crossfade(true)
                            .build(),
                        contentDescription = league.displayName,
                        contentScale = ContentScale.Fit,
                        onError = { loadFailed = true },
                        onSuccess = { loadFailed = false },
                        modifier = Modifier
                            .fillMaxSize()
                            .padding((outerSize * 0.14f).coerceAtLeast(2.dp))
                    )
                }
            }
            else -> {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = innerMod.background(footballLeagueFallbackBg(slug))
                ) {
                    Text(
                        text = league.badge,
                        color = if (slug == "aff.championship") Color(0xFFFEF08A) else Color.White,
                        fontSize = (outerSize.value * 0.20f).coerceIn(7f, 11f).sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}
