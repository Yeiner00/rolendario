package io.github.yeiner00.rolendario.data.entity

/**
 * Resumen de un día para el calendario ([toDayNoteCounts]). [marks] son las marcas
 * registradas ese día, una por id y en orden estable; el orden del catálogo lo aplica
 * quien las dibuja.
 */
data class DayNoteCounts(val notes: Int = 0, val reminders: Int = 0, val marks: List<DayMark> = emptyList()) {
    val hasNotes get() = notes + reminders > 0
    /** La guardia de oficial del día, si hay: la usan los estilos de celda sin insignias. */
    val guard: GuardShift? get() = marks.firstNotNullOfOrNull { GuardShift.parse(it.id) }
}

/** Una marca registrada en un día y el horario con que se registró ([GuardHours.text]). */
data class DayMark(val id: String, val hours: String? = null) {
    /** El horario que se muestra: el guardado o, en una guardia sin horario, el original del turno. */
    val hoursText: String? get() = hours ?: GuardShift.parse(id)?.hours
}

/**
 * El resumen de un día a partir de sus apuntes: las marcas no cuentan como notas y cada una
 * aparece una sola vez, en orden estable por id.
 */
fun List<DayNote>.toDayNoteCounts() = DayNoteCounts(
    notes = count { it.reminderTime == null && !it.isMark },
    reminders = count { it.reminderTime != null },
    marks = mapNotNull { note -> note.markId?.let { DayMark(it, note.markHours?.ifEmpty { null }) } }
        .distinctBy { it.id }.sortedBy { it.id }
)
