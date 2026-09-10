package com.example.ui.screens

import androidx.compose.animation.core.*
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
import com.example.ui.calendar.TOTAL_MONTH_PAGES
import com.example.ui.calendar.monthForPage
import com.example.ui.calendar.pagesBetween
import com.example.ui.calendar.panelHeightForAnchor
import com.example.ui.anim.rememberReducedMotion
import com.example.ui.viewmodel.MainViewModel
import com.example.utils.CRHolidayConfig
import com.example.utils.ShiftCalculator
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun MainScreen(
    viewModel: MainViewModel,
    onNavigateToSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentMonth by viewModel.currentMonth.collectAsStateWithLifecycle()
    val selectedDate by viewModel.selectedDate.collectAsStateWithLifecycle()
    val config by viewModel.shiftConfig.collectAsStateWithLifecycle()

    var showMonthSelectorDialog by remember(viewModel) { mutableStateOf(false) }
    // Callback estable: misma instancia entre recomposiciones -> el grid
    // puede skipear cuando sus otros params no cambian.
    val onDayClick = remember(viewModel) { { date: LocalDate -> viewModel.selectDate(date) } }
    var isDayPanelVisible by rememberSaveable { mutableStateOf(true) }
    val anchorMonthString = rememberSaveable { currentMonth.toString() }
    val anchorMonth = remember(anchorMonthString) {
        YearMonth.parse(anchorMonthString)
    }
    val pagerState = rememberPagerState(
        initialPage = (CENTER_PAGE + pagesBetween(anchorMonth, currentMonth))
            .coerceIn(0, TOTAL_MONTH_PAGES - 1),
        pageCount = { TOTAL_MONTH_PAGES }
    )
    val reducedMotion = rememberReducedMotion()
    // Un solo escritor coordina ambos sentidos. Al volver de ajustes, el VM
    // prevalece sobre una página restaurada a mitad de un gesto/animación.
    LaunchedEffect(viewModel, pagerState, anchorMonth, reducedMotion) {
        var synchronizedMonth = viewModel.currentMonth.value
        val initialPage = (CENTER_PAGE + pagesBetween(anchorMonth, synchronizedMonth))
            .coerceIn(0, TOTAL_MONTH_PAGES - 1)
        if (pagerState.currentPage != initialPage || pagerState.currentPageOffsetFraction != 0f) {
            pagerState.scrollToPage(initialPage)
        }
        combine(
            viewModel.currentMonth,
            snapshotFlow { pagerState.isScrollInProgress to pagerState.settledPage }
        ) { _, _ -> Unit }.collect {
            // Las emisiones son avisos: leer valores actuales evita procesar
            // copias antiguas que quedaron en cola durante animateScrollToPage.
            if (pagerState.isScrollInProgress) return@collect
            val requestedMonth = viewModel.currentMonth.value
            if (requestedMonth != synchronizedMonth) {
                val target = (CENTER_PAGE + pagesBetween(anchorMonth, requestedMonth))
                    .coerceIn(0, TOTAL_MONTH_PAGES - 1)
                synchronizedMonth = requestedMonth
                try {
                    if (!reducedMotion && kotlin.math.abs(target - pagerState.settledPage) == 1) {
                        pagerState.animateScrollToPage(target, animationSpec = tween(400))
                    } else {
                        pagerState.scrollToPage(target)
                    }
                } catch (cancelled: CancellationException) {
                    // El dedo puede cancelar SOLO el scroll programático. Seguir
                    // observando gestos; propagar si se desmontó la pantalla.
                    currentCoroutineContext().ensureActive()
                }
            } else {
                val settledMonth = monthForPage(anchorMonth, pagerState.settledPage)
                if (settledMonth != synchronizedMonth) {
                    synchronizedMonth = settledMonth
                    viewModel.selectMonth(settledMonth)
                }
            }
        }
    }

    // El offset continuo se lee en layout dentro del panel. Aquí solo se
    // observan anclas, para no recomponer la pantalla por cada píxel.
    val density = LocalDensity.current
    val panelScope = rememberCoroutineScope()
    val panelDragState = remember(density, reducedMotion) {
        AnchoredDraggableState(
            initialValue = DayPanelAnchor.Normal,
            positionalThreshold = { distance -> distance * 0.5f },
            velocityThreshold = { with(density) { 100.dp.toPx() } },
            snapAnimationSpec = if (reducedMotion) tween(durationMillis = 0) else tween(durationMillis = 150),
            decayAnimationSpec = exponentialDecay(),
            confirmValueChange = { true }
        )
    }
    // Drag settles Hidden -> legacy flag off; settles elsewhere -> flag on.
    LaunchedEffect(panelDragState.settledValue) {
        isDayPanelVisible = panelDragState.settledValue != DayPanelAnchor.Hidden
    }
    // External flag toggles (e.g. today button) reopen a hidden panel.
    LaunchedEffect(isDayPanelVisible) {
        if (isDayPanelVisible &&
            panelDragState.settledValue == DayPanelAnchor.Hidden &&
            !panelDragState.offset.isNaN()
        ) {
            panelScope.launch { panelDragState.animateTo(DayPanelAnchor.Normal) }
        }
    }
    // Activar scroll interior después del snap, sin cambiar el detector
    // de gestos mientras el dedo todavía está arrastrando el panel.
    val isPanelExpanded by remember(panelDragState) {
        derivedStateOf { panelDragState.settledValue == DayPanelAnchor.Expanded }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(
                                    role = Role.Button,
                                    onClickLabel = "Cambiar mes y año",
                                ) { showMonthSelectorDialog = true }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                .semantics { contentDescription = "Seleccionar mes y año actual" },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier.width(136.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Text(
                                    text = currentMonth.month.getDisplayName(TextStyle.FULL, localeCR).replaceFirstChar { it.titlecase() },
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Clip,
                                    modifier = Modifier.testTag("header_month")
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier.width(58.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Text(
                                    text = currentMonth.year.toString(),
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Clip,
                                    modifier = Modifier.testTag("header_year")
                                )
                            }
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Filled.ArrowDropDown,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        // Sin animación: fadeIn/fadeOut competía con el swipe del pager.
                        // Botón hoy siempre compuesto: enabled controla gris/vivo sin mover layout.
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Spacer(modifier = Modifier.width(4.dp))
                            IconButton(
                                onClick = {
                                    viewModel.goToToday()
                                    isDayPanelVisible = true
                                },
                                enabled = currentMonth != YearMonth.now(),
                                colors = IconButtonDefaults.iconButtonColors(contentColor = MaterialTheme.colorScheme.primary),
                                modifier = Modifier.testTag("today_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Today,
                                    contentDescription = "Volver al día de hoy"
                                )
                            }
                        }
                    }
                },
                actions = {
                    IconButton(
                        onClick = onNavigateToSettings,
                        modifier = Modifier.testTag("settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Settings,
                            contentDescription = "Ajustes",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
        ) {
            val isExpandedWidth = maxWidth >= 600.dp
            // Hoisted here (BoxWithConstraintsScope receiver is direct): the phone
            // branch below is nested in Column content where it isn't accessible.
            val contentMaxHeight = maxHeight
            if (isExpandedWidth) {
                // Tablet / landscape: calendar + detail side by side, no stretched phone UI.
                Row(modifier = Modifier.fillMaxSize()) {
                    HorizontalPager(
                        state = pagerState,
                        beyondViewportPageCount = 0,
                        modifier = Modifier.weight(1.2f).fillMaxHeight().testTag("month_pager"),
                        key = { page -> monthForPage(anchorMonth, page).toString() }
                    ) { page ->
                        val month = remember(anchorMonth, page) { monthForPage(anchorMonth, page) }
                        CalendarDaysGrid(
                            currentMonth = month,
                            selectedDate = selectedDate,
                            config = config,
                            isExpanded = true,
                            onDayClick = onDayClick,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Column(modifier = Modifier.weight(0.9f).fillMaxHeight().verticalScroll(rememberScrollState())) {
                        CalendarColorLegend(config = config, modifier = Modifier)
                        Spacer(modifier = Modifier.height(4.dp))
                        DayDetailPanel(
                            selectedDate = selectedDate,
                            config = config,
                            onRequestClose = { isDayPanelVisible = false }
                        )
                    }
                }
            } else {
        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            HorizontalPager(
                state = pagerState,
                beyondViewportPageCount = 0,
                modifier = Modifier.weight(1f).fillMaxWidth().testTag("month_pager"),
                key = { page -> monthForPage(anchorMonth, page).toString() }
            ) { page ->
                val month = remember(anchorMonth, page) { monthForPage(anchorMonth, page) }
                CalendarDaysGrid(
                    currentMonth = month,
                    selectedDate = selectedDate,
                    config = config,
                    isExpanded = true,
                    onDayClick = onDayClick,
                    modifier = Modifier.fillMaxSize()
                )
            }

            CalendarColorLegend(
                config = config,
                modifier = Modifier
            )

            Spacer(modifier = Modifier.height(4.dp))

            // Panel aislado en su propio composable: la animación del snap vive
            // adentro y MainScreen NO se recompone por cada frame (antes el grid
            // se recomponía ~9 veces por snap por la lambda inestable).
            DayPanelSection(
                contentMaxHeight = contentMaxHeight,
                panelDragState = panelDragState,
                panelScope = panelScope,
                selectedDate = selectedDate,
                config = config,
                isPanelExpanded = isPanelExpanded
            )
            } // close phone Column
        } // close else
        } // close BoxWithConstraints

        if (showMonthSelectorDialog) {
            MonthYearSelectorDialog(
                initialMonth = currentMonth,
                onDismiss = { showMonthSelectorDialog = false },
                onMonthSelected = { selected ->
                    viewModel.selectMonth(selected)
                    showMonthSelectorDialog = false
                }
            )
        }
    }
}
