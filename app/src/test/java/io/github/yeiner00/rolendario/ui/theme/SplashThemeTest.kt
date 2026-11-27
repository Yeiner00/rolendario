package io.github.yeiner00.rolendario.ui.theme

import android.content.Context
import android.util.TypedValue
import androidx.compose.ui.graphics.toArgb
import androidx.test.core.app.ApplicationProvider
import io.github.yeiner00.rolendario.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import androidx.core.splashscreen.R as SplashR

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SplashThemeTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    private fun splashBackground(style: Int): Int {
        val theme = context.resources.newTheme().apply { applyStyle(style, true) }
        val value = TypedValue()
        assertTrue(theme.resolveAttribute(SplashR.attr.windowSplashScreenBackground, value, true))
        return value.data
    }

    @Test fun `each splash style uses the background of its theme`() {
        for (mode in ThemeMode.entries) {
            assertEquals(mode.name, themeDefinition(mode).colors.background.toArgb(), splashBackground(mode.splashStyle()))
        }
    }

    @Test fun `the splash shows no icon`() {
        for (style in ThemeMode.entries.map { it.splashStyle() } + R.style.Theme_Rolendario_Starting) {
            val theme = context.resources.newTheme().apply { applyStyle(style, true) }
            val value = TypedValue()
            assertTrue(theme.resolveAttribute(SplashR.attr.windowSplashScreenAnimatedIcon, value, true))
            assertEquals(R.drawable.splash_blank, value.resourceId)
        }
    }

    @Test fun `the manifest splash matches the default theme`() {
        assertEquals(themeDefinition(ThemeMode.DEFAULT).colors.background.toArgb(),
            splashBackground(R.style.Theme_Rolendario_Starting))
    }
}
