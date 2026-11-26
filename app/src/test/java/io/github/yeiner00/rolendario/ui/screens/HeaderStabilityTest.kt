package io.github.yeiner00.rolendario.ui.screens

import android.app.Application
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import io.github.yeiner00.rolendario.data.repository.ShiftRepository
import io.github.yeiner00.rolendario.ui.theme.MyApplicationTheme
import io.github.yeiner00.rolendario.ui.viewmodel.ControlledShiftConfigDao
import io.github.yeiner00.rolendario.ui.viewmodel.MainViewModel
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
    fun `title follows the grid during drag and reversal before month is committed`() {
        val initial = YearMonth.of(2026, 9)
        val viewModel = setUpMain(initialMonth = initial)
        val pager = composeTestRule.onNodeWithTag("month_pager")
        val title = composeTestRule.onNodeWithTag("header_date", useUnmergedTree = true)
        val titleStart = title.getUnclippedBoundsInRoot()
        val year = composeTestRule.onNodeWithTag("header_year", useUnmergedTree = true)
        val yearStart = year.getUnclippedBoundsInRoot()
        val pagerBounds = pager.getUnclippedBoundsInRoot()
        val gridId = composeTestRule.onNodeWithTag("calendar_grid").fetchSemanticsNode().id
        val grid = composeTestRule.onNode(SemanticsMatcher("initial grid") { it.id == gridId })
        val gridStart = grid.getUnclippedBoundsInRoot().left.value
        pager.performTouchInput { down(center) }
        // Avanzar, frenar y retroceder sin levantar el dedo.
        for (fraction in listOf(0.2f, 0.35f, 0.15f)) {
            pager.performTouchInput { moveTo(Offset(centerX - width * fraction, centerY), 200) }
            val gridProgress = (gridStart - grid.getUnclippedBoundsInRoot().left.value) /
                (pagerBounds.right - pagerBounds.left).value
            val titleProgress = (titleStart.left.value - title.getUnclippedBoundsInRoot().left.value) /
                (titleStart.right - titleStart.left).value
            assertTrue("La cuadrícula debe estar en movimiento", gridProgress > 0.05f)
            assertEquals("El título debe seguir el mismo progreso sin esperar al soltar", gridProgress, titleProgress, 0.02f)
            assertEquals("El mes confirmado debe esperar a terminar el gesto", initial, viewModel.currentMonth.value)
            assertEquals("El año debe permanecer fijo durante todo el gesto", yearStart, year.getUnclippedBoundsInRoot())
            year.assertTextEquals("2026")
        }
        pager.performTouchInput {
            moveTo(center, 300)
            advanceEventTime(200)
            up()
        }
        composeTestRule.waitForIdle()
        title.assertLeftPositionInRootIsEqualTo(titleStart.left)
        composeTestRule.onNodeWithTag("header_month", useUnmergedTree = true).assertTextEquals("Septiembre")
        assertEquals(initial, viewModel.currentMonth.value)
    }

    @Test
    fun `December title reaches January and its year while the finger is still down`() {
        val initial = YearMonth.of(2026, 12)
        val viewModel = setUpMain(initialMonth = initial)
        val pager = composeTestRule.onNodeWithTag("month_pager")
        val year = composeTestRule.onNodeWithTag("header_year", useUnmergedTree = true)
        val yearStart = year.getUnclippedBoundsInRoot()
        pager.performTouchInput {
            down(Offset(width * 0.9f, centerY))
            moveTo(Offset(width * 0.15f, centerY), 500)
        }
        composeTestRule.onNodeWithTag("header_month", useUnmergedTree = true).assertTextEquals("Enero")
        composeTestRule.onNodeWithTag("header_year", useUnmergedTree = true).assertTextEquals("2027")
        assertEquals(yearStart, year.getUnclippedBoundsInRoot())
        assertEquals(initial, viewModel.currentMonth.value)
        pager.performTouchInput { advanceEventTime(200); up() }
        composeTestRule.waitForIdle()
        assertEquals(initial.plusMonths(1), viewModel.currentMonth.value)

        pager.performTouchInput {
            down(Offset(width * 0.1f, centerY))
            moveTo(Offset(width * 0.85f, centerY), 500)
        }
        composeTestRule.onNodeWithTag("header_month", useUnmergedTree = true).assertTextEquals("Diciembre")
        composeTestRule.onNodeWithTag("header_year", useUnmergedTree = true).assertTextEquals("2026")
        assertEquals(yearStart, year.getUnclippedBoundsInRoot())
        assertEquals(initial.plusMonths(1), viewModel.currentMonth.value)
        pager.performTouchInput { advanceEventTime(200); up() }
        composeTestRule.waitForIdle()
        assertEquals(initial, viewModel.currentMonth.value)
    }

    @Test
    fun `today follows the nearest month during departure and reversal in either direction`() {
        val viewModel = setUpMain()
        val initial = YearMonth.from(viewModel.today.value)
        val pager = composeTestRule.onNodeWithTag("month_pager")
        for (direction in listOf(-1f, 1f)) {
            composeTestRule.onNodeWithTag("today_button").assertDoesNotExist()
            pager.performTouchInput {
                val startX = if (direction < 0) width * 0.9f else width * 0.1f
                down(Offset(startX, centerY))
                moveTo(Offset(startX + direction * width * 0.45f, centerY), 300)
            }
            composeTestRule.onNodeWithTag("header_month", useUnmergedTree = true).assertTextEquals("Septiembre")
            composeTestRule.onNodeWithTag("today_button").assertDoesNotExist()
            pager.performTouchInput {
                val startX = if (direction < 0) width * 0.9f else width * 0.1f
                moveTo(Offset(startX + direction * width * 0.65f, centerY), 200)
            }
            composeTestRule.onNodeWithTag("today_button").assertIsDisplayed().assertIsEnabled()
            composeTestRule.onNodeWithTag("header_month", useUnmergedTree = true)
                .assertTextEquals(if (direction < 0) "Octubre" else "Agosto")
            assertEquals("HOY debe reaccionar antes de que se confirme otro mes", initial, viewModel.currentMonth.value)
            pager.performTouchInput {
                val startX = if (direction < 0) width * 0.9f else width * 0.1f
                moveTo(Offset(startX + direction * width * 0.45f, centerY), 200)
            }
            composeTestRule.onNodeWithTag("header_month", useUnmergedTree = true).assertTextEquals("Septiembre")
            composeTestRule.onNodeWithTag("today_button").assertDoesNotExist()
            pager.performTouchInput {
                val startX = if (direction < 0) width * 0.9f else width * 0.1f
                moveTo(Offset(startX, centerY), 300)
                advanceEventTime(200)
                up()
            }
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("today_button").assertDoesNotExist()
            assertEquals(initial, viewModel.currentMonth.value)
        }
    }

    @Test
    fun `today reacts before settling when returning from either neighboring month`() {
        val viewModel = setUpMain()
        val todayMonth = YearMonth.from(viewModel.today.value)
        val pager = composeTestRule.onNodeWithTag("month_pager")
        for (direction in listOf(-1f, 1f)) {
            val outsideMonth = todayMonth.plusMonths(direction.toLong())
            composeTestRule.runOnIdle { viewModel.selectMonth(outsideMonth) }
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("today_button").assertIsDisplayed()
            pager.performTouchInput {
                val startX = if (direction < 0) width * 0.9f else width * 0.1f
                down(Offset(startX, centerY))
                moveTo(Offset(startX + direction * width * 0.45f, centerY), 300)
            }
            composeTestRule.onNodeWithTag("today_button").assertIsDisplayed()
            pager.performTouchInput {
                val startX = if (direction < 0) width * 0.9f else width * 0.1f
                moveTo(Offset(startX + direction * width * 0.65f, centerY), 200)
            }
            composeTestRule.onNodeWithTag("header_month", useUnmergedTree = true).assertTextEquals("Septiembre")
            composeTestRule.onNodeWithTag("today_button").assertDoesNotExist()
            assertEquals("HOY debe reaccionar mientras el VM aún conserva el mes anterior", outsideMonth, viewModel.currentMonth.value)
            // Invertir el gesto debe restaurar HOY en el mismo punto, sin soltar.
            pager.performTouchInput {
                val startX = if (direction < 0) width * 0.9f else width * 0.1f
                moveTo(Offset(startX + direction * width * 0.45f, centerY), 200)
            }
            composeTestRule.onNodeWithTag("today_button").assertIsDisplayed()
            pager.performTouchInput {
                val startX = if (direction < 0) width * 0.9f else width * 0.1f
                moveTo(Offset(startX + direction * width * 0.75f, centerY), 300)
                advanceEventTime(200)
                up()
            }
            composeTestRule.waitForIdle()
            assertEquals(todayMonth, viewModel.currentMonth.value)
            composeTestRule.onNodeWithTag("today_button").assertDoesNotExist()
        }
    }

    @Test
    fun `today pressed during a drag returns even if the confirmed month is still today`() {
        val viewModel = setUpMain()
        val initial = YearMonth.from(viewModel.today.value)
        val pager = composeTestRule.onNodeWithTag("month_pager")
        pager.performTouchInput {
            down(Offset(width * 0.9f, centerY))
            moveTo(Offset(width * 0.15f, centerY), 500)
        }
        assertEquals(initial, viewModel.currentMonth.value)
        // Activar la acción sin inyectar un segundo dedo con el mismo pointer id.
        composeTestRule.onNodeWithTag("today_button").performSemanticsAction(SemanticsActions.OnClick) { click ->
            assertTrue(click())
        }
        pager.performTouchInput { advanceEventTime(200); up() }
        composeTestRule.waitForIdle()
        assertEquals(initial, viewModel.currentMonth.value)
        composeTestRule.onNodeWithTag("header_month", useUnmergedTree = true).assertTextEquals("Septiembre")
        composeTestRule.onNodeWithTag("today_button").assertDoesNotExist()
        // La petición se consume una vez y la navegación posterior sigue funcionando.
        pager.performTouchInput { swipeLeft() }
        composeTestRule.waitForIdle()
        assertEquals(initial.plusMonths(1), viewModel.currentMonth.value)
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
