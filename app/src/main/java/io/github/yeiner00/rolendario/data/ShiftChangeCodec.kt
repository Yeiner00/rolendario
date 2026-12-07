package io.github.yeiner00.rolendario.data

import io.github.yeiner00.rolendario.data.entity.ReferenceType
import io.github.yeiner00.rolendario.data.entity.ShiftChange
import io.github.yeiner00.rolendario.data.entity.ShiftPattern
import io.github.yeiner00.rolendario.data.entity.ShiftSegment
import org.json.JSONArray
import org.json.JSONObject

/**
 * El mismo formato en Room y la instantánea de arranque/restauración.
 *
 * Un patrón se guarda como `{"segments":[{"days":8,"work":true},…],"referenceDate":…,"anchor":0}`;
 * `name`, `color` y `hours` solo aparecen cuando el tramo los tiene. La lectura también acepta el
 * formato anterior a los tramos (`workDays`, `freeDays`, `referenceDate`, `referenceType`), que se
 * convierte en un ciclo de dos tramos sin perder nada.
 */
object ShiftChangeCodec {
    fun encode(changes: List<ShiftChange>): String = JSONArray().apply {
        changes.forEach { change ->
            put(JSONObject().apply {
                put("effectiveFrom", change.effectiveFrom)
                put("pattern", patternJson(change.pattern))
            })
        }
    }.toString()

    fun decode(value: String): List<ShiftChange> {
        val array = JSONArray(value)
        val changes = List(array.length()) { index ->
            val entry = array.getJSONObject(index)
            ShiftChange(
                requireNotNull(ShiftConfigRules.parseReferenceDate(entry.getString("effectiveFrom"))).toString(),
                readPattern(entry.getJSONObject("pattern"), strict = true)
            )
        }
        require(changes.zipWithNext().all { (before, after) ->
            java.time.LocalDate.parse(before.effectiveFrom) < java.time.LocalDate.parse(after.effectiveFrom)
        }) {
            "Las fechas de cambio deben ser únicas y estar ordenadas"
        }
        return changes
    }

    fun encodePattern(pattern: ShiftPattern): String = patternJson(pattern).toString()

    /** Lectura del rol original: como antes, no se valida aquí; el cálculo acota lo inválido. */
    fun decodePattern(value: String): ShiftPattern = readPattern(JSONObject(value), strict = false)

    private fun patternJson(pattern: ShiftPattern) = JSONObject().apply {
        put("segments", JSONArray().apply {
            pattern.segments.forEach { segment ->
                put(JSONObject().apply {
                    put("days", segment.days)
                    put("work", segment.isWork)
                    segment.name?.let { put("name", it) }
                    segment.color?.let { put("color", it) }
                    segment.hours?.let { put("hours", it) }
                })
            }
        })
        put("referenceDate", pattern.referenceDate)
        put("anchor", pattern.anchorSegment)
    }

    private fun readPattern(json: JSONObject, strict: Boolean): ShiftPattern {
        val segments = json.optJSONArray("segments")
        if (segments == null) {
            // Formato anterior a los tramos: N días de trabajo y M libres.
            val work = json.getInt("workDays")
            val free = json.getInt("freeDays")
            val date = json.getString("referenceDate")
            val rawType = json.getString("referenceType")
            // Como antes de los tramos: un cambio guardado debe ser válido; el rol original se acota al calcular.
            val type = if (strict) ReferenceType.valueOf(rawType) else ShiftConfigRules.parseReferenceType(rawType)
            val anchor = if (strict) ShiftConfigRules.validatePattern(work, free, date) else date
            return ShiftPattern(work, free, anchor, type)
        }
        val pattern = ShiftPattern(
            List(segments.length()) { index ->
                val segment = segments.getJSONObject(index)
                ShiftSegment(
                    days = segment.getInt("days"),
                    isWork = segment.getBoolean("work"),
                    name = segment.optStringOrNull("name"),
                    color = if (segment.has("color") && !segment.isNull("color")) segment.getInt("color") else null,
                    hours = segment.optStringOrNull("hours")
                )
            },
            json.getString("referenceDate"),
            json.optInt("anchor", 0)
        )
        return if (strict) ShiftConfigRules.validatePattern(pattern) else pattern
    }

    private fun JSONObject.optStringOrNull(key: String): String? =
        if (has(key) && !isNull(key)) getString(key) else null
}
