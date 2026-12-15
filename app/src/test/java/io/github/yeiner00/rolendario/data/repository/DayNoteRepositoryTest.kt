package io.github.yeiner00.rolendario.data.repository

import io.github.yeiner00.rolendario.ui.screens.testResources
import io.github.yeiner00.rolendario.data.UserMessageException
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import io.github.yeiner00.rolendario.data.database.AppDatabase
import io.github.yeiner00.rolendario.data.entity.DayNote
import io.github.yeiner00.rolendario.data.entity.DayMark
import io.github.yeiner00.rolendario.data.entity.DayNoteCounts
import io.github.yeiner00.rolendario.data.entity.GuardHours
import io.github.yeiner00.rolendario.data.entity.GuardShift
import io.github.yeiner00.rolendario.data.entity.Mark
import io.github.yeiner00.rolendario.ui.viewmodel.NoteWindowState
import io.github.yeiner00.rolendario.data.entity.nextAlert
import io.github.yeiner00.rolendario.data.entity.eventDay
import java.time.LocalDateTime
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneOffset
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DayNoteRepositoryTest {
    private lateinit var db: AppDatabase
    private lateinit var repository: DayNoteRepository
    private val scheduled = mutableMapOf<String, DayNote>()
    private var failScheduling = false
    private var failCancellation = false
    private var failAfterSchedulingText: String? = null
    private val date = LocalDate.of(2026, 10, 20)
    private val clock = Clock.fixed(Instant.parse("2026-10-20T12:00:00Z"), ZoneOffset.UTC)

    @Before fun setup() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java).build()
        repository = DayNoteRepository(db, object : NoteReminderScheduler {
            override fun schedule(note: DayNote) {
                if (failScheduling) throw IllegalStateException("platform failure")
                scheduled[note.id] = note
                if (note.text == failAfterSchedulingText) throw IllegalStateException("replacement failed after scheduling")
            }
            override fun cancel(id: String) {
                scheduled.remove(id)
                if (failCancellation) throw IllegalStateException("cancel failed after removing alarm")
            }
        }, { clock })
    }
    @After fun close() { db.close() }

    /** Los conteos del calendario tal como los arma la pantalla: desde la ventana del mes. */
    private suspend fun counts(source: DayNoteRepository = repository): Map<LocalDate, DayNoteCounts> {
        val range = NoteWindowState.rangeFor(YearMonth.from(date))
        val notes = source.observeWindow(range.start, range.endInclusive).first()
        return NoteWindowState(range.start, range.endInclusive, notes.groupBy(DayNote::date)).countsByDate()
    }

    @Test fun `past and future notes stay on their own dates with multiple details`() = runBlocking {
        val past = date.minusDays(4)
        val first = repository.save(past, "  Mantenimiento  ", null)
        val second = repository.save(past, "Lavamos la lancha", null)
        repository.save(date.plusDays(2), "Revisar motor", null)
        assertEquals(listOf(first, second), repository.observeWindow(past, past).first())
        assertEquals("Mantenimiento", first.text)
        assertTrue(repository.observeWindow(date, date).first().isEmpty())
        assertTrue(scheduled.isEmpty())
    }

    @Test fun `note window includes its boundaries and preserves day order without reading outside history`() = runBlocking {
        val start = LocalDate.of(2026, 9, 1)
        val end = LocalDate.of(2026, 11, 30)
        repository.save(start.minusDays(1), "Fuera antes", null)
        repository.save(end.plusDays(1), "Fuera después", null)
        val last = repository.save(end, "Final", null)
        val first = repository.save(start, "Inicio", null)
        val second = repository.save(start, "Otra nota del inicio", null)
        assertEquals(listOf(first, second, last), repository.observeWindow(start, end).first())
        val edited = repository.save(start, "Inicio actualizado", null, first.id)
        assertEquals(listOf(edited, second, last), repository.observeWindow(start, end).first())
    }

    @Test fun `editing reminder replaces its token and deleting cancels it`() = runBlocking {
        val note = repository.save(date, "Patrullaje", LocalTime.of(13, 30))
        val edited = repository.save(date, "Patrullaje y revisión", LocalTime.of(14, 0), note.id)
        assertEquals(1, scheduled.size)
        assertEquals(edited, scheduled[note.id])
        assertNotEquals(note.reminderToken, edited.reminderToken)
        assertEquals(0, db.dayNoteDao().markDelivered(note.id, note.reminderToken!!))
        repository.delete(edited)
        assertNull(db.dayNoteDao().find(note.id))
        assertTrue(scheduled.isEmpty())
    }

    @Test fun `turning reminder off preserves text and removes the alarm`() = runBlocking {
        val note = repository.save(date, "Mantenimiento", LocalTime.of(14, 0))
        val saved = repository.save(date, "Solo nota", null, note.id)
        assertNull(saved.reminderTime)
        assertNull(saved.reminderToken)
        assertEquals("Solo nota", db.dayNoteDao().find(note.id)!!.text)
        assertTrue(scheduled.isEmpty())
    }

    @Test fun `past reminders and blank or oversized text fail without persisting`() = runBlocking {
        suspend fun invalid(text: String, whenDate: LocalDate, time: LocalTime?) {
            try { repository.save(whenDate, text, time); fail("Expected validation failure") }
            catch (_: IllegalArgumentException) { }
        }
        invalid(" ", date, null)
        invalid("x".repeat(4001), date, null)
        invalid("Pasado", date.minusDays(1), LocalTime.NOON)
        invalid("Ahora", date, LocalTime.NOON)
        assertTrue(repository.observeWindow(date, date).first().isEmpty())
        assertTrue(scheduled.isEmpty())
    }

    @Test fun `alarm failure rolls back note and leaves original text available`() = runBlocking {
        val original = repository.save(date, "Original", null)
        failScheduling = true
        try { repository.save(date, "Cambio", LocalTime.of(14, 0), original.id); fail("Expected platform failure") }
        catch (_: IllegalStateException) { }
        assertEquals(original, db.dayNoteDao().find(original.id))
        assertTrue(scheduled.isEmpty())
    }

    @Test fun `restoration excludes delivered reminders and recovers missed notices`() = runBlocking {
        val yesterday = DayNote("old", date.minusDays(1).toString(), "Viejo", "08:00", "old-token")
        db.dayNoteDao().save(yesterday)
        val delivered = repository.save(date, "Enviado", LocalTime.of(14, 0))
        db.dayNoteDao().markDelivered(delivered.id, delivered.reminderToken!!)
        val pending = repository.save(date.plusDays(1), "Pendiente", LocalTime.of(8, 0))
        scheduled.clear()
        repository.reschedule()
        assertEquals(setOf(pending.id, yesterday.id), scheduled.keys)
        assertFalse(db.dayNoteDao().find("old")!!.delivered)
    }

    @Test fun `failed deletion restores both the saved note and its cancelled alarm`() = runBlocking {
        val original = repository.save(date, "Original", LocalTime.of(14, 0))
        failCancellation = true
        val failure = runCatching { repository.delete(original) }.exceptionOrNull()
        assertNotNull(failure)
        assertEquals(original, db.dayNoteDao().find(original.id))
        assertEquals(mapOf(original.id to original), scheduled)
        failCancellation = false
        repository.delete(original)
        assertNull(db.dayNoteDao().find(original.id))
        assertTrue(scheduled.isEmpty())
    }

    @Test fun `failed replacement restores the original reminder token and operational alarm`() = runBlocking {
        val original = repository.save(date, "Original", LocalTime.of(14, 0))
        failAfterSchedulingText = "Cambio"
        val failure = runCatching {
            repository.save(date, "Cambio", LocalTime.of(15, 0), original.id)
        }.exceptionOrNull()
        assertNotNull(failure)
        assertEquals(original, db.dayNoteDao().find(original.id))
        assertEquals(mapOf(original.id to original), scheduled)
    }

    @Test fun `editing a deleted note never resurrects it`() = runBlocking {
        val note = repository.save(date, "Original", null)
        repository.delete(note)
        try { repository.save(date, "Borrador viejo", null, note.id); fail("Expected stale note rejection") }
        catch (_: IllegalStateException) { }
        assertNull(db.dayNoteDao().find(note.id))
    }

    @Test fun `marked dates persist until the last note is deleted and survive repository recreation`() = runBlocking {
        val otherDate = date.plusDays(2)
        val first = repository.save(date, "Primera nota", null)
        val second = repository.save(date, "Segunda nota", null)
        val other = repository.save(otherDate, "Otra fecha", null)
        assertEquals(setOf(date, otherDate), counts().keys)
        repository.delete(first)
        assertEquals(setOf(date, otherDate), counts().keys)
        repository.delete(second)
        assertEquals(setOf(otherDate), counts().keys)
        val recreated = DayNoteRepository(db, object : NoteReminderScheduler {
            override fun schedule(note: DayNote) = Unit
            override fun cancel(id: String) = Unit
        })
        assertEquals(setOf(otherDate), counts(recreated).keys)
        recreated.delete(other)
        assertTrue(counts().keys.isEmpty())
    }

    @Test fun `calendar counts distinguish notes and reminders after edits delivery and deletion`() = runBlocking {
        val note = repository.save(date, "Nota", null)
        val reminder = repository.save(date, "Aviso", LocalTime.of(14, 0))
        val otherDate = date.plusDays(1)
        repository.save(otherDate, "Otra fecha", null)
        assertEquals(mapOf(date to DayNoteCounts(1, 1), otherDate to DayNoteCounts(1, 0)),
            counts())
        db.dayNoteDao().markDelivered(reminder.id, reminder.reminderToken!!)
        assertEquals(DayNoteCounts(2, 0), counts()[date])
        repository.save(date, "Solo texto", null, reminder.id)
        assertEquals(DayNoteCounts(2, 0), counts()[date])
        repository.delete(note)
        assertEquals(DayNoteCounts(1, 0), counts()[date])
        repository.delete(reminder)
        assertFalse(counts().containsKey(date))
    }

    @Test fun `expired reminder saved unchanged stays a reminder without a new alarm`() = runBlocking {
        val past = DayNote("old", date.minusDays(1).toString(), "Viejo", "08:00", "old-token", delivered = true)
        db.dayNoteDao().save(past)
        val saved = repository.save(date.minusDays(1), "Viejo editado", LocalTime.of(8, 0), past.id)
        assertEquals(past.copy(text = "Viejo editado"), saved)
        assertTrue(scheduled.isEmpty())
        // Cambiar la hora a otra ya pasada sigue siendo un error.
        try { repository.save(date.minusDays(1), "Viejo", LocalTime.of(9, 0), past.id); fail("Expected validation failure") }
        catch (expected: UserMessageException) { assertEquals("Elige una hora futura para el aviso.", expected.text.resolve(testResources)) }
    }

    @Test fun `yearly reminder is scheduled and stays editable after its first date`() = runBlocking {
        val yearly = repository.save(date.plusDays(1), "Cumpleaños", LocalTime.of(8, 0), repeatYearly = true)
        assertTrue(yearly.repeatYearly)
        assertNull(yearly.deliveredOccurrence)
        assertEquals(yearly, scheduled[yearly.id])
        // Visto desde un año después, la primera fecha ya pasó pero se puede editar.
        val origin = DayNote("y", date.minusYears(1).toString(), "Aniversario", "08:00", "t", repeatYearly = true)
        db.dayNoteDao().save(origin)
        val edited = repository.save(date.minusYears(1), "Aniversario", LocalTime.of(7, 0), origin.id, repeatYearly = true)
        assertTrue(edited.repeatYearly)
        // La fecha de este año ya pasó a las 12:00: el próximo aviso es el año siguiente.
        assertEquals(date.toString(), edited.deliveredOccurrence)
        assertEquals(edited, scheduled[origin.id])
        assertEquals(listOf(edited, yearly), repository.observeYearly().first())
    }

    @Test fun `a mark is not a note in the calendar and can be deleted`() = runBlocking {
        db.markDao().insertIfMissing(Mark.guard(GuardShift.NIGHT))
        repository.save(date, "Relevo a las 18:00", null)
        val night = repository.saveMark(date, GuardShift.NIGHT.name, GuardShift.NIGHT.defaultHours)
        // La marca no cuenta como nota en el calendario: tiene su propia insignia.
        assertEquals(DayNoteCounts(notes = 1, reminders = 0, marks = listOf(DayMark(GuardShift.NIGHT.name, "00:00–11:00"))),
            counts()[date])
        assertTrue(scheduled.isEmpty())
        repository.delete(night)
        assertEquals(DayNoteCounts(notes = 1, reminders = 0), counts()[date])
    }

    @Test fun `each record keeps the hours it was saved with`() = runBlocking {
        val marks = MarkRepository(db)
        db.markDao().insertIfMissing(Mark.guard(GuardShift.DAY))
        db.markDao().insertIfMissing(Mark.guard(GuardShift.NIGHT))
        val evening = GuardHours(LocalTime.of(14, 0), LocalTime.of(1, 0))
        assertEquals("14:00–01:00", repository.saveMark(date, GuardShift.DAY.name, evening).markHours)
        // Cambiar el horario de la marca no toca lo ya registrado.
        marks.update(GuardShift.DAY.name, Mark.guard(GuardShift.DAY, "12:00–23:00").draft)
        assertEquals("14:00–01:00", repository.observeWindow(date, date).first().single().markHours)
        // Día y noche ya no se excluyen: cada marca es un registro propio.
        repository.saveMark(date, GuardShift.NIGHT.name, GuardShift.NIGHT.defaultHours)
        assertEquals(listOf("DAY", "NIGHT"), counts().getValue(date).marks.map { it.id })
    }

    @Test fun `a day can carry several marks but each mark only once`() = runBlocking {
        db.markDao().insertIfMissing(Mark("extra", "Horas extra", "clock", "HE", "green", null, 2))
        db.markDao().insertIfMissing(Mark.guard(GuardShift.NIGHT))
        repository.save(date, "Relevo", null)
        val night = repository.saveMark(date, GuardShift.NIGHT.name, GuardShift.NIGHT.defaultHours)
        val extra = repository.saveMark(date, "extra", GuardHours(LocalTime.of(15, 0), LocalTime.of(18, 0)))
        // Registrar la misma marca otra vez actualiza su horario en lugar de duplicarla.
        val again = repository.saveMark(date, "extra", GuardHours(LocalTime.of(15, 0), LocalTime.of(19, 0)))
        assertEquals(extra.id, again.id)
        assertEquals("15:00–19:00", again.markHours)
        val withoutHours = repository.saveMark(date, "extra", null)
        assertEquals(extra.id, withoutHours.id)
        assertNull(withoutHours.markHours)
        assertEquals(listOf(night.id, extra.id), repository.observeWindow(date, date).first().filter { it.isMark }.map { it.id })
        assertEquals(DayNoteCounts(notes = 1, reminders = 0, marks = listOf(DayMark("NIGHT", "00:00–11:00"), DayMark("extra"))),
            counts()[date])
        assertEquals(GuardShift.NIGHT, counts().getValue(date).guard)
        // Una marca que ya no está en el catálogo no se registra.
        assertThrows(IllegalArgumentException::class.java) { runBlocking { repository.saveMark(date, "borrada", null) } }
        Unit
    }

    @Test fun `a mark keeps a short detail that is not counted as a note`() = runBlocking {
        db.markDao().insertIfMissing(Mark("curso", "Capacitación", "flag", "CA", "green", null, 2))
        val course = repository.saveMark(date, "curso", null, "  Primeros auxilios ")
        assertEquals("Primeros auxilios", course.text)
        assertEquals("Primeros auxilios", course.markDetail)
        assertEquals(DayNoteCounts(notes = 0, reminders = 0, marks = listOf(DayMark("curso"))), counts()[date])
        // Guardarla otra vez cambia o quita el detalle del mismo registro.
        val cleared = repository.saveMark(date, "curso", null, "")
        assertEquals(course.id, cleared.id)
        assertNull(cleared.markDetail)
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { repository.saveMark(date, "curso", null, "x".repeat(DayNoteRepository.MAX_MARK_DETAIL_LENGTH + 1)) }
        }
        Unit
    }

    @Test fun `a corrupt date in the window is skipped instead of breaking every count`() {
        val state = NoteWindowState(date, date, mapOf(
            date.toString() to listOf(DayNote("ok", date.toString(), "Nota")), "no-es-fecha" to emptyList()))
        assertEquals(setOf(date), state.countsByDate().keys)
    }

    @Test fun `the window covers every day the month carousel can show`() {
        val month = YearMonth.of(2026, 12)
        val range = NoteWindowState.rangeFor(month)
        // Al deslizar se dibujan el mes anterior y el siguiente completos, con sus días de mes±2.
        listOf(month.minusMonths(1), month, month.plusMonths(1)).forEach { shown ->
            val grid = io.github.yeiner00.rolendario.ui.screens.visibleGridDates(shown)
            assertTrue("$shown", grid.first() in range && grid.last() in range)
        }
        assertEquals(LocalDate.of(2026, 11, 1), range.start)
        assertEquals(LocalDate.of(2027, 2, 6), range.endInclusive)
    }

    @Test fun multipleAlertsFollowDateAndStartAndCanBeRemoved() = runBlocking {
        val mark = Mark.guard(GuardShift.NIGHT).copy(defaultAlerts = "1@19:00,120")
        db.markDao().insert(mark)
        val day = date.plusDays(2)
        val first = repository.saveMark(day, mark.id, GuardShift.NIGHT.defaultHours)
        val now = LocalDateTime.now(clock)
        val evening = day.minusDays(1).atTime(19, 0)
        assertEquals(evening, first.dueAt(now))
        assertEquals(day, first.eventDay(evening))
        val second = first.nextAlert(evening)
        assertEquals(day.minusDays(1).atTime(22, 0), second.dueAt(now))
        assertTrue(second.nextAlert(day.atStartOfDay()).delivered)
        assertEquals(1, scheduled.size)
        val changed = repository.saveMark(day.plusDays(1), mark.id, GuardHours.parse("09:00–17:00"),
            originalDate = day)
        assertEquals(first.id, changed.id)
        assertNotEquals(first.reminderToken, changed.reminderToken)
        assertNull(db.dayNoteDao().findMark(day.toString(), mark.id))
        assertEquals(day.plusDays(1).atTime(7, 0), changed.nextAlert(day.atTime(19, 0)).dueAt(now))
        val off = repository.saveMark(day.plusDays(1), mark.id, null, alerts = "", editingId = first.id)
        assertNull(off.reminderTime)
        assertTrue(scheduled.isEmpty())
        assertNull(repository.saveMark(day.plusDays(1), mark.id, null).reminderTime)
    }

    @Test fun anniversaryAlertsCrossYearsAndHandleLeapDays() = runBlocking {
        val origin = LocalDate.of(2027, 1, 1)
        val note = repository.save(origin, "Aniversario", null, repeatYearly = true, alerts = "1@19:00,0@08:00")
        val first = origin.minusDays(1).atTime(19, 0)
        assertEquals(first, note.dueAt(LocalDateTime.now(clock)))
        assertEquals(origin, note.eventDay(first))
        val second = note.nextAlert(first)
        assertEquals(origin.atTime(8, 0), second.dueAt(first))
        assertEquals(first.plusYears(1), second.nextAlert(origin.atTime(8, 0)).dueAt(first))
        val leap = note.copy(date = "2028-02-29").nextAlert(LocalDateTime.parse("2029-02-01T00:00"))
        assertEquals("2029-02-27", leap.alarmDate)
    }

    @Test fun defaultsSkipExpiredTimesAndEditsIgnoreLaterCatalogChanges() = runBlocking {
        val mark = Mark.guard(GuardShift.DAY).copy(defaultAlerts = "1@19:00,15")
        db.markDao().insert(mark)
        val entry = repository.saveMark(date, mark.id, GuardShift.DAY.defaultHours)
        assertEquals("15", entry.alerts)
        db.markDao().update(mark.copy(defaultAlerts = "0"))
        assertEquals("15", repository.saveMark(date, mark.id, GuardShift.DAY.defaultHours, "Nuevo").alerts)
        assertEquals("0", repository.saveMark(date.plusDays(1), mark.id, GuardShift.DAY.defaultHours).alerts)
        assertTrue(runCatching {
            repository.saveMark(date.plusDays(1), mark.id, null, originalDate = date)
        }.isFailure)
        assertEquals(2, scheduled.size)
    }

    @Test fun hourBeforeMidnightUsesPreviousDayWithoutChangingTheNoteDate() = runBlocking {
        val day = date.plusDays(3)
        val saved = repository.save(day, "Curso", null, alerts = "60~00:30,1@19:00")
        val first = day.minusDays(1).atTime(19, 0)
        assertEquals(first, saved.dueAt(LocalDateTime.now(clock)))
        val next = saved.nextAlert(first)
        assertEquals(day.minusDays(1).atTime(23, 30), next.dueAt(first))
        assertEquals(day, next.eventDay(next.dueAt(first)!!))
        assertEquals("60~00:30,1@19:00", db.dayNoteDao().find(saved.id)!!.alerts)
    }

    @Test fun customDateMayBeMoreThanOneYearAheadOfTheReminder() = runBlocking {
        val day = date.plusDays(800)
        val saved = repository.save(day, "Curso", null, repeatYearly = true, alerts = "800@18:30")
        val first = date.atTime(18, 30)
        assertEquals(first, saved.dueAt(LocalDateTime.now(clock)))
        assertEquals(day, saved.eventDay(first))
        val next = saved.nextAlert(first)
        assertEquals(day.plusYears(1), next.eventDay(next.dueAt(first)!!))
    }

    @Test fun previousHourOffsetsConvertWithoutChangingTheAlarmOrRequiringAShift() = runBlocking {
        val mark = Mark.guard(GuardShift.NIGHT)
        db.markDao().insert(mark)
        val day = date.plusDays(2)
        val old = repository.saveMark(day, mark.id, GuardShift.NIGHT.defaultHours, alerts = "120")
        val saved = repository.saveMark(day, mark.id, null, alerts = "1@22:00", editingId = old.id)
        assertEquals(old.reminderToken, saved.reminderToken)
        assertEquals(old.dueAt(LocalDateTime.now(clock)), saved.dueAt(LocalDateTime.now(clock)))
        assertNull(saved.markHours)
        assertEquals("1@22:00", saved.alerts)
    }
}
