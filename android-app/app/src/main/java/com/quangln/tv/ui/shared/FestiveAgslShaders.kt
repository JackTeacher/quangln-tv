package com.quangln.tv.ui.shared

import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.googlefonts.Font
import androidx.compose.ui.text.googlefonts.GoogleFont
import androidx.compose.ui.unit.dp
import com.quangln.tv.R
import com.quangln.tv.core.data.FestiveTheme
import com.quangln.tv.ui.theme.LocalQuanglnColors
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

private val googleFontProvider = GoogleFont.Provider(
    providerAuthority = "com.google.android.gms.fonts",
    providerPackage = "com.google.android.gms",
    certificates = R.array.com_google_android_gms_fonts_certs
)

val FestiveDisplayFontFamily: FontFamily by lazy {
    runCatching {
        val playfair = GoogleFont("Playfair Display")
        FontFamily(
            Font(googleFont = playfair, fontProvider = googleFontProvider, weight = FontWeight.Bold),
            Font(googleFont = playfair, fontProvider = googleFontProvider, weight = FontWeight.SemiBold),
            Font(googleFont = playfair, fontProvider = googleFontProvider, weight = FontWeight.Normal)
        )
    }.getOrDefault(FontFamily.Serif)
}

// AGSL ambient backdrop shaders (Android 13+ / API 33+). Calm, rich OLED depth strictly behind UI cards.
internal const val FESTIVE_AGSL_SHADER = """
    uniform float2 uResolution;
    uniform float uTime;
    uniform float4 uBaseColor;
    uniform float4 uGlowA;
    uniform float4 uGlowB;
    uniform float4 uGlowC;

    half4 main(float2 fragCoord) {
        float2 uv = fragCoord / max(uResolution, float2(1.0));
        float wave1 = sin(uv.x * 3.1 + uTime * 0.55) * 0.11;
        float wave2 = cos(uv.x * 2.3 - uTime * 0.42) * 0.10;

        float2 pA = float2(0.18 + sin(uTime * 0.30) * 0.08, 0.14 + wave1 * 0.4);
        float2 pB = float2(0.84 + cos(uTime * 0.24) * 0.08, 0.28 + wave2 * 0.4);
        float2 pC = float2(0.50 + sin(uTime * 0.19) * 0.10, 0.72);

        float dA = length((uv - pA) * float2(1.0, 1.35));
        float dB = length((uv - pB) * float2(1.0, 1.30));
        float dC = length((uv - pC) * float2(1.2, 1.40));

        float gA = exp(-dA * 3.2);
        float gB = exp(-dB * 3.0);
        float gC = exp(-dC * 3.6);

        float3 col = uBaseColor.rgb;
        col = mix(col, col + uGlowA.rgb * 0.28, gA);
        col = mix(col, col + uGlowB.rgb * 0.24, gB);
        col = mix(col, col + uGlowC.rgb * 0.14, gC);
        return half4(half3(col), 1.0);
    }
"""

private data class BackdropBokehDot(
    val xRatio: Float,
    val yOffset: Float,
    val radiusDp: Float,
    val speedCycles: Int,
    val swayAmp: Float,
    val phase: Float,
    val alpha: Float,
    val isSecondary: Boolean
)

/**
 * Layer 0 ambient backdrop strictly BEHIND UI cards.
 * Uses native Android 13+ AGSL RuntimeShader when available, with a smooth Compose Brush + bokeh fallback on API 26-32.
 */
@Composable
fun FestiveBackdropLayer(
    festiveTheme: FestiveTheme,
    modifier: Modifier = Modifier,
    isTv: Boolean = false
) {
    if (festiveTheme == FestiveTheme.NONE || festiveTheme == FestiveTheme.AUTO) return
    val colors = LocalQuanglnColors.current
    val isDark = colors.isDark

    val (glowA, glowB, glowC) = remember(festiveTheme, isDark) {
        when (festiveTheme) {
            FestiveTheme.NEW_YEAR_2027 -> Triple(
                Color(0xFFFACC15),
                Color(0xFF38BDF8),
                Color(0xFFFB7185)
            )
            FestiveTheme.TET_2027 -> Triple(
                Color(0xFFFBBF24),
                Color(0xFFE11D48),
                Color(0xFFFB7185)
            )
            FestiveTheme.CHRISTMAS -> Triple(
                Color(0xFF34D399),
                Color(0xFFEF4444),
                Color(0xFFFDE68A)
            )
            else -> Triple(colors.accent, colors.accentSecondary, colors.accent)
        }
    }

    val transition = rememberInfiniteTransition(label = "festive_backdrop")
    val timeSec by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI.toFloat()),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "festive_shader_time"
    )
    val driftPhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 18000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "festive_bokeh_phase"
    )

    val shader = remember(festiveTheme) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { RuntimeShader(FESTIVE_AGSL_SHADER) }.getOrNull()
        } else {
            null
        }
    }
    var shaderFailed by remember(festiveTheme) { mutableStateOf(false) }

    val bokehDots = remember(festiveTheme, isTv) {
        val rnd = Random(festiveTheme.id.hashCode())
        val count = if (isTv) 22 else 16
        List(count) { i ->
            BackdropBokehDot(
                xRatio = rnd.nextFloat(),
                yOffset = rnd.nextFloat(),
                radiusDp = if (festiveTheme == FestiveTheme.CHRISTMAS) 3f + rnd.nextFloat() * 7f else 2f + rnd.nextFloat() * 6f,
                speedCycles = 1 + (i % 2),
                swayAmp = 10f + rnd.nextFloat() * 18f,
                phase = rnd.nextFloat() * (2f * PI.toFloat()),
                alpha = 0.08f + rnd.nextFloat() * 0.16f,
                isSecondary = i % 3 == 0
            )
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        val drewAgsl = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && shader != null && !shaderFailed && isDark) {
            runCatching {
                shader.setFloatUniform("uResolution", w, h)
                shader.setFloatUniform("uTime", timeSec)
                shader.setFloatUniform("uBaseColor", colors.background950.red, colors.background950.green, colors.background950.blue, 1f)
                shader.setFloatUniform("uGlowA", glowA.red, glowA.green, glowA.blue, 1f)
                shader.setFloatUniform("uGlowB", glowB.red, glowB.green, glowB.blue, 1f)
                shader.setFloatUniform("uGlowC", glowC.red, glowC.green, glowC.blue, 1f)
                drawRect(brush = ShaderBrush(shader), size = size)
            }.onFailure {
                shaderFailed = true
            }.isSuccess
        } else {
            false
        }
        if (!drewAgsl) {
            drawRect(color = colors.background950, size = size)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(glowA.copy(alpha = if (isDark) 0.22f else 0.14f), Color.Transparent),
                    center = Offset(w * 0.18f, h * 0.12f),
                    radius = maxOf(w, h) * 0.56f
                ),
                radius = maxOf(w, h) * 0.56f,
                center = Offset(w * 0.18f, h * 0.12f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(glowB.copy(alpha = if (isDark) 0.20f else 0.12f), Color.Transparent),
                    center = Offset(w * 0.85f, h * 0.26f),
                    radius = maxOf(w, h) * 0.52f
                ),
                radius = maxOf(w, h) * 0.52f,
                center = Offset(w * 0.85f, h * 0.26f)
            )
        }

        // Deep subtle bokeh dots behind cards (never obscures buttons or text!)
        bokehDots.forEach { d ->
            val progress = (d.yOffset + driftPhase * d.speedCycles) % 1f
            val y = if (festiveTheme == FestiveTheme.NEW_YEAR_2027) h - progress * h else progress * h
            val x = d.xRatio * w + sin(driftPhase * 2f * PI.toFloat() + d.phase) * d.swayAmp
            val col = if (d.isSecondary) glowB else glowA
            drawCircle(
                color = col.copy(alpha = if (isDark) d.alpha else d.alpha * 0.55f),
                radius = d.radiusDp.dp.toPx(),
                center = Offset(x, y)
            )
        }
    }
}
