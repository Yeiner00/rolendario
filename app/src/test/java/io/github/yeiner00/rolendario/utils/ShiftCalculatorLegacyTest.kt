package io.github.yeiner00.rolendario.utils

import io.github.yeiner00.rolendario.data.entity.copyRole
import io.github.yeiner00.rolendario.data.entity.ShiftConfig
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class ShiftCalculatorLegacyTest {
    @Test fun `legacy excessive counts cannot overflow the cycle and use supported bounds`() {
        val invalid = ShiftConfig.DEFAULT.copyRole(workDays = Int.MAX_VALUE, freeDays = Int.MAX_VALUE)
        val bounded = invalid.copyRole(workDays = 31, freeDays = 31)
        val start = LocalDate.parse(invalid.referenceDate).minusDays(64)
        val dates = List(128) { start.plusDays(it.toLong()) }
        assertEquals(ShiftCalculator.calculateGridIsWork(dates, bounded), ShiftCalculator.calculateGridIsWork(dates, invalid))
        dates.forEach { assertEquals(ShiftCalculator.isWorkDay(it, bounded), ShiftCalculator.isWorkDay(it, invalid)) }
    }

    @Test fun `malformed legacy anchor follows the single default configuration`() {
        val invalid = ShiftConfig.DEFAULT.copyRole(referenceDate = "not-a-date")
        val dates = List(42) { LocalDate.parse(ShiftConfig.DEFAULT.referenceDate).minusDays(21).plusDays(it.toLong()) }
        assertEquals(ShiftCalculator.calculateGridIsWork(dates, ShiftConfig.DEFAULT), ShiftCalculator.calculateGridIsWork(dates, invalid))
    }
}
