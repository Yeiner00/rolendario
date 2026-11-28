package io.github.yeiner00.rolendario.data.entity

import io.github.yeiner00.rolendario.data.ShiftConfigRules
import java.time.LocalDate

fun ShiftConfig.patternAt(date: LocalDate): ShiftPattern =
    changeAt(date)?.pattern ?: ShiftPattern(workDays, freeDays, referenceDate, referenceType)

/** null identifica el rol original, que también cubre las fechas anteriores a su ancla. */
fun ShiftConfig.changeStartAt(date: LocalDate): String? = changeAt(date)?.effectiveFrom

private fun ShiftConfig.changeAt(date: LocalDate): ShiftChange? {
    var selected: ShiftChange? = null
    var selectedDate: LocalDate? = null
    for (change in changes) {
        val start = ShiftConfigRules.parseReferenceDate(change.effectiveFrom) ?: continue
        if (start <= date && (selectedDate == null || start >= selectedDate)) {
            selected = change
            selectedDate = start
        }
    }
    return selected
}

/** Quita un cambio guardado: el rol anterior sigue vigente hasta el siguiente cambio. */
fun ShiftConfig.withoutChange(effectiveFrom: String): ShiftConfig {
    val target = ShiftConfigRules.parseReferenceDate(effectiveFrom)
    return copy(changes = changes.filterNot { ShiftConfigRules.parseReferenceDate(it.effectiveFrom) == target })
}

/**
 * Con fecha se sustituye el calendario desde ese día, conservando solo el historial anterior.
 * Sin fecha se configura un único rol para todo el calendario.
 */
fun ShiftConfig.withSavedPattern(
    pattern: ShiftPattern,
    effectiveFrom: String? = null
): ShiftConfig {
    val validated = pattern.copy(referenceDate = ShiftConfigRules.validatePattern(
        pattern.workDays, pattern.freeDays, pattern.referenceDate
    ))
    if (effectiveFrom != null) {
        val start = requireNotNull(ShiftConfigRules.parseReferenceDate(effectiveFrom)) {
            "Fecha de inicio inválida"
        }
        return copy(changes = (changes.filter { LocalDate.parse(it.effectiveFrom) < start } +
            ShiftChange(start.toString(), validated)).sortedBy { LocalDate.parse(it.effectiveFrom) })
    }
    return copy(
        workDays = validated.workDays,
        freeDays = validated.freeDays,
        referenceDate = validated.referenceDate,
        referenceType = validated.referenceType,
        changes = emptyList()
    )
}
