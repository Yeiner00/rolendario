package io.github.yeiner00.rolendario.data.entity

/**
 * Resumen de un día para el calendario ([toDayNoteCounts]). [marks] son las marcas
 * registradas ese día, una por id y en orden estable; el orden del catálogo lo aplica
 * quien las dibuja.
 */
data class DayNoteCounts(val notes: Int = 0, val reminders: Int = 0, val marks: List<DayMark> = emptyList()) {
    /** La guardia de oficial del día, si hay: la usan los estilos de celda sin insignias. */
    val guard: GuardShift? get() = marks.firstNotNullOfOrNull { GuardShift.parse(it.id) }
}

/** Una marca registrada en un día y el horario con que se registró ([GuardHours.text]). */
data class DayMark(val id: String, val hours: String? = null) {
    /** Una guardia sin horario tampoco debe anunciar horas en TalkBack. */
    val hoursText: String? get() = hours
}

/**
 * El resumen de un día a partir de sus apuntes: las marcas no cuentan como notas ni como
 * recordatorios, aunque tengan aviso, y cada una aparece una sola vez, en orden estable por id.
 */
fun List<DayNote>.toDayNoteCounts() = DayNoteCounts(
    notes = count { !it.isMark && (it.reminderTime == null || it.delivered) },
    reminders = count { !it.isMark && it.reminderTime != null && !it.delivered },
    marks = mapNotNull { note -> note.markId?.let { DayMark(it, note.markHours?.ifEmpty { null }) } }
        .distinctBy { it.id }.sortedBy { it.id }
)
