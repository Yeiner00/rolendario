package io.github.yeiner00.rolendario.ui.screens

import io.github.yeiner00.rolendario.data.entity.DefaultLabels
import android.content.res.Resources
import io.github.yeiner00.rolendario.R
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * El idioma de los textos de la app, para nombres de días y meses, mayúsculas y orden alfabético.
 * Sigue al de los recursos: si el teléfono está en un idioma sin traducción, Android muestra los
 * textos en español y las fechas también van en español.
 */
internal object AppLocale {
    private val SPANISH: Locale = Locale.Builder().setLanguage("es").setRegion("CR").build()

    @Volatile
    var current: Locale = SPANISH
        private set

    /** Lo llama MainActivity al crearse; un cambio de idioma recrea la actividad. */
    /** Al arrancar la actividad: idioma de fechas y nombres de los tramos sin nombre propio. */
    fun update(resources: Resources) {
        current = resolve(resources)
        DefaultLabels.update(resources.getString(R.string.label_work), resources.getString(R.string.label_free))
    }

    /** El de los textos (es-CR o en-US), o el del sistema si es del mismo idioma (en-GB…). */
    fun resolve(resources: Resources): Locale {
        val text = Locale.forLanguageTag(resources.getString(R.string.locale_tag))
        val system = resources.configuration.locales[0]
        return if (system != null && system.language == text.language && system.country.isNotEmpty()) system else text
    }
}

internal val appLocale: Locale get() = AppLocale.current

private val formatters = ConcurrentHashMap<Pair<String, Locale>, DateTimeFormatter>()

/** Formato de fecha con el idioma de la app. Se crea una vez por patrón e idioma. */
internal fun appDateFormat(pattern: String): DateTimeFormatter {
    val locale = appLocale
    return formatters.getOrPut(pattern to locale) { DateTimeFormatter.ofPattern(pattern, locale) }
}

/** Las 42 fechas de la cuadrícula del mes: empieza en domingo e incluye días vecinos. */
internal fun visibleGridDates(month: java.time.YearMonth): List<LocalDate> {
    val firstDay = month.atDay(1)
    val start = firstDay.minusDays((firstDay.dayOfWeek.value % 7).toLong())
    return List(42) { start.plusDays(it.toLong()) }
}

/** Semanas que muestra el mes: la sexta solo aparece si contiene días suyos. */
internal fun monthRowCount(month: java.time.YearMonth): Int =
    if (month.atEndOfMonth() >= weekStartOf(month.atDay(1)).plusDays(35)) 6 else 5

/**
 * Distancia del día marcado respecto de hoy, para el encabezado: "En 20 días",
 * "Hace 3 días", "Mañana" o "Ayer". Hoy no lleva texto. Con [compact] se acorta
 * "días" a "d" para pantallas estrechas.
 */
internal fun relativeDayLabel(resources: Resources, date: LocalDate, today: LocalDate, compact: Boolean = false): String? {
    val days = java.time.temporal.ChronoUnit.DAYS.between(today, date)
    return when {
        days == 0L -> null
        days == 1L -> resources.getString(R.string.day_tomorrow)
        days == -1L -> resources.getString(R.string.day_yesterday)
        compact && days > 0 -> resources.getString(R.string.day_in_compact, days)
        compact -> resources.getString(R.string.day_ago_compact, -days)
        days > 0 -> resources.getQuantityString(R.plurals.day_in, days.toInt(), days)
        else -> resources.getQuantityString(R.plurals.day_ago, (-days).toInt(), -days)
    }
}

/**
 * Fecha del panel del día: "Lunes 30 nov". El año solo aparece si no es el
 * actual ("Martes 5 ene 2027"). Abreviaturas fijas de tres letras: las de Java
 * para Costa Rica usan "set." y "sept.".
 */
internal fun shortDayLabel(resources: Resources, date: LocalDate, currentYear: Int): String {
    val locale = AppLocale.resolve(resources)
    val weekday = date.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, locale)
        .replaceFirstChar { it.titlecase(locale) }
    val month = resources.getStringArray(R.array.months_short_lower)[date.monthValue - 1]
    val base = resources.getString(R.string.short_day_label, weekday, date.dayOfMonth, month)
    return if (date.year == currentYear) base else resources.getString(R.string.short_day_label_year, base, date.year)
}
