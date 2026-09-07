package com.example.data.repository

import com.example.data.dao.ShiftConfigDao
import com.example.data.entity.ShiftConfig
import kotlinx.coroutines.flow.Flow

class ShiftRepository(
    private val shiftConfigDao: ShiftConfigDao
) {
    val shiftConfig: Flow<ShiftConfig?> = shiftConfigDao.getShiftConfig()

    suspend fun saveShiftConfig(config: ShiftConfig) {
        shiftConfigDao.insertOrUpdate(config)
    }

    suspend fun checkAndPrepopulate() {
        // Prepopulate ShiftConfig
        val currentConfig = shiftConfigDao.getShiftConfigSuspended()
        if (currentConfig == null) {
            shiftConfigDao.insertOrUpdate(ShiftConfig())
        }
    }
}
