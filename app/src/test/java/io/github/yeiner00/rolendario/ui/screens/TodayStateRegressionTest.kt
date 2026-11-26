package io.github.yeiner00.rolendario.ui.screens

import android.app.Application
import android.content.Intent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.core.app.ApplicationProvider
import io.github.yeiner00.rolendario.data.entity.ShiftConfig
import io.github.yeiner00.rolendario.data.repository.ShiftRepository
import io.github.yeiner00.rolendario.ui.theme.MyApplicationTheme
import io.github.yeiner00.rolendario.ui.viewmodel.ControlledShiftConfigDao
import io.github.yeiner00.rolendario.ui.viewmodel.MainViewModel
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TodayStateRegressionTest {
    @get:Rule val rule = createComposeRule()
    private val app get() = ApplicationProvider.getApplicationContext<Application>()
    private var clock: Clock = Clock.fixed(Instant.parse("2026-10-31T23:59:59Z"), ZoneOffset.UTC)
    private fun vm() = MainViewModel(app, ShiftRepository(ControlledShiftConfigDao()),
        app.getSharedPreferences("phase2-today", 0), { clock }, savedStateHandle = androidx.lifecycle.SavedStateHandle())

    @Test fun `time broadcast refreshes today without changing the selected month or day`() {
        val vm = vm()
        rule.setContent { MyApplicationTheme { MainScreen(vm) } }
        rule.waitForIdle()
        rule.runOnUiThread {
            clock = Clock.fixed(Instant.parse("2026-11-01T00:00:01Z"), ZoneOffset.UTC)
            app.sendBroadcast(Intent(Intent.ACTION_TIME_CHANGED))
        }
        rule.waitUntil(5_000) { vm.today.value == LocalDate.of(2026, 11, 1) }
        assertEquals(YearMonth.of(2026, 10), vm.currentMonth.value)
        assertEquals(LocalDate.of(2026, 10, 31), vm.selectedDate.value)
        rule.onNodeWithTag("today_button").assertIsEnabled()
    }

    @Test fun `date observation stops below started and refreshes when visible again`() {
        val vm = vm()
        val owner = object : LifecycleOwner {
            val registry = LifecycleRegistry.createUnsafe(this)
            override val lifecycle = registry
        }
        rule.runOnUiThread { owner.registry.currentState = Lifecycle.State.CREATED }
        rule.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides owner) {
                MyApplicationTheme { MainScreen(vm) }
            }
        }
        rule.runOnUiThread {
            clock = Clock.fixed(Instant.parse("2026-11-01T00:00:01Z"), ZoneOffset.UTC)
            app.sendBroadcast(Intent(Intent.ACTION_TIME_CHANGED))
        }
        rule.waitForIdle()
        assertEquals(LocalDate.of(2026, 10, 31), vm.today.value)
        rule.runOnUiThread { owner.registry.currentState = Lifecycle.State.STARTED }
        rule.waitUntil(5_000) { vm.today.value == LocalDate.of(2026, 11, 1) }
        rule.runOnUiThread { owner.registry.currentState = Lifecycle.State.CREATED }
        rule.waitForIdle()
        rule.runOnUiThread {
            clock = Clock.fixed(Instant.parse("2026-11-02T00:00:01Z"), ZoneOffset.UTC)
            app.sendBroadcast(Intent(Intent.ACTION_TIME_CHANGED))
        }
        rule.waitForIdle()
        assertEquals(LocalDate.of(2026, 11, 1), vm.today.value)
        rule.runOnUiThread { owner.registry.currentState = Lifecycle.State.STARTED }
        rule.waitUntil(5_000) { vm.today.value == LocalDate.of(2026, 11, 2) }
    }

    @Test fun `grid moves the today emphasis when the observed date changes`() {
        val today = mutableStateOf(LocalDate.of(2026, 10, 14))
        rule.setContent {
            MyApplicationTheme {
                CalendarDaysGrid(YearMonth.of(2026, 10), LocalDate.of(2026, 10, 10), ShiftConfig.DEFAULT,
                    true, {}, today = today.value)
            }
        }
        fun weight(day: String): FontWeight? {
            val results = mutableListOf<TextLayoutResult>()
            rule.onNodeWithText(day).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(results) }
            return results.single().layoutInput.style.fontWeight
        }
        assertEquals(FontWeight.ExtraBold, weight("14"))
        assertEquals(FontWeight.SemiBold, weight("15"))
        rule.runOnIdle { today.value = today.value.plusDays(1) }
        assertEquals(FontWeight.SemiBold, weight("14"))
        assertEquals(FontWeight.ExtraBold, weight("15"))
    }
}
