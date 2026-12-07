package io.github.yeiner00.rolendario.utils

import io.github.yeiner00.rolendario.data.ShiftConfigRules
import io.github.yeiner00.rolendario.data.entity.ShiftConfig
import io.github.yeiner00.rolendario.data.entity.ShiftPattern
import io.github.yeiner00.rolendario.data.entity.ShiftSegment
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Calcula qué toca cada día a partir del ciclo de tramos de cada rol y de su historial.
 *
 * Un "bloque" es la racha continua de días del mismo tipo (trabajo o libres), aunque abarque
 * varios tramos: con 2D-2N-4L los cuatro días de trabajo forman un bloque. En un rol de dos
 * tramos, bloque y tramo coinciden.
 */
object ShiftCalculator {
    /**
     * Lo que toca un día: el tramo que lo cubre ([segmentIndex] en el ciclo del rol vigente ese día),
     * cuál de sus días es (desde 1) y cuántos tiene. En los libres de transición antes de un cambio
     * ([transitionRest]), la posición se cuenta dentro de ese descanso.
     */
    data class DayState(
        val segment: ShiftSegment,
        val dayOfSegment: Int,
        val segmentDays: Int,
        val segmentIndex: Int = 0,
        val transitionRest: Boolean = false
    ) {
        val isWork: Boolean get() = segment.isWork
    }

    private class ResolvedPattern(pattern: ShiftPattern) {
        val segments: List<ShiftSegment>
        val cycle: Int
        val anchor: LocalDate
        /** El ancla es el primer día de un bloque de trabajo (su tramo sigue a uno libre). */
        val anchorStartsWorkBlock: Boolean
        private val cycleStart: LocalDate
        private val segmentAt: IntArray
        private val dayInSegment: IntArray
        val workAt: BooleanArray
        /** Días transcurridos desde el inicio del bloque (0 = primer día). */
        private val blockBack: IntArray
        /** Días que quedan hasta el final del bloque (0 = último día). */
        private val blockForward: IntArray

        init {
            // Datos dañados no deben romper el calendario: se acotan como antes de los tramos.
            val usable = if (ShiftConfigRules.isUsableCycle(pattern.segments)) pattern.segments
            else ShiftConfig.DEFAULT.base.segments
            segments = usable.map { it.copy(days = it.days.coerceIn(ShiftConfigRules.dayRange)) }
            cycle = segments.sumOf { it.days }
            val anchorIndex = pattern.anchorSegment.coerceIn(segments.indices)
            anchorStartsWorkBlock = segments[anchorIndex].isWork &&
                !segments[Math.floorMod(anchorIndex - 1, segments.size)].isWork
            anchor = ShiftConfigRules.parseReferenceDate(pattern.referenceDate) ?: ShiftConfigRules.defaultAnchor
            cycleStart = anchor.minusDays(segments.take(anchorIndex).sumOf { it.days }.toLong())
            segmentAt = IntArray(cycle)
            dayInSegment = IntArray(cycle)
            workAt = BooleanArray(cycle)
            var position = 0
            segments.forEachIndexed { index, segment ->
                repeat(segment.days) { day ->
                    segmentAt[position] = index
                    dayInSegment[position] = day
                    workAt[position] = segment.isWork
                    position++
                }
            }
            // Hay trabajo y libres, así que existe un día donde empieza un bloque.
            val firstStart = (0 until cycle).first { workAt[it] != workAt[Math.floorMod(it - 1, cycle)] }
            blockBack = IntArray(cycle)
            var back = 0
            for (step in 0 until cycle) {
                val p = (firstStart + step) % cycle
                back = if (step == 0 || workAt[p] != workAt[Math.floorMod(p - 1, cycle)]) 0 else back + 1
                blockBack[p] = back
            }
            blockForward = IntArray(cycle)
            var forward = 0
            for (step in 0 until cycle) {
                val p = Math.floorMod(firstStart - 1 - step, cycle)
                forward = if (step == 0 || workAt[p] != workAt[(p + 1) % cycle]) 0 else forward + 1
                blockForward[p] = forward
            }
        }

        fun position(date: LocalDate): Int =
            Math.floorMod(ChronoUnit.DAYS.between(cycleStart, date), cycle.toLong()).toInt()

        fun isWork(date: LocalDate): Boolean = workAt[position(date)]

        fun segmentOf(position: Int): ShiftSegment = segments[segmentAt[position]]

        fun segmentIndexOf(position: Int): Int = segmentAt[position]

        fun state(date: LocalDate): DayState {
            val p = position(date)
            val segment = segmentOf(p)
            return DayState(segment, dayInSegment[p] + 1, segment.days, segmentAt[p])
        }

        /** El bloque natural del patrón, sin recortar por cambios de rol. */
        fun blockContaining(date: LocalDate): ClosedRange<LocalDate> {
            val p = position(date)
            return date.minusDays(blockBack[p].toLong())..date.plusDays(blockForward[p].toLong())
        }
    }

    private class ResolvedChange(
        val start: LocalDate,
        val pattern: ResolvedPattern,
        /** Desde aquí hasta [start] el rol anterior se pinta libre (salida a mitad de un bloque). */
        val precedingRestStart: LocalDate? = null,
        /** El tramo libre (y su índice) con que se pintan los días de trabajo convertidos en libres. */
        val restSegment: ShiftSegment? = null,
        val restSegmentIndex: Int = 0
    )

    private class ResolvedConfig(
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
            val base = ResolvedPattern(config.base)
            val changes = config.changes.mapNotNull { change ->
                ShiftConfigRules.parseReferenceDate(change.effectiveFrom)?.let { start ->
                    start to ResolvedPattern(change.pattern)
                }
            }.associateBy { it.first }.values.sortedBy { it.first }
            val resolvedChanges = ArrayList<ResolvedChange>(changes.size)
            changes.forEachIndexed { index, (start, pattern) ->
                val previous = resolvedChanges.getOrNull(index - 1)
                val oldPattern = previous?.pattern ?: base
                // Un rol nuevo que empieza un bloque de trabajo justo en su fecha, dentro de un bloque de
                // trabajo del anterior, convierte en libres los días ya trabajados de ese bloque. Se incluye
                // el descanso contiguo para que selección y colores usen el mismo bloque. Si el ancla cae a
                // mitad de un bloque del rol nuevo (p. ej. la noche de 2D-2N), los días previos no cambian.
                var restStart: LocalDate? = null
                var restSegment: ShiftSegment? = null
                var restSegmentIndex = 0
                if (pattern.anchorStartsWorkBlock && pattern.anchor == start && oldPattern.isWork(start)) {
                    val workStart = oldPattern.blockContaining(start).start
                    if (workStart < start) {
                        val lastFree = workStart.minusDays(1)
                        val freeStart = oldPattern.blockContaining(lastFree).start
                        restStart = previous?.start?.let { maxOf(freeStart, it) } ?: freeStart
                        restSegment = oldPattern.segmentOf(oldPattern.position(lastFree))
                        restSegmentIndex = oldPattern.segmentIndexOf(oldPattern.position(lastFree))
                    }
                }
                resolvedChanges += ResolvedChange(start, pattern, restStart, restSegment, restSegmentIndex)
            }
            val resolved = ResolvedConfig(config, base, resolvedChanges)
            cachedResolved = resolved
            return resolved
        }
    }

    /** Fast path para el grid: solo booleano, sin alocar strings de summary. */
    fun isWorkDay(date: LocalDate, config: ShiftConfig): Boolean {
        val r = resolve(config)
        return isWorkDay(date, r, r.changeIndexAt(date))
    }

    private fun isWorkDay(date: LocalDate, config: ResolvedConfig, index: Int): Boolean {
        val restStart = config.changes.getOrNull(index + 1)?.precedingRestStart
        return (restStart == null || date < restStart) && config.patternAt(index).isWork(date)
    }

    /** Qué toca ese día según el rol vigente, con los mismos cambios y descansos que la cuadrícula. */
    fun stateAt(date: LocalDate, config: ShiftConfig): DayState {
        val r = resolve(config)
        return stateAt(date, r, r.changeIndexAt(date))
    }

    private fun stateAt(date: LocalDate, config: ResolvedConfig, index: Int): DayState {
        val pattern = config.patternAt(index)
        val next = config.changes.getOrNull(index + 1)
        val restStart = next?.precedingRestStart
        if (restStart != null && date >= restStart) {
            val p = pattern.position(date)
            val converted = pattern.workAt[p]
            return DayState(
                if (converted) checkNotNull(next.restSegment) else pattern.segmentOf(p),
                ChronoUnit.DAYS.between(restStart, date).toInt() + 1,
                ChronoUnit.DAYS.between(restStart, next.start).toInt(),
                if (converted) next.restSegmentIndex else pattern.segmentIndexOf(p),
                transitionRest = true
            )
        }
        return pattern.state(date)
    }

    /** Calcula 42 días con un solo resolve (evita 42 parses). */
    fun calculateGridIsWork(dates: List<LocalDate>, config: ShiftConfig): List<Boolean> {
        val r = resolve(config)
        return List(dates.size) { i ->
            val date = dates[i]
            isWorkDay(date, r, r.changeIndexAt(date))
        }
    }

    /** Como [calculateGridIsWork], pero con el tramo de cada día. */
    fun calculateGridStates(dates: List<LocalDate>, config: ShiftConfig): List<DayState> {
        val r = resolve(config)
        return List(dates.size) { i ->
            val date = dates[i]
            stateAt(date, r, r.changeIndexAt(date))
        }
    }

    /**
     * Primer día, desde [from] incluido, que el calendario muestra como inicio de un bloque de
     * trabajo: usa los mismos cambios y descansos de transición que la cuadrícula.
     */
    fun nextWorkStart(config: ShiftConfig, from: LocalDate): LocalDate {
        val r = resolve(config)
        // Tras el último cambio el patrón es periódico; dos ciclos máximos bastan para hallar un inicio.
        val limit = maxOf(from, r.changes.lastOrNull()?.start ?: from)
            .plusDays(2L * ShiftConfigRules.MAX_CYCLE_DAYS)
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
    fun blockContaining(date: LocalDate, config: ShiftConfig): ClosedRange<LocalDate> {
        val r = resolve(config)
        val index = r.changeIndexAt(date)
        val natural = r.patternAt(index).blockContaining(date)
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
}
