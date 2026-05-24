package com.example.ui.screens

import android.app.TimePickerDialog
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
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
import com.example.ui.viewmodel.MainViewModel
import com.example.utils.CRHolidayConfig
import com.example.utils.ShiftCalculator
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.*

private val localeCR = Locale.Builder().setLanguage("es").setRegion("CR").build()

@OptIn(ExperimentalMaterial3Api::class)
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

    var showAddEventDialog by remember { mutableStateOf(false) }
    var showMonthSelectorDialog by remember { mutableStateOf(false) }
    var isDayPanelVisible by remember { mutableStateOf(true) }

    val fabPadding by animateDpAsState(
        targetValue = if (isDayPanelVisible) 0.dp else 64.dp,
        animationSpec = tween(durationMillis = 300),
        label = "fab_padding"
    )

    // Close and open day panel reactively when selecting calendar date
    LaunchedEffect(selectedDate) {
        isDayPanelVisible = true
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { showMonthSelectorDialog = true }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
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
        },
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                AnimatedContent(
                    targetState = currentMonth,
                    transitionSpec = {
                        if (targetState.isAfter(initialState)) {
                            // Siguiente mes: de derecha a izquierda con desvanecimiento
                            (slideInHorizontally { width -> width } + fadeIn(animationSpec = tween(250)))
                                .togetherWith(slideOutHorizontally { width -> -width } + fadeOut(animationSpec = tween(250)))
                        } else {
                            // Mes anterior: de izquierda a derecha con desvanecimiento
                            (slideInHorizontally { width -> -width } + fadeIn(animationSpec = tween(250)))
                                .togetherWith(slideOutHorizontally { width -> width } + fadeOut(animationSpec = tween(250)))
                        }
                    },
                    label = "calendar_month_transition",
                    modifier = Modifier.fillMaxSize()
                ) { month ->
                    CalendarDaysGrid(
                        currentMonth = month,
                        selectedDate = selectedDate,
                        config = config,
                        allEvents = allEvents,
                        allPayDates = allPayDates,
                        isExpanded = true,
                        onDayClick = { date -> viewModel.selectDate(date) },
                        onPrevMonth = { viewModel.prevMonth() },
                        onNextMonth = { viewModel.nextMonth() },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            CalendarColorLegend(
                config = config,
                modifier = Modifier
            )

            Spacer(modifier = Modifier.height(4.dp))

            // Expandable bottom day panel
            AnimatedVisibility(
                visible = isDayPanelVisible,
                enter = expandVertically(animationSpec = tween(300)) + fadeIn(animationSpec = tween(300)),
                exit = shrinkVertically(animationSpec = tween(300)) + fadeOut(animationSpec = tween(300)),
                modifier = Modifier.fillMaxWidth()
            ) {
                DayDetailPanel(
                    selectedDate = selectedDate,
                    config = config,
                    allEvents = allEvents,
                    allPayDates = allPayDates,
                    onDeleteEvent = { viewModel.deleteEvent(it) },
                    onClosePanel = { isDayPanelVisible = false }
                )
            }
        }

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
fun CalendarDaysGrid(
    currentMonth: YearMonth,
    selectedDate: LocalDate,
    config: ShiftConfig,
    allEvents: List<UserEvent>,
    allPayDates: List<CustomPayDate>,
    isExpanded: Boolean,
    onDayClick: (LocalDate) -> Unit,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    modifier: Modifier = Modifier
) {
    val daysOfWeek = listOf("Dom", "Lun", "Mar", "Mié", "Jue", "Vie", "Sáb")
    var totalDragAmount by remember(currentMonth) { mutableFloatStateOf(0f) }

    Column(
        modifier = modifier
            .padding(horizontal = 4.dp)
            .pointerInput(currentMonth) {
                detectHorizontalDragGestures(
                    onDragStart = { totalDragAmount = 0f },
                    onDragEnd = {
                        if (totalDragAmount > 100f) {
                            onPrevMonth()
                        } else if (totalDragAmount < -100f) {
                            onNextMonth()
                        }
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        totalDragAmount += dragAmount
                    }
                )
            }
    ) {
        // Week days row
        Row(modifier = Modifier.fillMaxWidth()) {
            daysOfWeek.forEach { day ->
                Text(
                    text = day,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        // Calculations for 42 slots grid
        val firstDay = LocalDate.of(currentMonth.year, currentMonth.month, 1)
        val startOfWeekOffset = firstDay.dayOfWeek.value % 7 // standard: sunday index = 0, monday = 1, ...
        val startGridDate = firstDay.minusDays(startOfWeekOffset.toLong())

        var dateCursor = startGridDate

        for (_row in 0 until 6) {
            val rowModifier = if (isExpanded) {
                Modifier.weight(1f).fillMaxWidth()
            } else {
                Modifier.fillMaxWidth()
            }
            Row(modifier = rowModifier) {
                for (_col in 0 until 7) {
                    val currentCellDate = dateCursor
                    val isCurrentMonth = currentCellDate.month == currentMonth.month && currentCellDate.year == currentMonth.year
                    val isSelected = currentCellDate == selectedDate
                    val isToday = currentCellDate == LocalDate.now()

                    val rotaStatus = ShiftCalculator.calculateStatus(currentCellDate, config)
                    val isWork = rotaStatus.isWorkDay

                    // Custom configured colors
                    val dayBgColor = if (isWork) Color(config.workColorArgb) else Color(config.freeColorArgb)
                    // Visual filters: render outer month cells with faded colors
                    val finalBgColor = if (isCurrentMonth) dayBgColor else dayBgColor.copy(alpha = 0.35f)
                    val textColor = if (isWork) Color.White else Color(0xFF1A1A1A)
                    val finalTextColor = if (isCurrentMonth) textColor else textColor.copy(alpha = 0.5f)

                    // Event statuses checking
                    val hasHoliday = CRHolidayConfig.getHolidayForDate(currentCellDate) != null
                    val hasPayday = allPayDates.any { it.date == currentCellDate.toString() }
                    val hasUserEvents = allEvents.any { it.date == currentCellDate.toString() && it.id != -999 }
                    val hasGCalEvents = allEvents.any { it.date == currentCellDate.toString() && it.id == -999 }

                    val cellModifier = if (isExpanded) {
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    } else {
                        Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                    }

                    Box(
                        modifier = cellModifier
                            .padding(1.5.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(finalBgColor)
                            .clickable { onDayClick(currentCellDate) }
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
                            // Date text
                            Text(
                                text = currentCellDate.dayOfMonth.toString(),
                                fontWeight = if (isToday) FontWeight.ExtraBold else FontWeight.SemiBold,
                                color = finalTextColor,
                                fontSize = 14.sp,
                                textAlign = TextAlign.Center
                            )

                            // Row of dot indicators
                            Row(
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                if (hasHoliday) {
                                    Box(
                                        modifier = Modifier
                                            .size(5.dp)
                                            .padding(horizontal = 0.5.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFFD32F2F)) // Red for holiday
                                    )
                                }
                                if (hasPayday && config.showPayDates) {
                                    when (config.payDateIndicatorStyle) {
                                        "DOLLAR" -> {
                                            Text(
                                                text = "$",
                                                color = Color(0xFFFFB300),
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 0.5.dp)
                                            )
                                        }
                                        "BILL" -> {
                                            Text(
                                                text = "💵",
                                                fontSize = 10.sp,
                                                modifier = Modifier.padding(horizontal = 0.5.dp)
                                            )
                                        }
                                        else -> {
                                            Box(
                                                modifier = Modifier
                                                    .size(5.dp)
                                                    .padding(horizontal = 0.5.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(0xFFFFB300)) // Gold/Yellow for payday
                                            )
                                        }
                                    }
                                }
                                if (hasUserEvents) {
                                    Box(
                                        modifier = Modifier
                                            .size(5.dp)
                                            .padding(horizontal = 0.5.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFF2196F3)) // Blue for user local notes
                                    )
                                }
                                if (hasGCalEvents) {
                                    Box(
                                        modifier = Modifier
                                            .size(5.dp)
                                            .padding(horizontal = 0.5.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFF9C27B0)) // Purple for device GCal events
                                    )
                                }
                            }
                        }
                    }

                    dateCursor = dateCursor.plusDays(1)
                }
            }
        }
    }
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
        LegendItem(name = "Feriado", color = Color(0xFFD32F2F))
        if (config.showPayDates) {
            when (config.payDateIndicatorStyle) {
                "DOLLAR" -> TextLegendItem(name = "Pago", text = "$", color = Color(0xFFFFB300))
                "BILL" -> TextLegendItem(name = "Pago", text = "💵")
                else -> LegendItem(name = "Pago", color = Color(0xFFFFB300))
            }
        }
    }
}

@Composable
fun TextLegendItem(name: String, text: String, color: Color = Color.Unspecified) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = text,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = if (color != Color.Unspecified) color else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.width(10.dp),
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(text = name, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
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
        Text(text = name, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
fun DayDetailPanel(
    selectedDate: LocalDate,
    config: ShiftConfig,
    allEvents: List<UserEvent>,
    allPayDates: List<CustomPayDate>,
    onDeleteEvent: (UserEvent) -> Unit,
    onClosePanel: () -> Unit
) {
    val dayOfWeekName = selectedDate.dayOfWeek.getDisplayName(TextStyle.FULL, localeCR)
        .replaceFirstChar { it.titlecase() }
    val formattedFullDate = "$dayOfWeekName, ${selectedDate.dayOfMonth} de ${
        selectedDate.month.getDisplayName(TextStyle.FULL, localeCR)
    } ${selectedDate.year}"

    val rotaStatus = ShiftCalculator.calculateStatus(selectedDate, config)
    val isWork = rotaStatus.isWorkDay

    val holidayName = CRHolidayConfig.getHolidayForDate(selectedDate)
    val payDatesOnDay = allPayDates.filter { it.date == selectedDate.toString() }
    val eventsOnDay = allEvents.filter { it.date == selectedDate.toString() }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(280.dp)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        shape = RoundedCornerShape(12.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            // Close header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = formattedFullDate,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                IconButton(onClick = onClosePanel) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Cerrar panel",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(vertical = 4.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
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
                            color = if (isWork) Color(config.workColorArgb) else MaterialTheme.colorScheme.onSurfaceVariant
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
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFFDE8E8)),
                        border = BorderStroke(1.dp, Color(0xFFF8B4B4)),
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
                                tint = Color(0xFFC81E1E),
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "Feriado Oficial de Costa Rica",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = Color(0xFF9B1C1C)
                                )
                                Text(
                                    text = holidayName,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 14.sp,
                                    color = Color(0xFFC81E1E)
                                )
                            }
                        }
                    }
                }

                // Costa Rica Pay dates trigger
                payDatesOnDay.forEach { payDate ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFFEF3C7)),
                        border = BorderStroke(1.dp, Color(0xFFFDE68A)),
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
                                tint = Color(0xFFB45309),
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "Fecha de Pago de Salarios (2026)",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = Color(0xFF78350F)
                                )
                                Text(
                                    text = payDate.label,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 14.sp,
                                    color = Color(0xFFB45309)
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
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 4.dp, bottom = 4.dp)
                    )

                    eventsOnDay.forEach { event ->
                        val isGCal = event.id == -999
                        val itemBorderColor = if (isGCal) Color(0xFFE1BEE7) else Color(0xFFBBDEFB)
                        val itemBgColor = if (isGCal) Color(0xFFF3E5F5) else Color(0xFFE3F2FD)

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
                                        contentDescription = null,
                                        tint = if (isGCal) Color(0xFF7B1FA2) else Color(0xFF1565C0),
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = event.title,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = Color.Black,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (event.time.isNotEmpty()) {
                                    Text(
                                        text = "Hora: ${event.time}",
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (event.description.isNotEmpty()) {
                                    Text(
                                        text = event.description,
                                        fontSize = 12.sp,
                                        color = Color(0xFF333333),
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
                                        tint = Color(0xFFC81E1E)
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
                    fontSize = 12.sp,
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
                            .menuAnchor()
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
                .width(320.dp)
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
                                        .clickable {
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
