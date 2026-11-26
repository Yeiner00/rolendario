package io.github.yeiner00.rolendario.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.yeiner00.rolendario.R
import io.github.yeiner00.rolendario.ui.calendar.CENTER_PAGE
import io.github.yeiner00.rolendario.ui.calendar.monthForPage
import io.github.yeiner00.rolendario.ui.calendar.pagesBetween
import java.time.LocalDate
import java.time.Month
import java.time.YearMonth
import java.time.format.TextStyle
import kotlin.math.roundToInt
import androidx.compose.ui.text.TextStyle as ComposeTextStyle

private data class HeaderTextMetrics(val scale: Float, val monthWidth: Float, val yearWidth: Float)

@Composable
internal fun CalendarDateHeader(
    pagerState: PagerState,
    anchorMonth: YearMonth,
    today: LocalDate,
    onSelectMonth: () -> Unit,
    onToday: () -> Unit,
    modifier: Modifier = Modifier
) {
    val monthStyle = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp, lineHeight = 26.sp)
    val todayStyle = monthStyle.copy(fontSize = 17.sp, lineHeight = 23.sp)
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val yearText by remember(pagerState, anchorMonth) {
        derivedStateOf { monthForPage(anchorMonth, pagerState.currentPage).year.toString() }
    }
    val showToday by remember(pagerState, anchorMonth, today) {
        val todayPage = CENTER_PAGE + pagesBetween(anchorMonth, YearMonth.from(today))
        // El mismo umbral al salir y regresar: el mes predominante del pager.
        // Exigir offset cero al volver retrasaba el cambio hasta terminar el snap.
        derivedStateOf {
            pagerState.currentPage != todayPage
        }
    }
    val monthNames = remember(Unit) {
        Month.entries.map { it.getDisplayName(TextStyle.FULL, localeCR).replaceFirstChar { char -> char.titlecase() } }
    }

    BoxWithConstraints(modifier.fillMaxWidth()) {
        // Reservar el mes más ancho mantiene fijo el año, también durante el gesto. En ventanas estrechas,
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
                PagerMonthTitle(pagerState, anchorMonth, monthNames, monthWidth, dateStyle)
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
                if (showToday) {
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

@Composable
private fun PagerMonthTitle(
    pagerState: PagerState,
    anchorMonth: YearMonth,
    monthNames: List<String>,
    monthWidth: Dp,
    style: ComposeTextStyle
) {
    val currentPage = pagerState.currentPage
    val pages = (currentPage - 1..currentPage + 1).filter { it in 0 until pagerState.pageCount }
    Layout(
        modifier = Modifier.width(monthWidth).clipToBounds()
            .testTag("header_date_viewport"),
        content = {
            for (page in pages) key(page) {
                val month = remember(anchorMonth, page) { monthForPage(anchorMonth, page) }
                // Solo el mes más cercano se anuncia; los vecinos son visuales.
                Box(
                    modifier = if (page == currentPage) Modifier.testTag("header_date")
                        else Modifier.clearAndSetSemantics { },
                    contentAlignment = Alignment.CenterStart
                ) {
                    Text(monthNames[month.monthValue - 1], style = style, maxLines = 1,
                        overflow = TextOverflow.Clip,
                        modifier = if (page == currentPage) Modifier.testTag("header_month") else Modifier)
                }
            }
        }
    ) { measurables, constraints ->
        val labels = measurables.map { it.measure(constraints.copy(minHeight = 0)) }
        val height = labels.maxOf { it.height }
        layout(constraints.maxWidth, height) {
            // El mismo progreso del grid, sin otra animación ni esperar al VM.
            // Leer el offset en placement evita recomponer por cada píxel.
            val page = pagerState.currentPage
            val offset = pagerState.currentPageOffsetFraction
            labels.forEachIndexed { index, label ->
                val x = ((pages[index] - page - offset) * constraints.maxWidth).roundToInt()
                label.placeRelative(x, (height - label.height) / 2)
            }
        }
    }
}
