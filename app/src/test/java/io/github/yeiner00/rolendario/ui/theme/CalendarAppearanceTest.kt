package io.github.yeiner00.rolendario.ui.theme

import androidx.compose.ui.graphics.Color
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
                val opposite = if (palette.flatSurfaces) {
                    if (isWork) palette.freeText else palette.workText
                } else if (isWork) palette.free else palette.work
                assertEquals(opposite, markers.background)
                assertTrue("${theme.name}: period outline",
                    ShiftPalette.contrastRatio(background.toArgb(), markers.background.toArgb()) >= 3.0)
                assertTrue("${theme.name}: unaltered day number",
                    ShiftPalette.contrastRatio(background.toArgb(), text.toArgb()) >= 4.5)
                assertTrue("${theme.name}: period outline on adjacent month gray",
                    ShiftPalette.contrastRatio(palette.outsideMonth.toArgb(), markers.outsideMonthOutline.toArgb()) >= 3.0)
            }
        }
    }

    @Test fun `adjacent month days stay readable and separate from the visible month`() {
        for (theme in ThemeMode.entries) {
            val palette = themeDefinition(theme).calendar
            assertTrue("${theme.name}: número fuera del mes",
                ShiftPalette.contrastRatio(palette.outsideMonth.toArgb(), palette.outsideMonthText.toArgb()) >= 3.0)
            if (palette.flatSurfaces) continue
            for (cell in listOf(palette.work, palette.free)) {
                assertTrue("${theme.name}: celda del mes contra fuera del mes",
                    ShiftPalette.contrastRatio(palette.outsideMonth.toArgb(), cell.toArgb()) >= 1.1)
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

    @Test fun `OLED theme shares pure black across calendar and day detail surfaces`() {
        val definition = themeDefinition(ThemeMode.OLED_BLACK)
        val palette = definition.calendar
        assertTrue(palette.isDark)
        for (color in listOf(definition.colors.background, definition.colors.surface,
            palette.work, palette.free, palette.outsideMonth)) {
            assertEquals(Color.Black, color)
        }
        assertTrue("Los turnos se distinguen por el número", palette.workText != palette.freeText)
        for (text in listOf(palette.workText, palette.freeText)) {
            assertTrue("Los números siguen siendo legibles sobre negro",
                ShiftPalette.contrastRatio(Color.Black.toArgb(), text.toArgb()) >= 4.5)
        }
        for (selection in listOf(palette.selection, palette.selectionOnFree)) {
            assertTrue("La selección se distingue del fondo negro",
                ShiftPalette.contrastRatio(Color.Black.toArgb(), selection.toArgb()) >= 3.0)
            assertTrue("El número blanco sigue siendo legible sobre la selección",
                ShiftPalette.contrastRatio(selection.toArgb(), Color.White.toArgb()) >= 4.5)
        }
    }

    @Test fun `navy gold uses an OLED black background while keeping its navy surfaces`() {
        val colors = themeDefinition(ThemeMode.NAVY_GOLD).colors
        assertEquals(Color.Black, colors.background)
        assertEquals(Color.Black, colors.surfaceContainerLowest)
        assertTrue("Los paneles siguen siendo marinos", colors.surface != Color.Black)
        assertTrue("El texto sigue legible sobre negro",
            ShiftPalette.contrastRatio(Color.Black.toArgb(), colors.onBackground.toArgb()) >= 4.5)
    }

    @Test fun `the day card of navy gold matches the days of other months and stays readable`() {
        val navy = themeDefinition(ThemeMode.NAVY_GOLD)
        val card = navy.calendar.dayCard!!
        assertEquals(navy.calendar.outsideMonth, card)
        listOf(navy.colors.onSurface, navy.colors.onSurfaceVariant).forEach {
            assertTrue(ShiftPalette.contrastRatio(card.toArgb(), it.toArgb()) >= 4.5)
        }
        (ThemeMode.entries - ThemeMode.NAVY_GOLD).forEach { assertEquals(null, themeDefinition(it).calendar.dayCard) }
    }

    @Test fun `only OLED uses flat surfaces and the current default is preserved`() {
        assertEquals(ThemeMode.NAVY_GOLD, ThemeMode.DEFAULT)
        for (theme in ThemeMode.entries) {
            val palette = themeDefinition(theme).calendar
            assertEquals(theme.name, theme == ThemeMode.OLED_BLACK, palette.flatSurfaces)
            for (isWork in listOf(true, false)) {
                val expected = if (palette.flatSurfaces) {
                    if (isWork) palette.workText else palette.freeText
                } else if (isWork) palette.work else palette.free
                assertEquals("${theme.name}: la leyenda conserva el color del turno",
                    expected, palette.shiftLegendColor(isWork))
            }
        }
    }

    @Test fun `day panel text and notice cards stay readable in every theme`() {
        fun ratio(a: Color, b: Color) = ShiftPalette.contrastRatio(a.toArgb(), b.toArgb())
        for (theme in ThemeMode.entries) {
            val definition = themeDefinition(theme)
            val panel = definition.calendar.outsideMonth
            val colors = definition.colors
            // Fecha relativa ("En 9 días"), mensaje vacío y error usan onSurfaceVariant sobre el panel.
            assertTrue("${theme.name}: texto secundario del panel",
                ratio(colors.onSurfaceVariant, panel) >= 4.5)
            assertTrue("${theme.name}: botón Reintentar", ratio(colors.onSurface, panel) >= 4.5)
            for ((name, card) in listOf(
                "feriado" to definition.calendar.holidayCardColors(panel, colors.onSurface),
                "pago" to definition.calendar.payCardColors(panel, colors.onSurface)
            )) {
                assertTrue("${theme.name}: texto de $name", ratio(card.content, card.container) >= 4.5)
                assertTrue("${theme.name}: ícono de $name", ratio(card.icon, card.container) >= 3.0)
            }
        }
    }
}
