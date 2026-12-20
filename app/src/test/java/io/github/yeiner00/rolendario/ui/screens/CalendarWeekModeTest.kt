package io.github.yeiner00.rolendario.ui.screens

import android.app.Application
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import io.github.yeiner00.rolendario.data.repository.ShiftRepository
import io.github.yeiner00.rolendario.ui.calendar.DayPanelAnchor
import io.github.yeiner00.rolendario.ui.theme.RolendarioTheme
import io.github.yeiner00.rolendario.ui.viewmodel.ControlledShiftConfigDao
import io.github.yeiner00.rolendario.ui.viewmodel.MainViewModel
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "+w393dp-h851dp-mdpi")
class CalendarWeekModeTest {
    @get:Rule val rule = createComposeRule()
    private lateinit var vm: MainViewModel
    private val today = LocalDate.of(2026, 11, 18)

    private fun show(anchor: DayPanelAnchor, selected: LocalDate = today, month: YearMonth = YearMonth.from(selected)) {
        val app = ApplicationProvider.getApplicationContext<Application>()
        vm = MainViewModel(app, ShiftRepository(ControlledShiftConfigDao()),
            app.getSharedPreferences("week_mode", 0).apply { edit().clear().commit() },
            clockProvider = { Clock.fixed(Instant.parse("2026-11-18T12:00:00Z"), ZoneOffset.UTC) },
            savedStateHandle = SavedStateHandle()).apply {
            rememberPanelAnchor(anchor)
            selectMonth(month)
            selectDate(selected)
        }
        rule.setContent { RolendarioTheme { MainScreen(vm) } }
        rule.waitForIdle()
    }

    @Test fun `week helpers start on sunday and keep the weekday`() {
        assertEquals(LocalDate.of(2026, 11, 15), weekStartOf(LocalDate.of(2026, 11, 18)))
        assertEquals(LocalDate.of(2026, 11, 15), weekStartOf(LocalDate.of(2026, 11, 15)))
        assertEquals(LocalDate.of(2026, 12, 2), sameWeekdayIn(LocalDate.of(2026, 11, 25), 1))
    }

    @Test fun `week focus keeps a visible selection, else today or the first day`() {
        val november = YearMonth.of(2026, 11)
        // Marcado dentro del mes, o en un día vecino que se ve en la cuadrícula.
        assertEquals(LocalDate.of(2026, 11, 25), weekFocusDate(LocalDate.of(2026, 11, 25), november, today))
        assertEquals(LocalDate.of(2026, 12, 3), weekFocusDate(LocalDate.of(2026, 12, 3), november, today))
        // Noviembre muestra cinco semanas, hasta el 5 de diciembre.
        assertEquals(today, weekFocusDate(LocalDate.of(2026, 12, 8), november, today))
        // Fuera de la cuadrícula: hoy en el mes de hoy, el día 1 en otro mes.
        assertEquals(today, weekFocusDate(LocalDate.of(2027, 1, 13), november, today))
        assertEquals(LocalDate.of(2027, 3, 1), weekFocusDate(today, YearMonth.of(2027, 3), today))
    }

    @Test fun `expanding in another month enters its first week and marks the first day`() {
        show(DayPanelAnchor.Normal)
        rule.onNodeWithTag("month_pager").performTouchInput { swipeLeft() }
        rule.waitForIdle()
        assertEquals(YearMonth.of(2026, 12), vm.currentMonth.value)
        rule.onNodeWithTag("month_pager").performTouchInput { swipeUp(durationMillis = 600) }
        rule.waitForIdle()
        rule.onNodeWithTag("week_pager").assertIsDisplayed()
        assertEquals(LocalDate.of(2026, 12, 1), vm.selectedDate.value)
        assertEquals(YearMonth.of(2026, 12), vm.currentMonth.value)
        rule.onNode(hasContentDescription("Día 1, diciembre de 2026", substring = true)).assertIsDisplayed()
        rule.onNodeWithTag("header_month", useUnmergedTree = true).assertTextEquals("Diciembre")
    }

    @Test fun `entering week mode in today's month without its selection goes to today`() {
        show(DayPanelAnchor.Expanded, selected = LocalDate.of(2027, 1, 13), month = YearMonth.of(2026, 11))
        rule.onNodeWithTag("week_pager").assertIsDisplayed()
        assertEquals(today, vm.selectedDate.value)
        rule.onNode(hasContentDescription("Día 18, noviembre de 2026", substring = true)).assertIsDisplayed()
        // El carrusel sigue desde la semana de entrada.
        rule.onNodeWithTag("week_pager").performTouchInput { swipeLeft() }
        rule.waitForIdle()
        assertEquals(LocalDate.of(2026, 11, 25), vm.selectedDate.value)
    }

    @Test fun `normal panel keeps swiping between months`() {
        show(DayPanelAnchor.Normal)
        rule.onNodeWithTag("week_pager").assertDoesNotExist()
        rule.onNodeWithTag("month_pager").performTouchInput { swipeLeft() }
        rule.waitForIdle()
        assertEquals(YearMonth.of(2026, 12), vm.currentMonth.value)
        assertEquals(today, vm.selectedDate.value)
    }

    @Test fun `expanded panel swipes week by week and follows the month`() {
        show(DayPanelAnchor.Expanded)
        val pager = rule.onNodeWithTag("week_pager").assertIsDisplayed()
        pager.performTouchInput { swipeLeft() }
        rule.waitForIdle()
        assertEquals(LocalDate.of(2026, 11, 25), vm.selectedDate.value)
        assertEquals(YearMonth.of(2026, 11), vm.currentMonth.value)

        // Cruzar de mes: el encabezado pasa a diciembre.
        pager.performTouchInput { swipeLeft() }
        rule.waitForIdle()
        assertEquals(LocalDate.of(2026, 12, 2), vm.selectedDate.value)
        assertEquals(YearMonth.of(2026, 12), vm.currentMonth.value)
        rule.onNodeWithTag("header_month", useUnmergedTree = true).assertTextEquals("Diciembre")

        pager.performTouchInput { swipeRight() }
        rule.waitForIdle()
        assertEquals(LocalDate.of(2026, 11, 25), vm.selectedDate.value)
        assertEquals(YearMonth.of(2026, 11), vm.currentMonth.value)
    }

    @Test fun `tapping a day in week mode selects it and today returns to the current week`() {
        show(DayPanelAnchor.Expanded, selected = LocalDate.of(2027, 1, 13))
        rule.onNode(hasContentDescription("Día 15, enero de 2027", substring = true)).performClick()
        assertEquals(LocalDate.of(2027, 1, 15), vm.selectedDate.value)
        rule.onNodeWithTag("today_button").performClick()
        rule.waitForIdle()
        assertEquals(today, vm.selectedDate.value)
        rule.onNode(hasContentDescription("Día 18, noviembre de 2026", substring = true)).assertIsDisplayed()
        rule.onNodeWithTag("week_pager").assertIsDisplayed()
    }

    @Test fun `dragging the panel down from week mode brings back the month`() {
        show(DayPanelAnchor.Expanded)
        rule.onNodeWithTag("week_pager").performTouchInput { swipeDown(durationMillis = 600) }
        rule.waitForIdle()
        rule.onNodeWithTag("week_pager").assertDoesNotExist()
        rule.onNode(hasContentDescription("Día 1, noviembre de 2026", substring = true)).assertIsDisplayed()
        rule.onNodeWithTag("month_pager").performTouchInput { swipeLeft() }
        rule.waitForIdle()
        assertEquals(YearMonth.of(2026, 12), vm.currentMonth.value)
    }
}
