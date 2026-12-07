package io.github.yeiner00.rolendario.ui.viewmodel

import android.content.SharedPreferences
import io.github.yeiner00.rolendario.data.ShiftChangeCodec
import io.github.yeiner00.rolendario.data.dao.ShiftConfigDao
import io.github.yeiner00.rolendario.data.entity.ShiftChange
import io.github.yeiner00.rolendario.data.entity.ShiftConfig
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
    override suspend fun updateLabels(workLabel: String, freeLabel: String) {
        row.value = checkNotNull(row.value).copy(workLabel = workLabel, freeLabel = freeLabel)
    }
    override suspend fun updateTimeline(base: ShiftPattern, changes: List<ShiftChange>) {
        row.value = checkNotNull(row.value).copy(base = base, changes = changes)
    }
    private suspend fun beforeWrite() {
        gate?.await()
        if (failWrites) throw IOException("Simulated write failure")
        writes++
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
    override suspend fun savePattern(pattern: ShiftPattern, effectiveFrom: String?): ShiftConfig {
        beforeWrite()
        val saved = checkNotNull(row.value).withSavedPattern(pattern, effectiveFrom)
        row.value = saved
        return saved
    }
}

/** Días de trabajo del rol original en la instantánea de arranque, o -1 si no hay. */
fun cachedWorkDays(prefs: SharedPreferences): Int =
    prefs.getString(MainViewModel.KEY_BASE_PATTERN, null)?.let { ShiftChangeCodec.decodePattern(it).workDays } ?: -1
