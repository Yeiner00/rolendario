package io.github.yeiner00.rolendario.ui.screens

import java.util.*

internal val localeCR = Locale.Builder().setLanguage("es").setRegion("CR").build()

/** Las 42 fechas de la cuadrícula del mes: empieza en domingo e incluye días vecinos. */
internal fun visibleGridDates(month: java.time.YearMonth): List<java.time.LocalDate> {
    val firstDay = month.atDay(1)
    val start = firstDay.minusDays((firstDay.dayOfWeek.value % 7).toLong())
    return List(42) { start.plusDays(it.toLong()) }
}

/**
 * Distancia del día marcado respecto de hoy, para el encabezado: "En 20 días",
 * "Hace 3 días", "Mañana" o "Ayer". Hoy no lleva texto. Con [compact] se acorta
 * "días" a "d" para pantallas estrechas.
 */
internal fun relativeDayLabel(date: java.time.LocalDate, today: java.time.LocalDate, compact: Boolean = false): String? {
    val days = java.time.temporal.ChronoUnit.DAYS.between(today, date)
    val unit = if (compact) "d" else "días"
    return when {
        days == 0L -> null
        days == 1L -> "Mañana"
        days == -1L -> "Ayer"
        days > 0 -> "En $days $unit"
        else -> "Hace ${-days} $unit"
    }
}
