package com.eventsphere.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Custom color palette for EventSphere, supporting both light and dark modes
 * with a unified semantic naming (e.g. 'card' instead of 'surface').
 */
data class AppColors(
    val background: Color,
    val surface: Color,
    val card: Color,
    val cardAlt: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val accent: Color,
    val border: Color,
    val topBar: Color,
    val error: Color,
    val success: Color
)

val LightAppColors = AppColors(
    background = BackgroundLight,
    surface = SurfaceLight,
    card = Color.White,
    cardAlt = Color(0xFFF1F5F9),
    textPrimary = TextPrimary,
    textSecondary = TextSecondary,
    textMuted = TextMuted,
    accent = IndigoPrimary,
    border = BorderGray,
    topBar = Color.White,
    error = ErrorRed,
    success = SuccessGreen
)

val DarkAppColors = AppColors(
    background = Color(0xFF0F172A), // NavyDark
    surface = Color(0xFF1E293B),
    card = Color(0xFF1E293B),
    cardAlt = Color(0xFF334155),
    textPrimary = Color.White,
    // One step lighter than the light palette's greys: #64748B muted text was barely
    // readable on the dark cards (#1E293B / #334155).
    textSecondary = Color(0xFFCBD5E1),
    textMuted = Color(0xFF94A3B8),
    accent = Color(0xFF818CF8),
    border = Color(0xFF334155),
    topBar = Color(0xFF0F172A),
    error = Color(0xFFF87171),
    success = Color(0xFF4ADE80)
)

val LocalAppColors = staticCompositionLocalOf { LightAppColors }

// The on* colors are set because darkColorScheme's defaults are dark purples, meant for
// a light primary: on IndigoPrimary every button label ("Create event", "View event")
// was dark on indigo.
private val DarkColorScheme = darkColorScheme(
    primary = IndigoPrimary,
    onPrimary = Color.White,
    secondary = Color(0xFF6366F1),
    onSecondary = Color.White,
    tertiary = Color(0xFF818CF8),
    onTertiary = Color.White
)

private val LightColorScheme = lightColorScheme(
    primary = IndigoPrimary,
    secondary = Color(0xFF4338CA),
    tertiary = Color(0xFF3730A3)
)

@Composable
fun EventSphereTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val appColors = if (darkTheme) DarkAppColors else LightAppColors

    CompositionLocalProvider(LocalAppColors provides appColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            content = content
        )
    }
}

object EventSphereTheme {
    val colors: AppColors
        @Composable
        @ReadOnlyComposable
        get() = LocalAppColors.current
}
