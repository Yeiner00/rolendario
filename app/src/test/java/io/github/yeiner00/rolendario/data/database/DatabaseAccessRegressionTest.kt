package io.github.yeiner00.rolendario.data.database

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import io.github.yeiner00.rolendario.data.entity.DayNote
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.atomic.AtomicReference

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DatabaseAccessRegressionTest {
    @Test fun concurrentFirstAccessMustReturnOneDatabase() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val field = AppDatabase::class.java.getDeclaredField("INSTANCE").apply { isAccessible = true }
        val previous = field.get(null)
        field.set(null, null)
        val first = AtomicReference<AppDatabase>()
        val second = AtomicReference<AppDatabase>()
        val error = AtomicReference<Throwable>()
        val threads = listOf(first, second).map { result -> Thread {
            try { result.set(AppDatabase.getDatabase(app)) } catch (t: Throwable) { error.set(t) }
        } }
        try {
            synchronized(AppDatabase.Companion) {
                threads.forEach { it.start() }
                val deadline = System.nanoTime() + 5_000_000_000L
                while (threads.any { it.state != Thread.State.BLOCKED } && System.nanoTime() < deadline) Thread.yield()
                assertTrue("Both callers reached the initialization monitor", threads.all { it.state == Thread.State.BLOCKED })
            }
            threads.forEach { it.join(10_000) }
            error.get()?.let { throw AssertionError("Unexpected worker failure", it) }
            assertTrue(threads.none { it.isAlive })
            assertNotNull(first.get())
            assertSame("Concurrent first access must share one Room instance", first.get(), second.get())
        } finally {
            threads.forEach { it.join(10_000) }
            listOfNotNull(first.get(), second.get()).distinct().forEach { it.close() }
            field.set(null, previous)
        }
    }

    @Test fun editingFirstNoteMustPreserveItsDisplayOrder() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val database = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java).build()
        try {
            val dao = database.dayNoteDao()
            val a = DayNote("a", "2026-10-22", "Primera", null, null)
            val b = DayNote("b", "2026-10-22", "Segunda", null, null)
            dao.save(a)
            dao.save(b)
            assertEquals(listOf("a", "b"), dao.observeWindow(a.date, a.date).first().map { it.id })
            dao.save(a.copy(text = "Primera editada"))
            assertEquals(listOf("a", "b"), dao.observeWindow(a.date, a.date).first().map { it.id })
        } finally { database.close() }
    }
}
