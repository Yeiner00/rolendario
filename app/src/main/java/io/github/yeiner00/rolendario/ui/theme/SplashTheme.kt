package io.github.yeiner00.rolendario.ui.theme

import androidx.annotation.StyleRes
import io.github.yeiner00.rolendario.R

/** Estilo de pantalla de inicio cuyo fondo coincide con el del tema. */
@StyleRes
internal fun ThemeMode.splashStyle(): Int = when (this) {
    ThemeMode.NAVY_GOLD -> R.style.Theme_Rolendario_Splash_NavyGold
    ThemeMode.BLUE_SILVER -> R.style.Theme_Rolendario_Splash_BlueSilver
    ThemeMode.RED_SILVER -> R.style.Theme_Rolendario_Splash_RedSilver
    ThemeMode.NAVAL_WHITE -> R.style.Theme_Rolendario_Splash_NavalWhite
    ThemeMode.PEARL_GOLD -> R.style.Theme_Rolendario_Splash_PearlGold
    ThemeMode.LIGHT -> R.style.Theme_Rolendario_Splash_Light
    ThemeMode.DARK -> R.style.Theme_Rolendario_Splash_Dark
    ThemeMode.OLED_BLACK -> R.style.Theme_Rolendario_Splash_OledBlack
}
