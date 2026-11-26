package io.github.yeiner00.rolendario.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb

@Immutable
data class CalendarAppearance(
    val isDark: Boolean,
    val work: Color,
    val free: Color,
    val workText: Color,
    val freeText: Color,
    val outsideMonth: Color,
    val outsideMonthText: Color,
    val selection: Color,
    val selectionOnFree: Color,
    val holiday: Color,
    val pay: Color,
    val add: Color,
    val onAdd: Color,
    val flatSurfaces: Boolean = false
)

val LightCalendarAppearance = CalendarAppearance(
    isDark = false,
    work = Color(0xFF70502B),
    free = Color(0xFFF2BF5B),
    workText = Color(0xFFFFFCF5),
    freeText = Color(0xFF14110A),
    outsideMonth = Color(0xFFDCD2C2),
    outsideMonthText = Color(0xFF938F86),
    selection = Color(0xFFF6C75F),
    selectionOnFree = Color(0xFF916521),
    holiday = Color(0xFFFF7393),
    pay = Color(0xFF23AA63),
    add = Color(0xFFF2C46B),
    onAdd = Color(0xFF4B2E08)
)

val DarkCalendarAppearance = CalendarAppearance(
    isDark = true,
    work = Color(ShiftPalette.WorkBgArgb),
    free = Color(ShiftPalette.FreeBgArgb),
    workText = Color(ShiftPalette.WorkTextArgb),
    freeText = Color(ShiftPalette.FreeTextArgb),
    outsideMonth = Color(0xFF2B2C27),
    outsideMonthText = Color(0xFF939185),
    selection = Color(0xFFD2AB61),
    selectionOnFree = Color(0xFF74571D),
    holiday = Color(0xFFFF7393),
    pay = Color(0xFF23AA63),
    add = Color(0xFFD2AB61),
    onAdd = Color(0xFF17150E)
)

val LocalCalendarAppearance = staticCompositionLocalOf { themeDefinition(ThemeMode.DEFAULT).calendar }

@Immutable
internal data class ShiftMarkerColors(
    val background: Color,
    val outsideMonthOutline: Color
)

/** Contorno del período contrario, con alternativa legible sobre el gris fuera del mes. */
internal fun CalendarAppearance.oppositeShiftColors(isWork: Boolean): ShiftMarkerColors {
    if (flatSurfaces) {
        val oppositeText = if (isWork) freeText else workText
        return ShiftMarkerColors(oppositeText, oppositeText)
    }
    val oppositeBackground = if (isWork) free else work
    // Fuera del mes el fondo es gris: el color contrario puede dejar de contrastar.
    val outsideOutline = if (
        ShiftPalette.contrastRatio(outsideMonth.toArgb(), oppositeBackground.toArgb()) >= 3.0
    ) oppositeBackground else if (isWork) work else free
    return ShiftMarkerColors(oppositeBackground, outsideOutline)
}

/** En superficies uniformes, el turno se reconoce por el número, no por su fondo. */
internal fun CalendarAppearance.shiftLegendColor(isWork: Boolean): Color =
    if (flatSurfaces) {
        if (isWork) workText else freeText
    } else {
        if (isWork) work else free
    }
