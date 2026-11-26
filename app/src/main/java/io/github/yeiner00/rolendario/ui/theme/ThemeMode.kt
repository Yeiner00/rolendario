package io.github.yeiner00.rolendario.ui.theme

enum class ThemeMode(val displayName: String, val isDark: Boolean, val testTag: String) {
    NAVY_GOLD("Marino y oro", true, "theme_navy_gold"),
    BLUE_SILVER("Azul y plata", true, "theme_blue_silver"),
    RED_SILVER("Rojo y plata", true, "theme_red_silver"),
    NAVAL_WHITE("Blanco naval", false, "theme_naval_white"),
    PEARL_GOLD("Perla y dorado", false, "theme_pearl_gold"),
    LIGHT("Crema y dorado", false, "theme_light"),
    DARK("Carbón y oro", true, "theme_dark"),
    OLED_BLACK("Negro OLED", true, "theme_oled_black");

    companion object {
        val DEFAULT = DARK

        fun fromPreference(value: String?): ThemeMode =
            entries.firstOrNull { it.name == value } ?: DEFAULT
    }
}
