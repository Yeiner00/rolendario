package io.github.yeiner00.rolendario.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import io.github.yeiner00.rolendario.data.ShiftConfigRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Paleta de estados: trabajo y libre de siempre más cuatro adicionales legibles en cada tema. */
class StatePaletteTest {
    private fun contrast(a: Color, b: Color) = ShiftPalette.contrastRatio(a.toArgb(), b.toArgb())

    @Test fun `work and free keep the colors every theme already had`() {
        for (theme in ThemeMode.entries) {
            val palette = themeDefinition(theme).calendar
            assertEquals(StateColors(palette.work, palette.workText), palette.stateColors(WORK_COLOR))
            assertEquals(StateColors(palette.free, palette.freeText), palette.stateColors(FREE_COLOR))
            assertEquals(palette.selection, palette.stateSelection(WORK_COLOR))
            assertEquals(palette.selectionOnFree, palette.stateSelection(FREE_COLOR))
            assertEquals(palette.oppositeShiftColors(true), palette.stateMarkers(WORK_COLOR, true))
            assertEquals(palette.shiftLegendColor(isWork = false), palette.stateLegendColor(FREE_COLOR))
        }
    }

    @Test fun `every state stays readable and selectable in every theme`() {
        for (theme in ThemeMode.entries) {
            val palette = themeDefinition(theme).calendar
            assertEquals(theme.name, ShiftConfigRules.PALETTE_SIZE - 2, palette.extraStates.size)
            for (index in 0 until ShiftConfigRules.PALETTE_SIZE) for (isWork in listOf(true, false)) {
                val state = palette.stateColors(index, isWork)
                val label = "${theme.name} estado $index"
                assertTrue("$label: número y letra", contrast(state.background, state.text) >= 4.5)
                assertTrue("$label: selección", contrast(state.background, palette.stateSelection(index, isWork)) >= 3.0)
                if (!palette.flatSurfaces) {
                    assertTrue("$label: contorno del bloque",
                        contrast(state.background, palette.stateMarkers(index, isWork).background) >= 3.0)
                }
            }
        }
    }

    @Test fun `the six states are told apart from each other`() {
        for (theme in ThemeMode.entries) {
            val palette = themeDefinition(theme).calendar
            // Con superficies uniformes se distinguen por el número; si no, por el fondo.
            val swatches = (0 until ShiftConfigRules.PALETTE_SIZE).map { palette.stateLegendColor(it) }
            for (i in swatches.indices) for (j in i + 1 until swatches.size) {
                assertTrue("${theme.name}: estados $i y $j", deltaE(swatches[i], swatches[j]) >= 20.0)
            }
        }
    }

    @Test fun `an index outside the palette falls back to its kind`() {
        val palette = themeDefinition(ThemeMode.DARK).calendar
        assertEquals(palette.stateColors(WORK_COLOR), palette.stateColors(9, isWork = true))
        assertEquals(palette.stateColors(FREE_COLOR), palette.stateColors(-1, isWork = false))
    }

    /** Distancia CIE76 en Lab: 20 o más se distingue a simple vista en una celda pequeña. */
    private fun deltaE(a: Color, b: Color): Double {
        fun lab(c: Color): DoubleArray {
            fun lin(v: Float) = if (v <= 0.04045f) v / 12.92 else Math.pow((v + 0.055) / 1.055, 2.4)
            val r = lin(c.red); val g = lin(c.green); val bl = lin(c.blue)
            val x = (r * 0.4124 + g * 0.3576 + bl * 0.1805) / 0.95047
            val y = r * 0.2126 + g * 0.7152 + bl * 0.0722
            val z = (r * 0.0193 + g * 0.1192 + bl * 0.9505) / 1.08883
            fun f(t: Double) = if (t > 0.008856) Math.cbrt(t) else 7.787 * t + 16.0 / 116
            return doubleArrayOf(116 * f(y) - 16, 500 * (f(x) - f(y)), 200 * (f(y) - f(z)))
        }
        val (l1, a1, b1) = lab(a).toList()
        val (l2, a2, b2) = lab(b).toList()
        return Math.sqrt((l1 - l2) * (l1 - l2) + (a1 - a2) * (a1 - a2) + (b1 - b2) * (b1 - b2))
    }
}
