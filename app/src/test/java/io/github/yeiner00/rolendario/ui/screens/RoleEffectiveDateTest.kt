package io.github.yeiner00.rolendario.ui.screens

import io.github.yeiner00.rolendario.data.entity.copyRole
import android.app.Application
import android.app.DatePickerDialog
import android.content.DialogInterface
import android.view.MotionEvent
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import io.github.yeiner00.rolendario.data.entity.ReferenceType
import io.github.yeiner00.rolendario.data.entity.ShiftChange
import io.github.yeiner00.rolendario.data.entity.ShiftConfig
import io.github.yeiner00.rolendario.data.entity.ShiftPattern
import io.github.yeiner00.rolendario.data.entity.patternAt
import io.github.yeiner00.rolendario.data.repository.ShiftRepository
import io.github.yeiner00.rolendario.ui.theme.RolendarioTheme
import io.github.yeiner00.rolendario.ui.viewmodel.ControlledShiftConfigDao
import io.github.yeiner00.rolendario.ui.viewmodel.MainViewModel
import io.github.yeiner00.rolendario.utils.ShiftCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RoleEffectiveDateTest {
    @get:Rule val rule = createComposeRule()
    private val dao = ControlledShiftConfigDao()
    private val today = LocalDate.parse("2026-06-01")

    private fun viewModel(): MainViewModel {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val prefs = app.getSharedPreferences("role-effective-date", 0)
        prefs.edit().clear().commit()
        val clock = Clock.fixed(Instant.parse("2026-06-01T12:00:00Z"), ZoneOffset.UTC)
        return MainViewModel(app, ShiftRepository(dao), prefs, { clock }, savedStateHandle = SavedStateHandle())
    }

    private fun open() {
        rule.onNodeWithTag("more_options_button").performClick()
        rule.onNodeWithTag("settings_button").performClick()
    }

    private fun chooseDate(date: LocalDate) {
        rule.onNodeWithTag("reference_date_picker").performScrollTo().performClick()
        val picker = ShadowDialog.getLatestDialog() as DatePickerDialog
        rule.runOnUiThread {
            picker.datePicker.updateDate(date.year, date.monthValue - 1, date.dayOfMonth)
            picker.getButton(DialogInterface.BUTTON_POSITIVE).performClick()
        }
    }

    /** Responde "¿qué te toca ese día?" con el tramo [segment] y su día [day]. */
    private fun answer(segment: Int = 0, day: Int = 1) {
        rule.onNodeWithTag("anchor_segment_$segment").performScrollTo().performClick()
        repeat(31) { rule.onNodeWithTag("anchor_day_previous").performScrollTo().performClick() }
        repeat(day - 1) { rule.onNodeWithTag("anchor_day_next").performScrollTo().performClick() }
    }

    private fun toggleEffectiveDate() {
        rule.onNodeWithTag("apply_role_from_date").performScrollTo().performClick()
    }

    @Test fun `confirmed history selects active segment when user already edited stale cached draft`() {
        val cached = ShiftConfig.DEFAULT
        val draft = SettingsDraft.from(cached, today).copy(
            workDays = "6", freeDays = "3", date = "2026-06-09"
        )
        val confirmed = withHistory().copy(workLabel = "Guardia")

        val merged = draft.merge(confirmed, today)

        assertEquals("2026-05-01", merged.currentRoleStart)
        assertEquals("6", merged.workDays)
        assertEquals("3", merged.freeDays)
        assertEquals("2026-06-09", merged.date)
        assertEquals("Guardia", merged.workLabel)
        assertEquals(false, merged.applyFromDate)
        assertEquals(confirmed, merged.baseline)
    }

    @Test fun `checked save starts a full work block and frees only the previous work prefix`() {
        val original = dao.row.value!!
        val vm = viewModel()
        rule.setContent { RolendarioTheme { MainScreen(vm) } }
        open()
        rule.onNodeWithTag("apply_role_from_date").assertIsOff()
        rule.onNodeWithTag("work_days_input").performTextReplacement("4")
        rule.onNodeWithTag("free_days_input").performTextReplacement("4")
        val start = LocalDate.parse("2026-07-15")
        chooseDate(start)
        answer(segment = 0, day = 1)
        toggleEffectiveDate()
        rule.onNodeWithTag("save_pattern_button").performClick()
        rule.waitUntil(5_000) { dao.writes == 1 }
        rule.onNodeWithTag("settings_dialog").assertDoesNotExist()
        val saved = dao.row.value!!
        assertEquals(original.workDays, saved.workDays)
        assertEquals(listOf(ShiftChange(start.toString(), ShiftPattern(4, 4, start.toString(), ReferenceType.WORK))), saved.changes)
        for (delta in 1L..40L) {
            val date = start.minusDays(delta)
            val oldBlock = ShiftCalculator.blockContaining(start, original)
            val converted = ShiftCalculator.isWorkDay(start, original) && date >= oldBlock.start
            assertEquals(!converted && ShiftCalculator.isWorkDay(date, original), ShiftCalculator.isWorkDay(date, saved))
        }
        assertTrue(ShiftCalculator.isWorkDay(start, saved))
        assertTrue(ShiftCalculator.isWorkDay(start.plusDays(3), saved))
        assertEquals(false, ShiftCalculator.isWorkDay(start.plusDays(4), saved))
        open()
        rule.onNodeWithTag("next_role_change").performScrollTo()
            .assertTextContains("Próximo cambio guardado: 2026-07-15. 4 días de trabajo y 4 días libres.")
        rule.onNodeWithTag("work_days_input").assertTextContains(original.workDays.toString())
    }

    @Test fun `new change draft survives restoration and unrelated label emission without saving`() {
        val original = withHistory()
        dao.row.value = original
        val vm = viewModel()
        val restoration = StateRestorationTester(rule)
        restoration.setContent { RolendarioTheme { MainScreen(vm) } }
        open()
        rule.onNodeWithTag("current_role_start").assertTextContains("2026-05-01", substring = true)
        rule.onNodeWithTag("work_days_input").assertTextContains("5").performTextReplacement("4")
        val start = LocalDate.parse("2026-07-15")
        chooseDate(start)
        toggleEffectiveDate()
        rule.runOnIdle { dao.row.value = original.copy(workLabel = "Guardia") }
        restoration.emulateSavedInstanceStateRestore()
        rule.onNodeWithTag("apply_role_from_date").performScrollTo().assertIsOn()
        rule.onNodeWithTag("work_days_input").performScrollTo().assertTextContains("4")
        rule.onNodeWithTag("reference_date_value", useUnmergedTree = true).assertTextEquals(shortDayLabel(start, today.year))
        assertEquals(0, dao.writes)
        assertEquals(original.changes, dao.row.value!!.changes)
        rule.onNodeWithTag("cancel_settings_button").performClick()
        open()
        rule.onNodeWithTag("apply_role_from_date").assertIsOff()
        rule.onNodeWithTag("work_days_input").assertTextContains("5")
    }

    @Test fun `unchecked configuration after restoration resets all history`() {
        val original = withHistory()
        dao.row.value = original
        val vm = viewModel()
        val restoration = StateRestorationTester(rule)
        restoration.setContent { RolendarioTheme { MainScreen(vm) } }
        open()
        rule.onNodeWithTag("work_days_input").assertTextContains("5").performTextReplacement("6")
        rule.onNodeWithTag("free_days_input").assertTextContains("2")
        restoration.emulateSavedInstanceStateRestore()
        rule.onNodeWithTag("save_pattern_button").performClick()
        rule.onNodeWithTag("confirm_reset_dialog").assertExists()
        assertEquals(0, dao.writes)
        rule.onNodeWithTag("confirm_reset_button").performClick()
        rule.waitUntil(5_000) { dao.writes == 1 }
        val saved = dao.row.value!!
        assertTrue(saved.changes.isEmpty())
        assertEquals(6, saved.patternAt(today).workDays)
        assertEquals(2, saved.freeDays)
        assertEquals(original.workLabel, saved.workLabel)
        assertEquals(original.freeLabel, saved.freeLabel)
    }

    @Test fun `seventh then third of november with checked and unchecked saves yields eight by eight`() {
        dao.row.value = ShiftConfig.DEFAULT.copyRole(referenceDate = "2026-11-03")
        val vm = viewModel()
        rule.setContent { RolendarioTheme { MainScreen(vm) } }
        fun save(date: String, checked: Boolean, writes: Int) {
            open()
            rule.onNodeWithTag("apply_role_from_date").assertIsOff()
            chooseDate(LocalDate.parse(date))
            answer(segment = 0, day = 1)
            if (checked) toggleEffectiveDate()
            rule.onNodeWithTag("save_pattern_button").performClick()
            if (!checked && dao.row.value!!.changes.isNotEmpty()) rule.onNodeWithTag("confirm_reset_button").performClick()
            rule.waitUntil(5_000) { dao.writes == writes }
            rule.onNodeWithTag("settings_dialog").assertDoesNotExist()
        }
        save("2026-11-07", true, 1)
        save("2026-11-03", true, 2)
        fun assertNovember() {
            val config = dao.row.value!!
            assertEquals(List(8) { true } + List(8) { false } + List(8) { true },
                ShiftCalculator.calculateGridIsWork(List(24) { LocalDate.parse("2026-11-03").plusDays(it.toLong()) }, config))
        }
        assertNovember()
        save("2026-11-07", true, 3)
        save("2026-11-03", false, 4)
        assertTrue(dao.row.value!!.changes.isEmpty())
        assertNovember()
        open()
        rule.onNodeWithTag("next_role_change").assertDoesNotExist()
        rule.onNodeWithTag("current_role_start").assertDoesNotExist()
    }

    @Test fun `cancel back and outside discard checked role change without writes`() {
        val vm = viewModel()
        val original = dao.row.value
        rule.setContent { RolendarioTheme { MainScreen(vm) } }
        repeat(3) { dismissal ->
            open()
            rule.onNodeWithTag("apply_role_from_date").assertIsOff()
            rule.onNodeWithTag("work_days_input").performTextReplacement("4")
            toggleEffectiveDate()
            when (dismissal) {
                0 -> rule.onNodeWithTag("cancel_settings_button").performClick()
                1 -> rule.runOnUiThread { (ShadowDialog.getLatestDialog() as androidx.activity.ComponentDialog).onBackPressedDispatcher.onBackPressed() }
                else -> rule.runOnUiThread {
                    val dialog = ShadowDialog.getLatestDialog()
                    val time = android.os.SystemClock.uptimeMillis()
                    for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
                        val event = MotionEvent.obtain(time, time, action, -100f, -100f, 0)
                        try { dialog.window!!.decorView.dispatchTouchEvent(event) } finally { event.recycle() }
                    }
                }
            }
            rule.onNodeWithTag("settings_dialog").assertDoesNotExist()
        }
        assertEquals(original, dao.row.value)
        assertEquals(0, dao.writes)
    }

    @Test fun `unchecked save with history asks first and going back keeps every change`() {
        val original = withHistory()
        dao.row.value = original
        val vm = viewModel()
        rule.setContent { RolendarioTheme { MainScreen(vm) } }
        open()
        rule.onNodeWithTag("work_days_input").performTextReplacement("6")
        rule.onNodeWithTag("save_pattern_button").performClick()
        rule.onNodeWithTag("confirm_reset_dialog").assertExists()
        rule.onNodeWithText("Tienes 2 cambios de rol guardados.", substring = true).assertExists()
        rule.onNodeWithTag("cancel_reset_button").performClick()
        rule.onNodeWithTag("confirm_reset_dialog").assertDoesNotExist()
        rule.onNodeWithTag("settings_dialog").assertExists()
        rule.onNodeWithTag("work_days_input").assertTextContains("6")
        rule.waitForIdle()
        assertEquals(0, dao.writes)
        assertEquals(original, dao.row.value)
    }

    @Test fun `checked date before a saved change warns that it will be replaced`() {
        dao.row.value = withHistory()
        val vm = viewModel()
        rule.setContent { RolendarioTheme { MainScreen(vm) } }
        open()
        chooseDate(LocalDate.parse("2026-07-15"))
        rule.onNodeWithTag("replaced_changes_warning").assertDoesNotExist()
        toggleEffectiveDate()
        rule.onNodeWithTag("replaced_changes_warning").performScrollTo()
            .assertTextContains("Se reemplazará el cambio guardado del 2026-08-01.")
        chooseDate(LocalDate.parse("2026-09-01"))
        rule.onNodeWithTag("replaced_changes_warning").assertDoesNotExist()
    }

    @Test fun `checked date inside an old work block shows which days become free`() {
        dao.row.value = ShiftConfig.DEFAULT.copyRole(referenceDate = "2026-06-04")
        val vm = viewModel()
        rule.setContent { RolendarioTheme { MainScreen(vm) } }
        open()
        chooseDate(LocalDate.parse("2026-06-08"))
        answer(segment = 0, day = 1)
        rule.onNodeWithTag("transition_days_notice").assertDoesNotExist()
        toggleEffectiveDate()
        rule.onNodeWithTag("transition_days_notice").performScrollTo()
            .assertTextContains("Del 2026-06-04 al 2026-06-07 quedarán como libres", substring = true)
        chooseDate(LocalDate.parse("2026-06-12"))
        rule.onNodeWithTag("transition_days_notice").assertDoesNotExist()
    }

    @Test fun `history lists every change and deletes one after confirming without closing`() {
        val original = withHistory()
        dao.row.value = original
        val vm = viewModel()
        rule.setContent { RolendarioTheme { MainScreen(vm) } }
        open()
        rule.onNodeWithTag("role_history").performScrollTo()
        rule.onNodeWithText("Rol original: 8 días de trabajo y 8 libres").assertExists()
        rule.onNodeWithText("Desde 2026-05-01: 5 días de trabajo y 2 libres").assertExists()
        rule.onNodeWithText("Desde 2026-08-01: 4 días de trabajo y 4 libres").assertExists()
        rule.onNodeWithTag("delete_change_2026-08-01").performScrollTo().performClick()
        rule.onNodeWithTag("cancel_delete_change_button").performClick()
        rule.waitForIdle()
        assertEquals(0, dao.writes)
        rule.onNodeWithTag("delete_change_2026-08-01").performScrollTo().performClick()
        rule.onNodeWithTag("confirm_delete_change_button").performClick()
        rule.waitUntil(5_000) { dao.writes == 1 }
        assertEquals(original.changes.take(1), dao.row.value!!.changes)
        rule.onNodeWithTag("settings_dialog").assertExists()
        rule.onNodeWithTag("delete_change_2026-08-01").assertDoesNotExist()
        rule.onNodeWithTag("delete_change_2026-05-01").assertExists()
    }

    @Test fun `history is hidden without saved changes`() {
        val vm = viewModel()
        rule.setContent { RolendarioTheme { MainScreen(vm) } }
        open()
        rule.onNodeWithTag("role_history").assertDoesNotExist()
    }

    @Test fun `date label and help text describe the selected mode`() {
        val vm = viewModel()
        rule.setContent { RolendarioTheme { MainScreen(vm) } }
        open()
        rule.onNodeWithTag("anchor_question_title").assertTextEquals("¿Qué te toca hoy?")
        rule.onNodeWithTag("reference_date_label", useUnmergedTree = true).assertTextEquals("Hoy")
        rule.onNodeWithTag("apply_role_mode_help").performScrollTo()
            .assertTextContains("reemplaza todo el calendario", substring = true)
        chooseDate(LocalDate.parse("2026-06-20"))
        rule.onNodeWithTag("anchor_question_title").performScrollTo().assertTextEquals("¿Qué te toca ese día?")
        rule.onNodeWithTag("reference_date_label", useUnmergedTree = true).assertTextEquals("Otro día")
        toggleEffectiveDate()
        rule.onNodeWithTag("reference_date_label", useUnmergedTree = true).assertTextEquals("El nuevo rol empieza el")
        rule.onNodeWithTag("apply_role_mode_help").performScrollTo()
            .assertTextContains("conservan el rol que tenían", substring = true)
    }

    @Test fun `today question starts with what the calendar paints and saves the answered anchor`() {
        val vm = viewModel()
        val restoration = StateRestorationTester(rule)
        restoration.setContent { RolendarioTheme { MainScreen(vm) } }
        open()
        // 8x8 desde el 19 de mayo: el 1 de junio es el 6.º de 8 días libres.
        rule.onNodeWithTag("anchor_question_title").assertTextEquals("¿Qué te toca hoy?")
        rule.onNodeWithTag("anchor_segment_1").assertIsSelected()
        rule.onNodeWithTag("anchor_day_value").assertTextEquals("6.º de 8")
        rule.onNodeWithTag("anchor_summary").assertTextEquals("Próximo inicio de trabajo: jueves 4 jun.")
        answer(segment = 0, day = 2)
        rule.onNodeWithTag("anchor_day_value").assertTextEquals("2.º de 8")
        rule.onNodeWithTag("anchor_day_previous").assertIsEnabled()
        restoration.emulateSavedInstanceStateRestore()
        rule.onNodeWithTag("anchor_segment_0").assertIsSelected()
        rule.onNodeWithTag("anchor_day_value").assertTextEquals("2.º de 8")
        rule.onNodeWithTag("save_pattern_button").performClick()
        rule.waitUntil(5_000) { dao.writes == 1 }
        // Hoy es el 2.º día de trabajo: el bloque empezó ayer.
        assertEquals(ShiftPattern(8, 8, "2026-05-31", ReferenceType.WORK), dao.row.value!!.base)
    }

    @Test fun `unchecked save without history does not ask`() {
        val vm = viewModel()
        rule.setContent { RolendarioTheme { MainScreen(vm) } }
        open()
        rule.onNodeWithTag("work_days_input").performTextReplacement("6")
        rule.onNodeWithTag("save_pattern_button").performClick()
        rule.waitUntil(5_000) { dao.writes == 1 }
        rule.onNodeWithTag("confirm_reset_dialog").assertDoesNotExist()
        assertEquals(6, dao.row.value!!.workDays)
    }

    private fun withHistory() = ShiftConfig.DEFAULT.copy(changes = listOf(
        ShiftChange("2026-05-01", ShiftPattern(5, 2, "2026-05-01", ReferenceType.WORK)),
        ShiftChange("2026-08-01", ShiftPattern(4, 4, "2026-08-01", ReferenceType.WORK))
    ))
}
