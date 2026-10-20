package com.example.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.entity.DayNote
import kotlinx.coroutines.flow.Flow

@Dao
interface DayNoteDao {
    @Query("SELECT * FROM day_notes WHERE date = :date ORDER BY rowid")
    fun observeDate(date: String): Flow<List<DayNote>>

    @Query("SELECT DISTINCT date FROM day_notes")
    fun observeDates(): Flow<List<String>>

    @Query("SELECT * FROM day_notes WHERE id = :id")
    suspend fun find(id: String): DayNote?

    @Query("SELECT * FROM day_notes WHERE reminderTime IS NOT NULL AND delivered = 0")
    suspend fun pendingReminders(): List<DayNote>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(note: DayNote)

    @Query("DELETE FROM day_notes WHERE id = :id AND date = :date")
    suspend fun delete(id: String, date: String)

    @Query("UPDATE day_notes SET delivered = 1 WHERE id = :id AND reminderToken = :token AND delivered = 0")
    suspend fun markDelivered(id: String, token: String): Int
}
