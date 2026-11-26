package io.github.yeiner00.rolendario.data.dao

import androidx.room.Dao
import androidx.room.Upsert
import androidx.room.Query
import io.github.yeiner00.rolendario.data.entity.DayNote
import io.github.yeiner00.rolendario.data.entity.DatedDayNoteCounts
import kotlinx.coroutines.flow.Flow

@Dao
interface DayNoteDao {
    @Query("SELECT * FROM day_notes WHERE date = :date ORDER BY rowid")
    fun observeDate(date: String): Flow<List<DayNote>>

    @Query("SELECT * FROM day_notes WHERE date >= :start AND date <= :endInclusive ORDER BY date, rowid")
    fun observeWindow(start: String, endInclusive: String): Flow<List<DayNote>>

    @Query("SELECT DISTINCT date FROM day_notes")
    fun observeDates(): Flow<List<String>>

    @Query("""
        SELECT date,
            SUM(CASE WHEN reminderTime IS NULL THEN 1 ELSE 0 END) AS notes,
            SUM(CASE WHEN reminderTime IS NOT NULL THEN 1 ELSE 0 END) AS reminders
        FROM day_notes GROUP BY date
    """)
    fun observeCalendarCounts(): Flow<List<DatedDayNoteCounts>>

    @Query("SELECT * FROM day_notes WHERE id = :id")
    suspend fun find(id: String): DayNote?

    @Query("SELECT * FROM day_notes WHERE reminderTime IS NOT NULL AND delivered = 0")
    suspend fun pendingReminders(): List<DayNote>

    @Upsert
    suspend fun save(note: DayNote)

    @Query("DELETE FROM day_notes WHERE id = :id AND date = :date")
    suspend fun delete(id: String, date: String)

    @Query("UPDATE day_notes SET delivered = 1 WHERE id = :id AND reminderToken = :token AND delivered = 0")
    suspend fun markDelivered(id: String, token: String): Int
}
