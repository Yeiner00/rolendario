package com.example.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.gestures.DraggableAnchors
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.anchoredDraggable
import androidx.compose.foundation.gestures.animateTo
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.unit.Dp
import kotlinx.coroutines.CoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.entity.ShiftConfig
import com.example.ui.calendar.CENTER_PAGE
import com.example.ui.calendar.DayPanelAnchor
import com.example.ui.calendar.heightForOffset
import com.example.ui.calendar.TOTAL_MONTH_PAGES
import com.example.ui.calendar.monthForPage
import com.example.ui.calendar.pagesBetween
import com.example.ui.calendar.panelHeightForAnchor
import com.example.ui.viewmodel.MainViewModel
import com.example.utils.CRHolidayConfig
import com.example.utils.ShiftCalculator
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.*
import kotlinx.coroutines.launch
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.constrainHeight
import kotlin.math.roundToInt

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun DayPanelSection(
    contentMaxHeight: Dp,
    panelDragState: AnchoredDraggableState<DayPanelAnchor>,
    panelScope: CoroutineScope,
    selectedDate: LocalDate,
    config: ShiftConfig,
    isPanelExpanded: Boolean
) {
    val density = LocalDensity.current
    // Panel discreto: Hidden (48dp) / Normal (320dp) / Expanded (70%).
    // La animación del snap vive AQUÍ: MainScreen no se recompone por frame.
    val hiddenPx = with(density) { 48.dp.toPx() }
    val normalPx = with(density) { 320.dp.toPx() }
    val expandedPx = panelHeightForAnchor(
        DayPanelAnchor.Expanded,
        availableHeightPx = with(density) { contentMaxHeight.toPx() },
        hiddenPx = hiddenPx,
        normalPx = normalPx,
        expandedExtraPx = with(density) { 64.dp.toPx() }
    )
    LaunchedEffect(hiddenPx, normalPx, expandedPx) {
        panelDragState.updateAnchors(
            DraggableAnchors {
                DayPanelAnchor.Hidden at hiddenPx
                DayPanelAnchor.Normal at normalPx
                DayPanelAnchor.Expanded at expandedPx
            }
        )
    }
    // Altura pilotada por el offset del gesto (follow-finger 1:1).
    // El settle lo anima AnchoredDraggableState.snapAnimationSpec (150ms);
    // NADA de animateDpAsState aquí (doble tween = salto/torpeza).
    // Callback estable entre cambios de contenido/ancla.
    val onCloseToHidden: () -> Unit = remember(panelScope, panelDragState) {
        {
            panelScope.launch { panelDragState.animateTo(DayPanelAnchor.Hidden) }
        }
    }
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
            .anchoredDraggable(
                state = panelDragState,
                orientation = Orientation.Vertical,
                reverseDirection = true
            )
            .then(
                if (panelDragState.settledValue == DayPanelAnchor.Hidden) {
                    // Tag en el nodo clicable (los tags internos quedan
                    // ocultos por el mergeDescendants del clickable).
                    Modifier
                        .testTag("day_panel_handle")
                        .clickable(
                            role = Role.Button,
                            onClickLabel = "Mostrar detalle del día"
                        ) {
                            panelScope.launch {
                                panelDragState.animateTo(DayPanelAnchor.Normal)
                            }
                        }
                } else {
                    Modifier
                }
            )
    ) {
        if (panelDragState.settledValue == DayPanelAnchor.Hidden) {
            // Solo la pestaña: sin gestos propios, el arrastre y el tap
            // los maneja el contenedor padre.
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
            DayDetailPanel(
                selectedDate = selectedDate,
                config = config,
                onRequestClose = onCloseToHidden,
                modifier = Modifier.fillMaxSize(),
                enableSwipeToClose = false,
                scrollEnabled = isPanelExpanded
            )
        }
    }
}
