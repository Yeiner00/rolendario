package io.github.yeiner00.rolendario.ui.screens

import io.github.yeiner00.rolendario.data.ShiftConfigRules
import io.github.yeiner00.rolendario.data.entity.ShiftConfig
import io.github.yeiner00.rolendario.data.entity.ShiftPattern
import io.github.yeiner00.rolendario.data.entity.ShiftSegment
import io.github.yeiner00.rolendario.ui.theme.FREE_COLOR
import io.github.yeiner00.rolendario.ui.theme.WORK_COLOR
import io.github.yeiner00.rolendario.utils.ShiftCalculator
import java.time.LocalDate
import java.time.YearMonth

/** Cómo se ve un día en el calendario: color de la paleta del tema, nombre del estado y letra. */
internal data class DayLook(
    val colorIndex: Int,
    val isWork: Boolean,
    val name: String,
    /** Solo en días de trabajo de un rol con más de un estado de trabajo (D, N, "24 h"…). */
    val letter: String? = null,
    /** El tramo del rol que gobierna ese día (en los libres de transición, el libre del anterior). */
    val segment: ShiftSegment? = null
)

/** Índice en la paleta del tema: el propio del tramo o, sin él, el de su tipo. */
internal fun ShiftSegment.colorIndex(): Int =
    color?.takeIf { it in 0 until ShiftConfigRules.PALETTE_SIZE } ?: if (isWork) WORK_COLOR else FREE_COLOR

/** Un estado de la leyenda: nombre y color, en el orden de los tramos del rol. */
internal data class LegendState(val name: String, val colorIndex: Int, val isWork: Boolean)

/**
 * Letra de cada estado de trabajo de un rol, por nombre, solo si tiene más de uno: así el
 * estado no depende solo del color. "24 h" para turnos de 24 horas; si dos estados empiezan
 * igual, se usan dos letras.
 */
internal fun workStateLetters(pattern: ShiftPattern, config: ShiftConfig): Map<String, String> {
    val work = pattern.segments.filter { it.isWork }.distinctBy { config.nameOf(it) }
    if (work.size < 2) return emptyMap()
    fun initials(segment: ShiftSegment, count: Int): String {
        val name = config.nameOf(segment)
        if (isFullDay(segment) || name.contains("24")) return "24 h"
        val letters = name.filter { it.isLetterOrDigit() }.ifEmpty { "?" }
        return letters.take(count).lowercase(appLocale).replaceFirstChar { it.titlecase(appLocale) }
    }
    val single = work.map { initials(it, 1) }
    return work.mapIndexed { index, segment ->
        val letter = single[index]
        config.nameOf(segment) to if (single.count { it == letter } > 1) initials(segment, 2) else letter
    }.toMap()
}

/** Horario "07:00–07:00": empieza y termina a la misma hora del día siguiente. */
private fun isFullDay(segment: ShiftSegment): Boolean {
    val (start, end) = hoursParts(segment.hours) ?: return false
    return start == end
}

private fun hoursParts(hours: String?): Pair<String, String>? {
    val parts = hours?.split('–', '-')?.map { it.trim() } ?: return null
    return if (parts.size == 2 && parts.all { it.length == 5 && it[2] == ':' }) parts[0] to parts[1] else null
}

/** "19:00–07:00 (+1)": el turno termina al día siguiente del que lo muestra el calendario. */
internal fun hoursLabel(hours: String?, use24: Boolean = true): String? {
    val (start, end) = hoursParts(hours) ?: return hours?.takeIf { it.isNotBlank() }
    return displayHours("$start–$end", use24) + if (end <= start) "\u00A0(+1)" else ""
}

/** Roles del historial resueltos una sola vez: qué rol gobierna cada fecha y sus letras. */
internal class RoleLooks(private val config: ShiftConfig) {
    private val starts: List<Pair<LocalDate, ShiftPattern>> = config.changes.mapNotNull { change ->
        ShiftConfigRules.parseReferenceDate(change.effectiveFrom)?.let { it to change.pattern }
    }.associateBy { it.first }.values.sortedBy { it.first }
    private val letters = HashMap<ShiftPattern, Map<String, String>>()

    fun patternAt(date: LocalDate): ShiftPattern = starts.lastOrNull { it.first <= date }?.second ?: config.base

    /** Roles que gobiernan algún día de [dates], del más antiguo al más reciente. */
    fun patternsIn(first: LocalDate, last: LocalDate): List<ShiftPattern> =
        listOf(patternAt(first)) + starts.filter { it.first > first && it.first <= last }.map { it.second }

    fun look(date: LocalDate, state: ShiftCalculator.DayState): DayLook {
        val name = config.nameOf(state.segment)
        val letter = if (state.isWork) {
            letters.getOrPut(patternAt(date)) { workStateLetters(patternAt(date), config) }[name]
        } else null
        return DayLook(state.segment.colorIndex(), state.isWork, name, letter, state.segment)
    }
}

/** Colores, nombres y letras de [dates] con un solo cálculo del historial. */
internal fun dayLooks(dates: List<LocalDate>, config: ShiftConfig): List<DayLook> {
    val states = ShiftCalculator.calculateGridStates(dates, config)
    val roles = RoleLooks(config)
    return List(dates.size) { roles.look(dates[it], states[it]) }
}

/**
 * Estados que explica la leyenda del mes: los del rol vigente y, si el mes cruza un cambio,
 * también los del anterior. Sin nombre ni color propios, dos tramos comparten entrada.
 */
internal fun legendStates(month: YearMonth, config: ShiftConfig): List<LegendState> {
    val roles = RoleLooks(config)
    return roles.patternsIn(month.atDay(1), month.atEndOfMonth())
        .flatMap { pattern -> pattern.segments.map { LegendState(config.nameOf(it), it.colorIndex(), it.isWork) } }
        .distinctBy { it.name to it.colorIndex }
}
