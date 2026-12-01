package io.github.yeiner00.rolendario.data.entity

import io.github.yeiner00.rolendario.ui.screens.listedDate
import io.github.yeiner00.rolendario.ui.viewmodel.groupWithYearly
import io.github.yeiner00.rolendario.ui.viewmodel.withYearlyCounts
import java.time.LocalDate
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class YearlyReminderTest {
    private val birthday = DayNote("b", "2026-12-05", "Cumpleaños", "08:00", "t", repeatYearly = true)

    @Test fun `one time reminder is due once and never after delivery`() {
        val once = birthday.copy(repeatYearly = false)
        val now = LocalDateTime.of(2026, 11, 30, 12, 0)
        assertEquals(LocalDateTime.of(2026, 12, 5, 8, 0), once.dueAt(now))
        assertNull(once.copy(delivered = true).dueAt(now))
    }

    @Test fun `yearly reminder moves to next year after each delivery`() {
        assertEquals(LocalDateTime.of(2026, 12, 5, 8, 0), birthday.dueAt(LocalDateTime.of(2026, 11, 30, 12, 0)))
        val delivered = birthday.copy(deliveredOccurrence = "2026-12-05")
        assertEquals(LocalDateTime.of(2027, 12, 5, 8, 0), delivered.dueAt(LocalDateTime.of(2026, 12, 5, 8, 1)))
    }

    @Test fun `missed yearly reminders alert once for the latest missed date`() {
        val delivered = birthday.copy(deliveredOccurrence = "2026-12-05")
        // Teléfono apagado durante dos años: avisa una vez por el último, no por cada uno.
        assertEquals(LocalDateTime.of(2028, 12, 5, 8, 0), delivered.dueAt(LocalDateTime.of(2028, 12, 5, 9, 0)))
    }

    @Test fun `february 29 falls on february 28 in common years`() {
        val leap = birthday.copy(date = "2028-02-29")
        assertEquals(LocalDate.of(2029, 2, 28), leap.occurrenceIn(2029))
        assertEquals(LocalDate.of(2032, 2, 29), leap.occurrenceIn(2032))
    }

    @Test fun `saving after the date passed skips occurrences already behind`() {
        val now = LocalDateTime.of(2027, 12, 5, 9, 0)
        assertEquals(LocalDate.of(2027, 12, 5), lastPassedOccurrence(LocalDate.of(2026, 12, 5), java.time.LocalTime.of(8, 0), now))
        assertNull(lastPassedOccurrence(LocalDate.of(2026, 12, 5), java.time.LocalTime.of(8, 0), LocalDateTime.of(2026, 12, 1, 0, 0)))
    }

    @Test fun `yearly reminders appear on later years in the window and counts`() {
        val start = LocalDate.of(2027, 11, 1)
        val end = LocalDate.of(2028, 1, 31)
        val grouped = groupWithYearly(emptyList(), listOf(birthday), start, end)
        assertEquals(mapOf("2027-12-05" to listOf(birthday)), grouped)
        // El año de origen ya lo cuenta la consulta; no se duplica.
        val origin = mapOf(LocalDate.of(2026, 12, 5) to DayNoteCounts(reminders = 1))
        val counts = withYearlyCounts(origin, listOf(birthday), 2026..2027)
        assertEquals(DayNoteCounts(reminders = 1), counts[LocalDate.of(2026, 12, 5)])
        assertEquals(DayNoteCounts(reminders = 1), counts[LocalDate.of(2027, 12, 5)])
    }

    @Test fun `notes list shows a yearly reminder on its next date`() {
        assertEquals(LocalDate.of(2026, 12, 5), listedDate(birthday, LocalDate.of(2026, 11, 30)))
        assertEquals(LocalDate.of(2027, 12, 5), listedDate(birthday, LocalDate.of(2026, 12, 6)))
        assertEquals(LocalDate.of(2027, 12, 5), listedDate(birthday, LocalDate.of(2027, 12, 5)))
        val once = birthday.copy(repeatYearly = false)
        assertEquals(LocalDate.of(2026, 12, 5), listedDate(once, LocalDate.of(2027, 1, 1)))
    }
}
