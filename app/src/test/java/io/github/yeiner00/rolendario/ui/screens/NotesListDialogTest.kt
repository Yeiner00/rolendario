package io.github.yeiner00.rolendario.ui.screens

import androidx.compose.ui.test.*
import androidx.compose.ui.unit.sp
import androidx.compose.ui.test.junit4.v2.createComposeRule
import io.github.yeiner00.rolendario.data.entity.DayNote
import io.github.yeiner00.rolendario.data.entity.GuardHours
import io.github.yeiner00.rolendario.data.entity.GuardShift
import io.github.yeiner00.rolendario.data.entity.Mark
import io.github.yeiner00.rolendario.ui.theme.RolendarioTheme
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "+w393dp-h851dp-mdpi")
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

    private val guards = MarkCatalog(listOf(Mark.guard(GuardShift.DAY), Mark.guard(GuardShift.NIGHT)))

    @Test fun `filters separate notes from each mark and marks are found by name`() {
        val guard = DayNote("g", today.plusDays(1).toString(), "", markId = GuardShift.NIGHT.name)
        val reminder = DayNote("r", today.plusDays(2).toString(), "Pagar luz", reminderTime = "08:00")
        val note = DayNote("n", today.plusDays(3).toString(), "Comprar botas")
        val entries = listOf(guard, reminder, note).map { NoteEntry(it, LocalDate.parse(it.date), searchKeyOf(it, guards)) }
        fun ids(filter: NoteFilter, query: String = "") = noteSections(entries, today, query, filter).upcoming.map { it.note.id }
        assertEquals(listOf("g", "r", "n"), ids(NoteFilter.All))
        assertEquals(listOf("r", "n"), ids(NoteFilter.Notes))
        assertEquals(listOf("g"), ids(NoteFilter.OfMark("NIGHT")))
        assertEquals(emptyList<String>(), ids(NoteFilter.OfMark("DAY")))
        assertEquals(listOf("g"), ids(NoteFilter.All, "guardia noche"))
        // El filtro sobrevive a rotar la pantalla por su clave.
        listOf(NoteFilter.All, NoteFilter.Notes, NoteFilter.OfMark("m-1")).forEach { assertEquals(it, NoteFilter.parse(it.key)) }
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

    @Test fun `todo apuntes and one chip per mark fit in one row with their counts`() {
        val notes = listOf(
            DayNote("g", today.plusDays(1).toString(), "", markId = GuardShift.NIGHT.name, markHours = "00:00–11:00"),
            DayNote("r", today.plusDays(2).toString(), "Pagar luz", reminderTime = "08:00"),
            DayNote("n", today.plusDays(3).toString(), "Comprar botas")
        )
        rule.setContent { RolendarioTheme {
            androidx.compose.runtime.CompositionLocalProvider(LocalMarkCatalog provides guards) {
                NotesListDialog(notes, today, onOpenDate = {}, onDismiss = {})
            }
        } }
        val row = rule.onNodeWithTag("notes_list_filters").fetchSemanticsNode().boundsInRoot
        val chips = listOf("all" to "3", "notes" to "2", "mark_NIGHT" to "1").map { (tag, label) ->
            val chip = rule.onNodeWithTag("notes_filter_$tag").assert(hasText(label)).fetchSemanticsNode().boundsInRoot
            assertTrue("$label debe caber en la fila: $chip / $row", chip.right <= row.right + 0.5f)
            chip
        }
        chips.forEach { assertEquals("Los tres en la misma fila", chips.first().top, it.top, 0.5f) }
        rule.onNodeWithTag("notes_filter_reminders").assertDoesNotExist()
        // La marca sin registros no tiene chip; la que sí, se nombra para TalkBack.
        rule.onNodeWithTag("notes_filter_mark_DAY").assertDoesNotExist()
        rule.onNodeWithContentDescription("Guardia de noche, 1").assertExists()
        // La guardia muestra el horario con el que se guardó.
        rule.onNodeWithTag("notes_list_g").assert(hasText("Guardia de noche")).assert(hasText("00:00–11:00"))
    }

    @Test fun `the colored glyph lines up with the first line of a long note`() {
        val notes = listOf(DayNote("n", today.plusDays(1).toString(),
            "Charla de parto. Llevar paño, agua, merienda y la carpeta con los papeles del control"))
        rule.setContent { RolendarioTheme { NotesListDialog(notes, today, onOpenDate = {}, onDismiss = {}) } }
        val glyph = rule.onNodeWithTag("entry_glyph", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val text = rule.onNodeWithText("Charla de parto", substring = true, useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        val line = with(rule.density) { 20.sp.toPx() }
        assertTrue("El texto debe ocupar dos líneas: $text", text.height > line * 1.5f)
        assertEquals("La figura va con la primera línea", text.top + line / 2f, glyph.center.y, 1f)
    }

    private fun entry(id: String, date: LocalDate, guard: GuardShift? = null) =
        DayNote(id, date.toString(), "Apunte $id", markId = guard?.name).let { NoteEntry(it, date, searchKeyOf(it)) }

    @Test fun `entries group by month and older years fold into one row`() {
        val entries = listOf(
            entry("up1", today.plusDays(1)), entry("up2", today.plusMonths(2)),
            entry("p1", today.minusDays(2)), entry("p2", today.minusMonths(1)),
            entry("y1", LocalDate.of(today.year - 1, 12, 24)), entry("y2", LocalDate.of(today.year - 1, 11, 2)),
            entry("y3", LocalDate.of(today.year - 2, 3, 1))
        )
        val sections = noteSections(entries, today, "")
        val folded = bitacoraRows(sections, today, emptySet(), expandAll = false)
        assertEquals(listOf(
            "header_up", "month_up_${YearMonth.from(today.plusDays(1))}", "entry_up1",
            "month_up_${YearMonth.from(today.plusMonths(2))}",
            "header_past", "month_past_${YearMonth.from(today.minusDays(2))}", "entry_p1",
            "month_past_${YearMonth.from(today.minusMonths(1))}",
            "year_${today.year - 1}", "year_${today.year - 2}"
        ), folded.map { it.key })
        assertEquals(2, (folded.single { it.key == "year_${today.year - 1}" } as BitacoraRow.Year).count)

        val open = bitacoraRows(sections, today, setOf("year_${today.year - 1}"), expandAll = false)
        val lastYear = open.dropWhile { it.key != "year_${today.year - 1}" }.drop(1).takeWhile { it !is BitacoraRow.Year }
        assertEquals(listOf("month_past_${today.year - 1}-12", "month_past_${today.year - 1}-11"),
            lastYear.map { it.key })
        assertEquals(1, (lastYear.first() as BitacoraRow.Month).count)
        // Al buscar o filtrar, todos los años se abren para no esconder coincidencias.
        assertTrue(bitacoraRows(sections, today, emptySet(), expandAll = true).any { it.key == "entry_y3" })
    }

    @Test fun `the first seven days stay visible across month and year boundaries without duplicates`() {
        for (now in listOf(today, LocalDate.of(2026, 12, 30), LocalDate.of(2028, 2, 28))) {
            val entries = listOf(8L, 7L, 2L, 0L, 7L).mapIndexed { index, days ->
                entry("n$index", now.plusDays(days))
            }
            val sections = noteSections(entries, now, "")
            val next = "month_up_${YearMonth.from(now).plusMonths(1)}"
            val folded = bitacoraRows(sections, now, emptySet(), false)
            val month = folded.single { it.key == next } as BitacoraRow.Month
            assertEquals(4, month.count)
            assertEquals(3, month.pinned)
            assertEquals(false, month.expanded)
            assertEquals(listOf("entry_n3", "entry_n2", "entry_n1", "entry_n4"),
                folded.filterIsInstance<BitacoraRow.Item>().map { it.key })
            val open = bitacoraRows(sections, now, setOf(next), false)
            assertEquals(listOf("entry_n3", "entry_n2", "entry_n1", "entry_n4", "entry_n0"),
                open.filterIsInstance<BitacoraRow.Item>().map { it.key })
        }
    }

    @Test fun `folding the current month keeps imminent events and leaves the past independent`() {
        val now = LocalDate.of(2026, 12, 10)
        val entries = listOf(entry("past", now.minusDays(1)), entry("today", now),
            entry("week", now.plusDays(7)), entry("later", now.plusDays(8)))
        val sections = noteSections(entries, now, "")
        fun visible(vararg keys: String) = bitacoraRows(sections, now, keys.toSet(), false)
            .filterIsInstance<BitacoraRow.Item>().map { it.entry.note.id }
        assertEquals(listOf("today", "week", "later", "past"), visible())
        assertEquals(listOf("today", "week", "past"), visible("month_up_2026-12"))
        assertEquals(listOf("today", "week", "later"), visible("month_past_2026-12"))
    }

    @Test fun `a partially visible month can be opened and folded and filters preserve its state`() {
        val notes = listOf(
            DayNote("near", today.plusDays(7).toString(), "Cita"),
            DayNote("later", today.plusDays(8).toString(), "Curso"),
            DayNote("old", today.minusMonths(1).toString(), "", markId = GuardShift.DAY.name)
        )
        rule.setContent { RolendarioTheme {
            androidx.compose.runtime.CompositionLocalProvider(LocalMarkCatalog provides guards) {
                NotesListDialog(notes, today, {}, {})
            }
        } }
        val month = rule.onNodeWithTag("month_up_2026-12")
        month.assert(hasText("1 de 2")).performClick()
        rule.onNodeWithText("Curso").assertIsDisplayed()
        rule.onNodeWithTag("notes_filter_mark_DAY").performClick()
        rule.onNodeWithTag("notes_list_old").assertIsDisplayed()
        rule.onNodeWithTag("month_past_2026-10").assertHasNoClickAction()
        rule.onNodeWithTag("notes_filter_all").performClick()
        rule.onNodeWithText("Curso").assertIsDisplayed()
        rule.onNodeWithTag("notes_list_old").assertDoesNotExist()
        month.performClick()
        rule.onNodeWithText("Curso").assertDoesNotExist()
        rule.onNodeWithText("Cita").assertIsDisplayed()
    }

    @Test fun `folding a long month from the sticky header keeps that month in view`() {
        val notes = (1..25).map { DayNote("past$it", today.minusDays(it.toLong()).toString(), "Apunte $it") } +
            (1..15).map { DayNote("old$it", today.minusYears(it.toLong()).toString(), "Anterior $it") }
        rule.setContent { RolendarioTheme { NotesListDialog(notes, today, {}, {}) } }
        rule.onNodeWithTag("notes_list").performScrollToKey("entry_past12")
        val header = rule.onNodeWithTag("month_past_2026-11")
        header.assertIsDisplayed().performClick()
        header.assertIsDisplayed()
        rule.onNodeWithTag("year_2025").assertIsDisplayed()
        rule.onNodeWithTag("notes_list_past12").assertDoesNotExist()
    }

    @Test fun `a folded year opens into months and search reveals matching entries`() {
        val old = LocalDate.of(today.year - 1, 6, 10)
        val notes = listOf(
            DayNote("now", today.minusDays(1).toString(), "Reciente"),
            DayNote("old", old.toString(), "Revisar radios")
        )
        rule.setContent { RolendarioTheme { NotesListDialog(notes, today, onOpenDate = {}, onDismiss = {}) } }
        rule.onNodeWithTag("year_${today.year - 1}").assertIsDisplayed()
        rule.onNodeWithText("Revisar radios").assertDoesNotExist()
        rule.onNodeWithTag("year_${today.year - 1}").performClick()
        rule.onNodeWithText("Revisar radios").assertDoesNotExist()
        rule.onNodeWithTag("month_past_${today.year - 1}-06").performClick()
        rule.onNodeWithText("Revisar radios").assertIsDisplayed()
        rule.onNodeWithText("Junio ${today.year - 1}", substring = true).assertExists()
        rule.onNodeWithTag("year_${today.year - 1}").performClick()
        rule.onNodeWithText("Revisar radios").assertDoesNotExist()
        rule.onNodeWithTag("notes_list_search").performTextInput("radios")
        rule.onNodeWithText("Revisar radios").assertIsDisplayed()
        rule.onNodeWithTag("notes_list_search").performTextClearance()
        rule.onNodeWithText("Revisar radios").assertDoesNotExist()
    }

    @Test fun `distant dates read in months and years`() {
        assertEquals("Hoy", listRelativeLabel(testResources, today, today))
        assertEquals("Hace 59 días", listRelativeLabel(testResources, today.minusDays(59), today))
        assertEquals("Hace 3 meses", listRelativeLabel(testResources, today.minusMonths(3), today))
        assertEquals("Hace 1 año", listRelativeLabel(testResources, today.minusMonths(13), today))
        assertEquals("Hace 2 años", listRelativeLabel(testResources, today.minusYears(2), today))
        assertEquals("En 5 meses", listRelativeLabel(testResources, today.plusMonths(5), today))
        assertEquals("Diciembre 2026", monthHeaderLabel(YearMonth.of(2026, 12)))
    }

    @Test fun `a mark detail is shown after its name and can be searched`() {
        val catalog = MarkCatalog(listOf(Mark("curso", "Capacitación", "flag", "CA", "green", null, 0)))
        val notes = listOf(DayNote("c", today.plusDays(1).toString(), "Primeros auxilios", markId = "curso", markHours = "08:00–16:00"))
        rule.setContent { RolendarioTheme {
            androidx.compose.runtime.CompositionLocalProvider(LocalMarkCatalog provides catalog) {
                NotesListDialog(notes, today, onOpenDate = {}, onDismiss = {})
            }
        } }
        rule.onNodeWithTag("notes_list_c").assert(hasText("Capacitación · Primeros auxilios")).assert(hasText("08:00–16:00"))
        rule.onNodeWithTag("notes_list_search").performTextInput("auxilios")
        rule.onNodeWithTag("notes_list_c").assertExists()
    }

    @Test fun `deleted marks are filtered together`() {
        val catalog = MarkCatalog(listOf(Mark.guard(GuardShift.NIGHT)))
        fun mark(id: String, day: Int, markId: String) =
            DayNote(id, LocalDate.of(2026, 11, day).toString(), "", markId = markId)
                .let { NoteEntry(it, LocalDate.parse(it.date), searchKeyOf(it, catalog), markKeyOf(it, catalog)) }
        val entries = listOf(mark("n", 4, "NIGHT"), mark("x", 21, "borrada"), mark("y", 22, "otra-borrada"))
        assertEquals(listOf("x", "y"), noteSections(entries, LocalDate.of(2026, 11, 1), "", NoteFilter.OfMark(DELETED_MARKS))
            .upcoming.map { it.note.id })
    }

    @Test fun `the current month is split between upcoming and past with separate counts`() {
        val catalog = MarkCatalog(listOf(Mark.guard(GuardShift.NIGHT)))
        fun night(id: String, date: LocalDate) =
            DayNote(id, date.toString(), "", markId = "NIGHT", markHours = "00:00–11:00").let { NoteEntry(it, date, searchKeyOf(it, catalog)) }
        val entries = listOf(night("past", today.minusDays(2)), night("next", today), entry("old", today.minusMonths(1), "Nota"))
        val rows = bitacoraRows(noteSections(entries, today, ""), today, emptySet(), expandAll = false)
        val month = YearMonth.from(today)
        assertEquals(listOf(
            "header_up", "month_up_$month", "entry_next",
            "header_past", "month_past_$month", "entry_past", "month_past_${month.minusMonths(1)}"
        ), rows.map { it.key })
        assertEquals(listOf(1, 1, 1), rows.filterIsInstance<BitacoraRow.Month>().map { it.count })
    }

    @Test fun `filters are icons with a count and a spoken name`() {
        val catalog = MarkCatalog(listOf(Mark.guard(GuardShift.DAY), Mark.guard(GuardShift.NIGHT)))
        val notes = listOf(
            DayNote("n1", today.minusDays(3).toString(), "", markId = "NIGHT", markHours = "00:00–11:00"),
            DayNote("n2", today.minusDays(1).toString(), "", markId = "NIGHT", markHours = "23:00–11:00"),
            DayNote("d1", today.minusDays(2).toString(), "", markId = "DAY", markHours = "13:00–00:00"),
            DayNote("a", today.minusDays(4).toString(), "Cambio de turno")
        )
        rule.setContent { RolendarioTheme {
            androidx.compose.runtime.CompositionLocalProvider(LocalMarkCatalog provides catalog) {
                NotesListDialog(notes, today, onOpenDate = {}, onDismiss = {})
            }
        } }
        rule.onNodeWithTag("notes_filter_all").assert(hasContentDescription("Todo, 4"))
        rule.onNodeWithTag("notes_filter_notes").assert(hasContentDescription("Apuntes, 1"))
        rule.onNodeWithTag("notes_filter_mark_NIGHT").assert(hasContentDescription("Guardia de noche, 2"))
        rule.onNodeWithTag("notes_filter_mark_NIGHT").performClick()
        rule.onNodeWithTag("notes_list_d1").assertDoesNotExist()
        rule.onNodeWithTag("notes_list_a").assertDoesNotExist()
        rule.onNodeWithTag("notes_list_n2").assertExists()
    }
}
