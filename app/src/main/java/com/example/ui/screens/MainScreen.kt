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

    var showMonthSelectorDialog by remember { mutableStateOf(false) }
    // Callback estable: misma instancia entre recomposiciones -> el grid
    // puede skipear cuando sus otros params no cambian.
    val onDayClick = remember(viewModel) { { date: LocalDate -> viewModel.selectDate(date) } }
    var isDayPanelVisible by rememberSaveable { mutableStateOf(true) }
    var anchorMonthString by rememberSaveable { mutableStateOf(currentMonth.toString()) }
    val anchorMonth = remember(anchorMonthString, currentMonth) {
        runCatching { YearMonth.parse(anchorMonthString) }.getOrDefault(currentMonth)
    }
    val pagerState = rememberPagerState(
        initialPage = (CENTER_PAGE + pagesBetween(anchorMonth, currentMonth))
            .coerceIn(0, TOTAL_MONTH_PAGES - 1),
        pageCount = { TOTAL_MONTH_PAGES }
    )
    // Swipe -> ViewModel: no animar mientras el usuario arrastra (evita pelear con el fling).
    LaunchedEffect(pagerState.settledPage) {
        val settledMonth = monthForPage(anchorMonth, pagerState.settledPage)
        if (settledMonth != currentMonth) viewModel.selectMonth(settledMonth)
    }
    // ViewModel -> Pager (botones, selector, today): solo saltos programáticos.
    LaunchedEffect(currentMonth) {
        if (pagerState.isScrollInProgress) return@LaunchedEffect
        if (pagerState.currentPage != pagerState.settledPage) return@LaunchedEffect
        val expected = monthForPage(anchorMonth, pagerState.settledPage)
        if (currentMonth != expected) {
            val target = (pagerState.settledPage + pagesBetween(expected, currentMonth))
                .coerceIn(0, TOTAL_MONTH_PAGES - 1)
            // Salto instantáneo para meses lejanos, animado solo para +-1 (fluido, sin stutter).
            if (kotlin.math.abs(target - pagerState.settledPage) <= 1) {
                pagerState.animateScrollToPage(target)
            } else {
                pagerState.scrollToPage(target)
            }
        }
    }

    // Draggable day-panel state, hoisted above Scaffold so actions can read it.
    // Rendimiento: la altura es DISCRETA por anchor (Hidden/Normal/Expanded).
    // No leemos offset en composición -> el pager no se recompone por cada píxel.
    val density = LocalDensity.current
    val panelScope = rememberCoroutineScope()
    val reducedMotion = rememberReducedMotion()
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
    // Task 3: phone-only interplay. Solo valores discretos (sin currentValue por
    // frame) para no recomponer durante el arrastre.
    val isPanelExpanded = panelDragState.targetValue == DayPanelAnchor.Expanded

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
