package io.github.yeiner00.rolendario.ui.screens

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import io.github.yeiner00.rolendario.ui.theme.MyApplicationTheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.YearMonth

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w800dp-h320dp-land-mdpi")
class MonthYearDialogTest {
    @get:Rule val rule = createComposeRule()

    @Test fun `short window with enlarged text can scroll to and select December`() {
        var selected: YearMonth? = null
        rule.setContent { MyApplicationTheme {
            CompositionLocalProvider(LocalDensity provides Density(1f, 1.8f)) {
                MonthYearSelectorDialog(YearMonth.of(2026, 1), {}, { selected = it })
            }
        } }
        rule.onNodeWithText("Dic").performScrollTo().assertIsDisplayed().performClick()
        assertEquals(YearMonth.of(2026, 12), selected)
    }

    @Test fun `short window can scroll to the return button`() {
        var dismissed = false
        rule.setContent { MyApplicationTheme {
            CompositionLocalProvider(LocalDensity provides Density(1f, 1.8f)) {
                MonthYearSelectorDialog(YearMonth.of(2026, 1), { dismissed = true }, {})
            }
        } }
        rule.onNodeWithText("Regresar").performScrollTo().assertIsDisplayed().performClick()
        assertTrue(dismissed)
    }
}
