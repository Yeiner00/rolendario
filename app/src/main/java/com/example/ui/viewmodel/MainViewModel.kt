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
import com.example.utils.CRHolidayConfig
import com.example.utils.ShiftCalculator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.ChronoUnit

data class VacationOption(
    val startDate: LocalDate,
    val endDate: LocalDate,
    val precedingFreeDays: Int,
    val vacationDaysConsumed: Int,
    val sundaysCount: Int,
    val holidaysIncluded: List<Pair<String, LocalDate>>,
    val totalEnjoyedDays: Int
)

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

    private val _calendarSyncEnabled = MutableStateFlow(false)
    val calendarSyncEnabled: StateFlow<Boolean> = _calendarSyncEnabled.asStateFlow()

    private val _deviceEvents = MutableStateFlow<List<UserEvent>>(emptyList())
    val deviceEvents: StateFlow<List<UserEvent>> = _deviceEvents.asStateFlow()

    private val _vacationDaysCount = MutableStateFlow(15)
    val vacationDaysCount: StateFlow<Int> = _vacationDaysCount.asStateFlow()

    init {
        _calendarSyncEnabled.value = prefs.getBoolean("calendar_sync_enabled", false)
        _vacationDaysCount.value = prefs.getInt("vacation_days_count", 15)

        viewModelScope.launch {
            repository.checkAndPrepopulate()
            // Pull in initial external device calendar events if enabled
            if (_calendarSyncEnabled.value) {
                syncDeviceCalendar()
            }
        }

        // Trigger external calendar sync whenever visible month or sync toggle shifts
        combine(_currentMonth, _calendarSyncEnabled) { month, enabled ->
            Pair(month, enabled)
        }.onEach { (month, enabled) ->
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

    fun setVacationDays(days: Int) {
        _vacationDaysCount.value = days
        prefs.edit().putInt("vacation_days_count", days).apply()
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
        return runBlocking(Dispatchers.IO) {
            db.shiftConfigDao().getShiftConfigSuspended()
                ?.also(::cacheQuickShiftConfig)
                ?: loadQuickShiftConfig()
        }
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

    fun addPayDate(date: String, label: String) {
        viewModelScope.launch {
            repository.insertPayDate(CustomPayDate(date = date, label = label))
        }
    }

    fun deletePayDate(payDate: CustomPayDate) {
        viewModelScope.launch {
            repository.deletePayDate(payDate)
        }
    }

    fun resetPayDates() {
        viewModelScope.launch {
            repository.clearAllPayDates()
            repository.checkAndPrepopulate()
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
        val config = shiftConfig.value
        val totalVacations = _vacationDaysCount.value.coerceAtLeast(1)
        val today = LocalDate.now()
        
        // We only care about vacations that START tomorrow or later in the current year.
        val firstEligibleStartDate = today.plusDays(1)
        val endOfSearchPeriod = LocalDate.of(today.year, 12, 31).plusDays(1)
        
        val list = mutableListOf<VacationOption>()
        var dateCursor = firstEligibleStartDate
        
        while (dateCursor.isBefore(endOfSearchPeriod)) {
            val yesterdayStatus = ShiftCalculator.calculateStatus(dateCursor.minusDays(1), config)
            val todayStatus = ShiftCalculator.calculateStatus(dateCursor, config)
            
            // Optimization: Start vacation immediately after a block of free days.
            // This means yesterday was FREE (regular roster) and today is WORK (regular roster).
            if (!yesterdayStatus.isWorkDay && todayStatus.isWorkDay) {
                val startDate = dateCursor
                var consumedVacationDays = 0
                var sundaysInPeriod = 0
                val holidaysFound = mutableListOf<Pair<String, LocalDate>>()
                
                var evalDate = startDate
                // Consume exactly 'totalVacations' habitable days
                while (consumedVacationDays < totalVacations) {
                    val holidayName = CRHolidayConfig.getHolidayForDate(evalDate)
                    val isSunday = evalDate.dayOfWeek == java.time.DayOfWeek.SUNDAY
                    
                    if (isSunday) {
                        sundaysInPeriod++
                    } else if (holidayName != null) {
                        holidaysFound.add(holidayName to evalDate)
                    } else {
                        consumedVacationDays++
                    }
                    evalDate = evalDate.plusDays(1)
                }
                val endDate = evalDate.minusDays(1)
                
                // Real enjoyed days = The free days we had JUST BEFORE starting (preceding roll free days)
                // + the whole range of the vacation (which includes more sundays/holidays/consumed days)
                
                // To be accurate, we should find how many free days immediately precede startDate
                var precedingFree = 0
                var checkPreceding = startDate.minusDays(1)
                while (!ShiftCalculator.calculateStatus(checkPreceding, config).isWorkDay) {
                    precedingFree++
                    checkPreceding = checkPreceding.minusDays(1)
                }
                
                val vacationDurationDays = ChronoUnit.DAYS.between(startDate, endDate) + 1
                val totalEnjoyed = precedingFree + vacationDurationDays.toInt()
                
                list.add(
                    VacationOption(
                        startDate = startDate,
                        endDate = endDate,
                        precedingFreeDays = precedingFree,
                        vacationDaysConsumed = totalVacations,
                        sundaysCount = sundaysInPeriod,
                        holidaysIncluded = holidaysFound,
                        totalEnjoyedDays = totalEnjoyed
                    )
                )
                
                // Jump the cursor to avoid redundant overlapping checks for the same start block
                dateCursor = startDate.plusDays((config.workDays + config.freeDays - 1).toLong())
            }
            dateCursor = dateCursor.plusDays(1)
        }
        
        return list
            .filter { it.startDate.isAfter(today) && it.startDate.year == today.year }
            .sortedWith(
                compareByDescending<VacationOption> { it.totalEnjoyedDays }
                    .thenBy { it.startDate }
            )
            .take(10) // Only show top 10 best options
    }
}
