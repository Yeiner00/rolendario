package com.example.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.entity.ShiftConfig
import kotlinx.coroutines.flow.Flow

@Dao
interface ShiftConfigDao {
    @Query("SELECT * FROM shift_config WHERE id = 1 LIMIT 1")
    fun getShiftConfig(): Flow<ShiftConfig?>

    @Query("SELECT * FROM shift_config WHERE id = 1 LIMIT 1")
    suspend fun getShiftConfigSuspended(): ShiftConfig?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdate(config: ShiftConfig)
}
