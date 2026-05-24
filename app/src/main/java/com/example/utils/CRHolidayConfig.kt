package com.example.utils

import java.time.LocalDate
import java.time.Month

object CRHolidayConfig {
    /**
     * Returns the name of the official Costa Rican holiday if the date is a holiday in 2026,
     * or null if it's a regular day.
     */
    fun getHolidayForDate(date: LocalDate): String? {
        // We only calculate for year 2026 as per specification, but we can make it year-agnostic where possible.
        val month = date.month
        val day = date.dayOfMonth

        return when {
            month == Month.JANUARY && day == 1 -> "Año Nuevo"
            month == Month.APRIL && day == 11 -> "Batalla de Rivas"
            month == Month.APRIL && day == 16 -> "Jueves Santo"
            month == Month.APRIL && day == 17 -> "Viernes Santo"
            month == Month.MAY && day == 1 -> "Día del Trabajo"
            month == Month.JULY && day == 25 -> "Anexión del Partido de Nicoya"
            month == Month.AUGUST && day == 2 -> "Virgen de los Ángeles"
            month == Month.AUGUST && day == 15 -> "Día de la Madre"
            month == Month.SEPTEMBER && day == 15 -> "Independencia de Costa Rica"
            month == Month.DECEMBER && day == 25 -> "Navidad"
            else -> null
        }
    }

    /**
     * Returns a list of all official holidays of Costa Rica in 2026 for descriptive display.
     */
    fun get2026Holidays(): List<Pair<String, LocalDate>> {
        return listOf(
            "Año Nuevo" to LocalDate.of(2026, 1, 1),
            "Batalla de Rivas" to LocalDate.of(2026, 4, 11),
            "Jueves Santo" to LocalDate.of(2026, 4, 16),
            "Viernes Santo" to LocalDate.of(2026, 4, 17),
            "Día del Trabajo" to LocalDate.of(2026, 5, 1),
            "Anexión del Partido de Nicoya" to LocalDate.of(2026, 7, 25),
            "Virgen de los Ángeles" to LocalDate.of(2026, 8, 2),
            "Día de la Madre" to LocalDate.of(2026, 8, 15),
            "Independencia de Costa Rica" to LocalDate.of(2026, 9, 15),
            "Navidad" to LocalDate.of(2026, 12, 25)
        )
    }
}
