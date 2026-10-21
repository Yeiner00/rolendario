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
                assertEquals(if (isWork) palette.free else palette.work, markers.background)
                assertEquals(if (isWork) palette.freeText else palette.workText, markers.content)
                assertTrue("${theme.name}: period and today marker",
                    ShiftPalette.contrastRatio(background.toArgb(), markers.background.toArgb()) >= 3.0)
                assertTrue("${theme.name}: today number",
                    ShiftPalette.contrastRatio(markers.background.toArgb(), markers.content.toArgb()) >= 4.5)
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
