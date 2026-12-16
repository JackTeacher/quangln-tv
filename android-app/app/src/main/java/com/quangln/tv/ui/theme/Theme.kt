package com.quangln.tv.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.quangln.tv.core.data.AccentTheme
import com.quangln.tv.core.data.ThemeMode

val Slate950 = Color(0xFF020617)
val Slate900 = Color(0xFF0F172A)
val Slate800 = Color(0xFF1E293B)
val Slate700 = Color(0xFF334155)
val TextPrimary = Color(0xFFF8FAFC)
val TextSecondary = Color(0xFF94A3B8)
val CyanAccent = Color(0xFF22D3EE)
val IndigoAccent = Color(0xFF6366F1)
val EmeraldAccent = Color(0xFF34D399)
val AmberAccent = Color(0xFFFBBF24)
val SuccessGreen = Color(0xFF10B981)
val WarningAmber = Color(0xFFF59E0B)
val DangerRed = Color(0xFFEF4444)

@Immutable
data class QuanglnExtendedColors(
    val isDark: Boolean = true,
    val background950: Color = Slate950,
    val surface900: Color = Slate900,
    val surface800: Color = Slate800,
    val surfaceCardAlt: Color = Color(0xFF131D2E),
    val logoTileBg: Color = Color(0xFF152033),
    val navBarBg: Color = Color(0xF00F172A),
    val navActivePill: Color = Color(0xFF283548),
    val navActiveContent: Color = Color.White,
    val selectedChipBg: Color = Color.White,
    val selectedChipText: Color = Slate950,
    val borderSubtle: Color = Color(0x2E94A3B8),
    val accent: Color = CyanAccent,
    val accentSecondary: Color = IndigoAccent,
    val onAccent: Color = Slate950,
    val success: Color = SuccessGreen,
    val warning: Color = WarningAmber,
    val danger: Color = DangerRed,
    val textPrimary: Color = TextPrimary,
    val textSecondary: Color = TextSecondary
)

val LocalQuanglnColors = staticCompositionLocalOf { QuanglnExtendedColors() }

@Composable
fun QuanglnTvTheme(
    accentTheme: AccentTheme = AccentTheme.CYAN,
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val isDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> systemDark
    }

    val (primary, secondary) = if (isDark) {
        when (accentTheme) {
            AccentTheme.CYAN -> CyanAccent to IndigoAccent
            AccentTheme.INDIGO -> Color(0xFF818CF8) to Color(0xFF38BDF8)
            AccentTheme.EMERALD -> EmeraldAccent to Color(0xFF06B6D4)
            AccentTheme.AMBER -> AmberAccent to Color(0xFFF97316)
        }
    } else {
        when (accentTheme) {
            AccentTheme.CYAN -> Color(0xFF0891B2) to Color(0xFF4F46E5)
            AccentTheme.INDIGO -> Color(0xFF4F46E5) to Color(0xFF0284C7)
            AccentTheme.EMERALD -> Color(0xFF059669) to Color(0xFF0891B2)
            AccentTheme.AMBER -> Color(0xFFD97706) to Color(0xFFEA580C)
        }
    }

    val extended = if (isDark) {
        QuanglnExtendedColors(
            isDark = true,
            background950 = Slate950,
            surface900 = Slate900,
            surface800 = Slate800,
            surfaceCardAlt = Color(0xFF131D2E),
            logoTileBg = Color(0xFF152033),
            navBarBg = Color(0xF00F172A),
            navActivePill = Color(0xFF283548),
            navActiveContent = Color.White,
            selectedChipBg = Color.White,
            selectedChipText = Slate950,
            borderSubtle = Color(0x2E94A3B8),
            accent = primary,
            accentSecondary = secondary,
            onAccent = Slate950,
            success = SuccessGreen,
            warning = WarningAmber,
            danger = DangerRed,
            textPrimary = TextPrimary,
            textSecondary = TextSecondary
        )
    } else {
        QuanglnExtendedColors(
            isDark = false,
            background950 = Color(0xFFF1F5F9),
            surface900 = Color.White,
            surface800 = Color(0xFFE2E8F0),
            surfaceCardAlt = Color.White,
            logoTileBg = Color(0xFFE2E8F0),
            navBarBg = Color(0xF7FFFFFF),
            navActivePill = primary.copy(alpha = 0.14f),
            navActiveContent = primary,
            selectedChipBg = Color(0xFF0F172A),
            selectedChipText = Color.White,
            borderSubtle = Color(0xFFCBD5E1),
            accent = primary,
            accentSecondary = secondary,
            onAccent = Color.White,
            success = Color(0xFF059669),
            warning = Color(0xFFD97706),
            danger = Color(0xFFDC2626),
            textPrimary = Color(0xFF0F172A),
            textSecondary = Color(0xFF475569)
        )
    }

    val colorScheme = if (isDark) {
        darkColorScheme(
            primary = primary,
            secondary = secondary,
            background = extended.background950,
            surface = extended.surface900,
            surfaceVariant = extended.surface800,
            onPrimary = extended.onAccent,
            onSecondary = extended.onAccent,
            onBackground = extended.textPrimary,
            onSurface = extended.textPrimary,
            onSurfaceVariant = extended.textSecondary,
            error = extended.danger
        )
    } else {
        lightColorScheme(
            primary = primary,
            secondary = secondary,
            background = extended.background950,
            surface = extended.surface900,
            surfaceVariant = extended.surface800,
            onPrimary = extended.onAccent,
            onSecondary = extended.onAccent,
            onBackground = extended.textPrimary,
            onSurface = extended.textPrimary,
            onSurfaceVariant = extended.textSecondary,
            error = extended.danger
        )
    }

    CompositionLocalProvider(LocalQuanglnColors provides extended) {
        MaterialTheme(
            colorScheme = colorScheme,
            content = content
        )
    }
}
