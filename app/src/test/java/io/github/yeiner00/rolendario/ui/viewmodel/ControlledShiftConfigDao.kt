package io.github.yeiner00.rolendario.ui.viewmodel

import io.github.yeiner00.rolendario.data.dao.ShiftConfigDao
import io.github.yeiner00.rolendario.data.entity.ReferenceType
import io.github.yeiner00.rolendario.data.entity.ShiftConfig
import io.github.yeiner00.rolendario.data.entity.ShiftChange
import io.github.yeiner00.rolendario.data.entity.ShiftPattern
import io.github.yeiner00.rolendario.data.entity.withSavedPattern
import io.github.yeiner00.rolendario.data.entity.withoutChange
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
    override suspend fun insertIfAbsent(config: ShiftConfig) { if (row.value == null) row.value = config }
    override suspend fun updatePattern(work: Int, free: Int, date: String, type: ReferenceType) {
        row.value = checkNotNull(row.value).copy(workDays = work, freeDays = free, referenceDate = date, referenceType = type,
            changes = emptyList())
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
    override suspend fun deleteChange(effectiveFrom: String): ShiftConfig {
        beforeWrite()
        row.value = checkNotNull(row.value).withoutChange(effectiveFrom)
        return checkNotNull(row.value)
    }
    override suspend fun saveTimelinePattern(work: Int, free: Int, date: String, type: ReferenceType,
                                            effectiveFrom: String?): ShiftConfig {
        beforeWrite()
        val saved = checkNotNull(row.value).withSavedPattern(ShiftPattern(work, free, date, type), effectiveFrom)
        row.value = saved
        return saved
    }
}
