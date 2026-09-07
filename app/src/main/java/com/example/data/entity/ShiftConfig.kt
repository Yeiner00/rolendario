package com.example.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "shift_config")
data class ShiftConfig(
    @PrimaryKey val id: Int = 1, // We only ever keep one row of configuration
    val workDays: Int = 8,
    val freeDays: Int = 8,
    val referenceDate: String = "2026-05-19", // Format: YYYY-MM-DD
    val referenceType: ReferenceType = ReferenceType.WORK,
    val workColorArgb: Int = 0xFF1B5E20.toInt(), // Deep Green theme
    val freeColorArgb: Int = 0xFFFFAB91.toInt(), // Soft coral/orange
    val workLabel: String = "Trabajo",
    val freeLabel: String = "Libre"
) {
    companion object {
        val DEFAULT = ShiftConfig()
    }
}

enum class ReferenceType { WORK, FREE }
