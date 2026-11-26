package io.github.yeiner00.rolendario.data.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "day_notes", indices = [Index(value = ["date"])])
data class DayNote(
    @PrimaryKey val id: String,
    val date: String,
    val text: String,
    val reminderTime: String? = null,
    val reminderToken: String? = null,
    val delivered: Boolean = false
)
