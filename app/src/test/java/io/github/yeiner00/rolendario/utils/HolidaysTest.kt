package io.github.yeiner00.rolendario.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class HolidaysTest {
    private val cr = Holidays.forCountry("CR")

    @Test fun `costa rica da los mismos feriados que la app calculaba, desde 2025`() {
        for (year in 2025..HOLIDAY_LAST_YEAR) {
            var date = LocalDate.of(year, 1, 1)
            while (date.year == year) {
                val legacy = LegacyCRHolidays.getHolidayForDate(date)
                val names = cr.nameOn(date)?.split("; ")
                // Si dos feriados coinciden (Juan Santamaría en Viernes Santo, 2031) la tabla dice
                // los dos; la app vieja solo el primero.
                assertEquals(date.toString(), legacy != null, names != null)
                if (legacy != null) assertTrue("$date: $names", legacy in names!!)
                date = date.plusDays(1)
            }
        }
    }

    @Test fun `entre 2020 y 2024 costa rica trasladaba feriados al lunes`() {
        // Ley 9875: el 25 de julio de 2021 (domingo) se celebró el lunes 26.
        assertNull(cr.nameOn(LocalDate.of(2021, 7, 25)))
        assertEquals("Anexión del Partido de Nicoya (trasladado)", cr.nameOn(LocalDate.of(2021, 7, 26)))
    }

    @Test fun `cada pais tiene sus propios feriados en espanol`() {
        val ni = Holidays.forCountry("NI")
        assertEquals("Batalla de San Jacinto", ni.nameOn(LocalDate.of(2027, 9, 14)))
        assertNull(cr.nameOn(LocalDate.of(2027, 9, 14)))
        // México mueve la Constitución al primer lunes de febrero.
        assertEquals("Día de la Constitución", Holidays.forCountry("MX").nameOn(LocalDate.of(2027, 2, 1)))
        assertNull(ni.nameOn(LocalDate.of(2027, 4, 11)))
    }

    @Test fun `todos los paises tienen feriados en cada anio de la tabla`() {
        assertEquals(20, Holidays.countries.size)
        for (country in Holidays.countries.keys) {
            val table = holidayTable(country)!!.split('|').groupingBy { it.take(4).toInt() }.eachCount()
            for (year in HOLIDAY_FIRST_YEAR..HOLIDAY_LAST_YEAR) {
                assertTrue("$country $year: ${table[year]}", (table[year] ?: 0) >= 5)
            }
        }
    }

    @Test fun `la lista de paises va en orden alfabetico y sin puerto rico`() {
        val names = Holidays.countries.values.toList()
        assertEquals(names.sortedWith(java.text.Collator.getInstance(java.util.Locale.forLanguageTag("es"))), names)
        assertFalse(Holidays.isSupported("PR"))
        assertEquals("Costa Rica", Holidays.nameOf("CR"))
    }

    @Test fun `estados unidos trae sus feriados federales en ingles`() {
        val us = Holidays.forCountry("US")
        assertEquals("Independence Day", us.nameOn(LocalDate.of(2026, 7, 4)))
        assertEquals("Thanksgiving Day", us.nameOn(LocalDate.of(2026, 11, 26)))
        assertEquals("Estados Unidos", Holidays.nameOf("US"))
    }

    @Test fun `en ingles los paises llevan su nombre en ingles y en ese orden`() {
        val english = java.util.Locale.US
        assertEquals("United States", Holidays.nameOf("US", english))
        assertEquals("Spain", Holidays.nameOf("ES", english))
        val names = Holidays.countryCodes(english).map { Holidays.nameOf(it, english) }
        assertEquals(names.sortedWith(java.text.Collator.getInstance(english)), names)
        assertEquals(Holidays.countries.keys, Holidays.countryCodes(english).toSet())
    }

    @Test fun `un pais sin tabla o ninguno no tiene feriados`() {
        assertSame(HolidayCalendar.NONE, Holidays.forCountry(null))
        assertSame(HolidayCalendar.NONE, Holidays.forCountry("PR"))
        assertNull(HolidayCalendar.NONE.nameOn(LocalDate.of(2027, 1, 1)))
        assertSame(cr, Holidays.forCountry("CR"))
    }

    @Test fun `el pais del telefono sale del chip, luego de la red y luego de la region`() {
        assertEquals("NI", phoneCountry("ni", "cr", "MX"))
        assertEquals("CR", phoneCountry("", "cr", "MX"))
        assertEquals("MX", phoneCountry(null, " ", "MX"))
        // La primera pista decide: un chip de Puerto Rico no cae a la región del sistema.
        assertNull(phoneCountry("pr", "", "MX"))
        assertEquals("US", phoneCountry("us", "", "MX"))
        assertNull(phoneCountry(null, null, ""))
        assertTrue(Holidays.isSupported(phoneCountry("es", null, null)))
    }
}
