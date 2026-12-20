package io.github.yeiner00.rolendario.ui.screens

import android.app.Application
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import io.github.yeiner00.rolendario.data.entity.ShiftConfig
import io.github.yeiner00.rolendario.data.repository.ShiftRepository
import io.github.yeiner00.rolendario.ui.theme.RolendarioTheme
import io.github.yeiner00.rolendario.ui.viewmodel.ControlledShiftConfigDao
import io.github.yeiner00.rolendario.ui.viewmodel.MainViewModel
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.YearMonth

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "+w360dp-h800dp-mdpi")
class CalendarCompatibilityTest {
    @get:Rule val rule = createComposeRule()

    private fun vm(): MainViewModel {
        val app = ApplicationProvider.getApplicationContext<Application>()
        return MainViewModel(app, ShiftRepository(ControlledShiftConfigDao()),
            app.getSharedPreferences("phase3-calendar", 0), savedStateHandle = androidx.lifecycle.SavedStateHandle(),
            // Las fechas de pago son del Gobierno de Costa Rica: solo existen con sus feriados.
            phoneCountryProvider = { "CR" })
    }
    private fun day(number: Int) = SemanticsMatcher("calendar day $number") {
        it.config.getOrElse(SemanticsProperties.ContentDescription) { emptyList() }
            .any { description -> description.startsWith("Día $number,") }
    }

    @Test fun `adjacent dates announce their month year custom label and selection`() {
        val selected = mutableStateOf(LocalDate.of(2026, 9, 1))
        val config = ShiftConfig.DEFAULT.copy(workLabel = "Guardia", freeLabel = "Descanso")
        rule.setContent { RolendarioTheme {
            CalendarDaysGrid(YearMonth.of(2026, 9), selected.value, config, false, { selected.value = it })
        } }
        val previousMonth = rule.onNode(day(31))
        val description = previousMonth.fetchSemanticsNode().config[SemanticsProperties.ContentDescription].joinToString()
        assertTrue(description, description.contains("agosto de 2026"))
        assertTrue(description, description.contains("Descanso"))
        previousMonth.performClick().assertIsSelected()
        assertEquals(LocalDate.of(2026, 8, 31), selected.value)
    }

    @Test fun `visible panel exposes close and reachable size actions without a tap action`() {
        val vm = vm()
        rule.setContent { RolendarioTheme { MainScreen(vm) } }
        fun action(label: String) {
            val matcher = SemanticsMatcher("action $label") {
                it.config.getOrElse(SemanticsActions.CustomActions) { emptyList() }.any { action -> action.label == label }
            }
            val action = rule.onNode(matcher).fetchSemanticsNode().config[SemanticsActions.CustomActions]
                .single { it.label == label }
            rule.runOnUiThread { assertTrue(action.action()) }
            rule.waitForIdle()
        }
        action("Ampliar detalle del día")
        action("Reducir detalle del día")
        action("Ocultar detalle del día")
        rule.onNodeWithTag("day_panel_handle").assert(SemanticsMatcher.keyNotDefined(SemanticsActions.OnClick))
        action("Mostrar detalle del día")
        rule.onNodeWithTag("day_detail_panel").assertIsDisplayed()
    }

    @Test fun `legend hides unavailable payments and keeps the visible labels centered`() {
        val vm = vm()
        vm.selectMonth(YearMonth.of(2026, 12))
        rule.setContent { RolendarioTheme { MainScreen(vm) } }
        // La muestra de color (10dp + 4dp) precede al texto del primer elemento.
        val swatch = with(rule.density) { 14.dp.toPx() }
        // El detalle del día también nombra el estado: medir solo la leyenda.
        val inLegend = hasAnyAncestor(hasTestTag("calendar_legend"))
        fun assertCentered(last: String) {
            val legend = rule.onNodeWithTag("calendar_legend").fetchSemanticsNode().boundsInRoot
            val first = rule.onNode(hasTextExactly("Trabajo") and inLegend).fetchSemanticsNode().boundsInRoot
            val end = rule.onNode(hasTextExactly(last) and inLegend).fetchSemanticsNode().boundsInRoot
            assertEquals("El grupo visible queda centrado", legend.center.x, (first.left - swatch + end.right) / 2f, 2f)
        }
        rule.onNode(hasTextExactly("Pago")).assertIsDisplayed()
        rule.onNodeWithText("Pago 2026").assertDoesNotExist()
        assertCentered("Pago")
        for (year in listOf(2028, 2025)) {
            rule.runOnIdle { vm.selectMonth(YearMonth.of(year, 2)) }
            rule.onNode(hasTextExactly("Pago")).assertDoesNotExist()
            rule.onNodeWithText("Pagos: sin datos").assertDoesNotExist()
            // Febrero no tiene feriados en Costa Rica: la leyenda tampoco los muestra.
            rule.onNode(hasTextExactly("Feriado")).assertDoesNotExist()
            assertCentered("Libre")
        }
        rule.runOnIdle { vm.selectMonth(YearMonth.of(2026, 9)) }
        rule.onNode(hasTextExactly("Pago")).assertIsDisplayed()
        // Otras pruebas comparten la base de datos de la app y pueden dejar notas en
        // septiembre de 2026: entonces "Nota" es la última etiqueta del grupo.
        assertCentered(if (rule.onAllNodes(hasTextExactly("Nota")).fetchSemanticsNodes().isNotEmpty()) "Nota" else "Pago")
    }

    @Test
    @Config(qualifiers = "+w900dp-h900dp-mdpi")
    fun `wide layout shows calendar beside details and selection remains functional`() {
        val vm = vm()
        vm.selectMonth(YearMonth.of(2026, 9))
        rule.setContent { RolendarioTheme { MainScreen(vm) } }
        val grid = rule.onNodeWithTag("calendar_grid").fetchSemanticsNode().boundsInRoot
        val detail = rule.onNodeWithTag("day_detail_panel").fetchSemanticsNode().boundsInRoot
        assertTrue("Must exercise the wide branch", grid.right <= detail.left)
        assertTrue(grid.height > 0f && detail.height > 0f)
        rule.onNodeWithTag("day_panel").assertDoesNotExist()
        rule.onNode(day(15)).performClick()
        assertEquals(LocalDate.of(2026, 9, 15), vm.selectedDate.value)
        rule.onNodeWithText("Martes 15 sep", substring = true).assertIsDisplayed()
        rule.onNodeWithTag("month_pager").performTouchInput { swipeLeft() }
        rule.waitForIdle()
        assertEquals(YearMonth.of(2026, 10), vm.currentMonth.value)
        rule.onNodeWithContentDescription("Calendario de octubre de 2026").assertIsDisplayed()
    }

    @Test fun `year view selects across years and closing preserves the month`() {
        val vm = vm()
        vm.selectMonth(YearMonth.of(2026, 12))
        rule.setContent { RolendarioTheme { MainScreen(vm) } }
        rule.onNodeWithContentDescription("Seleccionar mes y año actual").performClick()
        rule.onNodeWithTag("year_view").assertExists()
        rule.onNodeWithContentDescription("Año siguiente").performClick()
        rule.onNodeWithTag("year_view_title").assertTextEquals("2027")
        rule.onNodeWithContentDescription("Febrero de 2027").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("year_view").assertDoesNotExist()
        assertEquals(YearMonth.of(2027, 2), vm.currentMonth.value)
        rule.onNodeWithContentDescription("Calendario de febrero de 2027").assertIsDisplayed()

        rule.onNodeWithContentDescription("Seleccionar mes y año actual").performClick()
        rule.onNodeWithContentDescription("Año anterior").performClick()
        rule.onNodeWithTag("year_view_title").assertTextEquals("2026")
        rule.onNodeWithContentDescription("Cerrar vista de año").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("year_view").assertDoesNotExist()
        assertEquals(YearMonth.of(2027, 2), vm.currentMonth.value)
        rule.onNodeWithContentDescription("Calendario de febrero de 2027").assertIsDisplayed()
    }

    @Test fun `year view hides the calendar from accessibility and jumps back to the current year`() {
        val vm = vm()
        rule.setContent { RolendarioTheme { MainScreen(vm) } }
        val today = vm.today.value
        rule.onNodeWithContentDescription("Seleccionar mes y año actual").performClick()
        rule.onNodeWithTag("month_pager").assertDoesNotExist()
        rule.onNodeWithContentDescription("Ir al año actual").assertDoesNotExist()
        repeat(3) { rule.onNodeWithContentDescription("Año siguiente").performClick() }
        rule.onNodeWithTag("year_view_title").assertTextEquals((today.year + 3).toString())
        rule.onNodeWithContentDescription("Ir al año actual").performClick()
        rule.onNodeWithTag("year_view_title").assertTextEquals(today.year.toString())
        rule.onNodeWithTag("year_month_${YearMonth.from(today)}").assertIsDisplayed()
    }
}
