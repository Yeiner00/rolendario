package io.github.yeiner00.rolendario

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ApplicationProvider
import io.github.yeiner00.rolendario.data.repository.ShiftRepository
import io.github.yeiner00.rolendario.ui.theme.CalendarAppearance
import io.github.yeiner00.rolendario.ui.theme.LocalCalendarAppearance
import io.github.yeiner00.rolendario.ui.theme.RolendarioTheme
import io.github.yeiner00.rolendario.ui.theme.ThemeMode
import io.github.yeiner00.rolendario.ui.theme.themeDefinition
import io.github.yeiner00.rolendario.ui.viewmodel.ControlledShiftConfigDao
import io.github.yeiner00.rolendario.ui.viewmodel.MainViewModel
import io.github.yeiner00.rolendario.utils.PayDayConfig
import java.time.YearMonth
import kotlinx.coroutines.cancel
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import androidx.test.espresso.Espresso

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ThemeMenuTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private fun openThemes() {
        rule.onNodeWithTag("more_options_button").performClick()
        rule.onNodeWithTag("themes_button").performClick()
        rule.onNodeWithTag("options_menu").assertDoesNotExist()
        rule.onNodeWithTag("theme_picker").assertIsDisplayed()
    }

    private fun choose(theme: ThemeMode) {
        openThemes()
        rule.onNodeWithTag("theme_choices").performScrollToNode(hasTestTag(theme.testTag))
        rule.onNodeWithTag(theme.testTag).performClick()
        rule.onNodeWithTag("theme_picker").assertIsDisplayed()
        rule.onNodeWithTag("save_theme_button").performClick()
        rule.onNodeWithTag("theme_picker").assertDoesNotExist()
    }

    @Test fun `menu changes whole theme closes and preserves calendar through navigation and restoration`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val prefs = app.getSharedPreferences("theme-menu", 0)
        prefs.edit().clear().putBoolean(MainViewModel.KEY_WELCOME_DONE, true).commit()
        val vm = MainViewModel(app, ShiftRepository(ControlledShiftConfigDao()), prefs, savedStateHandle = androidx.lifecycle.SavedStateHandle())
        val selected = java.time.LocalDate.of(2026, 10, 22)
        vm.selectDate(selected)
        vm.selectMonth(java.time.YearMonth.from(selected))
        lateinit var scheme: ColorScheme
        lateinit var appearance: CalendarAppearance
        val restoration = StateRestorationTester(rule)
        try {
            restoration.setContent {
                val mode by vm.themeMode.collectAsStateWithLifecycle()
                RolendarioTheme(theme = mode) {
                    val currentScheme = MaterialTheme.colorScheme
                    val currentAppearance = LocalCalendarAppearance.current
                    SideEffect { scheme = currentScheme; appearance = currentAppearance }
                    RolendarioApp(vm)
                }
            }
            rule.runOnIdle {
                assertEquals(ThemeMode.DARK, vm.themeMode.value)
                assertEquals(Color(0xFF141513), scheme.background)
            }
            choose(ThemeMode.LIGHT)
            rule.runOnIdle {
                assertEquals(ThemeMode.LIGHT, vm.themeMode.value)
                assertEquals(Color(0xFFF3EADD), scheme.background)
                assertFalse(appearance.isDark)
                assertEquals(Color(0xFF70502B), appearance.work)
            }
            openThemes()
            rule.onNodeWithTag("theme_choices").performScrollToNode(hasTestTag("theme_light"))
            rule.onNodeWithTag("theme_light").assertIsSelected()
            rule.onNodeWithTag("close_theme_picker").performClick()
            rule.onNodeWithTag("more_options_button").performClick()
            rule.onNodeWithTag("settings_button").performClick()
            rule.onNodeWithTag("settings_dialog").assertIsDisplayed()
            restoration.emulateSavedInstanceStateRestore()
            rule.onNodeWithTag("settings_dialog").assertIsDisplayed()
            rule.runOnIdle { assertEquals(Color(0xFFF3EADD), scheme.background) }
            rule.onNodeWithTag("cancel_settings_button").performClick()
            choose(ThemeMode.DARK)
            rule.onNodeWithTag("month_pager").assertIsDisplayed()
            rule.runOnIdle {
                assertEquals(ThemeMode.DARK, vm.themeMode.value)
                assertEquals(Color(0xFF141513), scheme.background)
                assertTrue(appearance.isDark)
                assertEquals(selected, vm.selectedDate.value)
                assertEquals(java.time.YearMonth.from(selected), vm.currentMonth.value)
            }
            val shownSchemes = mutableSetOf<Pair<Color, Color>>()
            val blackThemes = mutableSetOf<ThemeMode>()
            for (theme in ThemeMode.entries) {
                choose(theme)
                rule.runOnIdle {
                    assertEquals(theme, vm.themeMode.value)
                    assertEquals(theme.isDark, appearance.isDark)
                    assertEquals(themeDefinition(theme).colors.background, scheme.background)
                    shownSchemes.add(scheme.background to scheme.primary)
                    if (scheme.background == Color.Black) blackThemes.add(theme)
                    assertEquals(selected, vm.selectedDate.value)
                    assertEquals(java.time.YearMonth.from(selected), vm.currentMonth.value)
                }
                openThemes()
                rule.onNodeWithTag("theme_choices").performScrollToNode(hasTestTag(theme.testTag))
                rule.onNodeWithTag(theme.testTag).assertIsSelected()
                rule.onNodeWithTag("close_theme_picker").performClick()
            }
            // Cada tema se distingue por su fondo y su acento; solo los temas OLED comparten el negro.
            assertEquals(ThemeMode.entries.size, shownSchemes.size)
            assertEquals(setOf(ThemeMode.NAVY_GOLD, ThemeMode.OLED_BLACK), blackThemes)
        } finally {
            vm.viewModelScope.cancel()
        }
    }

    @Test fun `restored picker dismisses without changing the current theme`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val prefs = app.getSharedPreferences("theme-picker-dismiss", 0)
        prefs.edit().clear().putBoolean(MainViewModel.KEY_WELCOME_DONE, true).commit()
        val vm = MainViewModel(app, ShiftRepository(ControlledShiftConfigDao()), prefs, savedStateHandle = androidx.lifecycle.SavedStateHandle())
        val restoration = StateRestorationTester(rule)
        try {
            restoration.setContent {
                val theme by vm.themeMode.collectAsStateWithLifecycle()
                RolendarioTheme(theme = theme) { RolendarioApp(vm) }
            }
            openThemes()
            rule.onNodeWithTag("theme_choices").performScrollToNode(hasTestTag(ThemeMode.LIGHT.testTag))
            rule.onNodeWithTag(ThemeMode.LIGHT.testTag).performClick()
            rule.runOnIdle { assertEquals(ThemeMode.DEFAULT, vm.themeMode.value) }
            restoration.emulateSavedInstanceStateRestore()
            rule.onNodeWithTag("theme_picker").assertIsDisplayed()
            rule.onNodeWithTag("theme_choices").performScrollToNode(hasTestTag(ThemeMode.LIGHT.testTag))
            rule.onNodeWithTag(ThemeMode.LIGHT.testTag).assertIsSelected()
            Espresso.pressBack()
            rule.waitForIdle()
            rule.onNodeWithTag("theme_picker").assertDoesNotExist()
            rule.runOnIdle {
                assertEquals(ThemeMode.DEFAULT, vm.themeMode.value)
                assertNull(prefs.getString(MainViewModel.KEY_THEME_MODE, null))
            }
        } finally {
            vm.viewModelScope.cancel()
        }
    }

    @Test fun `menu toggles government pay dates and keeps the menu open`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val prefs = app.getSharedPreferences("pay-dates-menu", 0)
        prefs.edit().clear().putBoolean(MainViewModel.KEY_WELCOME_DONE, true).commit()
        val vm = MainViewModel(app, ShiftRepository(ControlledShiftConfigDao()), prefs, savedStateHandle = androidx.lifecycle.SavedStateHandle())
        try {
            vm.selectMonth(YearMonth.of(PayDayConfig.years.last(), 1))
            rule.setContent { RolendarioTheme { RolendarioApp(vm) } }
            rule.onNodeWithTag("more_options_button").performClick()
            rule.onNodeWithTag("pay_dates_toggle").assertIsOn().performClick()
            rule.onNodeWithTag("pay_dates_toggle").assertIsOff()
            rule.runOnIdle { assertFalse(vm.showPayDates.value) }
            rule.onNodeWithTag("pay_dates_toggle").performClick().assertIsOn()
            rule.runOnIdle { assertTrue(vm.showPayDates.value) }
        } finally {
            vm.viewModelScope.cancel()
        }
    }

    @Test fun `menu hides pay dates option in a year without published dates`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val prefs = app.getSharedPreferences("pay-dates-menu-empty", 0)
        prefs.edit().clear().putBoolean(MainViewModel.KEY_WELCOME_DONE, true).commit()
        val vm = MainViewModel(app, ShiftRepository(ControlledShiftConfigDao()), prefs, savedStateHandle = androidx.lifecycle.SavedStateHandle())
        try {
            vm.selectMonth(YearMonth.of(PayDayConfig.years.last() + 1, 1))
            rule.setContent { RolendarioTheme { RolendarioApp(vm) } }
            rule.onNodeWithTag("more_options_button").performClick()
            rule.onNodeWithTag("themes_button").assertIsDisplayed()
            rule.onNodeWithTag("pay_dates_toggle").assertDoesNotExist()
        } finally {
            vm.viewModelScope.cancel()
        }
    }
}
