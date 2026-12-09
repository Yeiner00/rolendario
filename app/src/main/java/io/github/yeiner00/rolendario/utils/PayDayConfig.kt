package io.github.yeiner00.rolendario.utils

import java.time.LocalDate
import java.time.Month
import java.time.Month.*

/**
 * Fechas oficiales de pago del Gobierno de Costa Rica (Activos MEP), una tabla por año.
 *
 * Para añadir un año, copiar el bloque de [PAY_DATES], cambiar el año y poner las
 * fechas publicadas. PayDayConfigTest comprueba que cada año tenga sus 24 quincenas,
 * el salario escolar y el aguinaldo.
 */
object PayDayConfig {
    const val FIRST_PAY = "Primera quincena"
    const val SECOND_PAY = "Segunda quincena"
    const val SCHOOL_SALARY = "Salario Escolar"
    const val AGUINALDO = "Aguinaldo"

    private val PAY_DATES: Map<Int, Map<LocalDate, String>> = listOf(
        // Tesorería Nacional, "Calendario de Salarios y Pensiones 2026" (04/12/2025).
        payYear(2026) {
            quincenas(JANUARY, 13, 28)
            quincenas(FEBRUARY, 13, 25)
            quincenas(MARCH, 13, 26)
            quincenas(APRIL, 14, 27)
            quincenas(MAY, 14, 27)
            quincenas(JUNE, 12, 26)
            quincenas(JULY, 14, 28)
            quincenas(AUGUST, 14, 26)
            quincenas(SEPTEMBER, 14, 28)
            quincenas(OCTOBER, 14, 28)
            quincenas(NOVEMBER, 13, 26)
            quincenas(DECEMBER, 14, 24)
            pay(JANUARY, 23, SCHOOL_SALARY)
            pay(DECEMBER, 4, AGUINALDO)
        },
        // Tesorería Nacional, "Calendario de Salarios y Pensiones 2027" (10/11/2026).
        payYear(2027) {
            quincenas(JANUARY, 13, 27)
            quincenas(FEBRUARY, 12, 24)
            quincenas(MARCH, 12, 24)
            quincenas(APRIL, 14, 27)
            quincenas(MAY, 14, 27)
            quincenas(JUNE, 14, 28)
            quincenas(JULY, 14, 27)
            quincenas(AUGUST, 13, 26)
            quincenas(SEPTEMBER, 14, 28)
            quincenas(OCTOBER, 14, 27)
            quincenas(NOVEMBER, 12, 26)
            quincenas(DECEMBER, 14, 24)
            pay(JANUARY, 25, SCHOOL_SALARY)
            pay(DECEMBER, 6, AGUINALDO)
        },
    ).associateBy({ it.year }, { it.dates })

    /** Años con fechas publicadas, en orden. */
    val years: List<Int> = PAY_DATES.keys.sorted()

    fun getPayInfo(date: LocalDate): String? = PAY_DATES[date.year]?.get(date)

    fun hasPayDates(year: Int): Boolean = year in PAY_DATES

    internal fun datesOf(year: Int): Map<LocalDate, String> = PAY_DATES[year].orEmpty()

    private class PayYear(val year: Int) {
        val dates = linkedMapOf<LocalDate, String>()

        fun quincenas(month: Month, first: Int, second: Int) {
            pay(month, first, FIRST_PAY)
            pay(month, second, SECOND_PAY)
        }

        fun pay(month: Month, day: Int, label: String) {
            val date = LocalDate.of(year, month, day)
            check(dates.put(date, label) == null) { "Fecha de pago repetida: $date" }
        }
    }

    private fun payYear(year: Int, build: PayYear.() -> Unit) = PayYear(year).apply(build)
}
