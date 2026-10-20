package com.example.ui.screens

import androidx.compose.runtime.saveable.listSaver
import com.example.data.ShiftConfigRules
import com.example.data.entity.ReferenceType
import com.example.data.entity.ShiftConfig

/** El baseline permite incorporar Room sin borrar campos que el usuario está editando. */
internal data class SettingsDraft(
    val workDays: String,
    val freeDays: String,
    val referenceDate: String,
    val referenceType: ReferenceType,
    val workLabel: String,
    val freeLabel: String,
    val baseline: ShiftConfig
) {
    fun merge(config: ShiftConfig) = copy(
        workDays = if (workDays == baseline.workDays.toString()) config.workDays.toString() else workDays,
        freeDays = if (freeDays == baseline.freeDays.toString()) config.freeDays.toString() else freeDays,
        referenceDate = if (referenceDate == baseline.referenceDate) config.referenceDate else referenceDate,
        referenceType = if (referenceType == baseline.referenceType) config.referenceType else referenceType,
        workLabel = if (workLabel == baseline.workLabel) config.workLabel else workLabel,
        freeLabel = if (freeLabel == baseline.freeLabel) config.freeLabel else freeLabel,
        baseline = config
    )

    fun acceptPattern(config: ShiftConfig) = copy(
        workDays = config.workDays.toString(), freeDays = config.freeDays.toString(),
        referenceDate = config.referenceDate, referenceType = config.referenceType,
        baseline = baseline.copy(workDays = config.workDays, freeDays = config.freeDays,
            referenceDate = config.referenceDate, referenceType = config.referenceType)
    )

    fun acceptLabels(config: ShiftConfig) = copy(
        workLabel = config.workLabel, freeLabel = config.freeLabel,
        baseline = baseline.copy(workLabel = config.workLabel, freeLabel = config.freeLabel)
    )

    companion object {
        fun from(config: ShiftConfig) = SettingsDraft(config.workDays.toString(), config.freeDays.toString(),
            config.referenceDate, config.referenceType, config.workLabel, config.freeLabel, config)

        val Saver = listSaver<SettingsDraft, Any>(
            save = { listOf(it.workDays, it.freeDays, it.referenceDate, it.referenceType.name, it.workLabel, it.freeLabel,
                it.baseline.workDays, it.baseline.freeDays, it.baseline.referenceDate, it.baseline.referenceType.name,
                it.baseline.workLabel, it.baseline.freeLabel) },
            restore = { SettingsDraft(it[0] as String, it[1] as String, it[2] as String,
                ShiftConfigRules.parseReferenceType(it[3] as String), it[4] as String, it[5] as String,
                ShiftConfig(workDays = it[6] as Int, freeDays = it[7] as Int, referenceDate = it[8] as String,
                    referenceType = ShiftConfigRules.parseReferenceType(it[9] as String), workLabel = it[10] as String, freeLabel = it[11] as String)) }
        )
    }
}
