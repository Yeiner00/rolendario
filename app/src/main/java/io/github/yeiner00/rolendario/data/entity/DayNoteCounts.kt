package io.github.yeiner00.rolendario.data.entity

/** Resumen del calendario, sin cargar el texto de todas las notas. */
data class DayNoteCounts(val notes: Int = 0, val reminders: Int = 0)

data class DatedDayNoteCounts(val date: String, val notes: Int, val reminders: Int)
