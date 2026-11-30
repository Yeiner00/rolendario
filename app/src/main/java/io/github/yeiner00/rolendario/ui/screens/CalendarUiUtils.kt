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

private val ShortMonths = listOf("ene", "feb", "mar", "abr", "may", "jun", "jul", "ago", "sep", "oct", "nov", "dic")

/**
 * Fecha del panel del día: "Lunes 30 nov". El año solo aparece si no es el
 * actual ("Martes 5 ene 2027"). Abreviaturas fijas de tres letras: las de Java
 * para Costa Rica usan "set." y "sept.".
 */
internal fun shortDayLabel(date: java.time.LocalDate, currentYear: Int): String {
    val weekday = date.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, localeCR)
        .replaceFirstChar { it.titlecase(localeCR) }
    val base = "$weekday ${date.dayOfMonth} ${ShortMonths[date.monthValue - 1]}"
    return if (date.year == currentYear) base else "$base ${date.year}"
}
