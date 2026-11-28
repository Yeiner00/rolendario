package io.github.yeiner00.rolendario.ui.screens

import java.util.*

internal val localeCR = Locale.Builder().setLanguage("es").setRegion("CR").build()

/** Las 42 fechas de la cuadrícula del mes: empieza en domingo e incluye días vecinos. */
internal fun visibleGridDates(month: java.time.YearMonth): List<java.time.LocalDate> {
    val firstDay = month.atDay(1)
    val start = firstDay.minusDays((firstDay.dayOfWeek.value % 7).toLong())
    return List(42) { start.plusDays(it.toLong()) }
}
