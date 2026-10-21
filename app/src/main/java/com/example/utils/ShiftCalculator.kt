package com.example.utils

import com.example.data.ShiftConfigRules
import com.example.data.entity.ReferenceType
import com.example.data.entity.ShiftConfig
import java.time.LocalDate
import java.time.temporal.ChronoUnit

object ShiftCalculator {
    private data class ResolvedConfig(
        val source: ShiftConfig,
        val anchor: LocalDate,
        val work: Int,
        val free: Int,
        val cycle: Int,
        val referenceType: ReferenceType
    )

    @Volatile
    private var cachedResolved: ResolvedConfig? = null

    private fun resolve(config: ShiftConfig): ResolvedConfig {
        val hit = cachedResolved
        if (hit != null && config == hit.source) return hit
        synchronized(this) {
            val hit2 = cachedResolved
            if (hit2 != null && config == hit2.source) return hit2
            val anchor = ShiftConfigRules.parseReferenceDate(config.referenceDate) ?: ShiftConfigRules.defaultAnchor
            val work = config.workDays.coerceIn(ShiftConfigRules.dayRange)
            val free = config.freeDays.coerceIn(ShiftConfigRules.dayRange)
            val resolved = ResolvedConfig(
                source = config,
                anchor = anchor,
                work = work,
                free = free,
                cycle = work + free,
                referenceType = config.referenceType
            )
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

    /** Solo el bloque continuo de trabajo o libres; no los demás del mismo tipo. */
    fun blockContaining(date: LocalDate, config: ShiftConfig): ClosedRange<LocalDate> {
        val r = resolve(config)
        val position = Math.floorMod(ChronoUnit.DAYS.between(r.anchor, date), r.cycle.toLong()).toInt()
        val firstLength = if (r.referenceType == ReferenceType.WORK) r.work else r.free
        val inFirstBlock = position < firstLength
        val offset = if (inFirstBlock) position else position - firstLength
        val length = if (inFirstBlock) firstLength else r.cycle - firstLength
        return date.minusDays(offset.toLong())..date.plusDays((length - offset - 1).toLong())
    }
}
