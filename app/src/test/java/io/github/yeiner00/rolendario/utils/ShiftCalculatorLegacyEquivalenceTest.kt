package io.github.yeiner00.rolendario.utils

import io.github.yeiner00.rolendario.data.entity.ReferenceType
import io.github.yeiner00.rolendario.data.entity.ShiftChange
import io.github.yeiner00.rolendario.data.entity.ShiftConfig
import io.github.yeiner00.rolendario.data.entity.ShiftPattern
import java.time.LocalDate
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Test

/** Con roles de dos tramos, el calculador por tramos repite exactamente al anterior. */
class ShiftCalculatorLegacyEquivalenceTest {
    private val origin = LocalDate.of(2026, 1, 1)

    private fun Random.pattern(date: LocalDate) = LegacyPattern(
        nextInt(1, 32), nextInt(1, 32), date.toString(),
        if (nextBoolean()) ReferenceType.WORK else ReferenceType.FREE
    )

    private fun LegacyPattern.toNew() = ShiftPattern(workDays, freeDays, referenceDate, referenceType)

    private fun LegacyConfig.toNew() = ShiftConfig.DEFAULT.copy(
        base = base.toNew(), changes = changes.map { ShiftChange(it.effectiveFrom, it.pattern.toNew()) }
    )

    @Test fun `random timelines paint, select and propose the same days as before`() {
        val random = Random(20261206)
        repeat(300) { round ->
            val changes = List(random.nextInt(0, 5)) {
                val start = origin.plusDays(random.nextLong(0, 500))
                // La mitad empieza con trabajo justo en su fecha: el caso del descanso de transición.
                val anchor = if (random.nextBoolean()) start else start.plusDays(random.nextLong(-40, 40))
                val pattern = random.pattern(anchor)
                LegacyChange(start.toString(), if (anchor == start && random.nextBoolean())
                    pattern.copy(referenceType = ReferenceType.WORK) else pattern)
            }
            val legacy = LegacyConfig(random.pattern(origin.plusDays(random.nextLong(-400, 400))), changes)
            val config = legacy.toNew()
            val dates = List(800) { origin.minusDays(100).plusDays(it.toLong()) }
            assertEquals("ronda $round: $legacy", LegacyShiftCalculator.calculateGridIsWork(dates, legacy),
                ShiftCalculator.calculateGridIsWork(dates, config))
            assertEquals("ronda $round", dates.map { LegacyShiftCalculator.isWorkDay(it, legacy) },
                ShiftCalculator.calculateGridStates(dates, config).map { it.isWork })
            for (date in dates.filterIndexed { index, _ -> index % 7 == 0 }) {
                assertEquals("ronda $round $date", LegacyShiftCalculator.blockContaining(date, legacy),
                    ShiftCalculator.blockContaining(date, config))
                assertEquals("ronda $round $date", LegacyShiftCalculator.nextWorkStart(legacy, date),
                    ShiftCalculator.nextWorkStart(config, date))
            }
        }
    }

    @Test fun `out of range saved values are bounded exactly as before`() {
        val legacy = LegacyConfig(LegacyPattern(0, 99, "no es fecha", ReferenceType.FREE))
        val config = ShiftConfig.DEFAULT.copy(base = ShiftPattern(0, 99, "no es fecha", ReferenceType.FREE))
        val dates = List(200) { origin.plusDays(it.toLong()) }
        assertEquals(LegacyShiftCalculator.calculateGridIsWork(dates, legacy), ShiftCalculator.calculateGridIsWork(dates, config))
    }
}
