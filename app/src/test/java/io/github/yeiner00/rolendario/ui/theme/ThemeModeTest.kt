package io.github.yeiner00.rolendario.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Test

class ThemeModeTest {
    @Test fun `picker lists three dark themes followed by three light themes`() {
        assertEquals(listOf(true, true, true, false, false, false), ThemeMode.entries.map { it.isDark })
    }

    @Test fun `retired silver themes fall back to navy gold and unknown values to the default`() {
        assertEquals(ThemeMode.NAVY_GOLD, ThemeMode.fromPreference("BLUE_SILVER"))
        assertEquals(ThemeMode.NAVY_GOLD, ThemeMode.fromPreference("RED_SILVER"))
        assertEquals(ThemeMode.DEFAULT, ThemeMode.fromPreference("UNKNOWN"))
        assertEquals(ThemeMode.DEFAULT, ThemeMode.fromPreference(null))
        for (mode in ThemeMode.entries) assertEquals(mode, ThemeMode.fromPreference(mode.name))
    }
}
