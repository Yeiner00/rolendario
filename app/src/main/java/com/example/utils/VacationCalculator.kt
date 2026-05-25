package com.example.utils

import com.example.data.entity.ShiftConfig
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit

data class VacationOption(
    val startDate: LocalDate,
    val endDate: LocalDate,
    val precedingFreeDays: Int,
    val vacationDaysConsumed: Int,
    val sundaysIncluded: List<LocalDate>,
    val holidaysIncluded: List<Pair<String, LocalDate>>,
    val totalEnjoyedDays: Int
) {
    val sundaysCount: Int
        get() = sundaysIncluded.size
}

object VacationCalculator {
    fun calculateOptions(
        config: ShiftConfig,
        vacationDays: Int,
        today: LocalDate = LocalDate.now(),
        maxOptions: Int = 10
    ): List<VacationOption> {
        val totalVacations = vacationDays.coerceAtLeast(1)
        val firstEligibleStartDate = today.plusDays(1)
        val endOfSearchPeriod = LocalDate.of(today.year, 12, 31).plusDays(1)

        val options = mutableListOf<VacationOption>()
        var dateCursor = firstEligibleStartDate

        while (dateCursor.isBefore(endOfSearchPeriod)) {
            val previousStatus = ShiftCalculator.calculateStatus(dateCursor.minusDays(1), config)
            val currentStatus = ShiftCalculator.calculateStatus(dateCursor, config)

            if (!previousStatus.isWorkDay && currentStatus.isWorkDay) {
                val startDate = dateCursor
                var consumedVacationDays = 0
                val sundaysIncluded = mutableListOf<LocalDate>()
                val holidaysIncluded = mutableListOf<Pair<String, LocalDate>>()

                var evalDate = startDate
                while (consumedVacationDays < totalVacations) {
                    val mandatoryHolidayName = CRHolidayConfig.getMandatoryPaidHolidayForDate(evalDate)
                    val isSunday = evalDate.dayOfWeek == DayOfWeek.SUNDAY

                    when {
                        mandatoryHolidayName != null -> holidaysIncluded.add(mandatoryHolidayName to evalDate)
                        isSunday -> sundaysIncluded.add(evalDate)
                        else -> consumedVacationDays++
                    }
                    evalDate = evalDate.plusDays(1)
                }

                val endDate = evalDate.minusDays(1)
                val precedingFreeDays = countPrecedingFreeDays(startDate, config)
                val vacationDurationDays = ChronoUnit.DAYS.between(startDate, endDate) + 1

                options.add(
                    VacationOption(
                        startDate = startDate,
                        endDate = endDate,
                        precedingFreeDays = precedingFreeDays,
                        vacationDaysConsumed = totalVacations,
                        sundaysIncluded = sundaysIncluded,
                        holidaysIncluded = holidaysIncluded,
                        totalEnjoyedDays = precedingFreeDays + vacationDurationDays.toInt()
                    )
                )

                dateCursor = startDate.plusDays((config.workDays + config.freeDays - 1).toLong())
            }

            dateCursor = dateCursor.plusDays(1)
        }

        return options
            .filter { it.startDate.isAfter(today) && it.startDate.year == today.year }
            .sortedWith(
                compareByDescending<VacationOption> { it.totalEnjoyedDays }
                    .thenBy { it.startDate }
            )
            .take(maxOptions)
    }

    private fun countPrecedingFreeDays(startDate: LocalDate, config: ShiftConfig): Int {
        var precedingFreeDays = 0
        var date = startDate.minusDays(1)

        while (!ShiftCalculator.calculateStatus(date, config).isWorkDay) {
            precedingFreeDays++
            date = date.minusDays(1)
        }

        return precedingFreeDays
    }
}
