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
    /** Fondo de la tarjeta del día; null usa la superficie del tema. */
    val dayCard: Color? = null,
    /** Notas y recordatorios: punto, etiqueta y leyenda. */
    val note: Color = Color(0xFF9F72E5),
    val onNote: Color = Color(0xFF1A1A1A),
    /** Guardia de oficial: triángulo naranja de día, índigo de noche. */
    val guardDay: Color = Color(0xFFFF8A3D),
    val guardNight: Color = Color(0xFF2563C9),
    /**
     * Colores 2..5 de la paleta de estados (0 es trabajo y 1 libre). Con superficies uniformes
     * el fondo es el de la celda y el estado se reconoce por el color del número.
     */
    val extraStates: List<StateColors> = DefaultExtraStates
)

/** Fondo y número de un estado del rol en la celda. */
@Immutable
data class StateColors(val background: Color, val text: Color)

/** Violeta, verde azulado, coral y salvia: la misma familia en todos los temas. */
private val DefaultExtraStates = listOf(
    StateColors(Color(0xFF4E3F75), Color(0xFFF4EEDF)),
    StateColors(Color(0xFF24605B), Color(0xFFF4EEDF)),
    StateColors(Color(0xFFD9785C), Color(0xFF17150E)),
    StateColors(Color(0xFFA3C28E), Color(0xFF17150E))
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
    onNote = Color.White,
    extraStates = listOf(
        StateColors(Color(0xFF6A4C93), Color(0xFFFFFCF5)),
        StateColors(Color(0xFF2E6E66), Color(0xFFFFFCF5)),
        StateColors(Color(0xFFEE9A7C), Color(0xFF14110A)),
        StateColors(Color(0xFFBED79F), Color(0xFF14110A))
    )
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
    stateLegendColor(if (isWork) WORK_COLOR else FREE_COLOR)

/** Índices fijos de la paleta de estados: trabajo y libre son los colores de siempre del tema. */
internal const val WORK_COLOR = 0
internal const val FREE_COLOR = 1

/** Color de un estado de la paleta (0 trabajo, 1 libre, 2..5 adicionales); fuera de rango, el de su tipo. */
internal fun CalendarAppearance.stateColors(index: Int, isWork: Boolean = index != FREE_COLOR): StateColors = when (index) {
    WORK_COLOR -> StateColors(work, workText)
    FREE_COLOR -> StateColors(free, freeText)
    else -> extraStates.getOrNull(index - 2) ?: stateColors(if (isWork) WORK_COLOR else FREE_COLOR)
}

/** Punto de la leyenda de un estado: su fondo, o su número en superficies uniformes. */
internal fun CalendarAppearance.stateLegendColor(index: Int, isWork: Boolean = index != FREE_COLOR): Color =
    stateColors(index, isWork).let { if (flatSurfaces) it.text else it.background }

/**
 * Círculo de selección y aro de hoy sobre un estado. Trabajo y libre conservan los suyos;
 * los adicionales toman el de los dos que más contraste con su fondo.
 */
internal fun CalendarAppearance.stateSelection(index: Int, isWork: Boolean = index != FREE_COLOR): Color = when (index) {
    WORK_COLOR -> selection
    FREE_COLOR -> selectionOnFree
    else -> {
        val state = stateColors(index, isWork)
        val background = state.background.toArgb()
        val best = listOf(selection, selectionOnFree).maxBy { ShiftPalette.contrastRatio(it.toArgb(), background) }
        // Si ninguno llega a 3:1, el círculo toma el color del número (y el número, el del fondo).
        if (ShiftPalette.contrastRatio(best.toArgb(), background) >= 3.0) best else state.text
    }
}

/** Contorno del bloque seleccionado: el del período contrario, salvo que se confunda con el estado. */
internal fun CalendarAppearance.stateMarkers(index: Int, isWork: Boolean): ShiftMarkerColors {
    val opposite = oppositeShiftColors(isWork)
    // Trabajo y libre con su color de siempre conservan el contorno que ya tenían.
    if (flatSurfaces || index == (if (isWork) WORK_COLOR else FREE_COLOR)) return opposite
    val state = stateColors(index, isWork)
    return if (ShiftPalette.contrastRatio(opposite.background.toArgb(), state.background.toArgb()) >= 3.0) opposite
    else opposite.copy(background = state.text)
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
