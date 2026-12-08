package io.github.yeiner00.rolendario.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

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
    companion object {
        /** La guardia de oficial tal como era antes del catálogo, con el horario dado. */
        fun guard(shift: GuardShift, hours: String = shift.hours) =
            Mark(shift.name, shift.label, shift.icon, color = shift.color, hours = hours, position = shift.ordinal)
    }
}
