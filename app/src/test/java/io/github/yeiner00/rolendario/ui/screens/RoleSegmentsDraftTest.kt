package io.github.yeiner00.rolendario.ui.screens

import io.github.yeiner00.rolendario.R
import io.github.yeiner00.rolendario.data.entity.GuardHours
import io.github.yeiner00.rolendario.data.entity.ShiftConfig
import io.github.yeiner00.rolendario.data.entity.ShiftPattern
import io.github.yeiner00.rolendario.data.entity.ShiftSegment
import io.github.yeiner00.rolendario.data.entity.copyRole
import io.github.yeiner00.rolendario.data.entity.withSavedPattern
import io.github.yeiner00.rolendario.utils.ShiftCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

/** Edición del ciclo en el borrador del formulario Rol: atajos, filas, validación y guardado. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RoleSegmentsDraftTest {
    private val today = LocalDate.parse("2026-12-07")
    private val config = ShiftConfig.DEFAULT.copyRole(referenceDate = "2026-12-01")
    private val draft = SettingsDraft.from(config, today)
    private val shortcuts get() = roleShortcuts(testResources)
    private fun shortcut(key: String) = shortcuts.first { it.key == key }
    private fun SettingsDraft.withAddedSegment() = withAddedSegment { testResources.getString(R.string.segment_numbered, it) }

    @Test fun `an untouched two segment role saves exactly as before`() {
        assertEquals(listOf("Trabajo", "Libre"), draft.segments.map { draft.displayName(it) })
        assertEquals(config.base.segments, draft.toPattern()!!.segments)
        assertTrue(draft.matches(shortcut("8x8")))
        // Un nombre igual a la etiqueta compartida o vacío se guarda como "el del calendario".
        assertEquals(config.base.segments, draft.withName(0, "  ").toPattern()!!.segments)
        assertEquals("Guardia", draft.withName(0, " Guardia ").toPattern()!!.segments[0].name)
    }

    @Test fun `shortcuts load the whole cycle with names colors and hours`() {
        val mtn = draft.withShortcut(shortcut("M-T-N"))
        assertEquals(listOf("Mañana", "Tarde", "Noche", "Libre"), mtn.segments.map { mtn.displayName(it) })
        val saved = mtn.toPattern()!!.segments
        assertEquals(listOf(null, 4, 2, null), saved.map { it.color })
        assertEquals(listOf("Mañana", "Tarde", "Noche", null), saved.map { it.name })
        assertEquals("22:00–06:00", saved[2].hours)
        assertTrue(mtn.matches(shortcut("M-T-N")))
        assertFalse(mtn.matches(shortcut("8x8")))
        // Otro ciclo: la respuesta vuelve al primer día del primer tramo.
        assertEquals(listOf(0, 1), listOf(mtn.segment, mtn.dayOfSegment))
        // Mismos tipos de tramo: la respuesta se conserva.
        val answered = draft.copy(segment = 1, dayOfSegment = 3)
        assertEquals(listOf(1, 3), answered.withShortcut(shortcut("8x8")).let { listOf(it.segment, it.dayOfSegment) })
        for (each in shortcuts) assertNull(each.label, draft.withShortcut(each).cycleProblem())
    }

    @Test fun `hours can be changed or removed and a free segment never keeps them`() {
        val dayNight = draft.withShortcut(shortcut("2D-2N-4L"))
        val changed = dayNight.withHours(0, GuardHours.parse("06:00–18:00"))
        assertEquals(listOf("06:00–18:00", "19:00–07:00", null), changed.toPattern()!!.segments.map { it.hours })
        assertFalse(changed.matches(shortcut("2D-2N-4L")))
        assertNull(changed.withHours(0, null).toPattern()!!.segments[0].hours)
        // 24 horas: empieza y termina a la misma hora.
        assertEquals("06:00–06:00", dayNight.withHours(0, GuardHours.parse("06:00–06:00")).toPattern()!!.segments[0].hours)
        // Si el turno pasa a libre se guarda sin horario; si vuelve a trabajo antes de guardar, lo recupera.
        val free = changed.withKind(0, false)
        assertNull(free.toPattern()!!.segments[0].hours)
        assertEquals("06:00–18:00", free.withKind(0, true).toPattern()!!.segments[0].hours)
    }

    @Test fun `add inserts a work segment before the last free one with an unused color`() {
        val dayNight = draft.withShortcut(shortcut("2D-2N-4L"))
        val added = dayNight.withAddedSegment()
        assertEquals(listOf(true, true, true, false), added.segments.map { it.isWork })
        assertEquals("Turno 3", added.segments[2].name)
        // Violeta (2) ya lo usa la noche: toca verde azulado.
        assertEquals(3, added.segments[2].color)
        assertEquals(SettingsDraft.DEFAULT_NEW_DAYS, added.segments[2].days)
        // Si la respuesta era el tramo libre, sigue siéndolo.
        assertEquals(3, dayNight.copy(segment = 2).withAddedSegment().segment)
    }

    @Test fun `delete and kind changes keep the answer on the same segment`() {
        val mtn = draft.withShortcut(shortcut("M-T-N")).copy(segment = 2, dayOfSegment = 2)
        val withoutMorning = mtn.withoutSegment(0)
        assertEquals(listOf("Tarde", "Noche", "Libre"), withoutMorning.segments.map { it.name })
        assertEquals(listOf(1, 2), listOf(withoutMorning.segment, withoutMorning.dayOfSegment))
        val withoutNight = mtn.withoutSegment(2)
        assertEquals(listOf(0, 1), listOf(withoutNight.segment, withoutNight.dayOfSegment))
        // Siempre queda al menos un tramo.
        assertEquals(1, draft.withoutSegment(1).withoutSegment(0).segments.size)
        // Pasar a libre un tramo con el color y nombre de trabajo toma los de libres.
        val free = draft.withKind(0, isWork = false)
        assertEquals(listOf(false, false), free.segments.map { it.isWork })
        assertEquals("Libre", free.segments[0].name)
        assertEquals(1, free.segments[0].color)
    }

    @Test fun `invalid cycles are explained inline and cannot be saved`() {
        fun problem(d: SettingsDraft) = d.cycleProblem().also { if (it != null) assertNull(d.toPattern()) }?.resolve(testResources)
        assertEquals("El rol necesita al menos 2 tramos", problem(draft.withoutSegment(1)))
        assertEquals("El rol necesita al menos un tramo libre", problem(draft.withKind(1, isWork = true)))
        assertEquals("El rol necesita al menos un tramo de trabajo", problem(draft.withKind(0, isWork = false)))
        val seven = generateSequence(draft) { it.withAddedSegment() }.elementAt(5)
        assertEquals(7, seven.segments.size)
        assertEquals("El rol admite como máximo 6 tramos", problem(seven))
        assertNull(problem(seven.withoutSegment(0)))
        // Los botones no se deshabilitan: se puede bajar a 0 o subir a 32, una vez, y se avisa.
        assertEquals(0, draft.withDays(0, 1).withDays(0, 0).withDays(0, -5).segments[0].days)
        assertEquals(32, draft.withDays(1, 40).segments[1].days)
        assertEquals("Cada tramo debe durar entre 1 y 31 días", problem(draft.withDays(0, 0)))
        assertEquals("Cada tramo debe durar entre 1 y 31 días", problem(draft.withDays(1, 32)))
    }

    @Test fun `the answer is about the edited cycle and becomes its anchor`() {
        // M-T-N: hoy, 7 de diciembre, es la 2.ª noche: el ciclo empezó el 2.
        val mtn = draft.withShortcut(shortcut("M-T-N")).copy(date = today.toString(), segment = 2, dayOfSegment = 2)
        val pattern = mtn.toPattern()!!
        assertEquals(ShiftPattern(pattern.segments, "2026-12-06", 2), pattern)
        val saved = config.withSavedPattern(pattern)
        val names = ShiftCalculator.calculateGridStates(List(9) { LocalDate.parse("2026-12-02").plusDays(it.toLong()) }, saved)
            .map { saved.nameOf(it.segment) }
        assertEquals(listOf("Mañana", "Mañana", "Tarde", "Tarde", "Noche", "Noche", "Libre", "Libre", "Libre"), names)
    }

    @Test fun `history summaries list the segments of multi segment roles`() {
        assertEquals("8 días de trabajo y 8 libres", roleSummary(testResources, config.base, config))
        val dayNight = draft.withShortcut(shortcut("2D-2N-4L")).toPattern()!!
        assertEquals("Día ×2, Noche ×2, Libre ×4", roleSummary(testResources, dayNight, config))
        val day = ShiftPattern(listOf(ShiftSegment(1, true, "Turno 24 h"), ShiftSegment.free(2)), "2026-12-01")
        assertEquals("Turno 24 h ×1, Libre ×2", roleSummary(testResources, day, config))
    }

    @Test fun `the draft survives a round trip through the saver`() {
        val edited = draft.withShortcut(shortcut("M-T-N")).withDays(3, 0).withName(1, "")
        val restored = with(SettingsDraft.Saver) {
            restore(androidx.compose.runtime.saveable.SaverScope { true }.save(edited)!!)
        }
        assertEquals(edited, restored)
    }
}
