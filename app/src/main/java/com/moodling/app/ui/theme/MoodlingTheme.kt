package com.moodling.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

val MoodColor1 = Color(0xFF8B1E1E)
val MoodColor2 = Color(0xFFD9572B)
val MoodColor3 = Color(0xFFE9A23B)
val MoodColor4 = Color(0xFFA9C46C)
val MoodColor5 = Color(0xFF3F9C8F)
val MoodColor6 = Color(0xFF2F6FB5)

val MoodColors: List<Color> = listOf(
    MoodColor1,
    MoodColor2,
    MoodColor3,
    MoodColor4,
    MoodColor5,
    MoodColor6,
)

private val ContrastLightText = Color(0xFFFFFFFF)
private val ContrastDarkText = Color(0xFF1E1E1C)
private val DarkThemeMood1Outline = Color(0x80EDEDEB)
private val LightThemeMoodOutline = Color(0x991E1E1C)

fun moodColor(mood: Int): Color = MoodColors[(mood - 1).coerceIn(0, MoodColors.lastIndex)]

/**
 * Garis tepi tipis untuk menjaga kontras tanda mood >= 3:1 terhadap latar
 * tanpa mengubah keenam warna mood:
 * - Tema gelap: mood 1 (#8B1E1E) pada #141415 memiliki rasio ~2.07:1.
 * - Tema terang: mood 3 (#E9A23B, ~2.04:1) dan mood 4 (#A9C46C, ~1.82:1) pada #F7F7F5;
 *   #991E1E1C setelah dicampur dengan #F7F7F5 memiliki rasio ~4.32:1.
 */
fun moodOutlineColor(mood: Int, isDark: Boolean): Color? = when {
    isDark && mood == 1 -> DarkThemeMood1Outline
    !isDark && (mood == 3 || mood == 4) -> LightThemeMoodOutline
    else -> null
}

fun contrastTextColor(background: Color): Color {
    val bgLum = background.luminance()
    val whiteContrast = (1.0f + 0.05f) / (bgLum + 0.05f)
    val darkContrast = (bgLum + 0.05f) / (ContrastDarkText.luminance() + 0.05f)
    return if (whiteContrast >= darkContrast) ContrastLightText else ContrastDarkText
}

@Immutable
data class MoodlingPalette(
    val isDark: Boolean,
    val background: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val emptyDot: Color,
)

private val LightPalette = MoodlingPalette(
    isDark = false,
    background = Color(0xFFF7F7F5),
    textPrimary = Color(0xFF1E1E1C),
    textSecondary = Color(0xFF62625D),
    emptyDot = Color(0xFFDEDEDA),
)

private val DarkPalette = MoodlingPalette(
    isDark = true,
    background = Color(0xFF141415),
    textPrimary = Color(0xFFEDEDEB),
    textSecondary = Color(0xFFA3A39E),
    emptyDot = Color(0xFF2E2E30),
)

private val LightColorScheme = lightColorScheme(
    primary = LightPalette.textPrimary,
    onPrimary = LightPalette.background,
    background = LightPalette.background,
    onBackground = LightPalette.textPrimary,
    surface = LightPalette.background,
    onSurface = LightPalette.textPrimary,
    surfaceVariant = LightPalette.emptyDot,
    onSurfaceVariant = LightPalette.textSecondary,
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkPalette.textPrimary,
    onPrimary = DarkPalette.background,
    background = DarkPalette.background,
    onBackground = DarkPalette.textPrimary,
    surface = DarkPalette.background,
    onSurface = DarkPalette.textPrimary,
    surfaceVariant = DarkPalette.emptyDot,
    onSurfaceVariant = DarkPalette.textSecondary,
)

val LocalMoodlingPalette = staticCompositionLocalOf { LightPalette }

object MoodlingTheme {
    val palette: MoodlingPalette
        @Composable get() = LocalMoodlingPalette.current
}

@Composable
fun MoodlingTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val palette = if (darkTheme) DarkPalette else LightPalette
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    CompositionLocalProvider(LocalMoodlingPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            content = content,
        )
    }
}
