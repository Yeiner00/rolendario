package com.example.utils

import com.example.data.entity.ReferenceType
import com.example.data.entity.ShiftChange
import com.example.data.entity.ShiftConfig
import com.example.data.entity.ShiftPattern
import com.example.data.entity.withSavedPattern
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class ShiftCalculatorTimelineTest {
    private fun date(value: String) = LocalDate.parse(value)
    private val original = ShiftConfig.DEFAULT.copy(referenceDate = "2026-06-04")

    @Test fun `moving an eight by eight role four days preserves all prior dates`() {
        val config = original.withSavedPattern(ShiftPattern(8, 8, "2026-06-08", ReferenceType.WORK), "2026-06-08")
        val priorDates = List(400) { date("2026-06-07").minusDays(it.toLong()) }
        assertEquals(ShiftCalculator.calculateGridIsWork(priorDates, original), ShiftCalculator.calculateGridIsWork(priorDates, config))
        val transition = List(20) { date("2026-06-04").plusDays(it.toLong()) }
        assertEquals(List(12) { true } + List(8) { false }, ShiftCalculator.calculateGridIsWork(transition, config))
        assertFalse(ShiftCalculator.isWorkDay(date("2026-06-12"), original))
        assertTrue(ShiftCalculator.isWorkDay(date("2026-06-12"), config))
    }

    @Test fun `a change is inclusive even when its anchor lies in the future`() {
        val config = original.withSavedPattern(ShiftPattern(3, 2, "2026-06-10", ReferenceType.WORK), "2026-06-08")
        val dates = List(7) { date("2026-06-07").plusDays(it.toLong()) }
        assertEquals(listOf(true, false, false, true, true, true, false), ShiftCalculator.calculateGridIsWork(dates, config))
    }

    @Test fun `adjacent changes each apply only to their own dates`() {
        val config = original.copy(changes = listOf(
            ShiftChange("2026-06-05", ShiftPattern(8, 8, "2026-06-05", ReferenceType.FREE)),
            ShiftChange("2026-06-06", ShiftPattern(8, 8, "2026-06-06", ReferenceType.WORK)),
            ShiftChange("2026-06-07", ShiftPattern(8, 8, "2026-06-07", ReferenceType.FREE))
        ))
        assertEquals(listOf(true, false, true, false), ShiftCalculator.calculateGridIsWork(
            List(4) { date("2026-06-04").plusDays(it.toLong()) }, config))
        assertEquals(date("2026-06-05")..date("2026-06-05"), ShiftCalculator.blockContaining(date("2026-06-05"), config))
        assertEquals(date("2026-06-06")..date("2026-06-06"), ShiftCalculator.blockContaining(date("2026-06-06"), config))
    }

    @Test fun `changes across leap day and year boundaries keep independent expectations`() {
        val leap = original.copy(workDays = 1, freeDays = 1, referenceDate = "2028-02-27", changes = listOf(
            ShiftChange("2028-03-02", ShiftPattern(2, 1, "2028-03-02", ReferenceType.WORK)),
            ShiftChange("2028-02-29", ShiftPattern(2, 1, "2028-02-29", ReferenceType.FREE))
        ))
        assertEquals(listOf(true, false, false, true, true, true, false, true), ShiftCalculator.calculateGridIsWork(
            List(8) { date("2028-02-27").plusDays(it.toLong()) }, leap))
        val year = original.copy(workDays = 1, freeDays = 1, referenceDate = "2026-12-29", changes = listOf(
            ShiftChange("2026-12-31", ShiftPattern(1, 2, "2026-12-31", ReferenceType.FREE)),
            ShiftChange("2027-01-03", ShiftPattern(2, 1, "2027-01-03", ReferenceType.WORK))
        ))
        assertEquals(listOf(true, false, false, false, true, true, true, false), ShiftCalculator.calculateGridIsWork(
            List(8) { date("2026-12-29").plusDays(it.toLong()) }, year))
    }

    @Test fun `selection is clipped at changes even when both sides are work days`() {
        val config = original.withSavedPattern(ShiftPattern(8, 8, "2026-06-08", ReferenceType.WORK), "2026-06-08")
        assertEquals(date("2026-06-04")..date("2026-06-07"), ShiftCalculator.blockContaining(date("2026-06-07"), config))
        assertEquals(date("2026-06-08")..date("2026-06-15"), ShiftCalculator.blockContaining(date("2026-06-08"), config))
        assertEquals(date("2026-06-08")..date("2026-06-15"), ShiftCalculator.blockContaining(date("2026-06-15"), config))
        assertEquals(date("2026-06-16")..date("2026-06-23"), ShiftCalculator.blockContaining(date("2026-06-16"), config))
    }

    @Test fun `middle free block clips to both timeline boundaries`() {
        val config = original.copy(changes = listOf(
            ShiftChange("2026-06-08", ShiftPattern(8, 8, "2026-06-06", ReferenceType.FREE)),
            ShiftChange("2026-06-11", ShiftPattern(8, 8, "2026-06-11", ReferenceType.FREE))
        ))
        assertEquals(date("2026-06-08")..date("2026-06-10"), ShiftCalculator.blockContaining(date("2026-06-09"), config))
        assertEquals(date("2026-06-11")..date("2026-06-18"), ShiftCalculator.blockContaining(date("2026-06-11"), config))
    }

    @Test fun `grid and individual calculation agree across many changes for any input order`() {
        val config = original.copy(changes = listOf(
            ShiftChange("2026-06-06", ShiftPattern(3, 2, "2026-06-04", ReferenceType.FREE)),
            ShiftChange("2026-06-13", ShiftPattern(1, 3, "2026-06-14", ReferenceType.WORK)),
            ShiftChange("2026-06-28", ShiftPattern(8, 8, "2026-06-28", ReferenceType.WORK))
        ))
        val dates = List(42) { date("2026-06-01").plusDays(it.toLong()) }
        for (ordered in listOf(dates, dates.reversed(), dates.sortedBy { it.dayOfWeek.value })) {
            val expected = ordered.map { day ->
                val segment = when {
                    day < date("2026-06-06") -> original
                    day < date("2026-06-13") -> original.copy(workDays = 3, freeDays = 2, referenceType = ReferenceType.FREE)
                    day < date("2026-06-28") -> original.copy(workDays = 1, freeDays = 3, referenceDate = "2026-06-14")
                    else -> original.copy(referenceDate = "2026-06-28")
                }
                ShiftCalculator.isWorkDay(day, segment)
            }
            assertEquals(expected, ShiftCalculator.calculateGridIsWork(ordered, config))
            assertEquals(expected, ordered.map { ShiftCalculator.isWorkDay(it, config) })
        }
    }

    @Test fun `changing only the history invalidates cached patterns and selection bounds`() {
        val work = original.withSavedPattern(ShiftPattern(8, 8, "2026-06-08", ReferenceType.WORK), "2026-06-08")
        val free = original.withSavedPattern(ShiftPattern(8, 8, "2026-06-08", ReferenceType.FREE), "2026-06-08")
        repeat(3) {
            assertTrue(ShiftCalculator.isWorkDay(date("2026-06-08"), work))
            assertFalse(ShiftCalculator.isWorkDay(date("2026-06-08"), free))
            assertEquals(date("2026-06-04")..date("2026-06-11"), ShiftCalculator.blockContaining(date("2026-06-07"), original))
            assertEquals(date("2026-06-04")..date("2026-06-07"), ShiftCalculator.blockContaining(date("2026-06-07"), work))
        }
    }
}
