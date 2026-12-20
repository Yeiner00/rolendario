package io.github.yeiner00.rolendario.ui.screens

import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import io.github.yeiner00.rolendario.ui.theme.popupBorder
import io.github.yeiner00.rolendario.ui.theme.popupContainerColor
import androidx.compose.animation.core.*
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.anchoredDraggable
import androidx.compose.foundation.gestures.animateTo
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.res.painterResource
import io.github.yeiner00.rolendario.R
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.background
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import kotlinx.coroutines.launch
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.yeiner00.rolendario.ui.anim.rememberReducedMotion
import io.github.yeiner00.rolendario.ui.calendar.CENTER_PAGE
import io.github.yeiner00.rolendario.ui.calendar.DayPanelAnchor
import io.github.yeiner00.rolendario.ui.calendar.TOTAL_MONTH_PAGES
import io.github.yeiner00.rolendario.ui.calendar.monthForPage
import io.github.yeiner00.rolendario.ui.calendar.pagesBetween
import io.github.yeiner00.rolendario.ui.viewmodel.MainViewModel
import io.github.yeiner00.rolendario.ui.viewmodel.ConfigLoadState
import io.github.yeiner00.rolendario.ui.viewmodel.NoteSaveState
import io.github.yeiner00.rolendario.data.entity.DayNote
import io.github.yeiner00.rolendario.data.entity.DayNoteCounts
import io.github.yeiner00.rolendario.data.entity.ShiftConfig
import io.github.yeiner00.rolendario.utils.Holidays
import io.github.yeiner00.rolendario.utils.MyPayKind
import io.github.yeiner00.rolendario.utils.MyPayRule
import io.github.yeiner00.rolendario.utils.PayCalendar
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.MutableStateFlow

@Composable
fun MainScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    // El catálogo de marcas llega a la celda, el panel, la leyenda y la bitácora sin pasarlo por cada capa.
    val marks by viewModel.marks.collectAsStateWithLifecycle()
    val deletedMarkName = stringResource(R.string.mark_deleted)
    val catalog = remember(marks, deletedMarkName) { MarkCatalog(marks.orEmpty(), deletedMarkName) }
    val holidays by viewModel.holidays.collectAsStateWithLifecycle()
    val myPay by viewModel.myPay.collectAsStateWithLifecycle()
    // Las fechas de pago del Gobierno son de Costa Rica: con los feriados de otro país no existen.
    val pays = remember(myPay, holidays) {
        val governmentElsewhere = myPay.kind == MyPayKind.GOVERNMENT && holidays.country != Holidays.COSTA_RICA
        PayCalendar(if (governmentElsewhere) MyPayRule.NONE else myPay, holidays)
    }
    CompositionLocalProvider(LocalMarkCatalog provides catalog, LocalHolidays provides holidays, LocalPays provides pays) {
        MainScreenContent(viewModel, modifier, catalogReady = marks != null)
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
private fun MainScreenContent(
    viewModel: MainViewModel,
    modifier: Modifier,
    /** Sin el catálogo, una guardia se vería como marca eliminada: notas y marcas esperan a que llegue. */
    catalogReady: Boolean
) {
    val catalog = LocalMarkCatalog.current
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val holidays = LocalHolidays.current
    val pays = LocalPays.current
    val showPayDates = !pays.isEmpty
    var showMarks by rememberSaveable { mutableStateOf(false) }
    var showHolidayPicker by rememberSaveable { mutableStateOf(false) }
    var showPays by rememberSaveable { mutableStateOf(false) }
    var showAbout by rememberSaveable { mutableStateOf(false) }
    val currentMonth by viewModel.currentMonth.collectAsStateWithLifecycle()
    // El toque invalida la página visible y el detalle, no el Scaffold ni la barra superior.
    val selection = viewModel.selectedDate.collectAsStateWithLifecycle()
    val config by viewModel.shiftConfig.collectAsStateWithLifecycle()
    val configLoadState by viewModel.configLoadState.collectAsStateWithLifecycle()
    val today by viewModel.today.collectAsStateWithLifecycle()
    val notesController = viewModel.notes
    val noteWindow by notesController.window.collectAsStateWithLifecycle()
    val noteSave by notesController.save.collectAsStateWithLifecycle()
    val loadedCounts = remember(noteWindow) { noteWindow.countsByDate() }
    val noteCounts = if (catalogReady) loadedCounts else emptyMap()
    val notesOn = remember(noteWindow, catalogReady) {
        { date: LocalDate -> noteWindow.forDate(date).let { if (catalogReady) it else it.copy(loading = true) } }
    }
    var editorDate by rememberSaveable(viewModel) { mutableStateOf<String?>(null) }
    var editorId by rememberSaveable(viewModel) { mutableStateOf<String?>(null) }
    var editorText by rememberSaveable(viewModel) { mutableStateOf("") }
    var editorTime by rememberSaveable(viewModel) { mutableStateOf<String?>(null) }
    var editorAlerts by rememberSaveable(viewModel) { mutableStateOf<String?>(null) }
    var editorYearly by rememberSaveable(viewModel) { mutableStateOf(false) }
    // Registro de marca abierto: "fecha|id de la marca".
    var markEntry by rememberSaveable(viewModel) { mutableStateOf<String?>(null) }
    // La fecha la da la tarjeta: al deslizar, la que se toca puede no ser aún la marcada.
    val addNote: (LocalDate, DayEntry) -> Unit = { selectedDate, entry ->
        notesController.reset()
        if (entry is DayEntry.MarkEntry) markEntry = "$selectedDate|${entry.markId}"
        else {
            editorId = null; editorText = ""; editorTime = null; editorAlerts = null; editorYearly = false
            editorDate = selectedDate.toString()
        }
    }
    val editNote: (DayNote) -> Unit = { note ->
        notesController.reset()
        // Una marca se cambia en su propio diálogo, no en el editor de texto.
        if (note.markId != null) markEntry = "${note.date}|${note.markId}"
        else {
            editorId = note.id; editorText = note.text; editorTime = note.reminderTime; editorAlerts = note.alerts
            editorYearly = note.repeatYearly; editorDate = note.date
        }
    }
    LaunchedEffect(noteSave) {
        if (noteSave == NoteSaveState.Success) { editorDate = null; markEntry = null; notesController.reset() }
    }
    androidx.lifecycle.compose.LifecycleResumeEffect(notesController) {
        notesController.restoreReminders()
        onPauseOrDispose { }
    }
    ObserveToday(viewModel)

    val yearView = remember(viewModel) { YearViewState() }
    val yearScope = rememberCoroutineScope()
    // Al elegir un mes en la vista de año el carrusel salta sin deslizar: el zoom ya es la transición.
    val instantMonthJump = remember(viewModel) { booleanArrayOf(false) }
    var showOptionsMenu by remember(viewModel) { mutableStateOf(false) }
    var showThemePicker by rememberSaveable(viewModel) { mutableStateOf(false) }
    var showNotesList by rememberSaveable(viewModel) { mutableStateOf(false) }
    var settingsSection by rememberSaveable(viewModel) { mutableStateOf<SettingsSection?>(null) }
    val noteOpenRequest by viewModel.noteOpenRequest.collectAsStateWithLifecycle()
    LaunchedEffect(noteOpenRequest) {
        if (noteOpenRequest != null) {
            settingsSection = null; showThemePicker = false; showOptionsMenu = false; showNotesList = false; showMarks = false; showAbout = false; showHolidayPicker = false; showPays = false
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
    // HOY puede pulsarse durante un gesto cuando el VM todavía conserva su mes.
    // La petición explícita debe llegar al mismo coordinador aunque el mes no cambie.
    val todayRequests = remember(viewModel) { MutableStateFlow(0L) }
    // En modo semana el carrusel de meses está oculto: sus cambios de mes no se animan.
    val weekModeActive = remember(viewModel) { booleanArrayOf(false) }
    // Un solo escritor coordina ambos sentidos. Al volver de ajustes, el VM
    // prevalece sobre una página restaurada a mitad de un gesto/animación.
    LaunchedEffect(viewModel, pagerState, anchorMonth, reducedMotion) {
        var synchronizedMonth = viewModel.currentMonth.value
        var handledTodayRequest = todayRequests.value
        val initialPage = (CENTER_PAGE + pagesBetween(anchorMonth, synchronizedMonth))
            .coerceIn(0, TOTAL_MONTH_PAGES - 1)
        if (pagerState.currentPage != initialPage || pagerState.currentPageOffsetFraction != 0f) {
            pagerState.scrollToPage(initialPage)
        }
        combine(
            viewModel.currentMonth,
            snapshotFlow { pagerState.isScrollInProgress to pagerState.settledPage },
            todayRequests
        ) { _, _, _ -> Unit }.collect {
            // Las emisiones son avisos: leer valores actuales evita procesar
            // copias antiguas que quedaron en cola durante animateScrollToPage.
            if (pagerState.isScrollInProgress) return@collect
            val requestedMonth = viewModel.currentMonth.value
            val todayRequest = todayRequests.value
            if (requestedMonth != synchronizedMonth || todayRequest != handledTodayRequest) {
                val target = (CENTER_PAGE + pagesBetween(anchorMonth, requestedMonth))
                    .coerceIn(0, TOTAL_MONTH_PAGES - 1)
                synchronizedMonth = requestedMonth
                handledTodayRequest = todayRequest
                try {
                    if (!reducedMotion && !weekModeActive[0] && !instantMonthJump[0] && kotlin.math.abs(target - pagerState.settledPage) == 1) {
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
        AnchoredDraggableState(initialValue = viewModel.restoredPanelAnchor)
    }
    LaunchedEffect(viewModel, panelDragState) {
        snapshotFlow { panelDragState.settledValue }.collect(viewModel::rememberPanelAnchor)
    }
    val noteOpenSequence by viewModel.noteOpenSequence.collectAsStateWithLifecycle()
    LaunchedEffect(noteOpenSequence) {
        if (viewModel.consumeNoteOpenSequence(noteOpenSequence)) {
            // El aviso puede cambiar el día del calendario, pero el editor conserva
            // su fecha y borrador hasta que se guarde o se confirme descartarlo.
            snapshotFlow { panelDragState.anchors.positionOf(DayPanelAnchor.Normal) }
                .first { !it.isNaN() }
            panelDragState.animateTo(DayPanelAnchor.Normal, dayPanelSnapSpec(reducedMotion))
        }
    }
    // Activar scroll interior después del snap, sin cambiar el detector
    // de gestos mientras el dedo todavía está arrastrando el panel.
    val isPanelExpanded by remember(panelDragState) {
        derivedStateOf { panelDragState.settledValue == DayPanelAnchor.Expanded }
    }
    // Modo semana: el panel está asentado al máximo y solo queda la semana marcada.
    // Al empezar a bajarlo vuelve el mes, que se recoge y despliega con el dedo.
    val isWeekMode by remember(panelDragState) {
        derivedStateOf {
            val expanded = panelDragState.anchors.positionOf(DayPanelAnchor.Expanded)
            val offset = panelDragState.offset
            panelDragState.settledValue == DayPanelAnchor.Expanded &&
                !expanded.isNaN() && !offset.isNaN() && offset >= expanded - 1f
        }
    }
    SideEffect { weekModeActive[0] = isWeekMode }
    // Deslizar la semana o la tarjeta del día: el mes visible sigue a la fecha.
    val onDateChange = remember(viewModel) {
        { date: LocalDate ->
            viewModel.selectDate(date)
            val month = YearMonth.from(date)
            if (month != viewModel.currentMonth.value) viewModel.selectMonth(month)
        }
    }

    val onCellsPositioned = remember(yearView) { { coordinates: LayoutCoordinates -> yearView.monthCells = coordinates } }
    val closeYearView: (YearMonth) -> Unit = { month ->
        yearScope.launch {
            try {
                yearView.close(month, reducedMotion)
            } finally {
                instantMonthJump[0] = false
            }
        }
    }

    // Fondo propio: mientras la tarjeta del mes crece y el año se apaga, no debe verse la ventana.
    Box(
        modifier.fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .onGloballyPositioned { yearView.screenCoordinates = it }
    ) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    CalendarDateHeader(
                        pagerState = pagerState,
                        anchorMonth = anchorMonth,
                        onSelectMonth = {
                            yearScope.launch { yearView.open(viewModel.currentMonth.value, reducedMotion) }
                        }
                    )
                },
                actions = {
                    TodayAction(
                        pagerState = pagerState,
                        anchorMonth = anchorMonth,
                        today = today,
                        onToday = {
                            viewModel.goToToday()
                            todayRequests.value += 1
                        }
                    )
                    // Apuntes a la vista, como en Google Calendar: fijo junto al menú.
                    IconButton(
                        onClick = { showNotesList = true },
                        modifier = Modifier.testTag("notes_list_button")
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.symbol_manage_search),
                            contentDescription = stringResource(R.string.menu_logbook),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Box {
                        IconButton(
                            onClick = { showOptionsMenu = true },
                            modifier = Modifier.testTag("more_options_button")
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.symbol_more_vert),
                                contentDescription = stringResource(R.string.a11y_more_options),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        DropdownMenu(
                            expanded = showOptionsMenu,
                            onDismissRequest = { showOptionsMenu = false },
                            containerColor = popupContainerColor(),
                            border = popupBorder(),
                            modifier = Modifier.testTag("options_menu").semantics { testTagsAsResourceId = true }
                        ) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.menu_role)) },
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
                                text = { Text(stringResource(R.string.menu_marks)) },
                                leadingIcon = { Icon(painterResource(R.drawable.symbol_label), contentDescription = null) },
                                onClick = { showOptionsMenu = false; showMarks = true },
                                modifier = Modifier.testTag("marks_button")
                            )
                            ThemeMenuItems(
                                onOpenThemes = {
                                    showOptionsMenu = false
                                    showThemePicker = true
                                }
                            )
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(stringResource(R.string.menu_holidays))
                                        Text(holidays.menuLabel(LocalResources.current), style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                },
                                leadingIcon = { Icon(painterResource(R.drawable.symbol_flag), contentDescription = null) },
                                onClick = { showOptionsMenu = false; showHolidayPicker = true },
                                modifier = Modifier.testTag("holidays_button")
                            )
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(stringResource(R.string.menu_pays))
                                        Text(pays.menuLabel(LocalResources.current), style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                },
                                leadingIcon = { Icon(painterResource(R.drawable.symbol_payments), contentDescription = null) },
                                onClick = { showOptionsMenu = false; showPays = true },
                                modifier = Modifier.testTag("pays_button")
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.menu_about)) },
                                leadingIcon = { Icon(painterResource(R.drawable.symbol_info), contentDescription = null) },
                                onClick = { showOptionsMenu = false; showAbout = true },
                                modifier = Modifier.testTag("about_button")
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        bottomBar = {
            if (configLoadState == ConfigLoadState.Error) {
                Surface(color = MaterialTheme.colorScheme.errorContainer) {
                    Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Text(stringResource(R.string.config_load_error),
                            modifier = Modifier.weight(1f).testTag("config_load_error"))
                        TextButton(onClick = viewModel::retryConfigLoad, modifier = Modifier.testTag("retry_config_load")) { Text(stringResource(R.string.retry)) }
                    }
                }
            }
        },
        modifier = Modifier.fillMaxSize()
            // Al volver de la vista de año, el mes se abre como tarjeta (lectura solo en la capa).
            .graphicsLayer { yearView.applyMonthCard(this, reducedMotion) }
            .semantics { testTagsAsResourceId = true }
            // Con la vista de año encima, TalkBack no debe recorrer el mes oculto.
            .then(if (yearView.isOpen && !yearView.isClosing) Modifier.clearAndSetSemantics { } else Modifier)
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
                    CalendarMonthPager(
                        pagerState = pagerState, anchorMonth = anchorMonth,
                        selection = selection, config = config, today = today, reducedMotion = reducedMotion,
                        noteCounts = noteCounts, showPayDates = showPayDates, onDayClick = onDayClick,
                        modifier = Modifier.weight(1.2f).fillMaxHeight(),
                        onCellsPositioned = onCellsPositioned
                    )
                    Column(modifier = Modifier.weight(0.9f).fillMaxHeight().verticalScroll(rememberScrollState())) {
                        CalendarColorLegend(config = config, month = currentMonth, showPayDates = showPayDates)
                        Spacer(modifier = Modifier.height(4.dp))
                        DayDetailPager(selection.value, onDateChange, Modifier.height(320.dp)) { date ->
                            val day = notesOn(date)
                            DayDetailPanel(
                                selectedDate = date,
                                config = config,
                                modifier = Modifier.fillMaxSize(),
                                notes = day.notes, notesLoading = day.loading, notesError = day.error,
                                onAddNote = { addNote(date, it) }, onEditNote = editNote, onRetryNotes = notesController::retry,
                                showPayDates = showPayDates,
                                today = today
                            )
                        }
                    }
                }
            } else {
                CalendarPanelLayout(
                    // Un solo detector vertical para toda la superficie: las fechas
                    // siguen recibiendo taps y el pager conserva el eje horizontal.
                    modifier = Modifier.fillMaxSize().anchoredDraggable(
                        state = panelDragState,
                        orientation = Orientation.Vertical,
                        reverseDirection = true,
                        flingBehavior = rememberDayPanelFlingBehavior(panelDragState)
                    ),
                    compactWeek = true,
                    legendHiddenInWeek = true,
                    calendar = {
                        val weekMode = isWeekMode
                        Box(Modifier.fillMaxSize()) {
                            // El mes sigue compuesto bajo la semana: al bajar el panel
                            // reaparece al instante, ya en el mes del día marcado.
                            CalendarMonthPager(
                                pagerState = pagerState, anchorMonth = anchorMonth,
                                selection = selection, config = config, today = today, reducedMotion = reducedMotion,
                                noteCounts = noteCounts, showPayDates = showPayDates, onDayClick = onDayClick,
                                // Oculto también para TalkBack: la semana es lo único en pantalla.
                                modifier = Modifier.fillMaxSize().graphicsLayer { alpha = if (weekMode) 0f else 1f }
                                    .then(if (weekMode) Modifier.clearAndSetSemantics { } else Modifier),
                                panelDragState = panelDragState,
                                userScrollEnabled = !weekMode,
                                onCellsPositioned = onCellsPositioned
                            )
                            if (weekMode) {
                                CalendarWeekPager(
                                    selectedDate = selection.value, month = currentMonth, config = config, today = today,
                                    noteCounts = noteCounts, showPayDates = showPayDates,
                                    onDayClick = onDayClick, onWeekChange = onDateChange,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    },
                    legend = {
                        // Ampliado (modo semana) la leyenda no se ve: tampoco se anuncia.
                        CalendarColorLegend(config = config, month = currentMonth, showPayDates = showPayDates,
                            modifier = if (isPanelExpanded) Modifier.clearAndSetSemantics { } else Modifier)
                    },
                    // Se lee al medir, como la altura del panel: sin recomponer por píxel.
                    legendVisibility = {
                        val offset = panelDragState.offset
                        if (offset.isNaN()) {
                            if (panelDragState.targetValue == DayPanelAnchor.Expanded) 0f else 1f
                        } else legendVisibilityFor(
                            offset,
                            normalPx = panelDragState.anchors.positionOf(DayPanelAnchor.Normal),
                            expandedPx = panelDragState.anchors.positionOf(DayPanelAnchor.Expanded)
                        )
                    },
                    panel = {
                        DayPanelSection(
                            contentMaxHeight = contentMaxHeight,
                            panelDragState = panelDragState,
                            panelScope = panelScope,
                            selectedDate = selection.value,
                            config = config,
                            isPanelExpanded = isPanelExpanded,
                            compactWeek = true,
                            dragHandledByParent = true,
                            notesOn = notesOn, onDateChange = onDateChange,
                            onAddNote = addNote, onEditNote = editNote, onRetryNotes = notesController::retry,
                            showPayDates = showPayDates,
                            today = today
                        )
                    }
                )
            }
        }

        settingsSection?.let { section ->
            SettingsDialog(viewModel, section, onDismiss = { settingsSection = null })
        }
        if (showNotesList) {
            // La consulta vive solo mientras la lista está abierta.
            val allNotesFlow = remember(notesController) { notesController.observeAll() }
            val allNotes by allNotesFlow.collectAsStateWithLifecycle(initialValue = null)
            NotesListDialog(
                notes = allNotes,
                today = today,
                onOpenDate = { date -> showNotesList = false; viewModel.openNoteDate(date) },
                onDismiss = { showNotesList = false }
            )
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
                initialTime = editorTime, state = noteSave, today = today, initialYearly = editorYearly,
                initialAlerts = editorAlerts,
                onSave = { text, alerts, yearly ->
                    notesController.save(alerts.date, text, null, editorId, yearly, alerts.encoded, LocalDate.parse(date))
                },
                onDelete = { editorId?.let { notesController.delete(DayNote(it, date, editorText)) } },
                onDismiss = { editorDate = null; notesController.reset() }
            )
        }
    }
    markEntry?.let { entry ->
        // El registro del día se lee de la ventana de notas, que ya incluye el día abierto.
        val day = LocalDate.parse(entry.substringBefore('|'))
        val markId = entry.substringAfter('|')
        val existing = noteWindow.forDate(day).notes.firstOrNull { it.markId == markId }
        MarkEntryDialog(
            date = day, markId = markId, mark = catalog[markId], existing = existing, state = noteSave,
            onSave = { hours, detail, alerts ->
                notesController.saveMark(alerts.date, markId, hours, detail, alerts.encoded, day, existing?.id)
            },
            onDelete = { existing?.let(notesController::delete) },
            onDismiss = { markEntry = null; notesController.reset() }
        )
    }
    if (showHolidayPicker) {
        HolidayPickerDialog(
            selected = holidays.country,
            phoneCountry = remember { viewModel.phoneCountry() },
            onSelected = { country -> viewModel.setHolidayCountry(country); showHolidayPicker = false },
            onDismiss = { showHolidayPicker = false }
        )
    }
    if (showPays) {
        PaysDialog(
            governmentAvailable = holidays.country == Holidays.COSTA_RICA,
            rule = pays.rule,
            holidays = holidays,
            today = today,
            visibleYear = currentMonth.year,
            onSave = { rule ->
                viewModel.setMyPay(rule)
                showPays = false
            },
            onDismiss = { showPays = false }
        )
    }
    if (showAbout) {
        AboutDialog(
            onShowIntro = { showAbout = false; viewModel.replayWelcome() },
            onDismiss = { showAbout = false }
        )
    }
    if (showMarks) {
        val markUses by viewModel.markUses.collectAsStateWithLifecycle()
        MarksDialog(
            marks = catalog.marks, uses = markUses,
            onCreate = viewModel::createMark,
            onUpdate = viewModel::updateMark,
            onMove = viewModel::moveMark,
            onDelete = viewModel::deleteMark,
            onDismiss = { showMarks = false }
        )
    }
    if (yearView.isOpen) {
        YearView(
            state = yearView,
            config = config,
            today = today,
            reducedMotion = reducedMotion,
            onPickMonth = { month ->
                if (!yearView.isClosing) {
                    instantMonthJump[0] = true
                    viewModel.selectMonth(month)
                    closeYearView(month)
                }
            },
            onClose = { closeYearView(viewModel.currentMonth.value) }
        )
    }
    }
}

/** Carrusel de meses compartido por el diseño de teléfono y el de tableta. */
@Composable
private fun CalendarMonthPager(
    pagerState: PagerState,
    anchorMonth: YearMonth,
    selection: State<LocalDate>,
    reducedMotion: Boolean,
    config: ShiftConfig,
    today: LocalDate,
    noteCounts: Map<LocalDate, DayNoteCounts>,
    showPayDates: Boolean,
    onDayClick: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    panelDragState: AnchoredDraggableState<DayPanelAnchor>? = null,
    userScrollEnabled: Boolean = true,
    onCellsPositioned: ((LayoutCoordinates) -> Unit)? = null
) {
    // Acabar el tramo que queda tras soltar el dedo antes del siguiente gesto.
    // No bloquear un nuevo arrastre ni cambiar el umbral de página del pager.
    val snapSpec = remember(reducedMotion) {
        tween<Float>(durationMillis = if (reducedMotion) 0 else 160, easing = LinearOutSlowInEasing)
    }
    HorizontalPager(
        state = pagerState,
        flingBehavior = PagerDefaults.flingBehavior(state = pagerState, snapAnimationSpec = snapSpec),
        userScrollEnabled = userScrollEnabled,
        beyondViewportPageCount = 0,
        modifier = modifier.testTag("month_pager"),
        key = { page -> page }
    ) { page ->
        val month = remember(anchorMonth, page) { monthForPage(anchorMonth, page) }
        CalendarDaysGrid(
            currentMonth = month,
            selectedDate = selection.value,
            config = config,
            today = today,
            noteCounts = noteCounts,
            panelDragState = panelDragState,
            showPayDates = showPayDates,
            isExpanded = true,
            onDayClick = onDayClick,
            modifier = Modifier.fillMaxSize(),
            // Solo la página asentada: es la que la vista de año amplía y reduce.
            cellsModifier = if (onCellsPositioned == null) Modifier else Modifier.onGloballyPositioned {
                if (pagerState.settledPage == page) onCellsPositioned(it)
            }
        )
    }
}
