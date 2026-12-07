package io.github.yeiner00.rolendario.ui.screens

import androidx.compose.runtime.saveable.listSaver
import io.github.yeiner00.rolendario.data.ShiftChangeCodec
import io.github.yeiner00.rolendario.data.ShiftConfigRules
import io.github.yeiner00.rolendario.data.entity.ShiftConfig
import io.github.yeiner00.rolendario.data.entity.ShiftPattern
import io.github.yeiner00.rolendario.data.entity.ShiftSegment
import io.github.yeiner00.rolendario.data.entity.changeStartAt
import io.github.yeiner00.rolendario.data.entity.patternAt
import io.github.yeiner00.rolendario.utils.ShiftCalculator
import java.time.LocalDate

/**
 * Próximo inicio de trabajo, hoy o después, tal como lo pinta el calendario (incluye cambios
 * futuros y descansos de transición); abrir el formulario no escribe datos.
 */
internal fun nextWorkStart(config: ShiftConfig, today: LocalDate): LocalDate =
    ShiftCalculator.nextWorkStart(config, today)

/** "1.º", "2.º"… */
internal fun ordinal(value: Int) = "$value.º"

/**
 * Borrador del formulario "Rol". El ancla se responde con "¿qué te toca ese día?": en [date]
 * toca el día [dayOfSegment] (desde 1) del tramo [segment]. Con [applyFromDate], [date] es
 * también el día en que empieza el nuevo rol.
 */
internal data class SettingsDraft(
    val workDays: String,
    val freeDays: String,
    val date: String,
    val segment: Int,
    val dayOfSegment: Int,
    val workLabel: String,
    val freeLabel: String,
    val baseline: ShiftConfig,
    val applyFromDate: Boolean = false,
    val currentRoleStart: String? = null,
    /** La persona eligió el tramo o el día: cambiar la fecha ya no los sustituye por los del calendario. */
    val answerEdited: Boolean = false
) {
    /** Los tramos del rol que se está editando, o null si los días no son válidos. */
    fun segments(): List<ShiftSegment>? {
        val work = workDays.trim().toIntOrNull()?.takeIf { it in ShiftConfigRules.dayRange } ?: return null
        val free = freeDays.trim().toIntOrNull()?.takeIf { it in ShiftConfigRules.dayRange } ?: return null
        return ShiftSegment.workAndFree(work, free)
    }

    /** Tramos para mostrar las opciones de la pregunta aunque algún número esté a medio escribir. */
    fun segmentChoices(): List<ShiftSegment> = segments() ?: ShiftSegment.workAndFree(
        workDays.trim().toIntOrNull()?.coerceIn(ShiftConfigRules.dayRange) ?: 1,
        freeDays.trim().toIntOrNull()?.coerceIn(ShiftConfigRules.dayRange) ?: 1
    )

    /** El día del tramo acotado a su duración actual (los días pueden haber cambiado después). */
    fun answeredDay(): Int = dayOfSegment.coerceIn(1, segmentChoices()[selectedSegment()].days)

    fun selectedSegment(): Int = segment.coerceIn(segmentChoices().indices)

    /** El patrón que se guardaría, o null si falta algo por corregir. */
    fun toPattern(): ShiftPattern? {
        val segments = segments() ?: return null
        val answered = ShiftConfigRules.parseReferenceDate(date) ?: return null
        val index = segment.coerceIn(segments.indices)
        val day = dayOfSegment.coerceIn(1, segments[index].days)
        // Si ese día es el k-ésimo del tramo, el tramo empezó k − 1 días antes.
        return ShiftPattern(segments, answered.minusDays((day - 1).toLong()).toString(), index)
    }

    /** Cambia el día sobre el que se responde; sin respuesta propia, toma la del calendario. */
    fun withDate(value: String): SettingsDraft {
        val parsed = ShiftConfigRules.parseReferenceDate(value)
        if (answerEdited || parsed == null) return copy(date = value)
        val (segment, day) = calendarAnswer(baseline, parsed)
        return copy(date = parsed.toString(), segment = segment, dayOfSegment = day)
    }

    fun merge(config: ShiftConfig, today: LocalDate): SettingsDraft {
        val previous = from(baseline, today)
        val incoming = from(config, today)
        // Fecha, tramo y día son una sola respuesta: se conservan juntos si la persona tocó alguno.
        val answerUntouched = date == previous.date && segment == previous.segment &&
            dayOfSegment == previous.dayOfSegment
        return copy(
            workDays = if (workDays == previous.workDays) incoming.workDays else workDays,
            freeDays = if (freeDays == previous.freeDays) incoming.freeDays else freeDays,
            date = if (answerUntouched) incoming.date else date,
            segment = if (answerUntouched) incoming.segment else segment,
            dayOfSegment = if (answerUntouched) incoming.dayOfSegment else dayOfSegment,
            workLabel = if (workLabel == previous.workLabel) incoming.workLabel else workLabel,
            freeLabel = if (freeLabel == previous.freeLabel) incoming.freeLabel else freeLabel,
            // La fila confirmada puede llegar después de empezar a editar sobre la caché.
            currentRoleStart = incoming.currentRoleStart,
            baseline = config
        )
    }

    companion object {
        /** Lo que el calendario pinta ese día: tramo del rol vigente y cuál de sus días es. */
        private fun calendarAnswer(config: ShiftConfig, date: LocalDate): Pair<Int, Int> {
            val state = ShiftCalculator.stateAt(date, config)
            val days = config.patternAt(date).segments.getOrNull(state.segmentIndex)?.days ?: state.segmentDays
            return state.segmentIndex to state.dayOfSegment.coerceIn(1, days)
        }

        fun from(config: ShiftConfig, today: LocalDate): SettingsDraft {
            // La pregunta es sobre hoy. Si hoy cae en los libres de transición antes de un cambio
            // guardado, se pregunta por el día en que empieza ese cambio: así guardar sin tocar nada
            // no altera el cambio programado.
            val date = if (ShiftCalculator.stateAt(today, config).transitionRest) nextWorkStart(config, today) else today
            val pattern = config.patternAt(date)
            val (segment, day) = calendarAnswer(config, date)
            return SettingsDraft(
                pattern.workDays.toString(), pattern.freeDays.toString(), date.toString(), segment, day,
                config.workLabel, config.freeLabel, config, currentRoleStart = config.changeStartAt(today)
            )
        }

        val Saver = listSaver<SettingsDraft, Any>(
            save = { listOf(it.workDays, it.freeDays, it.date, it.segment, it.dayOfSegment, it.workLabel, it.freeLabel,
                ShiftChangeCodec.encodePattern(it.baseline.base),
                it.baseline.workLabel, it.baseline.freeLabel, ShiftChangeCodec.encode(it.baseline.changes),
                it.applyFromDate, it.currentRoleStart.orEmpty(), it.answerEdited) },
            restore = { SettingsDraft(it[0] as String, it[1] as String, it[2] as String, it[3] as Int, it[4] as Int,
                it[5] as String, it[6] as String,
                ShiftConfig(base = ShiftChangeCodec.decodePattern(it[7] as String),
                    workLabel = it[8] as String, freeLabel = it[9] as String,
                    changes = ShiftChangeCodec.decode(it[10] as String)),
                applyFromDate = it[11] as Boolean, currentRoleStart = (it[12] as String).ifEmpty { null },
                answerEdited = it[13] as Boolean) }
        )
    }
}
