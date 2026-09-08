package com.example.ui.screens

import android.app.DatePickerDialog
import android.content.Context
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.entity.ReferenceType
import com.example.ui.anim.rememberReducedMotion
import com.example.ui.viewmodel.MainViewModel
import java.time.LocalDate
import kotlinx.coroutines.launch

enum class SettingsSubCategory(
    val title: String,
    val description: String,
    val icon: ImageVector
) {
    SHIFT_CONFIG(
        title = "Configuración del Rol",
        description = "Ajusta tus días de trabajo, días libres, la fecha de referencia y tipo de anclaje de tu ciclo de turnos.",
        icon = Icons.Filled.DateRange
    ),
    LABELS(
        title = "Etiquetas",
        description = "Personaliza los nombres de tus días laborados y días de descanso.",
        icon = Icons.Filled.Edit
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: MainViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val config by viewModel.shiftConfig.collectAsStateWithLifecycle()

    var workDaysInput by remember(config) { mutableStateOf(config.workDays.toString()) }
    var freeDaysInput by remember(config) { mutableStateOf(config.freeDays.toString()) }
    var referenceDateInput by remember(config) { mutableStateOf(config.referenceDate) }
    var referenceTypeInput by remember(config) { mutableStateOf(config.referenceType) }
    var workLabelInput by remember(config) { mutableStateOf(config.workLabel) }
    var freeLabelInput by remember(config) { mutableStateOf(config.freeLabel) }

    val workError = remember(workDaysInput) { validateDayCount(workDaysInput, "Días trabajados") }
    val freeError = remember(freeDaysInput) { validateDayCount(freeDaysInput, "Días libres") }
    val dateError = remember(referenceDateInput) { validateReferenceDate(referenceDateInput) }

    // Navigation sub-screen state
    var currentSubScreen by remember { mutableStateOf<SettingsSubCategory?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val reducedMotion = rememberReducedMotion()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { 
                    Text(
                        text = currentSubScreen?.title ?: "Configuración", 
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium
                    ) 
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            if (currentSubScreen != null) {
                                currentSubScreen = null
                            } else {
                                onNavigateBack()
                            }
                        }, 
                        modifier = Modifier.testTag("back_button")
                    ) {
                        Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Regresar")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
                .imePadding()
                .navigationBarsPadding()
        ) {
            AnimatedContent(
                targetState = currentSubScreen,
                transitionSpec = {
                    if (reducedMotion) {
                        (fadeIn(animationSpec = tween(0))).togetherWith(fadeOut(animationSpec = tween(0)))
                    } else if (targetState != null) {
                        // Subscreen sliding in from right to left with fade
                        (slideInHorizontally { width -> width } + fadeIn(animationSpec = tween(220)))
                            .togetherWith(slideOutHorizontally { width -> -width } + fadeOut(animationSpec = tween(220)))
                    } else {
                        // Returning to main menu: sliding back left to right with fade
                        (slideInHorizontally { width -> -width } + fadeIn(animationSpec = tween(220)))
                            .togetherWith(slideOutHorizontally { width -> width } + fadeOut(animationSpec = tween(220)))
                    }
                },
                label = "settings_subscreen_transition",
                modifier = Modifier.fillMaxSize()
            ) { subScreen ->
                if (subScreen == null) {
                    // MAIN LIST OF OPTIONS
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(SettingsSubCategory.values()) { category ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("config_card_${category.name.lowercase()}"),
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                                onClick = { currentSubScreen = category }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.primaryContainer),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = category.icon,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(16.dp))
                                        Column {
                                            Text(
                                                text = category.title,
                                                fontWeight = FontWeight.Bold,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = category.description,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                        contentDescription = "Configurar",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                } else {
                    // ACTIVE SUB-SCREEN FOR SPECIFIC SETTING
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        when (subScreen) {
                            SettingsSubCategory.SHIFT_CONFIG -> {
                                item {
                                    Card(
                                        modifier = Modifier.fillMaxWidth().testTag("config_rol_card"),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                                    ) {
                                        Column(modifier = Modifier.padding(16.dp)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(Icons.Filled.DateRange, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(text = "Racha de Ciclo de Turnos", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                                            }
                                            
                                            Spacer(modifier = Modifier.height(14.dp))

                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                                OutlinedTextField(
                                                    value = workDaysInput,
                                                    onValueChange = { workDaysInput = it },
                                                    label = { Text("Días Trabajados") },
                                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                    modifier = Modifier.weight(1f).testTag("work_days_input"),
                                                    singleLine = true,
                                                    isError = workError != null,
                                                    supportingText = { if (workError != null) Text(workError, modifier = Modifier.testTag("work_days_error").semantics { liveRegion = LiveRegionMode.Polite }) }
                                                )
                                                OutlinedTextField(
                                                    value = freeDaysInput,
                                                    onValueChange = { freeDaysInput = it },
                                                    label = { Text("Días Libres") },
                                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                    modifier = Modifier.weight(1f).testTag("free_days_input"),
                                                    singleLine = true,
                                                    isError = freeError != null,
                                                    supportingText = { if (freeError != null) Text(freeError, modifier = Modifier.testTag("free_days_error").semantics { liveRegion = LiveRegionMode.Polite }) }
                                                )
                                            }

                                            Spacer(modifier = Modifier.height(12.dp))

                                            // Reference anchor Datepicker
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .background(MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(8.dp))
                                                    .clickable {
                                                        val parsed = try {
                                                            LocalDate.parse(referenceDateInput)
                                                        } catch (e: Exception) {
                                                            LocalDate.now()
                                                        }
                                                        val dpd = DatePickerDialog(
                                                            context,
                                                            { _, year, month, day ->
                                                                referenceDateInput = String.format("%04d-%02d-%02d", year, month + 1, day)
                                                            },
                                                            parsed.year,
                                                            parsed.monthValue - 1,
                                                            parsed.dayOfMonth
                                                        )
                                                        dpd.show()
                                                    }
                                                    .padding(14.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Column {
                                                    Text(
                                                        text = "Fecha de Referencia (Anclaje)",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                    Text(
                                                        text = referenceDateInput,
                                                        fontWeight = FontWeight.Bold,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                }
                                                Icon(Icons.Filled.Edit, contentDescription = "Elegir Fecha Anclaje")
                                            }

                                            if (dateError != null) {
                                                Text(
                                                    text = dateError,
                                                    color = MaterialTheme.colorScheme.error,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    modifier = Modifier.padding(top = 4.dp).testTag("reference_date_error").semantics { liveRegion = LiveRegionMode.Polite }
                                                )
                                            }

                                            Spacer(modifier = Modifier.height(12.dp))

                                            // Reference type segment
                                            Text(
                                                text = "En la fecha de referencia, mi rol inicia en:",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Medium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Row(
                                                modifier = Modifier.fillMaxWidth().padding(top = 4.dp).selectableGroup(),
                                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(8.dp))
                                                        .clickable(role = Role.RadioButton) { referenceTypeInput = ReferenceType.WORK }
                                                        .padding(vertical = 8.dp, horizontal = 4.dp)
                                                        .sizeIn(minHeight = 48.dp)
                                                ) {
                                                    RadioButton(selected = referenceTypeInput == ReferenceType.WORK, onClick = { referenceTypeInput = ReferenceType.WORK })
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text("Días Trabajados", style = MaterialTheme.typography.bodySmall)
                                                }
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(8.dp))
                                                        .clickable(role = Role.RadioButton) { referenceTypeInput = ReferenceType.FREE }
                                                        .padding(vertical = 8.dp, horizontal = 4.dp)
                                                        .sizeIn(minHeight = 48.dp)
                                                ) {
                                                    RadioButton(selected = referenceTypeInput == ReferenceType.FREE, onClick = { referenceTypeInput = ReferenceType.FREE })
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text("Días Libres", style = MaterialTheme.typography.bodySmall)
                                                }
                                            }

                                            Spacer(modifier = Modifier.height(16.dp))

                                            // Save Button
                                            Button(
                                                onClick = {
                                                    val workCount = workDaysInput.trim().toInt()
                                                    val freeCount = freeDaysInput.trim().toInt()
                                                    viewModel.saveShiftConfig(
                                                        work = workCount,
                                                        free = freeCount,
                                                        refDate = referenceDateInput.trim(),
                                                        refType = referenceTypeInput
                                                    )
                                                    scope.launch { snackbarHostState.showSnackbar("Configuración del rol guardada") }
                                                    currentSubScreen = null // Go back to options automatically
                                                },
                                                enabled = listOf(workError, freeError, dateError).all { it == null },
                                                modifier = Modifier.fillMaxWidth(),
                                                shape = RoundedCornerShape(8.dp)
                                            ) {
                                                Text("Guardar Cambios de Rol")
                                            }
                                        }
                                    }
                                }
                            }
                            SettingsSubCategory.LABELS -> {
                                item {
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
                                                onValueChange = { workLabelInput = it },
                                                label = { Text("Etiqueta para trabajo") },
                                                singleLine = true,
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                            Spacer(modifier = Modifier.height(8.dp))
                                            OutlinedTextField(
                                                value = freeLabelInput,
                                                onValueChange = { freeLabelInput = it },
                                                label = { Text("Etiqueta para libres") },
                                                singleLine = true,
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                            Spacer(modifier = Modifier.height(8.dp))
                                            Button(
                                                onClick = {
                                                    viewModel.saveLabels(workLabelInput, freeLabelInput)
                                                    scope.launch { snackbarHostState.showSnackbar("Etiquetas guardadas") }
                                                },
                                                enabled = workLabelInput.isNotBlank() && freeLabelInput.isNotBlank(),
                                                shape = RoundedCornerShape(8.dp),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Text("Guardar etiquetas")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// Rango 1..31: un ciclo de racha razonable cabe en un mes; valores fuera de
// ese rango casi siempre son errores de tipeo (0, negativos, >31).
internal fun validateDayCount(input: String, fieldName: String, min: Int = 1, max: Int = 31): String? {
    val v = input.trim().toIntOrNull() ?: return "$fieldName debe ser un número entre $min y $max"
    return if (v in min..max) null else "$fieldName debe estar entre $min y $max"
}

internal fun validateReferenceDate(input: String): String? {
    return try { java.time.LocalDate.parse(input.trim()); null } catch (e: Exception) { "Fecha inválida (usa el selector de fecha)" }
}
