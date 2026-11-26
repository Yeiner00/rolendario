package io.github.yeiner00.rolendario.ui.viewmodel

import android.app.Application
import android.content.SharedPreferences
import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ApplicationProvider
import io.github.yeiner00.rolendario.data.dao.ShiftConfigDao
import io.github.yeiner00.rolendario.data.entity.ReferenceType
import io.github.yeiner00.rolendario.data.entity.ShiftConfig
import io.github.yeiner00.rolendario.data.repository.ShiftRepository
import kotlinx.coroutines.*
import kotlinx.coroutines.test.*
import kotlinx.coroutines.flow.emitAll
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.*

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MainViewModelStateTest {
    private val models = mutableListOf<MainViewModel>()
    private val app get() = ApplicationProvider.getApplicationContext<Application>()

    private fun create(dao: ShiftConfigDao, prefs: SharedPreferences = app.getSharedPreferences("phase2-vm", 0),
                       clock: () -> Clock = { Clock.systemUTC() }): MainViewModel {
        prefs.edit().clear().commit()
        return MainViewModel(app, ShiftRepository(dao), prefs, clock, savedStateHandle = androidx.lifecycle.SavedStateHandle()).also { models.add(it) }
    }

    @After fun cleanUp() {
        models.forEach { it.viewModelScope.cancel() }
        Dispatchers.resetMain()
    }

    @Test fun `failed write exposes error preserves cache and permits retry`() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val dao = ControlledShiftConfigDao()
        val prefs = app.getSharedPreferences("phase2-vm", 0)
        val vm = create(dao, prefs)
        runCurrent()
        dao.failWrites = true
        vm.saveShiftConfig(6, 4, "2026-01-05", ReferenceType.FREE)
        runCurrent()
        assertEquals(ConfigSaveState.Error, vm.patternSaveState.value)
        assertEquals(8, prefs.getInt(MainViewModel.KEY_WORK_DAYS, -1))
        assertEquals(ShiftConfig.DEFAULT, dao.row.value)
        dao.failWrites = false
        vm.saveShiftConfig(6, 4, "2026-01-05", ReferenceType.FREE)
        runCurrent()
        assertTrue(vm.patternSaveState.value is ConfigSaveState.Success)
        assertEquals(6, prefs.getInt(MainViewModel.KEY_WORK_DAYS, -1))
        assertEquals(6, vm.shiftConfig.value.workDays)
    }

    @Test fun `pending duplicate is ignored and status changes only after completion`() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val dao = ControlledShiftConfigDao()
        val vm = create(dao)
        runCurrent()
        val gate = CompletableDeferred<Unit>()
        dao.gate = gate
        vm.saveLabels("Guardia", "Descanso")
        vm.saveLabels("Duplicado", "Duplicado")
        runCurrent()
        assertEquals(ConfigSaveState.Saving, vm.labelsSaveState.value)
        assertEquals(0, dao.writes)
        gate.complete(Unit)
        runCurrent()
        assertEquals(1, dao.writes)
        assertEquals("Guardia", vm.shiftConfig.value.workLabel)
        val result = vm.labelsSaveState.value
        assertTrue(result is ConfigSaveState.Success)
        vm.consumeLabelsSave(result)
        assertEquals(ConfigSaveState.Idle, vm.labelsSaveState.value)
    }

    @Test fun `load failure cannot replace an active save or allow another save after retry`() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val underlying = ControlledShiftConfigDao()
        val observationFailure = CompletableDeferred<Unit>()
        var subscriptions = 0
        val dao = object : ShiftConfigDao by underlying {
            override fun getShiftConfig(): kotlinx.coroutines.flow.Flow<ShiftConfig?> = kotlinx.coroutines.flow.flow {
                subscriptions++
                if (subscriptions == 1) {
                    emit(underlying.row.value)
                    observationFailure.await()
                    throw java.io.IOException("observation failed during save")
                }
                emitAll(underlying.row)
            }
        }
        val vm = create(dao)
        runCurrent()
        assertEquals(ConfigLoadState.Ready, vm.configLoadState.value)
        val gate = CompletableDeferred<Unit>()
        underlying.gate = gate
        vm.saveLabels("Guardia", "Descanso")
        runCurrent()
        assertEquals(ConfigSaveState.Saving, vm.labelsSaveState.value)
        observationFailure.complete(Unit)
        runCurrent()
        assertEquals(ConfigLoadState.Error, vm.configLoadState.value)
        vm.saveLabels("Duplicado", "Duplicado")
        assertEquals(ConfigSaveState.Saving, vm.labelsSaveState.value)
        vm.retryConfigLoad()
        runCurrent()
        assertEquals(ConfigLoadState.Ready, vm.configLoadState.value)
        vm.saveLabels("Duplicado", "Duplicado")
        runCurrent()
        gate.complete(Unit)
        runCurrent()
        assertEquals(1, underlying.writes)
        assertEquals("Guardia", underlying.row.value!!.workLabel)
        assertTrue(vm.labelsSaveState.value is ConfigSaveState.Success)
    }

    @Test fun `dated changes survive the first cached frame and a failed later save`() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val dao = ControlledShiftConfigDao()
        val prefs = app.getSharedPreferences("dated-shift-cache", 0)
        val vm = create(dao, prefs)
        runCurrent()
        vm.saveShiftConfig(8, 8, "2026-07-15", ReferenceType.WORK, effectiveFrom = "2026-07-15")
        runCurrent()
        val saved = vm.shiftConfig.value
        assertEquals(1, saved.changes.size)
        val cachedChanges = prefs.getString(MainViewModel.KEY_SHIFT_CHANGES, null)
        val reopened = MainViewModel(app, ShiftRepository(dao), prefs,
            savedStateHandle = androidx.lifecycle.SavedStateHandle()).also { models.add(it) }
        // Antes de que Room emita, la primera imagen ya conserva el historial.
        assertEquals(saved, reopened.shiftConfig.value)
        runCurrent()
        dao.failWrites = true
        vm.saveShiftConfig(6, 4, "2026-10-01", ReferenceType.WORK, effectiveFrom = "2026-10-01")
        runCurrent()
        assertEquals(ConfigSaveState.Error, vm.patternSaveState.value)
        assertEquals(saved, vm.shiftConfig.value)
        assertEquals(cachedChanges, prefs.getString(MainViewModel.KEY_SHIFT_CHANGES, null))
    }

    @Test fun `normal save removes dated changes from Room state and the first cached frame`() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val dao = ControlledShiftConfigDao()
        val prefs = app.getSharedPreferences("global-role-reset-cache", 0)
        val vm = create(dao, prefs)
        runCurrent()
        vm.saveShiftConfig(8, 8, "2026-11-07", ReferenceType.WORK, effectiveFrom = "2026-11-07")
        runCurrent()
        assertEquals(1, vm.shiftConfig.value.changes.size)
        vm.consumePatternSave(vm.patternSaveState.value)
        vm.saveShiftConfig(8, 8, "2026-11-03", ReferenceType.WORK)
        runCurrent()
        val saved = vm.shiftConfig.value
        assertTrue(saved.changes.isEmpty())
        assertEquals("2026-11-03", saved.referenceDate)
        assertEquals(saved, dao.row.value)
        val reopened = MainViewModel(app, ShiftRepository(dao), prefs,
            savedStateHandle = androidx.lifecycle.SavedStateHandle()).also { models.add(it) }
        assertEquals(saved, reopened.shiftConfig.value)
        runCurrent()
        assertEquals(saved, reopened.shiftConfig.value)
    }

    @Test fun `one committed change writes quick preferences once without a UI collector`() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val realPrefs = app.getSharedPreferences("phase2-counting", 0)
        var writes = 0
        val prefs = object : SharedPreferences by realPrefs {
            override fun edit(): SharedPreferences.Editor {
                val delegate = realPrefs.edit()
                return object : SharedPreferences.Editor by delegate {
                    override fun putInt(key: String?, value: Int): SharedPreferences.Editor { delegate.putInt(key, value); return this }
                    override fun putString(key: String?, value: String?): SharedPreferences.Editor { delegate.putString(key, value); return this }
                    override fun apply() { writes++; delegate.apply() }
                }
            }
        }
        val vm = create(ControlledShiftConfigDao(), prefs)
        runCurrent()
        val initialWrites = writes
        vm.saveShiftConfig(6, 4, "2026-01-05", ReferenceType.FREE)
        runCurrent()
        assertEquals(initialWrites + 1, writes)
        vm.saveShiftConfig(6, 4, "2026-01-05", ReferenceType.FREE)
        runCurrent()
        assertEquals(initialWrites + 1, writes)
        assertEquals(6, realPrefs.getInt(MainViewModel.KEY_WORK_DAYS, -1))
    }

    @Test fun `late save result cannot overwrite a newer committed cache`() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val underlying = ControlledShiftConfigDao()
        val gate = CompletableDeferred<Unit>()
        val started = CompletableDeferred<Unit>()
        val dao = object : ShiftConfigDao by underlying {
            override suspend fun savePattern(work: Int, free: Int, date: String, type: ReferenceType): ShiftConfig {
                val saved = underlying.savePattern(work, free, date, type)
                started.complete(Unit)
                gate.await()
                return saved
            }
        }
        val prefs = app.getSharedPreferences("phase2-vm", 0)
        val vm = create(dao, prefs)
        runCurrent()
        vm.saveShiftConfig(6, 4, "2026-01-05", ReferenceType.FREE)
        runCurrent()
        assertTrue("The pattern operation must reach its return barrier", started.isCompleted)
        assertEquals(ConfigSaveState.Saving, vm.patternSaveState.value)
        vm.saveLabels("Guardia", "Descanso")
        runCurrent()
        assertEquals("Guardia", prefs.getString(MainViewModel.KEY_WORK_LABEL, null))
        assertEquals(ConfigSaveState.Saving, vm.patternSaveState.value)
        assertFalse(gate.isCompleted)
        gate.complete(Unit)
        runCurrent()
        assertEquals("Guardia", prefs.getString(MainViewModel.KEY_WORK_LABEL, null))
        assertEquals(6, prefs.getInt(MainViewModel.KEY_WORK_DAYS, -1))
    }

    @Test fun `cancellation is not reported as a failed write`() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val underlying = ControlledShiftConfigDao()
        val dao = object : ShiftConfigDao by underlying {
            override suspend fun savePattern(work: Int, free: Int, date: String, type: ReferenceType): ShiftConfig {
                throw CancellationException("Cancelled operation")
            }
        }
        val vm = create(dao)
        runCurrent()
        vm.saveShiftConfig(6, 4, "2026-01-05", ReferenceType.FREE)
        runCurrent()
        assertEquals(ConfigSaveState.Idle, vm.patternSaveState.value)
        assertEquals(ShiftConfig.DEFAULT, vm.shiftConfig.value)
    }

    @Test fun `date refresh preserves navigation until go to today is requested`() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        var clock = Clock.fixed(Instant.parse("2026-10-31T23:59:59Z"), ZoneOffset.UTC)
        val vm = create(ControlledShiftConfigDao(), clock = { clock })
        assertEquals(1_000L, vm.millisUntilNextDay())
        clock = Clock.fixed(Instant.parse("2026-11-01T00:00:01Z"), ZoneOffset.UTC)
        vm.refreshToday()
        assertEquals(LocalDate.of(2026, 11, 1), vm.today.value)
        assertEquals(YearMonth.of(2026, 10), vm.currentMonth.value)
        assertEquals(LocalDate.of(2026, 10, 31), vm.selectedDate.value)
        vm.goToToday()
        assertEquals(YearMonth.of(2026, 11), vm.currentMonth.value)
        assertEquals(vm.today.value, vm.selectedDate.value)
        assertEquals(86_399_000L, vm.millisUntilNextDay())
    }

    @Test fun `midnight follows actual zone length across daylight saving changes`() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val clock = Clock.fixed(Instant.parse("2026-03-28T23:00:00Z"), ZoneId.of("Europe/Paris"))
        val vm = create(ControlledShiftConfigDao(), clock = { clock })
        assertEquals(LocalDate.of(2026, 3, 29), vm.today.value)
        assertEquals(23 * 60 * 60 * 1_000L, vm.millisUntilNextDay())
    }
}
