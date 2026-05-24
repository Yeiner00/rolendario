package com.example.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "user_events")
data class UserEvent(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val description: String,
    val date: String,            // Format: YYYY-MM-DD
    val time: String = "",        // Format: HH:MM, empty if none
    val reminderMinutes: Int = -1 // -1 = None, 0 = At time of event, 10, 30, 60, 1440 (1 day), 2880 (2 days)
)
