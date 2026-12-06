package io.github.yeiner00.rolendario.ui.screens

import androidx.compose.ui.graphics.toArgb
import io.github.yeiner00.rolendario.data.entity.GuardShift
import io.github.yeiner00.rolendario.ui.theme.ShiftPalette
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class EntryGlyphColorTest {
    private val kinds = listOf(GuardShift.DAY to false, GuardShift.NIGHT to false, null to false, null to true)

    /** Sin círculo, la figura debe contrastar 3:1 con la tarjeta en temas oscuros (incluido OLED) y claros. */
    @Test fun `plain glyphs keep 3 to 1 contrast on light and dark cards`() {
        val darkCards = listOf(0xFF1C2738.toInt(), 0xFF000000.toInt(), 0xFF242424.toInt())
        val lightCards = listOf(0xFFFFFFFF.toInt(), 0xFFF2F2F2.toInt(), 0xFFEDEFF3.toInt())
        for ((guard, reminder) in kinds) {
            val dark = entryGlyphColor(guard, reminder, dark = true).toArgb()
            val light = entryGlyphColor(guard, reminder, dark = false).toArgb()
            darkCards.forEach { card ->
                val ratio = ShiftPalette.contrastRatio(dark, card)
                assertTrue("$guard/$reminder oscuro: $ratio", ratio >= 3.0)
            }
            lightCards.forEach { card ->
                val ratio = ShiftPalette.contrastRatio(light, card)
                assertTrue("$guard/$reminder claro: $ratio", ratio >= 3.0)
            }
        }
    }

    /** La noche y la nota no deben confundirse: tonos separados al menos 40° en la rueda de color. */
    @Test fun `night and note badges have clearly different hues`() {
        fun hue(color: androidx.compose.ui.graphics.Color): Float {
            val hsv = FloatArray(3)
            android.graphics.Color.colorToHSV(color.toArgb(), hsv)
            return hsv[0]
        }
        fun distance(a: Float, b: Float) = kotlin.math.abs(a - b).let { minOf(it, 360f - it) }
        assertTrue(distance(hue(GuardNightBadge), hue(NoteBadge)) >= 40f)
        assertTrue(distance(hue(entryGlyphColor(GuardShift.NIGHT, false, true)), hue(entryGlyphColor(null, false, true))) >= 40f)
        assertTrue(distance(hue(entryGlyphColor(GuardShift.NIGHT, false, false)), hue(entryGlyphColor(null, false, false))) >= 40f)
    }
}
