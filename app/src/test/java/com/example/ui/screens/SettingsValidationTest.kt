package com.example.ui.screens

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

    @Test fun `reference type accepts WORK and FREE`() {
        assertNull(validateReferenceType("WORK"))
        assertNull(validateReferenceType("FREE"))
    }

    @Test fun `reference type rejects others`() {
        assertNotNull(validateReferenceType(""))
        assertNotNull(validateReferenceType("work"))
        assertNotNull(validateReferenceType("BOTH"))
    }
}
