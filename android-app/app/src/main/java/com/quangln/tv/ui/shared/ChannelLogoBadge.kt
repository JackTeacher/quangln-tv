package com.quangln.tv.ui.shared

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import coil.size.Scale
import com.quangln.tv.core.data.Channel
import com.quangln.tv.ui.theme.LocalQuanglnColors

@Composable
fun ChannelLogoBadge(
    channel: Channel,
    modifier: Modifier = Modifier,
    width: Dp = 54.dp,
    height: Dp = 38.dp,
    cornerRadius: Dp = 10.dp,
    showFrame: Boolean = true
) {
    val colors = LocalQuanglnColors.current
    val context = LocalContext.current
    val fallbackColor = remember(channel.color) {
        runCatching { Color(android.graphics.Color.parseColor(channel.color)) }
            .getOrDefault(colors.accentSecondary)
    }

    val shape = RoundedCornerShape(cornerRadius)
    val logoUrl = channel.logo.trim()

    if (logoUrl.isNotEmpty()) {
        val hPad = if (showFrame) (width.value * 0.11f).coerceIn(4f, 10f).dp else (width.value * 0.08f).coerceIn(3f, 7f).dp
        val vPad = if (showFrame) (height.value * 0.12f).coerceIn(3f, 8f).dp else (height.value * 0.12f).coerceIn(3f, 7f).dp
        val imageContent: @Composable () -> Unit = {
            val request = remember(logoUrl, context) {
                ImageRequest.Builder(context)
                    .data(logoUrl)
                    .size(360, 220)
                    .scale(Scale.FIT)
                    .crossfade(true)
                    .build()
            }
            SubcomposeAsyncImage(
                model = request,
                contentDescription = channel.name,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = hPad, vertical = vPad),
                loading = {
                    ShimmerBox(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = hPad, vertical = vPad),
                        cornerRadius = cornerRadius
                    )
                },
                error = {
                    ChannelMonogramBox(channel.displayShort, fallbackColor, height)
                }
            )
        }

        if (showFrame) {
            Surface(
                modifier = modifier.size(width = width, height = height),
                shape = shape,
                color = colors.logoTileBg,
                border = BorderStroke(1.dp, colors.borderSubtle)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(
                                listOf(colors.logoTileBg, colors.logoTileBg.copy(alpha = 0.85f))
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    imageContent()
                    if (channel.ageBadgeLabel.isNotEmpty()) {
                        AgeRatingBadgeOverlay(label = channel.ageBadgeLabel, isAdult18 = channel.isAdult18Plus)
                    }
                }
            }
        } else {
            Box(
                modifier = modifier
                    .size(width = width, height = height)
                    .clip(shape),
                contentAlignment = Alignment.Center
            ) {
                imageContent()
                if (channel.ageBadgeLabel.isNotEmpty()) {
                    AgeRatingBadgeOverlay(label = channel.ageBadgeLabel, isAdult18 = channel.isAdult18Plus)
                }
            }
        }
    } else {
        Box(
            modifier = modifier
                .size(width = width, height = height)
                .clip(shape)
                .border(1.dp, Color(0x38FFFFFF), shape)
        ) {
            ChannelMonogramBox(channel.displayShort, fallbackColor, height)
            if (channel.ageBadgeLabel.isNotEmpty()) {
                AgeRatingBadgeOverlay(label = channel.ageBadgeLabel, isAdult18 = channel.isAdult18Plus)
            }
        }
    }
}

@Composable
private fun BoxScope.AgeRatingBadgeOverlay(label: String, isAdult18: Boolean) {
    Box(
        modifier = Modifier
            .align(Alignment.TopEnd)
            .padding(2.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(if (isAdult18) Color(0xF0E11D48) else Color(0xE6DC2626))
            .padding(horizontal = 3.5.dp, vertical = 0.5.dp)
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = 7.5.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun ChannelMonogramBox(
    shortLabel: String,
    baseColor: Color,
    height: Dp
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    listOf(baseColor, baseColor.copy(alpha = 0.72f))
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        val fontSize = (height.value * 0.30f).coerceIn(8f, 15f).sp
        Text(
            text = shortLabel,
            color = Color.White,
            fontWeight = FontWeight.ExtraBold,
            fontSize = fontSize,
            maxLines = 1,
            softWrap = false,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun ChannelQualityBadge(
    quality: String,
    modifier: Modifier = Modifier
) {
    val colors = LocalQuanglnColors.current
    val is4k = quality.equals("4K", ignoreCase = true)
    Surface(
        modifier = modifier,
        color = if (is4k) colors.warning.copy(alpha = 0.20f) else colors.accent.copy(alpha = 0.15f),
        shape = RoundedCornerShape(5.dp)
    ) {
        Text(
            text = quality.ifBlank { "HD" },
            color = if (is4k) {
                if (colors.isDark) Color(0xFFFCD34D) else colors.warning
            } else {
                colors.accent
            },
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.5.dp)
        )
    }
}

@Composable
fun LivePulseDot(
    isLive: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = LocalQuanglnColors.current
    Box(
        modifier = modifier
            .size(8.dp)
            .clip(CircleShape)
            .background(if (isLive) colors.success else colors.warning)
    )
}

@Composable
fun EpgProgressBar(
    progress: Float,
    modifier: Modifier = Modifier
) {
    val colors = LocalQuanglnColors.current
    val clamped = progress.coerceIn(0.05f, 1f)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(3.dp)
            .clip(RoundedCornerShape(99.dp))
            .background(Color(0x2E94A3B8))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(clamped)
                .height(3.dp)
                .clip(RoundedCornerShape(99.dp))
                .background(
                    Brush.horizontalGradient(listOf(colors.accent, colors.accentSecondary))
                )
        )
    }
}
