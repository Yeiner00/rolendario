package io.github.yeiner00.rolendario.ui.screens

import io.github.yeiner00.rolendario.data.entity.copyRole
import android.app.Application
import android.app.DatePickerDialog
import android.content.DialogInterface
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.text.AnnotatedString
import androidx.test.core.app.ApplicationProvider
import io.github.yeiner00.rolendario.data.repository.ShiftRepository
import io.github.yeiner00.rolendario.ui.theme.RolendarioTheme
import io.github.yeiner00.rolendario.ui.viewmodel.ControlledShiftConfigDao
import io.github.yeiner00.rolendario.ui.viewmodel.MainViewModel
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SettingsStateRegressionTest {
    @get:Rule val rule = createComposeRule()
    private val dao = ControlledShiftConfigDao()
    private fun viewModel(clock: Clock = Clock.systemDefaultZone()): MainViewModel {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val prefs = app.getSharedPreferences("phase2-settings", 0)
        prefs.edit().clear().commit()
        return MainViewModel(app, ShiftRepository(dao), prefs, { clock }, savedStateHandle = androidx.lifecycle.SavedStateHandle())
    }
    private fun openPattern() {
        rule.onNodeWithTag("more_options_button").performClick()
        rule.onNodeWithTag("settings_button").performClick()
        rule.setSegmentDays(0, 9)
    }

    @Test fun `pattern draft survives saved state restoration`() {
        val vm = viewModel()
        val restoration = StateRestorationTester(rule)
        restoration.setContent { RolendarioTheme { MainScreen(vm) } }
        openPattern()
        restoration.emulateSavedInstanceStateRestore()
        rule.assertSegmentDays(0, 9)
    }

    @Test fun `persisted label emission does not erase a pattern draft`() {
        val vm = viewModel()
        rule.setContent { RolendarioTheme { MainScreen(vm) } }
        openPattern()
        rule.runOnIdle { dao.row.value = dao.row.value!!.copy(workLabel = "Guardia") }
        rule.waitForIdle()
        rule.assertSegmentDays(0, 9)
    }

    @Test fun `pending save keeps the pattern form until persistence succeeds`() {
        val vm = viewModel()
        val gate = CompletableDeferred<Unit>()
        dao.gate = gate
        val restoration = StateRestorationTester(rule)
        restoration.setContent { RolendarioTheme { MainScreen(vm) } }
        openPattern()
        try {
            rule.onNodeWithTag("save_pattern_button").performClick()
            rule.onNodeWithTag("segment_days_0").assertExists()
            rule.onNodeWithTag("save_pattern_button").assertIsNotEnabled()
            restoration.emulateSavedInstanceStateRestore()
            rule.assertSegmentDays(0, 9); rule.onNodeWithTag("segment_days_plus_0").assertIsNotEnabled()
            rule.onNodeWithTag("save_pattern_button").assertIsNotEnabled()
            rule.onNodeWithText("Configuración del rol guardada").assertDoesNotExist()
            assertEquals(0, dao.writes)
        } finally { gate.complete(Unit) }
        rule.waitUntil(5_000) { dao.writes == 1 }
        rule.onNodeWithTag("settings_dialog").assertDoesNotExist()
        assertEquals(9, dao.row.value!!.workDays)
    }

    @Test fun `today remains enabled when another day in its month is selected`() {
        // Nombre histórico conservado; seleccionar otro día del mes ya no muestra HOY.
        val vm = viewModel(Clock.fixed(Instant.parse("2026-09-21T12:00:00Z"), ZoneOffset.UTC))
        val today = vm.today.value
        val otherDay = today.withDayOfMonth(1)
        vm.selectDate(otherDay)
        rule.setContent { RolendarioTheme { MainScreen(vm) } }
        rule.onNodeWithTag("today_button").assertIsDisplayed().assertIsEnabled()
        assertEquals(otherDay, vm.selectedDate.value)
        rule.runOnIdle { vm.selectMonth(YearMonth.from(today).minusMonths(1)) }
        rule.waitForIdle()
        rule.onNodeWithTag("today_button").assertIsDisplayed().assertIsEnabled().assertTextContains("Hoy").performClick()
        rule.waitForIdle()
        assertEquals(today, vm.selectedDate.value)
        assertEquals(YearMonth.from(today), vm.currentMonth.value)
        rule.onNodeWithTag("today_button").assertIsDisplayed().assertIsEnabled()
    }

    @Test fun `failed pattern save keeps its draft and retry succeeds`() {
        val vm = viewModel()
        dao.failWrites = true
        rule.setContent { RolendarioTheme { MainScreen(vm) } }
        openPattern()
        rule.onNodeWithTag("save_pattern_button").performClick()
        rule.assertSegmentDays(0, 9)
        rule.onNodeWithText("No se pudo guardar. Inténtalo de nuevo.").assertExists()
        rule.onNodeWithText("Configuración del rol guardada").assertDoesNotExist()
        assertEquals(8, dao.row.value!!.workDays)
        rule.runOnIdle { dao.failWrites = false }
        rule.onNodeWithTag("save_pattern_button").performClick()
        rule.waitUntil(5_000) { dao.row.value!!.workDays == 9 }
        rule.onNodeWithTag("settings_dialog").assertDoesNotExist()
    }

    @Test fun `segment names survive restoration and an unrelated Room emission`() {
        val vm = viewModel()
        val restoration = StateRestorationTester(rule)
        restoration.setContent { RolendarioTheme { MainScreen(vm) } }
        rule.onNodeWithTag("more_options_button").performClick()
        rule.onNodeWithTag("settings_button").performClick()
        rule.onNodeWithTag("segment_name_0").performTextReplacement("Guardia")
        rule.runOnIdle { dao.row.value = dao.row.value!!.copyRole(workDays = 6) }
        restoration.emulateSavedInstanceStateRestore()
        rule.onNodeWithTag("segment_name_0").assertTextContains("Guardia")
        rule.onNodeWithTag("cancel_settings_button").performClick()
        rule.onNodeWithTag("more_options_button").performClick()
        rule.onNodeWithTag("settings_button").performClick()
        rule.assertSegmentDays(0, 6)
    }

    @Test fun `segment names report failure preserve input and normalize only after successful retry`() {
        val vm = viewModel()
        dao.failWrites = true
        rule.setContent { RolendarioTheme { MainScreen(vm) } }
        rule.onNodeWithTag("more_options_button").performClick()
        rule.onNodeWithTag("settings_button").performClick()
        rule.onNodeWithTag("segment_name_0").performTextReplacement("  Guardia  ")
        rule.onNodeWithTag("save_pattern_button").performClick()
        rule.onNodeWithText("No se pudo guardar. Inténtalo de nuevo.").assertExists()
        rule.onNodeWithTag("segment_name_0").assertTextContains("  Guardia  ")
        assertEquals(null, dao.row.value!!.base.segments[0].name)
        rule.runOnIdle { dao.failWrites = false }
        rule.onNodeWithTag("save_pattern_button").performClick()
        rule.waitUntil(5_000) { dao.row.value!!.base.segments[0].name == "Guardia" }
        rule.onNodeWithTag("settings_dialog").assertDoesNotExist()
        rule.onNodeWithTag("more_options_button").performClick()
        rule.onNodeWithTag("settings_button").performClick()
        rule.onNodeWithTag("segment_name_0").assert(SemanticsMatcher.expectValue(
            SemanticsProperties.EditableText, AnnotatedString("Guardia")))
    }

    @Test fun `native date picker produces an ISO anchor with localized digits enabled`() {
        val vm = viewModel()
        val previous = Locale.getDefault(Locale.Category.FORMAT)
        rule.setContent { RolendarioTheme { MainScreen(vm) } }
        openPattern()
        try {
            Locale.setDefault(Locale.Category.FORMAT, Locale.forLanguageTag("ar"))
            rule.onNodeWithTag("reference_date_picker").performScrollTo().performClick()
            val dialog = ShadowDialog.getLatestDialog() as DatePickerDialog
            rule.runOnUiThread {
                dialog.datePicker.updateDate(2027, 0, 2)
                dialog.getButton(DialogInterface.BUTTON_POSITIVE).performClick()
            }
            rule.onNodeWithTag("reference_date_value", useUnmergedTree = true)
                .assertTextEquals(shortDayLabel(testResources, LocalDate.of(2027, 1, 2), vm.today.value.year))
            // El día elegido es el primero de trabajo: el ancla es esa fecha en ISO.
            rule.onNodeWithTag("anchor_segment_0").performScrollTo().performClick()
            repeat(31) { rule.onNodeWithTag("anchor_day_previous").performScrollTo().performClick() }
            rule.onNodeWithTag("save_pattern_button").performClick()
            rule.waitUntil(5_000) { dao.row.value!!.referenceDate == "2027-01-02" }
        } finally {
            Locale.setDefault(Locale.Category.FORMAT, previous)
            ShadowDialog.getLatestDialog()?.dismiss()
        }
    }

    @Test fun `native date picker updates the latest merged draft and callback`() {
        val today = LocalDate.of(2026, 10, 23)
        val initial = io.github.yeiner00.rolendario.data.entity.ShiftConfig.DEFAULT
        val incoming = initial.copyRole(workDays = 6, freeDays = 4, workLabel = "Guardia", freeLabel = "Descanso")
        val draft = mutableStateOf(SettingsDraft.from(initial, today))
        var callbackWorkDays: Int? = null
        rule.setContent { RolendarioTheme {
            val callbackBaseline = draft.value.baseline.workDays
            androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.verticalScroll(
                androidx.compose.foundation.rememberScrollState())) {
                ShiftPatternSettings(draft.value, {
                    callbackWorkDays = callbackBaseline
                    draft.value = it
                }, false, today)
            }
        } }
        rule.onNodeWithTag("reference_date_picker").performScrollTo().performClick()
        val picker = ShadowDialog.getLatestDialog() as DatePickerDialog
        try {
            rule.runOnIdle { draft.value = draft.value.merge(incoming, today) }
            rule.assertSegmentDays(0, 6)
            rule.runOnUiThread {
                picker.datePicker.updateDate(2027, 0, 2)
                picker.getButton(DialogInterface.BUTTON_POSITIVE).performClick()
            }
            rule.onNodeWithTag("reference_date_value", useUnmergedTree = true)
                .assertTextEquals(shortDayLabel(testResources, LocalDate.of(2027, 1, 2), today.year))
            rule.assertSegmentDays(0, 6)
            rule.assertSegmentDays(1, 4)
            rule.runOnIdle {
                assertEquals(incoming, draft.value.baseline)
                assertEquals(listOf("Guardia", "Descanso"), draft.value.segments.map { draft.value.displayName(it) })
                assertEquals(6, callbackWorkDays)
            }
        } finally { picker.dismiss() }
    }
    @Test fun `saving a legacy free anchor preserves the calendar and labels`() {
        val original = dao.row.value!!.copyRole(workDays = 5, freeDays = 2,
            referenceType = io.github.yeiner00.rolendario.data.entity.ReferenceType.FREE, workLabel = "Guardia")
        dao.row.value = original
        val vm = viewModel()
        rule.setContent { RolendarioTheme { MainScreen(vm) } }
        rule.onNodeWithTag("more_options_button").performClick()
        rule.onNodeWithTag("settings_button").performClick()
        assertEquals(original, dao.row.value)
        assertEquals(0, dao.writes)
        rule.onNodeWithTag("save_pattern_button").performClick()
        rule.waitUntil(5_000) { dao.writes == 1 }
        rule.onNodeWithTag("settings_dialog").assertDoesNotExist()
        val saved = dao.row.value!!
        assertEquals("Guardia", saved.workLabel)
        for (delta in -100..100) {
            val date = LocalDate.now().plusDays(delta.toLong())
            assertEquals(io.github.yeiner00.rolendario.utils.ShiftCalculator.isWorkDay(date, original),
                io.github.yeiner00.rolendario.utils.ShiftCalculator.isWorkDay(date, saved))
        }
    }

}
