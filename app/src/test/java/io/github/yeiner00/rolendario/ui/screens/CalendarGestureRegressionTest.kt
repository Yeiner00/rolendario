package io.github.yeiner00.rolendario.ui.screens

import android.app.Application
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.core.app.ApplicationProvider
import io.github.yeiner00.rolendario.ui.theme.RolendarioTheme
import io.github.yeiner00.rolendario.ui.viewmodel.MainViewModel
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.YearMonth

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CalendarGestureRegressionTest {
    @get:Rule val rule = createComposeRule()

    private fun viewModel(): MainViewModel {
        val app = ApplicationProvider.getApplicationContext<Application>()
        app.getSharedPreferences(MainViewModel.PREFS_NAME, 0).edit().clear()
            .putBoolean(MainViewModel.KEY_WELCOME_DONE, true).commit()
        return MainViewModel(app, savedStateHandle = androidx.lifecycle.SavedStateHandle())
    }

    @Test
    fun rapidSwipesAcrossNewYearKeepTheGridAndTitleTogether() {
        val vm = viewModel()
        val december = YearMonth.of(2026, 12)
        vm.selectMonth(december)
        val selected = vm.selectedDate.value
        rule.setContent { RolendarioTheme { MainScreen(vm) } }
        rule.waitForIdle()
        val pager = rule.onNodeWithTag("month_pager")
        rule.mainClock.autoAdvance = false
        try {
            // Mismo recorrido que en el teléfono. Invertir antes de que termine el ajuste.
            repeat(8) { index ->
                val forward = index % 2 == 0
                pager.performTouchInput {
                    val from = Offset(width * .81f, centerY)
                    val to = Offset(width * .16f, centerY)
                    if (forward) swipe(from, to, 360) else swipe(to, from, 360)
                }
                rule.mainClock.advanceTimeBy(80)
                rule.onNodeWithTag("header_month", useUnmergedTree = true)
                    .assertTextEquals(if (forward) "Enero" else "Diciembre")
                rule.onNodeWithTag("header_year", useUnmergedTree = true)
                    .assertTextEquals(if (forward) "2027" else "2026")
            }
        } finally {
            rule.mainClock.autoAdvance = true
        }
        rule.waitForIdle()
        assertEquals(december, vm.currentMonth.value)
        assertEquals(selected, vm.selectedDate.value)
        rule.onNodeWithContentDescription("Día 15, diciembre de 2026,", substring = true).assertIsDisplayed()
    }

    @Test
    fun `restored pager cannot overwrite a newer month or oscillate`() {
        val vm = viewModel()
        val visible = mutableStateOf(true)
        rule.setContent {
            val holder = rememberSaveableStateHolder()
            RolendarioTheme {
                if (visible.value) holder.SaveableStateProvider("calendar") {
                    MainScreen(vm)
                }
            }
        }
        rule.waitForIdle()
        rule.runOnIdle { visible.value = false }
        rule.waitForIdle()
        val target = YearMonth.now().plusMonths(1)
        rule.runOnIdle { vm.selectMonth(target) }
        rule.mainClock.autoAdvance = false
        rule.runOnUiThread { visible.value = true }
        rule.mainClock.advanceTimeBy(800)
        repeat(8) {
            rule.mainClock.advanceTimeBy(100)
            rule.runOnUiThread { assertEquals(target, vm.currentMonth.value) }
        }
        rule.mainClock.autoAdvance = true
        rule.onNodeWithTag("month_pager").performTouchInput { swipeLeft() }
        rule.waitForIdle()
        assertEquals(target.plusMonths(1), vm.currentMonth.value)
    }

    @Test
    fun `month requested during a finger drag is applied after release`() {
        val vm = viewModel()
        rule.setContent { RolendarioTheme { MainScreen(vm) } }
        rule.waitForIdle()
        val target = YearMonth.now().plusMonths(6)
        rule.onNodeWithTag("month_pager").performTouchInput {
            down(center)
            moveTo(Offset(centerX - width * 0.3f, centerY), 300)
        }
        rule.runOnUiThread { vm.selectMonth(target) }
        rule.mainClock.advanceTimeBy(32)
        rule.onNodeWithTag("month_pager").performTouchInput { up() }
        rule.waitForIdle()
        assertEquals(target, vm.currentMonth.value)
        // Also inspect the visible grid, rather than trusting only the header/VM.
        rule.onNodeWithTag("month_pager").performTouchInput { swipeLeft() }
        rule.waitForIdle()
        assertEquals(target.plusMonths(1), vm.currentMonth.value)
    }

    @Test
    fun `finger interruption of programmatic animation keeps synchronization alive`() {
        val vm = viewModel()
        rule.setContent { RolendarioTheme { MainScreen(vm) } }
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
        rule.runOnUiThread { vm.selectMonth(vm.currentMonth.value.plusMonths(1)) }
        rule.mainClock.advanceTimeBy(96)
        rule.onNodeWithTag("month_pager").performTouchInput { swipeRight() }
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        val target = YearMonth.now().plusMonths(6)
        rule.runOnIdle { vm.selectMonth(target) }
        rule.waitForIdle()
        rule.onNodeWithTag("month_pager").performTouchInput { swipeLeft() }
        rule.waitForIdle()
        assertEquals(target.plusMonths(1), vm.currentMonth.value)
    }

    @Test
    fun `latest month request wins while a previous animation is running`() {
        val vm = viewModel()
        rule.setContent { RolendarioTheme { MainScreen(vm) } }
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
        rule.runOnUiThread { vm.selectMonth(vm.currentMonth.value.plusMonths(1)) }
        rule.mainClock.advanceTimeBy(64)
        val target = YearMonth.now().plusMonths(8)
        rule.runOnUiThread { vm.selectMonth(target) }
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        assertEquals(target, vm.currentMonth.value)
        rule.onNodeWithTag("month_pager").performTouchInput { swipeRight() }
        rule.waitForIdle()
        assertEquals(target.minusMonths(1), vm.currentMonth.value)
    }

    @Test
    fun `settings arrow return during month animation keeps calendar stable`() {
        val vm = viewModel()
        rule.setContent { RolendarioTheme { io.github.yeiner00.rolendario.RolendarioApp(vm) } }
        rule.waitForIdle()
        val target = vm.currentMonth.value.plusMonths(1)
        rule.mainClock.autoAdvance = false
        rule.runOnUiThread { vm.selectMonth(target) }
        rule.mainClock.advanceTimeBy(32)
        rule.onNodeWithTag("more_options_button").performClick()
        rule.mainClock.advanceTimeBy(32)
        rule.onNodeWithTag("settings_button").performClick()
        rule.mainClock.advanceTimeBy(500)
        rule.onNodeWithTag("cancel_settings_button").performClick()
        rule.mainClock.advanceTimeBy(800)
        repeat(6) {
            rule.mainClock.advanceTimeBy(100)
            rule.runOnUiThread { assertEquals(target, vm.currentMonth.value) }
        }
        rule.mainClock.autoAdvance = true
        repeat(3) {
            rule.onNodeWithTag("month_pager").performTouchInput { swipeRight() }
            rule.waitForIdle()
            assertEquals(target.minusMonths(it + 1L), vm.currentMonth.value)
            rule.onNodeWithTag("more_options_button").performClick()
            rule.onNodeWithTag("settings_button").performClick()
            rule.onNodeWithTag("cancel_settings_button").performClick()
            rule.waitForIdle()
            assertEquals(target.minusMonths(it + 1L), vm.currentMonth.value)
        }
    }

    @Test
    fun `selecting a day preserves the existing cell node`() {
        val selected = mutableStateOf(java.time.LocalDate.of(2026, 9, 10))
        val other = java.time.LocalDate.of(2026, 9, 11)
        rule.setContent {
            RolendarioTheme {
                CalendarDaysGrid(YearMonth.of(2026, 9), selected.value,
                    io.github.yeiner00.rolendario.data.entity.ShiftConfig.DEFAULT, true, { selected.value = it })
            }
        }
        val matcher = SemanticsMatcher("day 11") {
            it.config.getOrElse(androidx.compose.ui.semantics.SemanticsProperties.ContentDescription) { emptyList() }
                .any { text -> text.startsWith("Día 11,") }
        }
        val before = rule.onNode(matcher).fetchSemanticsNode().id
        rule.runOnIdle { selected.value = other }
        assertEquals(before, rule.onNode(matcher).fetchSemanticsNode().id)
    }
}
