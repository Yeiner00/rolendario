package io.github.yeiner00.rolendario.ui.screens

import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.PagerState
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.shape.CircleShape
import io.github.yeiner00.rolendario.ui.theme.Inter
import io.github.yeiner00.rolendario.R
import io.github.yeiner00.rolendario.ui.calendar.CENTER_PAGE
import io.github.yeiner00.rolendario.ui.calendar.monthForPage
import io.github.yeiner00.rolendario.ui.calendar.pagesBetween
import io.github.yeiner00.rolendario.ui.theme.Radius
import java.time.LocalDate
import java.time.Month
import java.time.YearMonth
import java.time.format.TextStyle
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sign
import androidx.compose.ui.text.TextStyle as ComposeTextStyle

private class HeaderTextMetrics(val scale: Float, val monthWidths: IntArray, val yearWidth: Float)

// Relleno del selector, separación mes-año, separación año-flecha y flecha.
private val SelectorPadding = 4.dp
private val MonthYearGap = 6.dp
private val YearArrowGap = 4.dp
private val ArrowSize = 18.dp
// Píldora de HOY: relleno lateral, icono y separación.
private val TodayPadding = 10.dp
private val TodayIconSize = 16.dp
private val TodayIconGap = 4.dp

@Composable
internal fun CalendarDateHeader(
    pagerState: PagerState,
    anchorMonth: YearMonth,
    onSelectMonth: () -> Unit,
    modifier: Modifier = Modifier
) {
    val monthStyle = MaterialTheme.typography.titleLarge.copy(fontSize = 24.sp, letterSpacing = (-0.9).sp)
    // Los doce meses y el año a escala normal y ajustada, incluso al cruzar de año.
    val textMeasurer = rememberTextMeasurer(cacheSize = 32)
    val density = LocalDensity.current
    fun yearStyle(style: ComposeTextStyle) = style.copy(
        fontWeight = FontWeight.Normal, fontSize = style.fontSize * .82f, letterSpacing = (-.6).sp)
    val yearText by remember(pagerState, anchorMonth) {
        derivedStateOf { monthForPage(anchorMonth, pagerState.currentPage).year.toString() }
    }
    val locale = appLocale
    val monthNames = remember(locale) {
        Month.entries.map { it.getDisplayName(TextStyle.FULL, locale).replaceFirstChar { char -> char.titlecase(locale) } }
    }

    val selectMonthDescription = stringResource(R.string.a11y_select_month)
    BoxWithConstraints(modifier.fillMaxWidth()) {
        // La escala se calcula con el mes más ancho: ningún mes se recorta ni cambia
        // de tamaño al deslizar. El ancho real de cada mes deja el año junto a él.
        val metrics = remember(textMeasurer, monthStyle, monthNames, yearText, density, maxWidth) {
            val fixedSelectorWidth = with(density) { (SelectorPadding * 2 + MonthYearGap + YearArrowGap + ArrowSize).toPx() }
            // TopAppBar puede dar al título unos dp más de los que deja libres antes
            // de las acciones; el margen evita que el selector toque HOY.
            val availableWidth = with(density) { (maxWidth - 8.dp).toPx() }
            fun style(scale: Float) = monthStyle.copy(fontSize = monthStyle.fontSize * scale, lineHeight = monthStyle.lineHeight * scale)
            fun widths(scale: Float): Pair<List<Float>, Float> = Pair(
                monthNames.map { textMeasurer.measure(it, style = style(scale), maxLines = 1).multiParagraph.maxIntrinsicWidth },
                textMeasurer.measure(yearText, style = yearStyle(style(scale)), maxLines = 1).multiParagraph.maxIntrinsicWidth
            )
            var scale = 1f
            var measured = widths(scale)
            // Volver a medir el tamaño final: con fuente ampliada, sp no escala linealmente.
            for (attempt in 0 until 6) {
                val textBudget = availableWidth - fixedSelectorWidth
                val needed = measured.first.max() + measured.second
                if (needed <= textBudget) break
                scale = (scale * textBudget / needed * 0.99f).coerceAtLeast(0.1f)
                measured = widths(scale)
            }
            HeaderTextMetrics(scale, measured.first.map { ceil(it).toInt() }.toIntArray(), measured.second)
        }
        val dateStyle = monthStyle.copy(fontSize = monthStyle.fontSize * metrics.scale, lineHeight = monthStyle.lineHeight * metrics.scale)
        val yearWidth = with(density) { metrics.yearWidth.toDp() } + 2.dp

        Row(
            modifier = Modifier
                .testTag("month_year_selector")
                .clip(Radius.control)
                .clickable(role = Role.Button, onClickLabel = stringResource(R.string.a11y_change_month), onClick = onSelectMonth)
                .heightIn(min = 48.dp)
                .padding(horizontal = SelectorPadding)
                .semantics { contentDescription = selectMonthDescription },
            verticalAlignment = Alignment.CenterVertically
        ) {
            PagerMonthTitle(pagerState, anchorMonth, monthNames, metrics.monthWidths, dateStyle)
            Spacer(Modifier.width(MonthYearGap))
            Box(Modifier.width(yearWidth), contentAlignment = Alignment.CenterStart) {
                Text(yearText, style = yearStyle(dateStyle), color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Clip,
                    modifier = Modifier.testTag("header_year"))
            }
            Spacer(Modifier.width(YearArrowGap))
            Icon(painterResource(R.drawable.symbol_arrow_drop_down), contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(ArrowSize))
        }
    }
}

/**
 * HOY junto al menú, solo fuera del mes actual. Su espacio queda reservado aunque esté
 * oculto: así el título conserva el mismo ancho disponible y no cambia de escala al aparecer.
 */
@Composable
internal fun TodayAction(
    pagerState: PagerState,
    anchorMonth: YearMonth,
    today: LocalDate,
    onToday: () -> Unit
) {
    val showToday by remember(pagerState, anchorMonth, today) {
        val todayPage = CENTER_PAGE + pagesBetween(anchorMonth, YearMonth.from(today))
        // El mismo umbral al salir y regresar: el mes predominante del pager.
        // Exigir offset cero al volver retrasaba el cambio hasta terminar el snap.
        derivedStateOf { pagerState.currentPage != todayPage }
    }
    val description = stringResource(R.string.a11y_back_to_today)
    val label = stringResource(R.string.today_button).lowercase(appLocale)
        .replaceFirstChar { it.titlecase(appLocale) }
    val style = MaterialTheme.typography.labelMedium.copy(fontFamily = Inter)
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val showIcon = density.fontScale <= 1.15f
    val slotWidth = remember(textMeasurer, style, density, label) {
        val text = textMeasurer.measure(label, style = style, maxLines = 1).multiParagraph.maxIntrinsicWidth
        val icon = if (showIcon) TodayIconSize + TodayIconGap else 0.dp
        maxOf(48.dp, with(density) { ceil(text).toDp() } + icon + TodayPadding * 2)
    }
    Box(Modifier.width(slotWidth).heightIn(min = 48.dp), contentAlignment = Alignment.Center) {
        if (showToday) Surface(
            onClick = onToday, shape = CircleShape, color = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.testTag("today_button").semantics { contentDescription = description }
        ) {
            Row(Modifier.heightIn(min = 36.dp).padding(horizontal = TodayPadding),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TodayIconGap)) {
                if (showIcon) Icon(painterResource(R.drawable.symbol_calendar_month), null, Modifier.size(TodayIconSize))
                Text(label, style = style, maxLines = 1)
            }
        }
    }
}

@Composable
private fun PagerMonthTitle(
    pagerState: PagerState,
    anchorMonth: YearMonth,
    monthNames: List<String>,
    monthWidths: IntArray,
    style: ComposeTextStyle
) {
    val currentPage = pagerState.currentPage
    val pages = (currentPage - 1..currentPage + 1).filter { it in 0 until pagerState.pageCount }
    Layout(
        modifier = Modifier.clipToBounds().testTag("header_date_viewport"),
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
        // El mismo progreso del grid, sin otra animación ni esperar al VM.
        // Leer el offset en medición evita recomponer por cada píxel: el ancho
        // pasa del mes actual al siguiente y el año lo acompaña sin saltos.
        val page = pagerState.currentPage
        val offset = pagerState.currentPageOffsetFraction
        fun widthOf(target: Int) = monthWidths[monthForPage(anchorMonth, target).monthValue - 1]
        val currentWidth = widthOf(page)
        val neighbor = (page + sign(offset).toInt()).coerceIn(0, pagerState.pageCount - 1)
        val neighborWidth = widthOf(neighbor)
        val width = (currentWidth + (neighborWidth - currentWidth) * abs(offset)).roundToInt()
            .coerceIn(constraints.minWidth, constraints.maxWidth)
        // Cada vecino se separa por el más ancho entre él y el mes actual. Con una
        // sola separación, el mes anterior más ancho (Septiembre junto a Octubre,
        // Diciembre junto a Enero) asomaba dentro del visor y se solapaba.
        fun spacing(target: Int) = max(currentWidth, widthOf(target))
        val origin = -offset * max(currentWidth, neighborWidth)
        val labels = measurables.mapIndexed { index, measurable ->
            measurable.measure(constraints.copy(minWidth = 0, minHeight = 0, maxWidth = minOf(widthOf(pages[index]), constraints.maxWidth)))
        }
        val height = labels.maxOf { it.height }
        layout(width, height) {
            labels.forEachIndexed { index, label ->
                val target = pages[index]
                val x = (origin + (target - page) * spacing(target)).roundToInt()
                label.placeRelative(x, (height - label.height) / 2)
            }
        }
    }
}
