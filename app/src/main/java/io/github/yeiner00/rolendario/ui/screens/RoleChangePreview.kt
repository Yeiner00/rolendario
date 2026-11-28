package io.github.yeiner00.rolendario.ui.screens

import io.github.yeiner00.rolendario.data.ShiftConfigRules
import io.github.yeiner00.rolendario.data.entity.ShiftChange
import io.github.yeiner00.rolendario.data.entity.ShiftConfig

/** Cambios guardados que un nuevo cambio con fecha borra: los que empiezan ese día o después. */
internal fun replacedChanges(baseline: ShiftConfig, effectiveFrom: String): List<ShiftChange> {
    val start = ShiftConfigRules.parseReferenceDate(effectiveFrom) ?: return emptyList()
    return baseline.changes.filter { change ->
        ShiftConfigRules.parseReferenceDate(change.effectiveFrom)?.let { it >= start } == true
    }
}

internal fun replacedChangesMessage(replaced: List<ShiftChange>): String? = when (replaced.size) {
    0 -> null
    1 -> "Se reemplazará el cambio guardado del ${replaced.single().effectiveFrom}."
    else -> "Se reemplazarán ${replaced.size} cambios guardados (desde el ${replaced.first().effectiveFrom})."
}
