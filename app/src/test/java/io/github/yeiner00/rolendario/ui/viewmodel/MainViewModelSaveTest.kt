package io.github.yeiner00.rolendario.ui.viewmodel

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import io.github.yeiner00.rolendario.data.database.AppDatabase
import io.github.yeiner00.rolendario.data.dao.ShiftConfigDao
import io.github.yeiner00.rolendario.data.entity.ReferenceType
import io.github.yeiner00.rolendario.data.entity.ShiftConfig
import io.github.yeiner00.rolendario.data.repository.ShiftRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MainViewModelSaveTest {

    private fun app(): Application {
        return ApplicationProvider.getApplicationContext<Application>()
    }

    private fun resetDatabaseSingleton() {
        try {
            val field = AppDatabase::class.java.getDeclaredField("INSTANCE")
            field.isAccessible = true
            (field.get(null) as? AppDatabase)?.close()
        } catch (_: Exception) {
        }
        try {
            val field = AppDatabase::class.java.getDeclaredField("INSTANCE")
            field.isAccessible = true
            field.set(null, null)
        } catch (_: Exception) {
        }
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        resetDatabaseSingleton()
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.deleteDatabase("rolendario_database")
        resetDatabaseSingleton()
        ApplicationProvider.getApplicationContext<Application>()
            .getSharedPreferences("rolendario_prefs", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        resetDatabaseSingleton()
    }

    private fun createViewModel(): MainViewModel {
        val context = ApplicationProvider.getApplicationContext<Context>()
        return MainViewModel(context.applicationContext as Application, savedStateHandle = androidx.lifecycle.SavedStateHandle())
    }

    private suspend fun awaitPrepopulate() {
        val db = AppDatabase.getDatabase(app())
        val deadline = System.currentTimeMillis() + 5000
        while (System.currentTimeMillis() < deadline) {
            if (db.shiftConfigDao().getShiftConfigSuspended() != null) return
            delay(100)
        }
        fail("La inicialización no creó la fila en Room")
    }

    @Test
    fun `saveShiftConfig persists and emits`() = runBlocking {
        val viewModel = createViewModel()
        val collectJob = launch { viewModel.shiftConfig.collect {} }
        try {
            awaitPrepopulate()
            viewModel.saveShiftConfig(6, 4, "2026-01-05", ReferenceType.FREE)
            val deadline = System.currentTimeMillis() + 5000
            var last = viewModel.shiftConfig.value
            while (System.currentTimeMillis() < deadline) {
                last = viewModel.shiftConfig.value
                if (last.workDays == 6 && last.freeDays == 4 &&
                    last.referenceDate == "2026-01-05" && last.referenceType == ReferenceType.FREE
                ) {
                    break
                }
                delay(100)
            }
            assertEquals(6, last.workDays)
            assertEquals(4, last.freeDays)
            assertEquals("2026-01-05", last.referenceDate)
            assertEquals(ReferenceType.FREE, last.referenceType)
        } finally {
            collectJob.cancelAndJoin()
        }
    }

    @Test
    fun `saveLabels trims and defaults blanks`() = runBlocking {
        val viewModel = createViewModel()
        val collectJob = launch { viewModel.shiftConfig.collect {} }
        try {
            awaitPrepopulate()
            viewModel.saveLabels("  ", "Descanso ")
            val deadline = System.currentTimeMillis() + 5000
            var last = viewModel.shiftConfig.value
            while (System.currentTimeMillis() < deadline) {
                last = viewModel.shiftConfig.value
                if (last.workLabel == "Trabajo" && last.freeLabel == "Descanso") break
                delay(100)
            }
            assertEquals("Trabajo", last.workLabel)
            assertEquals("Descanso", last.freeLabel)
        } finally {
            collectJob.cancelAndJoin()
        }
    }

    @Test
    fun `concurrent saves don't clobber`() = runBlocking {
        val dao = AppDatabase.getDatabase(app()).shiftConfigDao()
        dao.insertOrUpdate(ShiftConfig.DEFAULT)
        val firstWriteStarted = CompletableDeferred<Unit>()
        val releaseFirstWrite = CompletableDeferred<Unit>()
        val pausedDao = object : ShiftConfigDao by dao {
            var firstWrite = true
            override suspend fun insertOrUpdate(config: ShiftConfig) {
                if (firstWrite) {
                    firstWrite = false
                    firstWriteStarted.complete(Unit)
                    releaseFirstWrite.await()
                }
                dao.insertOrUpdate(config)
            }
        }
        val viewModel = MainViewModel(app(), ShiftRepository(pausedDao), app().getSharedPreferences(MainViewModel.PREFS_NAME, 0), savedStateHandle = androidx.lifecycle.SavedStateHandle())
        try {
            viewModel.saveShiftConfig(6, 4, "2026-01-05", ReferenceType.FREE)
            viewModel.saveLabels("Noche", "Descanso")
            val deadline = System.currentTimeMillis() + 5000
            var last = dao.getShiftConfigSuspended()!!
            while (System.currentTimeMillis() < deadline) {
                last = dao.getShiftConfigSuspended()!!
                // Fuerza el intercalado de la implementación antigua sin bloquear
                // las transacciones parciales de la implementación corregida.
                if (firstWriteStarted.isCompleted && last.workLabel == "Noche") releaseFirstWrite.complete(Unit)
                if (last.workDays == 6 && last.workLabel == "Noche" && last.freeLabel == "Descanso") break
                delay(20)
            }
            assertEquals(6, last.workDays)
            assertEquals(4, last.freeDays)
            assertEquals("2026-01-05", last.referenceDate)
            assertEquals(ReferenceType.FREE, last.referenceType)
            assertEquals("Noche", last.workLabel)
            assertEquals("Descanso", last.freeLabel)
        } finally {
            releaseFirstWrite.complete(Unit)
        }
    }

    @Test
    fun `checkAndPrepopulate inserts default when empty`() = runBlocking {
        createViewModel()
        awaitPrepopulate()
        assertEquals(ShiftConfig.DEFAULT, AppDatabase.getDatabase(app()).shiftConfigDao().getShiftConfigSuspended())
    }
}
