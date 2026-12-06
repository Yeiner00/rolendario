package io.github.yeiner00.rolendario.data.entity

import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GuardScheduleTest {
    private fun hours(text: String) = GuardHours.parse(text)!!

    @Test fun `default hours touch at midnight without overlapping`() {
        assertNull(GuardSchedule.DEFAULT.problem)
        assertEquals("13:00–00:00", GuardSchedule.DEFAULT.day.text)
        assertEquals("00:00–11:00", GuardSchedule.DEFAULT.night.text)
    }

    @Test fun `overlap is detected also across midnight`() {
        assertTrue(hours("13:00–01:00").overlaps(hours("00:00–11:00")))
        assertTrue(hours("10:00–14:00").overlaps(hours("00:00–11:00")))
        assertTrue(hours("22:00–06:00").overlaps(hours("05:00–08:00")))
        assertFalse(hours("11:00–23:00").overlaps(hours("23:00–11:00")))
        assertNotNull(GuardSchedule(hours("13:00–01:00"), hours("00:00–11:00")).problem)
    }

    @Test fun `a guard must last some time`() {
        val same = GuardHours(LocalTime.of(8, 0), LocalTime.of(8, 0))
        assertNotNull(GuardSchedule(day = same).problem)
        assertNotNull(GuardSchedule(night = same).problem)
    }

    @Test fun `hours round trip through their text`() {
        assertEquals(hours("07:30–19:45"), GuardHours.parse(hours("07:30–19:45").text))
        assertNull(GuardHours.parse("mañana"))
    }
}
