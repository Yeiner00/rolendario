package io.github.yeiner00.rolendario.ui.screens

import io.github.yeiner00.rolendario.data.entity.copyRole
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import io.github.yeiner00.rolendario.data.entity.DayNote
import io.github.yeiner00.rolendario.data.entity.ShiftConfig
import io.github.yeiner00.rolendario.ui.theme.ThemeMode
import io.github.yeiner00.rolendario.ui.theme.themeDefinition
import io.github.yeiner00.rolendario.ui.theme.RolendarioTheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import java.time.YearMonth

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "+w360dp-h800dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OledThemeRenderingTest {
    @get:Rule val rule = createComposeRule()

    private fun day(date: LocalDate) = hasContentDescription(
        "Día ${date.dayOfMonth}, ${date.month.getDisplayName(java.time.format.TextStyle.FULL, appLocale)} de ${date.year},",
        substring = true)

    private fun node(tag: String, date: LocalDate) = rule.onNode(
        hasTestTag(tag) and hasAnyAncestor(day(date)), useUnmergedTree = true)

    private fun numberColor(date: LocalDate): Color {
        val layouts = mutableListOf<TextLayoutResult>()
        node("day_number", date).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { check(it(layouts)) }
        return layouts.single().layoutInput.style.color
    }

    @Test fun `OLED cells are black without block outlines while selection and shifts remain visible`() {
        val selected = mutableStateOf(LocalDate.of(2026, 9, 10))
        val palette = themeDefinition(ThemeMode.OLED_BLACK).calendar
        rule.setContent { RolendarioTheme(ThemeMode.OLED_BLACK) {
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                CalendarDaysGrid(YearMonth.of(2026, 9), selected.value,
                    ShiftConfig.DEFAULT.copyRole(referenceDate = "2026-09-01"), false,
                    { selected.value = it }, today = LocalDate.of(2026, 9, 20))
            }
        } }
        val freeDay = LocalDate.of(2026, 9, 11)
        val pixels = node("day_surface", freeDay).captureToImage().toPixelMap()
        // Inspeccionar los bordes detecta también un contorno tenue del bloque.
        for (y in 8 until pixels.height - 8) {
            for (x in 0..4) assertEquals("Borde izquierdo ($x,$y)", Color.Black, pixels[x, y])
            for (x in pixels.width - 5 until pixels.width) assertEquals("Borde derecho ($x,$y)", Color.Black, pixels[x, y])
        }
        val selectedPixels = node("day_surface", selected.value).captureToImage().toPixelMap()
        // Selección como círculo detrás del número: la celda sigue negra debajo.
        val circleX = selectedPixels.width / 2 - with(rule.density) { 11.dp.roundToPx() }
        val circleY = with(rule.density) { (6.dp + 10.dp).roundToPx() }
        assertEquals(palette.selectionOnFree, selectedPixels[circleX, circleY])
        assertEquals(Color.Black, selectedPixels[selectedPixels.width / 2, selectedPixels.height - 4])
        assertEquals(palette.workText, numberColor(LocalDate.of(2026, 9, 2)))
        assertEquals(palette.freeText, numberColor(freeDay))
        assertEquals(Color.White, numberColor(selected.value))
        rule.runOnIdle { selected.value = LocalDate.of(2026, 8, 31) }
        assertEquals(Color.White, numberColor(selected.value))
        rule.onNode(day(selected.value)).assertIsSelected()
    }

    @Test fun `OLED day panel and note cards share the black background including holidays and payments`() {
        val date = mutableStateOf(LocalDate.of(2026, 9, 15))
        rule.setContent { RolendarioTheme(ThemeMode.OLED_BLACK) {
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                DayDetailPanel(date.value, ShiftConfig.DEFAULT, Modifier.height(420.dp),
                    notes = listOf(DayNote("oled", date.value.toString(), "Revisar equipo", "12:00")))
            }
        } }
        fun checkBlackCard(tag: String) {
            val pixels = rule.onNodeWithTag(tag, useUnmergedTree = true).captureToImage().toPixelMap()
            // Junto al borde derecho: en el centro de la fila hay texto.
            assertEquals("$tag debe integrarse en el fondo", Color.Black, pixels[pixels.width - 3, pixels.height / 2])
        }
        checkBlackCard("day_detail_panel")
        checkBlackCard("note_oled")
        checkBlackCard("holiday_card")
        rule.onNodeWithContentDescription("Feriado").assertIsDisplayed()
        rule.onNodeWithText("Revisar equipo", substring = true).assertIsDisplayed()
        rule.runOnIdle { date.value = LocalDate.of(2026, 9, 14) }
        checkBlackCard("pay_card")
        rule.onNodeWithContentDescription("Pago de salario").assertIsDisplayed()
    }
}
