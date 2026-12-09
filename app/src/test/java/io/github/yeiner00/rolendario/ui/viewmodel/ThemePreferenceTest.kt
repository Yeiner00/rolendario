package io.github.yeiner00.rolendario.ui.viewmodel

import io.github.yeiner00.rolendario.utils.MyPayRule
import android.app.Application
import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ApplicationProvider
import io.github.yeiner00.rolendario.data.repository.ShiftRepository
import io.github.yeiner00.rolendario.ui.theme.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ThemePreferenceTest {
    private val models = mutableListOf<MainViewModel>()
    private val app get() = ApplicationProvider.getApplicationContext<Application>()

    @After fun cleanUp() {
        models.forEach { it.viewModelScope.cancel() }
        Dispatchers.resetMain()
    }

    // Nombre histórico estable; el predeterminado actual es Marino y oro (quien actualiza sin
    // tema elegido conserva Carbón y oro: lo prueba WelcomeScreenTest).
    @Test fun `missing legacy or unknown preference uses the default naval theme`() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val prefs = app.getSharedPreferences("theme-default", 0)
        prefs.edit().clear().commit()
        val vm = MainViewModel(app, ShiftRepository(ControlledShiftConfigDao()), prefs, savedStateHandle = androidx.lifecycle.SavedStateHandle()).also(models::add)
        assertEquals(ThemeMode.NAVY_GOLD, vm.themeMode.value)
        assertTrue(vm.themeMode.value.isDark)
        for (legacy in listOf("LIGHT", "DARK", "SYSTEM")) {
            prefs.edit().putString("theme_mode", legacy).commit()
            val migrated = MainViewModel(app, ShiftRepository(ControlledShiftConfigDao()), prefs, savedStateHandle = androidx.lifecycle.SavedStateHandle()).also(models::add)
            assertEquals(ThemeMode.NAVY_GOLD, migrated.themeMode.value)
        }
        prefs.edit().putString(MainViewModel.KEY_THEME_MODE, "unknown").commit()
        val restored = MainViewModel(app, ShiftRepository(ControlledShiftConfigDao()), prefs, savedStateHandle = androidx.lifecycle.SavedStateHandle()).also(models::add)
        assertEquals(ThemeMode.NAVY_GOLD, restored.themeMode.value)
    }

    @Test fun `all themes survive new model and configuration saves without changing dates`() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val prefs = app.getSharedPreferences("theme-persistence", 0)
        prefs.edit().clear().commit()
        val dao = ControlledShiftConfigDao()
        val vm = MainViewModel(app, ShiftRepository(dao), prefs, savedStateHandle = androidx.lifecycle.SavedStateHandle()).also(models::add)
        runCurrent()
        val date = vm.selectedDate.value.plusMonths(2)
        vm.selectDate(date)
        vm.selectMonth(java.time.YearMonth.from(date))

        for (mode in ThemeMode.entries) {
            vm.setThemeMode(mode)
            vm.saveLabels("Guardia", "Descanso")
            runCurrent()
            assertEquals(mode.name, prefs.getString(MainViewModel.KEY_THEME_MODE, null))
            val restored = MainViewModel(app, ShiftRepository(dao), prefs, savedStateHandle = androidx.lifecycle.SavedStateHandle()).also(models::add)
            assertEquals(mode, restored.themeMode.value)
            assertEquals(mode.isDark, restored.themeMode.value.isDark)
            assertEquals(date, vm.selectedDate.value)
            assertEquals(java.time.YearMonth.from(date), vm.currentMonth.value)
            assertEquals("Guardia", dao.row.value?.workLabel)
        }
    }

    @Test fun `government pay dates are the default in costa rica and the choice survives a new model`() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val prefs = app.getSharedPreferences("pay-dates", 0)
        fun model() = MainViewModel(app, ShiftRepository(ControlledShiftConfigDao()), prefs,
            savedStateHandle = androidx.lifecycle.SavedStateHandle()).also(models::add)
        prefs.edit().clear().putString(MainViewModel.KEY_HOLIDAY_COUNTRY, "CR").commit()
        val vm = model()
        assertEquals(MyPayRule.GOVERNMENT, vm.myPay.value)
        vm.setMyPay(MyPayRule.NONE)
        assertEquals(MyPayRule.NONE, model().myPay.value)
        // Con los feriados de otro país no hay pagos del Gobierno que ofrecer.
        prefs.edit().clear().putString(MainViewModel.KEY_HOLIDAY_COUNTRY, "NI").commit()
        assertEquals(MyPayRule.NONE, model().myPay.value)
    }
}
