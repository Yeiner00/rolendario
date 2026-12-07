package io.github.yeiner00.rolendario.utils

import io.github.yeiner00.rolendario.data.entity.ShiftConfig
import io.github.yeiner00.rolendario.data.entity.ShiftPattern
import io.github.yeiner00.rolendario.data.entity.ShiftSegment
import io.github.yeiner00.rolendario.data.entity.withSavedPattern
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Ciclos de tres y cuatro tramos: estados, bloques, inicios y cambios de rol. */
class ShiftCalculatorSegmentsTest {
    private fun date(value: String) = LocalDate.parse(value)
    private fun days(from: String, count: Int) = List(count) { date(from).plusDays(it.toLong()) }

    private val day = ShiftSegment(2, isWork = true, name = "Día", color = 0, hours = "07:00–19:00")
    private val night = ShiftSegment(2, isWork = true, name = "Noche", color = 2, hours = "19:00–07:00")
    private val rest = ShiftSegment(4, isWork = false)
    /** 2D-2N-4L: el ciclo empieza con el primer día el 1 de diciembre. */
    private val dayNight = ShiftConfig.DEFAULT.copy(base = ShiftPattern(listOf(day, night, rest), "2026-12-01"))

    private fun names(config: ShiftConfig, dates: List<LocalDate>) =
        ShiftCalculator.calculateGridStates(dates, config).map { config.nameOf(it.segment) }

    @Test fun `each day of a three segment cycle has its own state and position`() {
        val dates = days("2026-12-01", 16)
        val cycle = listOf("Día", "Día", "Noche", "Noche", "Libre", "Libre", "Libre", "Libre")
        assertEquals(cycle + cycle, names(dayNight, dates))
        assertEquals(List(4) { true } + List(4) { false } + List(4) { true } + List(4) { false },
            ShiftCalculator.calculateGridIsWork(dates, dayNight))
        val third = ShiftCalculator.stateAt(date("2026-12-07"), dayNight)
        assertEquals(rest, third.segment)
        assertEquals(3, third.dayOfSegment)
        assertEquals(4, third.segmentDays)
        assertEquals("19:00–07:00", ShiftCalculator.stateAt(date("2026-12-04"), dayNight).segment.hours)
        // Antes del ancla el ciclo también se repite.
        assertEquals(cycle, names(dayNight, days("2026-11-23", 8)))
    }

    @Test fun `a block joins consecutive work segments and the next start skips the night`() {
        val block = date("2026-12-01")..date("2026-12-04")
        for (d in days("2026-12-01", 4)) assertEquals(block, ShiftCalculator.blockContaining(d, dayNight))
        assertEquals(date("2026-12-05")..date("2026-12-08"), ShiftCalculator.blockContaining(date("2026-12-06"), dayNight))
        assertEquals(date("2026-12-09"), ShiftCalculator.nextWorkStart(dayNight, date("2026-12-02")))
        assertEquals(date("2026-12-09"), ShiftCalculator.nextWorkStart(dayNight, date("2026-12-03")))
    }

    @Test fun `the anchor can be any segment of a four segment cycle`() {
        val morning = ShiftSegment(2, true, "Mañana")
        val afternoon = ShiftSegment(2, true, "Tarde")
        val nights = ShiftSegment(2, true, "Noche")
        val off = ShiftSegment(3, false)
        // La noche empieza el 10: el ciclo empezó el 6 con la mañana.
        val config = ShiftConfig.DEFAULT.copy(base = ShiftPattern(listOf(morning, afternoon, nights, off), "2026-12-10", 2))
        assertEquals(listOf("Mañana", "Mañana", "Tarde", "Tarde", "Noche", "Noche", "Libre", "Libre", "Libre", "Mañana"),
            names(config, days("2026-12-06", 10)))
        assertEquals(date("2026-12-06")..date("2026-12-11"), ShiftCalculator.blockContaining(date("2026-12-08"), config))
        assertEquals(date("2026-12-15"), ShiftCalculator.nextWorkStart(config, date("2026-12-07")))
    }

    @Test fun `adjacent free segments form one rest block`() {
        val config = ShiftConfig.DEFAULT.copy(base = ShiftPattern(listOf(
            ShiftSegment(3, true), ShiftSegment(2, false), ShiftSegment(1, false, "Franco")
        ), "2026-12-01"))
        assertEquals(listOf("Trabajo", "Trabajo", "Trabajo", "Libre", "Libre", "Franco", "Trabajo"),
            names(config, days("2026-12-01", 7)))
        assertEquals(date("2026-12-04")..date("2026-12-06"), ShiftCalculator.blockContaining(date("2026-12-06"), config))
        assertEquals(date("2026-12-07"), ShiftCalculator.nextWorkStart(config, date("2026-12-04")))
    }

    @Test fun `a twenty four hour turn followed by two free days`() {
        val config = ShiftConfig.DEFAULT.copy(base = ShiftPattern(listOf(
            ShiftSegment(1, true, "Turno 24 h", hours = "07:00–07:00"), ShiftSegment(2, false)
        ), "2026-12-01"))
        assertEquals(listOf(true, false, false, true, false, false), ShiftCalculator.calculateGridIsWork(days("2026-12-01", 6), config))
        assertEquals(date("2026-12-04")..date("2026-12-04"), ShiftCalculator.blockContaining(date("2026-12-04"), config))
    }

    @Test fun `leaving an eight by eight block for a multi segment role frees the worked prefix`() {
        // 8x8 con trabajo del 04 al 11; el rol 2D-2N-4L empieza el 08 con su primer día.
        val original = ShiftConfig.DEFAULT.copy(base = ShiftPattern(8, 8, "2026-06-04",
            io.github.yeiner00.rolendario.data.entity.ReferenceType.WORK))
        val config = original.withSavedPattern(ShiftPattern(listOf(day, night, rest), "2026-06-08"), "2026-06-08")
        val dates = days("2026-05-27", 20)
        assertEquals(List(12) { false } + List(4) { true } + List(4) { false }, ShiftCalculator.calculateGridIsWork(dates, config))
        // Los días convertidos en libres se ven como el tramo libre del rol anterior.
        assertEquals(List(12) { "Libre" } + listOf("Día", "Día", "Noche", "Noche") + List(4) { "Libre" }, names(config, dates))
        assertEquals(date("2026-05-27")..date("2026-06-07"), ShiftCalculator.blockContaining(date("2026-06-05"), config))
        assertEquals(date("2026-06-08")..date("2026-06-11"), ShiftCalculator.blockContaining(date("2026-06-10"), config))
        assertEquals(date("2026-06-08"), ShiftCalculator.nextWorkStart(config, date("2026-06-01")))
    }

    @Test fun `a role anchored in the middle of its own work block leaves the old days alone`() {
        // La noche del 08 sigue a dos días de trabajo en el rol nuevo: no es el inicio de un bloque.
        val original = ShiftConfig.DEFAULT.copy(base = ShiftPattern(8, 8, "2026-06-04",
            io.github.yeiner00.rolendario.data.entity.ReferenceType.WORK))
        val config = original.withSavedPattern(ShiftPattern(listOf(day, night, rest), "2026-06-08", 1), "2026-06-08")
        assertEquals(List(4) { true }, ShiftCalculator.calculateGridIsWork(days("2026-06-04", 4), config))
        assertEquals("Noche", config.nameOf(ShiftCalculator.stateAt(date("2026-06-08"), config).segment))
        assertTrue(ShiftCalculator.isWorkDay(date("2026-06-09"), config))
        assertFalse(ShiftCalculator.isWorkDay(date("2026-06-10"), config))
        assertEquals(date("2026-06-04")..date("2026-06-07"), ShiftCalculator.blockContaining(date("2026-06-05"), config))
    }

    @Test fun `grid states and single day states agree across a mixed history`() {
        val config = dayNight.withSavedPattern(ShiftPattern(8, 8, "2027-01-10",
            io.github.yeiner00.rolendario.data.entity.ReferenceType.FREE), "2027-01-03")
            .withSavedPattern(ShiftPattern(listOf(ShiftSegment(1, true), ShiftSegment(1, false), ShiftSegment(2, true, "Noche"),
                ShiftSegment(3, false)), "2027-02-01", 2), "2027-02-01")
        val dates = days("2026-11-01", 150)
        val grid = ShiftCalculator.calculateGridStates(dates, config)
        assertEquals(dates.map { ShiftCalculator.stateAt(it, config) }, grid)
        assertEquals(dates.map { ShiftCalculator.isWorkDay(it, config) }, grid.map { it.isWork })
    }
}
