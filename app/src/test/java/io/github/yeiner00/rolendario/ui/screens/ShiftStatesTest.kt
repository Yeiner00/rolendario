package io.github.yeiner00.rolendario.ui.screens

import io.github.yeiner00.rolendario.data.entity.ReferenceType
import io.github.yeiner00.rolendario.data.entity.ShiftConfig
import io.github.yeiner00.rolendario.data.entity.ShiftPattern
import io.github.yeiner00.rolendario.data.entity.ShiftSegment
import io.github.yeiner00.rolendario.data.entity.withSavedPattern
import io.github.yeiner00.rolendario.ui.theme.FREE_COLOR
import io.github.yeiner00.rolendario.ui.theme.WORK_COLOR
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Lo que el calendario muestra de cada estado: color, nombre, letra y horario. */
class ShiftStatesTest {
    private val day = ShiftSegment(2, true, "Día", hours = "07:00–19:00")
    private val night = ShiftSegment(2, true, "Noche", color = 2, hours = "19:00–07:00")
    private val rest = ShiftSegment(4, false)
    private val dayNight = ShiftConfig.DEFAULT.copy(base = ShiftPattern(listOf(day, night, rest), "2026-12-01"))
    private fun days(from: String, count: Int) = List(count) { LocalDate.parse(from).plusDays(it.toLong()) }

    @Test fun `a two segment role looks exactly like before`() {
        val looks = dayLooks(days("2026-05-19", 16), ShiftConfig.DEFAULT)
        assertEquals(List(8) { WORK_COLOR } + List(8) { FREE_COLOR }, looks.map { it.colorIndex })
        assertEquals(List(8) { "Trabajo" } + List(8) { "Libre" }, looks.map { it.name })
        assertEquals(List(16) { null }, looks.map { it.letter })
        assertEquals(listOf(LegendState("Trabajo", WORK_COLOR, true), LegendState("Libre", FREE_COLOR, false)),
            legendStates(YearMonth.of(2026, 6), ShiftConfig.DEFAULT))
    }

    @Test fun `several work states get their color and letter`() {
        val looks = dayLooks(days("2026-12-01", 8), dayNight)
        assertEquals(listOf(0, 0, 2, 2, 1, 1, 1, 1), looks.map { it.colorIndex })
        assertEquals(listOf("D", "D", "N", "N", null, null, null, null), looks.map { it.letter })
        assertEquals(listOf("Día", "Noche", "Libre"), legendStates(YearMonth.of(2026, 12), dayNight).map { it.name })
    }

    @Test fun `letters avoid clashes and mark twenty four hour turns`() {
        val config = ShiftConfig.DEFAULT
        fun letters(vararg work: ShiftSegment) =
            workStateLetters(ShiftPattern(work.toList() + rest, "2026-12-01"), config)
        assertEquals(mapOf("Mañana" to "M", "Tarde" to "T", "Noche" to "N"),
            letters(ShiftSegment(2, true, "Mañana"), ShiftSegment(2, true, "Tarde"), ShiftSegment(2, true, "Noche")))
        assertEquals(mapOf("Mañana" to "Ma", "Medianoche" to "Me", "Día" to "D"),
            letters(ShiftSegment(1, true, "Mañana"), ShiftSegment(1, true, "Medianoche"), ShiftSegment(1, true, "Día")))
        assertEquals(mapOf("Guardia" to "24 h", "Día" to "D"),
            letters(ShiftSegment(1, true, "Guardia", hours = "07:00–07:00"), ShiftSegment(1, true, "Día")))
        // Dos tramos de trabajo con el mismo nombre son un solo estado: sin letra.
        assertEquals(emptyMap<String, String>(), letters(ShiftSegment(2, true), ShiftSegment(3, true)))
    }

    @Test fun `hours that end the next day carry a plus one`() {
        assertEquals("19:00–07:00\u00A0(+1)", hoursLabel("19:00–07:00"))
        assertEquals("07:00–07:00\u00A0(+1)", hoursLabel("07:00–07:00"))
        assertEquals("07:00–19:00", hoursLabel("07:00–19:00"))
        assertNull(hoursLabel(null))
    }

    @Test fun `the legend adds the previous role only when the month crosses the change`() {
        val config = dayNight.withSavedPattern(ShiftPattern(4, 4, "2027-01-15", ReferenceType.WORK), "2027-01-15")
        assertEquals(listOf("Día", "Noche", "Libre"), legendStates(YearMonth.of(2026, 12), config).map { it.name })
        assertEquals(listOf("Día", "Noche", "Libre", "Trabajo"), legendStates(YearMonth.of(2027, 1), config).map { it.name })
        assertEquals(listOf("Trabajo", "Libre"), legendStates(YearMonth.of(2027, 2), config).map { it.name })
        // Tras el cambio el nuevo rol no tiene varios estados de trabajo: sin letras.
        assertEquals(List(4) { null }, dayLooks(days("2027-01-15", 4), config).map { it.letter })
    }
}
