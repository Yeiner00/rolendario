package io.github.yeiner00.rolendario.ui.screens

import androidx.compose.ui.graphics.toArgb
import io.github.yeiner00.rolendario.ui.theme.ShiftPalette
import io.github.yeiner00.rolendario.ui.theme.ThemeMode
import io.github.yeiner00.rolendario.ui.theme.themeDefinition
import org.junit.Assert.assertTrue
import org.junit.Test

class SelectionNumberContrastTest {
    @Test fun `selected day number stays readable on its circle in every theme`() {
        for (theme in ThemeMode.entries) {
            val palette = themeDefinition(theme).calendar
            val cases = listOf(
                palette.selection to palette.work,
                palette.selectionOnFree to palette.free,
                palette.selection to palette.outsideMonth
            )
            for ((fill, cell) in cases) {
                val number = numberOnSelection(fill, cell)
                assertTrue("${theme.name}: número sobre la selección",
                    ShiftPalette.contrastRatio(fill.toArgb(), number.toArgb()) >= 4.5)
            }
        }
    }
}
