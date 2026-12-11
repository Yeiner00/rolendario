package io.github.yeiner00.rolendario.ui.screens

import androidx.compose.ui.res.stringResource
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import io.github.yeiner00.rolendario.R

@Composable
internal fun ThemeMenuItems(onOpenThemes: () -> Unit) {
    DropdownMenuItem(
        text = { Text(stringResource(R.string.themes)) },
        leadingIcon = { Icon(painterResource(R.drawable.symbol_palette), contentDescription = null) },
        onClick = onOpenThemes,
        modifier = Modifier.testTag("themes_button")
    )
}
