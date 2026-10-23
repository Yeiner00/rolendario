package com.example.data.entity

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class ShiftTimelineTest {
    private val original = ShiftConfig.DEFAULT.copy(referenceDate = "2026-01-01")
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

    @Test fun `adding a historical change preserves the base labels and every later change`() {
        val later = ShiftChange("2026-12-10", winter)
        val config = original.copy(workLabel = "Guardia", freeLabel = "Descanso", changes = listOf(later))
        val saved = config.withSavedPattern(summer, effectiveFrom = "2026-07-15")
        assertEquals(original.workDays, saved.workDays)
        assertEquals(original.referenceDate, saved.referenceDate)
        assertEquals("Guardia", saved.workLabel)
        assertEquals("Descanso", saved.freeLabel)
        assertEquals(listOf(ShiftChange("2026-07-15", summer), later), saved.changes)
    }

    @Test fun `saving at an existing start replaces only that change and keeps timeline order`() {
        val config = original.withSavedPattern(summer, "2026-07-15")
            .withSavedPattern(winter, "2026-12-10")
        val corrected = summer.copy(workDays = 4)
        val saved = config.withSavedPattern(corrected, "2026-07-15")
        assertEquals(listOf(ShiftChange("2026-07-15", corrected), ShiftChange("2026-12-10", winter)), saved.changes)
        assertEquals(original.patternAt(LocalDate.of(2026, 7, 14)), saved.patternAt(LocalDate.of(2026, 7, 14)))
    }

    @Test fun `correcting the original role retains all recorded changes`() {
        val config = original.withSavedPattern(summer, "2026-07-15").withSavedPattern(winter, "2026-12-10")
        val corrected = ShiftPattern(5, 3, "2025-12-31", ReferenceType.FREE)
        val saved = config.withSavedPattern(corrected)
        assertEquals(corrected, saved.patternAt(LocalDate.of(2026, 1, 1)))
        assertEquals(config.changes, saved.changes)
        assertEquals(summer, saved.patternAt(LocalDate.of(2026, 7, 15)))
    }

    @Test fun `correcting one segment keeps its start earlier role and future role`() {
        val config = original.withSavedPattern(summer, "2026-07-15").withSavedPattern(winter, "2026-12-10")
        val corrected = summer.copy(referenceDate = "2026-07-19")
        val saved = config.withSavedPattern(corrected, editingFrom = "2026-07-15")
        assertEquals("2026-07-15", saved.changes.first().effectiveFrom)
        assertEquals(corrected, saved.patternAt(LocalDate.of(2026, 7, 15)))
        assertEquals(config.patternAt(LocalDate.of(2026, 7, 14)), saved.patternAt(LocalDate.of(2026, 7, 14)))
        assertEquals(config.changes.last(), saved.changes.last())
    }

    @Test fun `reference date and effective date are independent and normalized when saved`() {
        val pattern = summer.copy(referenceDate = " 2028-02-29 ")
        val config = original.withSavedPattern(pattern, effectiveFrom = " 2028-02-28 ")
        assertEquals("2028-02-28", config.changes.single().effectiveFrom)
        assertEquals("2028-02-29", config.changes.single().pattern.referenceDate)
        assertEquals(original.patternAt(LocalDate.of(2028, 2, 27)), config.patternAt(LocalDate.of(2028, 2, 27)))
    }

    @Test fun `invalid new patterns and missing edits fail instead of resetting history`() {
        val config = original.withSavedPattern(summer, "2026-07-15")
        assertThrows(IllegalArgumentException::class.java) { config.withSavedPattern(summer.copy(workDays = 0)) }
        assertThrows(IllegalArgumentException::class.java) { config.withSavedPattern(summer.copy(referenceDate = "2026-02-29")) }
        assertThrows(IllegalArgumentException::class.java) { config.withSavedPattern(summer, effectiveFrom = "2026-02-29") }
        assertThrows(IllegalArgumentException::class.java) { config.withSavedPattern(summer, editingFrom = "2026-07-16") }
        assertEquals(listOf(ShiftChange("2026-07-15", summer)), config.changes)
    }
}
