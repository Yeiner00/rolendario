package io.github.yeiner00.rolendario.ui.screens

import io.github.yeiner00.rolendario.data.database.Converters
import io.github.yeiner00.rolendario.data.entity.ReferenceType
import io.github.yeiner00.rolendario.data.ShiftConfigRules.parseReferenceType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class SettingsValidationTest {

    @Test fun `day count accepts 1 to 31`() {
        for (v in 1..31) {
            assertNull("expected valid for $v", validateDayCount(v.toString(), "Días trabajados"))
        }
    }

    @Test fun `day count rejects zero negatives over 31 non numeric empty`() {
        assertNotNull(validateDayCount("0", "Días trabajados"))
        assertNotNull(validateDayCount("-1", "Días trabajados"))
        assertNotNull(validateDayCount("abc", "Días trabajados"))
        assertNotNull(validateDayCount("", "Días trabajados"))
        assertNotNull(validateDayCount("32", "Días trabajados"))
        assertNotNull(validateDayCount("100", "Días trabajados"))
    }

    @Test fun `reference date accepts iso date`() {
        assertNull(validateReferenceDate("2026-05-19"))
    }

    @Test fun `reference date rejects empty wrong format invalid month`() {
        assertNotNull(validateReferenceDate(""))
        assertNotNull(validateReferenceDate("19-05-2026"))
        assertNotNull(validateReferenceDate("2026-13-01"))
    }

    @Test fun `reference type parsing accepts WORK and FREE tolerantly`() {
        assertEquals(ReferenceType.WORK, parseReferenceType("WORK"))
        assertEquals(ReferenceType.FREE, parseReferenceType("FREE"))
    }

    @Test fun `reference type parsing falls back to WORK on bogus legacy prefs`() {
        assertEquals(ReferenceType.WORK, parseReferenceType(""))
        assertEquals(ReferenceType.WORK, parseReferenceType("work"))
        assertEquals(ReferenceType.WORK, parseReferenceType("BOTH"))
        assertEquals(ReferenceType.WORK, parseReferenceType("bogus"))
        assertEquals(ReferenceType.WORK, parseReferenceType(null))
    }

    @Test fun `room converter round-trips and tolerates bogus`() {
        val converters = Converters()
        assertEquals("WORK", converters.fromRef(ReferenceType.WORK))
        assertEquals("FREE", converters.fromRef(ReferenceType.FREE))
        assertEquals(ReferenceType.FREE, converters.toRef("FREE"))
        assertEquals(ReferenceType.WORK, converters.toRef("bogus"))
        assertEquals(ReferenceType.WORK, converters.toRef(null))
    }

    @Test fun `next work start preserves every supported regular cycle and legacy anchor`() {
        val today = java.time.LocalDate.of(2026, 10, 20)
        for (work in 1..31) for (free in 1..31) for (type in ReferenceType.entries) {
            for (offset in listOf(-800, -1, 0, 1, 800)) {
                val original = io.github.yeiner00.rolendario.data.entity.ShiftConfig(workDays = work, freeDays = free,
                    referenceDate = today.plusDays(offset.toLong()).toString(), referenceType = type)
                val start = nextWorkStart(original, today)
                org.junit.Assert.assertFalse(start.isBefore(today))
                org.junit.Assert.assertTrue(start.isBefore(today.plusDays((work + free).toLong())))
                val simplified = original.copy(referenceDate = start.toString(), referenceType = ReferenceType.WORK)
                for (delta in -65..65) {
                    val date = today.plusDays(delta.toLong())
                    assertEquals("$work/$free $type $offset $delta",
                        io.github.yeiner00.rolendario.utils.ShiftCalculator.isWorkDay(date, original),
                        io.github.yeiner00.rolendario.utils.ShiftCalculator.isWorkDay(date, simplified))
                }
                org.junit.Assert.assertTrue(io.github.yeiner00.rolendario.utils.ShiftCalculator.isWorkDay(start, simplified))
                org.junit.Assert.assertFalse(io.github.yeiner00.rolendario.utils.ShiftCalculator.isWorkDay(start.minusDays(1), simplified))
            }
        }
    }
}
