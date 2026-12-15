package io.github.yeiner00.rolendario.ui.viewmodel

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import io.github.yeiner00.rolendario.data.database.AppDatabase
import io.github.yeiner00.rolendario.data.entity.DayNote
import io.github.yeiner00.rolendario.data.repository.DayNoteRepository
import io.github.yeiner00.rolendario.data.repository.NoteReminderScheduler
import java.time.LocalDate
import java.time.YearMonth
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ReminderRestoreThreadTest {
    @Test fun restorationLeavesCallerThreadAndCoalescesOverlappingResumes() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        val dispatcher = Executors.newSingleThreadExecutor { Thread(it, "reminder-restoration-test") }.asCoroutineDispatcher()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        val calls = AtomicInteger()
        val schedulingThread = AtomicReference<Thread>()
        val caller = Thread.currentThread()
        try {
            database.dayNoteDao().save(DayNote("restore", "2026-10-22", "Aviso", "08:00", "token"))
            val repository = DayNoteRepository(database, object : NoteReminderScheduler {
                override fun schedule(note: DayNote) {
                    schedulingThread.set(Thread.currentThread())
                    calls.incrementAndGet()
                    entered.countDown()
                    check(release.await(5, TimeUnit.SECONDS))
                }
                override fun cancel(id: String) = Unit
            }, reminderDispatcher = dispatcher)
            val date = LocalDate.of(2026, 10, 22)
            val notes = DayNotesState(repository, scope, MutableStateFlow(YearMonth.from(date)), MutableStateFlow(date))
            val firstRestore = notes.restoreReminders()
            val overlappingRestore = notes.restoreReminders()
            assertSame(firstRestore, overlappingRestore)
            assertTrue(entered.await(5, TimeUnit.SECONDS))
            assertNotSame(caller, schedulingThread.get())
            assertTrue(schedulingThread.get().name.startsWith("reminder-restoration-test"))
            release.countDown()
            withTimeout(5_000) { firstRestore.join() }
            assertEquals(1, calls.get())
            // A later resume must still recover alarms; only overlapping work is coalesced.
            val laterRestore = notes.restoreReminders()
            withTimeout(5_000) { laterRestore.join() }
            assertEquals(2, calls.get())
        } finally {
            release.countDown(); scope.cancel(); dispatcher.close(); database.close()
        }
    }
}
