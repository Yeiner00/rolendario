package io.github.yeiner00.rolendario.ui.screens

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
    // El selector de hora de prueba entrega siempre la hora que se le pida.
    private var nextTime = LocalTime.of(0, 0)

    private fun show(mark: Mark?, existing: DayNote? = null, markId: String = mark?.id ?: "borrada") {
        rule.setContent { RolendarioTheme {
            MarkEntryDialog(date, markId, mark, existing, NoteSaveState.Idle,
                onSave = { hours, detail -> saved += hours; details += detail }, onDelete = { deleted = true }, onDismiss = {},
                pickTime = { _, onPicked -> onPicked(nextTime) })
        } }
    }

    @Test fun `a new record starts with the hours of its mark and can change them`() {
        show(Mark.guard(GuardShift.NIGHT, "23:00–10:00"))
        rule.onNodeWithText("Guardia de noche").assertIsDisplayed()
        rule.onNodeWithTag("mark_entry_start").assert(hasText("23:00"))
        rule.onNodeWithTag("mark_entry_delete").assertDoesNotExist()
        nextTime = LocalTime.of(22, 0)
        rule.onNodeWithTag("mark_entry_start").performClick()
        rule.onNodeWithText("Termina al día siguiente.").assertIsDisplayed()
        rule.onNodeWithTag("mark_entry_save").performClick()
        assertEquals(listOf<GuardHours?>(GuardHours.parse("22:00–10:00")), saved)
    }

    @Test fun `the hours can be removed and a mark without hours can get some`() {
        val extra = Mark("extra", "Horas extra", "clock", "HE", "green", null, 0)
        show(extra)
        rule.onNodeWithTag("mark_entry_start").assertDoesNotExist()
        rule.onNodeWithTag("mark_entry_hours_switch").performClick()
        nextTime = LocalTime.of(15, 0)
        rule.onNodeWithTag("mark_entry_start").performClick()
        nextTime = LocalTime.of(18, 30)
        rule.onNodeWithTag("mark_entry_end").performClick()
        rule.onNodeWithTag("mark_entry_save").performClick()
        rule.onNodeWithTag("mark_entry_hours_switch").performClick()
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

    @Test fun `a record that ends when it starts cannot be saved`() {
        show(Mark.guard(GuardShift.DAY))
        nextTime = LocalTime.of(0, 0)
        rule.onNodeWithTag("mark_entry_start").performClick()
        rule.onNodeWithTag("mark_entry_problem").assertIsDisplayed()
        rule.onNodeWithTag("mark_entry_save").assertIsNotEnabled()
    }

    @Test fun `an existing record shows the hours it was saved with and can be deleted`() {
        val existing = DayNote("g", date.toString(), "", markId = "DAY", markHours = "14:00–01:00")
        show(Mark.guard(GuardShift.DAY), existing)
        rule.onNodeWithTag("mark_entry_start").assert(hasText("14:00"))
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
}
