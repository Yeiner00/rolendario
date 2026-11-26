package io.github.yeiner00.rolendario.ui.screens

import androidx.compose.runtime.saveable.listSaver
import io.github.yeiner00.rolendario.data.ShiftChangeCodec
import io.github.yeiner00.rolendario.data.ShiftConfigRules
import io.github.yeiner00.rolendario.data.entity.ReferenceType
import io.github.yeiner00.rolendario.data.entity.ShiftConfig
import io.github.yeiner00.rolendario.data.entity.changeStartAt
import io.github.yeiner00.rolendario.data.entity.patternAt
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Inicio equivalente, hoy o después; abrir el formulario no escribe datos. */
internal fun nextWorkStart(config: ShiftConfig, today: LocalDate): LocalDate {
    val pattern = config.patternAt(today)
    val work = pattern.workDays.coerceIn(ShiftConfigRules.dayRange)
    val free = pattern.freeDays.coerceIn(ShiftConfigRules.dayRange)
    val anchor = ShiftConfigRules.parseReferenceDate(pattern.referenceDate) ?: ShiftConfigRules.defaultAnchor
    val workOffset = if (pattern.referenceType == ReferenceType.FREE) free.toLong() else 0L
    val cycle = (work + free).toLong()
    val remainder = Math.floorMod(ChronoUnit.DAYS.between(anchor, today) - workOffset, cycle)
    return today.plusDays(if (remainder == 0L) 0 else cycle - remainder)
}

internal data class SettingsDraft(
    val workDays: String,
    val freeDays: String,
    val referenceDate: String,
    val workLabel: String,
    val freeLabel: String,
    val baseline: ShiftConfig,
    val applyFromDate: Boolean = false,
    val currentRoleStart: String? = null
) {
    fun merge(config: ShiftConfig, today: LocalDate): SettingsDraft {
        val previous = from(baseline, today)
        val incoming = from(config, today)
        return copy(
            workDays = if (workDays == previous.workDays) incoming.workDays else workDays,
            freeDays = if (freeDays == previous.freeDays) incoming.freeDays else freeDays,
            referenceDate = if (referenceDate == previous.referenceDate) incoming.referenceDate else referenceDate,
            workLabel = if (workLabel == previous.workLabel) incoming.workLabel else workLabel,
            freeLabel = if (freeLabel == previous.freeLabel) incoming.freeLabel else freeLabel,
            // La fila confirmada puede llegar después de empezar a editar sobre la caché.
            currentRoleStart = incoming.currentRoleStart,
            baseline = config
        )
    }

    companion object {
        fun from(config: ShiftConfig, today: LocalDate): SettingsDraft {
            val pattern = config.patternAt(today)
            return SettingsDraft(
                pattern.workDays.toString(), pattern.freeDays.toString(), nextWorkStart(config, today).toString(),
                config.workLabel, config.freeLabel, config, currentRoleStart = config.changeStartAt(today)
            )
        }
        val Saver = listSaver<SettingsDraft, Any>(
            save = { listOf(it.workDays, it.freeDays, it.referenceDate, it.workLabel, it.freeLabel,
                it.baseline.workDays, it.baseline.freeDays, it.baseline.referenceDate, it.baseline.referenceType.name,
                it.baseline.workLabel, it.baseline.freeLabel, ShiftChangeCodec.encode(it.baseline.changes),
                it.applyFromDate, it.currentRoleStart.orEmpty()) },
            restore = { SettingsDraft(it[0] as String, it[1] as String, it[2] as String, it[3] as String, it[4] as String,
                ShiftConfig(workDays = it[5] as Int, freeDays = it[6] as Int, referenceDate = it[7] as String,
                    referenceType = ShiftConfigRules.parseReferenceType(it[8] as String),
                    workLabel = it[9] as String, freeLabel = it[10] as String,
                    changes = ShiftChangeCodec.decode(it[11] as String)),
                applyFromDate = it[12] as Boolean, currentRoleStart = (it[13] as String).ifEmpty { null }) }
        )
    }
}
