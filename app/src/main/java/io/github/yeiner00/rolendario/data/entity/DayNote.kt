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
    val deliveredOccurrence: String? = null
) {
    val isYearlyReminder get() = repeatYearly && reminderTime != null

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
