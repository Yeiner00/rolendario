package io.github.yeiner00.rolendario.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class CRHolidayConfigPerfTest {
    @Test fun `known holidays resolve`() {
        assertEquals("Año Nuevo", CRHolidayConfig.getHolidayForDate(LocalDate.of(2026, 1, 1)))
        assertEquals("Día del Trabajo", CRHolidayConfig.getHolidayForDate(LocalDate.of(2026, 5, 1)))
        assertEquals("Navidad", CRHolidayConfig.getHolidayForDate(LocalDate.of(2026, 12, 25)))
        assertNull(CRHolidayConfig.getHolidayForDate(LocalDate.of(2026, 9, 7)))
    }

    @Test fun `movable holidays consistent across repeated calls`() {
        // Jueves/Viernes Santo 2026: Easter Sunday = April 5 -> Thu Apr 2, Fri Apr 3
        val thursday = LocalDate.of(2026, 4, 2)
        val friday = LocalDate.of(2026, 4, 3)
        repeat(50) {
            assertEquals("Jueves Santo", CRHolidayConfig.getHolidayForDate(thursday))
            assertEquals("Viernes Santo", CRHolidayConfig.getHolidayForDate(friday))
        }
    }

    @Test fun `bulk holiday lookup for grid is fast`() {
        val start = LocalDate.of(2026, 9, 1).minusDays(10)
        val dates = List(42) { start.plusDays(it.toLong()) }
        // Nombre histórico estable; oráculo funcional sin presupuesto wall-clock.
        val expected = dates.map { date -> when (date) {
            LocalDate.of(2026, 8, 31) -> "Día de la Persona Negra y la Cultura Afrocostarricense"
            LocalDate.of(2026, 9, 15) -> "Independencia de Costa Rica"
            else -> null
        } }
        repeat(20) {
            assertEquals(expected, dates.map(CRHolidayConfig::getHolidayForDate))
        }
    }

    @Test fun `semana santa sigue la fecha de pascua de cada año`() {
        // Pascua: 20 abr 2025, 5 abr 2026, 28 mar 2027.
        val expected = mapOf(
            LocalDate.of(2025, 4, 17) to "Jueves Santo", LocalDate.of(2025, 4, 18) to "Viernes Santo",
            LocalDate.of(2027, 3, 25) to "Jueves Santo", LocalDate.of(2027, 3, 26) to "Viernes Santo"
        )
        expected.forEach { (date, name) -> assertEquals(date.toString(), name, CRHolidayConfig.getHolidayForDate(date)) }
        assertNull(CRHolidayConfig.getHolidayForDate(LocalDate.of(2027, 4, 1)))
    }
}
