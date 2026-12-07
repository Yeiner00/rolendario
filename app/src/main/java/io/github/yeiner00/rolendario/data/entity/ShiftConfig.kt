package io.github.yeiner00.rolendario.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Ignore
import androidx.room.PrimaryKey

@Entity(tableName = "shift_config")
data class ShiftConfig(
    @PrimaryKey val id: Int = 1, // We only ever keep one row of configuration
    /** El rol original, que también cubre las fechas anteriores a su ancla. */
    val base: ShiftPattern = ShiftPattern(8, 8, "2026-05-19", ReferenceType.WORK),
    /** Nombre de los tramos de trabajo sin nombre propio. */
    val workLabel: String = "Trabajo",
    /** Nombre de los tramos libres sin nombre propio. */
    val freeLabel: String = "Libre",
    @ColumnInfo(defaultValue = "'[]'")
    val changes: List<ShiftChange> = emptyList()
) {
    /** Configuración con un rol original de dos tramos (trabajo y libres). */
    @Ignore
    constructor(
        workDays: Int,
        freeDays: Int,
        referenceDate: String = "2026-05-19",
        referenceType: ReferenceType = ReferenceType.WORK,
        workLabel: String = "Trabajo",
        freeLabel: String = "Libre",
        changes: List<ShiftChange> = emptyList(),
        id: Int = 1
    ) : this(id, ShiftPattern(workDays, freeDays, referenceDate, referenceType), workLabel, freeLabel, changes)

    val workDays: Int get() = base.workDays
    val freeDays: Int get() = base.freeDays
    val referenceDate: String get() = base.referenceDate
    val referenceType: ReferenceType get() = base.referenceType

    /** Nombre que el calendario muestra para un tramo. */
    fun nameOf(segment: ShiftSegment): String =
        segment.name ?: if (segment.isWork) workLabel else freeLabel

    companion object {
        val DEFAULT = ShiftConfig()
    }
}

enum class ReferenceType { WORK, FREE }
