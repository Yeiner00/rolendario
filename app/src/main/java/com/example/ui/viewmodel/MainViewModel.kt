package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ShiftConfigRules
import com.example.data.database.AppDatabase
import com.example.data.entity.ReferenceType
import com.example.data.entity.ShiftConfig
import com.example.data.repository.ShiftRepository
import com.example.data.repository.DayNoteRepository
import com.example.notifications.DayNoteReminders
import com.example.ui.theme.ThemeMode
import java.time.Clock
import java.time.Duration
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZonedDateTime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

sealed interface ConfigSaveState {
    data object Idle : ConfigSaveState
    data object Saving : ConfigSaveState
    data class Success(val config: ShiftConfig) : ConfigSaveState
    data object Error : ConfigSaveState
}

class MainViewModel(
    application: Application,
    private val repository: ShiftRepository,
    private val prefs: SharedPreferences,
    private val clockProvider: () -> Clock = { Clock.systemDefaultZone() },
    private val noteRepository: DayNoteRepository? = null
) : AndroidViewModel(application) {

    constructor(application: Application) : this(
        application,
        ShiftRepository(AppDatabase.getDatabase(application).shiftConfigDao()),
        application.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    )

    companion object {
        const val PREFS_NAME = "turnosync_prefs"
        const val KEY_WORK_DAYS = "quick_work_days"
        const val KEY_FREE_DAYS = "quick_free_days"
        const val KEY_REFERENCE_DATE = "quick_reference_date"
        const val KEY_REFERENCE_TYPE = "quick_reference_type"
        const val KEY_WORK_LABEL = "quick_work_label"
        const val KEY_FREE_LABEL = "quick_free_label"
        const val KEY_THEME_MODE = "app_theme"
    }

    private val initialShiftConfig = loadQuickShiftConfig()
    private var lastCachedConfig: ShiftConfig? = null

    private val _themeMode = MutableStateFlow(ThemeMode.fromPreference(prefs.getString(KEY_THEME_MODE, null)))
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    fun setThemeMode(mode: ThemeMode) {
        if (_themeMode.value == mode && prefs.getString(KEY_THEME_MODE, null) == mode.name) return
        prefs.edit { putString(KEY_THEME_MODE, mode.name) }
        _themeMode.value = mode
    }

    private val _today = MutableStateFlow(LocalDate.now(clockProvider()))
    val today: StateFlow<LocalDate> = _today.asStateFlow()
    private val _patternSaveState = MutableStateFlow<ConfigSaveState>(ConfigSaveState.Idle)
    val patternSaveState: StateFlow<ConfigSaveState> = _patternSaveState.asStateFlow()
    private val _labelsSaveState = MutableStateFlow<ConfigSaveState>(ConfigSaveState.Idle)
    val labelsSaveState: StateFlow<ConfigSaveState> = _labelsSaveState.asStateFlow()

    // Calendar navigation states
    private val _currentMonth = MutableStateFlow(YearMonth.from(_today.value))
    val currentMonth: StateFlow<YearMonth> = _currentMonth.asStateFlow()

    private val _selectedDate = MutableStateFlow(_today.value)
    val selectedDate: StateFlow<LocalDate> = _selectedDate.asStateFlow()

    val notes by lazy { DayNotesState(noteRepository ?: DayNoteReminders.repository(application), viewModelScope, selectedDate) }
    private val _noteOpenRequest = MutableStateFlow<LocalDate?>(null)
    val noteOpenRequest = _noteOpenRequest.asStateFlow()
    private val _noteOpenSequence = MutableStateFlow(0)
    val noteOpenSequence = _noteOpenSequence.asStateFlow()

    fun openNoteDate(date: LocalDate) {
        selectMonth(YearMonth.from(date))
        selectDate(date)
        _noteOpenRequest.value = date
        _noteOpenSequence.value++
    }
    fun consumeNoteOpenRequest() { _noteOpenRequest.value = null }

    // Config & Preferences
    val shiftConfig: StateFlow<ShiftConfig> = repository.shiftConfig
        .filterNotNull()
        .distinctUntilChanged()
        // Un solo escritor observa Room incluso si no hay una pantalla suscrita.
        .onEach(::cacheQuickShiftConfig)
        .stateIn(viewModelScope, SharingStarted.Eagerly, initialShiftConfig)

    init {
        viewModelScope.launch {
            repository.checkAndPrepopulate()
        }
    }

    fun selectDate(date: LocalDate) {
        _selectedDate.value = date
    }

    fun selectMonth(yearMonth: YearMonth) {
        _currentMonth.value = yearMonth
    }

    fun goToToday() {
        refreshToday()
        val date = _today.value
        _currentMonth.value = YearMonth.from(date)
        _selectedDate.value = date
    }

    fun refreshToday() { _today.value = LocalDate.now(clockProvider()) }

    internal fun millisUntilNextDay(): Long {
        val now = ZonedDateTime.now(clockProvider())
        val nextDay = _today.value.plusDays(1).atStartOfDay(now.zone)
        return Duration.between(now, nextDay).toMillis().coerceAtLeast(1L)
    }

    // Save shift pattern (work/free days + reference anchor)
    fun saveShiftConfig(work: Int, free: Int, refDate: String, refType: ReferenceType) {
        launchSave(_patternSaveState) { repository.savePattern(work, free, refDate, refType) }
    }

    fun saveLabels(workLabel: String, freeLabel: String) {
        launchSave(_labelsSaveState) { repository.saveLabels(workLabel, freeLabel) }
    }

    fun consumePatternSave(result: ConfigSaveState) { _patternSaveState.compareAndSet(result, ConfigSaveState.Idle) }
    fun consumeLabelsSave(result: ConfigSaveState) { _labelsSaveState.compareAndSet(result, ConfigSaveState.Idle) }

    private fun launchSave(state: MutableStateFlow<ConfigSaveState>, save: suspend () -> ShiftConfig) {
        val previous = state.value
        if (previous == ConfigSaveState.Saving || !state.compareAndSet(previous, ConfigSaveState.Saving)) return
        viewModelScope.launch {
            try {
                state.value = ConfigSaveState.Success(save())
            } catch (cancelled: CancellationException) {
                state.value = ConfigSaveState.Idle
                throw cancelled
            } catch (_: Exception) {
                state.value = ConfigSaveState.Error
            }
        }
    }

    private fun loadQuickShiftConfig(): ShiftConfig {
        val d = ShiftConfig.DEFAULT
        return d.copy(
            workDays = prefs.getInt(KEY_WORK_DAYS, d.workDays),
            freeDays = prefs.getInt(KEY_FREE_DAYS, d.freeDays),
            referenceDate = prefs.getString(KEY_REFERENCE_DATE, d.referenceDate) ?: d.referenceDate,
            referenceType = ShiftConfigRules.parseReferenceType(prefs.getString(KEY_REFERENCE_TYPE, d.referenceType.name)),
            workLabel = prefs.getString(KEY_WORK_LABEL, d.workLabel) ?: d.workLabel,
            freeLabel = prefs.getString(KEY_FREE_LABEL, d.freeLabel) ?: d.freeLabel
        )
    }

    private fun cacheQuickShiftConfig(config: ShiftConfig) {
        if (lastCachedConfig == config) return
        prefs.edit {
            putInt(KEY_WORK_DAYS, config.workDays)
            putInt(KEY_FREE_DAYS, config.freeDays)
            putString(KEY_REFERENCE_DATE, config.referenceDate)
            putString(KEY_REFERENCE_TYPE, config.referenceType.name)
            putString(KEY_WORK_LABEL, config.workLabel)
            putString(KEY_FREE_LABEL, config.freeLabel)
        }
        lastCachedConfig = config
    }
}
