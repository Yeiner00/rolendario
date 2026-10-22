package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import java.time.LocalDate
import java.time.Month
import java.time.YearMonth
import java.time.format.TextStyle

private data class HeaderTextMetrics(val scale: Float, val monthWidth: Float, val yearWidth: Float)

@Composable
internal fun CalendarDateHeader(
    currentMonth: YearMonth,
    today: LocalDate,
    onSelectMonth: () -> Unit,
    onToday: () -> Unit,
    modifier: Modifier = Modifier
) {
    val monthStyle = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp, lineHeight = 26.sp)
    val todayStyle = monthStyle.copy(fontSize = 17.sp, lineHeight = 23.sp)
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val yearText = currentMonth.year.toString()
    val monthText = currentMonth.month.getDisplayName(TextStyle.FULL, localeCR).replaceFirstChar { it.titlecase() }
    val monthNames = remember(Unit) {
        Month.entries.map { it.getDisplayName(TextStyle.FULL, localeCR).replaceFirstChar { char -> char.titlecase() } }
    }

    BoxWithConstraints(modifier.fillMaxWidth()) {
        // Reservar el mes más ancho mantiene fijo el año. En ventanas estrechas,
        // ajustar las tres etiquetas para conservar los textos completos y el toque.
        // Relleno, separaciones, flecha y holgura de las dos etiquetas.
        val metrics = remember(textMeasurer, monthStyle, todayStyle, monthNames, yearText, density, maxWidth) {
            val fixedSelectorWidth = with(density) { (16.dp + 10.dp + 24.dp + 10.dp).toPx() }
            val availableWidth = with(density) { (maxWidth - 2.dp).toPx() }
            val minimumTodayWidth = with(density) { 48.dp.toPx() }
            val todayPadding = with(density) { 8.dp.toPx() }
            fun measure(scale: Float): Triple<Float, Float, Float> {
                val date = monthStyle.copy(fontSize = monthStyle.fontSize * scale, lineHeight = monthStyle.lineHeight * scale)
                val action = todayStyle.copy(fontSize = todayStyle.fontSize * scale, lineHeight = todayStyle.lineHeight * scale)
                return Triple(
                    monthNames.maxOf { textMeasurer.measure(it, style = date, maxLines = 1).multiParagraph.maxIntrinsicWidth },
                    textMeasurer.measure(yearText, style = date, maxLines = 1).multiParagraph.maxIntrinsicWidth,
                    textMeasurer.measure("HOY", style = action, maxLines = 1).multiParagraph.maxIntrinsicWidth
                )
            }
            var scale = 1f
            var widths = measure(scale)
            // Volver a medir el tamaño final: con fuente ampliada, sp no escala linealmente.
            for (attempt in 0 until 6) {
                val todayWidth = maxOf(minimumTodayWidth, widths.third + todayPadding)
                val textBudget = availableWidth - fixedSelectorWidth - todayWidth
                if (widths.first + widths.second <= textBudget) break
                scale = (scale * textBudget / (widths.first + widths.second) * 0.99f).coerceAtLeast(0.1f)
                widths = measure(scale)
            }
            HeaderTextMetrics(scale, widths.first, widths.second)
        }
        val dateStyle = monthStyle.copy(fontSize = monthStyle.fontSize * metrics.scale, lineHeight = monthStyle.lineHeight * metrics.scale)
        val actionStyle = todayStyle.copy(fontSize = todayStyle.fontSize * metrics.scale, lineHeight = todayStyle.lineHeight * metrics.scale)
        val monthWidth = with(density) { metrics.monthWidth.toDp() } + 8.dp
        val yearWidth = with(density) { metrics.yearWidth.toDp() } + 2.dp

        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Row(
                modifier = Modifier
                    .testTag("month_year_selector")
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(role = Role.Button, onClickLabel = "Cambiar mes y año", onClick = onSelectMonth)
                    .heightIn(min = 48.dp)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
                    .semantics { contentDescription = "Seleccionar mes y año actual" },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.width(monthWidth), contentAlignment = Alignment.CenterStart) {
                    Text(monthText, style = dateStyle, maxLines = 1, overflow = TextOverflow.Clip,
                        modifier = Modifier.testTag("header_month"))
                }
                Spacer(Modifier.width(6.dp))
                Box(Modifier.width(yearWidth), contentAlignment = Alignment.CenterStart) {
                    Text(yearText, style = dateStyle, maxLines = 1, overflow = TextOverflow.Clip,
                        modifier = Modifier.testTag("header_year"))
                }
                Spacer(Modifier.width(4.dp))
                Icon(painterResource(R.drawable.symbol_arrow_drop_down), contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
            }
            // El hueco permanece al ocultar HOY; no hay fades que compitan con el pager.
            Box(Modifier.weight(1f).heightIn(min = 48.dp), contentAlignment = Alignment.Center) {
                if (currentMonth != YearMonth.from(today)) {
                    TextButton(
                        onClick = onToday,
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("today_button")
                            .semantics { contentDescription = "Volver al día de hoy" },
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                    ) {
                        Text("HOY", style = actionStyle, maxLines = 1, overflow = TextOverflow.Clip)
                    }
                }
            }
        }
    }
}
