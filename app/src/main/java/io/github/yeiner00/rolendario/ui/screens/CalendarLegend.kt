package io.github.yeiner00.rolendario.ui.screens

import androidx.compose.ui.res.stringResource
import io.github.yeiner00.rolendario.R
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Shape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import io.github.yeiner00.rolendario.data.entity.ShiftConfig
import io.github.yeiner00.rolendario.ui.theme.LocalCalendarAppearance
import io.github.yeiner00.rolendario.ui.theme.Spacing
import io.github.yeiner00.rolendario.ui.theme.ShiftPalette
import io.github.yeiner00.rolendario.ui.theme.stateLegendColor
import java.time.YearMonth

@Composable
fun CalendarColorLegend(
    config: ShiftConfig,
    modifier: Modifier = Modifier,
    month: YearMonth = YearMonth.now(),
    showPayDates: Boolean = true
) {
    val appearance = LocalCalendarAppearance.current
    val barColor = MaterialTheme.colorScheme.background
    // Los días vecinos visibles también muestran sus feriados: la leyenda los explica.
    val holidays = LocalHolidays.current
    val hasHolidays = remember(month, holidays) {
        visibleGridDates(month).any { holidays.nameOn(it) != null }
    }
    // Solo entradas que se conocen al instante (rol, feriados y pagos del mes): la barra no cambia
    // de alto cuando llegan las notas. Las marcas se explican en el día, la Bitácora y Marcas.
    // Cabe en una línea; envuelve en otra solo con nombres largos, texto grande o cambio de rol.
    FlowRow(
        modifier = modifier
            .fillMaxWidth()
            // Mismo aire arriba y abajo: 2dp de la celda + 6dp = 8dp hacia el
            // calendario; 4dp de separación + 4dp del panel = 8dp hacia el panel.
            .padding(start = Spacing.gutter, end = Spacing.gutter, top = 6.dp)
            .padding(Spacing.s)
            .testTag("calendar_legend"),
        horizontalArrangement = Arrangement.spacedBy(Spacing.m, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        itemVerticalAlignment = Alignment.CenterVertically
    ) {
        // Estados del rol vigente en el mes (y del anterior si el mes cruza un cambio).
        val states = remember(month, config) { legendStates(month, config) }
        states.forEach { state ->
            LegendItem(name = state.name, color = appearance.stateLegendColor(state.colorIndex, state.isWork), against = barColor, shape = RoundedCornerShape(3.dp))
        }
        if (hasHolidays) LegendItem(name = stringResource(R.string.legend_holiday), color = appearance.holiday, against = barColor, diamond = true)
        if (showPayDates && LocalPays.current.hasAnyIn(month)) {
            LegendItem(name = stringResource(R.string.legend_pay), color = appearance.pay, against = barColor)
        }
    }
}

/** Punto de color y nombre en gris; el punto recibe aro si se confunde con [against]. */
@Composable
fun LegendItem(
    name: String,
    color: Color,
    modifier: Modifier = Modifier,
    against: Color = MaterialTheme.colorScheme.background,
    shape: Shape = CircleShape,
    diamond: Boolean = false
) {
    val marker = if (diamond) RoundedCornerShape(1.5.dp) else shape
    val outline = MaterialTheme.colorScheme.outline
    val needsOutline = remember(color, against) {
        ShiftPalette.contrastRatio(color.toArgb(), against.toArgb()) < 3.0
    }
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(if (diamond) 8.dp else 10.dp)
                .then(if (diamond) Modifier.rotate(45f) else Modifier)
                .background(color, marker)
                .then(if (needsOutline) Modifier.border(1.dp, outline, marker) else Modifier)
        )
        Spacer(modifier = Modifier.width(Spacing.xs))
        // Mismo tamaño (11sp) que los días de la semana sobre el calendario.
        Text(text = name, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
