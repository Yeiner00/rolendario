package io.github.yeiner00.rolendario.utils

import io.github.yeiner00.rolendario.data.entity.copyRole
import io.github.yeiner00.rolendario.data.entity.ReferenceType
import io.github.yeiner00.rolendario.data.entity.ShiftConfig
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class ShiftCalculatorBoundaryTest {
    private val anchor = LocalDate.of(2026, 1, 1)

    @Test fun `WORK anchor has independent expectations on both sides of every boundary`() {
        val config = ShiftConfig.DEFAULT.copyRole(workDays = 3, freeDays = 2, referenceDate = anchor.toString())
        val expected = listOf(true, true, true, false, false, true, true, true, false, false, true)
        assertEquals(expected, (-5L..5L).map { ShiftCalculator.isWorkDay(anchor.plusDays(it), config) })
    }

    @Test fun `FREE anchor begins with rest and handles negative offsets`() {
        val config = ShiftConfig.DEFAULT.copyRole(workDays = 3, freeDays = 2,
            referenceDate = anchor.toString(), referenceType = ReferenceType.FREE)
        val expected = listOf(false, false, true, true, true, false, false, true, true, true, false)
        assertEquals(expected, (-5L..5L).map { ShiftCalculator.isWorkDay(anchor.plusDays(it), config) })
    }

    @Test fun `grid matches an independent repeated pattern across a leap day and year boundary`() {
        val dates = List(42) { LocalDate.of(2028, 2, 10).plusDays(it.toLong()) }
        for (type in ReferenceType.entries) {
            val config = ShiftConfig.DEFAULT.copyRole(workDays = 1, freeDays = 1,
                referenceDate = "2028-02-29", referenceType = type)
            val expected = List(42) { index -> if (type == ReferenceType.WORK) index % 2 == 1 else index % 2 == 0 }
            assertEquals(expected, ShiftCalculator.calculateGridIsWork(dates, config))
            assertEquals(emptyList<Boolean>(), ShiftCalculator.calculateGridIsWork(emptyList(), config))
        }
        val config = ShiftConfig.DEFAULT.copyRole(workDays = 31, freeDays = 31, referenceDate = anchor.toString())
        assertFalse(ShiftCalculator.isWorkDay(anchor.minusDays(1), config))
        assertTrue(ShiftCalculator.isWorkDay(anchor.plusDays(30), config))
        assertFalse(ShiftCalculator.isWorkDay(anchor.plusDays(31), config))
        assertTrue(ShiftCalculator.isWorkDay(anchor.plusDays(62), config))
    }

    @Test fun `switching cached configurations keeps each anchor and reference type`() {
        val work = ShiftConfig.DEFAULT.copyRole(workDays = 2, freeDays = 1, referenceDate = anchor.toString())
        val free = work.copyRole(referenceType = ReferenceType.FREE, referenceDate = anchor.plusDays(1).toString())
        repeat(3) {
            assertTrue(ShiftCalculator.isWorkDay(anchor, work))
            assertFalse(ShiftCalculator.isWorkDay(anchor.plusDays(1), free))
            assertFalse(ShiftCalculator.isWorkDay(anchor.plusDays(2), work))
        }
    }

    @Test fun `block boundaries are exact for asymmetric patterns before and after either anchor type`() {
        for (type in ReferenceType.entries) {
            for ((work, free) in listOf(8 to 8, 3 to 2, 1 to 31, 31 to 1)) {
                val config = ShiftConfig.DEFAULT.copyRole(workDays = work, freeDays = free,
                    referenceDate = anchor.toString(), referenceType = type)
                val firstLength = if (type == ReferenceType.WORK) work else free
                for (cycle in -3L..3L) {
                    val start = anchor.plusDays(cycle * (work + free))
                    val second = start.plusDays(firstLength.toLong())
                    val end = start.plusDays((work + free - 1).toLong())
                    for (date in listOf(start, second.minusDays(1))) {
                        assertEquals(start..second.minusDays(1), ShiftCalculator.blockContaining(date, config))
                    }
                    for (date in listOf(second, end)) {
                        assertEquals(second..end, ShiftCalculator.blockContaining(date, config))
                    }
                }
            }
        }
    }

    @Test fun `blocks cross leap month and year boundaries without including the next block`() {
        val leap = ShiftConfig.DEFAULT.copyRole(workDays = 3, freeDays = 2, referenceDate = "2028-02-28")
        val expectedLeap = LocalDate.of(2028, 2, 28)..LocalDate.of(2028, 3, 1)
        assertEquals(expectedLeap, ShiftCalculator.blockContaining(LocalDate.of(2028, 2, 29), leap))
        val year = leap.copyRole(referenceDate = "2026-12-31", referenceType = ReferenceType.FREE)
        assertEquals(LocalDate.of(2026, 12, 31)..LocalDate.of(2027, 1, 1),
            ShiftCalculator.blockContaining(LocalDate.of(2027, 1, 1), year))
        assertEquals(LocalDate.of(2027, 1, 2)..LocalDate.of(2027, 1, 4),
            ShiftCalculator.blockContaining(LocalDate.of(2027, 1, 2), year))
    }
}
