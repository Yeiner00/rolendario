package io.github.yeiner00.rolendario.data.dao

import androidx.room.Dao
import androidx.room.Upsert
import androidx.room.Query
import io.github.yeiner00.rolendario.data.entity.DayNote
import io.github.yeiner00.rolendario.data.entity.DatedDayNoteCounts
import kotlinx.coroutines.flow.Flow

@Dao
interface DayNoteDao {
    @Query("SELECT * FROM day_notes WHERE date >= :start AND date <= :endInclusive ORDER BY date, rowid")
    fun observeWindow(start: String, endInclusive: String): Flow<List<DayNote>>

    /** Recordatorios anuales: se proyectan sobre cada año a partir de su fecha. */
    @Query("SELECT * FROM day_notes WHERE repeatYearly = 1 AND reminderTime IS NOT NULL ORDER BY date, rowid")
    fun observeYearly(): Flow<List<DayNote>>

    /** Todos los apuntes, para la lista de Apuntes del menú. */
    @Query("SELECT * FROM day_notes ORDER BY date, rowid")
    fun observeAll(): Flow<List<DayNote>>

    @Query("""
        SELECT date,
            SUM(CASE WHEN reminderTime IS NULL AND guard IS NULL THEN 1 ELSE 0 END) AS notes,
            SUM(CASE WHEN reminderTime IS NOT NULL THEN 1 ELSE 0 END) AS reminders,
            GROUP_CONCAT(guard, char(31)) AS marks
        FROM day_notes GROUP BY date
    """)
    fun observeCalendarCounts(): Flow<List<DatedDayNoteCounts>>

    @Query("SELECT * FROM day_notes WHERE id = :id")
    suspend fun find(id: String): DayNote?

    /** Las marcas registradas en el día, en el orden en que se anotaron. */
    @Query("SELECT * FROM day_notes WHERE date = :date AND guard IS NOT NULL ORDER BY rowid")
    suspend fun findMarks(date: String): List<DayNote>

    /** El registro de esa marca en el día, si ya hay: cada marca va a lo sumo una vez por día. */
    @Query("SELECT * FROM day_notes WHERE date = :date AND guard = :markId ORDER BY rowid LIMIT 1")
    suspend fun findMark(date: String, markId: String): DayNote?

    @Query("SELECT * FROM day_notes WHERE reminderTime IS NOT NULL AND delivered = 0")
    suspend fun pendingReminders(): List<DayNote>

    @Upsert
    suspend fun save(note: DayNote)

    @Query("DELETE FROM day_notes WHERE id = :id AND date = :date")
    suspend fun delete(id: String, date: String)

    @Query("UPDATE day_notes SET delivered = 1 WHERE id = :id AND reminderToken = :token AND delivered = 0")
    suspend fun markDelivered(id: String, token: String): Int

    @Query("UPDATE day_notes SET deliveredOccurrence = :occurrence WHERE id = :id AND reminderToken = :token")
    suspend fun markOccurrenceDelivered(id: String, token: String, occurrence: String): Int
}
