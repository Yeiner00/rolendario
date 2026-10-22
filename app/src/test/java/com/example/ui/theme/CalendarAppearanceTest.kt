package com.example.ui.theme

import androidx.compose.ui.graphics.toArgb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CalendarAppearanceTest {
    @Test fun `block emphasis preserves readable numbers and selected day borders in every theme`() {
        for (theme in ThemeMode.entries) {
            val palette = themeDefinition(theme).calendar
            for (isWork in listOf(true, false)) {
                val markers = palette.oppositeShiftColors(isWork)
                val background = if (isWork) palette.work else palette.free
                val text = if (isWork) palette.workText else palette.freeText
                assertEquals(if (isWork) palette.free else palette.work, markers.background)
                assertTrue("${theme.name}: period outline",
                    ShiftPalette.contrastRatio(background.toArgb(), markers.background.toArgb()) >= 3.0)
                assertTrue("${theme.name}: unaltered day number",
                    ShiftPalette.contrastRatio(background.toArgb(), text.toArgb()) >= 4.5)
                assertTrue("${theme.name}: period outline on adjacent month gray",
                    ShiftPalette.contrastRatio(palette.outsideMonth.toArgb(), markers.outsideMonthOutline.toArgb()) >= 3.0)
            }
        }
    }

    @Test fun `rest block stays visible over adjacent month gray in the reported navy theme`() {
        val palette = themeDefinition(ThemeMode.NAVY_GOLD).calendar
        val markers = palette.oppositeShiftColors(isWork = false)
        assertTrue("El borde azul de la captura se pierde sobre el gris",
            ShiftPalette.contrastRatio(palette.outsideMonth.toArgb(), palette.work.toArgb()) < 3.0)
        assertEquals("Fuera del mes se conserva un color del tema que contraste", palette.free, markers.outsideMonthOutline)
        assertEquals("En el mes visible el período libre conserva el contorno contrario", palette.work, markers.background)
    }

    @Test fun `shift numbers and add action keep readable contrast in both themes`() {
        for (theme in ThemeMode.entries) {
            val palette = themeDefinition(theme).calendar
            assertTrue(ShiftPalette.contrastRatio(palette.work.toArgb(), palette.workText.toArgb()) >= 4.5)
            assertTrue(ShiftPalette.contrastRatio(palette.free.toArgb(), palette.freeText.toArgb()) >= 4.5)
            assertTrue(ShiftPalette.contrastRatio(palette.add.toArgb(), palette.onAdd.toArgb()) >= 4.5)
            assertTrue("${theme.name}: work selection", ShiftPalette.contrastRatio(palette.work.toArgb(), palette.selection.toArgb()) >= 3.0)
            assertTrue("${theme.name}: free selection", ShiftPalette.contrastRatio(palette.free.toArgb(), palette.selectionOnFree.toArgb()) >= 3.0)
        }
    }
}
