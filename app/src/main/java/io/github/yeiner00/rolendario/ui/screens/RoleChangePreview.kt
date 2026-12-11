package io.github.yeiner00.rolendario.ui.screens

import android.content.res.Resources
import io.github.yeiner00.rolendario.R
import io.github.yeiner00.rolendario.data.ShiftConfigRules
import io.github.yeiner00.rolendario.data.entity.ReferenceType
import io.github.yeiner00.rolendario.data.entity.ShiftChange
import io.github.yeiner00.rolendario.data.entity.ShiftConfig
import io.github.yeiner00.rolendario.data.entity.ShiftPattern
import io.github.yeiner00.rolendario.data.entity.withSavedPattern
import io.github.yeiner00.rolendario.utils.ShiftCalculator
import java.time.LocalDate

/** Cambios guardados que un nuevo cambio con fecha borra: los que empiezan ese día o después. */
internal fun replacedChanges(baseline: ShiftConfig, effectiveFrom: String): List<ShiftChange> {
    val start = ShiftConfigRules.parseReferenceDate(effectiveFrom) ?: return emptyList()
    return baseline.changes.filter { change ->
        ShiftConfigRules.parseReferenceDate(change.effectiveFrom)?.let { it >= start } == true
    }
}

internal fun replacedChangesMessage(resources: Resources, replaced: List<ShiftChange>): String? = when (replaced.size) {
    0 -> null
    1 -> resources.getString(R.string.role_replaces_one, replaced.single().effectiveFrom)
    else -> resources.getString(R.string.role_replaces_many, replaced.size, replaced.first().effectiveFrom)
}

/** Días anteriores al cambio cuyo tipo cambia al guardarlo (descanso de transición o cambios borrados). */
internal data class TransitionPreview(val becomeFree: List<LocalDate>, val becomeWork: List<LocalDate>)

/** Un ciclo completo como máximo: más atrás un cambio nunca altera días. */
private const val LOOKBACK_DAYS = ShiftConfigRules.MAX_CYCLE_DAYS.toLong()

/** Rol de dos tramos que empieza con trabajo el día del cambio. */
internal fun transitionPreview(baseline: ShiftConfig, work: Int, free: Int, effectiveFrom: String): TransitionPreview? =
    transitionPreview(baseline, ShiftPattern(work, free, effectiveFrom, ReferenceType.WORK), effectiveFrom)

internal fun transitionPreview(baseline: ShiftConfig, pattern: ShiftPattern, effectiveFrom: String): TransitionPreview? {
    val start = ShiftConfigRules.parseReferenceDate(effectiveFrom) ?: return null
    val updated = runCatching { baseline.withSavedPattern(pattern, start.toString()) }.getOrNull() ?: return null
    val days = List(LOOKBACK_DAYS.toInt()) { start.minusDays(LOOKBACK_DAYS - it) }
    val before = ShiftCalculator.calculateGridIsWork(days, baseline)
    val after = ShiftCalculator.calculateGridIsWork(days, updated)
    return TransitionPreview(
        becomeFree = days.filterIndexed { i, _ -> before[i] && !after[i] },
        becomeWork = days.filterIndexed { i, _ -> !before[i] && after[i] }
    )
}

internal fun transitionPreviewMessage(resources: Resources, preview: TransitionPreview?): String? {
    if (preview == null) return null
    fun span(days: List<LocalDate>, one: Int, many: Int) = when (days.size) {
        0 -> null
        1 -> resources.getString(one, days.single())
        else -> resources.getString(many, days.first(), days.last())
    }
    return listOfNotNull(
        span(preview.becomeFree, R.string.transition_free_one, R.string.transition_free_many),
        span(preview.becomeWork, R.string.transition_work_one, R.string.transition_work_many)
    ).joinToString(" ").ifEmpty { null }
}
