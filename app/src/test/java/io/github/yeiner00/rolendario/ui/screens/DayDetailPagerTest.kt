package io.github.yeiner00.rolendario.ui.screens

import android.app.Application
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.dp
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
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "+w393dp-h851dp-mdpi")
class DayDetailPagerTest {
    @get:Rule val rule = createComposeRule()
    private lateinit var vm: MainViewModel

    private fun show(selected: LocalDate, anchor: DayPanelAnchor = DayPanelAnchor.Normal) {
        val app = ApplicationProvider.getApplicationContext<Application>()
        vm = MainViewModel(app, ShiftRepository(ControlledShiftConfigDao()),
            app.getSharedPreferences("day_pager", 0).apply { edit().clear().commit() },
            clockProvider = { Clock.fixed(Instant.parse("2026-11-18T12:00:00Z"), ZoneOffset.UTC) },
            savedStateHandle = SavedStateHandle()).apply {
            rememberPanelAnchor(anchor)
            selectMonth(YearMonth.from(selected))
            selectDate(selected)
        }
        rule.setContent { RolendarioTheme { MainScreen(vm) } }
        rule.waitForIdle()
    }

    private fun swipe(left: Boolean) {
        rule.onNodeWithTag("day_pager").performTouchInput { if (left) swipeLeft() else swipeRight() }
        rule.waitForIdle()
    }

    private fun assertDay(date: LocalDate, text: String) {
        assertEquals(date, vm.selectedDate.value)
        assertEquals(YearMonth.from(date), vm.currentMonth.value)
        rule.onNodeWithTag("day_detail_date", useUnmergedTree = true).assertTextEquals(text)
    }

    @Test fun `swiping the card goes day by day and keeps the panel where it was`() {
        show(LocalDate.of(2026, 11, 18))
        swipe(left = true)
        assertDay(LocalDate.of(2026, 11, 19), "Jueves 19 nov")
        rule.onNode(hasContentDescription("Día 19, noviembre de 2026", substring = true)).assertIsSelected()
        swipe(left = false)
        swipe(left = false)
        assertDay(LocalDate.of(2026, 11, 17), "Martes 17 nov")
        assertEquals(DayPanelAnchor.Normal, vm.restoredPanelAnchor)
    }

    @Test fun `crossing the end of the month takes the calendar along and back`() {
        show(LocalDate.of(2026, 11, 30))
        swipe(left = true)
        assertDay(LocalDate.of(2026, 12, 1), "Martes 1 dic")
        rule.onNodeWithTag("header_month", useUnmergedTree = true).assertTextEquals("Diciembre")
        swipe(left = false)
        assertDay(LocalDate.of(2026, 11, 30), "Lunes 30 nov")
        rule.onNodeWithTag("header_month", useUnmergedTree = true).assertTextEquals("Noviembre")
    }

    @Test fun `with the panel open the week follows the card`() {
        show(LocalDate.of(2026, 11, 21), DayPanelAnchor.Expanded)
        swipe(left = true)
        assertDay(LocalDate.of(2026, 11, 22), "Domingo 22 nov")
        rule.onNodeWithTag("week_pager").assertIsDisplayed()
        rule.onNode(hasContentDescription("Día 28, noviembre de 2026", substring = true)).assertIsDisplayed()
    }

    @Test fun `a tapped date replaces the visible card and swiping continues from it`() {
        show(LocalDate.of(2026, 11, 18))
        swipe(left = true)
        rule.onNode(hasContentDescription("Día 5, noviembre de 2026", substring = true)).performClick()
        rule.waitForIdle()
        assertDay(LocalDate.of(2026, 11, 5), "Jueves 5 nov")
        swipe(left = true)
        assertDay(LocalDate.of(2026, 11, 6), "Viernes 6 nov")
    }

    @Test fun `TalkBack can change the day without the gesture`() {
        show(LocalDate.of(2026, 11, 30))
        fun action(label: String) {
            val found = rule.onNodeWithTag("day_panel_controls").fetchSemanticsNode()
                .config[SemanticsActions.CustomActions].single { it.label == label }
            rule.runOnUiThread { assertTrue(found.action()) }
            rule.waitForIdle()
        }
        action("Día siguiente")
        assertDay(LocalDate.of(2026, 12, 1), "Martes 1 dic")
        action("Día anterior")
        assertDay(LocalDate.of(2026, 11, 30), "Lunes 30 nov")
    }

    @Test fun `a date that arrives during the gesture is the one that stays`() {
        val selected = mutableStateOf(LocalDate.of(2026, 11, 18))
        val changes = mutableListOf<LocalDate>()
        rule.setContent {
            DayDetailPager(selected.value, { changes += it; selected.value = it }, Modifier.height(100.dp)) { Text(it.toString()) }
        }
        val pager = rule.onNodeWithTag("day_pager")
        // Los vecinos se ven durante el arrastre, sin marcar nada todavía.
        pager.performTouchInput { down(center); moveBy(Offset(-60f, 0f), 200) }
        rule.waitForIdle()
        rule.onNodeWithText("2026-11-19").assertExists()
        assertEquals(emptyList<LocalDate>(), changes)
        pager.performTouchInput { moveBy(Offset(-220f, 0f), 400) }
        rule.waitForIdle()
        rule.runOnIdle { selected.value = LocalDate.of(2026, 12, 5) }
        pager.performTouchInput { advanceEventTime(300); up() }
        rule.waitForIdle()
        assertEquals(LocalDate.of(2026, 12, 5), selected.value)
        rule.onNodeWithText("2026-12-05").assertIsDisplayed()
        assertEquals(emptyList<LocalDate>(), changes)
    }
}
