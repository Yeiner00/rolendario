package io.github.yeiner00.rolendario.ui.screens

import android.app.Application
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import io.github.yeiner00.rolendario.data.repository.ShiftRepository
import io.github.yeiner00.rolendario.ui.theme.RolendarioTheme
import io.github.yeiner00.rolendario.ui.viewmodel.ControlledShiftConfigDao
import io.github.yeiner00.rolendario.ui.viewmodel.MainViewModel
import java.time.YearMonth
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "+w393dp-h851dp-mdpi")
class NotesListButtonTest {
    @get:Rule val rule = createComposeRule()

    private fun show(): MainViewModel {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = MainViewModel(app, ShiftRepository(ControlledShiftConfigDao()),
            app.getSharedPreferences("notes_button", 0).apply { edit().clear().commit() },
            savedStateHandle = SavedStateHandle())
        vm.selectMonth(YearMonth.from(vm.today.value).minusMonths(2))
        rule.setContent { RolendarioTheme { MainScreen(vm) } }
        return vm
    }

    @Test fun `bitacora sits in the top bar between today and the menu and opens the list`() {
        show()
        val today = rule.onNodeWithTag("today_button").fetchSemanticsNode().boundsInRoot
        val notes = rule.onNodeWithTag("notes_list_button").assertContentDescriptionEquals("Bitácora")
        val menu = rule.onNodeWithTag("more_options_button").fetchSemanticsNode().boundsInRoot
        val bounds = notes.fetchSemanticsNode().boundsInRoot
        assertTrue("HOY · Bitácora · menú", today.right <= bounds.left && bounds.right <= menu.left)
        notes.performClick()
        rule.onNodeWithTag("notes_list_close").assertIsDisplayed()
    }

    @Test fun `the overflow menu no longer lists the bitacora`() {
        show()
        rule.onNodeWithTag("more_options_button").performClick()
        rule.onNodeWithTag("settings_button").assertIsDisplayed()
        rule.onAllNodesWithText("Bitácora").assertCountEquals(0)
    }
}
