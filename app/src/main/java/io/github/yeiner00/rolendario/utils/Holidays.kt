package io.github.yeiner00.rolendario.utils

import android.content.Context
import android.telephony.TelephonyManager
import java.time.LocalDate
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/** Los feriados nacionales de un país, o ninguno. Buscar un día es una consulta en un mapa. */
class HolidayCalendar internal constructor(
    /** Código ISO del país, o null si la persona no quiere feriados. */
    val country: String?,
    private val days: Map<LocalDate, String>
) {
    fun nameOn(date: LocalDate): String? = days[date]

    override fun toString(): String = "HolidayCalendar(${country ?: "ninguno"})"

    companion object {
        val NONE = HolidayCalendar(null, emptyMap())
    }
}

/**
 * Feriados nacionales de Latinoamérica de habla hispana, España y Estados Unidos, de [HOLIDAY_FIRST_YEAR] a
 * [HOLIDAY_LAST_YEAR]. Las tablas las genera `scripts/generate_holidays.py`; cada país se lee
 * la primera vez que se pide.
 */
object Holidays {
    /** El país de siempre: quien ya usaba la app lo conserva al actualizar. */
    const val COSTA_RICA = "CR"

    /** Código → nombre en español, en orden alfabético por nombre. */
    val countries: Map<String, String> get() = HOLIDAY_COUNTRIES

    /** Los códigos de los países con feriados, en orden alfabético por su nombre en [locale]. */
    fun countryCodes(locale: Locale): List<String> {
        if (locale.language == SPANISH) return HOLIDAY_COUNTRIES.keys.toList()
        val collator = java.text.Collator.getInstance(locale)
        return HOLIDAY_COUNTRIES.keys.sortedWith(compareBy(collator) { nameOf(it, locale).orEmpty() })
    }

    private val cache = ConcurrentHashMap<String, HolidayCalendar>()

    fun isSupported(country: String?): Boolean = country != null && country in HOLIDAY_COUNTRIES

    /** Nombre del país: en español el de las tablas; en otro idioma, el que da el sistema. */
    fun nameOf(country: String?, locale: Locale = Locale.forLanguageTag("es-CR")): String? {
        val spanish = country?.let { HOLIDAY_COUNTRIES[it] } ?: return null
        if (locale.language == SPANISH) return spanish
        return Locale.Builder().setRegion(country).build().getDisplayCountry(locale).ifEmpty { spanish }
    }

    private const val SPANISH = "es"

    fun forCountry(country: String?): HolidayCalendar {
        if (!isSupported(country)) return HolidayCalendar.NONE
        return cache.getOrPut(country!!) { HolidayCalendar(country, parse(holidayTable(country).orEmpty())) }
    }

    internal fun parse(table: String): Map<LocalDate, String> {
        if (table.isEmpty()) return emptyMap()
        val entries = table.split('|')
        val days = HashMap<LocalDate, String>(entries.size * 2)
        for (entry in entries) {
            val date = LocalDate.of(entry.substring(0, 4).toInt(), entry.substring(4, 6).toInt(), entry.substring(6, 8).toInt())
            days[date] = entry.substring(9)
        }
        return days
    }
}

/**
 * El país del teléfono para elegir sus feriados, sin permisos ni Internet: primero el del chip,
 * luego el de la red celular y por último la región del sistema. Decide la primera pista que
 * exista; si es de un país sin tabla, no hay feriados (null).
 */
internal fun phoneCountry(simCountry: String?, networkCountry: String?, localeCountry: String?): String? {
    val clue = listOf(simCountry, networkCountry, localeCountry).firstOrNull { !it.isNullOrBlank() }
        ?.uppercase(Locale.ROOT) ?: return null
    return clue.takeIf { Holidays.isSupported(it) }
}

internal fun detectPhoneCountry(context: Context): String? {
    val telephony = runCatching { context.getSystemService(TelephonyManager::class.java) }.getOrNull()
    return phoneCountry(
        runCatching { telephony?.simCountryIso }.getOrNull(),
        runCatching { telephony?.networkCountryIso }.getOrNull(),
        Locale.getDefault().country
    )
}
