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
import io.github.yeiner00.rolendario.utils.MyPayKind
import io.github.yeiner00.rolendario.utils.MyPayRule
import io.github.yeiner00.rolendario.utils.PayCalendar
import io.github.yeiner00.rolendario.utils.PayDayConfig
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset

/** Más opciones → Pagos: una sola opción; las fechas del Gobierno solo con los feriados de Costa Rica. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PaysDialogTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val clock = Clock.fixed(Instant.parse("2026-12-08T12:00:00Z"), ZoneOffset.UTC)
    private val created = mutableListOf<MainViewModel>()

    @After fun cancel() = created.forEach { it.viewModelScope.cancel() }

    private fun prefs(): SharedPreferences = app.getSharedPreferences("pays-dialog", 0)

    private fun viewModel(country: String) = MainViewModel(
        app, ShiftRepository(ControlledShiftConfigDao()),
        prefs().also { it.edit().clear().putBoolean(MainViewModel.KEY_WELCOME_DONE, true)
            .putString(MainViewModel.KEY_HOLIDAY_COUNTRY, country).commit() },
        { clock }, savedStateHandle = SavedStateHandle(), phoneCountryProvider = { country }
    ).also { created += it }

    private fun openPays() {
        rule.onNodeWithTag("more_options_button").performClick()
        rule.onNodeWithTag("pays_button").performClick()
    }

    private fun payMarkerOn(day: Int) = hasContentDescription("Día $day, diciembre de 2026", substring = true)
        .and(hasAnyDescendant(hasTestTag("pay_marker")))

    @Test fun `outside costa rica a semimonthly pay marks the calendar`() {
        val vm = viewModel("NI")
        vm.selectMonth(YearMonth.of(2026, 12))
        rule.setContent { RolendarioTheme { RolendarioApp(vm) } }
        rule.onNode(hasTextExactly("Pago")).assertDoesNotExist()
        openPays()
        rule.onNodeWithTag("my_pay_kind_GOVERNMENT").assertDoesNotExist()
        rule.onNodeWithTag("my_pay_kind_NONE").performScrollTo().assertIsSelected()
        rule.onNodeWithTag("my_pay_kind_SEMIMONTHLY").performScrollTo().performClick()
        rule.onNodeWithTag("my_pay_upcoming").performScrollTo().assert(hasText("mar 15 de diciembre", substring = true))
        rule.onNodeWithTag("save_pays").performClick()

        rule.onNodeWithTag("pays_dialog").assertDoesNotExist()
        rule.onNode(hasTextExactly("Pago")).assertExists()
        rule.onNode(payMarkerOn(15), useUnmergedTree = true).assertExists()
        rule.onNode(payMarkerOn(31), useUnmergedTree = true).assertExists()
        rule.onNode(payMarkerOn(14), useUnmergedTree = true).assertDoesNotExist()
        assertEquals(MyPayKind.SEMIMONTHLY, vm.myPay.value.kind)
        rule.onNodeWithTag("more_options_button").performClick()
        rule.onNodeWithTag("pays_button").assert(hasText("Quincenal", substring = true))
    }

    @Test fun `in costa rica the government dates are one more choice`() {
        val vm = viewModel("CR")
        vm.selectMonth(YearMonth.of(2026, 12))
        rule.setContent { RolendarioTheme { RolendarioApp(vm) } }
        rule.onNode(payMarkerOn(14), useUnmergedTree = true).assertExists()
        openPays()
        rule.onNodeWithTag("my_pay_kind_GOVERNMENT").assertIsSelected()
        rule.onNodeWithTag("government_years").assert(hasText("Tesorería", substring = true))
        // Las fechas del Gobierno ya vienen ajustadas: no se ofrece adelantarlas.
        rule.onNodeWithTag("my_pay_move").assertDoesNotExist()
        rule.onNodeWithTag("my_pay_upcoming").performScrollTo().assert(hasText("lun 14 de diciembre", substring = true))
        rule.onNodeWithTag("my_pay_kind_MONTHLY").performScrollTo().performClick()
        rule.onNodeWithTag("my_pay_kind_GOVERNMENT").assertIsNotSelected()
        rule.onNodeWithTag("government_years").assertDoesNotExist()
        rule.onNodeWithTag("my_pay_day").assertTextEquals("Día 15")
        repeat(5) { rule.onNodeWithTag("my_pay_day_plus").performScrollTo().performClick() }
        rule.onNodeWithTag("my_pay_day").assertTextEquals("Día 20")
        rule.onNodeWithTag("save_pays").performClick()

        rule.runOnIdle { assertEquals(MyPayRule(MyPayKind.MONTHLY, day = 20, anchor = vm.myPay.value.anchor), vm.myPay.value) }
        rule.onNode(payMarkerOn(14), useUnmergedTree = true).assertDoesNotExist()
        // El 20 de diciembre de 2026 es domingo: se paga el viernes 18.
        rule.onNode(payMarkerOn(18), useUnmergedTree = true).assertExists()
        rule.onNodeWithTag("more_options_button").performClick()
        rule.onNodeWithTag("pays_button").assert(hasText("Mensual", substring = true))
    }

    @Test fun `no pays at all removes them from the calendar`() {
        val vm = viewModel("CR")
        vm.selectMonth(YearMonth.of(2026, 12))
        rule.setContent { RolendarioTheme { RolendarioApp(vm) } }
        rule.onNode(hasTextExactly("Pago")).assertExists()
        openPays()
        rule.onNodeWithTag("my_pay_kind_NONE").performScrollTo().performClick()
        rule.onNodeWithTag("my_pay_upcoming").assertDoesNotExist()
        rule.onNodeWithTag("save_pays").performClick()
        rule.onNode(hasTextExactly("Pago")).assertDoesNotExist()
        rule.runOnIdle { assertEquals(MyPayRule.NONE, vm.myPay.value) }
        rule.onNodeWithTag("more_options_button").performClick()
        rule.onNodeWithTag("pays_button").assert(hasText("Ninguno", substring = true))
    }

    @Test fun `a year after the included ones says the government dates are missing`() {
        val vm = viewModel("CR")
        val missing = PayDayConfig.years.last() + 1
        vm.selectMonth(YearMonth.of(missing, 1))
        rule.setContent { RolendarioTheme { RolendarioApp(vm) } }
        openPays()
        rule.onNodeWithTag("government_years").assert(hasText(PayDayConfig.years.last().toString(), substring = true))
        rule.onNodeWithTag("government_missing_year").assert(hasText("$missing", substring = true))
        // Con otra opción no hay nada que avisar.
        rule.onNodeWithTag("my_pay_kind_SEMIMONTHLY").performScrollTo().performClick()
        rule.onNodeWithTag("government_missing_year").assertDoesNotExist()
        rule.onNodeWithTag("close_pays").performClick()
        rule.runOnIdle { vm.selectMonth(YearMonth.of(PayDayConfig.years.last(), 1)) }
        openPays()
        rule.onNodeWithTag("government_years").assertExists()
        rule.onNodeWithTag("government_missing_year").assertDoesNotExist()
    }

    @Test fun `cancel keeps everything as it was`() {
        val vm = viewModel("CR")
        rule.setContent { RolendarioTheme { RolendarioApp(vm) } }
        openPays()
        rule.onNodeWithTag("my_pay_kind_WEEKLY").performScrollTo().performClick()
        rule.onNodeWithTag("close_pays").performClick()
        rule.runOnIdle { assertEquals(MyPayRule.GOVERNMENT, vm.myPay.value) }
    }

    @Test fun `the rule survives a restart`() {
        val saved = MyPayRule(MyPayKind.BIWEEKLY, anchor = LocalDate.of(2026, 12, 4), weekday = DayOfWeek.MONDAY, moveToWorkday = false)
        viewModel("CR").setMyPay(saved)
        val restored = MainViewModel(app, ShiftRepository(ControlledShiftConfigDao()), prefs(), { clock },
            savedStateHandle = SavedStateHandle()).also { created += it }
        assertEquals(saved, restored.myPay.value)
    }

    @Test fun `menu label says which pays are marked`() {
        assertEquals("Ninguno", PayCalendar(MyPayRule.NONE, HolidayCalendar.NONE).menuLabel(testResources))
        assertEquals("Gobierno", PayCalendar(MyPayRule.GOVERNMENT, HolidayCalendar.NONE).menuLabel(testResources))
        assertEquals("Quincenal", PayCalendar(MyPayRule(MyPayKind.SEMIMONTHLY), HolidayCalendar.NONE).menuLabel(testResources))
        assertEquals("Cada dos semanas",
            PayCalendar(MyPayRule(MyPayKind.BIWEEKLY, anchor = LocalDate.of(2026, 12, 4)), HolidayCalendar.NONE).menuLabel(testResources))
    }
}
