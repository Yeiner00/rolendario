package io.github.yeiner00.rolendario.utils

import io.github.yeiner00.rolendario.data.entity.copyRole
import io.github.yeiner00.rolendario.data.entity.ReferenceType
import io.github.yeiner00.rolendario.data.entity.ShiftConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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

    @Test fun `isWorkDay follows 8x8 cycle from WORK anchor`() {
        val cfg = config()
        assertTrue(ShiftCalculator.isWorkDay(LocalDate.of(2026, 5, 19), cfg))
        assertTrue(ShiftCalculator.isWorkDay(LocalDate.of(2026, 5, 26), cfg))
        assertFalse(ShiftCalculator.isWorkDay(LocalDate.of(2026, 5, 27), cfg))
        assertFalse(ShiftCalculator.isWorkDay(LocalDate.of(2026, 6, 3), cfg))
        assertTrue(ShiftCalculator.isWorkDay(LocalDate.of(2026, 6, 4), cfg))
    }

    @Test fun `isWorkDay matches calculateGridIsWork for full grid`() {
        val cfg = config()
        val start = LocalDate.of(2026, 9, 1)
        val dates = List(42) { start.plusDays(it.toLong()) }
        val grid = ShiftCalculator.calculateGridIsWork(dates, cfg)
        dates.forEachIndexed { i, date ->
            assertEquals("mismatch on $date", grid[i], ShiftCalculator.isWorkDay(date, cfg))
        }
    }

    @Test fun `bulk grid status is consistent and fast`() {
        val cfg = config()
        val start = LocalDate.of(2026, 9, 1)
        val dates = List(42) { start.plusDays(it.toLong()) }
        // El nombre histórico se conserva; esto comprueba estabilidad, no FPS.
        val expected = List(42) { index -> index % 16 < 8 }
        val anchored = cfg.copyRole(referenceDate = start.toString())
        repeat(20) {
            assertEquals(expected, ShiftCalculator.calculateGridIsWork(dates, anchored))
        }
    }
}
