package io.github.yeiner00.rolendario.utils

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import java.util.concurrent.ConcurrentHashMap

/** Cada cuánto cobra la persona, si lo indicó en Más opciones → Pagos. */
enum class MyPayKind { NONE, SEMIMONTHLY, MONTHLY, BIWEEKLY, WEEKLY }

/**
 * La regla de "Mi pago": con ella la app calcula todas las fechas, sin tablas que actualizar.
 *
 * - [MyPayKind.SEMIMONTHLY]: el 15 y el último día de cada mes.
 * - [MyPayKind.MONTHLY]: el día [day]; si el mes es más corto, su último día.
 * - [MyPayKind.BIWEEKLY]: cada 14 días contando desde [anchor], hacia adelante y hacia atrás.
 * - [MyPayKind.WEEKLY]: cada [weekday].
 *
 * Con [moveToWorkday], la fecha que cae en sábado, domingo o feriado se adelanta al día hábil anterior.
 */
data class MyPayRule(
    val kind: MyPayKind = MyPayKind.NONE,
    val day: Int = 15,
    val anchor: LocalDate? = null,
    val weekday: DayOfWeek = DayOfWeek.FRIDAY,
    val moveToWorkday: Boolean = true
) {
    val isActive: Boolean get() = kind != MyPayKind.NONE && (kind != MyPayKind.BIWEEKLY || anchor != null)

    /** Las fechas de la regla que caen en [month], antes de moverlas a un día hábil. */
    internal fun rawDatesIn(month: YearMonth): List<LocalDate> = when (kind) {
        MyPayKind.NONE -> emptyList()
        MyPayKind.SEMIMONTHLY -> listOf(month.atDay(15), month.atEndOfMonth())
        MyPayKind.MONTHLY -> listOf(month.atDay(day.coerceIn(1, month.lengthOfMonth())))
        MyPayKind.BIWEEKLY -> anchor?.let { everyNDays(it, 14, month) }.orEmpty()
        MyPayKind.WEEKLY -> {
            val first = month.atDay(1)
            everyNDays(first.plusDays(Math.floorMod(weekday.value - first.dayOfWeek.value, 7).toLong()), 7, month)
        }
    }

    private fun everyNDays(anchor: LocalDate, n: Long, month: YearMonth): List<LocalDate> {
        val start = month.atDay(1)
        var date = start.plusDays(Math.floorMod(ChronoUnit.DAYS.between(start, anchor), n))
        return buildList {
            while (!date.isAfter(month.atEndOfMonth())) { add(date); date = date.plusDays(n) }
        }
    }

    companion object {
        val NONE = MyPayRule()
    }
}

/**
 * Los pagos que pinta el calendario: los del Gobierno de Costa Rica, si están activos, y los de
 * "Mi pago". Si caen el mismo día se muestran los dos nombres.
 */
class PayCalendar(
    val government: Boolean,
    val rule: MyPayRule,
    private val holidays: HolidayCalendar
) {
    val isEmpty: Boolean get() = !government && !rule.isActive

    private val myDates = ConcurrentHashMap<YearMonth, Set<LocalDate>>()

    fun nameOn(date: LocalDate): String? {
        val official = if (government) PayDayConfig.getPayInfo(date) else null
        val mine = if (rule.isActive && date in myDatesIn(YearMonth.from(date))) MY_PAY else null
        return listOfNotNull(official, mine).joinToString("; ").ifEmpty { null }
    }

    /** Si [month] tiene algún pago: la leyenda solo muestra "Pago" cuando hay alguno. */
    fun hasAnyIn(month: YearMonth): Boolean =
        (government && PayDayConfig.datesOf(month.year).keys.any { YearMonth.from(it) == month }) ||
            (rule.isActive && myDatesIn(month).isNotEmpty())

    internal fun myDatesIn(month: YearMonth): Set<LocalDate> = myDates.getOrPut(month) {
        // Mover a un día hábil solo adelanta la fecha: un pago del mes siguiente puede caer en este.
        listOf(month, month.plusMonths(1)).flatMap(rule::rawDatesIn)
            .map { if (rule.moveToWorkday) previousWorkday(it) else it }
            .filter { YearMonth.from(it) == month }
            .toSet()
    }

    /** Los próximos [count] pagos de "Mi pago" desde [from], incluido: el ejemplo de Más opciones → Pagos. */
    fun nextMyPays(from: LocalDate, count: Int): List<LocalDate> {
        if (!rule.isActive) return emptyList()
        val found = mutableListOf<LocalDate>()
        var month = YearMonth.from(from)
        // Un año alcanza de sobra para cualquier regla; evita girar sin fin si algo no cuadra.
        repeat(13) {
            found += myDatesIn(month).filter { !it.isBefore(from) }.sorted()
            if (found.size >= count) return found.take(count)
            month = month.plusMonths(1)
        }
        return found
    }

    private fun previousWorkday(date: LocalDate): LocalDate {
        var day = date
        // El tope evita un bucle sin fin con una tabla de feriados rara; en la práctica bastan 4 días.
        repeat(14) {
            if (day.dayOfWeek != DayOfWeek.SATURDAY && day.dayOfWeek != DayOfWeek.SUNDAY && holidays.nameOn(day) == null) return day
            day = day.minusDays(1)
        }
        return date
    }

    companion object {
        const val MY_PAY = "Mi pago"

        /** Fuera de MainScreen (vistas sueltas y pruebas): los pagos del Gobierno, como siempre. */
        val GOVERNMENT_ONLY = PayCalendar(true, MyPayRule.NONE, HolidayCalendar.NONE)
    }
}
