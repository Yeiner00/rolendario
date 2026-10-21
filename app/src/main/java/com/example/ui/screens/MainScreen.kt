package com.example.ui.screens

import androidx.compose.animation.core.*
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.gestures.animateTo
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.painterResource
import com.example.R
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.anim.rememberReducedMotion
import com.example.ui.calendar.CENTER_PAGE
import com.example.ui.calendar.DayPanelAnchor
import com.example.ui.calendar.TOTAL_MONTH_PAGES
import com.example.ui.calendar.monthForPage
import com.example.ui.calendar.pagesBetween
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.NoteSaveState
import com.example.data.entity.DayNote
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun MainScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val currentMonth by viewModel.currentMonth.collectAsStateWithLifecycle()
    val selectedDate by viewModel.selectedDate.collectAsStateWithLifecycle()
    val config by viewModel.shiftConfig.collectAsStateWithLifecycle()
    val today by viewModel.today.collectAsStateWithLifecycle()
    val notesController = viewModel.notes
    val noteList by notesController.list.collectAsStateWithLifecycle()
    val noteSave by notesController.save.collectAsStateWithLifecycle()
    val notedDates by notesController.markedDates.collectAsStateWithLifecycle()
    var editorDate by rememberSaveable(viewModel) { mutableStateOf<String?>(null) }
    var editorId by rememberSaveable(viewModel) { mutableStateOf<String?>(null) }
    var editorText by rememberSaveable(viewModel) { mutableStateOf("") }
    var editorTime by rememberSaveable(viewModel) { mutableStateOf<String?>(null) }
    val notesForDate = if (noteList.date == selectedDate) noteList.notes else emptyList()
    val notesLoading = noteList.date != selectedDate || noteList.loading
    val addNote: () -> Unit = {
        notesController.reset()
        editorId = null; editorText = ""; editorTime = null; editorDate = selectedDate.toString()
    }
    val editNote: (DayNote) -> Unit = { note ->
        notesController.reset()
        editorId = note.id; editorText = note.text; editorTime = note.reminderTime; editorDate = note.date
    }
    LaunchedEffect(noteSave) {
        if (noteSave == NoteSaveState.Success) { editorDate = null; notesController.reset() }
    }
    androidx.lifecycle.compose.LifecycleResumeEffect(notesController) {
        notesController.restoreReminders()
        onPauseOrDispose { }
    }
    ObserveToday(viewModel)

    var showMonthSelectorDialog by remember(viewModel) { mutableStateOf(false) }
    var showOptionsMenu by remember(viewModel) { mutableStateOf(false) }
    var showThemePicker by rememberSaveable(viewModel) { mutableStateOf(false) }
    var settingsSection by rememberSaveable(viewModel) { mutableStateOf<SettingsSection?>(null) }
    val noteOpenRequest by viewModel.noteOpenRequest.collectAsStateWithLifecycle()
    LaunchedEffect(noteOpenRequest) {
        if (noteOpenRequest != null) {
            settingsSection = null; showThemePicker = false; showOptionsMenu = false
            viewModel.consumeNoteOpenRequest()
        }
    }
    // Callback estable: misma instancia entre recomposiciones -> el grid
    // puede skipear cuando sus otros params no cambian.
    val onDayClick = remember(viewModel) { { date: LocalDate -> viewModel.selectDate(date) } }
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
    val panelScope = rememberCoroutineScope()
    val panelDragState = remember(viewModel) {
        AnchoredDraggableState(initialValue = DayPanelAnchor.Normal)
    }
    val noteOpenSequence by viewModel.noteOpenSequence.collectAsStateWithLifecycle()
    LaunchedEffect(noteOpenSequence) {
        if (noteOpenSequence > 0) {
            editorDate = null
            snapshotFlow { panelDragState.anchors.positionOf(DayPanelAnchor.Normal) }
                .first { !it.isNaN() }
            panelDragState.animateTo(DayPanelAnchor.Normal, tween(if (reducedMotion) 0 else 150))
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
                                painter = painterResource(R.drawable.symbol_arrow_drop_down),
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
                                },
                                enabled = currentMonth != YearMonth.from(today) || selectedDate != today,
                                colors = IconButtonDefaults.iconButtonColors(contentColor = MaterialTheme.colorScheme.primary),
                                modifier = Modifier.testTag("today_button")
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.symbol_today),
                                    contentDescription = "Volver al día de hoy"
                                )
                            }
                        }
                    }
                },
                actions = {
                    Box {
                        IconButton(
                            onClick = { showOptionsMenu = true },
                            modifier = Modifier.testTag("more_options_button")
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.symbol_more_vert),
                                contentDescription = "Más opciones",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        DropdownMenu(
                            expanded = showOptionsMenu,
                            onDismissRequest = { showOptionsMenu = false },
                            modifier = Modifier.testTag("options_menu").semantics { testTagsAsResourceId = true }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Rol") },
                                leadingIcon = {
                                    Icon(painterResource(R.drawable.symbol_calendar_month), contentDescription = null)
                                },
                                onClick = {
                                    showOptionsMenu = false
                                    settingsSection = SettingsSection.ROL
                                },
                                modifier = Modifier.testTag("settings_button")
                            )
                            DropdownMenuItem(
                                text = { Text("Etiquetas") },
                                leadingIcon = { Icon(painterResource(R.drawable.symbol_edit), contentDescription = null) },
                                onClick = { showOptionsMenu = false; settingsSection = SettingsSection.LABELS },
                                modifier = Modifier.testTag("labels_button")
                            )
                            HorizontalDivider()
                            ThemeMenuItems(
                                onOpenThemes = {
                                    showOptionsMenu = false
                                    showThemePicker = true
                                }
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        modifier = modifier.fillMaxSize().semantics { testTagsAsResourceId = true }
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
                            today = today,
                            notedDates = notedDates,
                            isExpanded = true,
                            onDayClick = onDayClick,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Column(modifier = Modifier.weight(0.9f).fillMaxHeight().verticalScroll(rememberScrollState())) {
                        CalendarColorLegend(config = config, modifier = Modifier, month = currentMonth)
                        Spacer(modifier = Modifier.height(4.dp))
                        DayDetailPanel(
                            selectedDate = selectedDate,
                            config = config,
                            notes = notesForDate, notesLoading = notesLoading,
                            notesError = noteList.date == selectedDate && noteList.error,
                            onAddNote = addNote, onEditNote = editNote, onRetryNotes = notesController::retry,
                        )
                    }
                }
            } else {
                CalendarPanelLayout(
                    modifier = Modifier.fillMaxSize(),
                    compactWeek = true,
                    calendar = {
                        HorizontalPager(
                            state = pagerState,
                            beyondViewportPageCount = 0,
                            modifier = Modifier.fillMaxSize().testTag("month_pager"),
                            key = { page -> monthForPage(anchorMonth, page).toString() }
                        ) { page ->
                            val month = remember(anchorMonth, page) { monthForPage(anchorMonth, page) }
                            CalendarDaysGrid(
                                currentMonth = month,
                                selectedDate = selectedDate,
                                config = config,
                                today = today,
                                notedDates = notedDates,
                                panelDragState = panelDragState,
                                isExpanded = true,
                                onDayClick = onDayClick,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    },
                    legend = { CalendarColorLegend(config = config, month = currentMonth) },
                    panel = {
                        DayPanelSection(
                            contentMaxHeight = contentMaxHeight,
                            panelDragState = panelDragState,
                            panelScope = panelScope,
                            selectedDate = selectedDate,
                            config = config,
                            isPanelExpanded = isPanelExpanded,
                            compactWeek = true,
                            notes = notesForDate, notesLoading = notesLoading,
                            notesError = noteList.date == selectedDate && noteList.error,
                            onAddNote = addNote, onEditNote = editNote, onRetryNotes = notesController::retry
                        )
                    }
                )
            }
        }

        settingsSection?.let { section ->
            SettingsDialog(viewModel, section, onDismiss = { settingsSection = null })
        }
        if (showThemePicker) {
            ThemePickerDialog(
                selectedTheme = themeMode,
                onSelected = { theme ->
                    viewModel.setThemeMode(theme)
                    showThemePicker = false
                },
                onDismiss = { showThemePicker = false }
            )
        }
        editorDate?.let { date ->
            DayNoteEditor(
                date = LocalDate.parse(date), id = editorId, initialText = editorText,
                initialTime = editorTime, state = noteSave, today = today,
                onSave = { text, time -> notesController.save(LocalDate.parse(date), text, time, editorId) },
                onDelete = { editorId?.let { notesController.delete(DayNote(it, date, editorText)) } },
                onDismiss = { editorDate = null; notesController.reset() }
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
