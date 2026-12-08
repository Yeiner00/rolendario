package io.github.yeiner00.rolendario.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import io.github.yeiner00.rolendario.data.database.AppDatabase
import io.github.yeiner00.rolendario.data.entity.DayNote
import io.github.yeiner00.rolendario.data.entity.DayNoteCounts
import io.github.yeiner00.rolendario.data.entity.GuardHours
import io.github.yeiner00.rolendario.data.entity.GuardSchedule
import io.github.yeiner00.rolendario.data.entity.GuardShift
import io.github.yeiner00.rolendario.data.entity.Mark
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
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
        assertEquals(setOf(date, otherDate), repository.observeCalendarCounts().first().keys)
        repository.delete(first)
        assertEquals(setOf(date, otherDate), repository.observeCalendarCounts().first().keys)
        repository.delete(second)
        assertEquals(setOf(otherDate), repository.observeCalendarCounts().first().keys)
        val recreated = DayNoteRepository(db, object : NoteReminderScheduler {
            override fun schedule(note: DayNote) = Unit
            override fun cancel(id: String) = Unit
        })
        assertEquals(setOf(otherDate), recreated.observeCalendarCounts().first().keys)
        recreated.delete(other)
        assertTrue(repository.observeCalendarCounts().first().keys.isEmpty())
    }

    @Test fun `calendar counts distinguish notes and reminders after edits delivery and deletion`() = runBlocking {
        val note = repository.save(date, "Nota", null)
        val reminder = repository.save(date, "Aviso", LocalTime.of(14, 0))
        val otherDate = date.plusDays(1)
        repository.save(otherDate, "Otra fecha", null)
        assertEquals(mapOf(date to DayNoteCounts(1, 1), otherDate to DayNoteCounts(1, 0)),
            repository.observeCalendarCounts().first())
        db.dayNoteDao().markDelivered(reminder.id, reminder.reminderToken!!)
        assertEquals(DayNoteCounts(1, 1), repository.observeCalendarCounts().first()[date])
        repository.save(date, "Solo texto", null, reminder.id)
        assertEquals(DayNoteCounts(2, 0), repository.observeCalendarCounts().first()[date])
        repository.delete(note)
        assertEquals(DayNoteCounts(1, 0), repository.observeCalendarCounts().first()[date])
        repository.delete(reminder)
        assertFalse(repository.observeCalendarCounts().first().containsKey(date))
    }

    @Test fun `expired reminder saved unchanged stays a reminder without a new alarm`() = runBlocking {
        val past = DayNote("old", date.minusDays(1).toString(), "Viejo", "08:00", "old-token", delivered = true)
        db.dayNoteDao().save(past)
        val saved = repository.save(date.minusDays(1), "Viejo editado", LocalTime.of(8, 0), past.id)
        assertEquals(past.copy(text = "Viejo editado"), saved)
        assertTrue(scheduled.isEmpty())
        // Cambiar la hora a otra ya pasada sigue siendo un error.
        try { repository.save(date.minusDays(1), "Viejo", LocalTime.of(9, 0), past.id); fail("Expected validation failure") }
        catch (expected: IllegalArgumentException) { assertEquals("Elige una hora futura para el aviso.", expected.message) }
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

    @Test fun `a day keeps a single guard that can switch shift and be deleted`() = runBlocking {
        repository.save(date, "Relevo a las 18:00", null)
        val first = repository.saveGuard(date, GuardShift.DAY)
        val switched = repository.saveGuard(date, GuardShift.NIGHT)
        assertEquals(first.id, switched.id)
        val day = repository.observeWindow(date, date).first()
        assertEquals(1, day.count { it.guardShift != null })
        assertEquals(GuardShift.NIGHT, day.single { it.guardShift != null }.guardShift)
        // La guardia no cuenta como nota en el calendario: tiene su propio marcador.
        assertEquals(DayNoteCounts(notes = 1, reminders = 0, marks = listOf(GuardShift.NIGHT.name)), repository.observeCalendarCounts().first()[date])
        assertTrue(scheduled.isEmpty())
        repository.delete(switched)
        assertEquals(DayNoteCounts(notes = 1, reminders = 0), repository.observeCalendarCounts().first()[date])
    }

    @Test fun `each guard keeps the hours it was saved with`() = runBlocking {
        val evening = GuardHours(java.time.LocalTime.of(14, 0), java.time.LocalTime.of(1, 0))
        val first = repository.saveGuard(date, GuardShift.DAY, evening)
        assertEquals("14:00–01:00", first.markHours)
        // Mismo turno con otro horario configurado: conserva el que se trabajó.
        val again = repository.saveGuard(date, GuardShift.DAY, GuardShift.DAY.defaultHours)
        assertEquals("14:00–01:00", again.markHours)
        // Cambiar a noche toma el horario configurado para la noche.
        val night = repository.saveGuard(date, GuardShift.NIGHT, GuardShift.NIGHT.defaultHours)
        assertEquals("00:00–11:00", night.guardHoursText)
    }

    @Test fun `a day can carry several marks but each mark only once`() = runBlocking {
        db.markDao().insertIfMissing(Mark("extra", "Horas extra", "clock", "HE", "green", null, 2))
        db.markDao().insertIfMissing(Mark.guard(GuardShift.NIGHT))
        repository.save(date, "Relevo", null)
        val night = repository.saveGuard(date, GuardShift.NIGHT)
        val extra = repository.saveMark(date, "extra", GuardHours(LocalTime.of(15, 0), LocalTime.of(18, 0)))
        // Registrar la misma marca otra vez actualiza su horario en lugar de duplicarla.
        val again = repository.saveMark(date, "extra", GuardHours(LocalTime.of(15, 0), LocalTime.of(19, 0)))
        assertEquals(extra.id, again.id)
        assertEquals("15:00–19:00", again.markHours)
        val withoutHours = repository.saveMark(date, "extra", null)
        assertEquals(extra.id, withoutHours.id)
        assertNull(withoutHours.markHours)
        assertEquals(listOf(night.id, extra.id), repository.observeWindow(date, date).first().filter { it.isMark }.map { it.id })
        assertEquals(DayNoteCounts(notes = 1, reminders = 0, marks = listOf("NIGHT", "extra")),
            repository.observeCalendarCounts().first()[date])
        assertEquals(GuardShift.NIGHT, repository.observeCalendarCounts().first().getValue(date).guard)
        // Una marca que ya no está en el catálogo no se registra.
        assertThrows(IllegalArgumentException::class.java) { runBlocking { repository.saveMark(date, "borrada", null) } }
        Unit
    }

    @Test fun `a guard takes the hours of its mark and adds the mark when the catalog lacks it`() = runBlocking {
        // Instalación nueva: el catálogo está vacío y la guardia lo completa con su marca.
        val day = repository.saveGuard(date, GuardShift.DAY)
        assertEquals("13:00–00:00", day.markHours)
        assertEquals(listOf(Mark.guard(GuardShift.DAY)), db.markDao().observeAll().first())
        MarkRepository(db).saveGuardSchedule(GuardSchedule(
            GuardHours(LocalTime.of(12, 0), LocalTime.of(23, 0)), GuardHours(LocalTime.of(23, 0), LocalTime.of(10, 0))))
        assertEquals(listOf("12:00–23:00", "23:00–10:00"), db.markDao().observeAll().first().map { it.hours })
        val night = repository.saveGuard(date.plusDays(1), GuardShift.NIGHT)
        assertEquals("23:00–10:00", night.markHours)
        // La guardia ya registrada conserva el horario con que se trabajó.
        assertEquals("13:00–00:00", repository.saveGuard(date, GuardShift.DAY).markHours)
        assertEquals(GuardSchedule(GuardHours(LocalTime.of(12, 0), LocalTime.of(23, 0)),
            GuardHours(LocalTime.of(23, 0), LocalTime.of(10, 0))), MarkRepository(db).observeGuardSchedule().first())
    }
}
