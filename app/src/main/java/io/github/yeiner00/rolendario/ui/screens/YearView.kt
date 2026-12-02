package io.github.yeiner00.rolendario.ui.screens

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import io.github.yeiner00.rolendario.R
import io.github.yeiner00.rolendario.data.entity.ShiftConfig
import io.github.yeiner00.rolendario.ui.calendar.TOTAL_MONTH_PAGES
import io.github.yeiner00.rolendario.ui.theme.LocalCalendarAppearance
import io.github.yeiner00.rolendario.ui.theme.Radius
import io.github.yeiner00.rolendario.utils.CRHolidayConfig
import io.github.yeiner00.rolendario.utils.ShiftCalculator
import java.time.LocalDate
import java.time.Month
import java.time.YearMonth
import java.time.format.TextStyle as JavaTextStyle
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/** Mismo rango que el carrusel de meses: 200 años centrados en el año de apertura. */
private const val YEAR_PAGES = TOTAL_MONTH_PAGES / 12
private const val CENTER_YEAR_PAGE = YEAR_PAGES / 2

private val EmphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
private val Emphasized = CubicBezierEasing(0.2f, 0f, 0f, 1f)

/**
 * Vista de año a pantalla completa. [progress] va de 0 (el mes visible) a 1 (los
 * doce meses): al abrir, la cuadrícula del año parte ampliada sobre las filas del
 * mes y se aleja hasta su tamaño; al elegir un mes hace el camino inverso hacia él.
 */
@Stable
internal class YearViewState {
    var isOpen by mutableStateOf(false)
        private set
    var isClosing by mutableStateOf(false)
        private set
    /** Mes visible al abrir: fija el año inicial y la salida con atrás. */
    var origin by mutableStateOf(YearMonth.of(2000, 1))
        private set
    /** Mes hacia el que apunta el zoom. */
    internal var target by mutableStateOf(YearMonth.of(2000, 1))
        private set
    internal val progress = Animatable(0f)

    /** Filas del mes en pantalla; se leen solo al animar, sin recomponer. */
    internal var monthCells: LayoutCoordinates? = null
    internal var pagerCoordinates: LayoutCoordinates? = null
    internal var source: Rect? = null
        private set

    private fun captureSource() {
        monthCells?.takeIf { it.isAttached }?.boundsInRoot()?.takeIf { it.width > 0f }?.let { source = it }
    }

    suspend fun open(month: YearMonth, reducedMotion: Boolean) {
        if (isOpen) return
        source = null
        captureSource()
        origin = month
        target = month
        isClosing = false
        isOpen = true
        progress.snapTo(0f)
        progress.animateTo(1f, if (reducedMotion) tween(150) else tween(480, easing = EmphasizedDecelerate))
    }

    suspend fun close(month: YearMonth, reducedMotion: Boolean) {
        if (!isOpen || isClosing) return
        isClosing = true
        target = month
        captureSource()
        try {
            progress.animateTo(0f, if (reducedMotion) tween(150) else tween(420, easing = Emphasized))
        } finally {
            isOpen = false
            isClosing = false
        }
    }

    /** El gesto atrás predictivo acerca un poco el mes de origen mientras se arrastra. */
    internal suspend fun followBack(fraction: Float) = progress.snapTo(1f - 0.25f * fraction)
    internal suspend fun cancelBack() = progress.animateTo(1f, tween(200))
}

@Composable
internal fun YearView(
    state: YearViewState,
    config: ShiftConfig,
    today: LocalDate,
    reducedMotion: Boolean,
    onPickMonth: (YearMonth) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val background = MaterialTheme.colorScheme.background
    val anchorYear = remember { state.origin.year }
    val pagerState = rememberPagerState(initialPage = CENTER_YEAR_PAGE) { YEAR_PAGES }
    val scope = rememberCoroutineScope()
    val shownYear by remember { derivedStateOf { anchorYear + pagerState.currentPage - CENTER_YEAR_PAGE } }

    PredictiveBackHandler(enabled = !state.isClosing) { events ->
        try {
            events.collect { state.followBack(it.progress) }
            onClose()
        } catch (cancelled: CancellationException) {
            scope.launch { state.cancelBack() }
            throw cancelled
        }
    }

    Column(
        modifier
            .fillMaxSize()
            .testTag("year_view")
            // El fondo aparece con el zoom: debajo se sigue viendo el mes que se aleja.
            .drawBehind { drawRect(background, alpha = fadeFor(state.progress.value)) }
            // Ningún toque llega al calendario de abajo mientras la vista está encima.
            .pointerInput(Unit) { awaitEachGesture { awaitFirstDown(requireUnconsumed = false) } }
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .padding(horizontal = 4.dp)
                .graphicsLayer { alpha = ((state.progress.value - 0.3f) / 0.7f).coerceIn(0f, 1f) },
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) } }) {
                Icon(painterResource(R.drawable.symbol_keyboard_arrow_left), contentDescription = "Año anterior")
            }
            Text(
                text = shownYear.toString(),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.testTag("year_view_title")
            )
            IconButton(onClick = { scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) } }) {
                Icon(painterResource(R.drawable.symbol_keyboard_arrow_right), contentDescription = "Año siguiente")
            }
            Spacer(Modifier.weight(1f))
            if (shownYear != today.year) {
                TextButton(
                    onClick = {
                        val target = (CENTER_YEAR_PAGE + today.year - anchorYear).coerceIn(0, YEAR_PAGES - 1)
                        scope.launch {
                            if (reducedMotion || abs(target - pagerState.currentPage) > 2) pagerState.scrollToPage(target)
                            else pagerState.animateScrollToPage(target)
                        }
                    },
                    modifier = Modifier.semantics { contentDescription = "Ir al año actual" }
                ) { Text("HOY") }
            }
            IconButton(onClick = onClose) {
                Icon(painterResource(R.drawable.symbol_close), contentDescription = "Cerrar vista de año",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val density = LocalDensity.current
            val width = constraints.maxWidth.toFloat()
            val height = constraints.maxHeight.toFloat()
            val geometry = remember(width, height, density) { yearGridGeometry(width, height, density) }
            val textMeasurer = rememberTextMeasurer(cacheSize = 0)
            // Los 31 números se miden una vez para todas las páginas y meses.
            val numbers = remember(textMeasurer, geometry.cell, density) { measureDayNumbers(textMeasurer, geometry.cell, density) }
            val todayMonth = YearMonth.from(today)
            HorizontalPager(
                state = pagerState,
                beyondViewportPageCount = 0,
                userScrollEnabled = !state.isClosing,
                key = { it },
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("year_pager")
                    .onGloballyPositioned { state.pagerCoordinates = it }
                    .graphicsLayer { applyZoom(state, reducedMotion) }
            ) { page ->
                val year = anchorYear + page - CENTER_YEAR_PAGE
                val months = remember(year, config) { yearMiniMonths(year, config) }
                Box(Modifier.fillMaxSize()) {
                    months.forEachIndexed { index, data ->
                        MiniMonth(
                            data = data,
                            geometry = geometry,
                            numbers = numbers,
                            today = today,
                            isTodayMonth = data.month == todayMonth,
                            enabled = !state.isClosing,
                            onClick = { onPickMonth(data.month) },
                            modifier = Modifier
                                .offset { IntOffset(geometry.slotLeft(index).roundToInt(), geometry.slotTop(index).roundToInt()) }
                                .size(
                                    with(density) { geometry.miniWidth.toDp() },
                                    with(density) { geometry.miniHeight.toDp() }
                                )
                        )
                    }
                }
            }
        }
    }
}

/** Fondo y meses aparecen en el primer 40 % del zoom y se van en el último 40 % al volver. */
private fun fadeFor(progress: Float): Float = (progress / 0.4f).coerceIn(0f, 1f)

/**
 * Hace coincidir las celdas del mini mes [YearViewState.target] con las filas del mes
 * en pantalla (escala uniforme por ancho, esquina superior izquierda) y lo interpola
 * hasta la cuadrícula del año sin transformar.
 */
private fun GraphicsLayerScope.applyZoom(state: YearViewState, reducedMotion: Boolean) {
    val progress = state.progress.value
    alpha = fadeFor(progress)
    if (reducedMotion) return
    val pager = state.pagerCoordinates?.takeIf { it.isAttached } ?: return
    val source = state.source
    transformOrigin = TransformOrigin(0f, 0f)
    val startScaleX: Float
    val startScaleY: Float
    val startX: Float
    val startY: Float
    if (source != null) {
        val slot = yearGridGeometry(size.width, size.height, this).cellsRect(state.target.monthValue - 1)
        val origin = pager.positionInRoot()
        startScaleX = source.width / slot.width
        // Las filas del mes cambian de alto con el panel: el estiramiento se acota
        // para que los números no se deformen (en modo semana solo queda una fila).
        startScaleY = (source.height / slot.height).coerceIn(startScaleX * 0.85f, startScaleX * 1.25f)
        startX = source.left - origin.x - startScaleX * slot.left
        startY = source.top - origin.y - startScaleY * slot.top
    } else {
        // Sin filas medidas (otra disposición): un acercamiento leve desde el centro.
        startScaleX = 1.15f
        startScaleY = 1.15f
        startX = -size.width * 0.075f
        startY = -size.height * 0.075f
    }
    scaleX = lerp(startScaleX, 1f, progress)
    scaleY = lerp(startScaleY, 1f, progress)
    translationX = lerp(startX, 0f, progress)
    translationY = lerp(startY, 0f, progress)
}

/** Posición de los doce meses; la misma función sirve al dibujo y al zoom. */
internal class YearGridGeometry(
    private val columns: Int,
    val cell: Float,
    /** Alto de fila: algo mayor que el ancho, como las celdas del mes, si sobra alto. */
    val cellHeight: Float,
    val label: Float,
    private val gapX: Float,
    private val gapY: Float,
    private val left: Float,
    private val top: Float
) {
    val miniWidth get() = cell * 7f
    val miniHeight get() = label + cellHeight * 6f
    fun slotLeft(index: Int) = left + (index % columns) * (miniWidth + gapX)
    fun slotTop(index: Int) = top + (index / columns) * (miniHeight + gapY)
    fun cellsRect(index: Int) = Rect(slotLeft(index), slotTop(index) + label, slotLeft(index) + miniWidth, slotTop(index) + miniHeight)
}

/** Elige 3, 4 o 6 columnas según qué da celdas más grandes en el espacio disponible. */
internal fun yearGridGeometry(width: Float, height: Float, density: Density): YearGridGeometry = with(density) {
    val padX = 16.dp.toPx()
    val padY = 8.dp.toPx()
    val gapX = 14.dp.toPx()
    val gapY = 14.dp.toPx()
    val label = 20.sp.toPx() + 6.dp.toPx()
    val maxCell = 30.dp.toPx()
    var best = 3
    var bestCell = -1f
    for (columns in intArrayOf(3, 4, 6)) {
        val rows = 12 / columns
        val byWidth = (width - padX * 2 - gapX * (columns - 1)) / columns / 7f
        val byHeight = (height - padY * 2 - gapY * (rows - 1) - label * rows) / rows / 6f
        val cell = minOf(byWidth, byHeight, maxCell)
        if (cell > bestCell + 0.5f) { best = columns; bestCell = cell }
    }
    val cell = bestCell.coerceAtLeast(1f)
    val rows = 12 / best
    val total = best * cell * 7f + gapX * (best - 1)
    // El alto que sobra alarga primero las filas (hasta 1,3 veces el ancho) y luego
    // separa los meses; lo que quede se reparte arriba y abajo.
    val freeForRows = (height - padY * 2 - gapY * (rows - 1) - label * rows) / rows / 6f
    val cellHeight = freeForRows.coerceIn(cell, cell * 1.3f)
    val extra = (height - padY * 2 - rows * (label + cellHeight * 6f) - gapY * (rows - 1)).coerceAtLeast(0f)
    val extraGap = if (rows > 1) minOf(extra / rows, 24.dp.toPx()) else 0f
    val top = padY + (extra - extraGap * (rows - 1)) / 2f
    YearGridGeometry(best, cell, cellHeight, label, gapX, gapY + extraGap, ((width - total) / 2f).coerceAtLeast(0f), top)
}

private fun measureDayNumbers(measurer: TextMeasurer, cell: Float, density: Density): List<TextLayoutResult> {
    // Tamaño en px fijo respecto de la celda: el texto ampliado no se sale del cuadro.
    val size = with(density) { (cell * 0.46f).toSp() }
    val style = TextStyle(fontSize = size, lineHeight = size, fontWeight = FontWeight.Medium)
    return List(31) { measurer.measure((it + 1).toString(), style = style, maxLines = 1) }
}

private class MiniMonthData(
    val month: YearMonth,
    /** Día del mes por celda, 0 para días de otro mes. */
    val days: IntArray,
    val work: BooleanArray,
    val holiday: BooleanArray
)

private fun yearMiniMonths(year: Int, config: ShiftConfig): List<MiniMonthData> = List(12) { index ->
    val month = YearMonth.of(year, index + 1)
    val dates = visibleGridDates(month)
    val work = ShiftCalculator.calculateGridIsWork(dates, config)
    val inMonth = BooleanArray(42) { YearMonth.from(dates[it]) == month }
    MiniMonthData(
        month = month,
        days = IntArray(42) { if (inMonth[it]) dates[it].dayOfMonth else 0 },
        work = BooleanArray(42) { work[it] },
        holiday = BooleanArray(42) { inMonth[it] && CRHolidayConfig.getHolidayForDate(dates[it]) != null }
    )
}

private val ShortMonthNames = listOf("Ene", "Feb", "Mar", "Abr", "May", "Jun", "Jul", "Ago", "Sep", "Oct", "Nov", "Dic")
private val FullMonthNames = Month.entries.map {
    it.getDisplayName(JavaTextStyle.FULL, localeCR).replaceFirstChar { c -> c.titlecase(localeCR) }
}

@Composable
private fun MiniMonth(
    data: MiniMonthData,
    geometry: YearGridGeometry,
    numbers: List<TextLayoutResult>,
    today: LocalDate,
    isTodayMonth: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val appearance = LocalCalendarAppearance.current
    val index = data.month.monthValue - 1
    val todayCell = if (isTodayMonth) data.days.indexOf(today.dayOfMonth) else -1
    Column(
        modifier
            .clip(Radius.control)
            .clickable(enabled = enabled, role = Role.Button, onClickLabel = "Ver mes", onClick = onClick)
            .semantics { contentDescription = "${FullMonthNames[index]} de ${data.month.year}" }
            .testTag("year_month_${data.month}")
    ) {
        Box(Modifier.fillMaxWidth().height(with(LocalDensity.current) { geometry.label.toDp() }),
            contentAlignment = Alignment.CenterStart) {
            Text(
                text = ShortMonthNames[index],
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                color = if (isTodayMonth) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(start = 2.dp)
            )
        }
        Spacer(
            Modifier.fillMaxWidth().weight(1f).drawWithCache {
                val cell = size.width / 7f
                val rowHeight = size.height / 6f
                val inset = cell * 0.07f
                val box = Size(cell - inset * 2f, rowHeight - inset * 2f)
                val radius = CornerRadius(cell * 0.22f)
                val dot = cell * 0.08f
                val ring = Stroke(cell * 0.09f)
                onDrawBehind {
                    for (i in 0 until 42) {
                        val day = data.days[i]
                        if (day == 0) continue
                        val x = (i % 7) * cell
                        val y = (i / 7) * rowHeight
                        val work = data.work[i]
                        drawRoundRect(if (work) appearance.work else appearance.free, Offset(x + inset, y + inset), box, radius)
                        val number = numbers[day - 1]
                        val lift = if (data.holiday[i]) cell * 0.07f else 0f
                        drawText(
                            number,
                            color = if (work) appearance.workText else appearance.freeText,
                            topLeft = Offset(x + (cell - number.size.width) / 2f, y + (rowHeight - number.size.height) / 2f - lift)
                        )
                        if (data.holiday[i]) drawCircle(appearance.holiday, dot, Offset(x + cell / 2f, y + rowHeight - inset - dot * 1.6f))
                        if (i == todayCell) {
                            val half = ring.width / 2f
                            drawRoundRect(
                                if (work) appearance.selection else appearance.selectionOnFree,
                                Offset(x + inset + half, y + inset + half),
                                Size(box.width - ring.width, box.height - ring.width),
                                CornerRadius((radius.x - half).coerceAtLeast(0f)),
                                style = ring
                            )
                        }
                    }
                }
            }
        )
    }
}
