package io.github.yeiner00.rolendario.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID

/**
 * Una marca del catálogo: algo que se anota en un día con nombre, insignia y, si se quiere,
 * horario (la guardia de oficial, horas extra, disponibilidad…). Los registros la nombran por
 * [id] en [DayNote.markId]; cada día lleva cada marca a lo sumo una vez.
 */
@Entity(tableName = "marks")
data class Mark(
    @PrimaryKey val id: String,
    val name: String,
    /** Clave del ícono de la insignia, del juego propio de marcas. */
    val icon: String,
    /** Una o dos letras que se muestran en lugar del ícono; null usa [icon]. */
    val letters: String? = null,
    /** Clave del color en la paleta de insignias, independiente del tema. */
    val color: String,
    /** Horario por defecto de los registros nuevos ([GuardHours.text]); null si no lleva. */
    val hours: String? = null,
    /** Orden en el catálogo; también decide qué insignia se dibuja primero en la celda. */
    val position: Int
) {
    /** Lo que se edita de la marca; el id y la posición no cambian al editar. */
    val draft: MarkDraft get() = MarkDraft(name, icon, letters, color, hours)

    companion object {
        /** La guardia de oficial tal como era antes del catálogo, con el horario dado. */
        fun guard(shift: GuardShift, hours: String = shift.hours) =
            Mark(shift.name, shift.label, shift.icon, color = shift.color, hours = hours, position = shift.ordinal)

        /** Id de una marca nueva: no se repite y no choca con "DAY" ni "NIGHT". */
        fun newId(): String = "m-" + UUID.randomUUID()
    }
}

/**
 * Una marca tal como se arma en el editor, antes de tener id y posición. [letters] null usa
 * [icon]; [hours] null es una marca sin horario por defecto.
 */
data class MarkDraft(
    val name: String,
    val icon: String,
    val letters: String? = null,
    val color: String,
    val hours: String? = null
) {
    /** null si se puede guardar junto a [catalog]; si no, el motivo para mostrar. [editingId] no choca consigo. */
    fun problem(catalog: List<Mark>, editingId: String? = null): String? {
        val trimmed = name.trim()
        val hoursValue = hours?.let(GuardHours::parse)
        return when {
            trimmed.isEmpty() -> "Escribe un nombre."
            trimmed.length > MAX_NAME -> "Usa como mucho $MAX_NAME caracteres."
            catalog.any { it.id != editingId && it.name.trim().equals(trimmed, ignoreCase = true) } ->
                "Ya hay una marca con ese nombre."
            letters != null && letters.trim().length !in 1..MAX_LETTERS -> "Escribe una o dos letras."
            hours != null && hoursValue == null -> "El horario no es válido."
            hoursValue != null && hoursValue.start == hoursValue.end -> "Debe terminar a otra hora."
            else -> null
        }
    }

    fun toMark(id: String, position: Int) =
        Mark(id, name.trim(), icon, letters?.trim(), color, hours, position)

    companion object {
        const val MAX_NAME = 30
        const val MAX_LETTERS = 2
    }
}
