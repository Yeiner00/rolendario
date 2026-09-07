package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import android.content.Intent
import android.app.PendingIntent
import android.app.AlarmManager
import android.provider.CalendarContract
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.database.AppDatabase
import com.example.data.entity.CustomPayDate
import com.example.data.entity.ShiftConfig
import com.example.data.entity.UserEvent
import com.example.data.repository.ShiftRepository
import com.example.utils.VacationCalculator
import com.example.utils.VacationOption
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

@OptIn(FlowPreview::class)
class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = application.getSharedPreferences("turnosync_prefs", Context.MODE_PRIVATE)
    private val db = AppDatabase.getDatabase(application)
    private val repository = ShiftRepository(
        db.shiftConfigDao(),
        db.userEventDao(),
        db.customPayDateDao()
    )
    private val initialShiftConfig = loadInitialShiftConfig()

    // Calendar navigation states
    private val _currentMonth = MutableStateFlow(YearMonth.now())
    val currentMonth: StateFlow<YearMonth> = _currentMonth.asStateFlow()

    private val _selectedDate = MutableStateFlow(LocalDate.now())
    val selectedDate: StateFlow<LocalDate> = _selectedDate.asStateFlow()

    // Config & Preferences
    val shiftConfig: StateFlow<ShiftConfig> = repository.shiftConfig
        .map { it?.also(::cacheQuickShiftConfig) ?: initialShiftConfig }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), initialShiftConfig)

    val allEvents: StateFlow<List<UserEvent>> = repository.allEvents
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allPayDates: StateFlow<List<CustomPayDate>> = repository.allPayDates
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _calendarSyncEnabled = MutableStateFlow(
        prefs.getBoolean("calendar_sync_enabled", false)
    )
    val calendarSyncEnabled: StateFlow<Boolean> = _calendarSyncEnabled.asStateFlow()

    private val _deviceEvents = MutableStateFlow<List<UserEvent>>(emptyList())
    val deviceEvents: StateFlow<List<UserEvent>> = _deviceEvents.asStateFlow()

    private val _vacationDaysCount = MutableStateFlow(
        prefs.getInt("vacation_days_count", 15)
    )
    val vacationDaysCount: StateFlow<Int> = _vacationDaysCount.asStateFlow()

    private val _vacationOptions = MutableStateFlow<List<VacationOption>>(emptyList())
    val vacationOptions: StateFlow<List<VacationOption>> = _vacationOptions.asStateFlow()

    init {
        viewModelScope.launch {
            repository.checkAndPrepopulate()
            // Pull in initial external device calendar events if enabled
            if (_calendarSyncEnabled.value) {
                syncDeviceCalendar()
            }
        }

        // Sync GCal con debounce: evita query a CalendarContract en cada frame del swipe.
        // Solo dispara 400ms después de que el mes se asienta.
        combine(_currentMonth, _calendarSyncEnabled) { month, enabled ->
            Pair(month, enabled)
        }.debounce(400)
            .distinctUntilChanged()
            .onEach { (month, enabled) ->
            if (enabled) {
                syncDeviceCalendar(month)
            } else {
                _deviceEvents.value = emptyList()
            }
        }.launchIn(viewModelScope)
    }

    fun selectDate(date: LocalDate) {
        _selectedDate.value = date
    }

    fun nextMonth() {
        _currentMonth.value = _currentMonth.value.plusMonths(1)
    }

    fun prevMonth() {
        _currentMonth.value = _currentMonth.value.minusMonths(1)
    }

    fun selectMonth(yearMonth: YearMonth) {
        _currentMonth.value = yearMonth
    }

    fun goToToday() {
        _currentMonth.value = YearMonth.now()
        _selectedDate.value = LocalDate.now()
    }

    fun setVacationDays(days: Int) {
        val safeDays = days.coerceAtLeast(1)
        _vacationDaysCount.value = safeDays
        prefs.edit().putInt("vacation_days_count", safeDays).apply()
        clearVacationOptions()
    }

    fun clearVacationOptions() {
        _vacationOptions.value = emptyList()
    }

    fun toggleCalendarSync(enabled: Boolean, context: Context = getApplication()) {
        _calendarSyncEnabled.value = enabled
        prefs.edit().putBoolean("calendar_sync_enabled", enabled).apply()
        if (enabled) {
            syncDeviceCalendar(_currentMonth.value)
        } else {
            _deviceEvents.value = emptyList()
        }
    }

    // Save and schedule local reminders
    fun saveShiftConfig(work: Int, free: Int, refDate: String, refType: String) {
        viewModelScope.launch {
            clearVacationOptions()
            val current = shiftConfig.value
            saveConfig(
                current.copy(
                    workDays = work,
                    freeDays = free,
                    referenceDate = refDate,
                    referenceType = refType
                )
            )
        }
    }

    fun saveColors(workColor: Int, freeColor: Int) {
        viewModelScope.launch {
            val current = shiftConfig.value
            saveConfig(
                current.copy(
                    workColorArgb = workColor,
                    freeColorArgb = freeColor
                )
            )
        }
    }

    fun saveLabels(workLabel: String, freeLabel: String) {
        viewModelScope.launch {
            val current = shiftConfig.value
            saveConfig(
                current.copy(
                    workLabel = workLabel.trim().ifEmpty { "Trabajo" },
                    freeLabel = freeLabel.trim().ifEmpty { "Libre" }
                )
            )
        }
    }

    fun savePayDateSettings(show: Boolean, style: String) {
        viewModelScope.launch {
            val current = shiftConfig.value
            saveConfig(
                current.copy(
                    showPayDates = show,
                    payDateIndicatorStyle = style
                )
            )
        }
    }

    private suspend fun saveConfig(config: ShiftConfig) {
        cacheQuickShiftConfig(config)
        repository.saveShiftConfig(config)
    }

    private fun loadQuickShiftConfig(): ShiftConfig {
        return ShiftConfig(
            workDays = prefs.getInt("quick_work_days", 8),
            freeDays = prefs.getInt("quick_free_days", 8),
            referenceDate = prefs.getString("quick_reference_date", "2026-05-19") ?: "2026-05-19",
            referenceType = prefs.getString("quick_reference_type", "WORK") ?: "WORK",
            workColorArgb = prefs.getInt("quick_work_color", 0xFF1B5E20.toInt()),
            freeColorArgb = prefs.getInt("quick_free_color", 0xFFFFAB91.toInt()),
            workLabel = prefs.getString("quick_work_label", "Trabajo") ?: "Trabajo",
            freeLabel = prefs.getString("quick_free_label", "Libre") ?: "Libre",
            showPayDates = prefs.getBoolean("quick_show_pay_dates", true),
            payDateIndicatorStyle = prefs.getString("quick_pay_date_style", "DOT") ?: "DOT"
        )
    }

    private fun loadInitialShiftConfig(): ShiftConfig {
        return loadQuickShiftConfig()
    }

    private fun cacheQuickShiftConfig(config: ShiftConfig) {
        prefs.edit()
            .putInt("quick_work_days", config.workDays)
            .putInt("quick_free_days", config.freeDays)
            .putString("quick_reference_date", config.referenceDate)
            .putString("quick_reference_type", config.referenceType)
            .putInt("quick_work_color", config.workColorArgb)
            .putInt("quick_free_color", config.freeColorArgb)
            .putString("quick_work_label", config.workLabel)
            .putString("quick_free_label", config.freeLabel)
            .putBoolean("quick_show_pay_dates", config.showPayDates)
            .putString("quick_pay_date_style", config.payDateIndicatorStyle)
            .apply()
    }

    fun addEvent(title: String, description: String, date: String, time: String, reminderMinutes: Int) {
        viewModelScope.launch {
            val event = UserEvent(
                title = title,
                description = description,
                date = date,
                time = time,
                reminderMinutes = reminderMinutes
            )
            val generatedId = repository.insertEvent(event).toInt()

            val context = getApplication<Application>()
            // Schedule Alarm if needed
            if (reminderMinutes >= 0) {
                scheduleAlert(context, generatedId, title, description, date, time, reminderMinutes)
            }

            // Sync with Google Calendar if enabled
            if (_calendarSyncEnabled.value) {
                writeToDeviceCalendar(context, title, description, date, time)
                syncDeviceCalendar(_currentMonth.value)
            }
        }
    }

    fun deleteEvent(event: UserEvent) {
        viewModelScope.launch {
            repository.deleteEvent(event)
            cancelAlert(getApplication(), event.id)

            if (_calendarSyncEnabled.value) {
                // Device sync: simple refresh of items
                syncDeviceCalendar(_currentMonth.value)
            }
        }
    }

    // Alarm integration
    private fun scheduleAlert(context: Context, eventId: Int, title: String, desc: String, dateStr: String, timeStr: String, reminderMinutes: Int) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val date = try { LocalDate.parse(dateStr) } catch(e: Exception) { return }
        val time = try {
            if (timeStr.isNotEmpty()) java.time.LocalTime.parse(timeStr) else java.time.LocalTime.of(8, 0)
        } catch(e: Exception) {
            java.time.LocalTime.of(8, 0)
        }

        val eventDateTime = java.time.LocalDateTime.of(date, time)
        val triggerMs = eventDateTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli() - (reminderMinutes * 60 * 1000L)

        if (triggerMs <= System.currentTimeMillis()) return

        val intent = Intent(context, com.example.receiver.EventReminderReceiver::class.java).apply {
            putExtra("eventId", eventId)
            putExtra("eventTitle", title)
            putExtra("eventDesc", if (desc.isNotEmpty()) desc else "Recordatorio de Rolendario")
        }

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            eventId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        try {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                if (alarmManager.canScheduleExactAlarms()) {
                    alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMs, pendingIntent)
                } else {
                    alarmManager.set(AlarmManager.RTC_WAKEUP, triggerMs, pendingIntent)
                }
            } else {
                alarmManager.setExact(AlarmManager.RTC_WAKEUP, triggerMs, pendingIntent)
            }
        } catch (e: Exception) {
            alarmManager.set(AlarmManager.RTC_WAKEUP, triggerMs, pendingIntent)
        }
    }

    private fun cancelAlert(context: Context, eventId: Int) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, com.example.receiver.EventReminderReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            eventId,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }

    // Google Device Calendar Provider Syncer
    fun syncDeviceCalendar(month: YearMonth = _currentMonth.value) {
        val startOfMonth = LocalDate.of(month.year, month.month, 1)
        val endOfMonth = startOfMonth.plusMonths(1).minusDays(1)
        
        val startMs = startOfMonth.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val endMs = endOfMonth.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

        val context = getApplication<Application>()
        viewModelScope.launch {
            val list = queryDeviceCalendarEvents(context, startMs, endMs)
            _deviceEvents.value = list
        }
    }

    private suspend fun queryDeviceCalendarEvents(context: Context, startMs: Long, endMs: Long): List<UserEvent> = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        val list = mutableListOf<UserEvent>()
        val projection = arrayOf(
            CalendarContract.Events._ID,
            CalendarContract.Events.TITLE,
            CalendarContract.Events.DESCRIPTION,
            CalendarContract.Events.DTSTART
        )
        val selection = "${CalendarContract.Events.DTSTART} >= ? AND ${CalendarContract.Events.DTSTART} <= ?"
        val selectionArgs = arrayOf(startMs.toString(), endMs.toString())

        try {
            val cursor = context.contentResolver.query(
                CalendarContract.Events.CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                null
            )
            cursor?.use {
                val titleCol = it.getColumnIndex(CalendarContract.Events.TITLE)
                val descCol = it.getColumnIndex(CalendarContract.Events.DESCRIPTION)
                val startCol = it.getColumnIndex(CalendarContract.Events.DTSTART)
                while (it.moveToNext()) {
                    val title = if (titleCol >= 0) it.getString(titleCol) ?: "" else ""
                    val desc = if (descCol >= 0) it.getString(descCol) ?: "" else ""
                    val start = if (startCol >= 0) it.getLong(startCol) else 0L
                    if (start > 0) {
                        val localDate = java.time.Instant.ofEpochMilli(start)
                            .atZone(ZoneId.systemDefault())
                            .toLocalDate()
                        val localTime = java.time.Instant.ofEpochMilli(start)
                            .atZone(ZoneId.systemDefault())
                            .toLocalTime()
                        list.add(
                            UserEvent(
                                id = -999, // Magic identifier
                                title = "GCal: $title",
                                description = desc,
                                date = localDate.toString(),
                                time = localTime.toString().take(5)
                            )
                        )
                    }
                }
            }
        } catch (e: Exception) {
            // Permission or other SQLite fail, suppress
        }
        list
    }

    private suspend fun writeToDeviceCalendar(context: Context, title: String, desc: String, dateStr: String, timeStr: String) = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        val values = android.content.ContentValues()
        val date = try { LocalDate.parse(dateStr) } catch(e: Exception) { return@withContext }
        val time = try {
            if (timeStr.isNotEmpty()) java.time.LocalTime.parse(timeStr) else java.time.LocalTime.of(8, 0)
        } catch(e: Exception) {
            java.time.LocalTime.of(8, 0)
        }
        val dateTime = java.time.LocalDateTime.of(date, time)
        val startMs = dateTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

        values.put(CalendarContract.Events.CALENDAR_ID, 1) // Primary calendar
        values.put(CalendarContract.Events.TITLE, title)
        values.put(CalendarContract.Events.DESCRIPTION, desc)
        values.put(CalendarContract.Events.DTSTART, startMs)
        values.put(CalendarContract.Events.DTEND, startMs + 3600_000) // 1 Hour
        values.put(CalendarContract.Events.EVENT_TIMEZONE, ZoneId.systemDefault().id)

        try {
            context.contentResolver.insert(CalendarContract.Events.CONTENT_URI, values)
        } catch (e: Exception) {
            // Suppress writing failures
        }
    }

    // Vacations Calculator algorithm implementation
    fun calculateVacationOptions(): List<VacationOption> {
        val options = VacationCalculator.calculateOptions(shiftConfig.value, _vacationDaysCount.value)
        _vacationOptions.value = options
        return options
    }
}
