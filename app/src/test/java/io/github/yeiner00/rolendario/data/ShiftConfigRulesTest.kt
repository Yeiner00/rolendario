package io.github.yeiner00.rolendario.data

import io.github.yeiner00.rolendario.ui.screens.testResources
import org.robolectric.annotation.Config
import org.robolectric.RobolectricTestRunner
import org.junit.runner.RunWith
import io.github.yeiner00.rolendario.data.entity.ShiftPattern
import io.github.yeiner00.rolendario.data.entity.ShiftSegment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ShiftConfigRulesTest {
    private fun w(days: Int) = ShiftSegment(days, true)
    private fun f(days: Int) = ShiftSegment(days, false)

    @Test fun `cycle rules`() {
        assertNull(ShiftConfigRules.cycleProblem(listOf(w(8), f(8)))?.resolve(testResources))
        assertNull(ShiftConfigRules.cycleProblem(listOf(w(2), w(2), f(4)))?.resolve(testResources))
        assertNull(ShiftConfigRules.cycleProblem(listOf(w(31), f(31), w(31), f(31), w(31), f(31)))?.resolve(testResources))
        assertEquals("El rol necesita al menos 2 tramos", ShiftConfigRules.cycleProblem(listOf(w(8)))?.resolve(testResources))
        assertEquals("El rol admite como máximo 6 tramos", ShiftConfigRules.cycleProblem(List(7) { if (it == 0) f(1) else w(1) })?.resolve(testResources))
        assertEquals("El rol necesita al menos un tramo libre", ShiftConfigRules.cycleProblem(listOf(w(2), w(2)))?.resolve(testResources))
        assertEquals("El rol necesita al menos un tramo de trabajo", ShiftConfigRules.cycleProblem(listOf(f(2), f(2)))?.resolve(testResources))
        assertEquals("Cada tramo debe durar entre 1 y 31 días", ShiftConfigRules.cycleProblem(listOf(w(32), f(2)))?.resolve(testResources))
    }

    @Test fun `validation normalizes names, hours and dates`() {
        val saved = ShiftConfigRules.validatePattern(ShiftPattern(listOf(
            ShiftSegment(2, true, "  Noche ", 2, " 19:00–07:00 "), ShiftSegment(4, false, "   ")
        ), " 2026-12-01 ", 1))
        assertEquals(ShiftPattern(listOf(ShiftSegment(2, true, "Noche", 2, "19:00–07:00"), ShiftSegment(4, false)),
            "2026-12-01", 1), saved)
        assertThrows(IllegalArgumentException::class.java) {
            ShiftConfigRules.validatePattern(ShiftPattern(listOf(ShiftSegment(2, true, color = 6), f(2)), "2026-12-01"))
        }
        assertThrows(IllegalArgumentException::class.java) {
            ShiftConfigRules.validatePattern(ShiftPattern(listOf(ShiftSegment(2, true, hours = "de día"), f(2)), "2026-12-01"))
        }
    }
}
