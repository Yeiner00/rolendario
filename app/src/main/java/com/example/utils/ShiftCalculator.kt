package com.example.utils

import com.example.data.ShiftConfigRules
import com.example.data.entity.ReferenceType
import com.example.data.entity.ShiftConfig
import com.example.data.entity.ShiftPattern
import java.time.LocalDate
import java.time.temporal.ChronoUnit

object ShiftCalculator {
    private data class ResolvedPattern(
        val anchor: LocalDate,
        val work: Int,
        val free: Int,
        val cycle: Int,
        val referenceType: ReferenceType
    )

    private data class ResolvedChange(val start: LocalDate, val pattern: ResolvedPattern)

    private data class ResolvedConfig(
        val source: ShiftConfig,
        val base: ResolvedPattern,
        val changes: List<ResolvedChange>
    ) {
        /** Último cambio vigente, o -1 para el rol original. No parsea por celda. */
        fun changeIndexAt(date: LocalDate): Int {
            var low = 0
            var high = changes.lastIndex
            while (low <= high) {
                val middle = (low + high).ushr(1)
                if (changes[middle].start <= date) low = middle + 1 else high = middle - 1
            }
            return high
        }

        fun patternAt(index: Int): ResolvedPattern = if (index < 0) base else changes[index].pattern
    }

    @Volatile
    private var cachedResolved: ResolvedConfig? = null

    private fun resolve(config: ShiftConfig): ResolvedConfig {
        val hit = cachedResolved
        if (hit != null && config == hit.source) return hit
        synchronized(this) {
            val hit2 = cachedResolved
            if (hit2 != null && config == hit2.source) return hit2
            val resolved = ResolvedConfig(
                source = config,
                base = resolvePattern(ShiftPattern(config.workDays, config.freeDays,
                    config.referenceDate, config.referenceType)),
                changes = config.changes.mapNotNull { change ->
                    ShiftConfigRules.parseReferenceDate(change.effectiveFrom)?.let { start ->
                        ResolvedChange(start, resolvePattern(change.pattern))
                    }
                }.associateBy { it.start }.values.sortedBy { it.start }
            )
            cachedResolved = resolved
            return resolved
        }
    }

    private fun resolvePattern(pattern: ShiftPattern): ResolvedPattern {
        val anchor = ShiftConfigRules.parseReferenceDate(pattern.referenceDate) ?: ShiftConfigRules.defaultAnchor
        val work = pattern.workDays.coerceIn(ShiftConfigRules.dayRange)
        val free = pattern.freeDays.coerceIn(ShiftConfigRules.dayRange)
        return ResolvedPattern(anchor, work, free, work + free, pattern.referenceType)
    }

    /** Fast path para el grid: solo booleano, sin alocar strings de summary. */
    fun isWorkDay(date: LocalDate, config: ShiftConfig): Boolean {
        val r = resolve(config)
        return isWorkDay(date, r.patternAt(r.changeIndexAt(date)))
    }

    private fun isWorkDay(date: LocalDate, pattern: ResolvedPattern): Boolean {
        val daysBetween = ChronoUnit.DAYS.between(pattern.anchor, date)
        val rem = Math.floorMod(daysBetween, pattern.cycle.toLong()).toInt()
        return if (pattern.referenceType == ReferenceType.WORK) rem < pattern.work else rem >= pattern.free
    }

    /** Calcula 42 días con un solo resolve (evita 42 parses). */
    fun calculateGridIsWork(dates: List<LocalDate>, config: ShiftConfig): List<Boolean> {
        val r = resolve(config)
        return List(dates.size) { i ->
            val date = dates[i]
            isWorkDay(date, r.patternAt(r.changeIndexAt(date)))
        }
    }

    /** Solo el bloque continuo de trabajo o libres; no los demás del mismo tipo. */
    fun blockContaining(date: LocalDate, config: ShiftConfig): ClosedRange<LocalDate> {
        val r = resolve(config)
        val index = r.changeIndexAt(date)
        val pattern = r.patternAt(index)
        val position = Math.floorMod(ChronoUnit.DAYS.between(pattern.anchor, date), pattern.cycle.toLong()).toInt()
        val firstLength = if (pattern.referenceType == ReferenceType.WORK) pattern.work else pattern.free
        val inFirstBlock = position < firstLength
        val offset = if (inFirstBlock) position else position - firstLength
        val length = if (inFirstBlock) firstLength else pattern.cycle - firstLength
        val naturalStart = date.minusDays(offset.toLong())
        val naturalEnd = date.plusDays((length - offset - 1).toLong())
        val validFrom = r.changes.getOrNull(index)?.start
        val validUntil = r.changes.getOrNull(index + 1)?.start?.minusDays(1)
        val start = if (validFrom != null) maxOf(naturalStart, validFrom) else naturalStart
        val end = if (validUntil != null) minOf(naturalEnd, validUntil) else naturalEnd
        return start..end
    }
}
