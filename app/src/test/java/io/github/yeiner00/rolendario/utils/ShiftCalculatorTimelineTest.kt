package io.github.yeiner00.rolendario.utils

import io.github.yeiner00.rolendario.data.entity.copyRole
import io.github.yeiner00.rolendario.data.entity.ReferenceType
import io.github.yeiner00.rolendario.data.entity.ShiftChange
import io.github.yeiner00.rolendario.data.entity.ShiftConfig
import io.github.yeiner00.rolendario.data.entity.ShiftPattern
import io.github.yeiner00.rolendario.data.entity.withSavedPattern
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class ShiftCalculatorTimelineTest {
    private fun date(value: String) = LocalDate.parse(value)
    private val original = ShiftConfig.DEFAULT.copyRole(referenceDate = "2026-06-04")

    @Test fun `moving an eight by eight role frees only the prefix of the previous work block`() {
        val config = original.withSavedPattern(ShiftPattern(8, 8, "2026-06-08", ReferenceType.WORK), "2026-06-08")
        val priorDates = List(400) { date("2026-06-03").minusDays(it.toLong()) }
        assertEquals(ShiftCalculator.calculateGridIsWork(priorDates, original), ShiftCalculator.calculateGridIsWork(priorDates, config))
        val transition = List(20) { date("2026-06-04").plusDays(it.toLong()) }
        assertEquals(List(4) { false } + List(8) { true } + List(8) { false }, ShiftCalculator.calculateGridIsWork(transition, config))
        assertFalse(ShiftCalculator.isWorkDay(date("2026-06-12"), original))
        assertTrue(ShiftCalculator.isWorkDay(date("2026-06-12"), config))
    }

    @Test fun `a change is inclusive even when its anchor lies in the future`() {
        val config = original.withSavedPattern(ShiftPattern(3, 2, "2026-06-10", ReferenceType.WORK), "2026-06-08")
        val dates = List(7) { date("2026-06-07").plusDays(it.toLong()) }
        assertEquals(listOf(true, false, false, true, true, true, false), ShiftCalculator.calculateGridIsWork(dates, config))
    }

    @Test fun `adjacent changes each apply only to their own dates`() {
        val config = original.copy(changes = listOf(
            ShiftChange("2026-06-05", ShiftPattern(8, 8, "2026-06-05", ReferenceType.FREE)),
            ShiftChange("2026-06-06", ShiftPattern(8, 8, "2026-06-06", ReferenceType.WORK)),
            ShiftChange("2026-06-07", ShiftPattern(8, 8, "2026-06-07", ReferenceType.FREE))
        ))
        assertEquals(listOf(true, false, true, false), ShiftCalculator.calculateGridIsWork(
            List(4) { date("2026-06-04").plusDays(it.toLong()) }, config))
        assertEquals(date("2026-06-05")..date("2026-06-05"), ShiftCalculator.blockContaining(date("2026-06-05"), config))
        assertEquals(date("2026-06-06")..date("2026-06-06"), ShiftCalculator.blockContaining(date("2026-06-06"), config))
    }

    @Test fun `changes across leap day and year boundaries keep independent expectations`() {
        val leap = original.copyRole(workDays = 1, freeDays = 1, referenceDate = "2028-02-27", changes = listOf(
            ShiftChange("2028-03-02", ShiftPattern(2, 1, "2028-03-02", ReferenceType.WORK)),
            ShiftChange("2028-02-29", ShiftPattern(2, 1, "2028-02-29", ReferenceType.FREE))
        ))
        assertEquals(listOf(true, false, false, false, true, true, false, true), ShiftCalculator.calculateGridIsWork(
            List(8) { date("2028-02-27").plusDays(it.toLong()) }, leap))
        val year = original.copyRole(workDays = 1, freeDays = 1, referenceDate = "2026-12-29", changes = listOf(
            ShiftChange("2026-12-31", ShiftPattern(1, 2, "2026-12-31", ReferenceType.FREE)),
            ShiftChange("2027-01-03", ShiftPattern(2, 1, "2027-01-03", ReferenceType.WORK))
        ))
        assertEquals(listOf(true, false, false, false, true, true, true, false), ShiftCalculator.calculateGridIsWork(
            List(8) { date("2026-12-29").plusDays(it.toLong()) }, year))
    }

    @Test fun `selection includes the extended rest and the full new work block`() {
        val config = original.withSavedPattern(ShiftPattern(8, 8, "2026-06-08", ReferenceType.WORK), "2026-06-08")
        assertEquals(date("2026-05-27")..date("2026-06-07"), ShiftCalculator.blockContaining(date("2026-06-07"), config))
        assertEquals(date("2026-05-27")..date("2026-06-07"), ShiftCalculator.blockContaining(date("2026-05-30"), config))
        assertEquals(date("2026-06-08")..date("2026-06-15"), ShiftCalculator.blockContaining(date("2026-06-08"), config))
        assertEquals(date("2026-06-08")..date("2026-06-15"), ShiftCalculator.blockContaining(date("2026-06-15"), config))
        assertEquals(date("2026-06-16")..date("2026-06-23"), ShiftCalculator.blockContaining(date("2026-06-16"), config))
    }

    @Test fun `middle free block clips to both timeline boundaries`() {
        val config = original.copy(changes = listOf(
            ShiftChange("2026-06-08", ShiftPattern(8, 8, "2026-06-06", ReferenceType.FREE)),
            ShiftChange("2026-06-11", ShiftPattern(8, 8, "2026-06-11", ReferenceType.FREE))
        ))
        assertEquals(date("2026-06-08")..date("2026-06-10"), ShiftCalculator.blockContaining(date("2026-06-09"), config))
        assertEquals(date("2026-06-11")..date("2026-06-18"), ShiftCalculator.blockContaining(date("2026-06-11"), config))
    }

    @Test fun `grid and individual calculation agree across many changes for any input order`() {
        val config = original.copy(changes = listOf(
            ShiftChange("2026-06-06", ShiftPattern(3, 2, "2026-06-04", ReferenceType.FREE)),
            ShiftChange("2026-06-13", ShiftPattern(1, 3, "2026-06-14", ReferenceType.WORK)),
            ShiftChange("2026-06-28", ShiftPattern(8, 8, "2026-06-28", ReferenceType.WORK))
        ))
        val dates = List(42) { date("2026-06-01").plusDays(it.toLong()) }
        for (ordered in listOf(dates, dates.reversed(), dates.sortedBy { it.dayOfWeek.value })) {
            val expected = ordered.map { day ->
                val segment = when {
                    day < date("2026-06-06") -> original
                    day < date("2026-06-13") -> original.copyRole(workDays = 3, freeDays = 2, referenceType = ReferenceType.FREE)
                    day < date("2026-06-28") -> original.copyRole(workDays = 1, freeDays = 3, referenceDate = "2026-06-14")
                    else -> original.copyRole(referenceDate = "2026-06-28")
                }
                ShiftCalculator.isWorkDay(day, segment)
            }
            assertEquals(expected, ShiftCalculator.calculateGridIsWork(ordered, config))
            assertEquals(expected, ordered.map { ShiftCalculator.isWorkDay(it, config) })
        }
    }

    @Test fun `changing only the history invalidates cached patterns and selection bounds`() {
        val work = original.withSavedPattern(ShiftPattern(8, 8, "2026-06-08", ReferenceType.WORK), "2026-06-08")
        val free = original.withSavedPattern(ShiftPattern(8, 8, "2026-06-08", ReferenceType.FREE), "2026-06-08")
        repeat(3) {
            assertTrue(ShiftCalculator.isWorkDay(date("2026-06-08"), work))
            assertFalse(ShiftCalculator.isWorkDay(date("2026-06-08"), free))
            assertEquals(date("2026-06-04")..date("2026-06-11"), ShiftCalculator.blockContaining(date("2026-06-07"), original))
            assertEquals(date("2026-05-27")..date("2026-06-07"), ShiftCalculator.blockContaining(date("2026-06-07"), work))
        }
    }

    @Test fun `november seventh followed by november third never joins two eight day work blocks`() {
        val base = original.copyRole(referenceDate = "2026-11-03")
        val seventh = base.withSavedPattern(ShiftPattern(8, 8, "2026-11-07", ReferenceType.WORK), "2026-11-07")
        val third = seventh.withSavedPattern(ShiftPattern(8, 8, "2026-11-03", ReferenceType.WORK), "2026-11-03")
        val november = List(24) { date("2026-11-03").plusDays(it.toLong()) }
        assertEquals(List(8) { true } + List(8) { false } + List(8) { true },
            ShiftCalculator.calculateGridIsWork(november, third))
        assertEquals(date("2026-11-03")..date("2026-11-10"), ShiftCalculator.blockContaining(date("2026-11-07"), third))
        assertEquals(date("2026-11-11")..date("2026-11-18"), ShiftCalculator.blockContaining(date("2026-11-14"), third))
    }

    @Test fun `normal save after several dated changes restores the original calendar in both directions`() {
        val base = original.copyRole(referenceDate = "2026-11-03", workLabel = "Guardia", freeLabel = "Descanso")
        val changed = base.withSavedPattern(ShiftPattern(5, 3, "2026-08-03", ReferenceType.WORK), "2026-08-03")
            .withSavedPattern(ShiftPattern(8, 8, "2026-11-07", ReferenceType.WORK), "2026-11-07")
        val restored = changed.withSavedPattern(ShiftPattern(8, 8, "2026-11-03", ReferenceType.WORK))
        assertEquals(base, restored)
        val dates = List(800) { date("2026-11-03").minusDays(400).plusDays(it.toLong()) }
        assertEquals(ShiftCalculator.calculateGridIsWork(dates, base), ShiftCalculator.calculateGridIsWork(dates, restored))
    }

    @Test fun `transition during rest leaves all prior days unchanged`() {
        val config = original.withSavedPattern(ShiftPattern(5, 3, "2026-06-15", ReferenceType.WORK), "2026-06-15")
        val dates = List(60) { date("2026-06-14").minusDays(it.toLong()) }
        assertEquals(ShiftCalculator.calculateGridIsWork(dates, original), ShiftCalculator.calculateGridIsWork(dates, config))
        assertEquals(List(5) { true } + List(3) { false }, ShiftCalculator.calculateGridIsWork(
            List(8) { date("2026-06-15").plusDays(it.toLong()) }, config))
    }

    @Test fun `next work start follows the transition rest of a saved future change`() {
        val config = original.withSavedPattern(ShiftPattern(8, 8, "2026-06-08", ReferenceType.WORK), "2026-06-08")
        // El rol viejo diría 06-04, pero el calendario pinta libres hasta el 06-07.
        assertEquals(date("2026-06-04"), ShiftCalculator.nextWorkStart(original, date("2026-06-01")))
        assertEquals(date("2026-06-08"), ShiftCalculator.nextWorkStart(config, date("2026-06-01")))
        assertEquals(date("2026-06-08"), ShiftCalculator.nextWorkStart(config, date("2026-06-08")))
        assertEquals(date("2026-06-24"), ShiftCalculator.nextWorkStart(config, date("2026-06-09")))
    }

    @Test fun `next work start uses the future pattern when the change comes first`() {
        // Rol viejo 8x8: bloque libre del 06-12 al 06-19. Cambio 2x2 el 06-15 dentro de ese libre.
        val config = original.withSavedPattern(ShiftPattern(2, 2, "2026-06-15", ReferenceType.WORK), "2026-06-15")
        assertEquals(date("2026-06-20"), ShiftCalculator.nextWorkStart(original, date("2026-06-13")))
        assertEquals(date("2026-06-15"), ShiftCalculator.nextWorkStart(config, date("2026-06-13")))
        assertEquals(date("2026-06-19"), ShiftCalculator.nextWorkStart(config, date("2026-06-16")))
    }

    @Test fun `next work start always matches a painted start for many timelines`() {
        val config = original.copy(changes = listOf(
            ShiftChange("2026-06-06", ShiftPattern(3, 2, "2026-06-04", ReferenceType.FREE)),
            ShiftChange("2026-06-13", ShiftPattern(1, 3, "2026-06-14", ReferenceType.WORK)),
            ShiftChange("2026-06-28", ShiftPattern(8, 8, "2026-06-28", ReferenceType.WORK))
        ))
        for (offset in 0L..90L) {
            val from = date("2026-05-20").plusDays(offset)
            val start = ShiftCalculator.nextWorkStart(config, from)
            assertFalse(start < from)
            assertTrue(ShiftCalculator.isWorkDay(start, config))
            assertTrue(start == from || !ShiftCalculator.isWorkDay(start.minusDays(1), config))
            var day = from
            while (day < start) {
                assertFalse("$from -> $day", ShiftCalculator.isWorkDay(day, config) &&
                    !ShiftCalculator.isWorkDay(day.minusDays(1), config))
                day = day.plusDays(1)
            }
        }
    }

    @Test fun `transition rest never crosses into an older historical segment`() {
        val config = original.withSavedPattern(ShiftPattern(8, 8, "2026-06-08", ReferenceType.WORK), "2026-06-08")
            .withSavedPattern(ShiftPattern(4, 4, "2026-06-11", ReferenceType.WORK), "2026-06-11")
        val oldDates = List(50) { date("2026-06-07").minusDays(it.toLong()) }
        val previous = original.withSavedPattern(ShiftPattern(8, 8, "2026-06-08", ReferenceType.WORK), "2026-06-08")
        assertEquals(ShiftCalculator.calculateGridIsWork(oldDates, previous), ShiftCalculator.calculateGridIsWork(oldDates, config))
        assertEquals(List(3) { false } + List(4) { true } + List(4) { false }, ShiftCalculator.calculateGridIsWork(
            List(11) { date("2026-06-08").plusDays(it.toLong()) }, config))
        assertEquals(date("2026-06-08")..date("2026-06-10"), ShiftCalculator.blockContaining(date("2026-06-09"), config))
    }
}
