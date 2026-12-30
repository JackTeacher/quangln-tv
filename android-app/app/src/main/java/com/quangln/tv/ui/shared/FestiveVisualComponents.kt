package com.quangln.tv.ui.shared

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quangln.tv.core.data.FestiveTheme
import com.quangln.tv.core.data.FestiveThemeResolver
import com.quangln.tv.ui.theme.LocalQuanglnColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private data class FestiveParticle(
    val xRatio: Float,
    val yOffset: Float,
    val sizeDp: Float,
    val speedCycles: Int,
    val swayAmp: Float,
    val swayPhase: Float,
    val alpha: Float,
    val variant: Int
)

private data class FireworkBurst(
    val cxRatio: Float,
    val cyRatio: Float,
    val maxRadiusRatio: Float,
    val startPhase: Float,
    val colorHex: Color,
    val rays: Int
)

private fun buildParticles(seed: Int, count: Int, maxSize: Float, speedRange: IntRange): List<FestiveParticle> {
    val rnd = Random(seed)
    return List(count) { i ->
        FestiveParticle(
            xRatio = rnd.nextFloat(),
            yOffset = rnd.nextFloat(),
            sizeDp = 1.6f + rnd.nextFloat() * maxSize,
            speedCycles = rnd.nextInt(speedRange.first, speedRange.last + 1),
            swayAmp = 10f + rnd.nextFloat() * 26f,
            swayPhase = rnd.nextFloat() * (2f * PI.toFloat()),
            alpha = 0.28f + rnd.nextFloat() * 0.56f,
            variant = i % 3
        )
    }
}

private fun buildFireworkBursts(): List<FireworkBurst> = listOf(
    FireworkBurst(0.18f, 0.14f, 0.13f, 0.00f, Color(0xFFFACC15), 14),
    FireworkBurst(0.82f, 0.17f, 0.14f, 0.25f, Color(0xFF38BDF8), 16),
    FireworkBurst(0.50f, 0.10f, 0.15f, 0.50f, Color(0xFFFB7185), 16),
    FireworkBurst(0.32f, 0.22f, 0.11f, 0.75f, Color(0xFFC084FC), 12)
)

internal fun festiveIconFor(theme: FestiveTheme): ImageVector = when (theme) {
    FestiveTheme.CHRISTMAS -> Icons.Rounded.AcUnit
    FestiveTheme.NEW_YEAR_2027 -> Icons.Rounded.AutoAwesome
    FestiveTheme.TET_2027 -> Icons.Rounded.Celebration
    else -> Icons.Rounded.Palette
}

/**
 * Zero-dependency, non-interactive animated ambient layer drawn behind/around UI chrome.
 * Touch events pass straight through because no pointer/clickable modifiers are attached.
 */
@Composable
fun FestiveAmbientOverlay(
    festiveTheme: FestiveTheme,
    modifier: Modifier = Modifier,
    isTv: Boolean = false
) {
    if (festiveTheme == FestiveTheme.NONE || festiveTheme == FestiveTheme.AUTO) return

    val transition = rememberInfiniteTransition(label = "festive_ambient")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 14000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "festive_phase"
    )

    val particles = remember(festiveTheme, isTv) {
        val count = when (festiveTheme) {
            FestiveTheme.CHRISTMAS -> if (isTv) 48 else 34
            FestiveTheme.TET_2027 -> if (isTv) 28 else 20
            FestiveTheme.NEW_YEAR_2027 -> if (isTv) 32 else 22
            else -> 0
        }
        when (festiveTheme) {
            FestiveTheme.CHRISTMAS -> buildParticles(20261225, count, 3.4f, 1..2)
            FestiveTheme.TET_2027 -> buildParticles(20270206, count, 4.4f, 1..2)
            else -> buildParticles(20270101, count, 2.2f, 1..3)
        }
    }
    val bursts = remember { buildFireworkBursts() }

    Canvas(modifier = modifier) {
        when (festiveTheme) {
            FestiveTheme.CHRISTMAS -> drawChristmasSnowAndLights(phase, particles)
            FestiveTheme.NEW_YEAR_2027 -> drawNewYearFireworks(phase, bursts, particles)
            FestiveTheme.TET_2027 -> drawTetBlossomsAndLanterns(phase, particles)
            else -> Unit
        }
    }
}

private fun DrawScope.drawChristmasSnowAndLights(
    phase: Float,
    particles: List<FestiveParticle>
) {
    val w = size.width
    val h = size.height
    if (w <= 0f || h <= 0f) return

    // Subtle top fairy light string
    val bulbColors = listOf(Color(0xFFEF4444), Color(0xFFFDE68A), Color(0xFF34D399), Color(0xFFF8FAFC))
    val bulbCount = 11
    val stepX = w / (bulbCount - 1).coerceAtLeast(1)
    for (i in 0 until bulbCount) {
        val bx = i * stepX
        val sag = sin((i.toFloat() / (bulbCount - 1).coerceAtLeast(1)) * PI).toFloat() * 16.dp.toPx()
        val by = 10.dp.toPx() + sag
        val twinkle = 0.50f + 0.50f * sin((phase * 2f * PI.toFloat() * 3f) + i * 1.1f)
        val c = bulbColors[i % bulbColors.size]
        drawCircle(color = c.copy(alpha = twinkle * 0.22f), radius = 12.dp.toPx(), center = Offset(bx, by))
        drawCircle(color = c.copy(alpha = 0.40f + twinkle * 0.55f), radius = 2.6.dp.toPx(), center = Offset(bx, by))
    }

    // Multi-depth drifting snowflakes and crystal stars
    particles.forEach { p ->
        val progress = (p.yOffset + phase * p.speedCycles) % 1f
        val y = progress * (h + 24.dp.toPx()) - 12.dp.toPx()
        val x = p.xRatio * w + sin(phase * 2f * PI.toFloat() * p.speedCycles + p.swayPhase) * p.swayAmp
        val r = p.sizeDp.dp.toPx()
        val center = Offset(x, y)
        if (p.variant == 0 && r >= 2.8.dp.toPx()) {
            // 6-point crystal snowflake
            val stroke = 1.dp.toPx()
            for (k in 0..2) {
                val ang = k * (PI.toFloat() / 3f) + phase * 2f * PI.toFloat()
                val dx = cos(ang) * r * 1.35f
                val dy = sin(ang) * r * 1.35f
                drawLine(
                    color = Color.White.copy(alpha = p.alpha * 0.72f),
                    start = Offset(x - dx, y - dy),
                    end = Offset(x + dx, y + dy),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round
                )
            }
        } else {
            drawCircle(
                color = Color.White.copy(alpha = p.alpha * 0.62f),
                radius = r,
                center = center
            )
        }
    }
}

private fun DrawScope.drawNewYearFireworks(
    phase: Float,
    bursts: List<FireworkBurst>,
    sparks: List<FestiveParticle>
) {
    val w = size.width
    val h = size.height
    if (w <= 0f || h <= 0f) return

    // Rising golden champagne stardust
    sparks.forEach { p ->
        val progress = (p.yOffset + phase * p.speedCycles) % 1f
        val y = h - progress * h
        val x = p.xRatio * w + sin(phase * 2f * PI.toFloat() + p.swayPhase) * (p.swayAmp * 0.55f)
        val twinkle = 0.45f + 0.55f * sin(phase * 2f * PI.toFloat() * 4f + p.swayPhase)
        val c = if (p.variant == 0) Color(0xFFFACC15) else Color(0xFF38BDF8)
        drawCircle(
            color = c.copy(alpha = p.alpha * twinkle * 0.48f),
            radius = p.sizeDp.dp.toPx(),
            center = Offset(x, y)
        )
    }

    // 4 staggered upper-sky firework bursts
    bursts.forEach { burst ->
        val local = (phase - burst.startPhase + 1f) % 1f
        val cycle = (local * 2.5f)
        if (cycle <= 1f) {
            val ease = 1f - (1f - cycle) * (1f - cycle)
            val fade = (1f - cycle).coerceIn(0f, 1f)
            val cx = burst.cxRatio * w
            val cy = burst.cyRatio * h
            val maxR = burst.maxRadiusRatio * minOf(w, h)
            val rInner = maxR * (ease * 0.35f)
            val rOuter = maxR * ease
            val alpha = fade * 0.52f

            drawCircle(
                color = burst.colorHex.copy(alpha = alpha * 0.32f),
                radius = rOuter * 0.55f,
                center = Offset(cx, cy)
            )
            for (k in 0 until burst.rays) {
                val ang = k * (2f * PI.toFloat() / burst.rays)
                val sx = cx + cos(ang) * rInner
                val sy = cy + sin(ang) * rInner
                val ex = cx + cos(ang) * rOuter
                val ey = cy + sin(ang) * rOuter + cycle * cycle * 12.dp.toPx()
                drawLine(
                    color = burst.colorHex.copy(alpha = alpha),
                    start = Offset(sx, sy),
                    end = Offset(ex, ey),
                    strokeWidth = 1.8.dp.toPx(),
                    cap = StrokeCap.Round
                )
                drawCircle(
                    color = Color.White.copy(alpha = alpha * 0.9f),
                    radius = 1.9.dp.toPx(),
                    center = Offset(ex, ey)
                )
            }
        }
    }
}

private fun DrawScope.drawTetBlossomsAndLanterns(
    phase: Float,
    petals: List<FestiveParticle>
) {
    val w = size.width
    val h = size.height
    if (w <= 0f || h <= 0f) return

    // Subtle hanging traditional red-gold lanterns in top corners
    val swayLeft = sin(phase * 2f * PI.toFloat() * 2f) * 5f
    val swayRight = -sin(phase * 2f * PI.toFloat() * 2f + 0.6f) * 5f
    drawMiniLantern(Offset(w * 0.08f, 0f), swayLeft, scale = 0.92f)
    drawMiniLantern(Offset(w * 0.92f, 0f), swayRight, scale = 0.92f)

    // Drifting 5-petal Hoa Mai (yellow) & Hoa Đào (pink) blossoms
    petals.forEach { p ->
        val progress = (p.yOffset + phase * p.speedCycles) % 1f
        val y = progress * (h + 24.dp.toPx()) - 12.dp.toPx()
        val x = p.xRatio * w + sin(phase * 2f * PI.toFloat() * p.speedCycles + p.swayPhase) * p.swayAmp
        val r = p.sizeDp.dp.toPx()
        val isMai = p.variant != 2
        val petalColor = if (isMai) Color(0xFFFBBF24) else Color(0xFFFDA4AF)
        val centerColor = if (isMai) Color(0xFFF97316) else Color(0xFFF43F5E)
        val spin = (phase * 360f * p.speedCycles) + p.swayPhase * 57f

        rotate(degrees = spin, pivot = Offset(x, y)) {
            if (p.variant == 0) {
                for (k in 0 until 5) {
                    val ang = k * (2f * PI.toFloat() / 5f)
                    val px = x + cos(ang) * r * 0.72f
                    val py = y + sin(ang) * r * 0.72f
                    drawCircle(
                        color = petalColor.copy(alpha = p.alpha * 0.65f),
                        radius = r * 0.50f,
                        center = Offset(px, py)
                    )
                }
                drawCircle(
                    color = centerColor.copy(alpha = p.alpha * 0.78f),
                    radius = r * 0.28f,
                    center = Offset(x, y)
                )
            } else {
                drawOval(
                    color = petalColor.copy(alpha = p.alpha * 0.58f),
                    topLeft = Offset(x - r * 0.85f, y - r * 0.45f),
                    size = Size(r * 1.7f, r * 0.9f)
                )
            }
        }
    }
}

private fun DrawScope.drawMiniLantern(anchor: Offset, swayDeg: Float, scale: Float) {
    val cordLen = 14.dp.toPx() * scale
    val lw = 18.dp.toPx() * scale
    val lh = 22.dp.toPx() * scale
    rotate(degrees = swayDeg, pivot = anchor) {
        drawLine(
            color = Color(0xFFFBBF24).copy(alpha = 0.52f),
            start = anchor,
            end = Offset(anchor.x, anchor.y + cordLen),
            strokeWidth = 1.4.dp.toPx()
        )
        val bodyTop = anchor.y + cordLen
        drawCircle(
            color = Color(0xFFFBBF24).copy(alpha = 0.14f),
            radius = lw * 1.25f,
            center = Offset(anchor.x, bodyTop + lh * 0.5f)
        )
        drawRoundRect(
            color = Color(0xFFDC2626).copy(alpha = 0.55f),
            topLeft = Offset(anchor.x - lw / 2f, bodyTop),
            size = Size(lw, lh),
            cornerRadius = CornerRadius(lw * 0.46f, lh * 0.46f)
        )
        drawRect(
            color = Color(0xFFFBBF24).copy(alpha = 0.65f),
            topLeft = Offset(anchor.x - lw * 0.30f, bodyTop - 2.dp.toPx()),
            size = Size(lw * 0.60f, 3.dp.toPx())
        )
        drawRect(
            color = Color(0xFFFBBF24).copy(alpha = 0.65f),
            topLeft = Offset(anchor.x - lw * 0.28f, bodyTop + lh - 1.dp.toPx()),
            size = Size(lw * 0.56f, 2.5.dp.toPx())
        )
        drawLine(
            color = Color(0xFFFBBF24).copy(alpha = 0.60f),
            start = Offset(anchor.x, bodyTop + lh + 1.dp.toPx()),
            end = Offset(anchor.x, bodyTop + lh + 10.dp.toPx()),
            strokeWidth = 1.5.dp.toPx(),
            cap = StrokeCap.Round
        )
    }
}

@Composable
fun FestiveHeaderBadge(
    festiveTheme: FestiveTheme,
    modifier: Modifier = Modifier
) {
    if (festiveTheme == FestiveTheme.NONE || festiveTheme == FestiveTheme.AUTO) return
    val colors = LocalQuanglnColors.current
    val badgeBg = when (festiveTheme) {
        FestiveTheme.NEW_YEAR_2027 -> Color(0xFFFACC15).copy(alpha = 0.18f)
        FestiveTheme.TET_2027 -> Color(0xFFDC2626).copy(alpha = 0.30f)
        FestiveTheme.CHRISTMAS -> Color(0xFFEF4444).copy(alpha = 0.24f)
        else -> colors.accent.copy(alpha = 0.18f)
    }
    val badgeTint = when (festiveTheme) {
        FestiveTheme.NEW_YEAR_2027 -> if (colors.isDark) Color(0xFFFACC15) else Color(0xFFA16207)
        FestiveTheme.TET_2027 -> if (colors.isDark) Color(0xFFFBBF24) else Color(0xFFB91C1C)
        FestiveTheme.CHRISTMAS -> if (colors.isDark) Color(0xFFFDE68A) else Color(0xFFB91C1C)
        else -> colors.accent
    }
    Surface(
        color = badgeBg,
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(1.dp, badgeTint.copy(alpha = 0.55f)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                imageVector = festiveIconFor(festiveTheme),
                contentDescription = festiveTheme.label,
                tint = badgeTint,
                modifier = Modifier.size(11.dp)
            )
            Text(
                text = festiveTheme.badgeText,
                color = badgeTint,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
fun FestiveHeroBannerCard(
    festiveTheme: FestiveTheme,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    onChangeTheme: (() -> Unit)? = null
) {
    if (festiveTheme == FestiveTheme.NONE || festiveTheme == FestiveTheme.AUTO) return
    val colors = LocalQuanglnColors.current
    val title = remember(festiveTheme) { FestiveThemeResolver.bannerTitle(festiveTheme) }
    val subtitle = remember(festiveTheme) { FestiveThemeResolver.bannerSubtitleToday(festiveTheme) }

    val bgBrush = when (festiveTheme) {
        FestiveTheme.NEW_YEAR_2027 -> Brush.horizontalGradient(
            listOf(Color(0xFF0E1736), Color(0xFF1D244B), Color(0xFF10223E))
        )
        FestiveTheme.TET_2027 -> Brush.horizontalGradient(
            listOf(Color(0xFF5A0F14), Color(0xFF7A151B), Color(0xFF470C12))
        )
        FestiveTheme.CHRISTMAS -> Brush.horizontalGradient(
            listOf(Color(0xFF0A2A20), Color(0xFF123F30), Color(0xFF2B181A))
        )
        else -> Brush.horizontalGradient(listOf(colors.surface900, colors.surface800))
    }
    val highlight = when (festiveTheme) {
        FestiveTheme.NEW_YEAR_2027 -> Color(0xFFFACC15)
        FestiveTheme.TET_2027 -> Color(0xFFFBBF24)
        FestiveTheme.CHRISTMAS -> Color(0xFFFDE68A)
        else -> colors.accent
    }

    Surface(
        color = Color.Transparent,
        shape = RoundedCornerShape(if (compact) 14.dp else 18.dp),
        border = BorderStroke(1.dp, highlight.copy(alpha = 0.50f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(bgBrush)
                .height(if (compact) 68.dp else 82.dp)
        ) {
            FestiveBannerMiniScene(
                festiveTheme = festiveTheme,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .size(width = 136.dp, height = if (compact) 68.dp else 82.dp)
            )

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(if (compact) 36.dp else 42.dp)
                        .background(highlight.copy(alpha = 0.20f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = festiveIconFor(festiveTheme),
                        contentDescription = null,
                        tint = highlight,
                        modifier = Modifier.size(if (compact) 20.dp else 22.dp)
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = title,
                        color = highlight,
                        fontSize = if (compact) 13.5.sp else 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        color = Color.White.copy(alpha = 0.90f),
                        fontSize = if (compact) 11.sp else 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (onChangeTheme != null) {
                    Surface(
                        onClick = onChangeTheme,
                        color = Color.Black.copy(alpha = 0.36f),
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, highlight.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = "Đổi",
                            color = highlight,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FestiveBannerMiniScene(
    festiveTheme: FestiveTheme,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        when (festiveTheme) {
            FestiveTheme.CHRISTMAS -> {
                // Stylized pine tree + golden star + ornaments on the right
                val cx = w * 0.72f
                val treeColor = Color(0xFF10B981).copy(alpha = 0.45f)
                val tier1 = Path().apply {
                    moveTo(cx, h * 0.16f)
                    lineTo(cx - 18.dp.toPx(), h * 0.46f)
                    lineTo(cx + 18.dp.toPx(), h * 0.46f)
                    close()
                }
                val tier2 = Path().apply {
                    moveTo(cx, h * 0.36f)
                    lineTo(cx - 26.dp.toPx(), h * 0.78f)
                    lineTo(cx + 26.dp.toPx(), h * 0.78f)
                    close()
                }
                drawPath(tier2, treeColor)
                drawPath(tier1, treeColor.copy(alpha = 0.60f))
                drawRect(
                    color = Color(0xFF78350F).copy(alpha = 0.65f),
                    topLeft = Offset(cx - 4.dp.toPx(), h * 0.78f),
                    size = Size(8.dp.toPx(), h * 0.16f)
                )
                drawCircle(Color(0xFFFACC15).copy(alpha = 0.90f), 4.5.dp.toPx(), Offset(cx, h * 0.14f))
                drawCircle(Color(0xFFEF4444).copy(alpha = 0.85f), 2.8.dp.toPx(), Offset(cx - 9.dp.toPx(), h * 0.56f))
                drawCircle(Color(0xFFFDE68A).copy(alpha = 0.85f), 2.4.dp.toPx(), Offset(cx + 10.dp.toPx(), h * 0.62f))
                drawCircle(Color(0xFF38BDF8).copy(alpha = 0.85f), 2.2.dp.toPx(), Offset(cx + 4.dp.toPx(), h * 0.40f))
                drawCircle(Color.White.copy(alpha = 0.55f), 2.2.dp.toPx(), Offset(w * 0.28f, h * 0.28f))
                drawCircle(Color.White.copy(alpha = 0.45f), 1.6.dp.toPx(), Offset(w * 0.42f, h * 0.70f))
            }
            FestiveTheme.NEW_YEAR_2027 -> {
                // Dual celebratory burst rings + golden dots
                val c1 = Offset(w * 0.74f, h * 0.42f)
                val c2 = Offset(w * 0.42f, h * 0.30f)
                for (k in 0 until 12) {
                    val ang = k * (2f * PI.toFloat() / 12f)
                    drawLine(
                        color = Color(0xFFFACC15).copy(alpha = 0.55f),
                        start = Offset(c1.x + cos(ang) * 7.dp.toPx(), c1.y + sin(ang) * 7.dp.toPx()),
                        end = Offset(c1.x + cos(ang) * 24.dp.toPx(), c1.y + sin(ang) * 24.dp.toPx()),
                        strokeWidth = 1.6.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
                for (k in 0 until 8) {
                    val ang = k * (2f * PI.toFloat() / 8f)
                    drawLine(
                        color = Color(0xFF38BDF8).copy(alpha = 0.50f),
                        start = Offset(c2.x + cos(ang) * 4.dp.toPx(), c2.y + sin(ang) * 4.dp.toPx()),
                        end = Offset(c2.x + cos(ang) * 14.dp.toPx(), c2.y + sin(ang) * 14.dp.toPx()),
                        strokeWidth = 1.4.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
                drawCircle(Color(0xFFFB7185).copy(alpha = 0.65f), 2.5.dp.toPx(), Offset(w * 0.58f, h * 0.72f))
                drawCircle(Color(0xFFFACC15).copy(alpha = 0.75f), 2.0.dp.toPx(), Offset(w * 0.88f, h * 0.76f))
            }
            FestiveTheme.TET_2027 -> {
                // Stylized branch of Hoa Mai vàng & Hoa Đào hồng + lantern accent
                drawLine(
                    color = Color(0xFF92400E).copy(alpha = 0.65f),
                    start = Offset(w, h * 0.12f),
                    end = Offset(w * 0.34f, h * 0.78f),
                    strokeWidth = 2.6.dp.toPx(),
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = Color(0xFF92400E).copy(alpha = 0.55f),
                    start = Offset(w * 0.68f, h * 0.42f),
                    end = Offset(w * 0.56f, h * 0.18f),
                    strokeWidth = 1.8.dp.toPx(),
                    cap = StrokeCap.Round
                )
                val blossoms = listOf(
                    Triple(Offset(w * 0.56f, h * 0.22f), 5.5.dp.toPx(), Color(0xFFFBBF24)),
                    Triple(Offset(w * 0.76f, h * 0.34f), 6.0.dp.toPx(), Color(0xFFFDA4AF)),
                    Triple(Offset(w * 0.48f, h * 0.64f), 5.0.dp.toPx(), Color(0xFFFBBF24)),
                    Triple(Offset(w * 0.86f, h * 0.58f), 4.5.dp.toPx(), Color(0xFFFBBF24))
                )
                blossoms.forEach { (center, rad, col) ->
                    for (k in 0 until 5) {
                        val ang = k * (2f * PI.toFloat() / 5f)
                        drawCircle(
                            color = col.copy(alpha = 0.78f),
                            radius = rad * 0.48f,
                            center = Offset(center.x + cos(ang) * rad * 0.68f, center.y + sin(ang) * rad * 0.68f)
                        )
                    }
                    drawCircle(Color(0xFFDC2626).copy(alpha = 0.80f), rad * 0.25f, center)
                }
            }
            else -> Unit
        }
    }
}
