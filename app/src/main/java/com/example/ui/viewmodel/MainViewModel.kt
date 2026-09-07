package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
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

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = application.getSharedPreferences("turnosync_prefs", Context.MODE_PRIVATE)
    private val db = AppDatabase.getDatabase(application)
    private val repository = ShiftRepository(
        db.shiftConfigDao()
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

    private suspend fun saveConfig(config: ShiftConfig) {
        cacheQuickShiftConfig(config)
        repository.saveShiftConfig(config)
    }

    private fun loadQuickShiftConfig(): ShiftConfig {
        return ShiftConfig(
            workDays = prefs.getInt("quick_work_days", 8),
            freeDays = prefs.getInt("quick_free_days", 8),
            referenceDate = prefs.getString("quick_reference_date", "2026-05-19") ?: "2026-05-19",
            referenceType = parseReferenceType(prefs.getString("quick_reference_type", "WORK")),
            workColorArgb = prefs.getInt("quick_work_color", 0xFF1B5E20.toInt()),
            freeColorArgb = prefs.getInt("quick_free_color", 0xFFFFAB91.toInt()),
            workLabel = prefs.getString("quick_work_label", "Trabajo") ?: "Trabajo",
            freeLabel = prefs.getString("quick_free_label", "Libre") ?: "Libre"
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
            .putString("quick_reference_type", config.referenceType.name)
            .putInt("quick_work_color", config.workColorArgb)
            .putInt("quick_free_color", config.freeColorArgb)
            .putString("quick_work_label", config.workLabel)
            .putString("quick_free_label", config.freeLabel)
            .apply()
    }
}

// valueOf tolerante para prefs legacy/corruptas: nunca crashea, cae a WORK.
internal fun parseReferenceType(s: String?): ReferenceType = try {
    ReferenceType.valueOf(s ?: "WORK")
} catch (_: Exception) {
    ReferenceType.WORK
}
