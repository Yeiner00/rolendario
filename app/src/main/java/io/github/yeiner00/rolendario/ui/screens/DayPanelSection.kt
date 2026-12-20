package io.github.yeiner00.rolendario.ui.screens

import androidx.compose.ui.platform.LocalResources
import io.github.yeiner00.rolendario.R
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.AnchoredDraggableDefaults
import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.gestures.DraggableAnchors
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.anchoredDraggable
import androidx.compose.foundation.gestures.animateTo
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.dp
import io.github.yeiner00.rolendario.data.entity.ShiftConfig
import io.github.yeiner00.rolendario.data.entity.DayNote
import io.github.yeiner00.rolendario.ui.anim.rememberReducedMotion
import io.github.yeiner00.rolendario.ui.calendar.DayPanelAnchor
import io.github.yeiner00.rolendario.ui.calendar.heightForOffset
import io.github.yeiner00.rolendario.ui.calendar.panelHeightForAnchor
import io.github.yeiner00.rolendario.ui.viewmodel.NoteListState
import java.time.LocalDate
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun DayPanelSection(
    contentMaxHeight: Dp,
    panelDragState: AnchoredDraggableState<DayPanelAnchor>,
    panelScope: CoroutineScope,
    selectedDate: LocalDate,
    config: ShiftConfig,
    isPanelExpanded: Boolean,
    /** Lo del día de cada página: al deslizar, la tarjeta vecina ya llega con lo suyo. */
    notesOn: (LocalDate) -> NoteListState = { NoteListState(it, loading = false) },
    onDateChange: (LocalDate) -> Unit = {},
    onAddNote: (LocalDate, DayEntry) -> Unit = { _, _ -> },
    onEditNote: (DayNote) -> Unit = {},
    onRetryNotes: () -> Unit = {},
    compactWeek: Boolean = false,
    dragHandledByParent: Boolean = false,
    showPayDates: Boolean = true,
    today: LocalDate? = null
) {
    val resources = LocalResources.current
    val reducedMotion = rememberReducedMotion()
    val snapSpec = remember(reducedMotion) { dayPanelSnapSpec(reducedMotion) }
    val flingBehavior = rememberDayPanelFlingBehavior(panelDragState)
    BoxWithConstraints(modifier = Modifier.fillMaxWidth().testTag("day_panel")) {
        val density = LocalDensity.current
        // Hidden (48dp), Normal (cinco líneas de lo del día, adaptado a la escala del texto) y Expanded; con semana compacta,
        // Expanded ocupa el espacio restante después del calendario y leyenda.
        // La animación del snap vive AQUÍ: MainScreen no se recompone por frame.
        val availablePx = with(density) { minOf(maxHeight, contentMaxHeight).toPx() }
        fun heightFor(anchor: DayPanelAnchor) = panelHeightForAnchor(
            anchor, availableHeightPx = availablePx,
            hiddenPx = with(density) { DAY_PANEL_HIDDEN_HEIGHT.toPx() },
            normalPx = with(density) { (200.dp * fontScale.coerceIn(1f, 1.6f)).toPx() },
            expandedExtraPx = with(density) { 64.dp.toPx() },
            expandedFraction = if (compactWeek) 1f else 0.7f,
            expansionReferenceHeightPx = if (compactWeek) availablePx else with(density) { contentMaxHeight.toPx() }
        )
        val hiddenPx = heightFor(DayPanelAnchor.Hidden)
        val normalPx = heightFor(DayPanelAnchor.Normal)
        val expandedPx = heightFor(DayPanelAnchor.Expanded)
        // settledValue sigue en Hidden mientras el dedo abre el panel.
        // Observar solo el cruce de la pestaña: el resto del arrastre sigue en layout.
        val showDetails by remember(panelDragState, hiddenPx) {
            derivedStateOf {
                val offset = panelDragState.offset
                if (offset.isNaN()) panelDragState.targetValue != DayPanelAnchor.Hidden
                else offset > hiddenPx
            }
        }
        LaunchedEffect(panelDragState, hiddenPx, normalPx, expandedPx) {
            val anchors = DraggableAnchors {
                DayPanelAnchor.Hidden at hiddenPx
                if (normalPx > hiddenPx && normalPx < expandedPx) DayPanelAnchor.Normal at normalPx
                if (expandedPx > hiddenPx) DayPanelAnchor.Expanded at expandedPx
            }
            val target = panelDragState.targetValue.let {
                if (!anchors.positionOf(it).isNaN()) it
                else if (!anchors.positionOf(DayPanelAnchor.Expanded).isNaN()) DayPanelAnchor.Expanded
                else DayPanelAnchor.Hidden
            }
            panelDragState.updateAnchors(
                anchors, newTarget = target
            )
        }
        val expansion = remember(panelDragState, normalPx, expandedPx) { PanelExpansion(panelDragState, normalPx, expandedPx) }
        val nestedScrollConnection = remember(panelDragState, expandedPx, flingBehavior) {
            object : NestedScrollConnection {
                fun consumePanelDelta(delta: Float): Offset {
                    if (panelDragState.offset.isNaN()) return Offset.Zero
                    return Offset(0f, -panelDragState.dispatchRawDelta(-delta))
                }

                override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                    // Al invertir el arrastre, expandir antes de desplazar el texto.
                    return if (source == NestedScrollSource.UserInput && available.y < 0f &&
                        panelDragState.offset < expandedPx) consumePanelDelta(available.y) else Offset.Zero
                }

                override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                    // El texto consume primero; al llegar a su inicio, contraer el panel.
                    return if (source == NestedScrollSource.UserInput) consumePanelDelta(available.y) else Offset.Zero
                }

                override suspend fun onPreFling(available: Velocity): Velocity {
                    // Si el dedo ya movió el panel, la inercia es solo suya. Pasarla antes por la
                    // lista lo dejaba quieto un momento al soltar, y después arrancaba de golpe.
                    val offset = panelDragState.offset
                    if (offset.isNaN() || offset >= expandedPx - 0.5f) return Velocity.Zero
                    panelDragState.consumeFling(flingBehavior, -available.y)
                    return available
                }

                override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                    if (panelDragState.offset.isNaN()) return Velocity.Zero
                    return Velocity(0f, -panelDragState.consumeFling(flingBehavior, -available.y))
                }
            }
        }
        // Altura pilotada por el offset del gesto (follow-finger 1:1).
        // El snap usa el mismo FlingBehavior del arrastre y del nested scroll;
        // NADA de animateDpAsState aquí (doble animación = salto/torpeza).
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .layout { measurable, constraints ->
                    // Lectura en medición: cada píxel cambia altura, sin recomponer
                    // la tarjeta, sus textos ni sus detectores de gestos.
                    val dragOffset = panelDragState.offset
                    val heightPx = if (dragOffset.isNaN()) {
                        when (panelDragState.targetValue) {
                            DayPanelAnchor.Hidden -> hiddenPx
                            DayPanelAnchor.Normal -> normalPx
                            DayPanelAnchor.Expanded -> expandedPx
                        }
                    } else heightForOffset(dragOffset, hiddenPx, expandedPx)
                    val height = constraints.constrainHeight(heightPx.roundToInt())
                    val placeable = measurable.measure(constraints.copy(minHeight = height, maxHeight = height))
                    layout(placeable.width, placeable.height) { placeable.placeRelative(0, 0) }
                }
                .clipToBounds()
                .nestedScroll(nestedScrollConnection)
                .anchoredDraggable(
                    state = panelDragState,
                    enabled = !dragHandledByParent,
                    orientation = Orientation.Vertical,
                    reverseDirection = true,
                    flingBehavior = flingBehavior
                )
                .testTag(if (panelDragState.settledValue == DayPanelAnchor.Hidden) "day_panel_handle" else "day_panel_controls")
                .semantics {
                    val current = panelDragState.settledValue
                    contentDescription = resources.getString(if (current == DayPanelAnchor.Hidden) {
                        R.string.a11y_panel_swipe_up
                    } else R.string.a11y_panel_title)
                    // Acciones de lector sobre anclas alcanzables; la pestaña
                    // conserva el gesto y no intercepta el tap.
                    customActions = DayPanelAnchor.entries
                        .filter { it != current && !panelDragState.anchors.positionOf(it).isNaN() }
                        .map { target ->
                            val label = resources.getString(when (target) {
                                DayPanelAnchor.Hidden -> R.string.a11y_panel_hide
                                DayPanelAnchor.Normal -> if (current == DayPanelAnchor.Hidden) R.string.a11y_panel_show else R.string.a11y_panel_reduce
                                DayPanelAnchor.Expanded -> if (current == DayPanelAnchor.Hidden) R.string.a11y_panel_show_expanded else R.string.a11y_panel_expand
                            })
                            CustomAccessibilityAction(label) {
                                panelScope.launch { panelDragState.animateTo(target, snapSpec) }
                                true
                            }
                        } + if (current == DayPanelAnchor.Hidden) emptyList() else listOf(
                            CustomAccessibilityAction(resources.getString(R.string.a11y_next_day)) {
                                onDateChange(selectedDate.plusDays(1)); true
                            },
                            CustomAccessibilityAction(resources.getString(R.string.a11y_previous_day)) {
                                onDateChange(selectedDate.minusDays(1)); true
                            }
                        )
                }
        ) {
            if (!showDetails) {
                // Solo la pestaña: el arrastre lo maneja el contenedor padre.
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 44.dp, height = 4.dp)
                            .clip(RoundedCornerShape(50))
                            .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f))
                    )
                }
            } else {
                DayDetailPager(selectedDate, onDateChange, Modifier.fillMaxSize()) { date ->
                    val day = notesOn(date)
                    DayDetailPanel(
                        selectedDate = date,
                        config = config,
                        modifier = Modifier.fillMaxSize(),
                        scrollEnabled = isPanelExpanded,
                        expansion = expansion,
                        notes = day.notes, notesLoading = day.loading, notesError = day.error,
                        onAddNote = { onAddNote(date, it) }, onEditNote = onEditNote, onRetryNotes = onRetryNotes,
                        showPayDates = showPayDates,
                        today = today
                    )
                }
            }
        }
    }
}

/** Mismas reglas al arrastrar desde el calendario, el panel o su lista de notas. */
@Composable
internal fun rememberDayPanelFlingBehavior(state: AnchoredDraggableState<DayPanelAnchor>): FlingBehavior {
    val reducedMotion = rememberReducedMotion()
    return AnchoredDraggableDefaults.flingBehavior(
        state = state,
        positionalThreshold = { distance -> distance * 0.5f },
        animationSpec = remember(reducedMotion) { dayPanelSnapSpec(reducedMotion) }
    )
}

/**
 * Cómo se acomoda el panel en un ancla. Un resorte parte de la velocidad con que
 * se soltó el dedo, así el movimiento sigue sin cortes; un tween la ignoraba.
 * Es el resorte rápido del esquema estándar de Material: el expresivo rebota.
 */
internal fun dayPanelSnapSpec(reducedMotion: Boolean): AnimationSpec<Float> =
    if (reducedMotion) tween(0) else MotionScheme.standard().fastSpatialSpec()

/** Run nested-scroll flings under the same mutation lock as direct panel drags. */
private suspend fun AnchoredDraggableState<DayPanelAnchor>.consumeFling(
    behavior: FlingBehavior,
    velocity: Float
): Float {
    var remaining = velocity
    anchoredDrag { anchors ->
        val dragScope = this
        val scrollScope = object : ScrollScope {
            override fun scrollBy(pixels: Float): Float {
                val before = requireOffset()
                val after = (before + pixels).coerceIn(anchors.minPosition(), anchors.maxPosition())
                dragScope.dragTo(after)
                return after - before
            }
        }
        remaining = with(behavior) { scrollScope.performFling(velocity) }
    }
    // performFling returns the velocity left over; nested scroll reports the consumed part.
    return velocity - remaining
}
