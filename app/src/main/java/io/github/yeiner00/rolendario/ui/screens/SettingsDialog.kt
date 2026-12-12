package io.github.yeiner00.rolendario.ui.screens

import androidx.annotation.StringRes
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import io.github.yeiner00.rolendario.ui.theme.popupBorder
import io.github.yeiner00.rolendario.ui.theme.popupContainerColor
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.core.view.WindowCompat
import io.github.yeiner00.rolendario.R
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.yeiner00.rolendario.ui.anim.DialogFade
import io.github.yeiner00.rolendario.ui.viewmodel.ConfigSaveState
import io.github.yeiner00.rolendario.ui.viewmodel.ConfigLoadState
import io.github.yeiner00.rolendario.ui.viewmodel.MainViewModel

/**
 * La ventana de pantalla completa dibuja detrás de las barras del sistema: sus íconos deben ir
 * oscuros sobre fondo claro y claros sobre fondo oscuro, igual que en la pantalla principal.
 */
@Composable
private fun FullScreenSystemBars() {
    val view = LocalView.current
    val light = MaterialTheme.colorScheme.background.luminance() > 0.5f
    SideEffect {
        var parent = view.parent
        while (parent != null && parent !is DialogWindowProvider) parent = parent.parent
        (parent as? DialogWindowProvider)?.window?.let { window ->
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = light
                isAppearanceLightNavigationBars = light
            }
        }
    }
}

/** Secciones de ajustes del rol. "Etiquetas" se absorbió en el nombre de cada tramo. */
internal enum class SettingsSection(@StringRes val title: Int) { ROL(R.string.settings_role_title) }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SettingsDialog(viewModel: MainViewModel, section: SettingsSection, onDismiss: () -> Unit) {
    val config by viewModel.shiftConfig.collectAsStateWithLifecycle()
    val configLoadState by viewModel.configLoadState.collectAsStateWithLifecycle()
    // Fijar el día al abrir evita que medianoche borre un borrador.
    val openedOn by rememberSaveable(viewModel, section) { mutableStateOf(viewModel.today.value.toString()) }
    val today = remember(openedOn) { java.time.LocalDate.parse(openedOn) }
    var draft by rememberSaveable(viewModel, section, stateSaver = SettingsDraft.Saver) {
        mutableStateOf(SettingsDraft.from(config, today))
    }
    LaunchedEffect(config) { draft = draft.merge(config, today) }
    val patternState by viewModel.patternSaveState.collectAsStateWithLifecycle()
    val historyState by viewModel.historySaveState.collectAsStateWithLifecycle()
    var pendingDelete by rememberSaveable(viewModel, section) { mutableStateOf<String?>(null) }
    LaunchedEffect(historyState) {
        if (historyState is ConfigSaveState.Success) viewModel.consumeHistorySave(historyState)
    }
    val historyBusy = historyState == ConfigSaveState.Saving
    val state = patternState
    val saving = state == ConfigSaveState.Saving
    val consume: (ConfigSaveState) -> Unit = { viewModel.consumePatternSave(it) }
    LaunchedEffect(state) {
        if (state is ConfigSaveState.Success) { consume(state); onDismiss() }
    }
    val changeDraft: (SettingsDraft) -> Unit = { draft = it; if (state == ConfigSaveState.Error) consume(state) }
    val cancel: () -> Unit = {
        if (!saving) {
            consume(state)
            if (historyState == ConfigSaveState.Error) viewModel.consumeHistorySave(historyState)
            onDismiss()
        }
    }
    val valid = draft.toPattern() != null
    // Sin fecha se reemplaza todo el calendario: con historial guardado se confirma antes.
    var confirmReset by rememberSaveable(viewModel, section) { mutableStateOf(false) }
    val savedChanges = draft.baseline.changes.size
    fun savePattern() {
        val pattern = draft.toPattern() ?: return
        viewModel.saveShiftPattern(pattern, effectiveFrom = draft.date.takeIf { draft.applyFromDate })
    }
    // Pantalla completa: es un formulario largo de cuatro pasos y en un diálogo flotante quedaba angosto.
    // Cerrar (✕) y atrás descartan el borrador; Guardar va arriba a la derecha, como en Material.
    Dialog(
        onDismissRequest = cancel,
        properties = DialogProperties(
            dismissOnBackPress = !saving, dismissOnClickOutside = false,
            usePlatformDefaultWidth = false, decorFitsSystemWindows = false
        )
    ) {
        DialogFade()
        FullScreenSystemBars()
        Scaffold(
            modifier = Modifier.fillMaxSize().testTag("settings_dialog").semantics { testTagsAsResourceId = true },
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                TopAppBar(
                    title = { Text(stringResource(section.title)) },
                    navigationIcon = {
                        IconButton(onClick = cancel, enabled = !saving, modifier = Modifier.testTag("cancel_settings_button")) {
                            Icon(painterResource(R.drawable.symbol_close), contentDescription = stringResource(R.string.cancel))
                        }
                    },
                    actions = {
                        TextButton(
                            onClick = {
                                when {
                                    !draft.applyFromDate && savedChanges > 0 -> confirmReset = true
                                    else -> savePattern()
                                }
                            }, enabled = valid && !saving && configLoadState == ConfigLoadState.Ready,
                            modifier = Modifier.testTag("save_pattern_button")
                        ) { Text(stringResource(if (saving) R.string.saving else R.string.save)) }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
                )
            }
        ) { padding ->
            Column(
                Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).imePadding()
                    .verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ShiftPatternSettings(draft, changeDraft, saving, today,
                    historyBusy = historyBusy || configLoadState != ConfigLoadState.Ready,
                    onDeleteChange = { pendingDelete = it.effectiveFrom })
                if (historyState == ConfigSaveState.Error) Text(
                    stringResource(R.string.settings_delete_error), color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.testTag("history_delete_error")
                )
                if (configLoadState == ConfigLoadState.Error) {
                    Text(stringResource(R.string.settings_load_error), color = MaterialTheme.colorScheme.error)
                    TextButton(onClick = viewModel::retryConfigLoad) { Text(stringResource(R.string.retry)) }
                }
                if (state == ConfigSaveState.Error) Text(
                    stringResource(R.string.settings_save_error), color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.testTag("settings_save_error")
                )
            }
        }
    }
    pendingDelete?.let { date ->
        AlertDialog(
            containerColor = popupContainerColor(),
            onDismissRequest = { pendingDelete = null },
            title = { DialogFade(); Text(stringResource(R.string.settings_delete_change_title, date)) },
            text = { Text(stringResource(R.string.settings_delete_change_text)) },
            confirmButton = {
                TextButton(onClick = {
                    pendingDelete = null
                    if (historyState == ConfigSaveState.Error) viewModel.consumeHistorySave(historyState)
                    viewModel.deleteShiftChange(date)
                }, modifier = Modifier.testTag("confirm_delete_change_button")) { Text(stringResource(R.string.role_delete_change)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null },
                    modifier = Modifier.testTag("cancel_delete_change_button")) { Text(stringResource(R.string.back)) }
            },
            modifier = Modifier.popupBorder(popupBorder(), AlertDialogDefaults.shape).testTag("confirm_delete_change_dialog").semantics { testTagsAsResourceId = true }
        )
    }
    if (confirmReset) {
        AlertDialog(
            containerColor = popupContainerColor(),
            onDismissRequest = { confirmReset = false },
            title = { DialogFade(); Text(stringResource(R.string.settings_reset_title)) },
            text = {
                Text(pluralStringResource(R.plurals.settings_reset_text, savedChanges, savedChanges))
            },
            confirmButton = {
                TextButton(onClick = { confirmReset = false; savePattern() },
                    modifier = Modifier.testTag("confirm_reset_button")) { Text(stringResource(R.string.settings_reset_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmReset = false },
                    modifier = Modifier.testTag("cancel_reset_button")) { Text(stringResource(R.string.back)) }
            },
            modifier = Modifier.popupBorder(popupBorder(), AlertDialogDefaults.shape).testTag("confirm_reset_dialog").semantics { testTagsAsResourceId = true }
        )
    }
}
