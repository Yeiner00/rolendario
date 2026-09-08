package com.example.utils

import java.time.LocalDate
import java.time.Month

/** Fechas oficiales de pago 2026 (Activos MEP): tabla fija, sin DB. */
object PayDayConfig {
    const val PAY_YEAR = 2026
    const val FIRST_PAY = "Activos · primera quincena"
    const val SECOND_PAY = "Activos · segunda quincena"

    fun getPayInfo(date: LocalDate): String? {
        if (date.year != PAY_YEAR) return null
        val day = date.dayOfMonth
        return when (date.month) {
            Month.JANUARY -> when (day) {
                13 -> FIRST_PAY
                28 -> SECOND_PAY
                23 -> "Salario Escolar"
                else -> null
            }
            Month.FEBRUARY -> when (day) { 13 -> FIRST_PAY; 25 -> SECOND_PAY; else -> null }
            Month.MARCH -> when (day) { 13 -> FIRST_PAY; 26 -> SECOND_PAY; else -> null }
            Month.APRIL -> when (day) { 14 -> FIRST_PAY; 27 -> SECOND_PAY; else -> null }
            Month.MAY -> when (day) { 14 -> FIRST_PAY; 27 -> SECOND_PAY; else -> null }
            Month.JUNE -> when (day) { 12 -> FIRST_PAY; 26 -> SECOND_PAY; else -> null }
            Month.JULY -> when (day) { 14 -> FIRST_PAY; 28 -> SECOND_PAY; else -> null }
            Month.AUGUST -> when (day) { 14 -> FIRST_PAY; 26 -> SECOND_PAY; else -> null }
            Month.SEPTEMBER -> when (day) { 14 -> FIRST_PAY; 28 -> SECOND_PAY; else -> null }
            Month.OCTOBER -> when (day) { 14 -> FIRST_PAY; 28 -> SECOND_PAY; else -> null }
            Month.NOVEMBER -> when (day) { 13 -> FIRST_PAY; 26 -> SECOND_PAY; else -> null }
            Month.DECEMBER -> when (day) {
                14 -> FIRST_PAY
                24 -> SECOND_PAY
                4 -> "Aguinaldo"
                else -> null
            }
        }
    }
}
