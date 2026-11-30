package io.github.yeiner00.rolendario.ui.screens

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import io.github.yeiner00.rolendario.data.entity.DayNote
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
        rule.onNodeWithText("Recordatorio · 07:30").assertIsDisplayed()
        rule.onNodeWithText("Nota").assertIsDisplayed()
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
}
