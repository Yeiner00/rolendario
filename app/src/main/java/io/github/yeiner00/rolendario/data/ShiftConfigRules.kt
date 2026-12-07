package io.github.yeiner00.rolendario.data

import io.github.yeiner00.rolendario.data.entity.GuardHours
import io.github.yeiner00.rolendario.data.entity.ReferenceType
import io.github.yeiner00.rolendario.data.entity.ShiftConfig
import io.github.yeiner00.rolendario.data.entity.ShiftPattern
import io.github.yeiner00.rolendario.data.entity.ShiftSegment
import java.time.LocalDate
import java.time.format.DateTimeParseException

/** Reglas comunes de entrada; la lectura legacy no modifica la fila almacenada. */
internal object ShiftConfigRules {
    const val MIN_DAYS = 1
    const val MAX_DAYS = 31
    const val MIN_SEGMENTS = 2
    const val MAX_SEGMENTS = 6
    /** Colores de la paleta de estados de cada tema: trabajo, libre y cuatro adicionales. */
    const val PALETTE_SIZE = 6
    /** El ciclo más largo posible: todos los tramos con el máximo de días. */
    const val MAX_CYCLE_DAYS = MAX_SEGMENTS * MAX_DAYS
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

    /** Primer problema del ciclo, en palabras para la persona, o null si se puede guardar. */
    fun cycleProblem(segments: List<ShiftSegment>): String? = when {
        segments.size < MIN_SEGMENTS -> "El rol necesita al menos $MIN_SEGMENTS tramos"
        segments.size > MAX_SEGMENTS -> "El rol admite como máximo $MAX_SEGMENTS tramos"
        segments.none { it.isWork } -> "El rol necesita al menos un tramo de trabajo"
        segments.none { !it.isWork } -> "El rol necesita al menos un tramo libre"
        segments.any { it.days !in dayRange } -> "Cada tramo debe durar entre $MIN_DAYS y $MAX_DAYS días"
        else -> null
    }

    /**
     * Devuelve el patrón listo para guardar: fecha canónica, nombres sin espacios sobrantes (vacío
     * = etiqueta del calendario) y horario normalizado. Lanza [IllegalArgumentException] si no vale.
     */
    fun validatePattern(pattern: ShiftPattern): ShiftPattern {
        cycleProblem(pattern.segments)?.let { throw IllegalArgumentException(it) }
        require(pattern.anchorSegment in pattern.segments.indices) { "Tramo de referencia inválido" }
        val date = requireNotNull(parseReferenceDate(pattern.referenceDate)) { "Fecha de referencia inválida" }
        val segments = pattern.segments.map { segment ->
            require(segment.color == null || segment.color in 0 until PALETTE_SIZE) { "Color de tramo inválido" }
            val hours = segment.hours?.trim()?.ifEmpty { null }?.let {
                requireNotNull(GuardHours.parse(it)) { "Horario de tramo inválido" }.text
            }
            segment.copy(name = segment.name?.trim()?.ifEmpty { null }, hours = hours)
        }
        return ShiftPattern(segments, date.toString(), pattern.anchorSegment)
    }

    /** Lectura tolerante de datos guardados: nunca lanza; el cálculo acota lo que no sea válido. */
    fun isUsableCycle(segments: List<ShiftSegment>): Boolean =
        segments.size in 1..MAX_SEGMENTS && segments.any { it.isWork } && segments.any { !it.isWork }
}
