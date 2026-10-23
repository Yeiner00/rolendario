package com.example.data

import com.example.data.entity.ReferenceType
import com.example.data.entity.ShiftChange
import com.example.data.entity.ShiftPattern
import org.json.JSONArray
import org.json.JSONObject

/** El mismo formato en Room y la instantánea de arranque/restauración. */
object ShiftChangeCodec {
    fun encode(changes: List<ShiftChange>): String = JSONArray().apply {
        changes.forEach { change ->
            put(JSONObject().apply {
                put("effectiveFrom", change.effectiveFrom)
                put("pattern", JSONObject().apply {
                    put("workDays", change.pattern.workDays)
                    put("freeDays", change.pattern.freeDays)
                    put("referenceDate", change.pattern.referenceDate)
                    put("referenceType", change.pattern.referenceType.name)
                })
            })
        }
    }.toString()

    fun decode(value: String): List<ShiftChange> {
        val array = JSONArray(value)
        val changes = List(array.length()) { index ->
            val entry = array.getJSONObject(index)
            val pattern = entry.getJSONObject("pattern")
            val work = pattern.getInt("workDays")
            val free = pattern.getInt("freeDays")
            ShiftChange(
                requireNotNull(ShiftConfigRules.parseReferenceDate(entry.getString("effectiveFrom"))).toString(),
                ShiftPattern(work, free,
                    ShiftConfigRules.validatePattern(work, free, pattern.getString("referenceDate")),
                    ReferenceType.valueOf(pattern.getString("referenceType")))
            )
        }
        require(changes.zipWithNext().all { (before, after) ->
            java.time.LocalDate.parse(before.effectiveFrom) < java.time.LocalDate.parse(after.effectiveFrom)
        }) {
            "Las fechas de cambio deben ser únicas y estar ordenadas"
        }
        return changes
    }
}
