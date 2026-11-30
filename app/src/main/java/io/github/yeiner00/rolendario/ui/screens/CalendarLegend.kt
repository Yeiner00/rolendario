package io.github.yeiner00.rolendario.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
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
import io.github.yeiner00.rolendario.ui.theme.Radius
import io.github.yeiner00.rolendario.ui.theme.Spacing
import io.github.yeiner00.rolendario.ui.theme.ShiftPalette
import io.github.yeiner00.rolendario.ui.theme.shiftLegendColor
import io.github.yeiner00.rolendario.utils.CRHolidayConfig
import io.github.yeiner00.rolendario.utils.PayDayConfig
import java.time.YearMonth

@Composable
fun CalendarColorLegend(
    config: ShiftConfig,
    modifier: Modifier = Modifier,
    month: YearMonth = YearMonth.now(),
    showPayDates: Boolean = true,
    hasNotes: Boolean = false
) {
    val appearance = LocalCalendarAppearance.current
    // Los días vecinos visibles también muestran sus feriados: la leyenda los explica.
    val hasHolidays = remember(month) {
        visibleGridDates(month).any { CRHolidayConfig.getHolidayForDate(it) != null }
    }
    // Solo se muestran las entradas con datos; el grupo queda centrado y
    // envuelve en otra línea si las etiquetas personalizadas no caben.
    FlowRow(
        modifier = modifier
            .fillMaxWidth()
            // Sin barra de color: las etiquetas quedan sobre el fondo de la pantalla.
            // Mismo aire arriba y abajo: 2dp de la celda + 6dp = 8dp hacia el
            // calendario; 4dp de separación + 4dp del panel = 8dp hacia el panel.
            .padding(start = Spacing.gutter, end = Spacing.gutter, top = 6.dp)
            .testTag("calendar_legend"),
        horizontalArrangement = Arrangement.spacedBy(Spacing.l, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        itemVerticalAlignment = Alignment.CenterVertically
    ) {
        LegendItem(name = config.workLabel, color = appearance.shiftLegendColor(isWork = true))
        LegendItem(name = config.freeLabel, color = appearance.shiftLegendColor(isWork = false))
        if (hasHolidays) LegendItem(name = "Feriado", color = appearance.holiday)
        if (showPayDates && PayDayConfig.hasPayDates(month.year)) {
            LegendItem(name = "Pago", color = appearance.pay)
        }
        if (hasNotes) LegendItem(name = "Nota", color = appearance.note)
    }
}

@Composable
fun LegendItem(name: String, color: Color, modifier: Modifier = Modifier) {
    val background = MaterialTheme.colorScheme.background
    val outline = MaterialTheme.colorScheme.outline
    // Una muestra que se confunde con el fondo de la pantalla recibe contorno.
    val needsOutline = remember(color, background) {
        ShiftPalette.contrastRatio(color.toArgb(), background.toArgb()) < 3.0
    }
    val shape = Radius.swatch
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .background(color, shape)
                .then(if (needsOutline) Modifier.border(1.dp, outline, shape) else Modifier)
        )
        Spacer(modifier = Modifier.width(Spacing.xs))
        Text(text = name, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onBackground)
    }
}
