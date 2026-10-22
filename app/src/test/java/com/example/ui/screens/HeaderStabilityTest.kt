package com.example.ui.screens

import android.app.Application
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.data.repository.ShiftRepository
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.ControlledShiftConfigDao
import com.example.ui.viewmodel.MainViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Clock
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
// LEGACY simula el ancho con 1 px por carácter; aquí se validan métricas reales.
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HeaderStabilityTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    private val clock = Clock.fixed(Instant.parse("2026-09-21T12:00:00Z"), ZoneOffset.UTC)

    private fun setUpMain(initialMonth: YearMonth? = null, fontScale: Float = 1f): MainViewModel {
        val application = ApplicationProvider.getApplicationContext<Application>()
        val prefs = application.getSharedPreferences("header-stability", 0)
        prefs.edit().clear().commit()
        val viewModel = MainViewModel(application, ShiftRepository(ControlledShiftConfigDao()), prefs, { clock }, savedStateHandle = androidx.lifecycle.SavedStateHandle())
        initialMonth?.let(viewModel::selectMonth)
        composeTestRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                MyApplicationTheme { MainScreen(viewModel = viewModel) }
            }
        }
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            try { composeTestRule.onNodeWithTag("month_pager").fetchSemanticsNode(); true }
            catch (e: AssertionError) { false }
        }
        return viewModel
    }

    @Test
    fun `today button is always present disabled in current month enabled outside`() {
        // Nombre histórico conservado; ahora HOY solo se compone fuera de su mes.
        val viewModel = setUpMain()
        composeTestRule.waitForIdle()
        val today = viewModel.today.value
        val currentMonth = YearMonth.from(today)
        composeTestRule.onNodeWithTag("today_button").assertDoesNotExist()
        composeTestRule.runOnIdle { viewModel.selectMonth(currentMonth.minusMonths(2)) }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("today_button")
            .assertIsDisplayed().assertIsEnabled().assertTextContains("HOY").performClick()
        composeTestRule.waitForIdle()
        assertEquals(today, viewModel.selectedDate.value)
        assertEquals(currentMonth, viewModel.currentMonth.value)
        composeTestRule.onNodeWithTag("today_button").assertDoesNotExist()

        // Coincidir en el número de mes no basta si el año es diferente.
        composeTestRule.runOnIdle { viewModel.selectMonth(currentMonth.minusYears(1)) }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("today_button").assertIsDisplayed().assertIsEnabled()
    }

    @Test
    fun `year x position does not move between short and long month names`() {
        val viewModel = setUpMain()
        viewModel.selectMonth(YearMonth.of(2026, 5))
        composeTestRule.waitForIdle()
        val xMayo = composeTestRule.onNodeWithTag("header_year", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot.left
        viewModel.selectMonth(YearMonth.of(2026, 9))
        composeTestRule.waitForIdle()
        val xSep = composeTestRule.onNodeWithTag("header_year", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot.left
        assertEquals(xMayo, xSep, 1f)
    }

    @Test
    @Config(qualifiers = "w320dp-h800dp-mdpi")
    fun `September with enlarged text fits separate controls and centers today before the menu`() {
        setUpMain(initialMonth = YearMonth.of(2025, 9), fontScale = 1.3f)
        composeTestRule.waitForIdle()
        val month = composeTestRule.onNodeWithTag("header_month", useUnmergedTree = true)
        val year = composeTestRule.onNodeWithTag("header_year", useUnmergedTree = true)
        val today = composeTestRule.onNodeWithTag("today_button")
        month.assertTextEquals("Septiembre")
        year.assertTextEquals("2025")
        today.assertIsDisplayed().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)

        for (text in listOf(month, year, composeTestRule.onNodeWithText("HOY", useUnmergedTree = true))) {
            val results = mutableListOf<TextLayoutResult>()
            text.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(results) }
            val result = results.single()
            val label = result.layoutInput.text.text
            val visibleWidth = text.fetchSemanticsNode().boundsInRoot.width
            // El párrafo puede conservar el ancho asignado mientras el nodo se ajusta
            // al texto; didOverflowWidth entonces da positivo aunque todos los glifos caben.
            assertEquals("La etiqueta debe tener una sola línea: $label", 1, result.lineCount)
            assertFalse("No debe descartar líneas: $label", result.multiParagraph.didExceedMaxLines)
            assertFalse("No debe abreviar con puntos suspensivos: $label", result.isLineEllipsized(0))
            assertEquals("Debe mostrar el texto completo: $label", label.length, result.getLineEnd(0, visibleEnd = true))
            assertTrue("El texto debe caber en el ancho visible: $label",
                result.multiParagraph.maxIntrinsicWidth <= visibleWidth + 1f && result.getLineRight(0) <= visibleWidth + 1f)
            assertFalse("La etiqueta no debe recortarse en altura: $label", result.didOverflowHeight)
        }

        val monthBounds = month.fetchSemanticsNode().boundsInRoot
        val yearBounds = year.fetchSemanticsNode().boundsInRoot
        val selectorBounds = composeTestRule.onNodeWithTag("month_year_selector").fetchSemanticsNode().boundsInRoot
        val todayBounds = today.fetchSemanticsNode().boundsInRoot
        val menuBounds = composeTestRule.onNodeWithTag("more_options_button").fetchSemanticsNode().boundsInRoot
        assertTrue("El mes no debe invadir el año", monthBounds.right <= yearBounds.left)
        assertTrue("HOY no debe invadir el selector", selectorBounds.right <= todayBounds.left)
        assertTrue("HOY no debe invadir el menú", todayBounds.right <= menuBounds.left)
        assertEquals("HOY debe quedar centrado entre el selector y el menú",
            (selectorBounds.right + menuBounds.left) / 2f, todayBounds.center.x, 2f)
    }
}
