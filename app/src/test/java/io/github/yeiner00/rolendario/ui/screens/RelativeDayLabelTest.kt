package io.github.yeiner00.rolendario.ui.screens

import org.robolectric.annotation.Config
import org.robolectric.RobolectricTestRunner
import org.junit.runner.RunWith
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RelativeDayLabelTest {
    private val today = LocalDate.of(2026, 11, 30)

    @Test fun `today has no label`() = assertNull(relativeDayLabel(testResources, today, today))

    @Test fun `adjacent days use words`() {
        assertEquals("Mañana", relativeDayLabel(testResources, today.plusDays(1), today))
        assertEquals("Ayer", relativeDayLabel(testResources, today.minusDays(1), today))
    }

    @Test fun `future and past count days across months and years`() {
        assertEquals("En 20 días", relativeDayLabel(testResources, today.plusDays(20), today))
        assertEquals("Hace 20 días", relativeDayLabel(testResources, today.minusDays(20), today))
        assertEquals("En 365 días", relativeDayLabel(testResources, today.plusYears(1), today))
        assertEquals("Hace 20 d", relativeDayLabel(testResources, today.minusDays(20), today, compact = true))
    }

    @Test fun `panel date is short and shows the year only outside the current one`() {
        assertEquals("Lunes 30 nov", shortDayLabel(testResources, today, 2026))
        assertEquals("Miércoles 30 sep", shortDayLabel(testResources, LocalDate.of(2026, 9, 30), 2026))
        assertEquals("Martes 5 ene 2027", shortDayLabel(testResources, LocalDate.of(2027, 1, 5), 2026))
    }

    @Test fun `english labels follow the english resources`() {
        val english = englishResources()
        assertEquals("Tomorrow", relativeDayLabel(english, today.plusDays(1), today))
        assertEquals("In 20 days", relativeDayLabel(english, today.plusDays(20), today))
        assertEquals("20 days ago", relativeDayLabel(english, today.minusDays(20), today))
        assertEquals("20 d ago", relativeDayLabel(english, today.minusDays(20), today, compact = true))
        assertEquals("Monday, Nov 30", shortDayLabel(english, today, 2026))
        assertEquals("Tuesday, Jan 5, 2027", shortDayLabel(english, LocalDate.of(2027, 1, 5), 2026))
    }
}
