package com.example.utils

import com.example.data.entity.ShiftConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class VacationCalculatorTest {
    private val today = LocalDate.of(2026, 5, 24)

    @Test
    fun `8x8 option extends vacation with valid sundays and mandatory holiday`() {
        val options = VacationCalculator.calculateOptions(
            config = ShiftConfig(),
            vacationDays = 15,
            today = today
        )

        val option = options.first { it.startDate == LocalDate.of(2026, 8, 7) }

        assertEquals(LocalDate.of(2026, 8, 25), option.endDate)
        assertEquals(8, option.precedingFreeDays)
        assertEquals(15, option.vacationDaysConsumed)
        assertEquals(
            listOf(
                LocalDate.of(2026, 8, 9),
                LocalDate.of(2026, 8, 16),
                LocalDate.of(2026, 8, 23)
            ),
            option.sundaysIncluded
        )
        assertEquals(listOf("Día de la Madre" to LocalDate.of(2026, 8, 15)), option.holidaysIncluded)
        assertEquals(27, option.totalEnjoyedDays)
    }

    @Test
    fun `non mandatory Costa Rica holidays do not extend vacation`() {
        assertNull(CRHolidayConfig.getMandatoryPaidHolidayForDate(LocalDate.of(2026, 8, 2)))
        assertNull(CRHolidayConfig.getMandatoryPaidHolidayForDate(LocalDate.of(2026, 8, 31)))
        assertNull(CRHolidayConfig.getMandatoryPaidHolidayForDate(LocalDate.of(2026, 12, 1)))

        val options = VacationCalculator.calculateOptions(
            config = ShiftConfig(),
            vacationDays = 15,
            today = today
        )

        val option = options.first { it.startDate == LocalDate.of(2026, 8, 23) }
        assertEquals(LocalDate.of(2026, 9, 9), option.endDate)
        assertEquals(emptyList<Pair<String, LocalDate>>(), option.holidaysIncluded)
        assertEquals(26, option.totalEnjoyedDays)
    }

    @Test
    fun `6x6 config uses six preceding roster free days`() {
        val options = VacationCalculator.calculateOptions(
            config = ShiftConfig(workDays = 6, freeDays = 6),
            vacationDays = 15,
            today = today
        )

        val option = options.first { it.startDate == LocalDate.of(2026, 5, 31) }

        assertEquals(6, option.precedingFreeDays)
        assertEquals(LocalDate.of(2026, 6, 17), option.endDate)
        assertEquals(24, option.totalEnjoyedDays)
    }
}
