package io.github.yeiner00.rolendario.utils

import io.github.yeiner00.rolendario.data.ShiftConfigRules
import io.github.yeiner00.rolendario.data.entity.ReferenceType
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** El rol anterior a los tramos: N días de trabajo y M libres. */
data class LegacyPattern(val workDays: Int, val freeDays: Int, val referenceDate: String, val referenceType: ReferenceType)
data class LegacyChange(val effectiveFrom: String, val pattern: LegacyPattern)
data class LegacyConfig(val base: LegacyPattern, val changes: List<LegacyChange> = emptyList())

/**
 * Copia literal del calculador anterior a los tramos (commit 58358ce), sobre sus propios tipos.
 * Sirve de oráculo: con roles de dos tramos el calculador nuevo debe dar exactamente lo mismo.
 */
object LegacyShiftCalculator {
    private data class ResolvedPattern(
        val anchor: LocalDate,
        val work: Int,
        val free: Int,
        val cycle: Int,
        val referenceType: ReferenceType
    )

    private data class ResolvedChange(
        val start: LocalDate,
        val pattern: ResolvedPattern,
        val precedingRestStart: LocalDate? = null
    )

    private data class ResolvedConfig(
        val source: LegacyConfig,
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

    private fun resolve(config: LegacyConfig): ResolvedConfig {
        val hit = cachedResolved
        if (hit != null && config == hit.source) return hit
        synchronized(this) {
            val hit2 = cachedResolved
            if (hit2 != null && config == hit2.source) return hit2
            val base = resolvePattern(config.base)
            val changes = config.changes.mapNotNull { change ->
                ShiftConfigRules.parseReferenceDate(change.effectiveFrom)?.let { start ->
                    ResolvedChange(start, resolvePattern(change.pattern))
                }
            }.associateBy { it.start }.values.sortedBy { it.start }
            val resolved = ResolvedConfig(
                source = config,
                base = base,
                changes = changes.mapIndexed { index, change ->
                    val previous = changes.getOrNull(index - 1)
                    val oldPattern = previous?.pattern ?: base
                    // Un nuevo primer día dentro del bloque anterior convierte su prefijo en libres.
                    // Se incluye el descanso contiguo para que selección y colores usen el mismo bloque.
                    val restStart = if (change.pattern.referenceType == ReferenceType.WORK &&
                        change.pattern.anchor == change.start && isWorkDay(change.start, oldPattern)) {
                        val workStart = naturalBlockContaining(change.start, oldPattern).start
                        if (workStart < change.start) {
                            val freeStart = workStart.minusDays(oldPattern.free.toLong())
                            previous?.start?.let { maxOf(freeStart, it) } ?: freeStart
                        } else null
                    } else null
                    change.copy(precedingRestStart = restStart)
                }
            )
            cachedResolved = resolved
            return resolved
        }
    }

    private fun resolvePattern(pattern: LegacyPattern): ResolvedPattern {
        val anchor = ShiftConfigRules.parseReferenceDate(pattern.referenceDate) ?: ShiftConfigRules.defaultAnchor
        val work = pattern.workDays.coerceIn(ShiftConfigRules.dayRange)
        val free = pattern.freeDays.coerceIn(ShiftConfigRules.dayRange)
        return ResolvedPattern(anchor, work, free, work + free, pattern.referenceType)
    }

    /** Fast path para el grid: solo booleano, sin alocar strings de summary. */
    fun isWorkDay(date: LocalDate, config: LegacyConfig): Boolean {
        val r = resolve(config)
        return isWorkDay(date, r, r.changeIndexAt(date))
    }

    private fun isWorkDay(date: LocalDate, config: ResolvedConfig, index: Int): Boolean {
        val restStart = config.changes.getOrNull(index + 1)?.precedingRestStart
        return (restStart == null || date < restStart) && isWorkDay(date, config.patternAt(index))
    }

    private fun isWorkDay(date: LocalDate, pattern: ResolvedPattern): Boolean {
        val daysBetween = ChronoUnit.DAYS.between(pattern.anchor, date)
        val rem = Math.floorMod(daysBetween, pattern.cycle.toLong()).toInt()
        return if (pattern.referenceType == ReferenceType.WORK) rem < pattern.work else rem >= pattern.free
    }

    /** Calcula 42 días con un solo resolve (evita 42 parses). */
    fun calculateGridIsWork(dates: List<LocalDate>, config: LegacyConfig): List<Boolean> {
        val r = resolve(config)
        return List(dates.size) { i ->
            val date = dates[i]
            isWorkDay(date, r, r.changeIndexAt(date))
        }
    }

    /**
     * Primer día, desde [from] incluido, que el calendario muestra como inicio de un bloque de
     * trabajo: usa los mismos cambios y descansos de transición que la cuadrícula.
     */
    fun nextWorkStart(config: LegacyConfig, from: LocalDate): LocalDate {
        val r = resolve(config)
        // Tras el último cambio el patrón es periódico; dos ciclos máximos bastan para hallar un inicio.
        val limit = maxOf(from, r.changes.lastOrNull()?.start ?: from)
            .plusDays(4L * 31)
        val dayBefore = from.minusDays(1)
        var previousIsWork = isWorkDay(dayBefore, r, r.changeIndexAt(dayBefore))
        var date = from
        while (date <= limit) {
            val work = isWorkDay(date, r, r.changeIndexAt(date))
            if (work && !previousIsWork) return date
            previousIsWork = work
            date = date.plusDays(1)
        }
        return from
    }

    /** Solo el bloque continuo de trabajo o libres; no los demás del mismo tipo. */
    fun blockContaining(date: LocalDate, config: LegacyConfig): ClosedRange<LocalDate> {
        val r = resolve(config)
        val index = r.changeIndexAt(date)
        val natural = naturalBlockContaining(date, r.patternAt(index))
        val validFrom = r.changes.getOrNull(index)?.start
        val next = r.changes.getOrNull(index + 1)
        val validUntil = next?.start?.minusDays(1)
        val restStart = next?.precedingRestStart
        if (restStart != null && date >= restStart) {
            return restStart..checkNotNull(validUntil)
        }
        val start = if (validFrom != null) maxOf(natural.start, validFrom) else natural.start
        val end = if (validUntil != null) minOf(natural.endInclusive, validUntil) else natural.endInclusive
        return start..(if (restStart != null) minOf(end, restStart.minusDays(1)) else end)
    }

    private fun naturalBlockContaining(date: LocalDate, pattern: ResolvedPattern): ClosedRange<LocalDate> {
        val position = Math.floorMod(ChronoUnit.DAYS.between(pattern.anchor, date), pattern.cycle.toLong()).toInt()
        val firstLength = if (pattern.referenceType == ReferenceType.WORK) pattern.work else pattern.free
        val inFirstBlock = position < firstLength
        val offset = if (inFirstBlock) position else position - firstLength
        val length = if (inFirstBlock) firstLength else pattern.cycle - firstLength
        val naturalStart = date.minusDays(offset.toLong())
        val naturalEnd = date.plusDays((length - offset - 1).toLong())
        return naturalStart..naturalEnd
    }
}
