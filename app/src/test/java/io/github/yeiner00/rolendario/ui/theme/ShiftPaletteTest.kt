package io.github.yeiner00.rolendario.ui.theme

import org.junit.Assert.assertTrue
import org.junit.Test

class ShiftPaletteTest {
    @Test
    fun `work text on work bg meets 4_5 to 1`() {
        assertTrue(ShiftPalette.contrastRatio(ShiftPalette.WorkBgArgb, ShiftPalette.WorkTextArgb) >= 4.5)
    }

    @Test
    fun `free text on free bg meets 4_5 to 1`() {
        assertTrue(ShiftPalette.contrastRatio(ShiftPalette.FreeBgArgb, ShiftPalette.FreeTextArgb) >= 4.5)
    }
}
