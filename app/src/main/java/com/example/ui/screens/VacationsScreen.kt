package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.viewmodel.MainViewModel
import com.example.utils.VacationOption
import java.time.format.DateTimeFormatter
import java.util.*

private val localeCR = Locale.Builder().setLanguage("es").setRegion("CR").build()

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VacationsScreen(
    viewModel: MainViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val vacationDays by viewModel.vacationDaysCount.collectAsStateWithLifecycle()
    val options by viewModel.vacationOptions.collectAsStateWithLifecycle()
    var daysInput by remember(vacationDays) { mutableStateOf(vacationDays.toString()) }
    var hasCalculated by remember { mutableStateOf(false) }

    val dateFormatter = DateTimeFormatter.ofPattern("d 'de' MMMM, yyyy", localeCR)

    LaunchedEffect(Unit) {
        viewModel.clearVacationOptions()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Calculadora de Vacaciones", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack, modifier = Modifier.testTag("back_button")) {
                        Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Regresar")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
                .padding(horizontal = 12.dp)
        ) {
            // Inputs Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(10.dp))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = daysInput,
                    onValueChange = { input ->
                        daysInput = input
                        hasCalculated = false
                        viewModel.clearVacationOptions()
                        val parsed = input.toIntOrNull()
                        if (parsed != null && parsed > 0) {
                            viewModel.setVacationDays(parsed)
                        }
                    },
                    label = { Text("Días Disponibles") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp)
                        .testTag("vacation_days_input")
                )

                Button(
                    shape = RoundedCornerShape(8.dp),
                    onClick = {
                        val parsed = daysInput.toIntOrNull()
                        if (parsed != null && parsed > 0) {
                            viewModel.setVacationDays(parsed)
                            viewModel.calculateVacationOptions()
                            hasCalculated = true
                            Toast.makeText(context, "Calculando mejores combinaciones...", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(context, "Por favor ingrese un número de días válido", Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp)
                        .testTag("vacation_calculate_button")
                ) {
                    Text("Calcular", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (hasCalculated) {
                Text(
                    text = "Mejores opciones (${options.size})",
                    fontWeight = FontWeight.Black,
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(bottom = 6.dp)
                )

                if (options.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No se encontraron ofertas viables en el rango de fechas actual.\nConfirme su configuración de rol en ajustes.",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 80.dp)
                    ) {
                        itemsIndexed(options) { idx, option ->
                            VacationOptionCard(
                                option = option,
                                rankIndex = idx + 1,
                                dateFormatter = dateFormatter
                            )
                        }
                    }
                }
            } else {
                Spacer(modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun VacationOptionCard(
    option: VacationOption,
    rankIndex: Int,
    dateFormatter: DateTimeFormatter
) {
    val startStr = option.startDate.format(dateFormatter)
    val endStr = option.endDate.format(dateFormatter)
    val compactDateFormatter = DateTimeFormatter.ofPattern("d/M", localeCR)
    val sundayText = option.sundaysIncluded
        .joinToString(", ") { it.format(compactDateFormatter) }
        .ifBlank { "0" }
    val holidayText = option.holidaysIncluded
        .joinToString(", ") { (name, date) -> "${date.format(compactDateFormatter)} $name" }
        .ifBlank { "0" }

    Card(
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier.fillMaxWidth().testTag("vacation_option_$rankIndex")
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            // Header: Rank + total enjoyed count
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "OPCIÓN #$rankIndex",
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Days enjoyed pill badge
                Box(
                    modifier = Modifier
                        .background(
                            color = MaterialTheme.colorScheme.primary,
                            shape = RoundedCornerShape(6.dp)
                        )
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "${option.totalEnjoyedDays} días libres corridos",
                        color = Color.White,
                        fontWeight = FontWeight.Black,
                        fontSize = 12.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Dates range row
            Row(verticalAlignment = Alignment.Top) {
                Icon(
                    imageVector = Icons.Filled.DateRange,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp).padding(top = 2.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Column {
                    Text(
                        text = "Rango de Vacaciones:",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Desde: $startStr\nHasta: $endStr",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        lineHeight = 18.sp
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(vertical = 8.dp))

            // Roster elements layout breakdowns
            Text(
                text = "Desglose:",
                fontSize = 11.sp,
                fontWeight = FontWeight.Black,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(bottom = 4.dp)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = "• Domingos: $sundayText", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(text = "• Feriados: $holidayText", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
