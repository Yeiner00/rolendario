package io.github.yeiner00.rolendario.utils

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import java.util.concurrent.ConcurrentHashMap

/**
 * Cuándo cobra la persona, elegido en Más opciones → Pagos. Se elige uno solo; el orden es el de
 * la pantalla.
 */
enum class MyPayKind { GOVERNMENT, SEMIMONTHLY, MONTHLY, BIWEEKLY, WEEKLY, NONE }

/**
 * Cuándo cobra la persona. Salvo [MyPayKind.GOVERNMENT], que usa las fechas publicadas por la
 * Tesorería Nacional ([PayDayConfig]), la app calcula todas las fechas con la regla:
 *
 * - [MyPayKind.SEMIMONTHLY]: el 15 y el último día de cada mes.
 * - [MyPayKind.MONTHLY]: el día [day]; si el mes es más corto, su último día.
 * - [MyPayKind.BIWEEKLY]: cada 14 días contando desde [anchor], hacia adelante y hacia atrás.
 * - [MyPayKind.WEEKLY]: cada [weekday].
 *
 * Con [moveToWorkday], la fecha calculada que cae en sábado, domingo o feriado se adelanta al día
 * hábil anterior. Las fechas del Gobierno ya vienen ajustadas.
 */
data class MyPayRule(
    val kind: MyPayKind = MyPayKind.NONE,
    val day: Int = 15,
    val anchor: LocalDate? = null,
    val weekday: DayOfWeek = DayOfWeek.FRIDAY,
    val moveToWorkday: Boolean = true
) {
    val isActive: Boolean get() = kind != MyPayKind.NONE && (kind != MyPayKind.BIWEEKLY || anchor != null)

    /** Si la app calcula las fechas con la regla (todo menos Gobierno y ninguno). */
    val isCalculated: Boolean get() = isActive && kind != MyPayKind.GOVERNMENT

    /** Las fechas de la regla que caen en [month], antes de moverlas a un día hábil. */
    internal fun rawDatesIn(month: YearMonth): List<LocalDate> = when (kind) {
        MyPayKind.NONE, MyPayKind.GOVERNMENT -> emptyList()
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
        val GOVERNMENT = MyPayRule(MyPayKind.GOVERNMENT)
    }
}

/** Los pagos que pinta el calendario, según la opción elegida en Más opciones → Pagos. */
class PayCalendar(
    val rule: MyPayRule,
    private val holidays: HolidayCalendar
) {
    val isEmpty: Boolean get() = !rule.isActive

    private val dates = ConcurrentHashMap<YearMonth, Map<LocalDate, String>>()

    fun nameOn(date: LocalDate): String? = datesIn(YearMonth.from(date))[date]

    /** Si [month] tiene algún pago: la leyenda solo muestra "Pago" cuando hay alguno. */
    fun hasAnyIn(month: YearMonth): Boolean = datesIn(month).isNotEmpty()

    /** Los pagos de [month] con su nombre: "Primera quincena", "Aguinaldo"… o "Mi pago". */
    internal fun datesIn(month: YearMonth): Map<LocalDate, String> = dates.getOrPut(month) {
        when {
            !rule.isActive -> emptyMap()
            rule.kind == MyPayKind.GOVERNMENT ->
                PayDayConfig.datesOf(month.year).filterKeys { YearMonth.from(it) == month }
            // Mover a un día hábil solo adelanta la fecha: un pago del mes siguiente puede caer en este.
            else -> listOf(month, month.plusMonths(1)).flatMap(rule::rawDatesIn)
                .map { if (rule.moveToWorkday) previousWorkday(it) else it }
                .filter { YearMonth.from(it) == month }
                .associateWith { MY_PAY }
        }
    }

    /** Los próximos [count] pagos desde [from], incluido: el ejemplo de Más opciones → Pagos. */
    fun nextPays(from: LocalDate, count: Int): List<LocalDate> {
        if (!rule.isActive) return emptyList()
        val found = mutableListOf<LocalDate>()
        var month = YearMonth.from(from)
        // Un año alcanza de sobra para cualquier regla; evita girar sin fin si algo no cuadra.
        repeat(13) {
            found += datesIn(month).keys.filter { !it.isBefore(from) }.sorted()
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
        val GOVERNMENT_ONLY = PayCalendar(MyPayRule.GOVERNMENT, HolidayCalendar.NONE)
    }
}
