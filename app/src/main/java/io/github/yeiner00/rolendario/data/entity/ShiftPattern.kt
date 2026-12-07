package io.github.yeiner00.rolendario.data.entity

/**
 * Un tramo del ciclo: un estado (trabajo o libre) que dura [days] días seguidos.
 *
 * [name] y [color] nulos significan "los del calendario": la etiqueta compartida de trabajo o de
 * libres y el color de trabajo o de libres del tema. Así un rol de dos tramos sin personalizar se
 * ve exactamente como antes de existir los tramos.
 *
 * @param color índice en la paleta de estados del tema (0 = trabajo, 1 = libre, 2.. adicionales).
 * @param hours horario opcional con el formato de [GuardHours.text], p. ej. "19:00–07:00".
 */
data class ShiftSegment(
    val days: Int,
    val isWork: Boolean,
    val name: String? = null,
    val color: Int? = null,
    val hours: String? = null
) {
    companion object {
        fun work(days: Int) = ShiftSegment(days, isWork = true)
        fun free(days: Int) = ShiftSegment(days, isWork = false)
        /** El rol clásico: N días de trabajo seguidos de M libres. */
        fun workAndFree(workDays: Int, freeDays: Int) = listOf(work(workDays), free(freeDays))
    }
}

/**
 * Un ciclo de tramos que se repite y su ancla: el tramo [anchorSegment] empieza el
 * [referenceDate]. Es independiente de las etiquetas compartidas del calendario.
 */
data class ShiftPattern(
    val segments: List<ShiftSegment>,
    val referenceDate: String,
    val anchorSegment: Int = 0
) {
    /** Rol de dos tramos: con [ReferenceType.FREE] la fecha es el primer día libre. */
    constructor(workDays: Int, freeDays: Int, referenceDate: String, referenceType: ReferenceType) : this(
        ShiftSegment.workAndFree(workDays, freeDays), referenceDate,
        if (referenceType == ReferenceType.WORK) 0 else 1
    )

    /** Días de trabajo por ciclo, sumando todos los tramos de trabajo. */
    val workDays: Int get() = segments.sumOf { if (it.isWork) it.days else 0 }

    /** Días libres por ciclo, sumando todos los tramos libres. */
    val freeDays: Int get() = segments.sumOf { if (it.isWork) 0 else it.days }

    val cycleDays: Int get() = segments.sumOf { it.days }

    /** Si el ancla cae en un tramo de trabajo o en uno libre. */
    val referenceType: ReferenceType
        get() = if (segments.getOrNull(anchorSegment)?.isWork != false) ReferenceType.WORK else ReferenceType.FREE

    /** Exactamente un tramo de trabajo seguido de uno libre: el rol de antes de los tramos. */
    val isClassic: Boolean
        get() = segments.size == 2 && segments[0].isWork && !segments[1].isWork
}

/** El patrón comienza en esta fecha, incluida, y termina al comenzar el siguiente cambio. */
data class ShiftChange(
    val effectiveFrom: String,
    val pattern: ShiftPattern
)
