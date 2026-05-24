package com.example.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.entity.UserEvent
import kotlinx.coroutines.flow.Flow

@Dao
interface UserEventDao {
    @Query("SELECT * FROM user_events ORDER BY date ASC, time ASC")
    fun getAllEvents(): Flow<List<UserEvent>>

    @Query("SELECT * FROM user_events WHERE date = :date ORDER BY time ASC")
    fun getEventsForDate(date: String): Flow<List<UserEvent>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEvent(event: UserEvent): Long

    @Delete
    suspend fun deleteEvent(event: UserEvent)

    @Query("SELECT * FROM user_events WHERE id = :id LIMIT 1")
    suspend fun getEventById(id: Int): UserEvent?
}
