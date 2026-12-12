package io.github.yeiner00.rolendario

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.test.espresso.Espresso
import androidx.compose.ui.semantics.SemanticsActions
import androidx.test.core.app.ApplicationProvider
import io.github.yeiner00.rolendario.data.repository.ShiftRepository
import io.github.yeiner00.rolendario.ui.theme.RolendarioTheme
import io.github.yeiner00.rolendario.ui.viewmodel.ControlledShiftConfigDao
import io.github.yeiner00.rolendario.ui.viewmodel.MainViewModel
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import io.github.yeiner00.rolendario.ui.screens.assertSegmentDays
import io.github.yeiner00.rolendario.ui.screens.setSegmentDays
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NavigationRegressionTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private fun viewModel(): MainViewModel {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val prefs = app.getSharedPreferences("navigation-regression", 0)
        prefs.edit().clear().putBoolean(MainViewModel.KEY_WELCOME_DONE, true).commit()
        return MainViewModel(app, ShiftRepository(ControlledShiftConfigDao()), prefs, savedStateHandle = androidx.lifecycle.SavedStateHandle())
    }

    private fun systemBack() {
        Espresso.pressBack()
        rule.waitForIdle()
    }

    @Test fun `restoration retains settings destination draft and nested system back order`() {
        val vm = viewModel()
        val selected = LocalDate.of(2026, 5, 19)
        vm.selectMonth(java.time.YearMonth.from(selected))
        vm.selectDate(selected)
        val restoration = StateRestorationTester(rule)
        restoration.setContent { RolendarioTheme { RolendarioApp(vm) } }
        rule.onNodeWithTag("more_options_button").performClick()
        rule.onNodeWithTag("settings_button").performClick()
        rule.setSegmentDays(0, 9)

        restoration.emulateSavedInstanceStateRestore()
        rule.assertSegmentDays(0, 9)
        systemBack()
        rule.onNodeWithTag("month_pager").assertIsDisplayed()
        rule.onNodeWithTag("back_button").assertDoesNotExist()
        assertEquals(java.time.YearMonth.from(selected), vm.currentMonth.value)
        assertEquals(selected, vm.selectedDate.value)
    }

    @Test fun `arrow return removes settings state and keeps the selected month`() {
        val vm = viewModel()
        val month = vm.currentMonth.value.plusMonths(3)
        vm.selectMonth(month)
        rule.setContent { RolendarioTheme { RolendarioApp(vm) } }
        repeat(2) {
            rule.onNodeWithTag("more_options_button").performClick()
            rule.onNodeWithTag("settings_button").performClick()
            rule.assertSegmentDays(0, 8)
            rule.setSegmentDays(0, 9)
            rule.onNodeWithTag("cancel_settings_button").performClick()
            rule.onNodeWithTag("month_pager").assertIsDisplayed()
            rule.onNodeWithTag("options_menu").assertDoesNotExist()
            assertEquals(month, vm.currentMonth.value)
        }
    }

    @Test fun `repeated settings taps create only one destination`() {
        val vm = viewModel()
        rule.setContent { RolendarioTheme { RolendarioApp(vm) } }
        rule.waitForIdle()
        rule.onNodeWithTag("settings_button").assertDoesNotExist()
        rule.onNodeWithTag("more_options_button").performClick()
        rule.onNodeWithTag("settings_button").assertIsDisplayed()
        rule.onNodeWithTag("month_pager").assertIsDisplayed()
        val click = rule.onNodeWithTag("settings_button").fetchSemanticsNode().config[SemanticsActions.OnClick].action!!
        rule.mainClock.autoAdvance = false
        rule.runOnUiThread { check(click()); check(click()) }
        rule.mainClock.advanceTimeBy(500)
        rule.mainClock.autoAdvance = true
        rule.onNodeWithTag("cancel_settings_button").performClick()
        rule.onNodeWithTag("settings_dialog").assertDoesNotExist()
        rule.onNodeWithTag("segment_days_0").assertDoesNotExist()
        rule.onNodeWithTag("month_pager").assertIsDisplayed()
        rule.onNodeWithTag("back_button").assertDoesNotExist()
        rule.onNodeWithTag("more_options_button").performClick()
        rule.onNodeWithTag("settings_button").performClick()
        rule.onNodeWithTag("settings_dialog").assertIsDisplayed()
        rule.assertSegmentDays(0, 8)
    }

    @Test fun `back dismisses options without leaving the calendar`() {
        val vm = viewModel()
        val selected = vm.selectedDate.value
        rule.setContent { RolendarioTheme { RolendarioApp(vm) } }
        rule.onNodeWithTag("more_options_button").performClick()
        rule.onNodeWithTag("settings_button").assertIsDisplayed()
        Espresso.pressBack()
        rule.waitForIdle()
        rule.onNodeWithTag("options_menu").assertDoesNotExist()
        rule.onNodeWithTag("month_pager").assertIsDisplayed()
        rule.onNodeWithTag("more_options_button").assertIsDisplayed()
        assertEquals(selected, vm.selectedDate.value)
    }
}
