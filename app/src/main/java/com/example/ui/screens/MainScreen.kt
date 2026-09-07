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
import com.example.ui.viewmodel.MainViewModel
import com.example.utils.CRHolidayConfig
import com.example.utils.ShiftCalculator
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.*
import kotlinx.coroutines.launch

private val localeCR = Locale.Builder().setLanguage("es").setRegion("CR").build()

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
    val anchorMonth = remember { currentMonth }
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
    // ViewModel -> Pager (botones, selector, today): solo saltos programÃ¡ticos.
    LaunchedEffect(currentMonth) {
        if (pagerState.isScrollInProgress) return@LaunchedEffect
        val expected = monthForPage(anchorMonth, pagerState.settledPage)
        if (currentMonth != expected) {
            val target = (pagerState.settledPage + pagesBetween(expected, currentMonth))
                .coerceIn(0, TOTAL_MONTH_PAGES - 1)
            // Salto instantÃ¡neo para meses lejanos, animado solo para +-1 (fluido, sin stutter).
            if (kotlin.math.abs(target - pagerState.settledPage) <= 1) {
                pagerState.animateScrollToPage(target)
            } else {
                pagerState.scrollToPage(target)
            }
        }
    }

    // Draggable day-panel state, hoisted above Scaffold so actions can read it.
    // Rendimiento: la altura es DISCRETA por anchor (Hidden/Normal/Expanded).
    // No leemos offset en composiciÃ³n -> el pager no se recompone por cada pÃ­xel.
    val density = LocalDensity.current
    val panelScope = rememberCoroutineScope()
    val panelDragState = remember(density) {
        AnchoredDraggableState(
            initialValue = DayPanelAnchor.Normal,
            positionalThreshold = { distance -> distance * 0.5f },
            velocityThreshold = { with(density) { 100.dp.toPx() } },
            snapAnimationSpec = tween(durationMillis = 150),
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
                                    onClickLabel = "Cambiar mes y aÃ±o",
                                ) { showMonthSelectorDialog = true }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                .semantics { contentDescription = "Seleccionar mes y aÃ±o actual" },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${currentMonth.month.getDisplayName(TextStyle.FULL, localeCR).replaceFirstChar { it.titlecase() }} ${currentMonth.year}",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleLarge
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Filled.ArrowDropDown,
                                contentDescription = "Seleccionar Mes/AÃ±o",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        // Sin animaciÃ³n: fadeIn/fadeOut competÃ­a con el swipe del pager.
                        if (currentMonth != YearMonth.now()) {
                            Row {
                                Spacer(modifier = Modifier.width(4.dp))
                                IconButton(
                                    onClick = {
                                        viewModel.goToToday()
                                        isDayPanelVisible = true
                                    },
                                    modifier = Modifier.testTag("today_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Today,
                                        contentDescription = "Volver al dÃ­a de hoy",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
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
                        val month = monthForPage(anchorMonth, page)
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
                val month = monthForPage(anchorMonth, page)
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

            // Panel aislado en su propio composable: la animaciÃ³n del snap vive
            // adentro y MainScreen NO se recompone por cada frame (antes el grid
            // se recomponÃ­a ~9 veces por snap por la lambda inestable).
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DayPanelSection(
    contentMaxHeight: Dp,
    panelDragState: AnchoredDraggableState<DayPanelAnchor>,
    panelScope: CoroutineScope,
    selectedDate: LocalDate,
    config: ShiftConfig,
    isPanelExpanded: Boolean
) {
    val density = LocalDensity.current
    // Panel discreto: Hidden (48dp) / Normal (320dp) / Expanded (70%).
    // La animaciÃ³n del snap vive AQUÃ: MainScreen no se recompone por frame.
    val hiddenPx = with(density) { 48.dp.toPx() }
    val normalPx = with(density) { 320.dp.toPx() }
    val expandedPx = panelHeightForAnchor(
        DayPanelAnchor.Expanded,
        availableHeightPx = with(density) { contentMaxHeight.toPx() }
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
    val panelTargetHeight = when (panelDragState.targetValue) {
        DayPanelAnchor.Hidden -> 48.dp
        DayPanelAnchor.Normal -> 320.dp
        DayPanelAnchor.Expanded -> (contentMaxHeight * 0.7f).coerceAtLeast(384.dp)
    }
    val panelHeight by animateDpAsState(
        targetValue = panelTargetHeight,
        animationSpec = tween(durationMillis = 150),
        label = "panelHeight"
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(panelHeight)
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
                            onClickLabel = "Mostrar detalle del dÃ­a"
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
            // Solo la pestaÃ±a: sin gestos propios, el arrastre y el tap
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
                onRequestClose = {
                    panelScope.launch {
                        panelDragState.animateTo(DayPanelAnchor.Hidden)
                    }
                },
                modifier = Modifier.fillMaxSize(),
                enableSwipeToClose = false,
                scrollEnabled = isPanelExpanded
            )
        }
    }
}

@Composable
private fun CalendarDaysGrid(
    currentMonth: YearMonth,
    selectedDate: LocalDate,
    config: ShiftConfig,
    isExpanded: Boolean,
    onDayClick: (LocalDate) -> Unit,
    modifier: Modifier = Modifier
) {
    val daysOfWeek = remember { listOf("Dom", "Lun", "Mar", "MiÃ©", "Jue", "Vie", "SÃ¡b") }
    val today = remember { LocalDate.now() }
    // Base costosa (turno + feriado) solo depende de mes+config.
    // Eventos/anotaciones NO la invalidan -> el swipe no recalcula Easter ni parses.
    val baseDays = remember(currentMonth, config.workDays, config.freeDays, config.referenceDate, config.referenceType) {
        val firstDay = LocalDate.of(currentMonth.year, currentMonth.month, 1)
        val startOfWeekOffset = firstDay.dayOfWeek.value % 7
        val startGridDate = firstDay.minusDays(startOfWeekOffset.toLong())
        val dates = List(42) { index -> startGridDate.plusDays(index.toLong()) }
        val isWorkList = ShiftCalculator.calculateGridIsWork(dates, config)
        List(42) { i ->
            Triple(dates[i], isWorkList[i], CRHolidayConfig.getHolidayForDate(dates[i]))
        }
    }
    // Colores y texto calculados UNA vez por config (no 42Ã—luminance por frame).
    val workBg = remember(config.workColorArgb) { Color(config.workColorArgb) }
    val freeBg = remember(config.freeColorArgb) { Color(config.freeColorArgb) }
    val workText: Color = remember(workBg) {
        if (workBg.luminance() > 0.5f) Color(0xFF1A1A1A) else Color.White
    }
    val freeText: Color = remember(freeBg) {
        if (freeBg.luminance() > 0.5f) Color(0xFF1A1A1A) else Color.White
    }

    Column(
        modifier = modifier
            .testTag("calendar_grid")
            .padding(horizontal = 4.dp)
    ) {
        // Week days row
        Row(modifier = Modifier.fillMaxWidth()) {
            daysOfWeek.forEach { day ->
                Text(
                    text = day,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        for (row in 0 until 6) {
            val rowModifier = if (isExpanded) {
                Modifier.weight(1f).fillMaxWidth()
            } else {
                Modifier.fillMaxWidth()
            }
            Row(modifier = rowModifier) {
                for (col in 0 until 7) {
                    val idx = row * 7 + col
                    val (date, isWork, holidayName) = baseDays[idx]
                    val isSelected = date == selectedDate
                    key(date, isWork, holidayName, isSelected) {
                    CalendarDayCell(
                        date = date,
                        currentMonth = currentMonth,
                        isSelected = isSelected,
                        today = today,
                        bgColor = if (isWork) workBg else freeBg,
                        textColor = if (isWork) workText else freeText,
                        isWork = isWork,
                        holidayName = holidayName,
                        onDayClick = onDayClick,
                        modifier = if (isExpanded) {
                            Modifier.weight(1f).fillMaxHeight()
                        } else {
                            Modifier.weight(1f).aspectRatio(1f)
                        }
                    )
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarDayCell(
    date: LocalDate,
    currentMonth: YearMonth,
    isSelected: Boolean,
    today: LocalDate,
    bgColor: Color,
    textColor: Color,
    isWork: Boolean,
    holidayName: String?,
    onDayClick: (LocalDate) -> Unit,
    modifier: Modifier = Modifier
) {
    val isCurrentMonth = date.month == currentMonth.month && date.year == currentMonth.year
    val isToday = date == today
    val finalBgColor = if (isCurrentMonth) bgColor else bgColor.copy(alpha = 0.35f)
    val finalTextColor = if (isCurrentMonth) textColor else textColor.copy(alpha = 0.5f)
    val hasHolidayDot = holidayName != null
    // Border solo cuando hace falta: evita capa de dibujo en las 42 celdas.
    var cellMod = modifier
        .padding(1.5.dp)
        .clip(RoundedCornerShape(4.dp))
        .background(finalBgColor)
        .clickable(role = Role.Button, onClickLabel = "Ver detalle del dÃ­a") { onDayClick(date) }
        .semantics {
            contentDescription = "DÃ­a ${date.dayOfMonth}, ${if (isWork) "trabajo" else "libre"}" +
                (holidayName?.let { ", feriado $it" } ?: "") +
                if (isSelected) ", seleccionado" else ""
        }
    if (isSelected) {
        cellMod = cellMod.border(3.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(4.dp))
    } else if (isToday) {
        cellMod = cellMod.border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(4.dp))
    }

    Box(
        modifier = cellMod,
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = 4.dp)
        ) {
            Text(
                text = date.dayOfMonth.toString(),
                fontWeight = if (isToday) FontWeight.ExtraBold else FontWeight.SemiBold,
                color = finalTextColor,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center
            )

            // Grid minimalista: solo dot de feriado.
            if (hasHolidayDot) {
                Row(
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    DotIndicator(MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun DotIndicator(color: Color) {
    Box(
        modifier = Modifier
            .size(5.dp)
            .padding(horizontal = 0.5.dp)
            .clip(CircleShape)
            .background(color)
    )
}

@Composable
fun CalendarColorLegend(config: ShiftConfig, modifier: Modifier = Modifier) {
    val workColor = remember(config.workColorArgb) { Color(config.workColorArgb) }
    val freeColor = remember(config.freeColorArgb) { Color(config.freeColorArgb) }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp, horizontal = 12.dp)
            .background(MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(6.dp))
            .padding(8.dp),
        horizontalArrangement = Arrangement.SpaceAround,
        verticalAlignment = Alignment.CenterVertically
    ) {
        LegendItem(name = config.workLabel, color = workColor)
        LegendItem(name = config.freeLabel, color = freeColor)
        LegendItem(name = "Feriado", color = MaterialTheme.colorScheme.error)
    }
}

@Composable
fun LegendItem(name: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(color)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(text = name, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
internal fun DayDetailPanel(
    selectedDate: LocalDate,
    config: ShiftConfig,
    onRequestClose: () -> Unit,
    modifier: Modifier = Modifier.height(320.dp),
    enableSwipeToClose: Boolean = true,
    scrollEnabled: Boolean = true
) {
    val dayOfWeekName = remember(selectedDate) {
        selectedDate.dayOfWeek.getDisplayName(TextStyle.FULL, localeCR)
            .replaceFirstChar { it.titlecase() }
    }
    val formattedFullDate = remember(selectedDate, dayOfWeekName) {
        "$dayOfWeekName, ${selectedDate.dayOfMonth} de ${
            selectedDate.month.getDisplayName(TextStyle.FULL, localeCR)
        } ${selectedDate.year}"
    }

    val rotaStatus = remember(selectedDate, config.workDays, config.freeDays, config.referenceDate, config.referenceType, config.workLabel, config.freeLabel) {
        ShiftCalculator.calculateStatus(selectedDate, config)
    }
    val isWork = rotaStatus.isWorkDay

    val holidayName = remember(selectedDate) { CRHolidayConfig.getHolidayForDate(selectedDate) }
    var totalDragAmount by remember { mutableFloatStateOf(0f) }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("day_detail_panel")
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .then(
                if (enableSwipeToClose) {
                    Modifier.pointerInput(Unit) {
                        detectVerticalDragGestures(
                            onDragStart = { totalDragAmount = 0f },
                            onDragCancel = { totalDragAmount = 0f },
                            onDragEnd = {
                                if (totalDragAmount > 80f) {
                                    onRequestClose()
                                }
                                totalDragAmount = 0f
                            },
                            onVerticalDrag = { change, dragAmount ->
                                if (dragAmount > 0f) change.consume()
                                totalDragAmount += dragAmount
                            }
                        )
                    }
                } else {
                    Modifier
                }
            ),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        shape = RoundedCornerShape(12.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 44.dp, height = 4.dp)
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f))
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Start,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = formattedFullDate,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(vertical = 4.dp))

            val scrollState = rememberScrollState()
            val scrollMod = if (scrollEnabled) Modifier.verticalScroll(scrollState) else Modifier
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .then(scrollMod),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Rota turn status: sin border (capa extra de dibujo por frame).
                val badgeColor = remember(isWork, config.workColorArgb, config.freeColorArgb) {
                    if (isWork) Color(config.workColorArgb) else Color(config.freeColorArgb)
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(badgeColor.copy(alpha = 0.15f), shape = RoundedCornerShape(8.dp))
                        .padding(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(badgeColor)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isWork) config.workLabel.uppercase(localeCR) else config.freeLabel.uppercase(localeCR),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = rotaStatus.summary,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                // Costa Rica Holidays trigger (sin BorderStroke: capta GPU por tarjeta).
                if (holidayName != null) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                        shape = RoundedCornerShape(8.dp),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Star,
                                contentDescription = "Feriado Oficial CR",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "Feriado Oficial de Costa Rica",
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                                Text(
                                    text = holidayName,
                                    fontWeight = FontWeight.ExtraBold,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}


@Composable
fun MonthYearSelectorDialog(
    initialMonth: YearMonth,
    onDismiss: () -> Unit,
    onMonthSelected: (YearMonth) -> Unit
) {
    var selectedYear by remember { mutableIntStateOf(initialMonth.year) }
    val monthsShort = listOf(
        "Ene", "Feb", "Mar", "Abr", "May", "Jun",
        "Jul", "Ago", "Sep", "Oct", "Nov", "Dic"
    )

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            tonalElevation = 6.dp,
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 400.dp)
                .padding(16.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Header: < Year >
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { selectedYear-- }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "AÃ±o Anterior"
                        )
                    }
                    Text(
                        text = selectedYear.toString(),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    IconButton(onClick = { selectedYear++ }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "AÃ±o Siguiente"
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Grid 3 columns x 4 rows
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    for (row in 0 until 4) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            for (col in 0 until 3) {
                                val monthIndex = row * 3 + col
                                val isCurrentSelection = initialMonth.year == selectedYear && initialMonth.monthValue == (monthIndex + 1)
                                
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(1.5f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(
                                            if (isCurrentSelection) MaterialTheme.colorScheme.primaryContainer
                                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                        )
                                        .clickable(role = Role.Button, onClickLabel = "Elegir mes") {
                                            onMonthSelected(YearMonth.of(selectedYear, monthIndex + 1))
                                        }
                                        .border(
                                            width = if (isCurrentSelection) 2.dp else 0.dp,
                                            color = if (isCurrentSelection) MaterialTheme.colorScheme.primary else Color.Transparent,
                                            shape = RoundedCornerShape(8.dp)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = monthsShort[monthIndex],
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (isCurrentSelection) MaterialTheme.colorScheme.onPrimaryContainer
                                                else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Regresar", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}
