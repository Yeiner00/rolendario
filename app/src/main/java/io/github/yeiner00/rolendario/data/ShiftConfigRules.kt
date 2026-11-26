package io.github.yeiner00.rolendario.data

import io.github.yeiner00.rolendario.data.entity.ReferenceType
import io.github.yeiner00.rolendario.data.entity.ShiftConfig
import java.time.LocalDate
import java.time.format.DateTimeParseException

/** Reglas comunes de entrada; la lectura legacy no modifica la fila almacenada. */
internal object ShiftConfigRules {
    const val MIN_DAYS = 1
    const val MAX_DAYS = 31
    val dayRange = MIN_DAYS..MAX_DAYS
    val defaultAnchor: LocalDate = LocalDate.parse(ShiftConfig.DEFAULT.referenceDate)

    fun parseReferenceDate(value: String): LocalDate? = try {
        LocalDate.parse(value.trim())
    } catch (_: DateTimeParseException) {
        null
    }

    fun parseReferenceType(value: String?): ReferenceType =
        ReferenceType.entries.firstOrNull { it.name == value } ?: ShiftConfig.DEFAULT.referenceType

    fun validatePattern(work: Int, free: Int, date: String): String {
        require(work in dayRange && free in dayRange) { "Los días deben estar entre $MIN_DAYS y $MAX_DAYS" }
        return requireNotNull(parseReferenceDate(date)) { "Fecha de referencia inválida" }.toString()
    }
}
