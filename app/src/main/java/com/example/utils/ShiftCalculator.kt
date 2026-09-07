package com.example.utils

import com.example.data.entity.ReferenceType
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
    private data class ResolvedConfig(
        val anchor: LocalDate,
        val work: Int,
        val free: Int,
        val cycle: Int,
        val referenceType: ReferenceType
    )

    @Volatile
    private var cachedSource: ShiftConfig? = null

    @Volatile
    private var cachedResolved: ResolvedConfig? = null

    private fun resolve(config: ShiftConfig): ResolvedConfig {
        val hit = cachedResolved
        if (hit != null && config == cachedSource) return hit
        synchronized(this) {
            val hit2 = cachedResolved
            if (hit2 != null && config == cachedSource) return hit2
            val anchor = try {
                LocalDate.parse(config.referenceDate)
            } catch (e: Exception) {
                LocalDate.of(2026, 5, 19)
            }
            val work = config.workDays.coerceAtLeast(1)
            val free = config.freeDays.coerceAtLeast(1)
            val resolved = ResolvedConfig(
                anchor = anchor,
                work = work,
                free = free,
                cycle = work + free,
                referenceType = config.referenceType
            )
            cachedSource = config
            cachedResolved = resolved
            return resolved
        }
    }

    /** Fast path para el grid: solo booleano, sin alocar strings de summary. */
    fun isWorkDay(date: LocalDate, config: ShiftConfig): Boolean {
        val r = resolve(config)
        val daysBetween = ChronoUnit.DAYS.between(r.anchor, date)
        var rem = (daysBetween % r.cycle).toInt()
        if (rem < 0) rem += r.cycle
        return if (r.referenceType == ReferenceType.WORK) rem < r.work else rem >= r.free
    }

    /** Calcula 42 días con un solo resolve (evita 42 parses). */
    fun calculateGridIsWork(dates: List<LocalDate>, config: ShiftConfig): List<Boolean> {
        val r = resolve(config)
        val isWorkRef = r.referenceType == ReferenceType.WORK
        return List(dates.size) { i ->
            val daysBetween = ChronoUnit.DAYS.between(r.anchor, dates[i])
            var rem = (daysBetween % r.cycle).toInt()
            if (rem < 0) rem += r.cycle
            if (isWorkRef) rem < r.work else rem >= r.free
        }
    }

    fun calculateStatus(date: LocalDate, config: ShiftConfig): ShiftDayStatus {
        val r = resolve(config)
        val anchor = r.anchor
        val work = r.work
        val free = r.free
        val cycle = r.cycle
        val workLabel = config.workLabel.ifBlank { "Trabajo" }
        val freeLabel = config.freeLabel.ifBlank { "Libre" }

        val daysBetween = ChronoUnit.DAYS.between(anchor, date)
        var rem = (daysBetween % cycle).toInt()
        if (rem < 0) {
            rem += cycle
        }

        return if (config.referenceType == ReferenceType.WORK) {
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
