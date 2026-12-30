package com.quangln.tv.ui.shared

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.rememberLottieComposition
import com.quangln.tv.R
import com.quangln.tv.core.data.FestiveTheme
import com.quangln.tv.core.data.FestiveThemeResolver
import com.quangln.tv.ui.theme.LocalQuanglnColors
import kotlinx.coroutines.delay
import nl.dionsegijn.konfetti.compose.KonfettiView
import nl.dionsegijn.konfetti.core.Party
import nl.dionsegijn.konfetti.core.Position
import nl.dionsegijn.konfetti.core.emitter.Emitter
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.PI
import kotlin.math.sin

internal fun festiveIconFor(theme: FestiveTheme): ImageVector = when (theme) {
    FestiveTheme.CHRISTMAS -> Icons.Rounded.AcUnit
    FestiveTheme.NEW_YEAR_2027 -> Icons.Rounded.AutoAwesome
    FestiveTheme.TET_2027 -> Icons.Rounded.Celebration
    else -> Icons.Rounded.Palette
}

internal fun festiveStageDrawable(theme: FestiveTheme): Int = when (theme) {
    FestiveTheme.NEW_YEAR_2027 -> R.drawable.festive_stage_newyear_2027
    FestiveTheme.TET_2027 -> R.drawable.festive_stage_tet_2027
    FestiveTheme.CHRISTMAS -> R.drawable.festive_stage_christmas
    else -> R.drawable.festive_stage_newyear_2027
}

internal fun festiveLottieRaw(theme: FestiveTheme): Int = when (theme) {
    FestiveTheme.NEW_YEAR_2027 -> R.raw.festive_lottie_newyear
    FestiveTheme.TET_2027 -> R.raw.festive_lottie_tet
    FestiveTheme.CHRISTMAS -> R.raw.festive_lottie_christmas
    else -> R.raw.festive_lottie_newyear
}

/**
 * Legacy-compatible ambient wrapper that now delegates cleanly to Layer 0 AGSL/bokeh backdrop
 * so particles NEVER obscure foreground text, buttons, or the Android status bar.
 */
@Composable
fun FestiveAmbientOverlay(
    festiveTheme: FestiveTheme,
    modifier: Modifier = Modifier,
    isTv: Boolean = false
) {
    FestiveBackdropLayer(
        festiveTheme = festiveTheme,
        modifier = modifier,
        isTv = isTv
    )
}

/**
 * Delicate seasonal top canopy placed strictly BELOW statusBarsPadding() inside scrollable content,
 * completely eliminating lantern / fairy-light overlap with the system clock or battery icons.
 */
@Composable
fun FestiveTopCanopy(
    festiveTheme: FestiveTheme,
    modifier: Modifier = Modifier
) {
    if (festiveTheme == FestiveTheme.NONE || festiveTheme == FestiveTheme.AUTO) return
    val transition = rememberInfiniteTransition(label = "festive_canopy")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "canopy_phase"
    )
    val heightDp = when (festiveTheme) {
        FestiveTheme.TET_2027 -> 34.dp
        FestiveTheme.CHRISTMAS -> 28.dp
        else -> 22.dp
    }
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(heightDp)
    ) {
        when (festiveTheme) {
            FestiveTheme.TET_2027 -> drawTetCanopy(phase)
            FestiveTheme.CHRISTMAS -> drawChristmasCanopy(phase)
            FestiveTheme.NEW_YEAR_2027 -> drawNewYearCanopy(phase)
            else -> Unit
        }
    }
}

private fun DrawScope.drawTetCanopy(phase: Float) {
    val w = size.width
    val h = size.height
    val branch = Color(0xFFD97706).copy(alpha = 0.65f)
    val leftPath = Path().apply {
        moveTo(0f, 4.dp.toPx())
        quadraticTo(w * 0.18f, h * 0.50f, w * 0.34f, 6.dp.toPx())
    }
    val rightPath = Path().apply {
        moveTo(w, 4.dp.toPx())
        quadraticTo(w * 0.82f, h * 0.50f, w * 0.66f, 6.dp.toPx())
    }
    drawPath(leftPath, branch, style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round))
    drawPath(rightPath, branch, style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round))

    // Miniature blossoms along the branches
    val pts = listOf(
        Triple(w * 0.16f, 11.dp.toPx(), Color(0xFFFBBF24)),
        Triple(w * 0.24f, 12.dp.toPx(), Color(0xFFFDA4AF)),
        Triple(w * 0.31f, 8.dp.toPx(), Color(0xFFFBBF24)),
        Triple(w * 0.84f, 11.dp.toPx(), Color(0xFFFDA4AF)),
        Triple(w * 0.76f, 12.dp.toPx(), Color(0xFFFBBF24)),
        Triple(w * 0.69f, 8.dp.toPx(), Color(0xFFFDA4AF))
    )
    pts.forEach { (cx, cy, col) ->
        drawCircle(col.copy(alpha = 0.85f), 3.6.dp.toPx(), Offset(cx, cy))
        drawCircle(Color(0xFFDC2626), 1.3.dp.toPx(), Offset(cx, cy))
    }

    val swayL = sin(phase * 2f * PI.toFloat()) * 4.5f
    val swayR = -sin(phase * 2f * PI.toFloat() + 0.5f) * 4.5f
    drawMiniCanopyLantern(Offset(26.dp.toPx(), 0f), swayL)
    drawMiniCanopyLantern(Offset(w - 26.dp.toPx(), 0f), swayR)
}

private fun DrawScope.drawMiniCanopyLantern(anchor: Offset, swayDeg: Float) {
    val cord = 7.dp.toPx()
    val lw = 15.dp.toPx()
    val lh = 17.dp.toPx()
    rotate(degrees = swayDeg, pivot = anchor) {
        drawLine(Color(0xFFFBBF24), anchor, Offset(anchor.x, cord), strokeWidth = 1.2.dp.toPx())
        drawCircle(Color(0xFFFBBF24).copy(alpha = 0.16f), lw * 1.15f, Offset(anchor.x, cord + lh * 0.5f))
        drawRoundRect(
            color = Color(0xFFDC2626),
            topLeft = Offset(anchor.x - lw / 2f, cord),
            size = Size(lw, lh),
            cornerRadius = CornerRadius(lw * 0.45f, lh * 0.45f)
        )
        drawRoundRect(
            color = Color(0xFFFBBF24),
            topLeft = Offset(anchor.x - lw * 0.28f, cord - 1.5.dp.toPx()),
            size = Size(lw * 0.56f, 2.5.dp.toPx()),
            cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx())
        )
        drawRoundRect(
            color = Color(0xFFFBBF24),
            topLeft = Offset(anchor.x - lw * 0.25f, cord + lh - 1.dp.toPx()),
            size = Size(lw * 0.50f, 2.2.dp.toPx()),
            cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx())
        )
        drawLine(
            Color(0xFFFBBF24),
            Offset(anchor.x, cord + lh + 1.dp.toPx()),
            Offset(anchor.x, cord + lh + 7.dp.toPx()),
            strokeWidth = 1.4.dp.toPx(),
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawChristmasCanopy(phase: Float) {
    val w = size.width
    val h = size.height
    val wire = Path().apply {
        moveTo(0f, 5.dp.toPx())
        quadraticTo(w * 0.25f, h * 0.90f, w * 0.50f, 7.dp.toPx())
        quadraticTo(w * 0.75f, h * 0.90f, w, 5.dp.toPx())
    }
    drawPath(wire, Color(0xFF34D399).copy(alpha = 0.65f), style = Stroke(width = 1.4.dp.toPx()))
    val palette = listOf(Color(0xFFEF4444), Color(0xFFFDE68A), Color(0xFF34D399), Color(0xFFFFFFFF))
    val n = 9
    for (i in 0 until n) {
        val t = i.toFloat() / (n - 1).coerceAtLeast(1)
        val x = w * (0.06f + t * 0.88f)
        val seg = if (t < 0.5f) t * 2f else (t - 0.5f) * 2f
        val y = 6.dp.toPx() + sin(seg * PI).toFloat() * (h * 0.42f)
        val twinkle = 0.55f + 0.45f * sin(phase * 2f * PI.toFloat() * 2f + i * 0.9f)
        val col = palette[i % palette.size]
        drawCircle(col.copy(alpha = twinkle * 0.26f), 8.5.dp.toPx(), Offset(x, y))
        drawCircle(col.copy(alpha = 0.55f + twinkle * 0.45f), 2.8.dp.toPx(), Offset(x, y))
    }
}

private fun DrawScope.drawNewYearCanopy(phase: Float) {
    val w = size.width
    val h = size.height
    val arch = Path().apply {
        moveTo(w * 0.04f, h * 0.75f)
        quadraticTo(w * 0.5f, 2.dp.toPx(), w * 0.96f, h * 0.75f)
    }
    drawPath(
        arch,
        Brush.horizontalGradient(
            listOf(Color.Transparent, Color(0xFFFACC15).copy(alpha = 0.7f), Color.White, Color(0xFF38BDF8).copy(alpha = 0.7f), Color.Transparent)
        ),
        style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round)
    )
    val twinkle = 0.55f + 0.45f * sin(phase * 2f * PI.toFloat() * 2f)
    drawCircle(Color(0xFFFACC15).copy(alpha = twinkle * 0.30f), 7.dp.toPx(), Offset(w * 0.5f, 6.dp.toPx()))
    drawCircle(Color.White.copy(alpha = 0.75f + twinkle * 0.25f), 2.5.dp.toPx(), Offset(w * 0.5f, 6.dp.toPx()))
}

/**
 * Interactive 3D physics celebration bursts powered by Konfetti Compose 2.0.5.
 */
@Composable
fun FestiveKonfettiOverlay(
    festiveTheme: FestiveTheme,
    burstToken: Int,
    modifier: Modifier = Modifier
) {
    if (burstToken <= 0 || festiveTheme == FestiveTheme.NONE || festiveTheme == FestiveTheme.AUTO) return
    val parties = remember(festiveTheme, burstToken) {
        when (festiveTheme) {
            FestiveTheme.NEW_YEAR_2027 -> listOf(
                Party(
                    speed = 4f,
                    maxSpeed = 24f,
                    damping = 0.90f,
                    spread = 360,
                    colors = listOf(0xFACC15, 0x38BDF8, 0xFFFFFF, 0xFB7185),
                    emitter = Emitter(duration = 280, TimeUnit.MILLISECONDS).max(46),
                    position = Position.Relative(0.28, 0.22)
                ),
                Party(
                    speed = 4f,
                    maxSpeed = 24f,
                    damping = 0.90f,
                    spread = 360,
                    colors = listOf(0x38BDF8, 0xFACC15, 0xC084FC, 0xFFFFFF),
                    emitter = Emitter(duration = 320, TimeUnit.MILLISECONDS).max(46),
                    position = Position.Relative(0.72, 0.26)
                )
            )
            FestiveTheme.TET_2027 -> listOf(
                Party(
                    speed = 2f,
                    maxSpeed = 16f,
                    damping = 0.92f,
                    spread = 110,
                    angle = 270,
                    colors = listOf(0xFBBF24, 0xDC2626, 0xFDA4AF, 0xFEF08A),
                    emitter = Emitter(duration = 450, TimeUnit.MILLISECONDS).max(60),
                    position = Position.Relative(0.5, 0.16)
                )
            )
            FestiveTheme.CHRISTMAS -> listOf(
                Party(
                    speed = 0f,
                    maxSpeed = 8f,
                    damping = 0.95f,
                    spread = 140,
                    angle = 90,
                    colors = listOf(0xFFFFFF, 0xBAE6FD, 0xFDE68A, 0x34D399),
                    emitter = Emitter(duration = 800, TimeUnit.MILLISECONDS).max(65),
                    position = Position.Relative(0.5, 0.0)
                )
            )
            else -> emptyList()
        }
    }
    if (parties.isNotEmpty()) {
        KonfettiView(
            modifier = modifier.fillMaxSize(),
            parties = parties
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
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                imageVector = festiveIconFor(festiveTheme),
                contentDescription = festiveTheme.label,
                tint = badgeTint,
                modifier = Modifier.size(10.dp)
            )
            Text(
                text = festiveTheme.badgeText,
                color = badgeTint,
                fontSize = 9.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

/**
 * Full-bleed editorial festive stage card combining bespoke Nano Banana artwork,
 * Lottie vector motion, metallic shimmer sweep, Playfair Display typography,
 * live 4-cell countdown clock, and haptic interactive CTA.
 */
@Composable
fun FestiveEditorialStageCard(
    festiveTheme: FestiveTheme,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    onTriggerCelebration: () -> Unit = {},
    onChangeTheme: (() -> Unit)? = null
) {
    if (festiveTheme == FestiveTheme.NONE || festiveTheme == FestiveTheme.AUTO) return
    val haptics = LocalHapticFeedback.current
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(festiveTheme) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(1_000L)
        }
    }
    val countdown = remember(festiveTheme, nowMs / 1000L) {
        FestiveThemeResolver.computeCountdown(festiveTheme, nowMs)
    }
    val lottieComposition by rememberLottieComposition(
        LottieCompositionSpec.RawRes(festiveLottieRaw(festiveTheme))
    )

    val highlight = when (festiveTheme) {
        FestiveTheme.NEW_YEAR_2027 -> Color(0xFFFACC15)
        FestiveTheme.TET_2027 -> Color(0xFFFBBF24)
        FestiveTheme.CHRISTMAS -> Color(0xFFFDE68A)
        else -> Color.White
    }
    val ctaBg = when (festiveTheme) {
        FestiveTheme.CHRISTMAS -> Color(0xFFEF4444)
        FestiveTheme.TET_2027 -> Color(0xFFFBBF24)
        else -> Color(0xFFFACC15)
    }
    val ctaText = if (festiveTheme == FestiveTheme.CHRISTMAS) Color.White else Color(0xFF1F0A0C)
    val scrimStart = when (festiveTheme) {
        FestiveTheme.TET_2027 -> Color(0xE642070C)
        FestiveTheme.CHRISTMAS -> Color(0xE605211A)
        else -> Color(0xE6070B1E)
    }
    val scrimMid = scrimStart.copy(alpha = 0.68f)

    Surface(
        color = Color.Transparent,
        shape = RoundedCornerShape(if (compact) 16.dp else 20.dp),
        border = BorderStroke(1.dp, highlight.copy(alpha = 0.50f)),
        shadowElevation = 6.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (compact) 108.dp else 158.dp)
        ) {
            Image(
                painter = painterResource(festiveStageDrawable(festiveTheme)),
                contentDescription = festiveTheme.label,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            0f to scrimStart,
                            0.55f to scrimMid,
                            1f to Color(0x28000000)
                        )
                    )
            )
            if (lottieComposition != null) {
                LottieAnimation(
                    composition = lottieComposition,
                    iterations = LottieConstants.IterateForever,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = if (compact) 12.dp else 10.dp)
                        .size(if (compact) 46.dp else 56.dp)
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp, vertical = if (compact) 10.dp else 12.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.36f),
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, highlight.copy(alpha = 0.38f))
                    ) {
                        Text(
                            text = FestiveThemeResolver.stageTag(festiveTheme),
                            color = highlight,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.5.sp,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.5.dp)
                        )
                    }
                    if (onChangeTheme != null) {
                        Surface(
                            onClick = onChangeTheme,
                            color = Color.Black.copy(alpha = 0.44f),
                            shape = CircleShape,
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.30f)),
                            modifier = Modifier.size(28.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.SwapHoriz,
                                    contentDescription = "Đổi giao diện lễ hội",
                                    tint = Color.White,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = FestiveThemeResolver.shortBannerTitle(festiveTheme),
                        fontFamily = FestiveDisplayFontFamily,
                        color = Color.White,
                        fontSize = if (compact) 16.sp else 19.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = FestiveThemeResolver.shortBannerSubtitle(festiveTheme),
                        color = Color.White.copy(alpha = 0.88f),
                        fontSize = if (compact) 11.sp else 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FestiveCountdownRow(countdown = countdown, compact = compact)
                    Surface(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onTriggerCelebration()
                        },
                        color = ctaBg,
                        shape = RoundedCornerShape(10.dp),
                        shadowElevation = 2.dp
                    ) {
                        Text(
                            text = FestiveThemeResolver.actionShortLabel(festiveTheme),
                            color = ctaText,
                            fontSize = if (compact) 10.5.sp else 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FestiveCountdownRow(
    countdown: FestiveThemeResolver.FestiveCountdown,
    compact: Boolean
) {
    if (countdown.isHolidayNow) {
        Surface(
            color = Color.Black.copy(alpha = 0.40f),
            shape = RoundedCornerShape(9.dp),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f))
        ) {
            Text(
                text = countdown.holidayLabel,
                color = Color.White,
                fontSize = if (compact) 10.sp else 10.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
        return
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        CountdownFlipCell(countdown.days, "NGÀY", compact)
        Text(":", color = Color.White.copy(alpha = 0.55f), fontWeight = FontWeight.Bold, fontSize = 11.sp)
        CountdownFlipCell(countdown.hours, "GIỜ", compact)
        Text(":", color = Color.White.copy(alpha = 0.55f), fontWeight = FontWeight.Bold, fontSize = 11.sp)
        CountdownFlipCell(countdown.minutes, "PHÚT", compact)
        Text(":", color = Color.White.copy(alpha = 0.55f), fontWeight = FontWeight.Bold, fontSize = 11.sp)
        CountdownFlipCell(countdown.seconds, "GIÂY", compact)
    }
}

@Composable
private fun CountdownFlipCell(value: Int, unit: String, compact: Boolean) {
    Surface(
        color = Color.Black.copy(alpha = 0.46f),
        shape = RoundedCornerShape(7.dp),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
        modifier = Modifier.widthIn(min = if (compact) 31.dp else 36.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
        ) {
            Text(
                text = String.format(Locale.US, "%02d", value.coerceAtLeast(0)),
                color = Color.White,
                fontSize = if (compact) 10.5.sp else 11.5.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1
            )
            Text(
                text = unit,
                color = Color.White.copy(alpha = 0.68f),
                fontSize = 7.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}

/**
 * Interactive Vietnamese red-and-gold lucky envelope dialog for Tết Cổ Truyền 2027 (Đinh Mùi).
 */
@Composable
fun FestiveTetLuckyEnvelopeDialog(
    wish: FestiveThemeResolver.TetLuckyWish,
    onDrawAnother: () -> Unit,
    onDismiss: () -> Unit
) {
    val lottieComp by rememberLottieComposition(
        LottieCompositionSpec.RawRes(R.raw.festive_lottie_tet)
    )
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = Color.Transparent,
            shape = RoundedCornerShape(26.dp),
            border = BorderStroke(2.dp, Color(0xFFFBBF24)),
            shadowElevation = 18.dp,
            modifier = Modifier
                .fillMaxWidth(0.86f)
                .widthIn(max = 360.dp)
        ) {
            Column(
                modifier = Modifier
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFF991B1B), Color(0xFF7F1D1D), Color(0xFF450A0A))
                        )
                    )
                    .padding(horizontal = 20.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (lottieComp != null) {
                        LottieAnimation(
                            composition = lottieComp,
                            iterations = LottieConstants.IterateForever,
                            modifier = Modifier.size(84.dp)
                        )
                    }
                    Surface(
                        color = Color(0xFFFBBF24),
                        shape = CircleShape,
                        border = BorderStroke(2.dp, Color(0xFFFEF08A)),
                        modifier = Modifier.size(54.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = wish.badge,
                                fontFamily = FestiveDisplayFontFamily,
                                color = Color(0xFF7F1D1D),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1
                            )
                        }
                    }
                }
                Text(
                    text = "LÌ XÌ XUÂN ĐINH MÙI 2027",
                    color = Color(0xFFFDE68A),
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.sp
                )
                Text(
                    text = wish.title,
                    fontFamily = FestiveDisplayFontFamily,
                    color = Color.White,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = wish.message,
                    color = Color(0xFFFEE2E2),
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDrawAnother,
                        border = BorderStroke(1.dp, Color(0xFFFBBF24)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Rút quẻ khác", color = Color(0xFFFDE68A), fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFBBF24), contentColor = Color(0xFF450A0A)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Nhận lộc", fontSize = 12.5.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                    }
                }
            }
        }
    }
}

/**
 * Legacy banner alias kept for compatibility.
 */
@Composable
fun FestiveHeroBannerCard(
    festiveTheme: FestiveTheme,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    onChangeTheme: (() -> Unit)? = null
) {
    FestiveEditorialStageCard(
        festiveTheme = festiveTheme,
        modifier = modifier,
        compact = compact,
        onChangeTheme = onChangeTheme
    )
}
