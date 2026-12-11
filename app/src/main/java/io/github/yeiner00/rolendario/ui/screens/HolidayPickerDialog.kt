package io.github.yeiner00.rolendario.ui.screens

import androidx.compose.runtime.remember
import android.content.res.Resources
import androidx.compose.ui.res.stringResource
import io.github.yeiner00.rolendario.R
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.dp
import io.github.yeiner00.rolendario.ui.anim.DialogFade
import io.github.yeiner00.rolendario.ui.theme.Radius
import io.github.yeiner00.rolendario.ui.theme.Spacing
import io.github.yeiner00.rolendario.ui.theme.popupBorder
import io.github.yeiner00.rolendario.ui.theme.popupContainerColor
import io.github.yeiner00.rolendario.utils.HolidayCalendar
import io.github.yeiner00.rolendario.utils.Holidays

/**
 * Los feriados que pinta el calendario. Fuera de MainScreen (vistas sueltas y pruebas) son los
 * de Costa Rica, los de siempre.
 */
val LocalHolidays = staticCompositionLocalOf { Holidays.forCountry(Holidays.COSTA_RICA) }

/** Más opciones → Feriados: el país de los feriados, o ninguno. El del teléfono va señalado. */
@Composable
internal fun HolidayPickerDialog(
    selected: String?,
    phoneCountry: String?,
    onSelected: (String?) -> Unit,
    onDismiss: () -> Unit
) {
    // null = sin feriados; se guarda como texto para sobrevivir a la rotación.
    var draft by rememberSaveable(selected) { mutableStateOf(selected ?: NONE) }
    val locale = appLocale
    val options = remember(locale) { listOf(NONE) + Holidays.countryCodes(locale) }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = (options.indexOf(draft) - 2).coerceAtLeast(0))
    AlertDialog(
        containerColor = popupContainerColor(),
        onDismissRequest = onDismiss,
        title = { DialogFade(); Text(stringResource(R.string.menu_holidays)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
                Text(
                    stringResource(R.string.holidays_intro),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp).selectableGroup().testTag("holiday_choices"),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    items(options, key = { it }) { option ->
                        val isSelected = option == draft
                        Row(
                            modifier = Modifier.fillMaxWidth().clip(Radius.control)
                                .background(if (isSelected) MaterialTheme.colorScheme.surfaceContainerHighest else Color.Transparent)
                                .selectable(selected = isSelected, role = Role.RadioButton, onClick = { draft = option })
                                .testTag("holiday_country_$option").padding(horizontal = Spacing.s, vertical = Spacing.s),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            RadioButton(selected = isSelected, onClick = null)
                            Column(Modifier.weight(1f)) {
                                Text(if (option == NONE) stringResource(R.string.holidays_none) else Holidays.nameOf(option, locale).orEmpty(),
                                    style = MaterialTheme.typography.bodyMedium)
                                if (option == phoneCountry) {
                                    Text(stringResource(R.string.holidays_phone_country), style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSelected(draft.takeIf { it != NONE }) }, modifier = Modifier.testTag("save_holiday_country")) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, modifier = Modifier.testTag("close_holiday_picker")) { Text(stringResource(R.string.cancel)) } },
        modifier = Modifier.popupBorder(popupBorder(), AlertDialogDefaults.shape).testTag("holiday_picker")
            .semantics { testTagsAsResourceId = true }
    )
}

private const val NONE = "NONE"

/** Subtítulo del menú: el país elegido, o que no hay feriados. */
internal fun HolidayCalendar.menuLabel(resources: Resources): String =
    Holidays.nameOf(country, appLocale) ?: resources.getString(R.string.holidays_none)
