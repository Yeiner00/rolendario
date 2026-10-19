package com.example.utils

import com.example.data.entity.ReferenceType
import com.example.data.entity.ShiftConfig
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class ShiftCalculatorBoundaryTest {
    private val anchor = LocalDate.of(2026, 1, 1)

    @Test fun `WORK anchor has independent expectations on both sides of every boundary`() {
        val config = ShiftConfig.DEFAULT.copy(workDays = 3, freeDays = 2, referenceDate = anchor.toString())
        val expected = listOf(true, true, true, false, false, true, true, true, false, false, true)
        assertEquals(expected, (-5L..5L).map { ShiftCalculator.isWorkDay(anchor.plusDays(it), config) })
    }

    @Test fun `FREE anchor begins with rest and handles negative offsets`() {
        val config = ShiftConfig.DEFAULT.copy(workDays = 3, freeDays = 2,
            referenceDate = anchor.toString(), referenceType = ReferenceType.FREE)
        val expected = listOf(false, false, true, true, true, false, false, true, true, true, false)
        assertEquals(expected, (-5L..5L).map { ShiftCalculator.isWorkDay(anchor.plusDays(it), config) })
    }

    @Test fun `grid matches an independent repeated pattern across a leap day and year boundary`() {
        val dates = List(42) { LocalDate.of(2028, 2, 10).plusDays(it.toLong()) }
        for (type in ReferenceType.entries) {
            val config = ShiftConfig.DEFAULT.copy(workDays = 1, freeDays = 1,
                referenceDate = "2028-02-29", referenceType = type)
            val expected = List(42) { index -> if (type == ReferenceType.WORK) index % 2 == 1 else index % 2 == 0 }
            assertEquals(expected, ShiftCalculator.calculateGridIsWork(dates, config))
            assertEquals(emptyList<Boolean>(), ShiftCalculator.calculateGridIsWork(emptyList(), config))
        }
        val config = ShiftConfig.DEFAULT.copy(workDays = 31, freeDays = 31, referenceDate = anchor.toString())
        assertFalse(ShiftCalculator.isWorkDay(anchor.minusDays(1), config))
        assertTrue(ShiftCalculator.isWorkDay(anchor.plusDays(30), config))
        assertFalse(ShiftCalculator.isWorkDay(anchor.plusDays(31), config))
        assertTrue(ShiftCalculator.isWorkDay(anchor.plusDays(62), config))
    }

    @Test fun `switching cached configurations keeps each anchor and reference type`() {
        val work = ShiftConfig.DEFAULT.copy(workDays = 2, freeDays = 1, referenceDate = anchor.toString())
        val free = work.copy(referenceType = ReferenceType.FREE, referenceDate = anchor.plusDays(1).toString())
        repeat(3) {
            assertTrue(ShiftCalculator.isWorkDay(anchor, work))
            assertFalse(ShiftCalculator.isWorkDay(anchor.plusDays(1), free))
            assertFalse(ShiftCalculator.isWorkDay(anchor.plusDays(2), work))
        }
    }
}
