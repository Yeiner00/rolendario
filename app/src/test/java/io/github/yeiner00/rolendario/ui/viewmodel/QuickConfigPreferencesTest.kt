package io.github.yeiner00.rolendario.ui.viewmodel

import android.app.Application
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ApplicationProvider
import io.github.yeiner00.rolendario.data.entity.ReferenceType
import io.github.yeiner00.rolendario.data.entity.ShiftChange
import io.github.yeiner00.rolendario.data.entity.ShiftConfig
import io.github.yeiner00.rolendario.data.entity.ShiftPattern
import io.github.yeiner00.rolendario.data.entity.ShiftSegment
import io.github.yeiner00.rolendario.data.repository.ShiftRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** La instantánea de arranque anterior a los tramos se lee igual y se reescribe en el formato nuevo. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class QuickConfigPreferencesTest {
    private val app get() = ApplicationProvider.getApplicationContext<Application>()

    @Test fun `version 4 quick preferences give the same first frame and are rewritten after Room confirms`() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val prefs = app.getSharedPreferences("quick-legacy", 0)
        prefs.edit().clear()
            .putInt(MainViewModel.KEY_WORK_DAYS, 5).putInt(MainViewModel.KEY_FREE_DAYS, 3)
            .putString(MainViewModel.KEY_REFERENCE_DATE, "2026-01-02").putString(MainViewModel.KEY_REFERENCE_TYPE, "FREE")
            .putString(MainViewModel.KEY_WORK_LABEL, "Guardia").putString(MainViewModel.KEY_FREE_LABEL, "Descanso")
            .putString(MainViewModel.KEY_SHIFT_CHANGES, """[{"effectiveFrom":"2026-07-15","pattern":{"workDays":8,""" +
                """"freeDays":8,"referenceDate":"2026-07-15","referenceType":"WORK"}}]""")
            .commit()
        val expected = ShiftConfig(workDays = 5, freeDays = 3, referenceDate = "2026-01-02", referenceType = ReferenceType.FREE,
            workLabel = "Guardia", freeLabel = "Descanso",
            changes = listOf(ShiftChange("2026-07-15", ShiftPattern(8, 8, "2026-07-15", ReferenceType.WORK))))
        val dao = ControlledShiftConfigDao().apply { row.value = expected }
        val vm = MainViewModel(app, ShiftRepository(dao), prefs, savedStateHandle = SavedStateHandle())
        try {
            assertEquals(expected, vm.shiftConfig.value)
            runCurrent()
            assertEquals(expected, vm.shiftConfig.value)
            for (key in listOf(MainViewModel.KEY_WORK_DAYS, MainViewModel.KEY_FREE_DAYS,
                    MainViewModel.KEY_REFERENCE_DATE, MainViewModel.KEY_REFERENCE_TYPE)) {
                assertFalse(key, prefs.contains(key))
            }
            val reopened = MainViewModel(app, ShiftRepository(dao), prefs, savedStateHandle = SavedStateHandle())
            assertEquals(expected, reopened.shiftConfig.value)
            reopened.viewModelScope.cancel()
        } finally {
            vm.viewModelScope.cancel()
            Dispatchers.resetMain()
        }
    }

    @Test fun `a multi segment role survives the quick snapshot`() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val prefs = app.getSharedPreferences("quick-segments", 0)
        prefs.edit().clear().commit()
        val config = ShiftConfig.DEFAULT.copy(base = ShiftPattern(listOf(
            ShiftSegment(2, true, "Día", 0, "07:00–19:00"), ShiftSegment(2, true, "Noche", 2, "19:00–07:00"),
            ShiftSegment(4, false)), "2026-12-01", 1))
        val dao = ControlledShiftConfigDao().apply { row.value = config }
        val vm = MainViewModel(app, ShiftRepository(dao), prefs, savedStateHandle = SavedStateHandle())
        try {
            runCurrent()
            val reopened = MainViewModel(app, ShiftRepository(dao), prefs, savedStateHandle = SavedStateHandle())
            assertEquals(config, reopened.shiftConfig.value)
            reopened.viewModelScope.cancel()
        } finally {
            vm.viewModelScope.cancel()
            Dispatchers.resetMain()
        }
    }
}
