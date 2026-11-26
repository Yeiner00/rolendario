package io.github.yeiner00.rolendario.ui.screens

import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.res.painterResource
import io.github.yeiner00.rolendario.R

@Composable
internal fun ThemeMenuItems(onOpenThemes: () -> Unit) {
    DropdownMenuItem(
        text = { Text("Temas") },
        leadingIcon = { Icon(painterResource(R.drawable.symbol_palette), contentDescription = null) },
        onClick = onOpenThemes,
        modifier = Modifier.testTag("themes_button")
    )
}

/** Muestra u oculta las fechas de pago del Gobierno en el calendario y el detalle del día. */
@Composable
internal fun PayDatesMenuItem(checked: Boolean, onToggle: () -> Unit) {
    DropdownMenuItem(
        text = { Text("Fechas de pago del Gobierno") },
        leadingIcon = { Icon(painterResource(R.drawable.symbol_payments), contentDescription = null) },
        // La casilla solo refleja el estado; el elemento completo recibe el toque.
        trailingIcon = { Checkbox(checked = checked, onCheckedChange = null) },
        onClick = onToggle,
        modifier = Modifier.testTag("pay_dates_toggle").semantics {
            role = Role.Checkbox
            toggleableState = ToggleableState(checked)
        }
    )
}
