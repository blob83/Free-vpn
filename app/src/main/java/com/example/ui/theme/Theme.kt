package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.model.ThemeMode

@Immutable
data class GlassTokens(
    val isDark: Boolean,
    val baseColor: Color,
    val cardTop: Color,
    val cardBottom: Color,
    val cardElevatedTop: Color,
    val cardElevatedBottom: Color,
    val borderBright: Color,
    val borderSoft: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val navBg: Color,
    val pillActive: Color,
    val accent: Color,
    val accentSecondary: Color,
    val positive: Color,
    val warning: Color,
    val negative: Color,
    val backdropScrim: Color,
)

private val DarkGlassTokens = GlassTokens(
    isDark = true,
    baseColor = ObsidianBase,
    cardTop = ObsidianCardTop,
    cardBottom = ObsidianCardBottom,
    cardElevatedTop = ObsidianCardElevatedTop,
    cardElevatedBottom = ObsidianCardElevatedBottom,
    borderBright = ObsidianBorderBright,
    borderSoft = ObsidianBorderSoft,
    textPrimary = ObsidianTextPrimary,
    textSecondary = ObsidianTextSecondary,
    navBg = ObsidianNavBg,
    pillActive = ObsidianPillActive,
    accent = GlacialCyan,
    accentSecondary = IndigoMist,
    positive = VerifiedMint,
    warning = AmberPulse,
    negative = CoralOffline,
    backdropScrim = Color(0x40040914),
)

private val LightGlassTokens = GlassTokens(
    isDark = false,
    baseColor = FrostBase,
    cardTop = FrostCardTop,
    cardBottom = FrostCardBottom,
    cardElevatedTop = FrostCardElevatedTop,
    cardElevatedBottom = FrostCardElevatedBottom,
    borderBright = FrostBorderBright,
    borderSoft = FrostBorderSoft,
    textPrimary = FrostTextPrimary,
    textSecondary = FrostTextSecondary,
    navBg = FrostNavBg,
    pillActive = FrostPillActive,
    accent = DeepAzure,
    accentSecondary = IndigoMist,
    positive = VerifiedMintDark,
    warning = AmberPulseDark,
    negative = CoralOfflineDark,
    backdropScrim = Color(0x28FFFFFF),
)

val LocalGlassTokens = staticCompositionLocalOf { DarkGlassTokens }

private val DarkColorScheme = darkColorScheme(
    primary = GlacialCyan,
    onPrimary = Color(0xFF041423),
    secondary = IndigoMist,
    tertiary = VerifiedMint,
    background = ObsidianBase,
    onBackground = ObsidianTextPrimary,
    surface = ObsidianSurface,
    onSurface = ObsidianTextPrimary,
    surfaceVariant = Color(0xFF16243E),
    onSurfaceVariant = ObsidianTextSecondary,
    error = CoralOffline,
    outline = Color(0x33FFFFFF),
)

private val LightColorScheme = lightColorScheme(
    primary = DeepAzure,
    onPrimary = Color.White,
    secondary = IndigoMist,
    tertiary = VerifiedMintDark,
    background = FrostBase,
    onBackground = FrostTextPrimary,
    surface = FrostSurface,
    onSurface = FrostTextPrimary,
    surfaceVariant = Color(0xFFE0ECF8),
    onSurfaceVariant = FrostTextSecondary,
    error = CoralOfflineDark,
    outline = Color(0x330F172A),
)

private val GlassShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(34.dp),
)

@Composable
fun GlassGateTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit,
) {
    val isDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val tokens = if (isDark) DarkGlassTokens else LightGlassTokens
    val colorScheme = if (isDark) DarkColorScheme else LightColorScheme

    CompositionLocalProvider(LocalGlassTokens provides tokens) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = GlassTypography,
            shapes = GlassShapes,
            content = content,
        )
    }
}
