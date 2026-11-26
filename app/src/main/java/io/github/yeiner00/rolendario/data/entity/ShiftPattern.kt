package io.github.yeiner00.rolendario.data.entity

/** Un ciclo y su ancla, independientes de las etiquetas compartidas del calendario. */
data class ShiftPattern(
    val workDays: Int,
    val freeDays: Int,
    val referenceDate: String,
    val referenceType: ReferenceType
)

/** El patrón comienza en esta fecha, incluida, y termina al comenzar el siguiente cambio. */
data class ShiftChange(
    val effectiveFrom: String,
    val pattern: ShiftPattern
)
