package io.github.yeiner00.rolendario.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import io.github.yeiner00.rolendario.data.database.AppDatabase
import io.github.yeiner00.rolendario.data.entity.DayNote
import io.github.yeiner00.rolendario.data.entity.GuardShift
import io.github.yeiner00.rolendario.data.entity.Mark
import io.github.yeiner00.rolendario.data.entity.MarkDraft
import java.time.LocalDate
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
class MarkRepositoryTest {
    private lateinit var db: AppDatabase
    private lateinit var marks: MarkRepository
    private val extra = MarkDraft("Horas extra", "clock", "HE", "green")
    private val date = LocalDate.of(2026, 12, 7)

    @Before fun setup() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java).build()
        marks = MarkRepository(db)
    }
    @After fun close() { db.close() }

    private suspend fun catalog() = marks.observeAll().first()

    @Test fun `new marks go to the end and suggested guards come back with their own id`() = runBlocking {
        val created = marks.create(extra)
        assertTrue(created.id.startsWith("m-"))
        assertEquals(0, created.position)
        val night = marks.create(Mark.guard(GuardShift.NIGHT).draft, GuardShift.NIGHT.name)
        assertEquals(Mark.guard(GuardShift.NIGHT).copy(position = 1), night)
        assertEquals(listOf(created, night), catalog())
        // Si el id preferido ya está tomado (renombrada), la nueva lleva uno propio.
        marks.update("NIGHT", Mark.guard(GuardShift.NIGHT).draft.copy(name = "Noche"))
        val again = marks.create(Mark.guard(GuardShift.NIGHT).draft, GuardShift.NIGHT.name)
        assertNotEquals("NIGHT", again.id)
        assertEquals(2, again.position)
    }

    @Test fun `names must be filled and unique`() = runBlocking {
        marks.create(extra)
        assertThrows(IllegalArgumentException::class.java) { runBlocking { marks.create(extra.copy(name = "  horas EXTRA ")) } }
        assertThrows(IllegalArgumentException::class.java) { runBlocking { marks.create(extra.copy(name = " ")) } }
        assertEquals(1, catalog().size)
        Unit
    }

    @Test fun `editing keeps id and position and can rename to its own name`() = runBlocking {
        val first = marks.create(extra)
        val second = marks.create(MarkDraft("Disponibilidad", "phone", color = "teal"))
        marks.update(second.id, second.draft.copy(name = "Disponible", letters = "D", hours = "08:00–16:00"))
        marks.update(first.id, first.draft.copy(name = "Horas extra", color = "red"))
        assertEquals(listOf(first.copy(color = "red"), second.copy(name = "Disponible", letters = "D", hours = "08:00–16:00")), catalog())
        assertThrows(IllegalArgumentException::class.java) { runBlocking { marks.update(first.id, first.draft.copy(name = "Disponible")) } }
        assertThrows(IllegalArgumentException::class.java) { runBlocking { marks.update("borrada", extra) } }
        Unit
    }

    @Test fun `moving renumbers the catalog in order`() = runBlocking {
        val a = marks.create(extra)
        val b = marks.create(MarkDraft("Disponibilidad", "phone", color = "teal"))
        val c = marks.create(MarkDraft("Capacitación", "school", color = "brown"))
        marks.move(c.id, 0)
        assertEquals(listOf(c.id, a.id, b.id), catalog().map { it.id })
        assertEquals(listOf(0, 1, 2), catalog().map { it.position })
        marks.move(c.id, 99)
        assertEquals(listOf(a.id, b.id, c.id), catalog().map { it.id })
    }

    @Test fun `deleting a mark keeps its records and their count`() = runBlocking {
        val created = marks.create(extra)
        db.dayNoteDao().save(DayNote("r1", date.toString(), "", markId = created.id, markHours = "15:00–18:00"))
        db.dayNoteDao().save(DayNote("r2", date.plusDays(1).toString(), "", markId = created.id))
        db.dayNoteDao().save(DayNote("n1", date.toString(), "Nota"))
        assertEquals(mapOf(created.id to 2), marks.observeUses().first())
        marks.delete(created.id)
        assertTrue(catalog().isEmpty())
        assertEquals(mapOf(created.id to 2), marks.observeUses().first())
        assertEquals(3, db.dayNoteDao().observeWindow(date.toString(), date.plusDays(1).toString()).first().size)
    }
}
