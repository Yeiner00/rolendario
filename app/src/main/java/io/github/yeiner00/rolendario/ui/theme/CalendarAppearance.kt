package io.github.yeiner00.rolendario.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp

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
    val flatSurfaces: Boolean = false,
    /** Notas y recordatorios: punto, etiqueta y leyenda. */
    val note: Color = Color(0xFF9F72E5),
    val onNote: Color = Color(0xFF1A1A1A),
    /** Guardia de oficial: triángulo naranja de día, índigo de noche. */
    val guardDay: Color = Color(0xFFFF8A3D),
    val guardNight: Color = Color(0xFF2563C9)
)

val LightCalendarAppearance = CalendarAppearance(
    isDark = false,
    work = Color(0xFF70502B),
    free = Color(0xFFF2BF5B),
    workText = Color(0xFFFFFCF5),
    freeText = Color(0xFF14110A),
    outsideMonth = Color(0xFFDCD2C2),
    outsideMonthText = Color(0xFF756F64),
    selection = Color(0xFFF6C75F),
    selectionOnFree = Color(0xFF916521),
    holiday = Color(0xFFFF7393),
    pay = Color(0xFF23AA63),
    add = Color(0xFFF2C46B),
    onAdd = Color(0xFF4B2E08),
    note = Color(0xFF7E57C2),
    onNote = Color.White
)

val DarkCalendarAppearance = CalendarAppearance(
    isDark = true,
    work = Color(ShiftPalette.WorkBgArgb),
    free = Color(ShiftPalette.FreeBgArgb),
    workText = Color(ShiftPalette.WorkTextArgb),
    freeText = Color(ShiftPalette.FreeTextArgb),
    outsideMonth = Color(0xFF1A1B17),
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

@Immutable
internal data class HolidayCardColors(val container: Color, val content: Color, val icon: Color)

/**
 * Tarjeta de feriado con el color propio del calendario: el rojo de error queda
 * para errores. El ícono se oscurece o aclara hasta contrastar 3:1 con la tarjeta.
 */
internal fun CalendarAppearance.holidayCardColors(surface: Color, onSurface: Color): HolidayCardColors =
    noticeCardColors(holiday, surface, onSurface)

/** Tarjeta de pago con el mismo verde que marca la quincena en la celda, no el tertiary de Material. */
internal fun CalendarAppearance.payCardColors(surface: Color, onSurface: Color): HolidayCardColors =
    noticeCardColors(pay, surface, onSurface)

private fun CalendarAppearance.noticeCardColors(accent: Color, surface: Color, onSurface: Color): HolidayCardColors {
    if (flatSurfaces) return HolidayCardColors(surface, onSurface, accent)
    val container = androidx.compose.ui.graphics.lerp(surface, accent, if (isDark) 0.22f else 0.16f)
    var icon = accent
    var step = 0
    while (ShiftPalette.contrastRatio(icon.toArgb(), container.toArgb()) < 3.0 && step < 10) {
        step++
        icon = androidx.compose.ui.graphics.lerp(accent, onSurface, step / 10f)
    }
    return HolidayCardColors(container, onSurface, icon)
}

/** Fondo de diálogos y menús: mismo tono que los días de otro mes y el panel de detalles. */
@androidx.compose.runtime.Composable
@androidx.compose.runtime.ReadOnlyComposable
internal fun popupContainerColor(): Color = LocalCalendarAppearance.current.outsideMonth

/**
 * Contorno de diálogos y menús en temas oscuros: ahí la sombra no se ve y el fondo del
 * menú se funde con lo de atrás (negro sobre negro en OLED). En temas claros basta la sombra.
 */
@androidx.compose.runtime.Composable
@androidx.compose.runtime.ReadOnlyComposable
internal fun popupBorder(): BorderStroke? {
    val appearance = LocalCalendarAppearance.current
    return if (appearance.isDark || appearance.flatSurfaces)
        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant) else null
}

/** Para los diálogos de Material que no reciben borde: lo dibuja con la forma del diálogo. */
internal fun Modifier.popupBorder(stroke: BorderStroke?, shape: Shape): Modifier =
    if (stroke == null) this else border(stroke, shape)
