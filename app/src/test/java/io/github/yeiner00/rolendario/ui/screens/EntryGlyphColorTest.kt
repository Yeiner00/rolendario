package io.github.yeiner00.rolendario.ui.screens

import androidx.compose.ui.graphics.toArgb
import io.github.yeiner00.rolendario.data.entity.GuardShift
import io.github.yeiner00.rolendario.ui.theme.ShiftPalette
import org.junit.Assert.assertTrue
import org.junit.Test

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
}
