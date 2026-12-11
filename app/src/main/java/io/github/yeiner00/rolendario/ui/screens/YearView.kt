package io.github.yeiner00.rolendario.ui.screens

import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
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
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.zIndex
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
import io.github.yeiner00.rolendario.utils.HolidayCalendar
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

    /**
     * Regreso al mes: el mes se abre como tarjeta desde el mini mes elegido y el año
     * retrocede debajo. Vale durante el cierre y mientras se arrastra el gesto atrás.
     */
    internal var cardMode by mutableStateOf(false)
        private set

    /** Filas del mes en pantalla; se leen solo al animar, sin recomponer. */
    internal var monthCells: LayoutCoordinates? = null
    internal var pagerCoordinates: LayoutCoordinates? = null
    /** Pantalla del mes (raíz de MainScreen): marco de la tarjeta. */
    internal var screenCoordinates: LayoutCoordinates? = null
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
        cardMode = false
        isOpen = true
        progress.snapTo(0f)
        progress.animateTo(1f, if (reducedMotion) tween(150) else tween(480, easing = EmphasizedDecelerate))
    }

    suspend fun close(month: YearMonth, reducedMotion: Boolean) {
        if (!isOpen || isClosing) return
        isClosing = true
        // Con el gesto atrás la tarjeta ya salió de su mes: no cambiar de origen a mitad.
        if (!cardMode) target = month
        cardMode = true
        captureSource()
        try {
            progress.animateTo(0f, if (reducedMotion) tween(150) else tween(450, easing = Emphasized))
        } finally {
            isOpen = false
            isClosing = false
            cardMode = false
        }
    }

    /** El gesto atrás predictivo empieza a abrir la tarjeta del mes de origen. */
    internal suspend fun followBack(fraction: Float) {
        if (!cardMode) {
            target = origin
            captureSource()
            cardMode = true
        }
        progress.snapTo(1f - 0.2f * fraction)
    }

    internal suspend fun cancelBack() {
        progress.animateTo(1f, tween(200))
        cardMode = false
    }

    /** Celdas del mini mes [target] en coordenadas de la raíz. */
    internal fun targetSlotInRoot(density: Density): Rect? {
        val pager = pagerCoordinates?.takeIf { it.isAttached } ?: return null
        val size = pager.size
        val slot = yearGridGeometry(size.width.toFloat(), size.height.toFloat(), density).cellsRect(target.monthValue - 1)
        return slot.translate(pager.positionInRoot())
    }

    /**
     * Capa de la pantalla del mes durante [cardMode]: parte encogida sobre el mini mes,
     * recortada como tarjeta redondeada, y crece hasta ocupar la pantalla. Fuera de ese
     * modo deja la capa sin transformar.
     */
    internal fun applyMonthCard(scope: GraphicsLayerScope, reducedMotion: Boolean) = with(scope) {
        if (!cardMode) {
            alpha = 1f; scaleX = 1f; scaleY = 1f; translationX = 0f; translationY = 0f; clip = false
            return@with
        }
        val reveal = 1f - progress.value
        alpha = (reveal / 0.25f).coerceIn(0f, 1f)
        val screen = screenCoordinates?.takeIf { it.isAttached }
        val source = source
        val slot = targetSlotInRoot(this)
        if (reducedMotion || screen == null || source == null || slot == null) {
            scaleX = 1f; scaleY = 1f; translationX = 0f; translationY = 0f; clip = false
            return@with
        }
        val origin = screen.positionInRoot()
        val startX = slot.width / source.width
        val startY = (slot.height / source.height).coerceIn(startX * 0.8f, startX * 1.2f)
        val sx = lerp(startX, 1f, reveal)
        val sy = lerp(startY, 1f, reveal)
        transformOrigin = TransformOrigin(0f, 0f)
        scaleX = sx
        scaleY = sy
        // Al inicio las filas del mes caen sobre las celdas del mini mes.
        translationX = lerp(slot.left - origin.x - startX * (source.left - origin.x), 0f, reveal)
        translationY = lerp(slot.top - origin.y - startY * (source.top - origin.y), 0f, reveal)
        // Recorte en coordenadas de la capa: del mini mes (con su nombre) a toda la pantalla.
        val label = 26.dp.toPx() / startY
        val margin = 4.dp.toPx() / startX
        val from = Rect(
            source.left - origin.x - margin, source.top - origin.y - label,
            source.right - origin.x + margin, source.bottom - origin.y + margin
        )
        val to = Rect(Offset.Zero, size)
        val rect = Rect(
            lerp(from.left, to.left, reveal), lerp(from.top, to.top, reveal),
            lerp(from.right, to.right, reveal), lerp(from.bottom, to.bottom, reveal)
        )
        val radius = lerp(12.dp.toPx() / startX, 0f, reveal)
        shape = CardClipShape(rect, CornerRadius(radius))
        clip = true
    }
}

/** Rectángulo redondeado en cualquier parte de la capa (RoundedCornerShape solo cubre la capa entera). */
private class CardClipShape(private val rect: Rect, private val radius: CornerRadius) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        Outline.Rounded(RoundRect(rect, radius))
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

    val density = LocalDensity.current
    Column(
        modifier
            // Al volver, la tarjeta del mes se abre por encima del año.
            .zIndex(if (state.cardMode) -1f else 0f)
            .fillMaxSize()
            .testTag("year_view")
            .graphicsLayer { applyRecede(state, density) }
            // El fondo aparece con el zoom: debajo se sigue viendo el mes que se aleja.
            .drawBehind { drawRect(background, alpha = if (state.cardMode) 1f else fadeFor(state.progress.value)) }
            // Ningún toque llega al calendario de abajo mientras la vista está encima.
            .pointerInput(Unit) { awaitEachGesture { awaitFirstDown(requireUnconsumed = false) } }
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .padding(horizontal = 4.dp)
                .graphicsLayer {
                    alpha = if (state.cardMode) 1f else ((state.progress.value - 0.3f) / 0.7f).coerceIn(0f, 1f)
                },
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) } }) {
                Icon(painterResource(R.drawable.symbol_keyboard_arrow_left), contentDescription = stringResource(R.string.a11y_previous_year))
            }
            Text(
                text = shownYear.toString(),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.testTag("year_view_title")
            )
            IconButton(onClick = { scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) } }) {
                Icon(painterResource(R.drawable.symbol_keyboard_arrow_right), contentDescription = stringResource(R.string.a11y_next_year))
            }
            Spacer(Modifier.weight(1f))
            if (shownYear != today.year) {
                val goToCurrentYear = stringResource(R.string.a11y_current_year)
                TextButton(
                    onClick = {
                        val target = (CENTER_YEAR_PAGE + today.year - anchorYear).coerceIn(0, YEAR_PAGES - 1)
                        scope.launch {
                            if (reducedMotion || abs(target - pagerState.currentPage) > 2) pagerState.scrollToPage(target)
                            else pagerState.animateScrollToPage(target)
                        }
                    },
                    modifier = Modifier.semantics { contentDescription = goToCurrentYear }
                ) { Text(stringResource(R.string.today_button)) }
            }
            IconButton(onClick = onClose) {
                Icon(painterResource(R.drawable.symbol_close), contentDescription = stringResource(R.string.a11y_close_year_view),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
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
                val holidays = LocalHolidays.current
                val months = remember(year, config, holidays) { yearMiniMonths(year, config, holidays) }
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

/** Mientras la tarjeta del mes crece, el año se aleja un poco y se apaga hacia el mini mes. */
private fun GraphicsLayerScope.applyRecede(state: YearViewState, density: Density) {
    if (!state.cardMode) {
        alpha = 1f; scaleX = 1f; scaleY = 1f
        return
    }
    val reveal = 1f - state.progress.value
    alpha = 1f - (reveal / 0.6f).coerceIn(0f, 1f)
    val scale = lerp(1f, 0.94f, reveal)
    scaleX = scale
    scaleY = scale
    state.targetSlotInRoot(density)?.center?.let { center ->
        if (size.width > 0f && size.height > 0f) transformOrigin = TransformOrigin(center.x / size.width, center.y / size.height)
    }
}

/** Fondo y meses aparecen en el primer 40 % del zoom de apertura. */
private fun fadeFor(progress: Float): Float = (progress / 0.4f).coerceIn(0f, 1f)

/**
 * Hace coincidir las celdas del mini mes [YearViewState.target] con las filas del mes
 * en pantalla (escala uniforme por ancho, esquina superior izquierda) y lo interpola
 * hasta la cuadrícula del año sin transformar.
 */
private fun GraphicsLayerScope.applyZoom(state: YearViewState, reducedMotion: Boolean) {
    val progress = state.progress.value
    if (state.cardMode) {
        // El retroceso lo hace toda la vista (applyRecede); los meses quedan quietos.
        alpha = 1f; scaleX = 1f; scaleY = 1f; translationX = 0f; translationY = 0f
        return
    }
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
    /** Índice de la paleta de estados de cada celda. */
    val color: IntArray,
    val holiday: BooleanArray
)

private fun yearMiniMonths(year: Int, config: ShiftConfig, holidays: HolidayCalendar): List<MiniMonthData> = List(12) { index ->
    val month = YearMonth.of(year, index + 1)
    val dates = visibleGridDates(month)
    val looks = dayLooks(dates, config)
    val inMonth = BooleanArray(42) { YearMonth.from(dates[it]) == month }
    MiniMonthData(
        month = month,
        days = IntArray(42) { if (inMonth[it]) dates[it].dayOfMonth else 0 },
        work = BooleanArray(42) { looks[it].isWork },
        color = IntArray(42) { looks[it].colorIndex },
        holiday = BooleanArray(42) { inMonth[it] && holidays.nameOn(dates[it]) != null }
    )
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
    val palette = remember(appearance) { CellPalette(appearance) }
    val index = data.month.monthValue - 1
    val resources = LocalResources.current
    val shortName = remember(resources, index) { resources.getStringArray(R.array.months_short_title)[index] }
    val description = remember(resources, data.month) {
        resources.getString(R.string.a11y_month_year, data.month.month.getDisplayName(JavaTextStyle.FULL, appLocale)
            .replaceFirstChar { c -> c.titlecase(appLocale) }, data.month.year)
    }
    val todayCell = if (isTodayMonth) data.days.indexOf(today.dayOfMonth) else -1
    Column(
        modifier
            .clip(Radius.control)
            .clickable(enabled = enabled, role = Role.Button, onClickLabel = resources.getString(R.string.a11y_open_month), onClick = onClick)
            .semantics { contentDescription = description }
            .testTag("year_month_${data.month}")
    ) {
        Box(Modifier.fillMaxWidth().height(with(LocalDensity.current) { geometry.label.toDp() }),
            contentAlignment = Alignment.CenterStart) {
            Text(
                text = shortName,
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
                        val colors = palette.of(data.work[i], data.color[i])
                        drawRoundRect(colors.background, Offset(x + inset, y + inset), box, radius)
                        val number = numbers[day - 1]
                        val lift = if (data.holiday[i]) cell * 0.07f else 0f
                        drawText(
                            number,
                            color = colors.text,
                            topLeft = Offset(x + (cell - number.size.width) / 2f, y + (rowHeight - number.size.height) / 2f - lift)
                        )
                        if (data.holiday[i]) drawCircle(appearance.holiday, dot, Offset(x + cell / 2f, y + rowHeight - inset - dot * 1.6f))
                        if (i == todayCell) {
                            val half = ring.width / 2f
                            drawRoundRect(
                                colors.selection,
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
