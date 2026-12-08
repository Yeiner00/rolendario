package io.github.yeiner00.rolendario.data.entity

/**
 * Resumen del calendario, sin cargar el texto de todas las notas. [marks] son los ids de las
 * marcas registradas ese día, sin repetir y en orden estable; el orden del catálogo lo aplica
 * quien las dibuja.
 */
data class DayNoteCounts(val notes: Int = 0, val reminders: Int = 0, val marks: List<String> = emptyList()) {
    val hasNotes get() = notes + reminders > 0
    /** La guardia de oficial del día, si hay; la interfaz de guardias aún muestra una sola. */
    val guard: GuardShift? get() = marks.firstNotNullOfOrNull(GuardShift::parse)
}

/** Una fila de la consulta del calendario: [marks] separa los ids con [MARK_SEPARATOR]. */
data class DatedDayNoteCounts(val date: String, val notes: Int, val reminders: Int, val marks: String? = null) {
    fun toCounts() = DayNoteCounts(notes, reminders, marks?.split(MARK_SEPARATOR)?.distinct()?.sorted().orEmpty())

    companion object {
        // Los ids de marca son "DAY", "NIGHT" o los que genera la app: nunca llevan este carácter.
        const val MARK_SEPARATOR = "\u001F"
    }
}
