package com.vtvpro.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Slate950 = Color(0xFF020617)
val Slate900 = Color(0xFF0F172A)
val Slate800 = Color(0xFF1E293B)
val CyanAccent = Color(0xFF22D3EE)
val IndigoAccent = Color(0xFF6366F1)
val TextPrimary = Color(0xFFF8FAFC)
val TextSecondary = Color(0xFF94A3B8)

private val VtvDarkColorScheme = darkColorScheme(
    primary = CyanAccent,
    secondary = IndigoAccent,
    background = Slate950,
    surface = Slate900,
    surfaceVariant = Slate800,
    onPrimary = Slate950,
    onBackground = TextPrimary,
    onSurface = TextPrimary,
    onSurfaceVariant = TextSecondary
)

@Composable
fun VtvProTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = VtvDarkColorScheme,
        content = content
    )
}
