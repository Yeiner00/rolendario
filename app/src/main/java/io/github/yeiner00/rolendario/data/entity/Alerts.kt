package io.github.yeiner00.rolendario.data.entity

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.ChronoUnit

/** Sin hora fija, minutos antes del inicio. Con hora, días naturales antes del evento. */
data class Alert(
    val offset: Int,
    val time: LocalTime? = null,
    /** Hora de inicio elegida al pedir un aviso relativo en un apunte sin horario. */
    val reference: LocalTime? = null
) {
    init { require(offset >= 0 && (time != null || offset <= 525600)) }

    fun at(day: LocalDate, start: LocalTime?): LocalDateTime =
        time?.let { day.minusDays(offset.toLong()).atTime(it) }
            ?: day.atTime(requireNotNull(start ?: reference)).minusMinutes(offset.toLong())

    fun encode() = when {
        time != null -> "$offset@$time"
        reference != null -> "$offset~$reference"
        else -> offset.toString()
    }

    companion object {
        fun decode(value: String?): List<Alert> = if (value.isNullOrEmpty()) emptyList() else
            value.split(',').map {
                when {
                    '@' in it -> Alert(it.substringBefore('@').toInt(), LocalTime.parse(it.substringAfter('@')))
                    '~' in it -> Alert(it.substringBefore('~').toInt(), reference = LocalTime.parse(it.substringAfter('~')))
                    else -> Alert(it.toInt())
                }
            }
    }
}

/** Convierte el formato anterior al día y hora que ya estaban programados, incluso al cruzar medianoche. */
fun List<Alert>.fixedTimes(start: LocalTime?): List<Alert> = map { rule ->
    if (rule.time != null) rule else {
        val at = rule.at(LocalDate.EPOCH, start)
        Alert(ChronoUnit.DAYS.between(at.toLocalDate(), LocalDate.EPOCH).toInt(), at.toLocalTime())
    }
}.distinct()

fun List<Alert>.encoded() = distinct().joinToString(",") { it.encode() }.ifEmpty { null }

fun DayNote.rules() = alerts?.let(Alert::decode)
    ?: reminderTime?.let { listOf(Alert(0, LocalTime.parse(it))) }.orEmpty()

/** Solo un PendingIntent por apunte. Recalcular desde el día del evento conserva el 29 de febrero. */
fun DayNote.nextAlert(after: LocalDateTime): DayNote {
    val origin = LocalDate.parse(date)
    val start = GuardHours.parse(markHours)?.start
    val rules = Alert.decode(alerts)
    val next = rules.asSequence().map { rule ->
        if (!repeatYearly) rule.at(origin, start)
        else {
            // Desplazar la búsqueda al año del evento, incluso si el aviso se eligió años antes.
            val year = maxOf(origin.year, rule.eventDate(after, start).year)
            val candidate = rule.at(occurrenceIn(year), start)
            if (candidate > after) candidate else rule.at(occurrenceIn(year + 1), start)
        }
    }.filter { it > after }.minOrNull()
    if (next == null) return copy(delivered = true)
    return copy(alarmDate = next.toLocalDate().toString(), reminderTime = next.toLocalTime().toString(), delivered = false)
}

private fun Alert.eventDate(moment: LocalDateTime, start: LocalTime?): LocalDate =
    if (time != null) moment.toLocalDate().plusDays(offset.toLong())
    else moment.toLocalDate().minusDays(at(LocalDate.EPOCH, start).toLocalDate().toEpochDay())

/** El aviso de diciembre puede abrir el aniversario de enero. */
fun DayNote.eventDay(due: LocalDateTime): LocalDate {
    if (!repeatYearly) return LocalDate.parse(date)
    if (alerts == null) return due.toLocalDate()
    val origin = LocalDate.parse(date)
    return Alert.decode(alerts).firstNotNullOf { rule ->
        rule.eventDate(due, null).takeIf { it >= origin && occurrenceIn(it.year) == it && rule.at(it, null) == due }
    }
}
