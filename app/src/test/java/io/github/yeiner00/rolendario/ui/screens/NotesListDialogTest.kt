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
        val chips = listOf("all" to "Todo 3", "notes" to "Apuntes 2", "mark_NIGHT" to "1").map { (tag, label) ->
            val chip = rule.onNodeWithTag("notes_filter_$tag").assert(hasText(label)).fetchSemanticsNode().boundsInRoot
            assertTrue("$label debe caber en la fila: $chip / $row", chip.right <= row.right + 0.5f)
            chip
        }
        chips.forEach { assertEquals("Los tres en la misma fila", chips.first().top, it.top, 0.5f) }
        rule.onNodeWithTag("notes_filter_reminders").assertDoesNotExist()
        // La marca sin registros no tiene chip; la que sí, se nombra para TalkBack.
        rule.onNodeWithTag("notes_filter_mark_DAY").assertDoesNotExist()
        rule.onNodeWithContentDescription("Guardia de noche, 1").assertExists()
        // La guardia muestra el horario con el que se guardó; el resumen del mes también la nombra.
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
            "header_Próximos", "month_up_${YearMonth.from(today.plusDays(1))}", "entry_up1",
            "month_up_${YearMonth.from(today.plusMonths(2))}", "entry_up2",
            "header_Anteriores", "month_past_${YearMonth.from(today.minusDays(2))}", "entry_p1",
            "month_past_${YearMonth.from(today.minusMonths(1))}", "entry_p2",
            "year_${today.year - 1}", "year_${today.year - 2}"
        ), folded.map { it.key })
        assertEquals(2, (folded.single { it.key == "year_${today.year - 1}" } as BitacoraRow.Year).count)

        val open = bitacoraRows(sections, today, setOf(today.year - 1), expandAll = false)
        val lastYear = open.dropWhile { it.key != "year_${today.year - 1}" }.drop(1).takeWhile { it !is BitacoraRow.Year }
        assertEquals(listOf("month_past_${today.year - 1}-12", "entry_y1", "month_past_${today.year - 1}-11", "entry_y2"),
            lastYear.map { it.key })
        assertEquals(1, (lastYear.first() as BitacoraRow.Month).count)
        // Al buscar o filtrar, todos los años se abren para no esconder coincidencias.
        assertTrue(bitacoraRows(sections, today, emptySet(), expandAll = true).any { it.key == "entry_y3" })
    }

    @Test fun `tapping a folded year opens it and search opens matching years`() {
        val old = LocalDate.of(today.year - 1, 6, 10)
        val notes = listOf(
            DayNote("now", today.minusDays(1).toString(), "Reciente"),
            DayNote("old", old.toString(), "Revisar radios")
        )
        rule.setContent { RolendarioTheme { NotesListDialog(notes, today, onOpenDate = {}, onDismiss = {}) } }
        rule.onNodeWithTag("year_${today.year - 1}").assertIsDisplayed()
        rule.onNodeWithText("Revisar radios").assertDoesNotExist()
        rule.onNodeWithTag("year_${today.year - 1}").performClick()
        rule.onNodeWithText("Revisar radios").assertIsDisplayed()
        rule.onNodeWithText("Junio ${today.year - 1}", substring = true).assertExists()
        rule.onNodeWithTag("year_${today.year - 1}").performClick()
        rule.onNodeWithText("Revisar radios").assertDoesNotExist()
        rule.onNodeWithTag("notes_list_search").performTextInput("radios")
        rule.onNodeWithText("Revisar radios").assertIsDisplayed()
    }

    @Test fun `distant dates read in months and years`() {
        assertEquals("Hoy", listRelativeLabel(today, today))
        assertEquals("Hace 59 días", listRelativeLabel(today.minusDays(59), today))
        assertEquals("Hace 3 meses", listRelativeLabel(today.minusMonths(3), today))
        assertEquals("Hace 1 año", listRelativeLabel(today.minusMonths(13), today))
        assertEquals("Hace 2 años", listRelativeLabel(today.minusYears(2), today))
        assertEquals("En 5 meses", listRelativeLabel(today.plusMonths(5), today))
        assertEquals("Diciembre 2026", monthHeaderLabel(YearMonth.of(2026, 12)))
    }

    @Test fun `monthly totals count days and hours per mark in catalog order`() {
        val extra = Mark("extra", "Horas extra", "clock", "HE", "green", null, 2)
        val catalog = MarkCatalog(listOf(Mark.guard(GuardShift.DAY), Mark.guard(GuardShift.NIGHT), extra))
        fun mark(id: String, day: Int, markId: String, hours: String?) =
            DayNote(id, LocalDate.of(2026, 11, day).toString(), "", markId = markId, markHours = hours)
                .let { NoteEntry(it, LocalDate.parse(it.date), searchKeyOf(it, catalog), markKeyOf(it, catalog)) }
        val entries = listOf(
            mark("e1", 3, "extra", "15:00–18:30"), mark("n1", 4, "NIGHT", "00:00–11:00"),
            mark("n2", 12, "NIGHT", null), mark("e2", 20, "extra", null),
            mark("x", 21, "borrada", "08:00–16:00"), mark("y", 22, "otra-borrada", null),
            entry("nota", LocalDate.of(2026, 11, 5), "Sin marca")
        )
        // La guardia sin horario guardado cuenta con el original; la marca sin horario, solo en días.
        // Las eliminadas se ven iguales: van juntas y solo en días.
        assertEquals(listOf(
            MarkTotal("NIGHT", 2, 22 * 60, 2), MarkTotal("extra", 2, 210, 1), MarkTotal(DELETED_MARKS, 2, 0, 0)
        ), markTotals(entries, catalog))
        assertEquals(listOf("x", "y"), noteSections(entries, LocalDate.of(2026, 11, 1), "", NoteFilter.OfMark(DELETED_MARKS))
            .upcoming.map { it.note.id })
        assertEquals(11 * 60, GuardHours.parse("13:00–00:00")!!.minutes)
        assertEquals(8 * 60, GuardHours.parse("22:00–06:00")!!.minutes)
        assertEquals("44 h", durationLabel(44 * 60))
        assertEquals("3 h 30 min", durationLabel(210))
        assertEquals("1 día", daysLabel(1))
    }

    @Test fun `the current month gets one summary for the whole month`() {
        val catalog = MarkCatalog(listOf(Mark.guard(GuardShift.NIGHT)))
        fun night(id: String, date: LocalDate) =
            DayNote(id, date.toString(), "", markId = "NIGHT", markHours = "00:00–11:00").let { NoteEntry(it, date, searchKeyOf(it, catalog)) }
        val entries = listOf(night("past", today.minusDays(2)), night("next", today), entry("old", today.minusMonths(1), "Nota"))
        val rows = bitacoraRows(noteSections(entries, today, ""), today, emptySet(), expandAll = false, catalog = catalog)
        val month = YearMonth.from(today)
        assertEquals(listOf(
            "header_Próximos", "month_up_$month", "summary_$month", "entry_next",
            "header_Anteriores", "month_past_$month", "entry_past", "month_past_${month.minusMonths(1)}", "entry_old"
        ), rows.map { it.key })
        assertEquals(listOf(MarkTotal("NIGHT", 2, 22 * 60, 2)), (rows[2] as BitacoraRow.Summary).totals)
    }

    @Test fun `the summary shows each mark and the mark filter narrows the list`() {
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
        val month = YearMonth.from(today)
        rule.onNodeWithTag("summary_${month}_NIGHT").assert(hasContentDescription("Guardia de noche, 2 días, 23 horas"))
        rule.onNodeWithTag("summary_${month}_DAY").assert(hasContentDescription("Guardia de día, 1 día, 11 horas"))
        rule.onNodeWithTag("notes_filter_mark_NIGHT").performClick()
        rule.onNodeWithTag("notes_list_d1").assertDoesNotExist()
        rule.onNodeWithTag("notes_list_a").assertDoesNotExist()
        rule.onNodeWithTag("notes_list_n2").assertExists()
        rule.onNodeWithTag("summary_${month}_DAY").assertDoesNotExist()
        rule.onNodeWithTag("summary_${month}_NIGHT").assertExists()
    }
}
