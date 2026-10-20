package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
internal fun LabelSettings(
    draft: SettingsDraft,
    onDraftChange: (SettingsDraft) -> Unit,
    labelsSaving: Boolean,
    onSave: () -> Unit
) {
    val workLabelInput = draft.workLabel
    val freeLabelInput = draft.freeLabel

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Edit, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = "Etiquetas del calendario", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            }

            Spacer(modifier = Modifier.height(14.dp))

            OutlinedTextField(
                value = workLabelInput,
                onValueChange = { onDraftChange(draft.copy(workLabel = it)) },
                enabled = !labelsSaving,
                label = { Text("Etiqueta para trabajo") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("work_label_input")
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = freeLabelInput,
                onValueChange = { onDraftChange(draft.copy(freeLabel = it)) },
                enabled = !labelsSaving,
                label = { Text("Etiqueta para libres") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("free_label_input")
            )
            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = onSave,
                enabled = !labelsSaving && workLabelInput.isNotBlank() && freeLabelInput.isNotBlank(),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth().testTag("save_labels_button")
            ) {
                Text(if (labelsSaving) "Guardando…" else "Guardar etiquetas")
            }
        }
    }
}
