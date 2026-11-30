package io.github.yeiner00.rolendario.ui.screens

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RelativeDayLabelTest {
    private val today = LocalDate.of(2026, 11, 30)

    @Test fun `today has no label`() = assertNull(relativeDayLabel(today, today))

    @Test fun `adjacent days use words`() {
        assertEquals("Mañana", relativeDayLabel(today.plusDays(1), today))
        assertEquals("Ayer", relativeDayLabel(today.minusDays(1), today))
    }

    @Test fun `future and past count days across months and years`() {
        assertEquals("En 20 días", relativeDayLabel(today.plusDays(20), today))
        assertEquals("Hace 20 días", relativeDayLabel(today.minusDays(20), today))
        assertEquals("En 365 días", relativeDayLabel(today.plusYears(1), today))
        assertEquals("Hace 20 d", relativeDayLabel(today.minusDays(20), today, compact = true))
    }

    @Test fun `panel date is short and shows the year only outside the current one`() {
        assertEquals("Lunes 30 nov", shortDayLabel(today, 2026))
        assertEquals("Miércoles 30 sep", shortDayLabel(LocalDate.of(2026, 9, 30), 2026))
        assertEquals("Martes 5 ene 2027", shortDayLabel(LocalDate.of(2027, 1, 5), 2026))
    }
}
