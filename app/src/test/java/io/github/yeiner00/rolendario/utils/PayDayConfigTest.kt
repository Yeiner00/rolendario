package io.github.yeiner00.rolendario.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class PayDayConfigTest {
    @Test fun `quincenas de enero`() {
        assertEquals("Primera quincena", PayDayConfig.getPayInfo(LocalDate.of(2026, 1, 13)))
        assertEquals("Segunda quincena", PayDayConfig.getPayInfo(LocalDate.of(2026, 1, 28)))
    }
    @Test fun `especiales`() {
        assertEquals("Salario Escolar", PayDayConfig.getPayInfo(LocalDate.of(2026, 1, 23)))
        assertEquals("Aguinaldo", PayDayConfig.getPayInfo(LocalDate.of(2026, 12, 4)))
    }
    @Test fun `resto de quincenas del año`() {
        val expected = mapOf(
            LocalDate.of(2026, 2, 13) to "Primera quincena",
            LocalDate.of(2026, 2, 25) to "Segunda quincena",
            LocalDate.of(2026, 3, 13) to "Primera quincena",
            LocalDate.of(2026, 3, 26) to "Segunda quincena",
            LocalDate.of(2026, 4, 14) to "Primera quincena",
            LocalDate.of(2026, 4, 27) to "Segunda quincena",
            LocalDate.of(2026, 5, 14) to "Primera quincena",
            LocalDate.of(2026, 5, 27) to "Segunda quincena",
            LocalDate.of(2026, 6, 12) to "Primera quincena",
            LocalDate.of(2026, 6, 26) to "Segunda quincena",
            LocalDate.of(2026, 7, 14) to "Primera quincena",
            LocalDate.of(2026, 7, 28) to "Segunda quincena",
            LocalDate.of(2026, 8, 14) to "Primera quincena",
            LocalDate.of(2026, 8, 26) to "Segunda quincena",
            LocalDate.of(2026, 9, 14) to "Primera quincena",
            LocalDate.of(2026, 9, 28) to "Segunda quincena",
            LocalDate.of(2026, 10, 14) to "Primera quincena",
            LocalDate.of(2026, 10, 28) to "Segunda quincena",
            LocalDate.of(2026, 11, 13) to "Primera quincena",
            LocalDate.of(2026, 11, 26) to "Segunda quincena",
            LocalDate.of(2026, 12, 14) to "Primera quincena",
            LocalDate.of(2026, 12, 24) to "Segunda quincena"
        )
        expected.forEach { (date, label) -> assertEquals(label, PayDayConfig.getPayInfo(date)) }
    }
    @Test fun `dias normales y otros años devuelven null`() {
        assertNull(PayDayConfig.getPayInfo(LocalDate.of(2026, 1, 15)))
        assertNull(PayDayConfig.getPayInfo(LocalDate.of(2026, 9, 7)))
        assertNull(PayDayConfig.getPayInfo(LocalDate.of(2025, 1, 13)))
        assertNull(PayDayConfig.getPayInfo(LocalDate.of(2028, 1, 13)))
    }

    @Test fun `fechas de 2027 del calendario de la Tesoreria`() {
        val quincenas = listOf(
            1 to (13 to 27), 2 to (12 to 24), 3 to (12 to 24), 4 to (14 to 27),
            5 to (14 to 27), 6 to (14 to 28), 7 to (14 to 27), 8 to (13 to 26),
            9 to (14 to 28), 10 to (14 to 27), 11 to (12 to 26), 12 to (14 to 24)
        )
        for ((month, days) in quincenas) {
            assertEquals("Primera quincena", PayDayConfig.getPayInfo(LocalDate.of(2027, month, days.first)))
            assertEquals("Segunda quincena", PayDayConfig.getPayInfo(LocalDate.of(2027, month, days.second)))
        }
        assertEquals("Salario Escolar", PayDayConfig.getPayInfo(LocalDate.of(2027, 1, 25)))
        assertEquals("Aguinaldo", PayDayConfig.getPayInfo(LocalDate.of(2027, 12, 6)))
        assertEquals(26, PayDayConfig.datesOf(2027).size)
    }

    @Test fun `cada año publicado tiene sus quincenas, salario escolar y aguinaldo`() {
        assertTrue(PayDayConfig.years.isNotEmpty())
        for (year in PayDayConfig.years) {
            val dates = PayDayConfig.datesOf(year)
            assertTrue("$year: fechas de otro año", dates.keys.all { it.year == year })
            for (month in java.time.Month.entries) {
                val labels = dates.filterKeys { it.month == month }.values.toList()
                assertEquals("$year-$month primera quincena", 1, labels.count { it == PayDayConfig.FIRST_PAY })
                assertEquals("$year-$month segunda quincena", 1, labels.count { it == PayDayConfig.SECOND_PAY })
                val first = dates.entries.single { it.key.month == month && it.value == PayDayConfig.FIRST_PAY }.key
                val second = dates.entries.single { it.key.month == month && it.value == PayDayConfig.SECOND_PAY }.key
                assertTrue("$year-$month: la primera quincena va antes", first < second)
            }
            assertEquals("$year salario escolar", 1, dates.values.count { it == PayDayConfig.SCHOOL_SALARY })
            assertEquals("$year aguinaldo", 1, dates.values.count { it == PayDayConfig.AGUINALDO })
        }
    }

    @Test fun `solo los años publicados tienen fechas de pago`() {
        val last = PayDayConfig.years.last()
        assertTrue(PayDayConfig.hasPayDates(last))
        assertFalse(PayDayConfig.hasPayDates(PayDayConfig.years.first() - 1))
        assertFalse(PayDayConfig.hasPayDates(last + 1))
    }
}
