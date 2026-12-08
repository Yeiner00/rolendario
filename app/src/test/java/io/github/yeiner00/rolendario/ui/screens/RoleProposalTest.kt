package io.github.yeiner00.rolendario.ui.screens

import io.github.yeiner00.rolendario.data.entity.copyRole
import io.github.yeiner00.rolendario.data.entity.ReferenceType
import io.github.yeiner00.rolendario.data.entity.ShiftConfig
import io.github.yeiner00.rolendario.data.entity.ShiftPattern
import io.github.yeiner00.rolendario.data.entity.ShiftSegment
import io.github.yeiner00.rolendario.data.entity.withSavedPattern
import io.github.yeiner00.rolendario.utils.ShiftCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class RoleProposalTest {
    private val original = ShiftConfig.DEFAULT.copyRole(referenceDate = "2026-06-04")

    @Test fun `form proposes the start the calendar paints after a saved future change`() {
        val config = original.withSavedPattern(ShiftPattern(8, 8, "2026-06-08", ReferenceType.WORK), "2026-06-08")
        // Hoy cae en los libres de transición: se pregunta por el día en que empieza el cambio.
        val draft = SettingsDraft.from(config, LocalDate.parse("2026-06-01"))
        assertEquals("2026-06-08", draft.date)
        assertEquals(0, draft.segment)
        assertEquals(1, draft.dayOfSegment)
        assertNull(draft.currentRoleStart)
    }

    @Test fun `form answers with what the calendar paints today and the role that governs it`() {
        val config = original.withSavedPattern(ShiftPattern(2, 2, "2026-06-15", ReferenceType.WORK), "2026-06-15")
        // 8x8 con libres del 12 al 19: el 13 es el 2.º día libre.
        val before = SettingsDraft.from(config, LocalDate.parse("2026-06-13"))
        assertEquals("2026-06-13", before.date)
        assertEquals(listOf(listOf(8, 8), 1, 2), listOf(before.segments.map { it.days }, before.segment, before.dayOfSegment))
        // Desde el 15 rige 2x2: el 16 es el 2.º día de trabajo.
        val after = SettingsDraft.from(config, LocalDate.parse("2026-06-16"))
        assertEquals("2026-06-16", after.date)
        assertEquals(listOf(listOf(2, 2), 0, 2), listOf(after.segments.map { it.days }, after.segment, after.dayOfSegment))
    }

    @Test fun `the answer becomes the anchor of the saved cycle`() {
        val draft = SettingsDraft.from(original, LocalDate.parse("2026-12-06"))
            .copy(segments = ShiftSegment.workAndFree(4, 4), date = "2026-12-06", segment = 1, dayOfSegment = 3)
        // Hoy es el 3.º día libre: el tramo libre empezó el 4.
        assertEquals(ShiftPattern(ShiftSegment.workAndFree(4, 4), "2026-12-04", 1), draft.toPattern())
        val saved = original.withSavedPattern(draft.toPattern()!!)
        assertEquals(List(3) { false } + List(4) { true }, ShiftCalculator.calculateGridIsWork(
            List(7) { LocalDate.parse("2026-12-05").plusDays(it.toLong()) }, saved))
        // Un día mayor que el tramo se acota a su último día.
        assertEquals("2026-12-03", draft.copy(dayOfSegment = 9).toPattern()!!.referenceDate)
    }

    @Test fun `choosing another day takes the calendar answer until the person edits it`() {
        val draft = SettingsDraft.from(original, LocalDate.parse("2026-06-01"))
        // 8x8 con trabajo del 4 al 11: el 6 es el 3.º día de trabajo.
        val moved = draft.withDate("2026-06-06")
        assertEquals(listOf(0, 3), listOf(moved.segment, moved.dayOfSegment))
        val edited = moved.copy(segment = 1, dayOfSegment = 5, answerEdited = true).withDate("2026-06-20")
        assertEquals(listOf("2026-06-20", 1, 5), listOf(edited.date, edited.segment, edited.dayOfSegment))
    }

    @Test fun `saving the untouched proposal leaves the calendar unchanged`() {
        val config = original.withSavedPattern(ShiftPattern(2, 2, "2026-06-15", ReferenceType.WORK), "2026-06-15")
        for (today in listOf("2026-06-16", "2026-07-02", "2026-06-13", "2026-05-20").map(LocalDate::parse)) {
            val draft = SettingsDraft.from(config, today)
            val dates = List(120) { today.minusDays(40).plusDays(it.toLong()) }
            val pattern = draft.toPattern()!!
            // Con fecha: en o después del último cambio no cambia nada.
            if (LocalDate.parse(draft.date) >= LocalDate.parse("2026-06-15")) {
                val saved = config.withSavedPattern(pattern, draft.date)
                assertEquals("$today", ShiftCalculator.calculateGridIsWork(dates, config),
                    ShiftCalculator.calculateGridIsWork(dates, saved))
            } else {
                // Antes de un cambio guardado, guardar con fecha lo reemplaza: el formulario lo avisa.
                assertTrue("$today", replacedChanges(config, draft.date).isNotEmpty())
            }
        }
        // Sin fecha y sin historial, el rol guardado pinta lo mismo.
        for (today in listOf("2026-06-01", "2026-06-06", "2026-06-12", "2027-03-03").map(LocalDate::parse)) {
            val saved = original.withSavedPattern(SettingsDraft.from(original, today).toPattern()!!)
            val dates = List(400) { today.minusDays(200).plusDays(it.toLong()) }
            assertEquals("$today", ShiftCalculator.calculateGridIsWork(dates, original), ShiftCalculator.calculateGridIsWork(dates, saved))
        }
    }

    @Test fun `in the transition rest the untouched proposal keeps the saved change`() {
        val config = original.withSavedPattern(ShiftPattern(8, 8, "2026-06-08", ReferenceType.WORK), "2026-06-08")
        for (today in listOf("2026-05-27", "2026-06-01", "2026-06-05", "2026-06-07").map(LocalDate::parse)) {
            val draft = SettingsDraft.from(config, today)
            val saved = config.withSavedPattern(draft.toPattern()!!, draft.date)
            val dates = List(120) { today.minusDays(40).plusDays(it.toLong()) }
            assertEquals("$today", ShiftCalculator.calculateGridIsWork(dates, config), ShiftCalculator.calculateGridIsWork(dates, saved))
        }
    }
}
