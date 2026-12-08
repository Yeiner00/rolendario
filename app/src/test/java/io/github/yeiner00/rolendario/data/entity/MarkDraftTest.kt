package io.github.yeiner00.rolendario.data.entity

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MarkDraftTest {
    private val night = Mark.guard(GuardShift.NIGHT)
    private val draft = MarkDraft("Horas extra", "clock", "HE", "green", "15:00–18:00")

    @Test fun `a complete draft can be saved and trims its name and letters`() {
        assertNull(draft.problem(listOf(night)))
        assertEquals(Mark("x", "Horas extra", "clock", "HE", "green", "15:00–18:00", 3),
            draft.copy(name = "  Horas extra ", letters = " HE ").toMark("x", 3))
    }

    @Test fun `name is required, short and unique ignoring case`() {
        assertEquals("Escribe un nombre.", draft.copy(name = "   ").problem(emptyList()))
        assertEquals("Usa como mucho 30 caracteres.", draft.copy(name = "x".repeat(31)).problem(emptyList()))
        assertEquals("Ya hay una marca con ese nombre.", draft.copy(name = " guardia de NOCHE").problem(listOf(night)))
        // Al editar, su propio nombre no choca.
        assertNull(night.draft.problem(listOf(night), editingId = night.id))
    }

    @Test fun `letters are one or two and hours must last`() {
        assertEquals("Escribe una o dos letras.", draft.copy(letters = " ").problem(emptyList()))
        assertEquals("Escribe una o dos letras.", draft.copy(letters = "HEX").problem(emptyList()))
        assertNull(draft.copy(letters = null, hours = null).problem(emptyList()))
        assertEquals("Debe terminar a otra hora.", draft.copy(hours = "08:00–08:00").problem(emptyList()))
        assertEquals("El horario no es válido.", draft.copy(hours = "mañana").problem(emptyList()))
    }

    @Test fun `hours round trip through their text`() {
        val hours = GuardHours.parse("07:30–19:45")!!
        assertEquals(hours, GuardHours.parse(hours.text))
        assertNull(GuardHours.parse("mañana"))
        assertEquals("13:00–00:00", GuardShift.DAY.defaultHours.text)
    }
}
