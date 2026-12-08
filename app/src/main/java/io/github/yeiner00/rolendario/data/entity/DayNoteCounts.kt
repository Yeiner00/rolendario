package io.github.yeiner00.rolendario.data.entity

/**
 * Resumen del calendario, sin cargar el texto de todas las notas. [marks] son las marcas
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
 * Una fila de la consulta del calendario: [marks] separa cada marca con [MARK_SEPARATOR] y,
 * dentro de cada una, el id de su horario con [HOURS_SEPARATOR].
 */
data class DatedDayNoteCounts(val date: String, val notes: Int, val reminders: Int, val marks: String? = null) {
    fun toCounts() = DayNoteCounts(notes, reminders, marks?.split(MARK_SEPARATOR).orEmpty()
        .map { DayMark(it.substringBefore(HOURS_SEPARATOR), it.substringAfter(HOURS_SEPARATOR, "").ifEmpty { null }) }
        .distinctBy { it.id }.sortedBy { it.id })

    companion object {
        // Ni los ids de marca ("DAY", "NIGHT" o los que genera la app) ni los horarios llevan estos caracteres.
        const val MARK_SEPARATOR = "\u001F"
        const val HOURS_SEPARATOR = "\u001E"
    }
}
