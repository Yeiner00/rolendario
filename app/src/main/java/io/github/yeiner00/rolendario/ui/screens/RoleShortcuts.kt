package io.github.yeiner00.rolendario.ui.screens

import io.github.yeiner00.rolendario.data.entity.ShiftSegment

/** Un ciclo frecuente que el editor carga completo; luego se edita libremente. */
internal data class RoleShortcut(val label: String, val description: String, val segments: List<ShiftSegment>)

/** Índices de la paleta de estados: 2 violeta, 3 verde azulado, 4 coral, 5 salvia. */
private const val VIOLET = 2
private const val CORAL = 4

internal val RoleShortcuts: List<RoleShortcut> = listOf(
    RoleShortcut("4x4", "4 días de trabajo y 4 libres", ShiftSegment.workAndFree(4, 4)),
    RoleShortcut("6x6", "6 días de trabajo y 6 libres", ShiftSegment.workAndFree(6, 6)),
    RoleShortcut("8x8", "8 días de trabajo y 8 libres", ShiftSegment.workAndFree(8, 8)),
    RoleShortcut("24x48", "Turno de 24 horas y 2 días libres", listOf(
        ShiftSegment(1, isWork = true, name = "Turno 24 h", hours = "07:00–07:00"),
        ShiftSegment.free(2)
    )),
    RoleShortcut("2D-2N-4L", "2 días, 2 noches y 4 libres", listOf(
        ShiftSegment(2, isWork = true, name = "Día", hours = "07:00–19:00"),
        ShiftSegment(2, isWork = true, name = "Noche", color = VIOLET, hours = "19:00–07:00"),
        ShiftSegment.free(4)
    )),
    RoleShortcut("M-T-N", "2 mañanas, 2 tardes, 2 noches y 3 libres", listOf(
        ShiftSegment(2, isWork = true, name = "Mañana", hours = "06:00–14:00"),
        ShiftSegment(2, isWork = true, name = "Tarde", color = CORAL, hours = "14:00–22:00"),
        ShiftSegment(2, isWork = true, name = "Noche", color = VIOLET, hours = "22:00–06:00"),
        ShiftSegment.free(3)
    ))
)
