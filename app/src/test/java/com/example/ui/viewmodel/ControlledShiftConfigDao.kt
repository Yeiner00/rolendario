package com.example.ui.viewmodel

import com.example.data.dao.ShiftConfigDao
import com.example.data.entity.ReferenceType
import com.example.data.entity.ShiftConfig
import com.example.data.entity.ShiftChange
import com.example.data.entity.ShiftPattern
import com.example.data.entity.withSavedPattern
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import java.io.IOException

/** Controla latencia/fallos sin reemplazar la persistencia real cubierta en fase 1. */
class ControlledShiftConfigDao : ShiftConfigDao {
    val row = MutableStateFlow<ShiftConfig?>(ShiftConfig.DEFAULT)
    var gate: CompletableDeferred<Unit>? = null
    var failWrites = false
    var writes = 0
    override fun getShiftConfig() = row
    override suspend fun getShiftConfigSuspended() = row.value
    override suspend fun insertOrUpdate(config: ShiftConfig) { row.value = config }
    override suspend fun insertIfAbsent(config: ShiftConfig) { if (row.value == null) row.value = config }
    override suspend fun updatePattern(work: Int, free: Int, date: String, type: ReferenceType) {
        row.value = checkNotNull(row.value).copy(workDays = work, freeDays = free, referenceDate = date, referenceType = type)
    }
    override suspend fun updateLabels(workLabel: String, freeLabel: String) {
        row.value = checkNotNull(row.value).copy(workLabel = workLabel, freeLabel = freeLabel)
    }
    override suspend fun updateTimeline(work: Int, free: Int, date: String, type: ReferenceType, changes: List<ShiftChange>) {
        row.value = checkNotNull(row.value).copy(workDays = work, freeDays = free, referenceDate = date,
            referenceType = type, changes = changes)
    }
    private suspend fun beforeWrite() {
        gate?.await()
        if (failWrites) throw IOException("Simulated write failure")
        writes++
    }
    override suspend fun savePattern(work: Int, free: Int, date: String, type: ReferenceType): ShiftConfig {
        beforeWrite()
        updatePattern(work, free, date, type)
        return checkNotNull(row.value)
    }
    override suspend fun saveLabels(workLabel: String, freeLabel: String): ShiftConfig {
        beforeWrite()
        updateLabels(workLabel, freeLabel)
        return checkNotNull(row.value)
    }
    override suspend fun saveTimelinePattern(work: Int, free: Int, date: String, type: ReferenceType,
                                            effectiveFrom: String?, editingFrom: String?): ShiftConfig {
        beforeWrite()
        val saved = checkNotNull(row.value).withSavedPattern(ShiftPattern(work, free, date, type), effectiveFrom, editingFrom)
        row.value = saved
        return saved
    }
}
