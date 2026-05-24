package com.example.utils

import com.example.data.entity.ShiftConfig
import java.time.LocalDate
import java.time.temporal.ChronoUnit

data class ShiftDayStatus(
    val isWorkDay: Boolean,
    val indexInBlock: Int,
    val blockTotal: Int,
    val summary: String
)

object ShiftCalculator {
    fun calculateStatus(date: LocalDate, config: ShiftConfig): ShiftDayStatus {
        val anchor = try {
            LocalDate.parse(config.referenceDate)
        } catch (e: Exception) {
            LocalDate.of(2026, 5, 19)
        }
        val work = config.workDays.coerceAtLeast(1)
        val free = config.freeDays.coerceAtLeast(1)
        val cycle = work + free
        val workLabel = config.workLabel.ifBlank { "Trabajo" }
        val freeLabel = config.freeLabel.ifBlank { "Libre" }

        val daysBetween = ChronoUnit.DAYS.between(anchor, date)
        var rem = (daysBetween % cycle).toInt()
        if (rem < 0) {
            rem += cycle
        }

        return if (config.referenceType == "WORK") {
            if (rem < work) {
                val index = rem + 1
                ShiftDayStatus(
                    isWorkDay = true,
                    indexInBlock = index,
                    blockTotal = work,
                    summary = "Hoy es el día $index de $work en $workLabel"
                )
            } else {
                val index = rem - work + 1
                val remaining = free - index
                ShiftDayStatus(
                    isWorkDay = false,
                    indexInBlock = index,
                    blockTotal = free,
                    summary = "Hoy es el día $index de $free en $freeLabel, faltan $remaining días para tu próximo turno"
                )
            }
        } else {
            // Reference starts with FREE
            if (rem < free) {
                val index = rem + 1
                val remaining = free - index
                ShiftDayStatus(
                    isWorkDay = false,
                    indexInBlock = index,
                    blockTotal = free,
                    summary = "Hoy es el día $index de $free en $freeLabel, faltan $remaining días para tu próximo turno"
                )
            } else {
                val index = rem - free + 1
                ShiftDayStatus(
                    isWorkDay = true,
                    indexInBlock = index,
                    blockTotal = work,
                    summary = "Hoy es el día $index de $work en $workLabel"
                )
            }
        }
    }
}
