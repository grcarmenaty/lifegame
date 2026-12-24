package com.grcarmenaty.lifegame.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.grcarmenaty.lifegame.domain.VoicePreset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PaletteTest {

    private fun contrast(a: Color, b: Color): Float {
        val (hi, lo) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (hi + 0.05f) / (lo + 0.05f)
    }

    private fun atLeast(min: Float, what: String, a: Color, b: Color) =
        assertTrue("$what is ${contrast(a, b)}:1, needs $min", contrast(a, b) >= min)

    private val both = listOf("light" to LightColors, "dark" to DarkColors)

    /** An unset role silently becomes Material's purple. */
    @Test fun no_role_is_left_at_the_material_baseline() {
        fun roles(c: ColorScheme) = mapOf(
            "primaryContainer" to c.primaryContainer, "secondaryContainer" to c.secondaryContainer,
            "tertiary" to c.tertiary, "tertiaryContainer" to c.tertiaryContainer,
            "surfaceVariant" to c.surfaceVariant, "surfaceContainer" to c.surfaceContainer,
            "surfaceContainerLow" to c.surfaceContainerLow, "surfaceContainerHigh" to c.surfaceContainerHigh,
            "surfaceContainerHighest" to c.surfaceContainerHighest, "outline" to c.outline,
            "outlineVariant" to c.outlineVariant, "inverseSurface" to c.inverseSurface,
            "inversePrimary" to c.inversePrimary, "error" to c.error, "errorContainer" to c.errorContainer,
        )
        for ((ours, base) in listOf(LightColors to lightColorScheme(), DarkColors to darkColorScheme())) {
            val baseline = roles(base)
            roles(ours).forEach { (role, color) -> assertNotEquals(role, baseline[role], color) }
        }
    }

    @Test fun text_is_readable() = both.forEach { (name, c) ->
        atLeast(4.5f, "$name text on page", c.onBackground, c.background)
        atLeast(4.5f, "$name text on card", c.onSurface, c.surface)
        atLeast(4.5f, "$name quiet text on page", c.onSurfaceVariant, c.background)
        atLeast(4.5f, "$name quiet text on card", c.onSurfaceVariant, c.surface)
        atLeast(4.5f, "$name quiet text on selection", c.onSurfaceVariant, c.primaryContainer)
        atLeast(4.5f, "$name selection", c.onPrimaryContainer, c.primaryContainer)
        atLeast(4.5f, "$name banner", c.onTertiaryContainer, c.tertiaryContainer)
        atLeast(4.5f, "$name error on card", c.error, c.surface)
        atLeast(4.5f, "$name error on page", c.error, c.background)
        atLeast(4.5f, "$name snackbar", c.inverseOnSurface, c.inverseSurface)
        atLeast(4.5f, "$name snackbar action", c.inversePrimary, c.inverseSurface)
        atLeast(3f, "$name card edge", c.outline, c.background)
    }

    @Test fun every_voice_has_its_own_readable_colour() = both.forEach { (name, c) ->
        val accents = VoicePreset.entries.associateWith { accentFor(it, dark = name == "dark") }
        assertEquals(accents.size, accents.values.map { it.color }.toSet().size)
        accents.forEach { (voice, a) ->
            atLeast(4.5f, "$name $voice on page", a.color, c.background)
            atLeast(4.5f, "$name $voice on card", a.color, c.surface)
            atLeast(4.5f, "$name $voice on selection", a.color, c.primaryContainer)
            atLeast(4.5f, "$name $voice button", a.onColor, a.color)
        }
    }
}
