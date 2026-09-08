package com.example.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class PayDayConfigTest {
    @Test fun `quincenas de enero`() {
        assertEquals("Activos · primera quincena", PayDayConfig.getPayInfo(LocalDate.of(2026, 1, 13)))
        assertEquals("Activos · segunda quincena", PayDayConfig.getPayInfo(LocalDate.of(2026, 1, 28)))
    }
    @Test fun `especiales`() {
        assertEquals("Salario Escolar", PayDayConfig.getPayInfo(LocalDate.of(2026, 1, 23)))
        assertEquals("Aguinaldo", PayDayConfig.getPayInfo(LocalDate.of(2026, 12, 4)))
    }
    @Test fun `resto de quincenas del año`() {
        val expected = mapOf(
            LocalDate.of(2026, 2, 13) to "Activos · primera quincena",
            LocalDate.of(2026, 2, 25) to "Activos · segunda quincena",
            LocalDate.of(2026, 3, 13) to "Activos · primera quincena",
            LocalDate.of(2026, 3, 26) to "Activos · segunda quincena",
            LocalDate.of(2026, 4, 14) to "Activos · primera quincena",
            LocalDate.of(2026, 4, 27) to "Activos · segunda quincena",
            LocalDate.of(2026, 5, 14) to "Activos · primera quincena",
            LocalDate.of(2026, 5, 27) to "Activos · segunda quincena",
            LocalDate.of(2026, 6, 12) to "Activos · primera quincena",
            LocalDate.of(2026, 6, 26) to "Activos · segunda quincena",
            LocalDate.of(2026, 7, 14) to "Activos · primera quincena",
            LocalDate.of(2026, 7, 28) to "Activos · segunda quincena",
            LocalDate.of(2026, 8, 14) to "Activos · primera quincena",
            LocalDate.of(2026, 8, 26) to "Activos · segunda quincena",
            LocalDate.of(2026, 9, 14) to "Activos · primera quincena",
            LocalDate.of(2026, 9, 28) to "Activos · segunda quincena",
            LocalDate.of(2026, 10, 14) to "Activos · primera quincena",
            LocalDate.of(2026, 10, 28) to "Activos · segunda quincena",
            LocalDate.of(2026, 11, 13) to "Activos · primera quincena",
            LocalDate.of(2026, 11, 26) to "Activos · segunda quincena",
            LocalDate.of(2026, 12, 14) to "Activos · primera quincena",
            LocalDate.of(2026, 12, 24) to "Activos · segunda quincena"
        )
        expected.forEach { (date, label) -> assertEquals(label, PayDayConfig.getPayInfo(date)) }
    }
    @Test fun `dias normales y otros años devuelven null`() {
        assertNull(PayDayConfig.getPayInfo(LocalDate.of(2026, 1, 15)))
        assertNull(PayDayConfig.getPayInfo(LocalDate.of(2026, 9, 7)))
        assertNull(PayDayConfig.getPayInfo(LocalDate.of(2025, 1, 13)))
        assertNull(PayDayConfig.getPayInfo(LocalDate.of(2027, 12, 24)))
    }
}
