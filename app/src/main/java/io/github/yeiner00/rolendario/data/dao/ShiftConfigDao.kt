package io.github.yeiner00.rolendario.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import io.github.yeiner00.rolendario.data.entity.ShiftChange
import io.github.yeiner00.rolendario.data.entity.ShiftConfig
import io.github.yeiner00.rolendario.data.entity.ShiftPattern
import io.github.yeiner00.rolendario.data.entity.withSavedPattern
import io.github.yeiner00.rolendario.data.entity.withoutChange
import kotlinx.coroutines.flow.Flow

@Dao
interface ShiftConfigDao {
    @Query("SELECT * FROM shift_config WHERE id = 1 LIMIT 1")
    fun getShiftConfig(): Flow<ShiftConfig?>

    @Query("SELECT * FROM shift_config WHERE id = 1 LIMIT 1")
    suspend fun getShiftConfigSuspended(): ShiftConfig?

    // Una inicialización tardía nunca reemplaza una configuración ya guardada.
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfAbsent(config: ShiftConfig)

    @Query("UPDATE shift_config SET base = :base, changes = :changes WHERE id = 1")
    suspend fun updateTimeline(base: ShiftPattern, changes: List<ShiftChange>)

    @Query("UPDATE shift_config SET workLabel = :workLabel, freeLabel = :freeLabel WHERE id = 1")
    suspend fun updateLabels(workLabel: String, freeLabel: String)

    /** Sin fecha reemplaza todo el calendario; con fecha, desde ese día (ver [withSavedPattern]). */
    @Transaction
    suspend fun savePattern(pattern: ShiftPattern, effectiveFrom: String?): ShiftConfig {
        insertIfAbsent(ShiftConfig.DEFAULT)
        val saved = checkNotNull(getShiftConfigSuspended()).withSavedPattern(pattern, effectiveFrom)
        updateTimeline(saved.base, saved.changes)
        return checkNotNull(getShiftConfigSuspended())
    }

    @Transaction
    suspend fun deleteChange(effectiveFrom: String): ShiftConfig {
        insertIfAbsent(ShiftConfig.DEFAULT)
        val saved = checkNotNull(getShiftConfigSuspended()).withoutChange(effectiveFrom)
        updateTimeline(saved.base, saved.changes)
        return checkNotNull(getShiftConfigSuspended())
    }

    @Transaction
    suspend fun saveLabels(workLabel: String, freeLabel: String): ShiftConfig {
        insertIfAbsent(ShiftConfig.DEFAULT)
        updateLabels(workLabel, freeLabel)
        return checkNotNull(getShiftConfigSuspended())
    }
}
