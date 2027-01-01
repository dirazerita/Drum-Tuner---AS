package com.jodmdia.drumtuner.core.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Test

/** Every text colour reaches 4.5:1 on every surface it is used on, and controls reach 3:1. */
class ContrastTest {
    private fun contrast(a: Color, b: Color): Double {
        val light = maxOf(a.luminance(), b.luminance()) + 0.05
        val dark = minOf(a.luminance(), b.luminance()) + 0.05
        return light / dark
    }

    private fun problems(scheme: ColorScheme, stage: StageColors): List<String> = buildList {
        val surfaces = mapOf(
            "background" to scheme.background, "low" to scheme.surfaceContainerLow, "container" to scheme.surfaceContainer,
            "high" to scheme.surfaceContainerHigh, "head centre" to stage.headCenter, "head edge" to stage.headEdge,
        )
        val texts = mapOf("onSurface" to scheme.onSurface, "onSurfaceVariant" to scheme.onSurfaceVariant, "primary" to scheme.primary)
        for ((textName, text) in texts) for ((name, surface) in surfaces) {
            val value = contrast(text, surface)
            if (value < 4.5) add("$textName on $name: %.2f".format(value))
        }
        val pairs = listOf(
            scheme.onPrimary to scheme.primary, scheme.onPrimaryContainer to scheme.primaryContainer,
            scheme.onSecondaryContainer to scheme.secondaryContainer, scheme.error to scheme.background,
        )
        for ((text, surface) in pairs) if (contrast(text, surface) < 4.5) add("$text on $surface: %.2f".format(contrast(text, surface)))
        if (contrast(scheme.outline, scheme.background) < 3) add("outline: %.2f".format(contrast(scheme.outline, scheme.background)))
    }

    @Test
    fun `night colours are readable`() = assertEquals(emptyList<String>(), problems(NightScheme, NightStage))

    @Test
    fun `day colours are readable`() = assertEquals(emptyList<String>(), problems(DayScheme, DayStage))
}
