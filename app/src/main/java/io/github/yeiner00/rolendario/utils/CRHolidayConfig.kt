package io.github.yeiner00.rolendario.utils

import java.time.LocalDate
import java.time.Month

object CRHolidayConfig {
    private val easterCache = mutableMapOf<Int, LocalDate>()
    private val lock = Any()

    private fun easterSundayCached(year: Int): LocalDate {
        synchronized(lock) {
            easterCache[year]?.let { return it }
            val computed = calculateEasterSunday(year)
            // Cache acotado: solo últimos 5 años para no crecer sin límite
            if (easterCache.size >= 5) easterCache.clear()
            easterCache[year] = computed
            return computed
        }
    }

    fun getHolidayForDate(date: LocalDate): String? {
        val month = date.month
        val day = date.dayOfMonth

        // Feriados fijos primero: evita calcular Pascua en ~90% de los días.
        when {
            month == Month.JANUARY && day == 1 -> return "Año Nuevo"
            month == Month.APRIL && day == 11 -> return "Día de Juan Santamaría"
            month == Month.MAY && day == 1 -> return "Día del Trabajo"
            month == Month.JULY && day == 25 -> return "Anexión del Partido de Nicoya"
            month == Month.AUGUST && day == 2 -> return "Virgen de los Ángeles"
            month == Month.AUGUST && day == 15 -> return "Día de la Madre"
            month == Month.AUGUST && day == 31 -> return "Día de la Persona Negra y la Cultura Afrocostarricense"
            month == Month.SEPTEMBER && day == 15 -> return "Independencia de Costa Rica"
            month == Month.DECEMBER && day == 1 -> return "Abolición del Ejército"
            month == Month.DECEMBER && day == 25 -> return "Navidad"
        }
        // Movibles solo en Mar/Abr (Semana Santa)
        if (month == Month.MARCH || month == Month.APRIL) {
            val easterSunday = easterSundayCached(date.year)
            val holyThursday = easterSunday.minusDays(3)
            val goodFriday = easterSunday.minusDays(2)
            if (date == holyThursday) return "Jueves Santo"
            if (date == goodFriday) return "Viernes Santo"
        }
        return null
    }

    private fun calculateEasterSunday(year: Int): LocalDate {
        val a = year % 19
        val b = year / 100
        val c = year % 100
        val d = b / 4
        val e = b % 4
        val f = (b + 8) / 25
        val g = (b - f + 1) / 3
        val h = (19 * a + b - d - g + 15) % 30
        val i = c / 4
        val k = c % 4
        val l = (32 + 2 * e + 2 * i - h - k) % 7
        val m = (a + 11 * h + 22 * l) / 451
        val month = (h + l - 7 * m + 114) / 31
        val day = ((h + l - 7 * m + 114) % 31) + 1
        return LocalDate.of(year, month, day)
    }
}
