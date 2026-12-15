package io.github.yeiner00.rolendario.data.repository

import io.github.yeiner00.rolendario.data.requireUser
import io.github.yeiner00.rolendario.data.UiText
import io.github.yeiner00.rolendario.R
import androidx.room.withTransaction
import io.github.yeiner00.rolendario.data.database.AppDatabase
import io.github.yeiner00.rolendario.data.entity.DayNote
import io.github.yeiner00.rolendario.data.entity.GuardHours
import io.github.yeiner00.rolendario.data.entity.lastPassedOccurrence
import io.github.yeiner00.rolendario.data.entity.Alert
import io.github.yeiner00.rolendario.data.entity.encoded
import io.github.yeiner00.rolendario.data.entity.fixedTimes
import io.github.yeiner00.rolendario.data.entity.nextAlert
import io.github.yeiner00.rolendario.data.entity.rules
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.UUID
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.withLock

interface NoteReminderScheduler {
    fun schedule(note: DayNote)
    fun cancel(id: String)
}

class DayNoteRepository(
    private val database: AppDatabase,
    private val scheduler: NoteReminderScheduler,
    private val clock: () -> Clock = { Clock.systemDefaultZone() },
    private val reminderDispatcher: CoroutineDispatcher = Dispatchers.IO
) {
    private val dao = database.dayNoteDao()
    private val marks = database.markDao()
    fun observeWindow(start: LocalDate, endInclusive: LocalDate) =
        dao.observeWindow(start.toString(), endInclusive.toString())
    fun observeAll() = dao.observeAll()

    fun observeYearly() = dao.observeYearly()

    suspend fun save(
        date: LocalDate, text: String, time: LocalTime?, id: String? = null, repeatYearly: Boolean = false,
        alerts: String? = null, originalDate: LocalDate = date
    ): DayNote = operations.withLock {
        val normalized = text.trim()
        requireUser(normalized.isNotEmpty() && normalized.length <= MAX_TEXT_LENGTH) {
            UiText(R.string.note_problem_length, MAX_TEXT_LENGTH)
        }
        val previous = id?.let { dao.find(it) }
        check(id == null || (previous?.date == originalDate.toString() && !previous.isMark))
        val rules = alerts ?: time?.let { Alert(0, it.withSecond(0).withNano(0)).encode() }
        val entry = DayNote(id ?: UUID.randomUUID().toString(), date.toString(), normalized)
        persist(previous, entry, rules, repeatYearly)
    }

    /** null aplica el catálogo al crear y conserva el registro al editar. "" desactiva los avisos. */
    suspend fun saveMark(
        date: LocalDate, markId: String, hours: GuardHours?, detail: String = "",
        alerts: String? = null, originalDate: LocalDate = date, editingId: String? = null
    ): DayNote = operations.withLock {
        requireUser(hours == null || hours.start != hours.end) { UiText(R.string.mark_problem_same_hours) }
        val text = detail.trim()
        requireUser(text.length <= MAX_MARK_DETAIL_LENGTH) { UiText(R.string.note_problem_length, MAX_MARK_DETAIL_LENGTH) }
        val mark = marks.find(markId)
        requireUser(mark != null) { UiText(R.string.mark_gone) }
        val previous = dao.findMark(originalDate.toString(), markId)
        if (editingId != null || (date != originalDate && alerts != null)) requireUser(previous?.id == editingId) { UiText(R.string.alert_conflict) }
        if (date != originalDate) {
            requireUser(dao.findMark(date.toString(), markId) == null) { UiText(R.string.alert_conflict) }
        }
        val entry = DayNote(previous?.id ?: UUID.randomUUID().toString(), date.toString(), text,
            markId = markId, markHours = hours?.text)
        val rules = alerts ?: if (previous != null) {
            previous.rules().filter { hours != null || it.time != null || it.reference != null }.encoded()
        } else {
            val now = LocalDateTime.now(clock())
            Alert.decode(mark?.defaultAlerts).filter {
                (hours != null || it.time != null || it.reference != null) && it.at(date, hours?.start) > now
            }.encoded()
        }
        persist(previous, entry, rules, false)
    }

    private suspend fun persist(previous: DayNote?, entry: DayNote, raw: String?, yearly: Boolean): DayNote {
        val now = LocalDateTime.now(clock())
        val date = LocalDate.parse(entry.date)
        val rules = Alert.decode(raw).distinct()
        val repeats = yearly && rules.isNotEmpty()
        val previousRules = previous?.rules().orEmpty()
        val previousFixed = previousRules.fixedTimes(GuardHours.parse(previous?.markHours)?.start)
        val unchanged = previous != null && previous.date == entry.date && previous.repeatYearly == repeats &&
            ((previous.markHours == entry.markHours && previousRules == rules) || previousFixed == rules)
        val note = when {
            unchanged -> previous.copy(text = entry.text, markHours = entry.markHours,
                alerts = if (previousRules == rules) previous.alerts else rules.encoded())
            rules.isEmpty() -> entry
            else -> {
                val start = GuardHours.parse(entry.markHours)?.start
                val times = rules.map { it.at(date, start) }
                requireUser(times.distinct().size == times.size) { UiText(R.string.alert_duplicate) }
                // Conservar un aviso ya entregado al editar otro no lo vuelve a programar.
                val keepsDates = previous?.date == entry.date
                requireUser((repeats && previous?.repeatYearly == true) || times.indices.all { i ->
                    times[i] > now || (keepsDates && rules[i] in previousFixed)
                }) {
                    UiText(R.string.note_error_future_time)
                }
                val token = UUID.randomUUID().toString()
                val single = rules.singleOrNull()?.takeIf { it.offset == 0 }?.time
                if (!repeats && times.none { it > now }) {
                    val last = times.max()
                    entry.copy(alerts = rules.encoded(), alarmDate = last.toLocalDate().toString(),
                        reminderTime = last.toLocalTime().toString(), delivered = true)
                } else if (single != null) entry.copy(reminderTime = single.toString(), reminderToken = token,
                    repeatYearly = repeats, deliveredOccurrence = if (repeats)
                        lastPassedOccurrence(date, single, now)?.toString() else null)
                else entry.copy(alerts = rules.encoded(), reminderToken = token, repeatYearly = repeats).nextAlert(now)
            }
        }
        var touched = false
        try {
            database.withTransaction {
                entry.markId?.let { requireUser(marks.find(it) != null) { UiText(R.string.mark_gone) } }
                dao.save(note)
                if (!unchanged && (note.reminderTime != null || previous?.reminderTime != null)) {
                    touched = true
                    if (note.reminderTime != null && !note.delivered) scheduler.schedule(note) else scheduler.cancel(note.id)
                }
            }
        } catch (failure: Exception) {
            if (touched) try {
                if (previous?.dueAt(now) != null) scheduler.schedule(previous)
                else scheduler.cancel(note.id)
            } catch (restoreFailure: Exception) {
                failure.addSuppressed(restoreFailure)
            }
            throw failure
        }
        return note
    }

    suspend fun delete(note: DayNote) = operations.withLock {
        var previous: DayNote? = null
        try {
            database.withTransaction {
                previous = dao.find(note.id)
                dao.delete(note.id, note.date)
                scheduler.cancel(note.id)
            }
        } catch (failure: Exception) {
            // La transacción restaura la fila; AlarmManager requiere compensación.
            val retained = previous
            if (retained?.dueAt(LocalDateTime.now(clock())) != null) {
                runCatching { scheduler.schedule(retained) }.exceptionOrNull()?.let(failure::addSuppressed)
            }
            throw failure
        }
    }

    suspend fun reschedule() = withContext(reminderDispatcher) {
        operations.withLock {
            // AlarmManager/PendingIntent calls must not block the caller's UI thread.
            // Recover overdue reminders too, including time spent switched off.
            dao.pendingReminders().forEach(scheduler::schedule)
        }
    }

    companion object {
        const val MAX_TEXT_LENGTH = 4000
        /** El detalle de una marca es una línea: para algo largo están los apuntes. */
        const val MAX_MARK_DETAIL_LENGTH = 60
        // Serialize app and broadcast operations even with different repository instances.
        internal val operations = Mutex()
    }
}
