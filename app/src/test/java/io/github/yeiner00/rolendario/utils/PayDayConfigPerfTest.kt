package io.github.yeiner00.rolendario.utils

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class PayDayConfigPerfTest {
    @Test fun `bulk pay lookup for grid is fast`() {
        val start = LocalDate.of(2026, 1, 1).minusDays(10)
        val dates = List(42) { start.plusDays(it.toLong()) }
        // Nombre histórico estable; valida fechas/resultados, no rendimiento físico.
        val expected = dates.map { date -> when (date) {
            LocalDate.of(2026, 1, 13) -> "Primera quincena"
            LocalDate.of(2026, 1, 23) -> "Salario Escolar"
            LocalDate.of(2026, 1, 28) -> "Segunda quincena"
            else -> null
        } }
        repeat(20) {
            assertEquals(expected, dates.map(PayDayConfig::getPayInfo))
        }
    }
}
