package com.example.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class PayDayConfigPerfTest {
    @Test fun `bulk pay lookup for grid is fast`() {
        val start = LocalDate.of(2026, 1, 1).minusDays(10)
        val dates = List(42) { start.plusDays(it.toLong()) }
        val t0 = System.nanoTime()
        repeat(20) {
            dates.forEach { PayDayConfig.getPayInfo(it) }
        }
        val elapsedMs = (System.nanoTime() - t0) / 1_000_000
        assertEquals("Activos · primera quincena", PayDayConfig.getPayInfo(LocalDate.of(2026, 1, 13)))
        assertTrue("pay grid too slow: ${elapsedMs}ms", elapsedMs < 2000)
    }
}
