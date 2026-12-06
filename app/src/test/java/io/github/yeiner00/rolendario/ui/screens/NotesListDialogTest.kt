package io.github.yeiner00.rolendario.ui.screens

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import io.github.yeiner00.rolendario.data.entity.DayNote
import io.github.yeiner00.rolendario.data.entity.GuardShift
import io.github.yeiner00.rolendario.ui.theme.RolendarioTheme
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w393dp-h851dp-mdpi")
class NotesListDialogTest {
    @get:Rule val rule = createComposeRule()
    private val today = LocalDate.of(2026, 11, 30)

    private fun entry(id: String, date: LocalDate, text: String) =
        NoteEntry(DayNote(id, date.toString(), text), date, normalizeForSearch(text))

    @Test fun `upcoming come first nearest first and past are most recent first`() {
        val entries = listOf(
            entry("old", today.minusDays(40), "Pagar marchamo"),
            entry("far", today.plusDays(20), "Cita médica"),
            entry("today", today, "Revisar uniforme"),
            entry("recent", today.minusDays(2), "Cambio de turno"),
            entry("near", today.plusDays(3), "Comprar repuesto")
        )
        val sections = noteSections(entries, today, "")
        assertEquals(listOf("today", "near", "far"), sections.upcoming.map { it.note.id })
        assertEquals(listOf("recent", "old"), sections.past.map { it.note.id })
    }

    @Test fun `search ignores case accents and word order`() {
        val entries = listOf(
            entry("a", today.plusDays(1), "Cita médica en el EBAIS"),
            entry("b", today.minusDays(1), "Reunión de turno")
        )
        assertEquals(listOf("a"), noteSections(entries, today, "ebais MEDICA").upcoming.map { it.note.id })
        assertEquals(listOf("b"), noteSections(entries, today, "reunion").past.map { it.note.id })
        assertTrue(noteSections(entries, today, "lancha").isEmpty)
    }

    @Test fun `filters separate notes reminders and guards and guards are found by name`() {
        val guard = DayNote("g", today.plusDays(1).toString(), "", guard = GuardShift.NIGHT.name)
        val reminder = DayNote("r", today.plusDays(2).toString(), "Pagar luz", reminderTime = "08:00")
        val note = DayNote("n", today.plusDays(3).toString(), "Comprar botas")
        val entries = listOf(guard, reminder, note).map { NoteEntry(it, LocalDate.parse(it.date), searchKeyOf(it)) }
        fun ids(filter: NoteFilter, query: String = "") = noteSections(entries, today, query, filter).upcoming.map { it.note.id }
        assertEquals(listOf("g", "r", "n"), ids(NoteFilter.ALL))
        assertEquals(listOf("r", "n"), ids(NoteFilter.NOTES))
        assertEquals(listOf("r"), ids(NoteFilter.REMINDERS))
        assertEquals(listOf("g"), ids(NoteFilter.GUARDS))
        assertEquals(listOf("g"), ids(NoteFilter.ALL, "guardia noche"))
    }

    @Test fun `list shows type and reminder time and opens the chosen day`() {
        var opened: LocalDate? = null
        val notes = listOf(
            DayNote("r", today.plusDays(3).toString(), "Llevar uniforme", reminderTime = "07:30"),
            DayNote("n", today.minusDays(5).toString(), "Cambio de turno con Carlos")
        )
        rule.setContent { RolendarioTheme {
            NotesListDialog(notes, today, onOpenDate = { opened = it }, onDismiss = {})
        } }
        rule.onNodeWithText("Próximos").assertIsDisplayed()
        rule.onNodeWithText("Anteriores").assertIsDisplayed()
        // Igual que en el panel del día: la insignia dice el tipo y el aviso va con su hora.
        rule.onNodeWithText("Aviso · 07:30").assertIsDisplayed()
        rule.onNodeWithText("Apunte").assertDoesNotExist()
        rule.onNodeWithText("En 3 días").assertIsDisplayed()

        rule.onNodeWithTag("notes_list_search").performTextInput("carlos")
        rule.onNodeWithText("Llevar uniforme").assertDoesNotExist()
        rule.onNodeWithText("Próximos").assertDoesNotExist()
        rule.onNodeWithTag("notes_list_n").performClick()
        assertEquals(today.minusDays(5), opened)
    }

    @Test fun `empty calendar explains how to add a note`() {
        rule.setContent { RolendarioTheme { NotesListDialog(emptyList(), today, {}, {}) } }
        rule.onNodeWithTag("notes_list_empty").assertIsDisplayed()
        rule.onNodeWithTag("notes_list_search").assertDoesNotExist()
    }

    @Test fun `the four filters fit in one row at phone width with their counts`() {
        val notes = listOf(
            DayNote("g", today.plusDays(1).toString(), "", guard = GuardShift.NIGHT.name, guardHours = "00:00–11:00"),
            DayNote("r", today.plusDays(2).toString(), "Pagar luz", reminderTime = "08:00"),
            DayNote("n", today.plusDays(3).toString(), "Comprar botas")
        )
        rule.setContent { RolendarioTheme { NotesListDialog(notes, today, onOpenDate = {}, onDismiss = {}) } }
        val row = rule.onNodeWithTag("notes_list_filters").fetchSemanticsNode().boundsInRoot
        listOf("all" to "Todo 3", "notes" to "Apuntes 2", "reminders" to "Recordar 1", "guards" to "Guardias 1").forEach { (tag, label) ->
            val chip = rule.onNodeWithTag("notes_filter_$tag").assert(hasText(label)).fetchSemanticsNode().boundsInRoot
            assertTrue("$label debe caber en la fila: $chip / $row", chip.right <= row.right + 0.5f)
        }
        // La guardia muestra el horario con el que se guardó.
        rule.onNodeWithText("Guardia de noche").assertIsDisplayed()
        rule.onNodeWithText("00:00–11:00").assertIsDisplayed()
    }
}
