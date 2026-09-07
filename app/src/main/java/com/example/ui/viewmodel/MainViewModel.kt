package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.database.AppDatabase
import com.example.data.entity.ReferenceType
import com.example.data.entity.ShiftConfig
import com.example.data.repository.ShiftRepository
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

class MainViewModel(
    application: Application,
    private val repository: ShiftRepository,
    private val prefs: SharedPreferences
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
        const val KEY_WORK_COLOR = "quick_work_color"
        const val KEY_FREE_COLOR = "quick_free_color"
        const val KEY_WORK_LABEL = "quick_work_label"
        const val KEY_FREE_LABEL = "quick_free_label"
    }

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

    init {
        viewModelScope.launch {
            repository.checkAndPrepopulate()
        }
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

    // Save shift pattern (work/free days + reference anchor)
    fun saveShiftConfig(work: Int, free: Int, refDate: String, refType: ReferenceType) {
        viewModelScope.launch {
            val base = repository.firstConfigOrDefault()
            saveConfig(
                base.copy(
                    workDays = work,
                    freeDays = free,
                    referenceDate = refDate,
                    referenceType = refType
                )
            )
        }
    }

    fun saveLabels(workLabel: String, freeLabel: String) {
        viewModelScope.launch {
            val base = repository.firstConfigOrDefault()
            saveConfig(
                base.copy(
                    workLabel = workLabel.trim().ifEmpty { "Trabajo" },
                    freeLabel = freeLabel.trim().ifEmpty { "Libre" }
                )
            )
        }
    }

    private suspend fun saveConfig(config: ShiftConfig) {
        cacheQuickShiftConfig(config)
        repository.saveShiftConfig(config)
    }

    private fun loadQuickShiftConfig(): ShiftConfig {
        val d = ShiftConfig.DEFAULT
        return d.copy(
            workDays = prefs.getInt(KEY_WORK_DAYS, d.workDays),
            freeDays = prefs.getInt(KEY_FREE_DAYS, d.freeDays),
            referenceDate = prefs.getString(KEY_REFERENCE_DATE, d.referenceDate) ?: d.referenceDate,
            referenceType = parseReferenceType(prefs.getString(KEY_REFERENCE_TYPE, d.referenceType.name)),
            workColorArgb = prefs.getInt(KEY_WORK_COLOR, d.workColorArgb),
            freeColorArgb = prefs.getInt(KEY_FREE_COLOR, d.freeColorArgb),
            workLabel = prefs.getString(KEY_WORK_LABEL, d.workLabel) ?: d.workLabel,
            freeLabel = prefs.getString(KEY_FREE_LABEL, d.freeLabel) ?: d.freeLabel
        )
    }

    private fun loadInitialShiftConfig(): ShiftConfig {
        return loadQuickShiftConfig()
    }

    private fun cacheQuickShiftConfig(config: ShiftConfig) {
        prefs.edit()
            .putInt(KEY_WORK_DAYS, config.workDays)
            .putInt(KEY_FREE_DAYS, config.freeDays)
            .putString(KEY_REFERENCE_DATE, config.referenceDate)
            .putString(KEY_REFERENCE_TYPE, config.referenceType.name)
            .putInt(KEY_WORK_COLOR, config.workColorArgb)
            .putInt(KEY_FREE_COLOR, config.freeColorArgb)
            .putString(KEY_WORK_LABEL, config.workLabel)
            .putString(KEY_FREE_LABEL, config.freeLabel)
            .apply()
    }
}

// valueOf tolerante para prefs legacy/corruptas: nunca crashea, cae a WORK.
internal fun parseReferenceType(s: String?): ReferenceType = try {
    ReferenceType.valueOf(s ?: "WORK")
} catch (_: Exception) {
    ReferenceType.WORK
}
