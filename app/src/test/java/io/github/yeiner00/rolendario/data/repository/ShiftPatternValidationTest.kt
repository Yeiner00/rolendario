package io.github.yeiner00.rolendario.data.repository

import io.github.yeiner00.rolendario.data.entity.ReferenceType
import io.github.yeiner00.rolendario.data.entity.ShiftConfig
import io.github.yeiner00.rolendario.ui.viewmodel.ControlledShiftConfigDao
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class ShiftPatternValidationTest {
    @Test fun `invalid day counts are rejected before writing any data`() = runTest {
        val dao = ControlledShiftConfigDao()
        val repository = ShiftRepository(dao)
        for ((work, free) in listOf(0 to 8, 8 to -1, 32 to 8, 8 to Int.MAX_VALUE)) {
            val failure = runCatching { repository.savePattern(work, free, "2026-01-01", ReferenceType.WORK) }.exceptionOrNull()
            assertTrue("Expected validation failure for $work/$free, got $failure", failure is IllegalArgumentException)
            assertEquals(0, dao.writes)
            assertEquals(ShiftConfig.DEFAULT, dao.row.value)
        }
    }

    @Test fun `invalid calendar date is rejected before reaching the DAO`() = runTest {
        val dao = ControlledShiftConfigDao()
        val failure = runCatching {
            ShiftRepository(dao).savePattern(8, 8, "2026-02-30", ReferenceType.WORK)
        }.exceptionOrNull()
        assertTrue(failure is IllegalArgumentException)
        assertEquals(0, dao.writes)
    }

    @Test fun `valid pattern stores its canonical ISO anchor`() = runTest {
        val dao = ControlledShiftConfigDao()
        val saved = ShiftRepository(dao).savePattern(1, 31, " 2028-02-29 ", ReferenceType.FREE)
        assertEquals("2028-02-29", saved.referenceDate)
        assertEquals(1, saved.workDays)
        assertEquals(31, saved.freeDays)
        assertEquals(ReferenceType.FREE, saved.referenceType)
        assertEquals(1, dao.writes)
    }
}
