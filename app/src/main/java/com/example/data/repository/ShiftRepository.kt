package com.example.data.repository

import com.example.data.ShiftConfigRules
import com.example.data.dao.ShiftConfigDao
import com.example.data.entity.ReferenceType
import com.example.data.entity.ShiftConfig
import kotlinx.coroutines.flow.Flow

class ShiftRepository(
    private val shiftConfigDao: ShiftConfigDao
) {
    val shiftConfig: Flow<ShiftConfig?> = shiftConfigDao.getShiftConfig()

    suspend fun savePattern(
        work: Int, free: Int, date: String, type: ReferenceType,
        effectiveFrom: String? = null, editingFrom: String? = null
    ): ShiftConfig {
        val anchor = ShiftConfigRules.validatePattern(work, free, date)
        fun canonical(value: String?) = value?.let {
            requireNotNull(ShiftConfigRules.parseReferenceDate(it)) { "Fecha de cambio inválida" }.toString()
        }
        val from = canonical(effectiveFrom)
        val editing = canonical(editingFrom)
        return if (from == null && editing == null) {
            shiftConfigDao.savePattern(work, free, anchor, type)
        } else {
            shiftConfigDao.saveTimelinePattern(work, free, anchor, type, from, editing)
        }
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
