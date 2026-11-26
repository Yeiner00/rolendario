package io.github.yeiner00.rolendario.data.entity

import androidx.room.Entity
import androidx.room.ColumnInfo
import androidx.room.PrimaryKey

@Entity(tableName = "shift_config")
data class ShiftConfig(
    @PrimaryKey val id: Int = 1, // We only ever keep one row of configuration
    val workDays: Int = 8,
    val freeDays: Int = 8,
    val referenceDate: String = "2026-05-19", // Format: YYYY-MM-DD
    val referenceType: ReferenceType = ReferenceType.WORK,
    val workLabel: String = "Trabajo",
    val freeLabel: String = "Libre",
    @ColumnInfo(defaultValue = "'[]'")
    val changes: List<ShiftChange> = emptyList()
) {
    companion object {
        val DEFAULT = ShiftConfig()
    }
}

enum class ReferenceType { WORK, FREE }
