package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.entity.ShiftConfig
import com.example.ui.theme.ShiftPalette
import com.example.utils.PayDayConfig
import java.time.YearMonth

@Composable
fun CalendarColorLegend(config: ShiftConfig, modifier: Modifier = Modifier, month: YearMonth = YearMonth.now()) {
    val workColor = remember(ShiftPalette.WorkBgArgb) { Color(ShiftPalette.WorkBgArgb) }
    val freeColor = remember(ShiftPalette.FreeBgArgb) { Color(ShiftPalette.FreeBgArgb) }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp, horizontal = 12.dp)
            .background(MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(6.dp))
            .padding(8.dp),
        horizontalArrangement = Arrangement.SpaceAround,
        verticalAlignment = Alignment.CenterVertically
    ) {
        LegendItem(name = config.workLabel, color = workColor)
        LegendItem(name = config.freeLabel, color = freeColor)
        LegendItem(name = "Feriado", color = MaterialTheme.colorScheme.error, ring = false)
        if (month.year == PayDayConfig.PAY_YEAR) {
            LegendItem(name = "Pago ${PayDayConfig.PAY_YEAR}", color = Color(0xFF2E9E57))
        } else {
            Text(
                text = "Pagos: sin datos",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.semantics {
                    contentDescription = "Sin datos de pagos para ${month.year}; disponibles solo para ${PayDayConfig.PAY_YEAR}"
                }
            )
        }
    }
}

@Composable
fun LegendItem(name: String, color: Color, ring: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(color)
                .then(if (ring) Modifier.border(1.dp, MaterialTheme.colorScheme.onSurface, RoundedCornerShape(2.dp)) else Modifier)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(text = name, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
    }
}
