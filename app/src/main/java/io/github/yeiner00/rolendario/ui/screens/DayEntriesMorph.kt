package io.github.yeiner00.rolendario.ui.screens

import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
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
import kotlin.math.roundToInt

private const val REST_COLUMNS = 2
private const val REST_CELLS = 6

/** Relleno vertical de cada cosa del día: en la lista y, más junto, en las dos columnas. */
internal val EntryPadding = 4.dp
private val RestPadding = 2.dp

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
    val extraPx: Float get() {
        val offset = state.offset
        if (offset.isNaN()) return if (state.targetValue == DayPanelAnchor.Expanded) rangePx else 0f
        return (offset - normalPx).coerceIn(0f, rangePx)
    }
    /** 0 a media altura, 1 abierto del todo. */
    val progress: Float get() = if (rangePx > 0f) extraPx / rangePx else 1f
}

private fun smooth(value: Float): Float = value.coerceIn(0f, 1f).let { it * it * (3f - 2f * it) }

/**
 * Hacia abajo, en proporción exacta al dedo: con una curva propia bajaban por momentos más
 * rápido de lo que sube el panel, y en pantalla parecían quedarse pegadas.
 */
internal fun morphDown(progress: Float): Float = progress.coerceIn(0f, 1f)
/** A la izquierda, cuando ya se separó del renglón de al lado: así los títulos nunca se enciman. */
internal fun morphAcross(progress: Float): Float = smooth((progress - 0.4f) / 0.6f)

/** Margen sobre la lista cuando sobra sitio: centra lo poco que haya sin dejar un hueco grande arriba. */
internal fun Density.entriesTop(available: Int, used: Int): Int = ((available - used) / 2).coerceIn(0, 20.dp.roundToPx())

/**
 * Un apunte, marca, feriado o pago del día. [modifier] lleva el toque y lo que lee TalkBack;
 * [content] lo dibuja completo o, con `true`, en una sola línea sin detalle.
 */
internal class DayPanelEntry(val key: Any, val modifier: Modifier, val content: @Composable (Modifier, Boolean) -> Unit)

/**
 * Las cosas del día entre sus dos acomodos: a media altura, hasta seis en dos columnas y las
 * demás en "+N más"; con el panel abierto, una lista con sus detalles. Cada una viaja de un
 * sitio al otro siguiendo el dedo.
 *
 * Debe ir dentro de un desplazamiento vertical que le pase su alto visible como mínimo.
 * [contentKey] cambia con todo lo que altere un texto: las alturas de la lista se miden una vez.
 */
@Composable
internal fun DayEntriesMorph(entries: List<DayPanelEntry>, contentKey: Any, expansion: PanelExpansion, modifier: Modifier = Modifier) {
    val shown = if (entries.size > REST_CELLS) REST_CELLS - 1 else entries.size
    val lineHeight = MaterialTheme.typography.bodyMedium.lineHeight
    val policy = remember(contentKey, entries.size, expansion, lineHeight) {
        DayEntriesMeasurePolicy(entries.size, shown, expansion, lineHeight)
    }
    Layout(
        modifier = modifier,
        content = {
            entries.forEachIndexed { index, entry -> key(entry.key) { MorphingEntry(entry, index < shown, expansion) } }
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
    private val expansion: PanelExpansion,
    private val lineHeight: TextUnit
) : MeasurePolicy {
    private var listHeights = IntArray(0)
    private var listWidth = -1
    private var listDensity = 0f
    private var listFontScale = 0f

    private fun MeasureScope.heightsFor(measurables: List<Measurable>, width: Int): IntArray {
        if (width != listWidth || density != listDensity || fontScale != listFontScale) {
            listHeights = IntArray(count) { measurables[it].maxIntrinsicHeight(width) }
            listWidth = width
            listDensity = density
            listFontScale = fontScale
        }
        return listHeights
    }

    override fun MeasureScope.measure(measurables: List<Measurable>, constraints: Constraints): MeasureResult {
        val width = constraints.maxWidth
        val viewport = constraints.minHeight
        val heights = heightsFor(measurables, width)
        val progress = expansion.progress
        val down = morphDown(progress)
        val across = morphAcross(progress)

        // Dos columnas: se calculan con el alto que tiene el panel a media altura, no con el del gesto.
        val restHeight = (viewport - expansion.extraPx.roundToInt()).coerceAtLeast(0)
        val columnGap = Spacing.s.roundToPx()
        val columnWidth = restColumnWidth(width, columnGap)
        val rowHeight = lineHeight.roundToPx() + 2 * RestPadding.roundToPx()
        val cells = minOf(count, REST_CELLS)
        val rows = (cells + REST_COLUMNS - 1) / REST_COLUMNS
        val rowGap = ((restHeight - rows * rowHeight) / (rows + 1)).coerceAtLeast(0)
        fun restX(cell: Int) = (cell % REST_COLUMNS) * (columnWidth + columnGap)
        fun restY(cell: Int) = rowGap + (cell / REST_COLUMNS) * (rowHeight + rowGap)

        // Lista: con el alto que tendrá el panel abierto del todo.
        val openHeight = restHeight + expansion.rangePx.roundToInt()
        val spacing = Spacing.xs.roundToPx()
        val used = heights.sum() + spacing * (count - 1)
        var listY = entriesTop(openHeight, used)
        val ys = IntArray(count)
        val placeables = Array(count) { index ->
            // Las que no caben a media altura salen de "+N más", ya una debajo de la otra.
            val cell = minOf(index, cells - 1)
            ys[index] = lerp(restY(cell) + (index - cell) * (rowHeight + spacing), listY, down)
            listY += heights[index] + spacing
            if (index >= shown && progress == 0f) return@Array null
            val entryHeight = lerp(rowHeight, heights[index], down)
            measurables[index].measure(Constraints(
                minWidth = lerp(columnWidth, width, across), maxWidth = width,
                minHeight = entryHeight, maxHeight = entryHeight))
        }
        val moreAlpha = 1f - progress / 0.3f
        val more = if (count > shown && moreAlpha > 0f) measurables[count].measure(Constraints(maxWidth = columnWidth)) else null
        val height = maxOf(viewport, lerp(restHeight, maxOf(openHeight, used), progress))
        return layout(width, height) {
            placeables.forEachIndexed { index, placeable ->
                val x = lerp(restX(minOf(index, cells - 1)), 0, across)
                if (index < shown) placeable?.place(x, ys[index])
                else placeable?.placeWithLayer(x, ys[index]) { alpha = ((progress - 0.3f) / 0.4f).coerceIn(0f, 1f) }
            }
            // Baja con la primera que esconde: las marcas de arriba no le pasan por encima.
            more?.placeWithLayer(restX(cells - 1), ys[shown] + RestPadding.roundToPx()) { alpha = moreAlpha }
        }
    }
}

private fun restColumnWidth(width: Int, gap: Int) = ((width - gap) / REST_COLUMNS).coerceAtLeast(0)

/**
 * Una cosa del día. El mínimo de las restricciones es su tamaño en este momento y el máximo, el
 * ancho de la lista: los textos se miden siempre con el mismo ancho y no se reacomodan en cada cuadro.
 */
@Composable
private fun MorphingEntry(entry: DayPanelEntry, startsAtRest: Boolean, expansion: PanelExpansion) {
    val policy = remember(expansion) { MorphingEntryMeasurePolicy(expansion) }
    Layout(
        modifier = entry.modifier.clipToBounds(),
        content = {
            entry.content(Modifier, false)
            // La versión de una línea solo se ve: TalkBack lee la completa.
            if (startsAtRest) Box(Modifier.clearAndSetSemantics { }) { entry.content(Modifier, true) }
        },
        measurePolicy = policy
    )
}

private class MorphingEntryMeasurePolicy(private val expansion: PanelExpansion) : MeasurePolicy {
    override fun MeasureScope.measure(measurables: List<Measurable>, constraints: Constraints): MeasureResult {
        val full = measurables[0].measure(Constraints.fixedWidth(constraints.maxWidth))
        val oneLine = measurables.getOrNull(1)?.measure(
            Constraints.fixedWidth(restColumnWidth(constraints.maxWidth, Spacing.s.roundToPx())))
        return layout(constraints.minWidth, constraints.minHeight) {
            val progress = expansion.progress
            // Las dos versiones comparten la primera línea: sus textos caen siempre en el mismo sitio.
            val top = lerp(RestPadding.roundToPx(), EntryPadding.roundToPx(), morphDown(progress))
            // La completa aparece encima antes de que la corta se vaya: el título no parpadea.
            val across = morphAcross(progress)
            oneLine?.placeWithLayer(0, top) { alpha = (3f - across * 3f).coerceIn(0f, 1f) }
            full.placeWithLayer(0, top) { alpha = if (oneLine == null) 1f else (across * 3f - 1f).coerceIn(0f, 1f) }
        }
    }

    // La altura que ocupa en la lista, con su relleno.
    override fun IntrinsicMeasureScope.maxIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int): Int =
        measurables[0].maxIntrinsicHeight(width) + 2 * EntryPadding.roundToPx()
}
