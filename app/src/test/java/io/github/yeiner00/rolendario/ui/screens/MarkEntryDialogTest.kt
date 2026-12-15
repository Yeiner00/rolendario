package io.github.yeiner00.rolendario.ui.screens

import android.Manifest
import android.app.Application
import androidx.test.core.app.ApplicationProvider
import org.robolectric.Shadows.shadowOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import io.github.yeiner00.rolendario.data.entity.DayNote
import io.github.yeiner00.rolendario.data.entity.GuardHours
import io.github.yeiner00.rolendario.data.entity.GuardShift
import io.github.yeiner00.rolendario.data.entity.Mark
import io.github.yeiner00.rolendario.ui.theme.RolendarioTheme
import io.github.yeiner00.rolendario.ui.viewmodel.NoteSaveState
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Registrar una marca: el horario parte del de la marca y se puede cambiar o quitar. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "+w393dp-h851dp-mdpi")
class MarkEntryDialogTest {
    @get:Rule val rule = createComposeRule()
    private val date = LocalDate.of(2026, 12, 5)
    private val saved = mutableListOf<GuardHours?>()
    private val details = mutableListOf<String>()
    private var deleted = false
    // null simula cancelar cualquiera de los dos pasos.
    private val picks = mutableListOf<LocalTime?>()

    private fun show(mark: Mark?, existing: DayNote? = null, markId: String = mark?.id ?: "borrada") {
        rule.setContent { RolendarioTheme {
            MarkEntryDialog(date, markId, mark, existing, NoteSaveState.Idle,
                onSave = { hours, detail, _ -> saved += hours; details += detail }, onDelete = { deleted = true }, onDismiss = {},
                pickTime = { _, onPicked -> picks.removeAt(0)?.let(onPicked) })
        } }
    }

    @Test fun `a new record starts with the hours of its mark and can change them`() {
        show(Mark.guard(GuardShift.NIGHT, "23:00–10:00"))
        rule.onNodeWithText("Guardia de noche").assertIsDisplayed()
        rule.onNodeWithText("23:00 – 10:00").assertIsDisplayed()
        rule.onNodeWithTag("mark_entry_delete").assertDoesNotExist()
        picks.addAll(listOf(LocalTime.of(22, 0), LocalTime.of(10, 0)))
        rule.onNodeWithTag("edit_hours").performClick()
        rule.onNodeWithText("Termina al día siguiente.").assertIsDisplayed()
        rule.onNodeWithTag("mark_entry_save").performClick()
        assertEquals(listOf<GuardHours?>(GuardHours.parse("22:00–10:00")), saved)
    }

    @Test fun `the hours can be removed and a mark without hours can get some`() {
        val extra = Mark("extra", "Horas extra", "clock", "HE", "green", null, 0)
        show(extra)
        rule.onNodeWithTag("hours").assertDoesNotExist()
        rule.onNodeWithTag("mark_entry_hours_switch").assertDoesNotExist()
        picks.addAll(listOf(LocalTime.of(15, 0), LocalTime.of(18, 30)))
        rule.onNodeWithTag("add_hours").performClick()
        rule.onNodeWithText("15:00 – 18:30").assertIsDisplayed()
        rule.onNodeWithTag("mark_entry_save").performClick()
        rule.onNodeWithTag("remove_hours").performClick()
        rule.onNodeWithTag("add_hours").assertExists()
        rule.onNodeWithTag("mark_entry_save").performClick()
        assertEquals(listOf(GuardHours.parse("15:00–18:30"), null), saved)
    }

    @Test fun `a record can carry a short detail`() {
        val course = Mark("curso", "Capacitación", "flag", "CA", "green", null, 0)
        show(course, DayNote("c", date.toString(), "Primeros auxilios", markId = "curso"))
        rule.onNodeWithTag("mark_entry_detail").assert(hasText("Primeros auxilios"))
        rule.onNodeWithTag("mark_entry_detail").performTextReplacement("  Manejo defensivo ")
        rule.onNodeWithTag("mark_entry_save").performClick()
        assertEquals(listOf("Manejo defensivo"), details)
    }

    @Test fun cancellingEitherClockDoesNotChangeTheSavedRange() {
        show(Mark.guard(GuardShift.DAY))
        picks.addAll(listOf(null, LocalTime.of(6, 45), null))
        repeat(2) {
            rule.onNodeWithTag("edit_hours").performClick()
            rule.onNodeWithText("13:00 – 00:00").assertExists()
        }
        rule.onNodeWithTag("mark_entry_save").performClick()
        assertEquals(listOf(GuardShift.DAY.defaultHours), saved)
    }

    @Test fun removingGuardHoursDoesNotReapplyTheCatalogWhenReopened() {
        show(Mark.guard(GuardShift.NIGHT), DayNote("n", date.toString(), "", markId = "NIGHT"))
        rule.onNodeWithTag("add_hours").assertIsDisplayed()
        picks.addAll(listOf(LocalTime.of(13, 0), null))
        rule.onNodeWithTag("add_hours").performClick()
        rule.onNodeWithTag("hours").assertDoesNotExist()
        rule.onNodeWithTag("mark_entry_save").performClick()
        assertNull(saved.single())
    }

    @Test fun clocksOpenInOrderAndRejectEqualTimesUntilCancelled() {
        val mark = Mark.guard(GuardShift.NIGHT, "08:00–08:00")
        rule.setContent { RolendarioTheme {
            MarkEntryDialog(date, mark.id, mark, null, NoteSaveState.Idle,
                onSave = { _, _, _ -> }, onDelete = {}, onDismiss = {})
        } }
        rule.onNodeWithTag("edit_hours").performClick()
        rule.onNodeWithText("Hora de inicio").assertExists()
        rule.onNodeWithTag("time_picker_confirm").performClick()
        rule.onNodeWithTag("time_picker_confirm").assertIsNotEnabled()
        rule.onNodeWithTag("time_picker_cancel").performClick()
        rule.onNodeWithText("08:00 – 08:00").assertExists()
        rule.onNodeWithTag("mark_entry_save").assertIsNotEnabled()
    }

    @Test fun bothClocksCommitOneCardOnlyAfterConfirmation() {
        val mark = Mark("curso", "Capacitación", "school", color = "brown", position = 0)
        rule.setContent { RolendarioTheme {
            MarkEntryDialog(date, mark.id, mark, null, NoteSaveState.Idle,
                onSave = { _, _, _ -> }, onDelete = {}, onDismiss = {})
        } }
        rule.onNodeWithTag("add_hours").performClick()
        rule.onNodeWithText("Hora de inicio").assertExists()
        rule.onNodeWithTag("time_picker_confirm").performClick()
        rule.onNodeWithText("Hora de finalización").assertExists()
        rule.onNodeWithTag("time_picker_confirm").performClick()
        rule.onNodeWithText("08:00 – 16:00").assertExists()
        rule.onNodeWithTag("add_hours").assertDoesNotExist()
    }

    @Test fun `an existing record shows the hours it was saved with and can be deleted`() {
        val existing = DayNote("g", date.toString(), "", markId = "DAY", markHours = "14:00–01:00")
        show(Mark.guard(GuardShift.DAY), existing)
        rule.onNodeWithText("14:00 – 01:00").assertIsDisplayed()
        rule.onNodeWithTag("mark_entry_delete").performClick()
        assertTrue(deleted)
    }

    @Test fun `a record of a deleted mark can only be deleted`() {
        show(null, DayNote("x", date.toString(), "", markId = "borrada", markHours = "08:00–12:00"))
        rule.onNodeWithText("Marca eliminada").assertIsDisplayed()
        rule.onNodeWithText("08:00–12:00").assertIsDisplayed()
        rule.onNodeWithTag("mark_entry_save").assertDoesNotExist()
        rule.onNodeWithTag("mark_entry_delete").assertIsDisplayed()
        assertNull(saved.firstOrNull())
    }

    @Test fun timedTrainingUsesSameClockAndKeepsBothAlertsWhenHoursChange() {
        shadowOf(ApplicationProvider.getApplicationContext<Application>()).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val day = LocalDate.now().plusDays(4)
        val mark = Mark("training", "Capacitación", "school", color = "brown",
            hours = "08:00–16:00", position = 0, defaultAlerts = "1@19:00")
        var savedRules = ""
        rule.setContent { RolendarioTheme {
            MarkEntryDialog(day, mark.id, mark, null, NoteSaveState.Idle,
                onSave = { _, _, alerts -> savedRules = alerts.encoded }, onDelete = {}, onDismiss = {},
                pickTime = { _, picked -> picked(LocalTime.of(6, 45)) })
        } }
        rule.onNodeWithTag("alert_0").assertExists()
        rule.onNodeWithTag("add_alert").performScrollTo().performClick()
        rule.onNodeWithTag("preset_60").assertDoesNotExist()
        rule.onNodeWithTag("preset_0").assertDoesNotExist()
        rule.onNodeWithTag("preset_today").performScrollTo().performClick()
        rule.onNodeWithTag("remove_hours").performScrollTo().performClick()
        rule.onNodeWithTag("mark_entry_save").performClick()
        assertEquals("1@19:00,0@06:45", savedRules)
        rule.onNodeWithTag("remove_alert_1").performScrollTo().performClick()
        rule.onNodeWithTag("remove_alert_0").performScrollTo().performClick()
        rule.onNodeWithTag("mark_entry_save").performClick()
        assertEquals("", savedRules)
    }
}
