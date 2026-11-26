package io.github.yeiner00.rolendario.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.yeiner00.rolendario.data.entity.ShiftConfig
import io.github.yeiner00.rolendario.ui.theme.LocalCalendarAppearance
import io.github.yeiner00.rolendario.ui.theme.shiftLegendColor
import io.github.yeiner00.rolendario.utils.PayDayConfig
import java.time.YearMonth

@Composable
fun CalendarColorLegend(
    config: ShiftConfig,
    modifier: Modifier = Modifier,
    month: YearMonth = YearMonth.now(),
    showPayDates: Boolean = true
) {
    val appearance = LocalCalendarAppearance.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp, horizontal = 12.dp)
            .background(MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(6.dp))
            .padding(8.dp),
        horizontalArrangement = Arrangement.SpaceAround,
        verticalAlignment = Alignment.CenterVertically
    ) {
        LegendItem(name = config.workLabel, color = appearance.shiftLegendColor(isWork = true))
        LegendItem(name = config.freeLabel, color = appearance.shiftLegendColor(isWork = false))
        LegendItem(name = "Feriado", color = appearance.holiday)
        // Reservar el mismo espacio evita desplazar las otras etiquetas entre años.
        LegendItem(
            name = "Pago",
            color = appearance.pay,
            modifier = if (showPayDates && PayDayConfig.hasPayDates(month.year)) {
                Modifier
            } else {
                Modifier.alpha(0f).clearAndSetSemantics {}
            }
        )
    }
}

@Composable
fun LegendItem(name: String, color: Color, modifier: Modifier = Modifier) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(color)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(text = name, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
    }
}
