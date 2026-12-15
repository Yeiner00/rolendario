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
    /** El apunte; en una marca, su detalle opcional (vacío si no tiene). */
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
    @ColumnInfo(name = "guardHours") val markHours: String? = null,
    /** Reglas relativas y fecha local del siguiente aviso. Nulas en avisos simples heredados. */
    val alerts: String? = null,
    val alarmDate: String? = null
) {
    val isYearlyReminder get() = repeatYearly && reminderTime != null
    val isMark get() = markId != null
    val guardShift: GuardShift? get() = GuardShift.parse(markId)
    val guardHoursText: String? get() = guardShift?.let { markHoursText }
    /** Detalle corto de una marca ("Primeros auxilios"), guardado en [text]; null si no tiene. */
    val markDetail: String? get() = text.trim().takeIf { isMark && it.isNotEmpty() }
    /** El horario del catálogo solo se ofrece al crear. Una marca sin horas queda sin horario. */
    val markHoursText: String? get() = if (isMark) markHours?.ifEmpty { null } else null

    /** Fecha de este apunte en el año dado; un 29 de febrero cae el 28 en años no bisiestos. */
    fun occurrenceIn(year: Int): LocalDate = yearlyOccurrence(LocalDate.parse(date), year)

    /**
     * Próximo aviso por entregar, o null si no queda ninguno. Si el teléfono estuvo
     * apagado en la fecha, devuelve la más reciente ya vencida para avisar una sola vez.
     */
    fun dueAt(now: LocalDateTime): LocalDateTime? {
        val time = reminderTime?.let(LocalTime::parse) ?: return null
        if (delivered) return null
        alarmDate?.let { return LocalDate.parse(it).atTime(time) }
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

/** Horario de una marca; el fin puede caer al día siguiente (fin ≤ inicio cruza la medianoche). */
data class GuardHours(val start: LocalTime, val end: LocalTime) {
    val text: String get() = "${start.format(HourFormat)}–${end.format(HourFormat)}"

    companion object {
        private val HourFormat = java.time.format.DateTimeFormatter.ofPattern("HH:mm")

        fun parse(value: String?): GuardHours? = runCatching {
            val (from, to) = value!!.split('–')
            GuardHours(LocalTime.parse(from), LocalTime.parse(to))
        }.getOrNull()
    }
}
