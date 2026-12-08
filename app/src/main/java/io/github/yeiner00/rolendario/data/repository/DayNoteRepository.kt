package io.github.yeiner00.rolendario.data.repository

import androidx.room.withTransaction
import io.github.yeiner00.rolendario.data.database.AppDatabase
import io.github.yeiner00.rolendario.data.entity.DayNote
import io.github.yeiner00.rolendario.data.entity.DayNoteCounts
import io.github.yeiner00.rolendario.data.entity.GuardHours
import io.github.yeiner00.rolendario.data.entity.GuardShift
import io.github.yeiner00.rolendario.data.entity.Mark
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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged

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
    fun observeCalendarCounts() = dao.observeCalendarCounts()
        .map { rows -> rows.associate { LocalDate.parse(it.date) to it.toCounts() } }
        .distinctUntilChanged()

    fun observeYearly() = dao.observeYearly()

    /**
     * Guarda una nota o un recordatorio. Un recordatorio ya vencido que se guarda sin
     * cambiar su hora sigue siendo recordatorio: queda como registro de que hubo aviso.
     */
    suspend fun save(
        date: LocalDate, text: String, time: LocalTime?, id: String? = null, repeatYearly: Boolean = false
    ): DayNote = operations.withLock {
        val normalized = text.trim()
        require(normalized.isNotEmpty() && normalized.length <= MAX_TEXT_LENGTH) { "Escribe un detalle de hasta $MAX_TEXT_LENGTH caracteres." }
        val reminder = time?.withSecond(0)?.withNano(0)
        val yearly = repeatYearly && reminder != null
        val now = LocalDateTime.now(clock())
        val previous = id?.let { dao.find(it) }
        check(id == null || previous?.date == date.toString()) { "Este detalle ya no está disponible. Vuelve a abrir el día." }
        val keepsExpired = reminder != null && !yearly && previous != null && !previous.repeatYearly &&
            previous.reminderTime == reminder.toString() && !LocalDateTime.of(date, reminder).isAfter(now)
        // Un anual que ya existía puede editarse aunque su primera fecha haya pasado.
        val continuesYearly = yearly && previous?.isYearlyReminder == true
        require(reminder == null || keepsExpired || continuesYearly || LocalDateTime.of(date, reminder).isAfter(now)) {
            "Elige una hora futura para el aviso."
        }
        val note = when {
            reminder == null -> DayNote(id ?: UUID.randomUUID().toString(), date.toString(), normalized)
            keepsExpired -> previous!!.copy(text = normalized)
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
            runCatching {
                if (previous?.dueAt(now) != null) scheduler.schedule(previous)
                else scheduler.cancel(note.id)
            }
            throw failure
        }
        note
    }

    /**
     * Marca la guardia del día con [hours] o, si no se da, con el horario de su marca en el
     * catálogo. La guardia de oficial sigue siendo una por día: si ya había una del mismo turno
     * conserva su horario; si cambia de día a noche (o al revés), toma el del turno nuevo.
     */
    suspend fun saveGuard(date: LocalDate, shift: GuardShift, hours: GuardHours? = null): DayNote = operations.withLock {
        database.withTransaction {
            // Todo registro nombra una marca del catálogo: la guardia se agrega si aún no estaba.
            marks.insertIfMissing(Mark.guard(shift))
            val worked = hours?.text ?: GuardHours.parse(marks.find(shift.name)?.hours)?.text ?: shift.hours
            val existing = dao.findMarks(date.toString()).firstOrNull { it.guardShift != null }
            val keep = existing?.takeIf { it.markId == shift.name }?.markHours
            val guard = existing?.copy(markId = shift.name, markHours = keep ?: worked)
                ?: DayNote(UUID.randomUUID().toString(), date.toString(), "", markId = shift.name, markHours = worked)
            dao.save(guard)
            guard
        }
    }

    /**
     * Registra la marca [markId] en el día con [hours] (null: sin horario). Un día puede llevar
     * varias marcas, pero cada una a lo sumo una vez: si ya estaba, se actualiza su horario.
     */
    suspend fun saveMark(date: LocalDate, markId: String, hours: GuardHours?): DayNote = operations.withLock {
        database.withTransaction {
            require(marks.find(markId) != null) { "Esta marca ya no está en el catálogo." }
            val existing = dao.findMark(date.toString(), markId)
            val mark = existing?.copy(markHours = hours?.text)
                ?: DayNote(UUID.randomUUID().toString(), date.toString(), "", markId = markId, markHours = hours?.text)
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
        // Serialize app and broadcast operations even with different repository instances.
        internal val operations = Mutex()
    }
}
