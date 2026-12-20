package io.github.yeiner00.rolendario.ui.theme

import androidx.annotation.StringRes
import io.github.yeiner00.rolendario.R

// Orden del selector: tres oscuros y luego tres claros; seis filas caben sin recorte.
enum class ThemeMode(@StringRes val nameRes: Int, val isDark: Boolean, val testTag: String) {
    NAVY_GOLD(R.string.theme_navy_gold, true, "theme_navy_gold"),
    DARK(R.string.theme_dark, true, "theme_dark"),
    OLED_BLACK(R.string.theme_oled_black, true, "theme_oled_black"),
    NAVAL_WHITE(R.string.theme_naval_white, false, "theme_naval_white"),
    PEARL_GOLD(R.string.theme_pearl_gold, false, "theme_pearl_gold"),
    LIGHT(R.string.theme_light, false, "theme_light");

    companion object {
        /** Marino y oro: días con color sobre fondo negro, que en pantallas OLED gasta menos batería. */
        val DEFAULT = NAVY_GOLD

        /** El predeterminado anterior: quien actualiza sin haber elegido tema lo conserva. */
        val PREVIOUS_DEFAULT = DARK

        /** Temas retirados que pudieron quedar guardados: pasan al marino más parecido. */
        private val retired = mapOf("BLUE_SILVER" to NAVY_GOLD, "RED_SILVER" to NAVY_GOLD)

        fun fromPreference(value: String?): ThemeMode =
            entries.firstOrNull { it.name == value } ?: retired[value] ?: DEFAULT
    }
}
