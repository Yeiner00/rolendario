package com.example.utils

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

    fun getMandatoryPaidHolidayForDate(date: LocalDate): String? {
        val month = date.month
        val day = date.dayOfMonth

        val isFixedMandatory = when {
            month == Month.JANUARY && day == 1 -> true
            month == Month.APRIL && day == 11 -> true
            month == Month.MAY && day == 1 -> true
            month == Month.JULY && day == 25 -> true
            month == Month.AUGUST && day == 15 -> true
            month == Month.SEPTEMBER && day == 15 -> true
            month == Month.DECEMBER && day == 25 -> true
            else -> false
        }
        if (isFixedMandatory) return getHolidayForDate(date)
        // Movibles solo Mar/Abr
        if (month == Month.MARCH || month == Month.APRIL) {
            val easterSunday = easterSundayCached(date.year)
            if (date == easterSunday.minusDays(3) || date == easterSunday.minusDays(2)) {
                return getHolidayForDate(date)
            }
        }
        return null
    }

    fun get2026Holidays(): List<Pair<String, LocalDate>> {
        return getHolidaysForYear(2026)
    }

    fun getHolidaysForYear(year: Int): List<Pair<String, LocalDate>> {
        val easterSunday = easterSundayCached(year)
        return listOf(
            "Año Nuevo" to LocalDate.of(year, 1, 1),
            "Jueves Santo" to easterSunday.minusDays(3),
            "Viernes Santo" to easterSunday.minusDays(2),
            "Día de Juan Santamaría" to LocalDate.of(year, 4, 11),
            "Día del Trabajo" to LocalDate.of(year, 5, 1),
            "Anexión del Partido de Nicoya" to LocalDate.of(year, 7, 25),
            "Virgen de los Ángeles" to LocalDate.of(year, 8, 2),
            "Día de la Madre" to LocalDate.of(year, 8, 15),
            "Día de la Persona Negra y la Cultura Afrocostarricense" to LocalDate.of(year, 8, 31),
            "Independencia de Costa Rica" to LocalDate.of(year, 9, 15),
            "Abolición del Ejército" to LocalDate.of(year, 12, 1),
            "Navidad" to LocalDate.of(year, 12, 25)
        ).sortedBy { it.second }
    }

    fun getMandatoryPaidHolidaysForYear(year: Int): List<Pair<String, LocalDate>> {
        return getHolidaysForYear(year)
            .filter { (_, date) -> getMandatoryPaidHolidayForDate(date) != null }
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
