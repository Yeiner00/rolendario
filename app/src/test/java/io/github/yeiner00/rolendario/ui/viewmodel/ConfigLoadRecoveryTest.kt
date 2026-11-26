package io.github.yeiner00.rolendario.ui.viewmodel

import android.app.Application
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ApplicationProvider
import io.github.yeiner00.rolendario.data.dao.ShiftConfigDao
import io.github.yeiner00.rolendario.data.entity.ShiftConfig
import io.github.yeiner00.rolendario.data.repository.ShiftRepository
import io.github.yeiner00.rolendario.ui.calendar.DayPanelAnchor
import java.io.IOException
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ConfigLoadRecoveryTest {
    private fun checkRecovery(readFailure: Boolean) = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val underlying = ControlledShiftConfigDao()
        var fail = true
        var writes = 0
        val dao = object : ShiftConfigDao by underlying {
            override fun getShiftConfig(): Flow<ShiftConfig?> = flow {
                if (fail && readFailure) throw IOException("Read failed")
                emitAll(underlying.row)
            }
            override suspend fun insertIfAbsent(config: ShiftConfig) {
                if (fail && !readFailure) throw IOException("Initialization failed")
                underlying.insertIfAbsent(config)
            }
            override suspend fun saveLabels(workLabel: String, freeLabel: String): ShiftConfig {
                writes++
                return underlying.saveLabels(workLabel, freeLabel)
            }
        }
        val app = ApplicationProvider.getApplicationContext<Application>()
        val prefs = app.getSharedPreferences("config-load-recovery", 0)
        prefs.edit().clear().putInt(MainViewModel.KEY_WORK_DAYS, 6).commit()
        val vm = MainViewModel(app, ShiftRepository(dao), prefs, savedStateHandle = androidx.lifecycle.SavedStateHandle())
        try {
            runCurrent()
            assertEquals(ConfigLoadState.Error, vm.configLoadState.value)
            assertEquals(6, vm.shiftConfig.value.workDays)
            assertEquals(6, prefs.getInt(MainViewModel.KEY_WORK_DAYS, -1))
            vm.saveLabels("Debe esperar", "Debe esperar")
            runCurrent()
            assertEquals(0, writes)
            fail = false
            vm.retryConfigLoad()
            runCurrent()
            assertEquals(ConfigLoadState.Ready, vm.configLoadState.value)
            assertEquals(underlying.row.value, vm.shiftConfig.value)
            vm.saveLabels("Guardia", "Descanso")
            runCurrent()
            assertEquals(1, writes)
            assertEquals("Guardia", vm.shiftConfig.value.workLabel)
        } finally { vm.viewModelScope.cancel(); Dispatchers.resetMain() }
    }

    @Test fun failedReadPreservesCacheAndRetries() = checkRecovery(true)
    @Test fun failedInitializationPreservesCacheAndRetries() = checkRecovery(false)

    @Test fun savedNavigationAndConsumedNotificationSurviveNewViewModel() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val app = ApplicationProvider.getApplicationContext<Application>()
        var state = SavedStateHandle()
        fun model() = MainViewModel(app, ShiftRepository(ControlledShiftConfigDao()),
            app.getSharedPreferences("navigation-recovery", 0), savedStateHandle = state)
        val original = model()
        original.openNoteDate(LocalDate.of(2027, 4, 15))
        original.rememberPanelAnchor(DayPanelAnchor.Expanded)
        assertTrue(original.consumeNoteOpenSequence(original.noteOpenSequence.value))
        original.consumeNoteOpenRequest()
        state = SavedStateHandle(state.keys().associateWith { state.get<Any?>(it) })
        val restored = model()
        try {
            assertEquals(YearMonth.of(2027, 4), restored.currentMonth.value)
            assertEquals(LocalDate.of(2027, 4, 15), restored.selectedDate.value)
            assertEquals(DayPanelAnchor.Expanded, restored.restoredPanelAnchor)
            assertFalse(restored.consumeNoteOpenSequence(restored.noteOpenSequence.value))
            restored.openNoteDate(LocalDate.of(2027, 4, 16))
            assertTrue(restored.consumeNoteOpenSequence(restored.noteOpenSequence.value))
        } finally {
            original.viewModelScope.cancel(); restored.viewModelScope.cancel(); Dispatchers.resetMain()
        }
    }
}
