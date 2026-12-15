package io.github.yeiner00.rolendario.notifications

import android.Manifest
import android.app.AlarmManager
import android.app.Application
import android.app.NotificationManager
import androidx.core.app.NotificationCompat
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import io.github.yeiner00.rolendario.data.database.AppDatabase
import io.github.yeiner00.rolendario.data.entity.DayNote
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DayNoteRemindersTest {
    private lateinit var app: Application
    private lateinit var db: AppDatabase
    private lateinit var scheduler: DayNoteReminders
    @Before fun setup() {
        app = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java).build()
        scheduler = DayNoteReminders(app)
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        scheduler.ensureChannel()
    }
    @After fun close() { db.close() }

    private fun note(id: String) = DayNote(id, LocalDate.now().toString(), "Detalle $id", "00:00", "token-$id")

    @Test fun `independent alarms replace by note id and cancel only their own note`() {
        val alarms = shadowOf(app.getSystemService(AlarmManager::class.java))
        val first = note("one").copy(date = LocalDate.now().plusDays(1).toString())
        val second = note("two").copy(date = LocalDate.now().plusDays(1).toString())
        scheduler.schedule(first)
        scheduler.schedule(second)
        scheduler.schedule(first.copy(reminderTime = "15:00", reminderToken = "new-token"))
        assertEquals(2, alarms.scheduledAlarms.size)
        scheduler.cancel(first.id)
        assertEquals(1, alarms.scheduledAlarms.size)
        // Robolectric marca este campo como obsoleto pero no ofrece otra forma de leer el PendingIntent.
        @Suppress("DEPRECATION")
        val operation = alarms.scheduledAlarms.single().operation
        val intent = shadowOf(operation).savedIntent
        assertEquals(second.id, intent.getStringExtra(DayNoteReminders.EXTRA_NOTE_ID))
    }

    @Test fun `delivery posts text once and notification targets the saved date`() = runBlocking {
        val note = note("deliver").copy(date = LocalDate.now().minusDays(1).toString())
        db.dayNoteDao().save(note)
        val receiver = DayNoteAlarmReceiver()
        var posts = 0
        val publisher: (String, Int, android.app.Notification) -> Unit = { tag, id, notification ->
            posts++
            app.getSystemService(NotificationManager::class.java).notify(tag, id, notification)
        }
        receiver.deliver(app, note.id, note.reminderToken!!, db, publisher)
        receiver.deliver(app, note.id, note.reminderToken, db, publisher)
        assertEquals("A stable notification identity must not hide repeated posting", 1, posts)
        val notifications = shadowOf(app.getSystemService(NotificationManager::class.java)).allNotifications
        assertEquals(1, notifications.size)
        assertEquals(note.text, notifications.single().extras.getCharSequence("android.text").toString())
        assertEquals(note.date, shadowOf(notifications.single().contentIntent).savedIntent.getStringExtra(DayNoteReminders.EXTRA_DATE))
        assertTrue(db.dayNoteDao().find(note.id)!!.delivered)
    }

    @Test fun `stale deleted or not yet due alarms never post a notification`() = runBlocking {
        val note = note("future").copy(date = LocalDate.now().plusDays(1).toString())
        db.dayNoteDao().save(note)
        val receiver = DayNoteAlarmReceiver()
        receiver.deliver(app, note.id, "old-token", db)
        receiver.deliver(app, "deleted", "deleted-token", db)
        receiver.deliver(app, note.id, note.reminderToken!!, db)
        assertTrue(shadowOf(app.getSystemService(NotificationManager::class.java)).allNotifications.isEmpty())
        assertFalse(db.dayNoteDao().find(note.id)!!.delivered)
        assertEquals(1, shadowOf(app.getSystemService(AlarmManager::class.java)).scheduledAlarms.size)
    }

    @Test fun `permission denial leaves note intact without pretending to deliver`() = runBlocking {
        shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val note = note("denied").copy(date = LocalDate.now().minusDays(1).toString())
        db.dayNoteDao().save(note)
        DayNoteAlarmReceiver().deliver(app, note.id, note.reminderToken!!, db)
        assertEquals(note, db.dayNoteDao().find(note.id))
        assertTrue(shadowOf(app.getSystemService(NotificationManager::class.java)).allNotifications.isEmpty())
    }

    @Test fun `stale token cannot deliver an otherwise due reminder`() = runBlocking {
        val note = note("stale-due").copy(date = LocalDate.now().minusDays(1).toString())
        db.dayNoteDao().save(note)
        val receiver = DayNoteAlarmReceiver()
        var posts = 0
        val publisher: (String, Int, android.app.Notification) -> Unit = { _, _, _ -> posts++ }
        receiver.deliver(app, note.id, "old-token", db, publisher)
        assertEquals(0, posts)
        assertEquals(note, db.dayNoteDao().find(note.id))
        receiver.deliver(app, note.id, note.reminderToken!!, db, publisher)
        assertEquals(1, posts)
        assertTrue(db.dayNoteDao().find(note.id)!!.delivered)
    }

    @Test fun `failed notification posting leaves the reminder pending for a successful retry`() = runBlocking {
        for (failure in listOf(IllegalStateException("dispatch failure"), SecurityException("permission revoked"))) {
            val note = note(failure.javaClass.simpleName).copy(date = LocalDate.now().minusDays(1).toString())
            db.dayNoteDao().save(note)
            val receiver = DayNoteAlarmReceiver()
            val caught = runCatching {
                receiver.deliver(app, note.id, note.reminderToken!!, db) { _, _, _ -> throw failure }
            }.exceptionOrNull()
            assertSame(failure, caught)
            assertEquals(note, db.dayNoteDao().find(note.id))
            var posts = 0
            val publisher: (String, Int, android.app.Notification) -> Unit = { tag, id, _ ->
                assertEquals(note.id, tag)
                assertEquals(0, id)
                posts++
            }
            receiver.deliver(app, note.id, note.reminderToken!!, db, publisher)
            receiver.deliver(app, note.id, note.reminderToken, db, publisher)
            assertEquals(1, posts)
            assertTrue(db.dayNoteDao().find(note.id)!!.delivered)
        }
    }

    @Test fun `reminder hides the note text on the lock screen`() = runBlocking {
        val note = note("private").copy(date = LocalDate.now().minusDays(1).toString())
        db.dayNoteDao().save(note)
        var posted: android.app.Notification? = null
        DayNoteAlarmReceiver().deliver(app, note.id, note.reminderToken!!, db) { _, _, notification -> posted = notification }

        val notification = requireNotNull(posted)
        assertEquals(NotificationCompat.VISIBILITY_PRIVATE, notification.visibility)
        val publicVersion = requireNotNull(notification.publicVersion)
        val publicText = publicVersion.extras.getCharSequence("android.text")?.toString().orEmpty()
        assertFalse("La versión pública no debe contener la nota", publicText.contains(note.text))
        assertTrue(publicText.contains(LocalDate.parse(note.date).format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"))))
        assertEquals("Recordatorio", publicVersion.extras.getCharSequence("android.title")?.toString())
        assertNotNull(publicVersion.contentIntent)
        // Al desbloquear se ve lo mismo que antes.
        assertEquals(note.text, notification.extras.getCharSequence("android.text").toString())
    }

    @Test fun earlyMarkNotificationOpensEventAndQueuesOnlyRemainingAlert() = runBlocking {
        val tomorrow = LocalDate.now().plusDays(1)
        val mark = io.github.yeiner00.rolendario.data.entity.Mark("course", "Capacitación", "school",
            color = "brown", position = 0)
        db.markDao().insert(mark)
        val note = note("early").copy(date = tomorrow.toString(), text = "Primeros auxilios",
            markId = mark.id, markHours = "08:00–16:00", alerts = "2@00:00,60",
            alarmDate = tomorrow.minusDays(2).toString())
        db.dayNoteDao().save(note)
        val receiver = DayNoteAlarmReceiver()
        var posts = 0
        repeat(2) {
            receiver.deliver(app, note.id, note.reminderToken!!, db) { _, _, notification ->
                posts++
                assertEquals(note.date, shadowOf(notification.contentIntent).savedIntent.getStringExtra(DayNoteReminders.EXTRA_DATE))
                assertTrue(notification.extras.getCharSequence("android.text").toString().contains("Capacitación"))
            }
        }
        assertEquals(1, posts)
        assertEquals("07:00", db.dayNoteDao().find(note.id)!!.reminderTime)
        assertEquals(1, shadowOf(app.getSystemService(AlarmManager::class.java)).scheduledAlarms.size)
    }
}
