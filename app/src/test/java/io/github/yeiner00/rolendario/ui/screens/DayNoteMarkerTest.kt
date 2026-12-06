package io.github.yeiner00.rolendario.ui.screens

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import io.github.yeiner00.rolendario.data.entity.DayNoteCounts
import io.github.yeiner00.rolendario.data.entity.ShiftConfig
import io.github.yeiner00.rolendario.ui.theme.RolendarioTheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.YearMonth

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DayNoteMarkerTest {
    @get:Rule val rule = createComposeRule()

    @Test fun `notes coexist with holiday and pay markers including adjacent dates`() {
        val holiday = LocalDate.of(2026, 5, 1)
        val pay = LocalDate.of(2026, 5, 27)
        val adjacent = LocalDate.of(2026, 4, 30)
        val marked = mutableStateOf(setOf(holiday, pay, adjacent))
        rule.setContent { RolendarioTheme {
            CalendarDaysGrid(YearMonth.of(2026, 5), holiday, ShiftConfig.DEFAULT,
                false, {}, noteCounts = marked.value.associateWith { DayNoteCounts(notes = 1) })
        } }
        rule.onAllNodesWithTag("note_marker", useUnmergedTree = true).assertCountEquals(3)
        val holidayCell = rule.onNode(hasContentDescription("Día 1, mayo de 2026", substring = true), useUnmergedTree = true)
        holidayCell.assert(hasContentDescription("con notas", substring = true))
        holidayCell.assert(hasAnyDescendant(hasTestTag("holiday_marker")))
        val payCell = rule.onNode(hasContentDescription("Día 27, mayo de 2026", substring = true), useUnmergedTree = true)
        payCell.assert(hasAnyDescendant(hasTestTag("pay_marker")))
        val noteMarker = rule.onNode(hasTestTag("note_marker") and hasAnyAncestor(
            hasContentDescription("Día 27, mayo de 2026", substring = true)), useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val payMarker = rule.onNode(hasTestTag("pay_marker") and hasAnyAncestor(
            hasContentDescription("Día 27, mayo de 2026", substring = true)), useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        // Pago arriba a la derecha del número; la insignia del apunte, abajo a la izquierda.
        assertTrue("Note and pay indicators must stay apart", !payMarker.overlaps(noteMarker))
        rule.runOnIdle { marked.value = emptySet() }
        rule.onAllNodesWithTag("note_marker", useUnmergedTree = true).assertCountEquals(0)
        holidayCell.assert(!hasContentDescription("con notas", substring = true))
        rule.onAllNodesWithTag("holiday_marker", useUnmergedTree = true).assertCountEquals(1)
        assertTrue(rule.onAllNodesWithTag("pay_marker", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())
    }
}
