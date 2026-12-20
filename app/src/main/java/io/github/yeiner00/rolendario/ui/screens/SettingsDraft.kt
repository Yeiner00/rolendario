package io.github.yeiner00.rolendario.ui.screens

import android.content.res.Resources
import io.github.yeiner00.rolendario.R
import io.github.yeiner00.rolendario.data.UiText
import androidx.compose.runtime.saveable.listSaver
import io.github.yeiner00.rolendario.data.ShiftChangeCodec
import io.github.yeiner00.rolendario.data.ShiftConfigRules
import io.github.yeiner00.rolendario.data.entity.GuardHours
import io.github.yeiner00.rolendario.data.entity.ShiftConfig
import io.github.yeiner00.rolendario.data.entity.ShiftPattern
import io.github.yeiner00.rolendario.data.entity.ShiftSegment
import io.github.yeiner00.rolendario.data.entity.changeStartAt
import io.github.yeiner00.rolendario.data.entity.patternAt
import io.github.yeiner00.rolendario.ui.theme.FREE_COLOR
import io.github.yeiner00.rolendario.ui.theme.WORK_COLOR
import io.github.yeiner00.rolendario.utils.ShiftCalculator
import java.time.LocalDate

/**
 * Próximo inicio de trabajo, hoy o después, tal como lo pinta el calendario (incluye cambios
 * futuros y descansos de transición); abrir el formulario no escribe datos.
 */
internal fun nextWorkStart(config: ShiftConfig, today: LocalDate): LocalDate =
    ShiftCalculator.nextWorkStart(config, today)

/** "1.º", "2.º"… en español; "1st", "2nd"… en inglés. */
internal fun ordinal(resources: Resources, value: Int): String {
    if (!resources.getString(R.string.locale_tag).startsWith("en")) return resources.getString(R.string.ordinal, value)
    val suffix = if (value % 100 in 11..13) "th" else when (value % 10) { 1 -> "st"; 2 -> "nd"; 3 -> "rd"; else -> "th" }
    return "$value$suffix"
}

/** Días de un tramo que el editor deja escribir: uno más allá de cada límite, para avisar en línea. */
internal val draftDayRange = (ShiftConfigRules.MIN_DAYS - 1)..(ShiftConfigRules.MAX_DAYS + 1)

/**
 * Borrador del formulario "Rol". [segments] es el ciclo tal como se edita: cada tramo con el nombre
 * que se ve (puede quedar vacío) y su color de la paleta; puede ser inválido mientras se edita.
 *
 * El ancla se responde con "¿qué te toca ese día?": en [date] toca el día [dayOfSegment] (desde 1)
 * del tramo [segment]. Con [applyFromDate], [date] es también el día en que empieza el nuevo rol.
 */
internal data class SettingsDraft(
    val segments: List<ShiftSegment>,
    val date: String,
    val segment: Int,
    val dayOfSegment: Int,
    val baseline: ShiftConfig,
    val applyFromDate: Boolean = false,
    val currentRoleStart: String? = null,
    /** La persona eligió el tramo o el día: cambiar la fecha ya no los sustituye por los del calendario. */
    val answerEdited: Boolean = false
) {
    /** Primer problema del ciclo, para mostrarlo en línea, o null si se puede guardar. */
    fun cycleProblem(): UiText? = ShiftConfigRules.cycleProblem(segments)

    /**
     * Los tramos que se guardarían, o null si el ciclo no vale. Un nombre vacío o igual a la etiqueta
     * compartida, y el color propio de su tipo, se guardan como "los del calendario": un rol de dos
     * tramos sin tocar queda igual que antes.
     */
    fun savedSegments(): List<ShiftSegment>? {
        if (cycleProblem() != null) return null
        return segments.map { it.toSaved(baseline) }
    }

    /** Tramos para la pregunta y la vista previa aunque algún número esté fuera de rango. */
    fun segmentChoices(): List<ShiftSegment> =
        segments.ifEmpty { ShiftConfig.DEFAULT.base.segments }.map { it.copy(days = it.days.coerceIn(ShiftConfigRules.dayRange)) }

    /** Nombre que se ve para un tramo del borrador; vacío muestra la etiqueta de su tipo. */
    fun displayName(segment: ShiftSegment): String =
        segment.name?.trim()?.ifEmpty { null } ?: baseline.nameOf(segment.copy(name = null))

    /** El día del tramo acotado a su duración actual (los días pueden haber cambiado después). */
    fun answeredDay(): Int = dayOfSegment.coerceIn(1, segmentChoices()[selectedSegment()].days)

    fun selectedSegment(): Int = segment.coerceIn(segmentChoices().indices)

    /** El patrón que se guardaría, o null si falta algo por corregir. */
    fun toPattern(): ShiftPattern? {
        val saved = savedSegments() ?: return null
        val answered = ShiftConfigRules.parseReferenceDate(date) ?: return null
        val index = segment.coerceIn(saved.indices)
        val day = dayOfSegment.coerceIn(1, saved[index].days)
        // Si ese día es el k-ésimo del tramo, el tramo empezó k − 1 días antes.
        return ShiftPattern(saved, answered.minusDays((day - 1).toLong()).toString(), index)
    }

    /** Cambia el día sobre el que se responde; sin respuesta propia, toma la del calendario. */
    fun withDate(value: String): SettingsDraft {
        val parsed = ShiftConfigRules.parseReferenceDate(value)
        if (answerEdited || parsed == null) return copy(date = value)
        val (segment, day) = calendarAnswer(baseline, parsed)
        return copy(date = parsed.toString(), segment = segment, dayOfSegment = day)
    }

    // --- Edición de tramos ---

    fun withDays(index: Int, days: Int): SettingsDraft =
        updated(index) { it.copy(days = days.coerceIn(draftDayRange)) }

    fun withName(index: Int, name: String): SettingsDraft = updated(index) { it.copy(name = name) }

    /** Cambia el horario de un tramo; null lo deja sin horario. */
    fun withHours(index: Int, hours: GuardHours?): SettingsDraft = updated(index) { it.copy(hours = hours?.text) }

    fun withColor(index: Int, color: Int): SettingsDraft =
        updated(index) { it.copy(color = color.coerceIn(0 until ShiftConfigRules.PALETTE_SIZE)) }

    /** Cambia si el tramo cuenta como trabajo o libre; el color de su tipo pasa al del otro tipo. */
    fun withKind(index: Int, isWork: Boolean): SettingsDraft = updated(index) { segment ->
        if (segment.isWork == isWork) return@updated segment
        val color = if (segment.color == defaultColor(segment.isWork)) defaultColor(isWork) else segment.color
        val name = if (segment.name == baseline.nameOf(segment.copy(name = null))) {
            baseline.nameOf(segment.copy(name = null, isWork = isWork))
        } else segment.name
        segment.copy(isWork = isWork, color = color, name = name)
    }

    /** Quita un tramo; siempre queda al menos uno para poder responder la pregunta. */
    fun withoutSegment(index: Int): SettingsDraft {
        if (segments.size <= 1 || index !in segments.indices) return this
        val selected = selectedSegment()
        val answer = when {
            index < selected -> selected - 1
            index == selected -> 0
            else -> selected
        }
        return copy(segments = segments.filterIndexed { i, _ -> i != index }, segment = answer,
            dayOfSegment = if (index == selected) 1 else dayOfSegment)
    }

    /**
     * Agrega un tramo de trabajo antes del último tramo libre (o al final si no hay), con el primer
     * color adicional libre de la paleta y un nombre que no se repite.
     */
    /** Agrega un tramo de trabajo; [nameFor] da el nombre del tramo N ("Turno 3"). */
    fun withAddedSegment(nameFor: (Int) -> String): SettingsDraft {
        val at = segments.indexOfLast { !it.isWork }.takeIf { it >= 0 } ?: segments.size
        val used = segments.mapNotNull { it.color }.toSet()
        val color = (FREE_COLOR + 1 until ShiftConfigRules.PALETTE_SIZE).firstOrNull { it !in used } ?: WORK_COLOR
        val names = segments.map { displayName(it) }.toSet()
        val name = generateSequence(segments.count { it.isWork } + 1) { it + 1 }.map(nameFor).first { it !in names }
        val added = ShiftSegment(DEFAULT_NEW_DAYS, isWork = true, name = name, color = color)
        val selected = selectedSegment()
        return copy(segments = segments.toMutableList().apply { add(at, added) },
            segment = if (at <= selected) selected + 1 else selected)
    }

    /** Carga un ciclo completo de un atajo; la respuesta se conserva si los tramos son del mismo tipo. */
    fun withShortcut(shortcut: RoleShortcut): SettingsDraft {
        val loaded = shortcut.segments.map { it.toDraft(baseline) }
        val sameShape = loaded.map { it.isWork } == segments.map { it.isWork }
        return copy(segments = loaded, segment = if (sameShape) segment else 0, dayOfSegment = if (sameShape) dayOfSegment else 1)
    }

    /** El borrador tiene exactamente el ciclo de [shortcut] (para marcar el atajo elegido). */
    fun matches(shortcut: RoleShortcut): Boolean =
        segments.map { it.toSaved(baseline) } == shortcut.segments.map { it.toDraft(baseline).toSaved(baseline) }

    private fun updated(index: Int, change: (ShiftSegment) -> ShiftSegment): SettingsDraft =
        if (index !in segments.indices) this
        else copy(segments = segments.mapIndexed { i, segment -> if (i == index) change(segment) else segment })

    fun merge(config: ShiftConfig, today: LocalDate): SettingsDraft {
        val previous = from(baseline, today)
        val incoming = from(config, today)
        // Fecha, tramo y día son una sola respuesta: se conservan juntos si la persona tocó alguno.
        val answerUntouched = date == previous.date && segment == previous.segment &&
            dayOfSegment == previous.dayOfSegment
        return copy(
            segments = if (segments == previous.segments) incoming.segments else segments.map { segment ->
                // Un nombre que sigue siendo la etiqueta compartida anterior pasa a la nueva.
                val shared = segment.copy(name = null)
                if (segment.name == baseline.nameOf(shared)) segment.copy(name = config.nameOf(shared)) else segment
            },
            date = if (answerUntouched) incoming.date else date,
            segment = if (answerUntouched) incoming.segment else segment,
            dayOfSegment = if (answerUntouched) incoming.dayOfSegment else dayOfSegment,
            // La fila confirmada puede llegar después de empezar a editar sobre la caché.
            currentRoleStart = incoming.currentRoleStart,
            baseline = config
        )
    }

    companion object {
        /** Días de un tramo recién agregado. */
        const val DEFAULT_NEW_DAYS = 2

        private fun defaultColor(isWork: Boolean) = if (isWork) WORK_COLOR else FREE_COLOR

        /** Un tramo guardado tal como se edita: nombre visible y color explícito. */
        private fun ShiftSegment.toDraft(config: ShiftConfig) = copy(name = config.nameOf(this), color = colorIndex())

        private fun ShiftSegment.toSaved(config: ShiftConfig): ShiftSegment {
            val typed = name?.trim()?.ifEmpty { null }
            val shared = config.nameOf(copy(name = null))
            return copy(
                name = typed?.takeIf { it != shared },
                color = color?.takeIf { it != defaultColor(isWork) && it in 0 until ShiftConfigRules.PALETTE_SIZE },
                // Un libre no tiene horario, aunque lo haya tenido antes de dejar de ser trabajo.
                hours = hours.takeIf { isWork }
            )
        }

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
                pattern.segments.map { it.toDraft(config) }, date.toString(), segment, day,
                config, currentRoleStart = config.changeStartAt(today)
            )
        }

        val Saver = listSaver<SettingsDraft, Any>(
            save = { listOf(ShiftChangeCodec.encodePattern(ShiftPattern(it.segments, it.date)), it.date, it.segment,
                it.dayOfSegment, ShiftChangeCodec.encodePattern(it.baseline.base),
                it.baseline.workLabel, it.baseline.freeLabel, ShiftChangeCodec.encode(it.baseline.changes),
                it.applyFromDate, it.currentRoleStart.orEmpty(), it.answerEdited) },
            restore = { SettingsDraft(ShiftChangeCodec.decodePattern(it[0] as String).segments, it[1] as String,
                it[2] as Int, it[3] as Int,
                ShiftConfig(base = ShiftChangeCodec.decodePattern(it[4] as String),
                    workLabel = it[5] as String, freeLabel = it[6] as String,
                    changes = ShiftChangeCodec.decode(it[7] as String)),
                applyFromDate = it[8] as Boolean, currentRoleStart = (it[9] as String).ifEmpty { null },
                answerEdited = it[10] as Boolean) }
        )
    }
}
