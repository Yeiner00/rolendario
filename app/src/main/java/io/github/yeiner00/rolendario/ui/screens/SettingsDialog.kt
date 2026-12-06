package io.github.yeiner00.rolendario.ui.screens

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
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.yeiner00.rolendario.data.entity.ReferenceType
import io.github.yeiner00.rolendario.ui.anim.DialogFade
import io.github.yeiner00.rolendario.ui.viewmodel.ConfigSaveState
import io.github.yeiner00.rolendario.ui.viewmodel.ConfigLoadState
import io.github.yeiner00.rolendario.ui.viewmodel.MainViewModel

internal enum class SettingsSection(val title: String) { ROL("Configurar rol"), LABELS("Etiquetas") }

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
    val labelsState by viewModel.labelsSaveState.collectAsStateWithLifecycle()
    val historyState by viewModel.historySaveState.collectAsStateWithLifecycle()
    var pendingDelete by rememberSaveable(viewModel, section) { mutableStateOf<String?>(null) }
    LaunchedEffect(historyState) {
        if (historyState is ConfigSaveState.Success) viewModel.consumeHistorySave(historyState)
    }
    val historyBusy = historyState == ConfigSaveState.Saving
    val state = if (section == SettingsSection.ROL) patternState else labelsState
    val saving = state == ConfigSaveState.Saving
    val consume: (ConfigSaveState) -> Unit = {
        if (section == SettingsSection.ROL) viewModel.consumePatternSave(it) else viewModel.consumeLabelsSave(it)
    }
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
    val valid = if (section == SettingsSection.ROL) {
        validateDayCount(draft.workDays, "Días trabajados") == null &&
            validateDayCount(draft.freeDays, "Días libres") == null && validateReferenceDate(draft.referenceDate) == null
    } else draft.workLabel.isNotBlank() && draft.freeLabel.isNotBlank()
    // Sin fecha se reemplaza todo el calendario: con historial guardado se confirma antes.
    var confirmReset by rememberSaveable(viewModel, section) { mutableStateOf(false) }
    val savedChanges = draft.baseline.changes.size
    val savePattern = {
        viewModel.saveShiftConfig(
            draft.workDays.trim().toInt(), draft.freeDays.trim().toInt(), draft.referenceDate, ReferenceType.WORK,
            effectiveFrom = draft.referenceDate.takeIf { draft.applyFromDate }
        )
    }
    AlertDialog(
        containerColor = popupContainerColor(),
        onDismissRequest = cancel,
        properties = DialogProperties(dismissOnBackPress = !saving, dismissOnClickOutside = !saving),
        title = { DialogFade(); Text(section.title) },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (section == SettingsSection.ROL) ShiftPatternSettings(draft, changeDraft, saving, today,
                    historyBusy = historyBusy || configLoadState != ConfigLoadState.Ready,
                    onDeleteChange = { pendingDelete = it.effectiveFrom })
                else LabelSettings(draft, changeDraft, saving)
                if (section == SettingsSection.ROL && historyState == ConfigSaveState.Error) Text(
                    "No se pudo borrar el cambio. Inténtalo de nuevo.", color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.testTag("history_delete_error")
                )
                if (configLoadState == ConfigLoadState.Error) {
                    Text("No se pudo leer la configuración. Reintenta antes de guardar.", color = MaterialTheme.colorScheme.error)
                    TextButton(onClick = viewModel::retryConfigLoad) { Text("Reintentar") }
                }
                if (state == ConfigSaveState.Error) Text(
                    "No se pudo guardar. Inténtalo de nuevo.", color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.testTag("settings_save_error")
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    when {
                        section != SettingsSection.ROL -> viewModel.saveLabels(draft.workLabel, draft.freeLabel)
                        !draft.applyFromDate && savedChanges > 0 -> confirmReset = true
                        else -> savePattern()
                    }
                }, enabled = valid && !saving && configLoadState == ConfigLoadState.Ready,
                modifier = Modifier.testTag(if (section == SettingsSection.ROL) "save_pattern_button" else "save_labels_button")
            ) { Text(if (saving) "Guardando…" else "Guardar") }
        },
        dismissButton = {
            TextButton(onClick = cancel, enabled = !saving, modifier = Modifier.testTag("cancel_settings_button")) { Text("Cancelar") }
        },
        modifier = Modifier.popupBorder(popupBorder(), AlertDialogDefaults.shape).testTag("settings_dialog").semantics { testTagsAsResourceId = true }
    )
    pendingDelete?.takeIf { section == SettingsSection.ROL }?.let { date ->
        AlertDialog(
            containerColor = popupContainerColor(),
            onDismissRequest = { pendingDelete = null },
            title = { DialogFade(); Text("¿Borrar el cambio del $date?") },
            text = { Text("Esos días volverán a calcularse con el rol anterior, hasta el siguiente cambio guardado.") },
            confirmButton = {
                TextButton(onClick = {
                    pendingDelete = null
                    if (historyState == ConfigSaveState.Error) viewModel.consumeHistorySave(historyState)
                    viewModel.deleteShiftChange(date)
                }, modifier = Modifier.testTag("confirm_delete_change_button")) { Text("Borrar") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null },
                    modifier = Modifier.testTag("cancel_delete_change_button")) { Text("Volver") }
            },
            modifier = Modifier.popupBorder(popupBorder(), AlertDialogDefaults.shape).testTag("confirm_delete_change_dialog").semantics { testTagsAsResourceId = true }
        )
    }
    if (confirmReset && section == SettingsSection.ROL) {
        AlertDialog(
            containerColor = popupContainerColor(),
            onDismissRequest = { confirmReset = false },
            title = { DialogFade(); Text("¿Reemplazar todo el calendario?") },
            text = {
                Text(
                    (if (savedChanges == 1) "Tienes 1 cambio de rol guardado. "
                    else "Tienes $savedChanges cambios de rol guardados. ") +
                        "Guardar sin \"Aplicar solo a partir de esta fecha\" los borra y recalcula " +
                        "todo el pasado con este rol."
                )
            },
            confirmButton = {
                TextButton(onClick = { confirmReset = false; savePattern() },
                    modifier = Modifier.testTag("confirm_reset_button")) { Text("Reemplazar todo") }
            },
            dismissButton = {
                TextButton(onClick = { confirmReset = false },
                    modifier = Modifier.testTag("cancel_reset_button")) { Text("Volver") }
            },
            modifier = Modifier.popupBorder(popupBorder(), AlertDialogDefaults.shape).testTag("confirm_reset_dialog").semantics { testTagsAsResourceId = true }
        )
    }
}
