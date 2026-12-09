package io.github.yeiner00.rolendario.ui.screens

import android.app.Application
import android.content.SharedPreferences
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ApplicationProvider
import io.github.yeiner00.rolendario.RolendarioApp
import io.github.yeiner00.rolendario.data.repository.ShiftRepository
import io.github.yeiner00.rolendario.ui.theme.RolendarioTheme
import io.github.yeiner00.rolendario.ui.viewmodel.ControlledShiftConfigDao
import io.github.yeiner00.rolendario.ui.viewmodel.MainViewModel
import io.github.yeiner00.rolendario.utils.HolidayCalendar
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneOffset

/** Los feriados del país de cada quien, y las fechas de pago del Gobierno solo en Costa Rica. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class HolidayCountryTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val clock = Clock.fixed(Instant.parse("2026-12-08T12:00:00Z"), ZoneOffset.UTC)
    private val created = mutableListOf<MainViewModel>()

    @After fun cancel() = created.forEach { it.viewModelScope.cancel() }

    private fun prefs(): SharedPreferences = app.getSharedPreferences("holiday-country", 0)

    private fun viewModel(phone: String? = "NI") = MainViewModel(
        app, ShiftRepository(ControlledShiftConfigDao()), prefs(), { clock },
        savedStateHandle = SavedStateHandle(), phoneCountryProvider = { phone }
    ).also { created += it }

    private fun saved() = prefs().getString(MainViewModel.KEY_HOLIDAY_COUNTRY, null)

    @Test fun `a fresh install takes the phone country and keeps it`() {
        prefs().edit().clear().commit()
        assertEquals("NI", viewModel(phone = "NI").holidays.value.country)
        assertEquals("NI", saved())
        // Un viaje con otro chip no cambia los feriados elegidos.
        assertEquals("NI", viewModel(phone = "PA").holidays.value.country)
    }

    @Test fun `a fresh install without a known country shows no holidays`() {
        prefs().edit().clear().commit()
        assertSame(HolidayCalendar.NONE, viewModel(phone = null).holidays.value)
        assertEquals(MainViewModel.NO_HOLIDAYS, saved())
        assertSame(HolidayCalendar.NONE, viewModel(phone = "CR").holidays.value)
    }

    @Test fun `someone updating the app keeps the holidays of costa rica`() {
        prefs().edit().clear().putString(MainViewModel.KEY_BASE_PATTERN, "6,6,2026-01-05,WORK").commit()
        assertEquals("CR", viewModel(phone = "NI").holidays.value.country)
        assertEquals("CR", saved())
    }

    @Test fun `choosing a country in more options changes holidays and hides government pay dates`() {
        prefs().edit().clear().putBoolean(MainViewModel.KEY_WELCOME_DONE, true).commit()
        val vm = viewModel(phone = "NI")
        assertEquals("CR", vm.holidays.value.country)
        vm.selectMonth(YearMonth.of(2027, 9))
        rule.setContent { RolendarioTheme { RolendarioApp(vm) } }
        rule.onNodeWithTag("more_options_button").performClick()
        rule.onNodeWithTag("holidays_button").assert(hasText("Costa Rica", substring = true))
        rule.onNodeWithTag("pays_button").assert(hasText("Gobierno", substring = true))
        rule.onNodeWithTag("holidays_button").performClick()
        // El país del teléfono va señalado aunque no sea el elegido.
        rule.onNodeWithTag("holiday_choices").performScrollToKey("NI")
        rule.onNodeWithTag("holiday_country_NI").assert(hasText("El de tu teléfono", substring = true))
        rule.onNodeWithTag("holiday_country_NI").performClick()
        rule.onNodeWithTag("save_holiday_country").performClick()
        assertEquals("NI", vm.holidays.value.country)
        assertEquals("NI", saved())
        // Septiembre: San Jacinto e Independencia de Nicaragua; sin las fechas de pago del Gobierno de Costa Rica.
        rule.onNode(hasTextExactly("Feriado")).assertExists()
        rule.onNode(hasTextExactly("Pago")).assertDoesNotExist()
        rule.onNodeWithTag("more_options_button").performClick()
        rule.onNodeWithTag("holidays_button").assert(hasText("Nicaragua", substring = true))
        // Sin los del Gobierno no queda ningún pago, hasta que la persona indique el suyo.
        rule.onNodeWithTag("pays_button").assert(hasText("Ninguno", substring = true))
    }

    @Test fun `no holidays at all removes them from the legend`() {
        prefs().edit().clear().putBoolean(MainViewModel.KEY_WELCOME_DONE, true).commit()
        val vm = viewModel()
        vm.selectMonth(YearMonth.of(2026, 12))
        rule.setContent { RolendarioTheme { RolendarioApp(vm) } }
        rule.onNode(hasTextExactly("Feriado")).assertExists()
        rule.runOnIdle { vm.setHolidayCountry(null) }
        rule.onNode(hasTextExactly("Feriado")).assertDoesNotExist()
        assertEquals(MainViewModel.NO_HOLIDAYS, saved())
        rule.onNodeWithTag("more_options_button").performClick()
        rule.onNodeWithTag("holidays_button").assert(hasText("Sin feriados", substring = true))
    }
}
