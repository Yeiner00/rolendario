package io.github.yeiner00.rolendario.ui.screens

import io.github.yeiner00.rolendario.ui.theme.popupContainerColor
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.painterResource
import io.github.yeiner00.rolendario.R
import io.github.yeiner00.rolendario.ui.theme.Radius
import io.github.yeiner00.rolendario.ui.theme.Spacing
import io.github.yeiner00.rolendario.ui.anim.DialogFade
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import java.time.YearMonth

@Composable
fun MonthYearSelectorDialog(
    initialMonth: YearMonth,
    onDismiss: () -> Unit,
    onMonthSelected: (YearMonth) -> Unit
) {
    var selectedYear by remember(initialMonth) { mutableIntStateOf(initialMonth.year) }
    val maxHeight = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() } * 0.9f
    val monthsShort = listOf(
        "Ene", "Feb", "Mar", "Abr", "May", "Jun",
        "Jul", "Ago", "Sep", "Oct", "Nov", "Dic"
    )

    Dialog(onDismissRequest = onDismiss) {
        DialogFade()
        Surface(
            // Mismo contenedor que los demás diálogos (AlertDialog): forma, color y relleno.
            shape = MaterialTheme.shapes.extraLarge,
            color = popupContainerColor(),
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 400.dp)
                .heightIn(max = maxHeight)
        ) {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()).padding(Spacing.xl),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Header: < Year >
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { selectedYear-- }) {
                        Icon(
                            painter = painterResource(R.drawable.symbol_keyboard_arrow_left),
                            contentDescription = "Año Anterior"
                        )
                    }
                    Text(
                        text = selectedYear.toString(),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    IconButton(onClick = { selectedYear++ }) {
                        Icon(
                            painter = painterResource(R.drawable.symbol_keyboard_arrow_right),
                            contentDescription = "Año Siguiente"
                        )
                    }
                }

                Spacer(modifier = Modifier.height(Spacing.l))

                // Grid 3 columns x 4 rows
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(Spacing.s)
                ) {
                    for (row in 0 until 4) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(Spacing.s)
                        ) {
                            for (col in 0 until 3) {
                                val monthIndex = row * 3 + col
                                val isCurrentSelection = initialMonth.year == selectedYear && initialMonth.monthValue == (monthIndex + 1)
                                
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(1.5f)
                                        .clip(Radius.control)
                                        .background(
                                            if (isCurrentSelection) MaterialTheme.colorScheme.primaryContainer
                                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                        )
                                        .clickable(role = Role.Button, onClickLabel = "Elegir mes") {
                                            onMonthSelected(YearMonth.of(selectedYear, monthIndex + 1))
                                        }
                                        .border(
                                            width = if (isCurrentSelection) 2.dp else 0.dp,
                                            color = if (isCurrentSelection) MaterialTheme.colorScheme.primary else Color.Transparent,
                                            shape = Radius.control
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = monthsShort[monthIndex],
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (isCurrentSelection) MaterialTheme.colorScheme.onPrimaryContainer
                                                else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(Spacing.xl))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Regresar")
                    }
                }
            }
        }
    }
}
