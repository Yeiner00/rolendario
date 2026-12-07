package io.github.yeiner00.rolendario.data.repository

import io.github.yeiner00.rolendario.data.ShiftConfigRules
import io.github.yeiner00.rolendario.data.dao.ShiftConfigDao
import io.github.yeiner00.rolendario.data.entity.ReferenceType
import io.github.yeiner00.rolendario.data.entity.ShiftConfig
import io.github.yeiner00.rolendario.data.entity.ShiftPattern
import kotlinx.coroutines.flow.Flow

class ShiftRepository(
    private val shiftConfigDao: ShiftConfigDao
) {
    val shiftConfig: Flow<ShiftConfig?> = shiftConfigDao.getShiftConfig()

    /** Rol de dos tramos: trabajo y libres. */
    suspend fun savePattern(
        work: Int, free: Int, date: String, type: ReferenceType,
        effectiveFrom: String? = null
    ): ShiftConfig {
        ShiftConfigRules.validatePattern(work, free, date)
        return savePattern(ShiftPattern(work, free, date, type), effectiveFrom)
    }

    suspend fun savePattern(pattern: ShiftPattern, effectiveFrom: String? = null): ShiftConfig {
        val validated = ShiftConfigRules.validatePattern(pattern)
        val from = effectiveFrom?.let {
            requireNotNull(ShiftConfigRules.parseReferenceDate(it)) { "Fecha de cambio inválida" }.toString()
        }
        return shiftConfigDao.savePattern(validated, from)
    }

    suspend fun deleteChange(effectiveFrom: String): ShiftConfig {
        val from = requireNotNull(ShiftConfigRules.parseReferenceDate(effectiveFrom)) { "Fecha de cambio inválida" }
        return shiftConfigDao.deleteChange(from.toString())
    }

    suspend fun saveLabels(workLabel: String, freeLabel: String): ShiftConfig =
        shiftConfigDao.saveLabels(
            workLabel.trim().ifEmpty { ShiftConfig.DEFAULT.workLabel },
            freeLabel.trim().ifEmpty { ShiftConfig.DEFAULT.freeLabel }
        )

    suspend fun checkAndPrepopulate() {
        shiftConfigDao.insertIfAbsent(ShiftConfig.DEFAULT)
    }
}
