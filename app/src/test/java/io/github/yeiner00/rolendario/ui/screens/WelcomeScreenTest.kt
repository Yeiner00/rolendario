package io.github.yeiner00.rolendario.ui.screens

import android.app.Application
import android.content.SharedPreferences
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.activity.ComponentActivity
import androidx.lifecycle.SavedStateHandle
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.Espresso
import io.github.yeiner00.rolendario.RolendarioApp
import io.github.yeiner00.rolendario.data.database.AppDatabase
import io.github.yeiner00.rolendario.data.repository.MarkRepository
import io.github.yeiner00.rolendario.data.repository.ShiftRepository
import io.github.yeiner00.rolendario.ui.theme.RolendarioTheme
import io.github.yeiner00.rolendario.ui.viewmodel.ControlledShiftConfigDao
import io.github.yeiner00.rolendario.ui.viewmodel.MainViewModel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

/** La presentación del primer arranque: quién la ve y que solo informa. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WelcomeScreenTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val dao = ControlledShiftConfigDao()
    private val db = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java).allowMainThreadQueries().build()
    private val marks = MarkRepository(db)
    private val clock = Clock.fixed(Instant.parse("2026-12-08T12:00:00Z"), ZoneOffset.UTC)

    @After fun close() = db.close()

    private fun prefs(): SharedPreferences = app.getSharedPreferences("welcome", 0)

    private fun viewModel() =
        MainViewModel(app, ShiftRepository(dao), prefs(), { clock }, savedStateHandle = SavedStateHandle(), markRepository = marks)

    private fun catalogNames() = runBlocking { db.markDao().all().map { it.name } }

    @Test fun `a fresh install keeps needing the welcome until it is finished`() {
        prefs().edit().clear().commit()
        val first = viewModel()
        assertTrue(first.needsWelcome.value)
        rule.waitForIdle()
        // Cerrar la app a medias: las prefs del rol ya se escribieron, pero sigue pendiente.
        assertTrue(prefs().contains(MainViewModel.KEY_BASE_PATTERN))
        assertTrue(viewModel().needsWelcome.value)
        first.finishWelcome()
        assertFalse(first.needsWelcome.value)
        assertFalse(viewModel().needsWelcome.value)
    }

    @Test fun `someone updating the app with a saved role never sees it`() {
        prefs().edit().clear().putString(MainViewModel.KEY_BASE_PATTERN, "6,6,2026-01-05,WORK").commit()
        assertFalse(viewModel().needsWelcome.value)
        // Versiones anteriores a los tramos guardaban el rol con otras claves.
        prefs().edit().clear().putInt(MainViewModel.KEY_WORK_DAYS, 4).commit()
        assertFalse(viewModel().needsWelcome.value)
        assertTrue(prefs().getBoolean(MainViewModel.KEY_WELCOME_DONE, false))
    }

    @Test fun `the two pages tell what the app does and where, then open the calendar without changing anything`() {
        prefs().edit().clear().commit()
        val vm = viewModel()
        rule.setContent { RolendarioTheme { RolendarioApp(vm) } }
        rule.onNodeWithTag("month_pager").assertDoesNotExist()
        rule.onNodeWithTag("welcome_page_roles").assertIsDisplayed()
        rule.onNodeWithTag("welcome_dots").assertContentDescriptionEquals("Página 1 de 2")
        rule.onNodeWithText("Más opciones → Rol", substring = true).assertExists()
        rule.onNodeWithTag("welcome_next").assertTextEquals("Siguiente").performClick()
        rule.onNodeWithTag("welcome_page_marks").assertIsDisplayed()
        rule.onNodeWithText("Lo extra también cuenta").assertExists()
        rule.onNodeWithTag("welcome_dots").assertContentDescriptionEquals("Página 2 de 2")
        rule.onNodeWithText("Más opciones → Marcas", substring = true).assertExists()
        // En la última página, Saltar sobra.
        rule.onNodeWithTag("welcome_skip").assertIsNotEnabled()

        // Atrás vuelve a la primera página en vez de salir de la app.
        Espresso.pressBack()
        rule.onNodeWithTag("welcome_page_roles").assertIsDisplayed()
        rule.onNodeWithTag("welcome_next").performClick()
        rule.onNodeWithTag("welcome_next").assertTextEquals("Empezar").performClick()
        rule.onNodeWithTag("month_pager").assertIsDisplayed()
        // Solo informa: el rol y el catálogo quedan como estaban.
        assertEquals(0, dao.writes)
        assertEquals(emptyList<String>(), catalogNames())
        assertTrue(prefs().getBoolean(MainViewModel.KEY_WELCOME_DONE, false))
    }

    @Test fun `skip opens the calendar from the first page`() {
        prefs().edit().clear().commit()
        val vm = viewModel()
        rule.setContent { RolendarioTheme { RolendarioApp(vm) } }
        rule.onNodeWithTag("welcome_skip").performClick()
        rule.onNodeWithTag("month_pager").assertIsDisplayed()
        assertFalse(vm.needsWelcome.value)
        assertFalse(viewModel().needsWelcome.value)
    }
}
