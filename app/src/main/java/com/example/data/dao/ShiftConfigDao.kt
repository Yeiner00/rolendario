package com.example.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.example.data.entity.ReferenceType
import com.example.data.entity.ShiftConfig
import com.example.data.entity.ShiftChange
import com.example.data.entity.ShiftPattern
import com.example.data.entity.withSavedPattern
import kotlinx.coroutines.flow.Flow

@Dao
interface ShiftConfigDao {
    @Query("SELECT * FROM shift_config WHERE id = 1 LIMIT 1")
    fun getShiftConfig(): Flow<ShiftConfig?>

    @Query("SELECT * FROM shift_config WHERE id = 1 LIMIT 1")
    suspend fun getShiftConfigSuspended(): ShiftConfig?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdate(config: ShiftConfig)

    // Una inicialización tardía nunca reemplaza una configuración ya guardada.
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfAbsent(config: ShiftConfig)

    @Query("UPDATE shift_config SET workDays = :work, freeDays = :free, referenceDate = :date, referenceType = :type WHERE id = 1")
    suspend fun updatePattern(work: Int, free: Int, date: String, type: ReferenceType)

    @Query("UPDATE shift_config SET workDays = :work, freeDays = :free, referenceDate = :date, referenceType = :type, changes = :changes WHERE id = 1")
    suspend fun updateTimeline(work: Int, free: Int, date: String, type: ReferenceType, changes: List<ShiftChange>)

    @Query("UPDATE shift_config SET workLabel = :workLabel, freeLabel = :freeLabel WHERE id = 1")
    suspend fun updateLabels(workLabel: String, freeLabel: String)

    @Transaction
    suspend fun savePattern(work: Int, free: Int, date: String, type: ReferenceType): ShiftConfig {
        insertIfAbsent(ShiftConfig.DEFAULT)
        updatePattern(work, free, date, type)
        return checkNotNull(getShiftConfigSuspended())
    }

    @Transaction
    suspend fun saveTimelinePattern(
        work: Int, free: Int, date: String, type: ReferenceType,
        effectiveFrom: String?, editingFrom: String?
    ): ShiftConfig {
        insertIfAbsent(ShiftConfig.DEFAULT)
        val saved = checkNotNull(getShiftConfigSuspended())
            .withSavedPattern(ShiftPattern(work, free, date, type), effectiveFrom, editingFrom)
        updateTimeline(saved.workDays, saved.freeDays, saved.referenceDate, saved.referenceType, saved.changes)
        return checkNotNull(getShiftConfigSuspended())
    }

    @Transaction
    suspend fun saveLabels(workLabel: String, freeLabel: String): ShiftConfig {
        insertIfAbsent(ShiftConfig.DEFAULT)
        updateLabels(workLabel, freeLabel)
        return checkNotNull(getShiftConfigSuspended())
    }
}
