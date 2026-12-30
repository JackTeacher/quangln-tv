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
import com.quangln.tv.core.data.FestiveTheme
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
val CrimsonAccent = Color(0xFFF43F5E)
val VioletAccent = Color(0xFFA78BFA)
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
    val textSecondary: Color = TextSecondary,
    val festiveTheme: FestiveTheme = FestiveTheme.NONE
)

val LocalQuanglnColors = staticCompositionLocalOf { QuanglnExtendedColors() }

private fun buildFestiveExtendedColors(
    festive: FestiveTheme,
    isDark: Boolean
): QuanglnExtendedColors = when (festive) {
    FestiveTheme.NEW_YEAR_2027 -> if (isDark) {
        QuanglnExtendedColors(
            isDark = true,
            background950 = Color(0xFF050714),
            surface900 = Color(0xFF0D1226),
            surface800 = Color(0xFF19213D),
            surfaceCardAlt = Color(0xFF131932),
            logoTileBg = Color(0xFF1A2342),
            navBarBg = Color(0xF40D1226),
            navActivePill = Color(0xFF273156),
            navActiveContent = Color(0xFFFACC15),
            selectedChipBg = Color(0xFFFACC15),
            selectedChipText = Color(0xFF0A0D1A),
            borderSubtle = Color(0x45FACC15),
            accent = Color(0xFFFACC15),
            accentSecondary = Color(0xFF38BDF8),
            onAccent = Color(0xFF0A0D1A),
            success = SuccessGreen,
            warning = Color(0xFFF59E0B),
            danger = DangerRed,
            textPrimary = Color(0xFFF8FAFC),
            textSecondary = Color(0xFFB4BED6),
            festiveTheme = FestiveTheme.NEW_YEAR_2027
        )
    } else {
        QuanglnExtendedColors(
            isDark = false,
            background950 = Color(0xFFFEFCE8),
            surface900 = Color.White,
            surface800 = Color(0xFFFEF08A).copy(alpha = 0.42f),
            surfaceCardAlt = Color(0xFFFFFBEB),
            logoTileBg = Color(0xFFFEF9C3),
            navBarBg = Color(0xF7FFFFFF),
            navActivePill = Color(0xFFCA8A04).copy(alpha = 0.16f),
            navActiveContent = Color(0xFFA16207),
            selectedChipBg = Color(0xFF0A0D1A),
            selectedChipText = Color(0xFFFACC15),
            borderSubtle = Color(0xFFEAB308).copy(alpha = 0.45f),
            accent = Color(0xFFCA8A04),
            accentSecondary = Color(0xFF2563EB),
            onAccent = Color.White,
            success = Color(0xFF059669),
            warning = Color(0xFFD97706),
            danger = Color(0xFFDC2626),
            textPrimary = Color(0xFF0F172A),
            textSecondary = Color(0xFF475569),
            festiveTheme = FestiveTheme.NEW_YEAR_2027
        )
    }
    FestiveTheme.TET_2027 -> if (isDark) {
        QuanglnExtendedColors(
            isDark = true,
            background950 = Color(0xFF140406),
            surface900 = Color(0xFF230A0D),
            surface800 = Color(0xFF361217),
            surfaceCardAlt = Color(0xFF2C0E12),
            logoTileBg = Color(0xFF381318),
            navBarBg = Color(0xF4230A0D),
            navActivePill = Color(0xFF4F1B22),
            navActiveContent = Color(0xFFFBBF24),
            selectedChipBg = Color(0xFFFBBF24),
            selectedChipText = Color(0xFF240608),
            borderSubtle = Color(0x4DFBBF24),
            accent = Color(0xFFFBBF24),
            accentSecondary = Color(0xFFFB7185),
            onAccent = Color(0xFF240608),
            success = SuccessGreen,
            warning = Color(0xFFF59E0B),
            danger = Color(0xFFFF4D6D),
            textPrimary = Color(0xFFFFF7ED),
            textSecondary = Color(0xFFD6B5B0),
            festiveTheme = FestiveTheme.TET_2027
        )
    } else {
        QuanglnExtendedColors(
            isDark = false,
            background950 = Color(0xFFFFF5F5),
            surface900 = Color.White,
            surface800 = Color(0xFFFEE2E2),
            surfaceCardAlt = Color(0xFFFFF1F2),
            logoTileBg = Color(0xFFFECACA).copy(alpha = 0.55f),
            navBarBg = Color(0xF7FFFFFF),
            navActivePill = Color(0xFFB91C1C).copy(alpha = 0.14f),
            navActiveContent = Color(0xFFB91C1C),
            selectedChipBg = Color(0xFFB91C1C),
            selectedChipText = Color(0xFFFEF08A),
            borderSubtle = Color(0xFFD97706).copy(alpha = 0.35f),
            accent = Color(0xFFB91C1C),
            accentSecondary = Color(0xFFD97706),
            onAccent = Color.White,
            success = Color(0xFF059669),
            warning = Color(0xFFD97706),
            danger = Color(0xFFDC2626),
            textPrimary = Color(0xFF2D0A0E),
            textSecondary = Color(0xFF6B3C3F),
            festiveTheme = FestiveTheme.TET_2027
        )
    }
    FestiveTheme.CHRISTMAS -> if (isDark) {
        QuanglnExtendedColors(
            isDark = true,
            background950 = Color(0xFF04110D),
            surface900 = Color(0xFF0B1F18),
            surface800 = Color(0xFF153227),
            surfaceCardAlt = Color(0xFF102820),
            logoTileBg = Color(0xFF153428),
            navBarBg = Color(0xF40B1F18),
            navActivePill = Color(0xFF214A3B),
            navActiveContent = Color(0xFFFDE68A),
            selectedChipBg = Color(0xFFEF4444),
            selectedChipText = Color.White,
            borderSubtle = Color(0x3CFDE68A),
            accent = Color(0xFFEF4444),
            accentSecondary = Color(0xFF34D399),
            onAccent = Color.White,
            success = Color(0xFF34D399),
            warning = Color(0xFFFCD34D),
            danger = DangerRed,
            textPrimary = Color(0xFFF8FAFC),
            textSecondary = Color(0xFFA7C4B8),
            festiveTheme = FestiveTheme.CHRISTMAS
        )
    } else {
        QuanglnExtendedColors(
            isDark = false,
            background950 = Color(0xFFF3FAF7),
            surface900 = Color.White,
            surface800 = Color(0xFFD1FAE5).copy(alpha = 0.7f),
            surfaceCardAlt = Color(0xFFECFDF5),
            logoTileBg = Color(0xFFD1FAE5),
            navBarBg = Color(0xF7FFFFFF),
            navActivePill = Color(0xFFDC2626).copy(alpha = 0.14f),
            navActiveContent = Color(0xFFDC2626),
            selectedChipBg = Color(0xFF065F46),
            selectedChipText = Color.White,
            borderSubtle = Color(0xFF059669).copy(alpha = 0.30f),
            accent = Color(0xFFDC2626),
            accentSecondary = Color(0xFF059669),
            onAccent = Color.White,
            success = Color(0xFF059669),
            warning = Color(0xFFD97706),
            danger = Color(0xFFDC2626),
            textPrimary = Color(0xFF062119),
            textSecondary = Color(0xFF3C5F53),
            festiveTheme = FestiveTheme.CHRISTMAS
        )
    }
    else -> QuanglnExtendedColors(isDark = isDark)
}

@Composable
fun QuanglnTvTheme(
    accentTheme: AccentTheme = AccentTheme.CYAN,
    themeMode: ThemeMode = ThemeMode.DARK,
    festiveTheme: FestiveTheme = FestiveTheme.NONE,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val isDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> systemDark
    }

    val extended = if (festiveTheme != FestiveTheme.NONE && festiveTheme != FestiveTheme.AUTO) {
        buildFestiveExtendedColors(festiveTheme, isDark)
    } else if (isDark) {
        when (accentTheme) {
            AccentTheme.CYAN -> QuanglnExtendedColors(
                isDark = true,
                background950 = Color(0xFF020617),
                surface900 = Color(0xFF0C1425),
                surface800 = Color(0xFF182338),
                surfaceCardAlt = Color(0xFF111C30),
                logoTileBg = Color(0xFF152238),
                navBarBg = Color(0xF20C1425),
                navActivePill = Color(0xFF23334D),
                navActiveContent = Color.White,
                selectedChipBg = Color.White,
                selectedChipText = Color(0xFF020617),
                borderSubtle = Color(0x3394A3B8),
                accent = CyanAccent,
                accentSecondary = IndigoAccent,
                onAccent = Color(0xFF020617),
                success = SuccessGreen,
                warning = WarningAmber,
                danger = DangerRed,
                textPrimary = TextPrimary,
                textSecondary = TextSecondary
            )
            AccentTheme.INDIGO -> QuanglnExtendedColors(
                isDark = true,
                background950 = Color(0xFF050816),
                surface900 = Color(0xFF0F152A),
                surface800 = Color(0xFF1B2340),
                surfaceCardAlt = Color(0xFF141B34),
                logoTileBg = Color(0xFF192242),
                navBarBg = Color(0xF20F152A),
                navActivePill = Color(0xFF263156),
                navActiveContent = Color.White,
                selectedChipBg = Color.White,
                selectedChipText = Color(0xFF060918),
                borderSubtle = Color(0x38818CF8),
                accent = Color(0xFF818CF8),
                accentSecondary = Color(0xFF38BDF8),
                onAccent = Color(0xFF060918),
                success = SuccessGreen,
                warning = WarningAmber,
                danger = DangerRed,
                textPrimary = TextPrimary,
                textSecondary = TextSecondary
            )
            AccentTheme.EMERALD -> QuanglnExtendedColors(
                isDark = true,
                background950 = Color(0xFF030F0C),
                surface900 = Color(0xFF0B1B17),
                surface800 = Color(0xFF162B25),
                surfaceCardAlt = Color(0xFF10231E),
                logoTileBg = Color(0xFF142B25),
                navBarBg = Color(0xF20B1B17),
                navActivePill = Color(0xFF1F3C34),
                navActiveContent = Color.White,
                selectedChipBg = Color.White,
                selectedChipText = Color(0xFF03120E),
                borderSubtle = Color(0x3334D399),
                accent = EmeraldAccent,
                accentSecondary = Color(0xFF06B6D4),
                onAccent = Color(0xFF03120E),
                success = SuccessGreen,
                warning = WarningAmber,
                danger = DangerRed,
                textPrimary = TextPrimary,
                textSecondary = TextSecondary
            )
            AccentTheme.AMBER -> QuanglnExtendedColors(
                isDark = true,
                background950 = Color(0xFF0A0806),
                surface900 = Color(0xFF16120E),
                surface800 = Color(0xFF262019),
                surfaceCardAlt = Color(0xFF1D1813),
                logoTileBg = Color(0xFF241E17),
                navBarBg = Color(0xF216120E),
                navActivePill = Color(0xFF362C20),
                navActiveContent = Color.White,
                selectedChipBg = Color.White,
                selectedChipText = Color(0xFF120C04),
                borderSubtle = Color(0x33FBBF24),
                accent = AmberAccent,
                accentSecondary = Color(0xFFF97316),
                onAccent = Color(0xFF120C04),
                success = SuccessGreen,
                warning = WarningAmber,
                danger = DangerRed,
                textPrimary = TextPrimary,
                textSecondary = TextSecondary
            )
            AccentTheme.CRIMSON -> QuanglnExtendedColors(
                isDark = true,
                background950 = Color(0xFF090508),
                surface900 = Color(0xFF160E14),
                surface800 = Color(0xFF261822),
                surfaceCardAlt = Color(0xFF1D121A),
                logoTileBg = Color(0xFF241620),
                navBarBg = Color(0xF2160E14),
                navActivePill = Color(0xFF382030),
                navActiveContent = Color.White,
                selectedChipBg = Color.White,
                selectedChipText = Color(0xFF090508),
                borderSubtle = Color(0x33F43F5E),
                accent = CrimsonAccent,
                accentSecondary = Color(0xFFF59E0B),
                onAccent = Color.White,
                success = SuccessGreen,
                warning = WarningAmber,
                danger = DangerRed,
                textPrimary = TextPrimary,
                textSecondary = TextSecondary
            )
            AccentTheme.VIOLET -> QuanglnExtendedColors(
                isDark = true,
                background950 = Color(0xFF070512),
                surface900 = Color(0xFF120E24),
                surface800 = Color(0xFF211A3D),
                surfaceCardAlt = Color(0xFF181330),
                logoTileBg = Color(0xFF1E183A),
                navBarBg = Color(0xF2120E24),
                navActivePill = Color(0xFF302657),
                navActiveContent = Color.White,
                selectedChipBg = Color.White,
                selectedChipText = Color(0xFF0A0614),
                borderSubtle = Color(0x36A78BFA),
                accent = VioletAccent,
                accentSecondary = Color(0xFFEC4899),
                onAccent = Color(0xFF0A0614),
                success = SuccessGreen,
                warning = WarningAmber,
                danger = DangerRed,
                textPrimary = TextPrimary,
                textSecondary = TextSecondary
            )
        }
    } else {
        val (primary, secondary, bg) = when (accentTheme) {
            AccentTheme.CYAN -> Triple(Color(0xFF0891B2), Color(0xFF4F46E5), Color(0xFFF1F5F9))
            AccentTheme.INDIGO -> Triple(Color(0xFF4F46E5), Color(0xFF0284C7), Color(0xFFEEF2FF))
            AccentTheme.EMERALD -> Triple(Color(0xFF059669), Color(0xFF0891B2), Color(0xFFECFDF5))
            AccentTheme.AMBER -> Triple(Color(0xFFD97706), Color(0xFFEA580C), Color(0xFFFFFBEB))
            AccentTheme.CRIMSON -> Triple(Color(0xFFE11D48), Color(0xFFD97706), Color(0xFFFFF1F2))
            AccentTheme.VIOLET -> Triple(Color(0xFF7C3AED), Color(0xFFDB2777), Color(0xFFF5F3FF))
        }
        QuanglnExtendedColors(
            isDark = false,
            background950 = bg,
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
    val primary = extended.accent
    val secondary = extended.accentSecondary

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
