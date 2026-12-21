package io.github.yeiner00.rolendario.ui.screens

import android.app.Application
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.Espresso
import io.github.yeiner00.rolendario.RolendarioApp
import io.github.yeiner00.rolendario.data.repository.ShiftRepository
import io.github.yeiner00.rolendario.ui.theme.RolendarioTheme
import io.github.yeiner00.rolendario.ui.viewmodel.ControlledShiftConfigDao
import io.github.yeiner00.rolendario.ui.viewmodel.MainViewModel
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Más opciones → Acerca de: versión, enlaces, licencias y volver a ver la presentación. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AboutDialogTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val app = ApplicationProvider.getApplicationContext<Application>()

    private fun open(): MainViewModel {
        val prefs = app.getSharedPreferences("about", 0)
        prefs.edit().clear().putBoolean(MainViewModel.KEY_WELCOME_DONE, true).commit()
        val vm = MainViewModel(app, ShiftRepository(ControlledShiftConfigDao()), prefs, savedStateHandle = SavedStateHandle())
        rule.setContent { RolendarioTheme { RolendarioApp(vm) } }
        rule.onNodeWithTag("more_options_button").performClick()
        rule.onNodeWithTag("about_button").performClick()
        return vm
    }

    private fun click(tag: String) = rule.onNodeWithTag(tag).performScrollTo().performClick()

    private fun nextIntent(): Intent? = shadowOf(rule.activity).nextStartedActivity

    @Test fun `shows the installed version and opens the privacy policy and the source code`() {
        open()
        rule.onNodeWithTag("about_version").assertTextEquals("Versión ${appVersion(app)}")
        click("about_privacy")
        nextIntent()!!.let {
            assertEquals(Intent.ACTION_VIEW, it.action)
            assertEquals(AboutLinks.PRIVACY, it.dataString)
        }
        click("about_source")
        assertEquals(AboutLinks.SOURCE, nextIntent()!!.dataString)
    }

    @Test fun `feedback opens the mail app addressed to the developer with the version in the subject`() {
        open()
        click("about_feedback")
        val intent = nextIntent()!!
        assertEquals(Intent.ACTION_SENDTO, intent.action)
        assertEquals("mailto:", intent.dataString)
        assertArrayEquals(arrayOf(AboutLinks.FEEDBACK_EMAIL), intent.getStringArrayExtra(Intent.EXTRA_EMAIL))
        assertEquals("Rolendario ${appVersion(app)}", intent.getStringExtra(Intent.EXTRA_SUBJECT))
    }

    @Test fun `licenses list the libraries and the typeface with their license texts and back returns to about`() {
        open()
        click("about_licenses")
        rule.onNodeWithText("Material Symbols y Material Icons").assertExists()
        rule.onNodeWithText("Tipografía Inter").assertExists()
        rule.onNode(hasText("SIL OPEN FONT LICENSE", substring = true) and hasAnyAncestor(hasTestTag("license_ofl"))).assertExists()
        rule.onNode(hasText("MIT License", substring = true) and hasAnyAncestor(hasTestTag("license_mit"))).assertExists()
        rule.onNode(hasText("Apache License", substring = true) and hasAnyAncestor(hasTestTag("license_apache"))).assertExists()
        Espresso.pressBack()
        rule.onNodeWithTag("about_version").assertExists()
        click("about_licenses")
        rule.onNodeWithTag("licenses_back").performClick()
        rule.onNodeWithTag("about_close").performClick()
        rule.onNodeWithTag("about_dialog").assertDoesNotExist()
    }

    @Test fun `license text flows as paragraphs instead of 80 column lines`() {
        val text = "MIT License\r\n\r\nPermission is hereby granted, to\r\ndeal in the Software\r\n   \r\nTHE SOFTWARE\n  IS PROVIDED\n"
        assertEquals("MIT License\n\nPermission is hereby granted, to deal in the Software\n\nTHE SOFTWARE IS PROVIDED", reflow(text))
    }

    @Test fun `the presentation can be seen again and back on its first page returns to the calendar`() {
        val vm = open()
        click("about_intro")
        rule.onNodeWithTag("welcome_page_roles").assertIsDisplayed()
        rule.onNodeWithTag("about_dialog").assertDoesNotExist()
        Espresso.pressBack()
        rule.onNodeWithTag("month_pager").assertIsDisplayed()
        assertFalse(vm.needsWelcome.value)
        assertTrue(app.getSharedPreferences("about", 0).getBoolean(MainViewModel.KEY_WELCOME_DONE, false))
    }
}
