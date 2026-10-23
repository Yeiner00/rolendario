package com.example.data.entity

import com.example.data.ShiftConfigRules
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

/**
 * Una fecha de inicio registra un cambio; sin ella se corrige el segmento elegido.
 * En ambos casos se conservan los demás segmentos, incluidos los cambios futuros.
 */
fun ShiftConfig.withSavedPattern(
    pattern: ShiftPattern,
    effectiveFrom: String? = null,
    editingFrom: String? = null
): ShiftConfig {
    val validated = pattern.copy(referenceDate = ShiftConfigRules.validatePattern(
        pattern.workDays, pattern.freeDays, pattern.referenceDate
    ))
    if (effectiveFrom != null) {
        val start = requireNotNull(ShiftConfigRules.parseReferenceDate(effectiveFrom)) {
            "Fecha de inicio inválida"
        }.toString()
        return copy(changes = (changes.filterNot { it.effectiveFrom == start } +
            ShiftChange(start, validated)).sortedBy { LocalDate.parse(it.effectiveFrom) })
    }
    if (editingFrom != null) {
        val start = requireNotNull(ShiftConfigRules.parseReferenceDate(editingFrom)) {
            "Fecha de inicio inválida"
        }.toString()
        require(changes.any { it.effectiveFrom == start }) { "El cambio de rol ya no existe" }
        return copy(changes = changes.map { change ->
            if (change.effectiveFrom == start) change.copy(pattern = validated) else change
        })
    }
    return copy(
        workDays = validated.workDays,
        freeDays = validated.freeDays,
        referenceDate = validated.referenceDate,
        referenceType = validated.referenceType
    )
}
