package io.github.yeiner00.rolendario.notifications

import io.github.yeiner00.rolendario.ui.screens.AppLocale
import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Notification
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import io.github.yeiner00.rolendario.MainActivity
import io.github.yeiner00.rolendario.R
import io.github.yeiner00.rolendario.data.database.AppDatabase
import io.github.yeiner00.rolendario.data.entity.DayNote
import io.github.yeiner00.rolendario.data.repository.DayNoteRepository
import io.github.yeiner00.rolendario.data.repository.NoteReminderScheduler
import io.github.yeiner00.rolendario.data.entity.eventDay
import io.github.yeiner00.rolendario.data.entity.nextAlert
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock

class DayNoteReminders(private val context: Context) : NoteReminderScheduler {
    private val alarms = context.getSystemService(AlarmManager::class.java)

    fun precise() = Build.VERSION.SDK_INT < 31 || alarms.canScheduleExactAlarms()

    override fun schedule(note: DayNote) {
        val due = note.dueAt(LocalDateTime.now()) ?: return
        val millis = due.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val trigger = millis.coerceAtLeast(System.currentTimeMillis())
        val intent = pendingIntent(note.id, note.reminderToken)
        if (precise()) try {
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, intent)
            return
        } catch (_: SecurityException) {
            // El usuario puede revocar el acceso entre la comprobación y la llamada.
        }
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, intent)
    }

    override fun cancel(id: String) {
        alarms.cancel(pendingIntent(id, null))
        NotificationManagerCompat.from(context).cancel(id, 0)
    }

    private fun pendingIntent(id: String, token: String?): PendingIntent = PendingIntent.getBroadcast(
        context, 0, Intent(context, DayNoteAlarmReceiver::class.java).apply {
            data = Uri.Builder().scheme("rolendario").authority("note").appendPath(id).build()
            putExtra(EXTRA_NOTE_ID, id)
            putExtra(EXTRA_TOKEN, token)
        }, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(CHANNEL, context.getString(R.string.notification_channel), NotificationManager.IMPORTANCE_DEFAULT)
            )
        }
    }

    fun notificationsEnabled(): Boolean {
        ensureChannel()
        return (Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(context,
            Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) &&
            NotificationManagerCompat.from(context).areNotificationsEnabled() &&
            (Build.VERSION.SDK_INT < 26 || context.getSystemService(NotificationManager::class.java)
                .getNotificationChannel(CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE)
    }

    companion object {
        const val CHANNEL = "day_note_reminders"
        const val EXTRA_DATE = "note_date"
        // Datos del aviso programado; el receptor los lee con las mismas claves.
        const val EXTRA_NOTE_ID = "id"
        const val EXTRA_TOKEN = "token"
        fun repository(context: Context) = DayNoteRepository(AppDatabase.getDatabase(context), DayNoteReminders(context))
    }
}

class DayNoteAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getStringExtra(DayNoteReminders.EXTRA_NOTE_ID) ?: return
        val token = intent.getStringExtra(DayNoteReminders.EXTRA_TOKEN) ?: return
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                deliver(context, id, token, AppDatabase.getDatabase(context))
            } catch (failure: Exception) {
                Log.e("DayNotes", "No se pudo entregar un aviso", failure)
            } finally { pending.finish() }
        }
    }

    @Suppress("MissingPermission") // Comprobado antes de publicar; un fallo deja el aviso pendiente.
    internal suspend fun deliver(
        context: Context, id: String, token: String, database: AppDatabase,
        publish: (String, Int, Notification) -> Unit = { tag, notificationId, notification ->
            NotificationManagerCompat.from(context).notify(tag, notificationId, notification)
        }
    ) {
        DayNoteRepository.operations.withLock {
            val dao = database.dayNoteDao()
            val note = dao.find(id) ?: return@withLock
            if (note.reminderToken != token) return@withLock
            val dueAt = note.dueAt(LocalDateTime.now()) ?: return@withLock
            val reminder = DayNoteReminders(context)
            val due = dueAt.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            if (due > System.currentTimeMillis()) {
                reminder.schedule(note)
                return@withLock
            }
            if (!reminder.notificationsEnabled()) return@withLock
            val eventDay = note.eventDay(dueAt)
            val body = note.markId?.let {
                listOfNotNull(database.markDao().find(it)?.name ?: context.getString(R.string.mark_deleted),
                    note.markDetail, note.markHours).joinToString(" · ")
            } ?: note.text
            val openDay = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                data = Uri.Builder().scheme("rolendario").authority("day").appendPath(note.id).build()
                putExtra(DayNoteReminders.EXTRA_DATE, eventDay.toString())
            }
            val open = PendingIntent.getActivity(context, 0, openDay,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val formattedDate = eventDay.format(java.time.format.DateTimeFormatter.ofPattern(
                context.getString(R.string.date_numeric_pattern), AppLocale.resolve(context.resources)))
            // Versión visible con el teléfono bloqueado: la fecha, sin el texto de la nota.
            val publicVersion = NotificationCompat.Builder(context, DayNoteReminders.CHANNEL)
                .setSmallIcon(R.drawable.symbol_edit)
                .setContentTitle(context.getString(R.string.notification_public_title))
                .setContentText(context.getString(R.string.notification_public_text, formattedDate))
                .setContentIntent(open).setAutoCancel(true).build()
            val notification = NotificationCompat.Builder(context, DayNoteReminders.CHANNEL)
                .setSmallIcon(R.drawable.symbol_edit)
                .setContentTitle(context.getString(R.string.notification_title, formattedDate))
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setPublicVersion(publicVersion)
                .setContentIntent(open).setAutoCancel(true).build()
            // Si publicar falla, no declarar una entrega que nunca ocurrió.
            // Tras una interrupción, el mismo tag/id reemplaza el aviso al reintentar.
            publish(id, 0, notification)
            if (note.alerts != null) {
                // Si el teléfono estuvo apagado, agrupar los avisos vencidos en uno solo.
                val next = note.nextAlert(maxOf(dueAt, LocalDateTime.now()))
                dao.save(next)
                if (!next.delivered) reminder.schedule(next)
            } else if (note.repeatYearly) {
                // El anual sigue activo: queda programado para el año siguiente.
                val occurrence = dueAt.toLocalDate().toString()
                dao.markOccurrenceDelivered(id, token, occurrence)
                reminder.schedule(note.copy(deliveredOccurrence = occurrence))
            } else dao.markDelivered(id, token)
        }
    }
}

class DayNoteRestoreReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in setOf(Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_TIME_CHANGED,
                Intent.ACTION_TIMEZONE_CHANGED, AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED,
                Intent.ACTION_MY_PACKAGE_REPLACED)) return
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try { DayNoteReminders.repository(context).reschedule() }
            catch (failure: Exception) { Log.e("DayNotes", "No se pudieron restaurar los avisos", failure) }
            finally { pending.finish() }
        }
    }
}
