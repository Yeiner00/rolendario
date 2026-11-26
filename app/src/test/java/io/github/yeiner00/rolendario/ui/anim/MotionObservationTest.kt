package io.github.yeiner00.rolendario.ui.anim

import android.app.Application
import android.provider.Settings
import androidx.compose.material3.Text
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.core.app.ApplicationProvider
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MotionObservationTest {
    @get:Rule val rule = createComposeRule()

    @Test fun `system scale changes update a retained composition in both directions`() {
        val resolver = ApplicationProvider.getApplicationContext<Application>().contentResolver
        val setting = Settings.Global.ANIMATOR_DURATION_SCALE
        val previous = Settings.Global.getString(resolver, setting)
        try {
            Settings.Global.putFloat(resolver, setting, 1f)
            rule.setContent { Text("reduced=${rememberReducedMotion()}") }
            rule.onNodeWithText("reduced=false").assertExists()
            for (scale in listOf(0f, 1f)) {
                rule.runOnIdle {
                    Settings.Global.putFloat(resolver, setting, scale)
                    resolver.notifyChange(Settings.Global.getUriFor(setting), null)
                }
                rule.onNodeWithText("reduced=${scale == 0f}").assertExists()
            }
        } finally { Settings.Global.putString(resolver, setting, previous) }
    }
}
