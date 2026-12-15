package io.github.yeiner00.rolendario.data.entity

import io.github.yeiner00.rolendario.data.UiText
import io.github.yeiner00.rolendario.R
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
    val position: Int,
    val defaultAlerts: String? = null
) {
    /** Lo que se edita de la marca; el id y la posición no cambian al editar. */
    val draft: MarkDraft get() = MarkDraft(name, icon, letters, color, hours, defaultAlerts)

    companion object {
        /** La guardia de oficial tal como era antes del catálogo, con el horario y el nombre dados. */
        fun guard(shift: GuardShift, hours: String = shift.hours, name: String = shift.label) =
            Mark(shift.name, name, shift.icon, color = shift.color, hours = hours, position = shift.ordinal)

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
    val hours: String? = null,
    val defaultAlerts: String? = null
) {
    /** null si se puede guardar junto a [catalog]; si no, el motivo para mostrar. [editingId] no choca consigo. */
    fun problem(catalog: List<Mark>, editingId: String? = null): UiText? {
        val trimmed = name.trim()
        val hoursValue = hours?.let(GuardHours::parse)
        return when {
            trimmed.isEmpty() -> UiText(R.string.mark_problem_empty_name)
            trimmed.length > MAX_NAME -> UiText(R.string.mark_problem_long_name, MAX_NAME)
            catalog.any { it.id != editingId && it.name.trim().equals(trimmed, ignoreCase = true) } ->
                UiText(R.string.mark_problem_duplicate)
            letters != null && letters.trim().length !in 1..MAX_LETTERS -> UiText(R.string.mark_problem_letters)
            hours != null && hoursValue == null -> UiText(R.string.mark_problem_invalid_hours)
            hoursValue != null && hoursValue.start == hoursValue.end -> UiText(R.string.mark_problem_same_hours)
            else -> null
        }
    }

    fun toMark(id: String, position: Int) =
        Mark(id, name.trim(), icon, letters?.trim(), color, hours, position, defaultAlerts)

    companion object {
        const val MAX_NAME = 30
        const val MAX_LETTERS = 2
    }
}
