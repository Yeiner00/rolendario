package com.example.ui.screens

import android.app.Application
import android.app.DatePickerDialog
import android.content.DialogInterface
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.text.AnnotatedString
import androidx.test.core.app.ApplicationProvider
import com.example.data.repository.ShiftRepository
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.ControlledShiftConfigDao
import com.example.ui.viewmodel.MainViewModel
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog
import java.time.LocalDate
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SettingsStateRegressionTest {
    @get:Rule val rule = createComposeRule()
    private val dao = ControlledShiftConfigDao()
    private fun viewModel(): MainViewModel {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val prefs = app.getSharedPreferences("phase2-settings", 0)
        prefs.edit().clear().commit()
        return MainViewModel(app, ShiftRepository(dao), prefs)
    }
    private fun openPattern() {
        rule.onNodeWithTag("config_card_shift_config").performClick()
        rule.onNodeWithTag("work_days_input").performTextReplacement("9")
    }

    @Test fun `pattern draft survives saved state restoration`() {
        val vm = viewModel()
        val restoration = StateRestorationTester(rule)
        restoration.setContent { MyApplicationTheme { SettingsScreen(vm, {}) } }
        openPattern()
        restoration.emulateSavedInstanceStateRestore()
        rule.onNodeWithTag("work_days_input").assertTextContains("9")
    }

    @Test fun `persisted label emission does not erase a pattern draft`() {
        val vm = viewModel()
        rule.setContent { MyApplicationTheme { SettingsScreen(vm, {}) } }
        openPattern()
        rule.runOnIdle { dao.row.value = dao.row.value!!.copy(workLabel = "Guardia") }
        rule.waitForIdle()
        rule.onNodeWithTag("work_days_input").assertTextContains("9")
    }

    @Test fun `pending save keeps the pattern form until persistence succeeds`() {
        val vm = viewModel()
        val gate = CompletableDeferred<Unit>()
        dao.gate = gate
        val restoration = StateRestorationTester(rule)
        restoration.setContent { MyApplicationTheme { SettingsScreen(vm, {}) } }
        openPattern()
        try {
            rule.onNodeWithText("Guardar Cambios de Rol").performScrollTo().performClick()
            rule.onNodeWithTag("work_days_input").assertExists()
            rule.onNodeWithTag("save_pattern_button").assertIsNotEnabled()
            restoration.emulateSavedInstanceStateRestore()
            rule.onNodeWithTag("work_days_input").assertTextContains("9").assertIsNotEnabled()
            rule.onNodeWithTag("save_pattern_button").assertIsNotEnabled()
            rule.onNodeWithText("Configuración del rol guardada").assertDoesNotExist()
            assertEquals(0, dao.writes)
        } finally { gate.complete(Unit) }
        rule.waitUntil(5_000) { dao.writes == 1 }
        rule.onNodeWithTag("config_card_shift_config").assertExists()
        assertEquals(9, dao.row.value!!.workDays)
    }

    @Test fun `today remains enabled when another day in its month is selected`() {
        val vm = viewModel()
        val today = LocalDate.now()
        vm.selectDate(today.withDayOfMonth(if (today.dayOfMonth == 1) 2 else 1))
        rule.setContent { MyApplicationTheme { MainScreen(vm, {}) } }
        rule.onNodeWithTag("today_button").assertIsEnabled().performClick()
        assertEquals(today, vm.selectedDate.value)
        rule.onNodeWithTag("today_button").assertIsNotEnabled()
    }

    @Test fun `failed pattern save keeps its draft and retry succeeds`() {
        val vm = viewModel()
        dao.failWrites = true
        rule.setContent { MyApplicationTheme { SettingsScreen(vm, {}) } }
        openPattern()
        rule.onNodeWithTag("save_pattern_button").performScrollTo().performClick()
        rule.onNodeWithTag("work_days_input").assertTextContains("9")
        rule.onNodeWithText("No se pudo guardar. Inténtalo de nuevo.").assertExists()
        rule.onNodeWithText("Configuración del rol guardada").assertDoesNotExist()
        assertEquals(8, dao.row.value!!.workDays)
        rule.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.Dismiss))
            .performSemanticsAction(SemanticsActions.Dismiss) { it() }
        rule.waitForIdle()
        rule.runOnIdle { dao.failWrites = false }
        rule.onNodeWithTag("save_pattern_button").performScrollTo().performClick()
        rule.waitUntil(5_000) { dao.row.value!!.workDays == 9 }
        rule.onNodeWithTag("config_card_shift_config").assertExists()
    }

    @Test fun `labels survive restoration and an unrelated Room emission`() {
        val vm = viewModel()
        val restoration = StateRestorationTester(rule)
        restoration.setContent { MyApplicationTheme { SettingsScreen(vm, {}) } }
        rule.onNodeWithTag("config_card_labels").performClick()
        rule.onNodeWithTag("work_label_input").performTextReplacement("Guardia")
        rule.runOnIdle { dao.row.value = dao.row.value!!.copy(workDays = 6) }
        restoration.emulateSavedInstanceStateRestore()
        rule.onNodeWithTag("work_label_input").assertTextContains("Guardia")
        rule.onNodeWithTag("back_button").performClick()
        rule.onNodeWithTag("config_card_shift_config").performClick()
        rule.onNodeWithTag("work_days_input").assertTextContains("6")
    }

    @Test fun `labels report failure preserve input and normalize only after successful retry`() {
        val vm = viewModel()
        dao.failWrites = true
        rule.setContent { MyApplicationTheme { SettingsScreen(vm, {}) } }
        rule.onNodeWithTag("config_card_labels").performClick()
        rule.onNodeWithTag("work_label_input").performTextReplacement("  Guardia  ")
        rule.onNodeWithTag("save_labels_button").performScrollTo().performClick()
        rule.onNodeWithText("No se pudo guardar. Inténtalo de nuevo.").assertExists()
        rule.onNodeWithTag("work_label_input").assertTextContains("  Guardia  ")
        assertEquals("Trabajo", dao.row.value!!.workLabel)
        rule.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.Dismiss))
            .performSemanticsAction(SemanticsActions.Dismiss) { it() }
        rule.waitForIdle()
        rule.runOnIdle { dao.failWrites = false }
        rule.onNodeWithTag("save_labels_button").performScrollTo().performClick()
        rule.waitUntil(5_000) { dao.row.value!!.workLabel == "Guardia" }
        rule.onNodeWithTag("work_label_input").assert(SemanticsMatcher.expectValue(
            SemanticsProperties.EditableText, AnnotatedString("Guardia")))
    }

    @Test fun `native date picker produces an ISO anchor with localized digits enabled`() {
        val vm = viewModel()
        val previous = Locale.getDefault(Locale.Category.FORMAT)
        rule.setContent { MyApplicationTheme { SettingsScreen(vm, {}) } }
        openPattern()
        try {
            Locale.setDefault(Locale.Category.FORMAT, Locale.forLanguageTag("ar"))
            rule.onNodeWithTag("reference_date_picker").performScrollTo().performClick()
            val dialog = ShadowDialog.getLatestDialog() as DatePickerDialog
            rule.runOnUiThread {
                dialog.datePicker.updateDate(2027, 0, 2)
                dialog.getButton(DialogInterface.BUTTON_POSITIVE).performClick()
            }
            rule.onNodeWithText("2027-01-02").assertExists()
            rule.onNodeWithTag("save_pattern_button").performScrollTo().performClick()
            rule.waitUntil(5_000) { dao.row.value!!.referenceDate == "2027-01-02" }
        } finally {
            Locale.setDefault(Locale.Category.FORMAT, previous)
            ShadowDialog.getLatestDialog()?.dismiss()
        }
    }
}
