package com.example.ui.theme

import androidx.compose.ui.graphics.toArgb
import org.junit.Assert.assertTrue
import org.junit.Test

class CalendarAppearanceTest {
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
