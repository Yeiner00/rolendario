package io.github.yeiner00.rolendario.data.entity

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class ShiftTimelineTest {
    private val original = ShiftConfig.DEFAULT.copyRole(referenceDate = "2026-01-01")
    private val summer = ShiftPattern(8, 8, "2026-07-15", ReferenceType.WORK)
    private val winter = ShiftPattern(3, 2, "2026-12-10", ReferenceType.FREE)

    @Test fun `each date selects its own role with inclusive changes and no year reset`() {
        val config = original.copy(changes = listOf(
            ShiftChange("2026-12-10", winter), ShiftChange("2026-07-15", summer)
        ))
        assertEquals(original.patternAt(LocalDate.of(2025, 1, 1)), config.patternAt(LocalDate.of(2026, 7, 14)))
        assertNull(config.changeStartAt(LocalDate.of(2026, 7, 14)))
        assertEquals(summer, config.patternAt(LocalDate.of(2026, 7, 15)))
        assertEquals("2026-07-15", config.changeStartAt(LocalDate.of(2026, 12, 9)))
        assertEquals(winter, config.patternAt(LocalDate.of(2026, 12, 10)))
        assertEquals(winter, config.patternAt(LocalDate.of(2027, 1, 1)))
    }

    @Test fun `adding a historical change preserves base and labels and replaces later changes`() {
        val later = ShiftChange("2026-12-10", winter)
        val config = original.copy(workLabel = "Guardia", freeLabel = "Descanso", changes = listOf(later))
        val saved = config.withSavedPattern(summer, effectiveFrom = "2026-07-15")
        assertEquals(original.workDays, saved.workDays)
        assertEquals(original.referenceDate, saved.referenceDate)
        assertEquals("Guardia", saved.workLabel)
        assertEquals("Descanso", saved.freeLabel)
        assertEquals(listOf(ShiftChange("2026-07-15", summer)), saved.changes)
    }

    @Test fun `saving at an existing start replaces that change and the following calendar`() {
        val config = original.withSavedPattern(summer, "2026-07-15")
            .withSavedPattern(winter, "2026-12-10")
        val corrected = ShiftPattern(4, 8, "2026-07-15", ReferenceType.WORK)
        val saved = config.withSavedPattern(corrected, "2026-07-15")
        assertEquals(listOf(ShiftChange("2026-07-15", corrected)), saved.changes)
        assertEquals(original.patternAt(LocalDate.of(2026, 7, 14)), saved.patternAt(LocalDate.of(2026, 7, 14)))
    }

    @Test fun `normal configuration replaces the entire timeline`() {
        val config = original.withSavedPattern(summer, "2026-07-15").withSavedPattern(winter, "2026-12-10")
        val corrected = ShiftPattern(5, 3, "2025-12-31", ReferenceType.FREE)
        val saved = config.withSavedPattern(corrected)
        assertEquals(corrected, saved.patternAt(LocalDate.of(2026, 1, 1)))
        assertTrue(saved.changes.isEmpty())
        assertEquals(corrected, saved.patternAt(LocalDate.of(2026, 7, 15)))
    }

    @Test fun `a new later change retains earlier history`() {
        val config = original.withSavedPattern(summer, "2026-07-15").withSavedPattern(winter, "2026-12-10")
        val corrected = summer.copy(referenceDate = "2026-07-19")
        val saved = config.withSavedPattern(corrected, effectiveFrom = "2026-08-01")
        assertEquals("2026-07-15", saved.changes.first().effectiveFrom)
        assertEquals(corrected, saved.patternAt(LocalDate.of(2026, 8, 1)))
        assertEquals(summer, saved.patternAt(LocalDate.of(2026, 7, 15)))
        assertEquals(config.patternAt(LocalDate.of(2026, 7, 14)), saved.patternAt(LocalDate.of(2026, 7, 14)))
        assertEquals(listOf("2026-07-15", "2026-08-01"), saved.changes.map { it.effectiveFrom })
    }

    @Test fun `reference date and effective date are independent and normalized when saved`() {
        val pattern = summer.copy(referenceDate = " 2028-02-29 ")
        val config = original.withSavedPattern(pattern, effectiveFrom = " 2028-02-28 ")
        assertEquals("2028-02-28", config.changes.single().effectiveFrom)
        assertEquals("2028-02-29", config.changes.single().pattern.referenceDate)
        assertEquals(original.patternAt(LocalDate.of(2028, 2, 27)), config.patternAt(LocalDate.of(2028, 2, 27)))
    }

    @Test fun `invalid new patterns fail without resetting history`() {
        val config = original.withSavedPattern(summer, "2026-07-15")
        assertThrows(IllegalArgumentException::class.java) { config.withSavedPattern(ShiftPattern(0, 8, "2026-07-15", ReferenceType.WORK)) }
        assertThrows(IllegalArgumentException::class.java) { config.withSavedPattern(summer.copy(referenceDate = "2026-02-29")) }
        assertThrows(IllegalArgumentException::class.java) { config.withSavedPattern(summer, effectiveFrom = "2026-02-29") }
        assertEquals(listOf(ShiftChange("2026-07-15", summer)), config.changes)
    }
}

class ShiftChangeRemovalTest {
    private val original = ShiftConfig.DEFAULT.copyRole(referenceDate = "2026-01-01", workLabel = "Guardia")
    private val summer = ShiftPattern(8, 8, "2026-07-15", ReferenceType.WORK)
    private val winter = ShiftPattern(3, 2, "2026-12-10", ReferenceType.WORK)

    @Test fun `removing a change extends the previous role until the next change`() {
        val config = original.withSavedPattern(summer, "2026-07-15").withSavedPattern(winter, "2026-12-10")
        val removed = config.withoutChange("2026-07-15")
        assertEquals(listOf(ShiftChange("2026-12-10", winter)), removed.changes)
        assertEquals(original.patternAt(LocalDate.of(2026, 1, 1)), removed.patternAt(LocalDate.of(2026, 8, 1)))
        assertEquals(winter, removed.patternAt(LocalDate.of(2026, 12, 10)))
        assertEquals("Guardia", removed.workLabel)
    }

    @Test fun `removing an unknown date changes nothing`() {
        val config = original.withSavedPattern(summer, "2026-07-15")
        assertEquals(config, config.withoutChange("2026-07-16"))
        assertEquals(config, config.withoutChange("no es fecha"))
    }
}
