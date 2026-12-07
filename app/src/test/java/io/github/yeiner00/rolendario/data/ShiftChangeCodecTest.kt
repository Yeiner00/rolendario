package io.github.yeiner00.rolendario.data

import io.github.yeiner00.rolendario.data.database.Converters
import io.github.yeiner00.rolendario.data.entity.ReferenceType
import io.github.yeiner00.rolendario.data.entity.ShiftChange
import io.github.yeiner00.rolendario.data.entity.ShiftPattern
import io.github.yeiner00.rolendario.data.entity.ShiftSegment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ShiftChangeCodecTest {
    private val dayNight = ShiftPattern(listOf(
        ShiftSegment(2, true, "Día", 0, "07:00–19:00"),
        ShiftSegment(2, true, "Noche", 2, "19:00–07:00"),
        ShiftSegment(4, false)
    ), "2026-12-01", 1)

    @Test fun `room converter round-trips and tolerates bogus`() {
        val converters = Converters()
        for (type in ReferenceType.entries) {
            val pattern = ShiftPattern(6, 4, "2026-01-05", type)
            assertEquals(pattern, converters.toPattern(converters.fromPattern(pattern)))
        }
        assertEquals(dayNight, converters.toPattern(converters.fromPattern(dayNight)))
        // Instantáneas anteriores a los tramos: el tipo desconocido sigue leyéndose como trabajo.
        assertEquals(ReferenceType.WORK, converters.toPattern(
            """{"workDays":6,"freeDays":4,"referenceDate":"2026-01-05","referenceType":"bogus"}""").referenceType)
        assertEquals(ShiftPattern(6, 4, "2026-01-05", ReferenceType.FREE), converters.toPattern(
            """{"workDays":6,"freeDays":4,"referenceDate":"2026-01-05","referenceType":"FREE"}"""))
    }

    @Test fun `history written before segments decodes into two segment roles`() {
        val legacy = """[{"effectiveFrom":"2026-07-15","pattern":{"workDays":8,"freeDays":8,"referenceDate":"2026-07-15",""" +
            """"referenceType":"WORK"}},{"effectiveFrom":"2027-01-04","pattern":{"workDays":6,"freeDays":4,""" +
            """"referenceDate":"2027-01-06","referenceType":"FREE"}}]"""
        val changes = ShiftChangeCodec.decode(legacy)
        assertEquals(listOf(
            ShiftChange("2026-07-15", ShiftPattern(8, 8, "2026-07-15", ReferenceType.WORK)),
            ShiftChange("2027-01-04", ShiftPattern(6, 4, "2027-01-06", ReferenceType.FREE))
        ), changes)
        assertEquals(changes, ShiftChangeCodec.decode(ShiftChangeCodec.encode(changes)))
    }

    @Test fun `segments keep name, color and hours only when they have them`() {
        val changes = listOf(ShiftChange("2026-12-01", dayNight))
        val encoded = ShiftChangeCodec.encode(changes)
        assertEquals(changes, ShiftChangeCodec.decode(encoded))
        val rest = org.json.JSONArray(encoded).getJSONObject(0).getJSONObject("pattern").getJSONArray("segments").getJSONObject(2)
        assertEquals(setOf("days", "work"), rest.keys().asSequence().toSet())
        assertNull(ShiftChangeCodec.decode(encoded).single().pattern.segments[2].name)
    }

    @Test fun `saved changes are still validated when read`() {
        fun change(pattern: String) = """[{"effectiveFrom":"2026-12-01","pattern":$pattern}]"""
        val tooMany = (1..7).joinToString(",", "[", "]") { """{"days":1,"work":${it % 2 == 0}}""" }
        for (bad in listOf(
            """{"segments":$tooMany,"referenceDate":"2026-12-01","anchor":0}""",
            """{"segments":[{"days":2,"work":true},{"days":2,"work":true}],"referenceDate":"2026-12-01","anchor":0}""",
            """{"segments":[{"days":2,"work":true},{"days":0,"work":false}],"referenceDate":"2026-12-01","anchor":0}""",
            """{"segments":[{"days":2,"work":true},{"days":2,"work":false}],"referenceDate":"2026-12-01","anchor":2}""",
            """{"segments":[{"days":2,"work":true},{"days":2,"work":false}],"referenceDate":"2026-02-30","anchor":0}""",
            """{"workDays":0,"freeDays":4,"referenceDate":"2026-01-05","referenceType":"WORK"}""",
            """{"workDays":6,"freeDays":4,"referenceDate":"2026-01-05","referenceType":"bogus"}"""
        )) {
            assertThrows(bad, Exception::class.java) { ShiftChangeCodec.decode(change(bad)) }
        }
    }
}
