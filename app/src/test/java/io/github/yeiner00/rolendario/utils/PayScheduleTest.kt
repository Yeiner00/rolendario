package io.github.yeiner00.rolendario.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

/** Las reglas de "Mi pago": qué días marca cada una y cómo se adelantan a un día hábil. */
class PayScheduleTest {
    private val cr = Holidays.forCountry("CR")

    private fun mine(rule: MyPayRule, month: String, holidays: HolidayCalendar = cr) =
        PayCalendar(false, rule, holidays).myDatesIn(YearMonth.parse(month)).sorted().map { it.toString() }

    private val semimonthly = MyPayRule(MyPayKind.SEMIMONTHLY)

    @Test fun `quincenal se adelanta del sabado y del feriado al viernes`() {
        // 15 de agosto de 2026 es sábado; el 31 es lunes, Día de la Persona Negra.
        assertEquals(listOf("2026-08-14", "2026-08-28"), mine(semimonthly, "2026-08"))
        assertEquals(listOf("2026-08-15", "2026-08-31"), mine(semimonthly.copy(moveToWorkday = false), "2026-08"))
        // 15 de septiembre, Independencia, cae martes: se paga el lunes.
        assertEquals(listOf("2026-09-14", "2026-09-30"), mine(semimonthly, "2026-09"))
    }

    @Test fun `un pago adelantado puede caer en el mes anterior`() {
        val first = MyPayRule(MyPayKind.MONTHLY, day = 1)
        // 1 de noviembre es domingo: se paga el viernes 30 de octubre.
        assertEquals(listOf("2026-10-01", "2026-10-30"), mine(first, "2026-10"))
        // 1 de diciembre, Abolición del Ejército, es martes: se paga el lunes 30 de noviembre.
        assertEquals(listOf("2026-11-30"), mine(first, "2026-11"))
    }

    @Test fun `mensual en un dia que el mes no tiene usa el ultimo`() {
        val last = MyPayRule(MyPayKind.MONTHLY, day = 31, moveToWorkday = false)
        assertEquals(listOf("2027-02-28"), mine(last, "2027-02"))
        assertEquals(listOf("2027-04-30"), mine(last, "2027-04"))
        // Con el ajuste, el domingo 28 pasa al viernes 26.
        assertEquals(listOf("2027-02-26"), mine(last.copy(moveToWorkday = true), "2027-02", HolidayCalendar.NONE))
    }

    @Test fun `cada dos semanas cuenta hacia adelante y hacia atras desde el dia indicado`() {
        val rule = MyPayRule(MyPayKind.BIWEEKLY, anchor = LocalDate.of(2026, 12, 4))
        assertEquals(listOf("2026-11-06", "2026-11-20"), mine(rule, "2026-11", HolidayCalendar.NONE))
        assertEquals(listOf("2026-12-04", "2026-12-18"), mine(rule, "2026-12", HolidayCalendar.NONE))
        assertEquals(listOf("2027-01-01", "2027-01-15", "2027-01-29"), mine(rule, "2027-01", HolidayCalendar.NONE))
        // Con los feriados de Costa Rica, el 1 de enero pasa al 31 de diciembre.
        assertEquals(listOf("2026-12-04", "2026-12-18", "2026-12-31"), mine(rule, "2026-12"))
        assertFalse(rule.copy(anchor = null).isActive)
    }

    @Test fun `semanal marca cada viernes y salta Navidad y Año Nuevo`() {
        val rule = MyPayRule(MyPayKind.WEEKLY, weekday = DayOfWeek.FRIDAY)
        assertEquals(listOf("2026-12-04", "2026-12-11", "2026-12-18", "2026-12-25"), mine(rule, "2026-12", HolidayCalendar.NONE))
        // El viernes 1 de enero de 2027 también es feriado: ese pago llega el jueves 31.
        assertEquals(listOf("2026-12-04", "2026-12-11", "2026-12-18", "2026-12-24", "2026-12-31"), mine(rule, "2026-12"))
    }

    @Test fun `el pago propio y el del Gobierno el mismo dia muestran los dos`() {
        val pays = PayCalendar(true, MyPayRule(MyPayKind.MONTHLY, day = 24), cr)
        assertEquals("Segunda quincena; Mi pago", pays.nameOn(LocalDate.of(2026, 12, 24)))
        assertEquals("Primera quincena", pays.nameOn(LocalDate.of(2026, 12, 14)))
        assertEquals("Mi pago", pays.nameOn(LocalDate.of(2026, 11, 24)))
        assertNull(pays.nameOn(LocalDate.of(2026, 12, 23)))
    }

    @Test fun `la leyenda sabe si el mes tiene pagos`() {
        val government = PayCalendar(true, MyPayRule.NONE, cr)
        assertTrue(government.hasAnyIn(YearMonth.of(2027, 1)))
        assertFalse(government.hasAnyIn(YearMonth.of(PayDayConfig.years.last() + 1, 1)))
        assertTrue(PayCalendar(true, semimonthly, cr).hasAnyIn(YearMonth.of(PayDayConfig.years.last() + 1, 1)))
        assertTrue(PayCalendar(false, MyPayRule.NONE, cr).isEmpty)
        assertFalse(PayCalendar(false, MyPayRule.NONE, cr).hasAnyIn(YearMonth.of(2027, 1)))
    }

    @Test fun `los proximos pagos sirven de ejemplo`() {
        assertEquals(
            listOf(LocalDate.of(2026, 12, 15), LocalDate.of(2026, 12, 31), LocalDate.of(2027, 1, 15)),
            PayCalendar(false, semimonthly, cr).nextMyPays(LocalDate.of(2026, 12, 9), 3)
        )
        assertEquals(emptyList<LocalDate>(), PayCalendar(true, MyPayRule.NONE, cr).nextMyPays(LocalDate.of(2026, 12, 9), 3))
    }
}
