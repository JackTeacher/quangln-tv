package com.quangln.tv.ui.shared

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.quangln.tv.ui.theme.LocalQuanglnColors

@Composable
fun ShimmerBox(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 8.dp,
    alpha: Float = 1f
) {
    val colors = LocalQuanglnColors.current
    val transition = rememberInfiniteTransition(label = "quangln_shimmer")
    val shift by transition.animateFloat(
        initialValue = 0f,
        targetValue = 900f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1050, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_shift"
    )
    val base = if (colors.isDark) Color(0xFF1E293B) else Color(0xFFCBD5E1)
    val highlight = if (colors.isDark) Color(0xFF334155) else Color(0xFFF1F5F9)
    val brush = Brush.linearGradient(
        colors = listOf(
            base.copy(alpha = alpha),
            highlight.copy(alpha = alpha),
            base.copy(alpha = alpha)
        ),
        start = Offset(shift - 320f, 0f),
        end = Offset(shift, 220f)
    )
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(brush)
    )
}
