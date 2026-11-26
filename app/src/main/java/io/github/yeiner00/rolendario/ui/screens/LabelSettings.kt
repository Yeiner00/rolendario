package io.github.yeiner00.rolendario.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

@Composable
internal fun LabelSettings(draft: SettingsDraft, onDraftChange: (SettingsDraft) -> Unit, labelsSaving: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = draft.workLabel, onValueChange = { onDraftChange(draft.copy(workLabel = it)) },
            enabled = !labelsSaving, label = { Text("Etiqueta para trabajo") }, singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("work_label_input")
        )
        OutlinedTextField(
            value = draft.freeLabel, onValueChange = { onDraftChange(draft.copy(freeLabel = it)) },
            enabled = !labelsSaving, label = { Text("Etiqueta para libres") }, singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("free_label_input")
        )
    }
}
