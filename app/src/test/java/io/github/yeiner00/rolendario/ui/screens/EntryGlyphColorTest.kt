package io.github.yeiner00.rolendario.ui.screens

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import io.github.yeiner00.rolendario.data.entity.GuardShift
import io.github.yeiner00.rolendario.ui.theme.ShiftPalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class EntryGlyphColorTest {
    private val darkCards = listOf(0xFF1C2738.toInt(), 0xFF000000.toInt(), 0xFF242424.toInt())
    private val lightCards = listOf(0xFFFFFFFF.toInt(), 0xFFF2F2F2.toInt(), 0xFFEDEFF3.toInt())

    private fun hue(color: Color): Float {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(color.toArgb(), hsv)
        return hsv[0]
    }
    private fun distance(a: Float, b: Float) = kotlin.math.abs(a - b).let { minOf(it, 360f - it) }

    /** Sin círculo, cada figura debe contrastar 3:1 con la tarjeta en temas oscuros (incluido OLED) y claros. */
    @Test fun `plain glyphs keep 3 to 1 contrast on light and dark cards`() {
        val glyphs = (MarkPalette.colors + MarkPalette.neutral).map { it.key to (it.onDarkCard to it.onLightCard) } +
            listOf(false, true).map { "apunte $it" to (noteGlyphColor(it, true) to noteGlyphColor(it, false)) }
        for ((name, colors) in glyphs) {
            darkCards.forEach { card ->
                val ratio = ShiftPalette.contrastRatio(colors.first.toArgb(), card)
                assertTrue("$name oscuro: $ratio", ratio >= 3.0)
            }
            lightCards.forEach { card ->
                val ratio = ShiftPalette.contrastRatio(colors.second.toArgb(), card)
                assertTrue("$name claro: $ratio", ratio >= 3.0)
            }
        }
    }

    /** La figura dentro de cada insignia se lee sobre su círculo. */
    @Test fun `badge glyphs read on their own circle`() {
        (MarkPalette.colors + MarkPalette.neutral).forEach {
            val ratio = ShiftPalette.contrastRatio(it.glyph.toArgb(), it.badge.toArgb())
            assertTrue("${it.key}: $ratio", ratio >= 3.0)
        }
    }

    /** Ninguna marca se confunde con el apunte: tonos separados al menos 40° del morado. */
    @Test fun `mark badges stay clear of the note purple`() {
        MarkPalette.colors.forEach {
            assertTrue(it.key, distance(hue(it.badge), hue(NoteBadge)) >= 40f)
            assertTrue(it.key, distance(hue(it.onDarkCard), hue(noteGlyphColor(false, true))) >= 40f)
        }
    }

    /** Quien actualiza ve sus guardias con los mismos colores de siempre. */
    @Test fun `the guard marks keep their orange and blue`() {
        assertEquals(GuardDayBadge, MarkPalette.of(GuardShift.DAY.color).badge)
        assertEquals(GuardNightBadge, MarkPalette.of(GuardShift.NIGHT.color).badge)
        assertEquals(MarkPalette.neutral, MarkPalette.of("no existe"))
    }
}
