package io.github.yeiner00.rolendario.ui.screens

import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import io.github.yeiner00.rolendario.R
import io.github.yeiner00.rolendario.ui.calendar.DayPanelAnchor
import io.github.yeiner00.rolendario.ui.theme.Spacing
import kotlin.math.ceil
import kotlin.math.roundToInt

private const val REST_COLUMNS = 2
private const val REST_CELLS = 6

/**
 * Relleno vertical de cada renglón de la lista a media altura y con muchas cosas: a media altura
 * caben cinco. En las dos columnas, [RestPadding]; abierto el panel, [OpenPadding].
 */
internal val EntryPadding = 1.dp
private val RestPadding = 2.dp

/** A media altura el nombre puede crecer desde bodyMedium hasta el tamaño del panel abierto. */
private const val BASE_SP = 14f
private const val OPEN_SP = 16f
internal const val OPEN_SCALE = OPEN_SP / BASE_SP
internal val OpenPadding = 5.dp

/** Más cosas que estas en un día usan la lista perezosa, sin acomodo. */
internal const val MORPH_MAX_ENTRIES = 40

/**
 * Cuánto se ha abierto el panel por encima de su altura normal. Se lee al medir y al
 * colocar: arrastrar no recompone nada.
 */
internal class PanelExpansion(
    private val state: AnchoredDraggableState<DayPanelAnchor>,
    private val normalPx: Float,
    private val expandedPx: Float
) {
    val rangePx: Float get() = (expandedPx - normalPx).coerceAtLeast(0f)
    private val extraPx: Float get() {
        val offset = state.offset
        if (offset.isNaN()) return if (state.targetValue == DayPanelAnchor.Expanded) rangePx else 0f
        return (offset - normalPx).coerceIn(0f, rangePx)
    }
    /** 0 a media altura, 1 abierto del todo. */
    val progress: Float get() = if (rangePx > 0f) extraPx / rangePx else 1f

    // El contenedor redondea su altura total. Usar el mismo redondeo evita que el espacio
    // de reposo oscile un píxel durante el arrastre en pantallas con densidad fraccionaria.
    val extraHeight: Int get() = (normalPx + extraPx).roundToInt() - normalPx.roundToInt()
}

private fun smooth(value: Float): Float = value.coerceIn(0f, 1f).let { it * it * (3f - 2f * it) }

/**
 * Hacia abajo, en proporción exacta al dedo: con una curva propia bajaban por momentos más
 * rápido de lo que sube el panel, y en pantalla parecían quedarse pegadas.
 */
internal fun morphDown(progress: Float): Float = progress.coerceIn(0f, 1f)
/** A la izquierda, cuando ya se separó del renglón de al lado: así los títulos nunca se enciman. */
internal fun morphAcross(progress: Float): Float = smooth((progress - 0.5f) / 0.5f)

/** Margen sobre la lista cuando sobra sitio: centra lo poco que haya sin dejar un hueco grande arriba. */
internal fun Density.entriesTop(available: Int, used: Int): Int = ((available - used) / 2).coerceIn(0, 20.dp.roundToPx())

/**
 * Cómo se dibuja una cosa del día: [Full], con todo su texto, en la lista (a media altura, el alto
 * que le toca la corta con "…"), o [Column], con su nombre solo, en una de las dos columnas.
 */
internal enum class EntryForm { Full, Column }

/**
 * Un apunte, marca, feriado o pago del día. [modifier] lleva el toque y lo que lee TalkBack;
 * [content] lo dibuja en la [EntryForm] que se le pida.
 */
internal class DayPanelEntry(val key: Any, val modifier: Modifier, val content: @Composable (Modifier, EntryForm) -> Unit)

/**
 * Cómo van las cosas a media altura, decidido al medir: en lista, cada una con el alto que le toca
 * ([heights], con su relleno), o en dos [columns]. Cada cosa lo lee al medirse, en el mismo paso.
 */
private class RestPlan(count: Int) {
    var columns = true
    val heights = IntArray(count)
    var scale = 1f
}

/**
 * La versión abierta ya incluye los saltos de línea, los íconos y la escala de letra de
 * Android. Si cabe entera, se usa esa misma capa desde el reposo. Si no, la versión de
 * 14 sp aprovecha todo el ancho y reparte las líneas como antes.
 */
internal fun adaptiveEntryScale(openHeights: IntArray, available: Int, openPadding: Int, restPadding: Int): Float {
    if (openHeights.size !in 1..4) return 1f
    var size = OPEN_SP - (openHeights.size - 1) * 0.5f
    while (size > BASE_SP) {
        val scale = size / BASE_SP
        var used = 0
        for (height in openHeights) used += scaledEntryHeight(height, scale, openPadding, restPadding)
        if (used <= available) return scale
        size -= 0.5f
    }
    return 1f
}

private fun scaledEntryHeight(height: Int, scale: Float, openPadding: Int, restPadding: Int): Int =
    ceil((height - 2 * openPadding) * (scale / OPEN_SCALE)).toInt() + 2 * restPadding

/**
 * Las cosas del día entre sus dos acomodos. Abierto el panel, una lista con todo su texto; a media
 * altura, la misma lista con las líneas repartidas si caben todas, y si no hasta seis en dos
 * columnas y las demás en "+N más". Al abrir, cada una solo crece hacia abajo o, desde las
 * columnas, viaja a su renglón siguiendo el dedo.
 *
 * Debe ir dentro de un desplazamiento vertical que le pase su alto visible como mínimo.
 * [contentKey] cambia con todo lo que altere un texto: las alturas se miden una vez.
 */
@Composable
internal fun DayEntriesMorph(entries: List<DayPanelEntry>, contentKey: Any, expansion: PanelExpansion, modifier: Modifier = Modifier) {
    val shown = if (entries.size > REST_CELLS) REST_CELLS - 1 else entries.size
    // Más de seis no caben en la lista a media altura: van directo a las columnas.
    val glances = entries.size <= REST_CELLS
    val lineHeight = MaterialTheme.typography.bodyMedium.lineHeight
    val plan = remember(contentKey, entries.size, expansion, lineHeight) { RestPlan(entries.size) }
    val policy = remember(plan) {
        DayEntriesMeasurePolicy(entries.size, shown, glances, plan, expansion, lineHeight)
    }
    Layout(
        modifier = modifier,
        content = {
            entries.forEachIndexed { index, entry ->
                key(entry.key) { MorphingEntry(entry, index, index < shown, glances, plan, expansion) }
            }
            if (entries.size > shown) Text(stringResource(R.string.day_more_entries, entries.size - shown),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1, modifier = Modifier.testTag("day_more_entries"))
        },
        measurePolicy = policy
    )
}

private class DayEntriesMeasurePolicy(
    private val count: Int,
    private val shown: Int,
    private val glances: Boolean,
    private val plan: RestPlan,
    private val expansion: PanelExpansion,
    private val lineHeight: TextUnit
) : MeasurePolicy {
    private var listHeights = IntArray(0)
    private var glanceHeights = IntArray(0)
    private var measuredWidth = -1
    private var measuredDensity = 0f
    private var measuredFontScale = 0f
    private var plannedHeight = -1

    private fun MeasureScope.measureHeights(measurables: List<Measurable>, width: Int) {
        if (width != measuredWidth || density != measuredDensity || fontScale != measuredFontScale) {
            listHeights = IntArray(count) { measurables[it].maxIntrinsicHeight(width) }
            glanceHeights = IntArray(0)
            plannedHeight = -1
            measuredWidth = width
            measuredDensity = density
            measuredFontScale = fontScale
        }
    }

    /**
     * Las líneas se reparten por rondas: una para cada cosa, luego la segunda en orden para las que
     * tienen más que decir, luego la tercera, mientras quepan. Si ni a una línea caben todas, dos
     * columnas.
     */
    private fun MeasureScope.planRest(measurables: List<Measurable>, restHeight: Int) {
        if (plannedHeight == restHeight) return
        plannedHeight = restHeight
        val line = lineHeight.roundToPx()
        val padding = EntryPadding.roundToPx()
        val row = line + 2 * padding
        var free = restHeight - count * row
        plan.columns = !glances || free < 0
        plan.scale = 1f
        if (plan.columns) return
        val openPadding = OpenPadding.roundToPx()
        plan.scale = adaptiveEntryScale(listHeights, restHeight, openPadding, padding)
        if (plan.scale > 1f) {
            for (i in 0 until count) {
                plan.heights[i] = scaledEntryHeight(listHeights[i], plan.scale, openPadding, padding)
            }
            return
        }
        if (glanceHeights.isEmpty()) {
            glanceHeights = IntArray(count) { measurables[it].minIntrinsicHeight(measuredWidth) }
        }
        plan.heights.fill(row)
        var given = true
        while (given) {
            given = false
            for (i in 0 until count) if (plan.heights[i] < glanceHeights[i] && free >= line) {
                plan.heights[i] += line
                free -= line
                given = true
            }
        }
        // Una línea entera de más puede sobrar en la última: cada una se queda con lo que ocupa.
        for (i in 0 until count) plan.heights[i] = plan.heights[i].coerceAtMost(maxOf(row, glanceHeights[i]))
    }

    override fun MeasureScope.measure(measurables: List<Measurable>, constraints: Constraints): MeasureResult {
        val width = constraints.maxWidth
        val viewport = constraints.minHeight
        measureHeights(measurables, width)
        val heights = listHeights
        val progress = expansion.progress
        val down = morphDown(progress)
        val across = morphAcross(progress)

        // A media altura: se calcula con el alto que tiene el panel ahí, no con el del gesto.
        val restHeight = (viewport - expansion.extraHeight).coerceAtLeast(0)
        planRest(measurables, restHeight)
        val columnGap = Spacing.s.roundToPx()
        val columnWidth = restColumnWidth(width, columnGap)
        val spacing = Spacing.xs.roundToPx()
        val restX = IntArray(count)
        val restY = IntArray(count)
        val restH = IntArray(count)
        if (plan.columns) {
            val rowHeight = lineHeight.roundToPx() + 2 * RestPadding.roundToPx()
            val cells = minOf(count, REST_CELLS)
            val rows = (cells + REST_COLUMNS - 1) / REST_COLUMNS
            val rowGap = ((restHeight - rows * rowHeight) / (rows + 1)).coerceAtLeast(0)
            for (index in 0 until count) {
                // Las que no caben salen de "+N más", ya una debajo de la otra.
                val cell = minOf(index, cells - 1)
                restX[index] = (cell % REST_COLUMNS) * (columnWidth + columnGap)
                restY[index] = rowGap + (cell / REST_COLUMNS) * (rowHeight + rowGap) + (index - cell) * (rowHeight + spacing)
                restH[index] = rowHeight
            }
        } else {
            plan.heights.copyInto(restH)
            var y = entriesTop(restHeight, restH.sum())
            for (index in 0 until count) { restY[index] = y; y += restH[index] }
        }
        val restWidth = if (plan.columns) columnWidth else width

        // Lista: con el alto que tendrá el panel abierto del todo y los renglones tan juntos como a
        // media altura. Si venían ya en lista, desde la misma altura: lo leído no se mueve.
        val openHeight = restHeight + expansion.rangePx.roundToInt()
        val used = heights.sum()
        var listY = if (plan.columns) entriesTop(openHeight, used) else restY.firstOrNull() ?: 0
        val ys = IntArray(count)
        val placeables = Array(count) { index ->
            ys[index] = lerp(restY[index], listY, down)
            listY += heights[index]
            if (index >= shown && progress == 0f) return@Array null
            val entryHeight = lerp(restH[index], heights[index], down)
            measurables[index].measure(Constraints(
                minWidth = lerp(restWidth, width, across), maxWidth = width,
                minHeight = entryHeight, maxHeight = entryHeight))
        }
        val moreAlpha = 1f - progress / 0.3f
        val more = if (count > shown && moreAlpha > 0f) measurables[count].measure(Constraints(maxWidth = columnWidth)) else null
        val height = maxOf(viewport, lerp(restHeight, maxOf(openHeight, used), progress))
        return layout(width, height) {
            placeables.forEachIndexed { index, placeable ->
                val x = lerp(restX[index], 0, across)
                if (index < shown) placeable?.place(x, ys[index])
                else placeable?.placeWithLayer(x, ys[index]) { alpha = ((progress - 0.3f) / 0.4f).coerceIn(0f, 1f) }
            }
            // Baja con la primera que esconde: las marcas de arriba no le pasan por encima.
            more?.placeWithLayer(restX[shown], ys[shown] + RestPadding.roundToPx()) { alpha = moreAlpha }
        }
    }
}

private fun restColumnWidth(width: Int, gap: Int) = ((width - gap) / REST_COLUMNS).coerceAtLeast(0)

/**
 * Una cosa del día. El mínimo de las restricciones es su tamaño en este momento y el máximo, el
 * ancho de la lista: los textos se miden siempre con el mismo ancho y no se reacomodan en cada cuadro.
 * Lleva su versión completa y las cortas que pueda necesitar a media altura; [plan] dice cuál se ve.
 */
@Composable
private fun MorphingEntry(entry: DayPanelEntry, index: Int, startsAtRest: Boolean, glances: Boolean,
                          plan: RestPlan, expansion: PanelExpansion) {
    val density = LocalDensity.current
    val policy = remember(expansion, plan, index, density) { MorphingEntryMeasurePolicy(expansion, plan, index) }
    val grown = remember(density) { Density(density.density * OPEN_SCALE, density.fontScale) }
    Layout(
        modifier = entry.modifier.clipToBounds(),
        content = {
            // Ya del tamaño que tendrá abierta y acomodada a todo el ancho: se achica al dibujarla
            // y nunca se reacomoda mientras crece.
            CompositionLocalProvider(LocalDensity provides grown) { entry.content(Modifier, EntryForm.Full) }
            // Las cortas solo se ven: TalkBack lee la completa.
            if (startsAtRest) Box(Modifier.clearAndSetSemantics { }) { entry.content(Modifier, EntryForm.Column) }
            // La misma, cortada por el alto que le toca a media altura.
            if (glances) Box(Modifier.clearAndSetSemantics { }) { entry.content(Modifier, EntryForm.Full) }
        },
        measurePolicy = policy
    )
}

private class MorphingEntryMeasurePolicy(
    private val expansion: PanelExpansion,
    private val plan: RestPlan,
    private val index: Int
) : MeasurePolicy {
    private var checkedWidth = -1
    private var oneLine = false

    override fun MeasureScope.measure(measurables: List<Measurable>, constraints: Constraints): MeasureResult {
        val full = measurables[0].measure(Constraints.fixedWidth(constraints.maxWidth))
        val restScale = plan.scale
        // En la lista va a lo ancho y con el alto que le tocó, que corta el texto con "…"; en
        // columna, en su mitad.
        val glance = !plan.columns && measurables.size > 2
        // Si cabe en una línea aun crecida, basta con agrandar la de media altura: es el mismo texto
        // en el mismo sitio y no hay dos versiones que se crucen.
        if (glance && restScale == 1f && checkedWidth != constraints.maxWidth) {
            oneLine = measurables[2].maxIntrinsicWidth(Constraints.Infinity) * OPEN_SCALE <= constraints.maxWidth
            checkedWidth = constraints.maxWidth
        }
        val single = glance && oneLine
        val short = when {
            restScale > 1f -> null // La versión completa sirve para todo el gesto.
            glance -> {
                val glanceText = (plan.heights[index] - 2 * EntryPadding.roundToPx()).coerceAtLeast(0)
                measurables[2].measure(Constraints(minWidth = constraints.maxWidth,
                    maxWidth = constraints.maxWidth, maxHeight = glanceText))
            }
            else -> measurables.getOrNull(1)?.measure(
                Constraints.fixedWidth(restColumnWidth(constraints.maxWidth, Spacing.s.roundToPx())))
        }
        return layout(constraints.minWidth, constraints.minHeight) {
            val progress = expansion.progress
            val grow = lerp(restScale, OPEN_SCALE, morphDown(progress))
            // Las dos versiones comparten la primera línea: sus textos caen siempre en el mismo sitio.
            val restTop = (if (glance) EntryPadding else RestPadding).roundToPx()
            val top = lerp(restTop, OpenPadding.roundToPx(), morphDown(progress))
            // La completa aparece encima antes de que la corta se vaya: el texto no parpadea. En la
            // lista es el mismo texto en el mismo sitio y solo se destapa lo que cortaba el "…"; desde
            // las columnas, cuando ya se separó del renglón de al lado.
            val swap = if (glance) progress / 0.2f else (morphAcross(progress) - 0.5f) * 2f
            short?.placeWithLayer(0, top) {
                transformOrigin = TransformOrigin(0f, 0f); scaleX = grow; scaleY = grow
                alpha = if (single) 1f else (2f - swap * 2f).coerceIn(0f, 1f)
            }
            full.placeWithLayer(0, top) {
                transformOrigin = TransformOrigin(0f, 0f); scaleX = grow / OPEN_SCALE; scaleY = grow / OPEN_SCALE
                alpha = when { short == null -> 1f; single -> 0f; else -> (swap * 2f).coerceIn(0f, 1f) }
            }
        }
    }

    // La altura que ocupa en la lista abierta, ya crecida y con su relleno.
    override fun IntrinsicMeasureScope.maxIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int): Int =
        measurables[0].maxIntrinsicHeight(width) + 2 * OpenPadding.roundToPx()

    // La que ocuparía entera a media altura, si va en la lista: con ella reparte el panel las líneas que sobran.
    override fun IntrinsicMeasureScope.minIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int): Int =
        if (measurables.size > 2) measurables[2].maxIntrinsicHeight(width) + 2 * EntryPadding.roundToPx() else 0
}
