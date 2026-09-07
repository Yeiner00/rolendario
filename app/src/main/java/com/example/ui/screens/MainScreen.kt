package com.example.ui.screens

import android.app.TimePickerDialog
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.platform.LocalContext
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.entity.CustomPayDate
import com.example.data.entity.ShiftConfig
import com.example.data.entity.UserEvent
import com.example.ui.calendar.CENTER_PAGE
import com.example.ui.calendar.DayPanelAnchor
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
import kotlin.math.roundToInt

private val localeCR = Locale.Builder().setLanguage("es").setRegion("CR").build()

internal data class CalendarDateIndex(
    val payDateLabelsByDate: Map<String, List<CustomPayDate>>,
    val localEventsByDate: Map<String, List<UserEvent>>,
    val googleEventsByDate: Map<String, List<UserEvent>>,
    val paydayDates: Set<String>,
    val localEventDates: Set<String>,
    val googleEventDates: Set<String>
)

private data class CalendarDayMarkers(
    val holidayName: String?,
    val hasPayday: Boolean,
    val hasUserEvents: Boolean,
    val hasGCalEvents: Boolean
)

private data class CalendarVisibleDay(
    val date: LocalDate,
    val isWorkDay: Boolean,
    val markers: CalendarDayMarkers
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun MainScreen(
    viewModel: MainViewModel,
    onNavigateToSettings: () -> Unit,
    onNavigateToCalculator: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentMonth by viewModel.currentMonth.collectAsStateWithLifecycle()
    val selectedDate by viewModel.selectedDate.collectAsStateWithLifecycle()
    val config by viewModel.shiftConfig.collectAsStateWithLifecycle()
    val allEvents by viewModel.allEvents.collectAsStateWithLifecycle()
    val allPayDates by viewModel.allPayDates.collectAsStateWithLifecycle()
    val calendarDateIndex = remember(allEvents, allPayDates) {
        val localEventsByDate = allEvents
            .filter { it.id != -999 }
            .groupBy { it.date }
        val googleEventsByDate = allEvents
            .filter { it.id == -999 }
            .groupBy { it.date }
        val payDateLabelsByDate = allPayDates.groupBy { it.date }

        CalendarDateIndex(
            payDateLabelsByDate = payDateLabelsByDate,
            localEventsByDate = localEventsByDate,
            googleEventsByDate = googleEventsByDate,
            paydayDates = payDateLabelsByDate.keys,
            localEventDates = localEventsByDate.keys,
            googleEventDates = googleEventsByDate.keys
        )
    }

    var showAddEventDialog by remember { mutableStateOf(false) }
    var showMonthSelectorDialog by remember { mutableStateOf(false) }
    var isDayPanelVisible by rememberSaveable { mutableStateOf(true) }
    val anchorMonth = remember { currentMonth }
    val pagerState = rememberPagerState(
        initialPage = CENTER_PAGE + pagesBetween(anchorMonth, currentMonth),
        pageCount = { Int.MAX_VALUE }
    )
    LaunchedEffect(pagerState.settledPage) {
        val settledMonth = monthForPage(anchorMonth, pagerState.settledPage)
        if (settledMonth != currentMonth) viewModel.selectMonth(settledMonth)
    }
    LaunchedEffect(currentMonth) {
        val expected = monthForPage(anchorMonth, pagerState.settledPage)
        if (currentMonth != expected) {
            val target = pagerState.settledPage + pagesBetween(expected, currentMonth)
            pagerState.animateScrollToPage(target)
        }
    }

    val fabPadding = if (isDayPanelVisible) 0.dp else 64.dp

    // Draggable day-panel state, hoisted above Scaffold so the FAB (Task 3) can
    // read the anchor later. Anchors are installed from BoxWithConstraints below.
    val density = LocalDensity.current
    val panelScope = rememberCoroutineScope()
    val panelDragState = remember(density) {
        AnchoredDraggableState(
            initialValue = DayPanelAnchor.Normal,
            positionalThreshold = { distance -> distance * 0.5f },
            velocityThreshold = { with(density) { 100.dp.toPx() } },
            snapAnimationSpec = tween(),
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
    // Task 3: phone-only interplay. Tablet never drags so this stays Normal
    // there and the FAB remains visible.
    val isPanelExpanded = panelDragState.currentValue == DayPanelAnchor.Expanded ||
        panelDragState.settledValue == DayPanelAnchor.Expanded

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
                            Text(
                                text = "${currentMonth.month.getDisplayName(TextStyle.FULL, localeCR).replaceFirstChar { it.titlecase() }} ${currentMonth.year}",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleLarge
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Filled.ArrowDropDown,
                                contentDescription = "Seleccionar Mes/Año",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        AnimatedVisibility(
                            visible = currentMonth != YearMonth.now(),
                            enter = fadeIn(),
                            exit = fadeOut()
                        ) {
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
                                        contentDescription = "Volver al día de hoy",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                },
                actions = {
                    IconButton(
                        onClick = onNavigateToCalculator,
                        modifier = Modifier.testTag("calculator_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.WbSunny,
                            contentDescription = "Calculadora Vacaciones",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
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
        floatingActionButton = {
            if (!isPanelExpanded) {
                FloatingActionButton(
                    onClick = { showAddEventDialog = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .navigationBarsPadding()
                        .padding(bottom = fabPadding)
                        .testTag("add_event_fab")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Agregar Anotación")
                }
            }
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
                        beyondViewportPageCount = 1,
                        modifier = Modifier.weight(1.2f).fillMaxHeight().testTag("month_pager")
                    ) { page ->
                        val month = monthForPage(anchorMonth, page)
                        CalendarDaysGrid(
                            currentMonth = month,
                            selectedDate = selectedDate,
                            config = config,
                            dateIndex = calendarDateIndex,
                            isExpanded = true,
                            showHolidayLabels = !isDayPanelVisible,
                            onDayClick = { date -> viewModel.selectDate(date) },
                            onPrevMonth = { viewModel.prevMonth() },
                            onNextMonth = { viewModel.nextMonth() },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Column(modifier = Modifier.weight(0.9f).fillMaxHeight().verticalScroll(rememberScrollState())) {
                        CalendarColorLegend(config = config, modifier = Modifier)
                        Spacer(modifier = Modifier.height(4.dp))
                        DayDetailPanel(
                            selectedDate = selectedDate,
                            config = config,
                            dateIndex = calendarDateIndex,
                            onDeleteEvent = { viewModel.deleteEvent(it) },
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
                beyondViewportPageCount = 1,
                modifier = Modifier.weight(1f).fillMaxWidth().testTag("month_pager")
            ) { page ->
                val month = monthForPage(anchorMonth, page)
                CalendarDaysGrid(
                    currentMonth = month,
                    selectedDate = selectedDate,
                    config = config,
                    dateIndex = calendarDateIndex,
                    isExpanded = true,
                    showHolidayLabels = !isDayPanelVisible,
                    onDayClick = { date -> viewModel.selectDate(date) },
                    onPrevMonth = { viewModel.prevMonth() },
                    onNextMonth = { viewModel.nextMonth() },
                    modifier = Modifier.fillMaxSize()
                )
            }

            CalendarColorLegend(
                config = config,
                modifier = Modifier
            )

            Spacer(modifier = Modifier.height(4.dp))

            // Draggable day panel: height follows the finger, snaps to
            // Hidden (48dp) / Normal (320dp) / Expanded (70% of height).
            // The month pager above uses weight(1f), so it shrinks/grows live.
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
            val panelHeight = if (panelDragState.offset.isNaN()) {
                320.dp
            } else {
                with(density) { panelDragState.requireOffset().roundToInt().toDp() }
            }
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
                        dateIndex = calendarDateIndex,
                        onDeleteEvent = { viewModel.deleteEvent(it) },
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
            } // close phone Column
        } // close else
        } // close BoxWithConstraints

        if (showAddEventDialog) {
            AddEventDialog(
                selectedDate = selectedDate,
                onDismiss = { showAddEventDialog = false },
                onSave = { title, desc, time, reminder ->
                    viewModel.addEvent(title, desc, selectedDate.toString(), time, reminder)
                    showAddEventDialog = false
                }
            )
        }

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

@Composable
private fun CalendarDaysGrid(
    currentMonth: YearMonth,
    selectedDate: LocalDate,
    config: ShiftConfig,
    dateIndex: CalendarDateIndex,
    isExpanded: Boolean,
    showHolidayLabels: Boolean,
    onDayClick: (LocalDate) -> Unit,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    modifier: Modifier = Modifier
) {
    val daysOfWeek = remember { listOf("Dom", "Lun", "Mar", "Mié", "Jue", "Vie", "Sáb") }
    val today = LocalDate.now()
    val visibleDays = remember(currentMonth, config, dateIndex) {
        val firstDay = LocalDate.of(currentMonth.year, currentMonth.month, 1)
        val startOfWeekOffset = firstDay.dayOfWeek.value % 7
        val startGridDate = firstDay.minusDays(startOfWeekOffset.toLong())

        List(42) { index ->
            val date = startGridDate.plusDays(index.toLong())
            val dateKey = date.toString()
            val holidayName = CRHolidayConfig.getHolidayForDate(date)
            CalendarVisibleDay(
                date = date,
                isWorkDay = ShiftCalculator.calculateStatus(date, config).isWorkDay,
                markers = CalendarDayMarkers(
                    holidayName = holidayName,
                    hasPayday = dateKey in dateIndex.paydayDates,
                    hasUserEvents = dateKey in dateIndex.localEventDates,
                    hasGCalEvents = dateKey in dateIndex.googleEventDates
                )
            )
        }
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
                    val day = visibleDays[row * 7 + col]
                    key(day.date, day.isWorkDay, day.markers) {
                    CalendarDayCell(
                        date = day.date,
                        currentMonth = currentMonth,
                        selectedDate = selectedDate,
                        today = today,
                        config = config,
                        isWork = day.isWorkDay,
                        markers = day.markers,
                        showHolidayLabels = showHolidayLabels,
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
    selectedDate: LocalDate,
    today: LocalDate,
    config: ShiftConfig,
    isWork: Boolean,
    markers: CalendarDayMarkers,
    showHolidayLabels: Boolean,
    onDayClick: (LocalDate) -> Unit,
    modifier: Modifier = Modifier
) {
    val isCurrentMonth = date.month == currentMonth.month && date.year == currentMonth.year
    val isSelected = date == selectedDate
    val isToday = date == today
    val dayBgColor = if (isWork) Color(config.workColorArgb) else Color(config.freeColorArgb)
    val finalBgColor = if (isCurrentMonth) dayBgColor else dayBgColor.copy(alpha = 0.35f)
    // Contrast-aware text: pick black/white by background luminance so user-chosen
    // rol colors (reds, yellows, dark greens) always stay readable.
    val textColor = if (dayBgColor.luminance() > 0.5f) Color(0xFF1A1A1A) else Color.White
    val finalTextColor = if (isCurrentMonth) textColor else textColor.copy(alpha = 0.5f)
    val hasHolidayLabel = showHolidayLabels && markers.holidayName != null
    val hasHolidayDot = !showHolidayLabels && markers.holidayName != null
    val hasCompactMarkers = hasHolidayDot ||
        (markers.hasPayday && config.showPayDates) ||
        markers.hasUserEvents ||
        markers.hasGCalEvents

    Box(
        modifier = modifier
            .padding(1.5.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(finalBgColor)
            .clickable(role = Role.Button, onClickLabel = "Ver detalle del día") { onDayClick(date) }
            .semantics {
                contentDescription = "Día ${date.dayOfMonth}, ${if (isWork) "trabajo" else "libre"}" +
                    (markers.holidayName?.let { ", feriado $it" } ?: "") +
                    if (isSelected) ", seleccionado" else ""
            }
            .border(
                width = if (isSelected) 3.dp else if (isToday) 1.dp else 0.dp,
                color = if (isSelected) MaterialTheme.colorScheme.primary else if (isToday) MaterialTheme.colorScheme.outline else Color.Transparent,
                shape = RoundedCornerShape(4.dp)
            ),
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

            if (hasHolidayLabel) {
                HolidayLabel(text = markers.holidayName.orEmpty())
            }

            if (hasCompactMarkers) {
                Row(
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (hasHolidayDot) DotIndicator(MaterialTheme.colorScheme.error)
                    if (markers.hasPayday && config.showPayDates) {
                        when (config.payDateIndicatorStyle) {
                            "DOLLAR" -> Text(
                                text = "$",
                                color = MaterialTheme.colorScheme.tertiary,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 0.5.dp)
                            )
                            "BILL" -> Text(
                            text = "💵",
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(horizontal = 0.5.dp)
                            )
                            else -> DotIndicator(MaterialTheme.colorScheme.tertiary)
                        }
                    }
                    if (markers.hasUserEvents) DotIndicator(MaterialTheme.colorScheme.primary)
                    if (markers.hasGCalEvents) DotIndicator(MaterialTheme.colorScheme.secondary)
                }
            }
        }
    }
}

@Composable
private fun HolidayLabel(text: String) {
    Text(
        text = text,
        color = MaterialTheme.colorScheme.onErrorContainer,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth(0.92f)
            .clip(RoundedCornerShape(3.dp))
            .background(MaterialTheme.colorScheme.errorContainer)
            .padding(horizontal = 3.dp, vertical = 1.dp)
    )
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
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp, horizontal = 12.dp)
            .background(MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(6.dp))
            .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant, shape = RoundedCornerShape(6.dp))
            .padding(8.dp),
        horizontalArrangement = Arrangement.SpaceAround,
        verticalAlignment = Alignment.CenterVertically
    ) {
        LegendItem(name = config.workLabel, color = Color(config.workColorArgb))
        LegendItem(name = config.freeLabel, color = Color(config.freeColorArgb))
        LegendItem(name = "Feriado", color = MaterialTheme.colorScheme.error)
        if (config.showPayDates) {
            when (config.payDateIndicatorStyle) {
                "DOLLAR" -> TextLegendItem(name = "Pago", text = "$", color = MaterialTheme.colorScheme.tertiary)
                "BILL" -> TextLegendItem(name = "Pago", text = "💵")
                else -> LegendItem(name = "Pago", color = MaterialTheme.colorScheme.tertiary)
            }
        }
    }
}

@Composable
fun TextLegendItem(name: String, text: String, color: Color = Color.Unspecified) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = if (color != Color.Unspecified) color else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.width(10.dp),
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(text = name, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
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
private fun CollapsedDayPanelHandle(
    onOpenPanel: () -> Unit,
    modifier: Modifier = Modifier
) {
    var totalDragAmount by remember { mutableFloatStateOf(0f) }

    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .padding(horizontal = 8.dp, vertical = 2.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(role = Role.Button, onClickLabel = "Mostrar detalle del día") { onOpenPanel() }
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragStart = { totalDragAmount = 0f },
                    onDragCancel = { totalDragAmount = 0f },
                    onDragEnd = {
                        if (totalDragAmount < -60f) {
                            onOpenPanel()
                        }
                        totalDragAmount = 0f
                    },
                    onVerticalDrag = { change, dragAmount ->
                        if (dragAmount < 0f) change.consume()
                        totalDragAmount += dragAmount
                    }
                )
            }
            .testTag("day_panel_handle"),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(width = 44.dp, height = 4.dp)
                .clip(RoundedCornerShape(50))
                .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f))
        )
    }
}

@Composable
internal fun DayDetailPanel(
    selectedDate: LocalDate,
    config: ShiftConfig,
    dateIndex: CalendarDateIndex,
    onDeleteEvent: (UserEvent) -> Unit,
    onRequestClose: () -> Unit,
    modifier: Modifier = Modifier.height(320.dp),
    enableSwipeToClose: Boolean = true,
    scrollEnabled: Boolean = true
) {
    val dayOfWeekName = selectedDate.dayOfWeek.getDisplayName(TextStyle.FULL, localeCR)
        .replaceFirstChar { it.titlecase() }
    val formattedFullDate = "$dayOfWeekName, ${selectedDate.dayOfMonth} de ${
        selectedDate.month.getDisplayName(TextStyle.FULL, localeCR)
    } ${selectedDate.year}"

    val rotaStatus = ShiftCalculator.calculateStatus(selectedDate, config)
    val isWork = rotaStatus.isWorkDay

    val holidayName = CRHolidayConfig.getHolidayForDate(selectedDate)
    val selectedDateKey = selectedDate.toString()
    val payDatesOnDay = if (config.showPayDates) {
        dateIndex.payDateLabelsByDate[selectedDateKey].orEmpty()
    } else {
        emptyList()
    }
    val eventsOnDay = remember(selectedDateKey, dateIndex) {
        dateIndex.localEventsByDate[selectedDateKey].orEmpty() + dateIndex.googleEventsByDate[selectedDateKey].orEmpty()
    }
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
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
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
                // Rota turn status card
                val badgeColor = if (isWork) Color(config.workColorArgb) else Color(config.freeColorArgb)

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(badgeColor.copy(alpha = 0.15f), shape = RoundedCornerShape(8.dp))
                        .border(1.dp, badgeColor.copy(alpha = 0.3f), shape = RoundedCornerShape(8.dp))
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

                // Costa Rica Holidays trigger
                if (holidayName != null) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
                        shape = RoundedCornerShape(8.dp),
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

                // Costa Rica Pay dates trigger
                payDatesOnDay.forEach { payDate ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.4f)),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Star,
                                contentDescription = "Pago de Salarios",
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "Fecha de Pago de Salarios (2026)",
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                                Text(
                                    text = payDate.label,
                                    fontWeight = FontWeight.Black,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                        }
                    }
                }

                // Custom annotations loop
                if (eventsOnDay.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DateRange,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Sin anotaciones para este día",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    Text(
                        text = "Anotaciones y Recordatorios",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 4.dp, bottom = 4.dp)
                    )

                    eventsOnDay.forEach { event ->
                        val isGCal = event.id == -999
                        val itemBorderColor = if (isGCal) MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                        val itemBgColor = if (isGCal) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f) else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(itemBgColor, shape = RoundedCornerShape(8.dp))
                                .border(1.dp, itemBorderColor, shape = RoundedCornerShape(8.dp))
                                .padding(8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = if (isGCal) Icons.Filled.Star else Icons.Filled.Info,
                                        contentDescription = if (isGCal) "Evento de Google Calendar" else "Anotación local",
                                        tint = if (isGCal) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = event.title,
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (event.time.isNotEmpty()) {
                                    Text(
                                        text = "Hora: ${event.time}",
                                        fontWeight = FontWeight.SemiBold,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (event.description.isNotEmpty()) {
                                    Text(
                                        text = event.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (!isGCal) {
                                IconButton(onClick = { onDeleteEvent(event) }) {
                                    Icon(
                                        imageVector = Icons.Filled.Delete,
                                        contentDescription = "Borrar evento",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun AddEventDialog(
    selectedDate: LocalDate,
    onDismiss: () -> Unit,
    onSave: (title: String, desc: String, time: String, reminderMin: Int) -> Unit
) {
    val context = LocalContext.current
    var title by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var time by remember { mutableStateOf("") }
    var selectedReminder by remember { mutableIntStateOf(-1) } // -1 = None
    var reminderExpanded by remember { mutableStateOf(false) }

    val reminderOptions = listOf(
        Pair("Sin Recordatorio", -1),
        Pair("En el momento", 0),
        Pair("10 Minutos antes", 10),
        Pair("30 Minutos antes", 30),
        Pair("1 Hora antes", 60),
        Pair("1 Día antes", 1440),
        Pair("2 Días antes", 2880)
    )

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
                .heightIn(max = 560.dp)
                .imePadding()
                .navigationBarsPadding(),
            shape = RoundedCornerShape(12.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(16.dp)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Añadir Anotación",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "Para el: ${selectedDate.dayOfMonth}/${selectedDate.monthValue}/${selectedDate.year}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Título") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("event_title_input")
                )

                OutlinedTextField(
                    value = desc,
                    onValueChange = { desc = it },
                    label = { Text("Descripción opcional") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )

                // Time picker button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (time.isEmpty()) "Hora no especificada" else "Hora: $time",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Button(
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                        shape = RoundedCornerShape(8.dp),
                        onClick = {
                            val dialog = TimePickerDialog(
                                context,
                                { _, hour, minute ->
                                    val formatted = String.format(localeCR, "%02d:%02d", hour, minute)
                                    time = formatted
                                },
                                12,
                                0,
                                true
                            )
                            dialog.show()
                        }
                    ) {
                        Text("Elegir Hora", color = MaterialTheme.colorScheme.onSecondary)
                    }
                }

                // Reminders Dropdown section
                Text(
                    text = "Notificación push anticipada:",
                    fontWeight = FontWeight.Medium,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                ExposedDropdownMenuBox(
                    expanded = reminderExpanded,
                    onExpandedChange = { reminderExpanded = !reminderExpanded }
                ) {
                    OutlinedTextField(
                        value = reminderOptions.first { it.second == selectedReminder }.first,
                        onValueChange = {},
                        readOnly = true,
                        singleLine = true,
                        label = { Text("Recordatorio") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = reminderExpanded) },
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = reminderExpanded,
                        onDismissRequest = { reminderExpanded = false }
                    ) {
                        reminderOptions.forEach { opt ->
                            DropdownMenuItem(
                                text = { Text(opt.first) },
                                onClick = {
                                    selectedReminder = opt.second
                                    reminderExpanded = false
                                }
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Regresar")
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { if (title.isNotEmpty()) onSave(title, desc, time, selectedReminder) },
                        enabled = title.isNotEmpty(),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("Guardar")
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
                            contentDescription = "Año Anterior"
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
                            contentDescription = "Año Siguiente"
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
