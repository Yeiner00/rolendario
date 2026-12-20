package io.github.yeiner00.rolendario.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

@Immutable
internal data class ThemeDefinition(val colors: ColorScheme, val calendar: CalendarAppearance)

// Cada paleta se construye una sola vez. Calendario, diálogos y ajustes
// comparten la misma definición; elegir tema no recalcula los turnos.
private fun navalTheme(
    dark: Boolean,
    background: Color,
    surface: Color,
    foreground: Color,
    work: Color,
    workText: Color,
    free: Color,
    freeText: Color,
    accent: Color,
    onAccent: Color,
    outside: Color,
    extraStates: List<StateColors>,
    selection: Color = accent
): ThemeDefinition {
    val base = if (dark) DarkColorScheme else LightColorScheme
    val highSurface = lerp(surface, foreground, 0.06f)
    val colors = base.copy(
        primary = accent, onPrimary = onAccent,
        primaryContainer = work, onPrimaryContainer = workText,
        secondary = free, onSecondary = freeText,
        secondaryContainer = highSurface, onSecondaryContainer = foreground,
        background = background, onBackground = foreground,
        surface = surface, onSurface = foreground,
        surfaceVariant = lerp(surface, foreground, 0.12f),
        onSurfaceVariant = lerp(foreground, surface, 0.18f),
        surfaceDim = if (dark) background else lerp(surface, foreground, 0.10f),
        surfaceBright = if (dark) lerp(surface, foreground, 0.10f) else surface,
        surfaceContainerLowest = if (dark) background else Color.White,
        surfaceContainerLow = lerp(background, surface, 0.7f),
        surfaceContainer = surface,
        surfaceContainerHigh = highSurface,
        surfaceContainerHighest = lerp(surface, foreground, 0.10f),
        surfaceTint = accent,
        inverseSurface = foreground, inverseOnSurface = background,
        inversePrimary = if (dark) work else free,
        outline = lerp(surface, foreground, 0.45f),
        outlineVariant = lerp(surface, foreground, 0.22f)
    )
    val calendar = CalendarAppearance(
        isDark = dark, work = work, free = free, workText = workText, freeText = freeText,
        outsideMonth = outside, outsideMonthText = lerp(outside, foreground, 0.6f),
        selection = selection, selectionOnFree = work,
        holiday = Color(0xFFFF7393), pay = Color(0xFF23AA63),
        add = accent, onAdd = onAccent,
        // Sobre fondos claros el morado se oscurece para seguir contrastando.
        note = if (dark) Color(0xFF9F72E5) else Color(0xFF7E57C2),
        onNote = if (dark) Color(0xFF1A1A1A) else Color.White,
        extraStates = extraStates
    )
    return ThemeDefinition(colors, calendar)
}

// Fondo negro puro para pantallas OLED. La tarjeta del día usa el tono de los días de otro mes.
private val NavyGoldTheme = navalTheme(
    dark = true,
    background = Color.Black, surface = Color(0xFF142130), foreground = Color(0xFFF4F7FC),
    work = Color(0xFF173858), workText = Color.White,
    free = Color(0xFFD8AC43), freeText = Color(0xFF151D28),
    accent = Color(0xFFE0B65B), onAccent = Color(0xFF151D28), outside = Color(0xFF0F1925),
    selection = Color(0xFFF5F9FF),
    extraStates = listOf(
        StateColors(Color(0xFF4B3B8F), Color.White),
        StateColors(Color(0xFF13706A), Color.White),
        StateColors(Color(0xFFE07A5F), Color(0xFF1A0D08)),
        StateColors(Color(0xFF9CCB8C), Color(0xFF0B1A10))
    )
).let { navy ->
    navy.copy(
        colors = navy.colors.copy(onSurfaceVariant = Color(0xFFB1BFD2)),
        calendar = navy.calendar.copy(
            selectionOnFree = Color(0xFF151D28),
            holiday = Color(0xFFFF85A5), pay = Color(0xFF57DFA7),
            add = Color(0xFF23374E), onAdd = Color(0xFFF4F7FC),
            dayCard = navy.calendar.outsideMonth
        )
    )
}

private val NavalWhiteTheme = navalTheme(
    dark = false,
    background = Color(0xFFF1F4F7), surface = Color.White, foreground = Color(0xFF0B2E51),
    work = Color(0xFF0B2E51), workText = Color.White,
    free = Color(0xFFC3D3E2), freeText = Color(0xFF0B2E51),
    accent = Color(0xFF0B2E51), onAccent = Color.White, outside = Color(0xFFF5F7F9),
    extraStates = listOf(
        StateColors(Color(0xFF5B3F99), Color.White),
        StateColors(Color(0xFF0E6B62), Color.White),
        StateColors(Color(0xFFF0A285), Color(0xFF0B2E51)),
        StateColors(Color(0xFFC7E0B8), Color(0xFF0B2E51))
    ),
    selection = Color(0xFFCC9F2D)
)

private val PearlGoldTheme = navalTheme(
    dark = false,
    background = Color(0xFFEBEEF0), surface = Color(0xFFF7F8FA), foreground = Color(0xFF0B2E51),
    work = Color(0xFF254762), workText = Color.White,
    free = Color(0xFFE0BA54), freeText = Color(0xFF0B2E51),
    accent = Color(0xFFA72C3B), onAccent = Color.White, outside = Color(0xFFDCE0E4),
    extraStates = listOf(
        StateColors(Color(0xFF5E4592), Color.White),
        StateColors(Color(0xFF1C6A63), Color.White),
        StateColors(Color(0xFFEB9C80), Color(0xFF0B2E51)),
        StateColors(Color(0xFFBFD9AE), Color(0xFF0B2E51))
    ),
    selection = Color(0xFFE0BA54)
)

private val CreamGoldTheme = ThemeDefinition(LightColorScheme, LightCalendarAppearance)
private val CharcoalGoldTheme = ThemeDefinition(DarkColorScheme, DarkCalendarAppearance)

private val OledBlackTheme = ThemeDefinition(
    colors = DarkColorScheme.copy(
        primary = Color(0xFF82B1FF), onPrimary = Color.Black,
        primaryContainer = Color(0xFF2364CF), onPrimaryContainer = Color.White,
        secondary = Color(0xFF82B1FF), onSecondary = Color.Black,
        secondaryContainer = Color(0xFF171717), onSecondaryContainer = Color.White,
        tertiary = Color(0xFF67D994), onTertiary = Color.Black,
        tertiaryContainer = Color.Black, onTertiaryContainer = Color(0xFF67D994),
        error = Color(0xFFFF8FA6), onError = Color.Black,
        errorContainer = Color.Black, onErrorContainer = Color(0xFFFF8FA6),
        background = Color.Black, onBackground = Color(0xFFF5F5F5),
        surface = Color.Black, onSurface = Color(0xFFF5F5F5),
        surfaceVariant = Color(0xFF171717), onSurfaceVariant = Color(0xFFA0A0A0),
        surfaceDim = Color.Black, surfaceBright = Color(0xFF222222),
        surfaceContainerLowest = Color.Black, surfaceContainerLow = Color.Black,
        surfaceContainer = Color.Black, surfaceContainerHigh = Color(0xFF121212),
        surfaceContainerHighest = Color(0xFF202020), surfaceTint = Color.Transparent,
        inverseSurface = Color(0xFFF5F5F5), inverseOnSurface = Color.Black,
        inversePrimary = Color(0xFF2364CF),
        outline = Color(0xFF858585), outlineVariant = Color(0xFF303030)
    ),
    calendar = CalendarAppearance(
        isDark = true,
        work = Color.Black, free = Color.Black,
        workText = Color(0xFFF5F5F5), freeText = Color(0xFF82B1FF),
        outsideMonth = Color.Black, outsideMonthText = Color(0xFF858585),
        selection = Color(0xFF2364CF), selectionOnFree = Color(0xFF2364CF),
        holiday = Color(0xFFFF8FA6), pay = Color(0xFF67D994),
        add = Color.Black, onAdd = Color(0xFF82B1FF), flatSurfaces = true,
        note = Color(0xFFB79CF0), onNote = Color(0xFF1A1A1A),
        guardNight = Color(0xFF8EB8FF),
        // Fondo negro en todas las celdas: cada estado es el color de su número.
        extraStates = listOf(
            StateColors(Color.Black, Color(0xFFC9A7FF)),
            StateColors(Color.Black, Color(0xFF4DD6C8)),
            StateColors(Color.Black, Color(0xFFFFB65C)),
            StateColors(Color.Black, Color(0xFFB8E08F))
        )
    )
)

internal fun themeDefinition(theme: ThemeMode): ThemeDefinition = when (theme) {
    ThemeMode.NAVY_GOLD -> NavyGoldTheme
    ThemeMode.NAVAL_WHITE -> NavalWhiteTheme
    ThemeMode.PEARL_GOLD -> PearlGoldTheme
    ThemeMode.LIGHT -> CreamGoldTheme
    ThemeMode.DARK -> CharcoalGoldTheme
    ThemeMode.OLED_BLACK -> OledBlackTheme
}
