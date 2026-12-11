package io.github.yeiner00.rolendario.ui.screens

import android.content.res.Resources
import io.github.yeiner00.rolendario.R
import io.github.yeiner00.rolendario.data.entity.ShiftSegment

/**
 * Un ciclo frecuente que el editor carga completo; luego se edita libremente. [key] es fijo
 * (etiquetas de prueba); [label], [description] y los nombres de los tramos van en el idioma de la app.
 */
internal data class RoleShortcut(val key: String, val label: String, val description: String, val segments: List<ShiftSegment>)

/** Índices de la paleta de estados: 2 violeta, 3 verde azulado, 4 coral, 5 salvia. */
private const val VIOLET = 2
private const val CORAL = 4

internal fun roleShortcuts(resources: Resources): List<RoleShortcut> {
    fun s(id: Int) = resources.getString(id)
    return listOf(
        // Un solo ciclo clásico: 4x4, 6x6 y similares salen de este con −/+ en cada tramo.
        RoleShortcut("8x8", "8x8", s(R.string.shortcut_8x8), ShiftSegment.workAndFree(8, 8)),
        RoleShortcut("24x48", "24x48", s(R.string.shortcut_24x48), listOf(
            ShiftSegment(1, isWork = true, name = s(R.string.segment_24h), hours = "07:00–07:00"),
            ShiftSegment.free(2)
        )),
        RoleShortcut("2D-2N-4L", s(R.string.shortcut_dn_label), s(R.string.shortcut_dn), listOf(
            ShiftSegment(2, isWork = true, name = s(R.string.segment_day), hours = "07:00–19:00"),
            ShiftSegment(2, isWork = true, name = s(R.string.segment_night), color = VIOLET, hours = "19:00–07:00"),
            ShiftSegment.free(4)
        )),
        RoleShortcut("M-T-N", s(R.string.shortcut_man_label), s(R.string.shortcut_man), listOf(
            ShiftSegment(2, isWork = true, name = s(R.string.segment_morning), hours = "06:00–14:00"),
            ShiftSegment(2, isWork = true, name = s(R.string.segment_afternoon), color = CORAL, hours = "14:00–22:00"),
            ShiftSegment(2, isWork = true, name = s(R.string.segment_night), color = VIOLET, hours = "22:00–06:00"),
            ShiftSegment.free(3)
        ))
    )
}
