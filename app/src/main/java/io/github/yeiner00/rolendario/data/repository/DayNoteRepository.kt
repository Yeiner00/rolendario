package io.github.yeiner00.rolendario.data.repository

import io.github.yeiner00.rolendario.data.requireUser
import io.github.yeiner00.rolendario.data.UiText
import io.github.yeiner00.rolendario.R
import androidx.room.withTransaction
import io.github.yeiner00.rolendario.data.database.AppDatabase
import io.github.yeiner00.rolendario.data.entity.DayNote
import io.github.yeiner00.rolendario.data.entity.GuardHours
import io.github.yeiner00.rolendario.data.entity.lastPassedOccurrence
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

    /**
     * Guarda una nota o un recordatorio. Un recordatorio ya vencido que se guarda sin
     * cambiar su hora sigue siendo recordatorio: queda como registro de que hubo aviso.
     */
    suspend fun save(
        date: LocalDate, text: String, time: LocalTime?, id: String? = null, repeatYearly: Boolean = false
    ): DayNote = operations.withLock {
        val normalized = text.trim()
        requireUser(normalized.isNotEmpty() && normalized.length <= MAX_TEXT_LENGTH) { UiText(R.string.note_problem_length, MAX_TEXT_LENGTH) }
        val reminder = time?.withSecond(0)?.withNano(0)
        val yearly = repeatYearly && reminder != null
        val now = LocalDateTime.now(clock())
        val previous = id?.let { dao.find(it) }
        check(id == null || previous?.date == date.toString()) { "Este detalle ya no está disponible. Vuelve a abrir el día." }
        val keepsExpired = reminder != null && !yearly && previous != null && !previous.repeatYearly &&
            previous.reminderTime == reminder.toString() && !LocalDateTime.of(date, reminder).isAfter(now)
        // Un anual que ya existía puede editarse aunque su primera fecha haya pasado.
        val continuesYearly = yearly && previous?.isYearlyReminder == true
        requireUser(reminder == null || keepsExpired || continuesYearly || LocalDateTime.of(date, reminder).isAfter(now)) {
            UiText(R.string.note_error_future_time)
        }
        val note = when {
            reminder == null -> DayNote(id ?: UUID.randomUUID().toString(), date.toString(), normalized)
            keepsExpired -> previous.copy(text = normalized)
            else -> DayNote(id ?: UUID.randomUUID().toString(), date.toString(), normalized,
                reminder.toString(), UUID.randomUUID().toString(), repeatYearly = yearly,
                deliveredOccurrence = if (yearly) lastPassedOccurrence(date, reminder, now)?.toString() else null)
        }
        val schedules = reminder != null && !keepsExpired
        // Schedule inside the DB transaction: if the platform rejects the alarm,
        // preserve the original note and restore its previous alarm below.
        try {
            database.withTransaction {
                dao.save(note)
                if (schedules) scheduler.schedule(note) else if (!keepsExpired) scheduler.cancel(note.id)
            }
        } catch (failure: Exception) {
            try {
                if (previous?.dueAt(now) != null) scheduler.schedule(previous)
                else scheduler.cancel(note.id)
            } catch (restoreFailure: Exception) {
                failure.addSuppressed(restoreFailure)
            }
            throw failure
        }
        note
    }

    /**
     * Registra la marca [markId] en el día con [hours] (null: sin horario) y un [detail] corto
     * opcional ("Primeros auxilios"), guardado en el texto del registro. Un día puede llevar
     * varias marcas, pero cada una a lo sumo una vez: si ya estaba, se actualizan los dos.
     */
    suspend fun saveMark(date: LocalDate, markId: String, hours: GuardHours?, detail: String = ""): DayNote = operations.withLock {
        val text = detail.trim()
        requireUser(text.length <= MAX_MARK_DETAIL_LENGTH) { UiText(R.string.note_problem_length, MAX_MARK_DETAIL_LENGTH) }
        database.withTransaction {
            requireUser(marks.find(markId) != null) { UiText(R.string.mark_gone) }
            val existing = dao.findMark(date.toString(), markId)
            val mark = existing?.copy(text = text, markHours = hours?.text)
                ?: DayNote(UUID.randomUUID().toString(), date.toString(), text, markId = markId, markHours = hours?.text)
            dao.save(mark)
            mark
        }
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
