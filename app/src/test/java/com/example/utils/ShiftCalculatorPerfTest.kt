package com.example.utils

import com.example.data.entity.ReferenceType
import com.example.data.entity.ShiftConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ShiftCalculatorPerfTest {
    private fun config() = ShiftConfig(
        workDays = 8,
        freeDays = 8,
        referenceDate = "2026-05-19",
        referenceType = ReferenceType.WORK
    )

    @Test fun `isWorkDay matches calculateStatus for full grid`() {
        val cfg = config()
        val start = LocalDate.of(2026, 9, 1)
        for (i in 0 until 42) {
            val date = start.plusDays(i.toLong())
            assertEquals(
                "mismatch on $date",
                ShiftCalculator.calculateStatus(date, cfg).isWorkDay,
                ShiftCalculator.isWorkDay(date, cfg)
            )
        }
    }

    @Test fun `bulk grid status is consistent and fast`() {
        val cfg = config()
        val start = LocalDate.of(2026, 9, 1)
        val dates = List(42) { start.plusDays(it.toLong()) }
        val t0 = System.nanoTime()
        repeat(20) {
            val result = ShiftCalculator.calculateGridIsWork(dates, cfg)
            assertEquals(42, result.size)
        }
        val elapsedMs = (System.nanoTime() - t0) / 1_000_000
        // 20 grids = 840 lookups, should be well under 1s even on CI
        assertTrue("bulk grid too slow: ${elapsedMs}ms", elapsedMs < 1000)
    }
}
