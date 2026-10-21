package com.example.ui.theme

import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CalendarAppearanceTest {
    @Test fun `block emphasis preserves readable numbers and selected day borders in every theme`() {
        for (theme in ThemeMode.entries) {
            val palette = themeDefinition(theme).calendar
            for ((background, text, border) in listOf(
                Triple(palette.work, palette.workText, palette.selection),
                Triple(palette.free, palette.freeText, palette.selectionOnFree)
            )) {
                val highlighted = shiftBlockColor(background, 1f)
                assertEquals(background, shiftBlockColor(background, 0f))
                assertTrue("${theme.name}: visible brightness", highlighted.luminance() > background.luminance())
                assertTrue("${theme.name}: highlighted text", ShiftPalette.contrastRatio(highlighted.toArgb(), text.toArgb()) >= 4.5)
                assertTrue("${theme.name}: highlighted selection", ShiftPalette.contrastRatio(highlighted.toArgb(), border.toArgb()) >= 3.0)
            }
        }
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
