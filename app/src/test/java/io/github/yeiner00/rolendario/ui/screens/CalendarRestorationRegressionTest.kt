package io.github.yeiner00.rolendario.ui.screens

import android.app.Application
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import io.github.yeiner00.rolendario.data.repository.ShiftRepository
import io.github.yeiner00.rolendario.ui.theme.RolendarioTheme
import io.github.yeiner00.rolendario.ui.viewmodel.ControlledShiftConfigDao
import io.github.yeiner00.rolendario.ui.viewmodel.MainViewModel
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "+w360dp-h800dp-mdpi")
class CalendarRestorationRegressionTest {
    @get:Rule val rule = createComposeRule()
    private var model: MainViewModel? = null
    @After fun cleanUp() { model?.viewModelScope?.cancel() }

    private fun checkDraft(openedFromNotification: Boolean) {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = MainViewModel(app, ShiftRepository(ControlledShiftConfigDao()), app.getSharedPreferences("audit-restoration", 0), savedStateHandle = androidx.lifecycle.SavedStateHandle())
        model = vm
        if (openedFromNotification) vm.openNoteDate(LocalDate.of(2026, 9, 15))
        val restoration = StateRestorationTester(rule)
        restoration.setContent { RolendarioTheme { MainScreen(vm) } }
        rule.waitForIdle()
        rule.onNodeWithTag("add_day_note").performClick()
        // Catálogo vacío: el + abre el apunte directo, sin menú.
        rule.onNodeWithTag("note_text").performTextInput("Borrador que debe conservarse")
        restoration.emulateSavedInstanceStateRestore()
        rule.waitForIdle()
        rule.onNodeWithTag("note_text").assertIsDisplayed().assertTextContains("Borrador que debe conservarse")
    }

    @Test fun draftSurvivesWithoutNotification() = checkDraft(false)
    @Test fun consumedNotificationMustNotCloseLaterDraft() = checkDraft(true)

    @Test fun calendarStateMustSurviveSavedStateWithNewViewModel() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        var savedState = SavedStateHandle()
        fun createModel() = MainViewModel(app, ShiftRepository(ControlledShiftConfigDao()), app.getSharedPreferences("audit-new-vm", 0), savedStateHandle = savedState)
        var vm = createModel()
        model = vm
        val target = YearMonth.now().plusMonths(6)
        val selected = target.atDay(15)
        vm.selectMonth(target)
        vm.selectDate(selected)
        val restoration = StateRestorationTester(rule)
        restoration.setContent { RolendarioTheme { MainScreen(vm) } }
        rule.waitForIdle()
        rule.runOnIdle {
            vm.viewModelScope.cancel()
            savedState = SavedStateHandle(savedState.keys().associateWith { savedState.get<Any?>(it) })
            vm = createModel()
            model = vm
        }
        restoration.emulateSavedInstanceStateRestore()
        rule.waitForIdle()
        assertEquals("Navigation restored with a new ViewModel", target to selected, vm.currentMonth.value to vm.selectedDate.value)
    }

    @Test fun anotherNotificationStillOpensItsDateAfterRestoration() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = MainViewModel(app, ShiftRepository(ControlledShiftConfigDao()), app.getSharedPreferences("audit-second-note", 0), savedStateHandle = androidx.lifecycle.SavedStateHandle())
        model = vm
        vm.openNoteDate(LocalDate.of(2026, 9, 15))
        val restoration = StateRestorationTester(rule)
        restoration.setContent { RolendarioTheme { MainScreen(vm) } }
        rule.waitForIdle()
        restoration.emulateSavedInstanceStateRestore()
        rule.onNodeWithTag("add_day_note").performClick()
        // Catálogo vacío: el + abre el apunte directo, sin menú.
        rule.onNodeWithTag("note_text").performTextInput("Borrador")
        rule.runOnIdle { vm.openNoteDate(LocalDate.of(2026, 10, 20)) }
        rule.waitForIdle()
        rule.onNodeWithTag("note_text").assertIsDisplayed().assertTextContains("Borrador")
        rule.onNodeWithText("Cancelar", substring = false).performClick()
        rule.onNodeWithText("¿Descartar los cambios?").assertIsDisplayed()
        rule.onNodeWithText("Descartar", substring = false).performClick()
        rule.onNodeWithTag("note_text").assertDoesNotExist()
        assertEquals(LocalDate.of(2026, 10, 20), vm.selectedDate.value)
    }
}
