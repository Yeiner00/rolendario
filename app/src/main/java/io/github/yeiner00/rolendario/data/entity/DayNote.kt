package io.github.yeiner00.rolendario.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.MonthDay

@Entity(tableName = "day_notes", indices = [Index(value = ["date"])])
data class DayNote(
    @PrimaryKey val id: String,
    /** Día en que se creó; en los anuales, la primera vez que se repite. */
    val date: String,
    val text: String,
    val reminderTime: String? = null,
    val reminderToken: String? = null,
    val delivered: Boolean = false,
    /** Recordatorio que vuelve el mismo día cada año. */
    @ColumnInfo(defaultValue = "0") val repeatYearly: Boolean = false,
    /** Anuales: última fecha cuyo aviso ya se entregó o quedó atrás al guardar. */
    val deliveredOccurrence: String? = null,
    /**
     * Marca del catálogo ([Mark.id]) que registra este apunte; null en notas y recordatorios.
     * La columna se llama "guard" porque nació con la guardia de oficial: sus registros
     * ("DAY", "NIGHT") son ahora los ids de esas dos marcas, sin reescribirse.
     */
    @ColumnInfo(name = "guard") val markId: String? = null,
    /**
     * Horario de esa marca ([GuardHours.text]), guardado al registrarla: si después
     * cambia el horario de la marca, el historial conserva el que se trabajó.
     */
    @ColumnInfo(name = "guardHours") val markHours: String? = null
) {
    val isYearlyReminder get() = repeatYearly && reminderTime != null
    val isMark get() = markId != null
    val guardShift: GuardShift? get() = GuardShift.parse(markId)
    /** Horario mostrado de la guardia: el guardado o, si falta, el original del turno. */
    val guardHoursText: String? get() = guardShift?.let { markHours ?: it.hours }
    /** Horario mostrado de la marca: el guardado o, en una guardia sin horario, el original. */
    val markHoursText: String? get() = markId?.let { DayMark(it, markHours).hoursText }

    /** Fecha de este apunte en el año dado; un 29 de febrero cae el 28 en años no bisiestos. */
    fun occurrenceIn(year: Int): LocalDate = yearlyOccurrence(LocalDate.parse(date), year)

    /**
     * Próximo aviso por entregar, o null si no queda ninguno. Si el teléfono estuvo
     * apagado en la fecha, devuelve la más reciente ya vencida para avisar una sola vez.
     */
    fun dueAt(now: LocalDateTime): LocalDateTime? {
        val time = reminderTime?.let(LocalTime::parse) ?: return null
        val origin = LocalDate.parse(date)
        if (!repeatYearly) return if (delivered) null else origin.atTime(time)
        val first = deliveredOccurrence?.let { LocalDate.parse(it).year + 1 } ?: origin.year
        val latestPast = (now.year downTo now.year - 1).firstOrNull {
            it >= origin.year && !yearlyOccurrence(origin, it).atTime(time).isAfter(now)
        }
        val year = if (latestPast != null && latestPast > first) latestPast else first
        return yearlyOccurrence(origin, year).atTime(time)
    }
}

internal fun yearlyOccurrence(origin: LocalDate, year: Int): LocalDate = MonthDay.from(origin).atYear(year)

/** Última fecha anual ya vencida (o null): lo anterior a guardar no debe avisar. */
internal fun lastPassedOccurrence(origin: LocalDate, time: LocalTime, now: LocalDateTime): LocalDate? =
    (now.year downTo origin.year).asSequence().take(2)
        .map { yearlyOccurrence(origin, it) }
        .firstOrNull { !it.atTime(time).isAfter(now) }

/**
 * Puesto de oficial de guarda, de día o de noche: las dos marcas con que nació el catálogo.
 * [name] es el id de su marca, [hours] el horario original, [icon] y [color] las claves de su
 * insignia (el sol naranja y la luna azul de siempre).
 */
enum class GuardShift(val label: String, val shortLabel: String, val hours: String, val icon: String, val color: String) {
    DAY("Guardia de día", "G. día", "13:00–00:00", "sun", "orange"),
    NIGHT("Guardia de noche", "G. noche", "00:00–11:00", "moon", "blue");

    val defaultHours: GuardHours get() = GuardHours.parse(hours)!!

    companion object {
        fun parse(value: String?): GuardShift? = entries.firstOrNull { it.name == value }
    }
}

/** Horario de una guardia; el fin puede caer al día siguiente (fin ≤ inicio cruza la medianoche). */
data class GuardHours(val start: LocalTime, val end: LocalTime) {
    val text: String get() = "${start.format(HourFormat)}–${end.format(HourFormat)}"

    /** Minutos del día que cubre, de 0 a 1439; inicio igual a fin no cubre nada. */
    private fun covers(minute: Int): Boolean {
        val from = start.toSecondOfDay() / 60
        val to = end.toSecondOfDay() / 60
        return when {
            from < to -> minute in from until to
            from > to -> minute >= from || minute < to
            else -> false
        }
    }

    /** Se solapan si comparten algún minuto; tocarse en un extremo (11:00 y 11:00) no cuenta. */
    fun overlaps(other: GuardHours): Boolean = (0 until 24 * 60).any { covers(it) && other.covers(it) }

    companion object {
        private val HourFormat = java.time.format.DateTimeFormatter.ofPattern("HH:mm")

        fun parse(value: String?): GuardHours? = runCatching {
            val (from, to) = value!!.split('–')
            GuardHours(LocalTime.parse(from), LocalTime.parse(to))
        }.getOrNull()
    }
}

/** Horario configurado para las guardias nuevas de día y de noche. */
data class GuardSchedule(
    val day: GuardHours = GuardShift.DAY.defaultHours,
    val night: GuardHours = GuardShift.NIGHT.defaultHours
) {
    fun hours(shift: GuardShift): GuardHours = if (shift == GuardShift.DAY) day else night

    /** null si se puede guardar; si no, el motivo para mostrar. */
    val problem: String? get() = when {
        day.start == day.end -> "La guardia de día debe terminar a otra hora."
        night.start == night.end -> "La guardia de noche debe terminar a otra hora."
        day.overlaps(night) -> "Los horarios de día y noche no deben solaparse."
        else -> null
    }

    companion object {
        val DEFAULT = GuardSchedule()

        /** El horario de las marcas de guardia del catálogo; la que falte toma el original. */
        fun from(marks: List<Mark>): GuardSchedule {
            fun hours(shift: GuardShift) =
                GuardHours.parse(marks.firstOrNull { it.id == shift.name }?.hours) ?: shift.defaultHours
            return GuardSchedule(hours(GuardShift.DAY), hours(GuardShift.NIGHT))
        }
    }
}
