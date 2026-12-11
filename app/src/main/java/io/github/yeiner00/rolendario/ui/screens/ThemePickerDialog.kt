package io.github.yeiner00.rolendario.ui.screens

import androidx.compose.ui.res.stringResource
import io.github.yeiner00.rolendario.R
import io.github.yeiner00.rolendario.ui.theme.popupBorder
import io.github.yeiner00.rolendario.ui.theme.popupContainerColor
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.dp
import io.github.yeiner00.rolendario.ui.theme.Radius
import io.github.yeiner00.rolendario.ui.theme.Spacing
import io.github.yeiner00.rolendario.ui.anim.DialogFade
import io.github.yeiner00.rolendario.ui.theme.ThemeMode
import io.github.yeiner00.rolendario.ui.theme.themeDefinition
import io.github.yeiner00.rolendario.ui.theme.shiftLegendColor

@Composable
internal fun ThemePickerDialog(
    selectedTheme: ThemeMode,
    onSelected: (ThemeMode) -> Unit,
    onDismiss: () -> Unit
) {
    var draftTheme by rememberSaveable(selectedTheme) { mutableStateOf(selectedTheme) }
    AlertDialog(
        containerColor = popupContainerColor(),
        onDismissRequest = onDismiss,
        title = { DialogFade(); Text(stringResource(R.string.themes)) },
        text = {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().heightIn(max = 440.dp)
                    .selectableGroup().testTag("theme_choices"),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(ThemeMode.entries, key = { it.name }) { theme ->
                    val selected = theme == draftTheme
                    val definition = themeDefinition(theme)
                    Row(
                        modifier = Modifier.fillMaxWidth().clip(Radius.control)
                            .background(if (selected) MaterialTheme.colorScheme.surfaceContainerHighest else Color.Transparent)
                            .selectable(selected = selected, role = Role.RadioButton, onClick = { draftTheme = theme })
                            .testTag(theme.testTag).padding(horizontal = Spacing.s, vertical = Spacing.m),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        RadioButton(selected = selected, onClick = null)
                        Row(
                            modifier = Modifier.size(width = 42.dp, height = 28.dp)
                                .background(definition.colors.background, Radius.cell)
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, Radius.cell)
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
                        ) {
                            Box(Modifier.weight(1f).fillMaxHeight().background(definition.calendar.shiftLegendColor(isWork = true), Radius.swatch))
                            Box(Modifier.weight(1f).fillMaxHeight().background(definition.calendar.shiftLegendColor(isWork = false), Radius.swatch))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(stringResource(theme.nameRes), style = MaterialTheme.typography.bodyMedium)
                            val brightness = stringResource(if (definition.calendar.flatSurfaces) R.string.theme_kind_oled
                                else if (theme.isDark) R.string.theme_kind_dark else R.string.theme_kind_light)
                            Text(
                                if (theme == ThemeMode.DEFAULT) stringResource(R.string.theme_default_suffix, brightness) else brightness,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSelected(draftTheme) }, modifier = Modifier.testTag("save_theme_button")) { Text(stringResource(R.string.save)) } },
        dismissButton = { TextButton(onClick = onDismiss, modifier = Modifier.testTag("close_theme_picker")) { Text(stringResource(R.string.cancel)) } },
        modifier = Modifier.popupBorder(popupBorder(), AlertDialogDefaults.shape).testTag("theme_picker").semantics { testTagsAsResourceId = true }
    )
}
