package com.moodling.app.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertTrue
import org.junit.Test

class MoodContrastTest {

    private fun contrastRatio(a: Color, b: Color): Float {
        val l1 = maxOf(a.luminance(), b.luminance())
        val l2 = minOf(a.luminance(), b.luminance())
        return (l1 + 0.05f) / (l2 + 0.05f)
    }

    private fun compositeOver(foreground: Color, background: Color): Color {
        val alpha = foreground.alpha
        val inv = 1f - alpha
        return Color(
            red = foreground.red * alpha + background.red * inv,
            green = foreground.green * alpha + background.green * inv,
            blue = foreground.blue * alpha + background.blue * inv,
            alpha = 1f,
        )
    }

    @Test
    fun every_mood_in_light_and_dark_theme_has_contrast_of_at_least_3_to_1() {
        val themes = listOf(
            "light" to (Color(0xFFF7F7F5) to false),
            "dark" to (Color(0xFF141415) to true),
        )

        for ((themeName, config) in themes) {
            val (background, isDark) = config
            for (mood in 1..6) {
                val fill = moodColor(mood)
                val fillContrast = contrastRatio(fill, background)
                val outline = moodOutlineColor(mood, isDark)
                val outlineContrast = outline?.let {
                    contrastRatio(compositeOver(it, background), background)
                } ?: 0f
                val bestContrast = maxOf(fillContrast, outlineContrast)
                assertTrue(
                    "Theme $themeName mood $mood contrast is only $bestContrast (fill=$fillContrast, outline=$outlineContrast)",
                    bestContrast >= 3.0f,
                )
            }
        }
    }
}
