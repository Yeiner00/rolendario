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
    ).associateBy({ it.year }, { it.dates })

    /** Años con fechas publicadas, en orden. */
    val years: List<Int> = PAY_DATES.keys.sorted()

    fun getPayInfo(date: LocalDate): String? = PAY_DATES[date.year]?.get(date)

    fun hasPayDates(year: Int): Boolean = year in PAY_DATES

    /** Año posterior al último publicado: sus fechas todavía no están en la app. */
    fun isPending(year: Int): Boolean = years.isNotEmpty() && year > years.last()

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
