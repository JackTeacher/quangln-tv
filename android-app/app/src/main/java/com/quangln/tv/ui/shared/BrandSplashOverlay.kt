package com.quangln.tv.ui.shared

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.rememberLottieComposition
import com.quangln.tv.R
import com.quangln.tv.core.data.FestiveTheme
import com.quangln.tv.core.data.FestiveThemeResolver
import com.quangln.tv.ui.theme.LocalQuanglnColors
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Animated launch splash displaying the official QUANGLN TV logo with spring zoom-in,
 * ambient glow pulse, tagline reveal, and cinematic zoom-through transition.
 */
@Composable
fun BrandSplashOverlay(
    onFinished: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    val isWideScreen = LocalConfiguration.current.screenWidthDp >= 600
    val logoBoxSize = if (isWideScreen) 172.dp else 136.dp

    val logoScale = remember { Animatable(0.42f) }
    val logoAlpha = remember { Animatable(0f) }
    val glowScale = remember { Animatable(0.5f) }
    val textAlpha = remember { Animatable(0f) }
    val textOffsetY = remember { Animatable(22f) }
    val containerAlpha = remember { Animatable(1f) }

    LaunchedEffect(Unit) {
        coroutineScope {
            launch {
                logoAlpha.animateTo(1f, animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing))
            }
            launch {
                logoScale.animateTo(
                    targetValue = 1.0f,
                    animationSpec = spring(
                        dampingRatio = 0.62f,
                        stiffness = 220f
                    )
                )
            }
            launch {
                glowScale.animateTo(1.35f, animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing))
            }
            launch {
                delay(260)
                launch {
                    textAlpha.animateTo(1f, animationSpec = tween(durationMillis = 360))
                }
                launch {
                    textOffsetY.animateTo(
                        targetValue = 0f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioLowBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    )
                }
            }
        }
        delay(420)
        coroutineScope {
            launch {
                logoScale.animateTo(1.34f, animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing))
            }
            launch {
                containerAlpha.animateTo(0f, animationSpec = tween(durationMillis = 340, easing = FastOutSlowInEasing))
            }
        }
        onFinished()
    }

    val noRipple = remember { MutableInteractionSource() }
    val activeFestive = colors.festiveTheme
    val hasFestive = activeFestive != FestiveTheme.NONE && activeFestive != FestiveTheme.AUTO
    val lottieComp by rememberLottieComposition(
        LottieCompositionSpec.RawRes(festiveLottieRaw(if (hasFestive) activeFestive else FestiveTheme.NEW_YEAR_2027))
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .alpha(containerAlpha.value)
            .background(colors.background950)
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        colors.accent.copy(alpha = if (colors.isDark) 0.22f else 0.14f),
                        colors.accentSecondary.copy(alpha = if (colors.isDark) 0.10f else 0.06f),
                        Color.Transparent
                    ),
                    radius = if (isWideScreen) 900f else 620f
                )
            )
            .clickable(
                interactionSource = noRipple,
                indication = null,
                onClick = {}
            ),
        contentAlignment = Alignment.Center
    ) {
        if (hasFestive) {
            FestiveBackdropLayer(
                festiveTheme = activeFestive,
                modifier = Modifier.fillMaxSize(),
                isTv = isWideScreen
            )
            if (lottieComp != null) {
                LottieAnimation(
                    composition = lottieComp,
                    iterations = LottieConstants.IterateForever,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = if (isWideScreen) 52.dp else 96.dp)
                        .size(if (isWideScreen) 108.dp else 88.dp)
                )
            }
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(24.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Box(
                    modifier = Modifier
                        .size(logoBoxSize + 36.dp)
                        .scale(glowScale.value)
                        .alpha(logoAlpha.value * 0.55f)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                listOf(
                                    colors.accent.copy(alpha = if (colors.isDark) 0.42f else 0.28f),
                                    Color.Transparent
                                )
                            )
                        )
                )

                Surface(
                    color = Color.Black,
                    shape = RoundedCornerShape(30.dp),
                    border = BorderStroke(2.dp, colors.accent.copy(alpha = 0.75f)),
                    shadowElevation = 18.dp,
                    modifier = Modifier
                        .size(logoBoxSize)
                        .graphicsLayer {
                            scaleX = logoScale.value
                            scaleY = logoScale.value
                            alpha = logoAlpha.value
                        }
                ) {
                    Image(
                        painter = painterResource(R.drawable.quangln_brand_logo),
                        contentDescription = "QUANGLN TV",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            Spacer(Modifier.height(22.dp))

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .offset { IntOffset(0, textOffsetY.value.roundToInt()) }
                    .alpha(textAlpha.value)
            ) {
                Text(
                    text = "QUANGLN TV",
                    fontFamily = if (hasFestive) FestiveDisplayFontFamily else null,
                    color = colors.textPrimary,
                    fontSize = if (isWideScreen) 28.sp else 24.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.6.sp
                )
                if (hasFestive) {
                    FestiveHeaderBadge(festiveTheme = activeFestive)
                }
                Text(
                    text = FestiveThemeResolver.splashTagline(activeFestive),
                    color = colors.accent,
                    fontSize = if (isWideScreen) 14.5.sp else 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
