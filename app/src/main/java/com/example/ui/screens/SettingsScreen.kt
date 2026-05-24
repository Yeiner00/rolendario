package com.example.ui.screens

import android.Manifest
import android.app.DatePickerDialog
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.entity.CustomPayDate
import com.example.ui.viewmodel.MainViewModel
import java.time.LocalDate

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
    CALENDAR_SYNC(
        title = "Sincronización Calendar",
        description = "Sincroniza tus anotaciones e información de turnos de forma bidireccional con Google Calendar.",
        icon = Icons.Filled.Refresh
    ),
    COLOR_THEMES(
        title = "Temas de Colores",
        description = "Personaliza de manera sencilla los colores para tus días laborados y días de descanso.",
        icon = Icons.Filled.Edit
    ),
    PAY_DATES(
        title = "Fechas y Estilo de Pago",
        description = "Gestiona tus fechas de cobro, aguinaldos y define el indicador visual para el calendario.",
        icon = Icons.AutoMirrored.Filled.List
    ),
    NOTIFICATIONS(
        title = "Notificaciones Push",
        description = "Activa o solicita permisos del sistema para alertas y recordatorios locales de tus turnos.",
        icon = Icons.Filled.Notifications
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
    val allPayDates by viewModel.allPayDates.collectAsStateWithLifecycle()
    val syncEnabled by viewModel.calendarSyncEnabled.collectAsStateWithLifecycle()

    var workDaysInput by remember(config) { mutableStateOf(config.workDays.toString()) }
    var freeDaysInput by remember(config) { mutableStateOf(config.freeDays.toString()) }
    var referenceDateInput by remember(config) { mutableStateOf(config.referenceDate) }
    var referenceTypeInput by remember(config) { mutableStateOf(config.referenceType) }
    var workLabelInput by remember(config) { mutableStateOf(config.workLabel) }
    var freeLabelInput by remember(config) { mutableStateOf(config.freeLabel) }

    // Color theme pickers list
    val workColors = listOf(
        Color(0xFFD32F2F), // Bright Red
        Color(0xFF1B5E20), // Forest Green
        Color(0xFF0D47A1), // Navy Blue
        Color(0xFFE65100), // Rich Orange
        Color(0xFFFD7E14), // Amber/Orange
        Color(0xFF006064), // Cyan Dark
        Color(0xFF311B92), // Deep Purple
        Color(0xFF263238), // Dark Slate
        Color(0xFFC71585)  // Violet/Pink
    )

    val freeColors = listOf(
        Color(0xFFFFCDD2), // Light rose
        Color(0xFFFFAB91), // Coral
        Color(0xFFFFCC80), // Orange
        Color(0xFFFFF176), // Bright yellow
        Color(0xFFA5D6A7), // Green
        Color(0xFF80DEEA), // Cyan
        Color(0xFF90CAF9), // Blue
        Color(0xFFCE93D8), // Purple
        Color(0xFFF48FB1)  // Pink
    )

    // Pay date adds
    var newPayDate by remember { mutableStateOf(LocalDate.now().toString()) }
    var newPayLabel by remember { mutableStateOf("") }

    // Navigation sub-screen state
    var currentSubScreen by remember { mutableStateOf<SettingsSubCategory?>(null) }

    // Request permissions launcher for Calendar
    val calendarPermissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val granted = permissions.values.all { it }
        if (granted) {
            viewModel.toggleCalendarSync(true)
            Toast.makeText(context, "Sincronización con Google Calendar Activada", Toast.LENGTH_SHORT).show()
        } else {
            viewModel.toggleCalendarSync(false)
            Toast.makeText(context, "Permisos denegados. No se puede sincronizar.", Toast.LENGTH_LONG).show()
        }
    }

    // Request dynamic permission launcher for push notifications (Android 13+)
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            Toast.makeText(context, "Notificaciones activadas satisfactoriamente", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(context, "Permisos de notificación denegados", Toast.LENGTH_SHORT).show()
        }
    }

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
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
        ) {
            AnimatedContent(
                targetState = currentSubScreen,
                transitionSpec = {
                    if (targetState != null) {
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
                                    .clickable { currentSubScreen = category }
                                    .testTag("config_card_${category.name.lowercase()}"),
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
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
                                                fontSize = 15.sp,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = category.description,
                                                fontSize = 12.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                lineHeight = 16.sp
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
                                                    singleLine = true
                                                )
                                                OutlinedTextField(
                                                    value = freeDaysInput,
                                                    onValueChange = { freeDaysInput = it },
                                                    label = { Text("Días Libres") },
                                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                    modifier = Modifier.weight(1f).testTag("free_days_input"),
                                                    singleLine = true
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
                                                        fontSize = 12.sp,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                    Text(
                                                        text = referenceDateInput,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 15.sp,
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                }
                                                Icon(Icons.Filled.Edit, contentDescription = "Elegir Fecha Anclaje")
                                            }

                                            Spacer(modifier = Modifier.height(12.dp))

                                            // Reference type segment
                                            Text(
                                                text = "En la fecha de referencia, mi rol inicia en:",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Row(
                                                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    modifier = Modifier
                                                        .clickable { referenceTypeInput = "WORK" }
                                                        .padding(vertical = 4.dp)
                                                ) {
                                                    RadioButton(selected = referenceTypeInput == "WORK", onClick = { referenceTypeInput = "WORK" })
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text("Días Trabajados", fontSize = 13.sp)
                                                }
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    modifier = Modifier
                                                        .clickable { referenceTypeInput = "FREE" }
                                                        .padding(vertical = 4.dp)
                                                ) {
                                                    RadioButton(selected = referenceTypeInput == "FREE", onClick = { referenceTypeInput = "FREE" })
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text("Días Libres", fontSize = 13.sp)
                                                }
                                            }

                                            Spacer(modifier = Modifier.height(16.dp))

                                            // Save Button
                                            Button(
                                                onClick = {
                                                    val workCount = workDaysInput.toIntOrNull() ?: 8
                                                    val freeCount = freeDaysInput.toIntOrNull() ?: 8
                                                    viewModel.saveShiftConfig(
                                                        work = workCount,
                                                        free = freeCount,
                                                        refDate = referenceDateInput,
                                                        refType = referenceTypeInput
                                                    )
                                                    Toast.makeText(context, "Configuración del Rol guardada con éxito", Toast.LENGTH_SHORT).show()
                                                    currentSubScreen = null // Go back to options automatically
                                                },
                                                modifier = Modifier.fillMaxWidth(),
                                                shape = RoundedCornerShape(8.dp)
                                            ) {
                                                Text("Guardar Cambios de Rol")
                                            }
                                        }
                                    }
                                }
                            }
                            SettingsSubCategory.CALENDAR_SYNC -> {
                                item {
                                    Card(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                                    ) {
                                        Column(modifier = Modifier.padding(16.dp)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Icon(Icons.Filled.Refresh, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text(
                                                        text = "Sincronización de Cuenta",
                                                        fontWeight = FontWeight.Bold,
                                                        style = MaterialTheme.typography.titleMedium
                                                    )
                                                }
                                                Switch(
                                                    checked = syncEnabled,
                                                    onCheckedChange = { isEnabled ->
                                                        if (isEnabled) {
                                                            val readCalendar = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR)
                                                            val writeCalendar = ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_CALENDAR)
                                                            if (readCalendar == PackageManager.PERMISSION_GRANTED && writeCalendar == PackageManager.PERMISSION_GRANTED) {
                                                                viewModel.toggleCalendarSync(true)
                                                            } else {
                                                                calendarPermissionsLauncher.launch(
                                                                    arrayOf(
                                                                        Manifest.permission.READ_CALENDAR,
                                                                        Manifest.permission.WRITE_CALENDAR
                                                                    )
                                                                )
                                                            }
                                                        } else {
                                                            viewModel.toggleCalendarSync(false)
                                                        }
                                                    },
                                                    modifier = Modifier.testTag("gcal_sync_switch")
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(10.dp))
                                            Text(
                                                text = "Habilita la lectura y escritura bidireccional automática de anotaciones mediante la cuenta de sincronización por defecto de tu dispositivo Android.",
                                                fontSize = 12.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                lineHeight = 18.sp
                                            )
                                        }
                                    }
                                }
                            }
                            SettingsSubCategory.COLOR_THEMES -> {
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
                                                Text(text = "Elige tus Colores", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                                            }

                                            Spacer(modifier = Modifier.height(14.dp))

                                            Text(text = "Etiquetas del calendario:", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                            Spacer(modifier = Modifier.height(6.dp))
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
                                                    Toast.makeText(context, "Etiquetas guardadas", Toast.LENGTH_SHORT).show()
                                                },
                                                enabled = workLabelInput.isNotBlank() && freeLabelInput.isNotBlank(),
                                                shape = RoundedCornerShape(8.dp),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Text("Guardar etiquetas")
                                            }

                                            Spacer(modifier = Modifier.height(16.dp))

                                            // Work colors row selection
                                            Text(text = "Color para ${config.workLabel}:", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .horizontalScroll(rememberScrollState())
                                                    .padding(top = 6.dp, bottom = 14.dp)
                                            ) {
                                                workColors.forEach { color ->
                                                    val isSelected = config.workColorArgb == color.toArgb()
                                                    Box(
                                                        modifier = Modifier
                                                            .size(40.dp)
                                                            .clip(CircleShape)
                                                            .background(color)
                                                            .clickable { viewModel.saveColors(color.toArgb(), config.freeColorArgb) }
                                                            .border(
                                                                width = if (isSelected) 3.dp else 1.dp,
                                                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                                                shape = CircleShape
                                                            )
                                                    )
                                                }
                                            }

                                            Spacer(modifier = Modifier.height(6.dp))

                                            // Free colors row selection
                                            Text(text = "Color para ${config.freeLabel}:", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .horizontalScroll(rememberScrollState())
                                                    .padding(top = 6.dp, bottom = 14.dp)
                                            ) {
                                                freeColors.forEach { color ->
                                                    val isSelected = config.freeColorArgb == color.toArgb()
                                                    Box(
                                                        modifier = Modifier
                                                            .size(40.dp)
                                                            .clip(CircleShape)
                                                            .background(color)
                                                            .clickable { viewModel.saveColors(config.workColorArgb, color.toArgb()) }
                                                            .border(
                                                                width = if (isSelected) 3.dp else 1.dp,
                                                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                                                shape = CircleShape
                                                            )
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            SettingsSubCategory.PAY_DATES -> {
                                // Section: PAY_DATES display configuration
                                item {
                                    Card(
                                        modifier = Modifier.fillMaxWidth().testTag("config_pay_dates_visibility_card"),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                                    ) {
                                        Column(modifier = Modifier.padding(16.dp)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Icon(Icons.Filled.Star, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text(
                                                        text = "Visualizar Días de Pago",
                                                        fontWeight = FontWeight.Bold,
                                                        style = MaterialTheme.typography.titleMedium
                                                    )
                                                }
                                                Switch(
                                                    checked = config.showPayDates,
                                                    onCheckedChange = { isEnabled ->
                                                        viewModel.savePayDateSettings(isEnabled, config.payDateIndicatorStyle)
                                                    },
                                                    modifier = Modifier.testTag("show_pay_dates_switch")
                                                )
                                            }
                                            
                                            Spacer(modifier = Modifier.height(6.dp))
                                            
                                            Text(
                                                text = "Habilita o deshabilita la visualización de los días de pago (salario, quincenas, aguinaldo) en tu calendario.",
                                                fontSize = 11.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                lineHeight = 15.sp
                                            )

                                            if (config.showPayDates) {
                                                Spacer(modifier = Modifier.height(14.dp))
                                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                                Spacer(modifier = Modifier.height(12.dp))

                                                Text(
                                                    text = "Estilo de Indicador Visual:",
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 12.sp,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                
                                                Spacer(modifier = Modifier.height(8.dp))

                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    // Style Option: DOT
                                                    val isDotSelected = config.payDateIndicatorStyle == "DOT"
                                                    OutlinedButton(
                                                        onClick = { viewModel.savePayDateSettings(true, "DOT") },
                                                        modifier = Modifier.weight(1f),
                                                        colors = ButtonDefaults.outlinedButtonColors(
                                                            containerColor = if (isDotSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
                                                        ),
                                                        border = BorderStroke(
                                                            width = 1.dp,
                                                            color = if (isDotSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                                                        ),
                                                        shape = RoundedCornerShape(8.dp)
                                                    ) {
                                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                                            Box(
                                                                modifier = Modifier
                                                                    .size(8.dp)
                                                                    .clip(CircleShape)
                                                                    .background(Color(0xFFFFB300))
                                                            )
                                                            Spacer(modifier = Modifier.width(6.dp))
                                                            Text("Punto", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface)
                                                        }
                                                    }

                                                    // Style Option: DOLLAR
                                                    val isDollarSelected = config.payDateIndicatorStyle == "DOLLAR"
                                                    OutlinedButton(
                                                        onClick = { viewModel.savePayDateSettings(true, "DOLLAR") },
                                                        modifier = Modifier.weight(1f),
                                                        colors = ButtonDefaults.outlinedButtonColors(
                                                            containerColor = if (isDollarSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
                                                        ),
                                                        border = BorderStroke(
                                                            width = 1.dp,
                                                            color = if (isDollarSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                                                        ),
                                                        shape = RoundedCornerShape(8.dp)
                                                    ) {
                                                        Text("$ Dólar", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                                    }

                                                    // Style Option: BILL
                                                    val isBillSelected = config.payDateIndicatorStyle == "BILL"
                                                    OutlinedButton(
                                                        onClick = { viewModel.savePayDateSettings(true, "BILL") },
                                                        modifier = Modifier.weight(1f),
                                                        colors = ButtonDefaults.outlinedButtonColors(
                                                            containerColor = if (isBillSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
                                                        ),
                                                        border = BorderStroke(
                                                            width = 1.dp,
                                                            color = if (isBillSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                                                        ),
                                                        shape = RoundedCornerShape(8.dp)
                                                    ) {
                                                        Text("💵 Billete", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                // List and Manager for PayDates
                                item {
                                    Card(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                                    ) {
                                        Column(modifier = Modifier.padding(16.dp)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(Icons.AutoMirrored.Filled.List, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(text = "Editar Fechas de Pago", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                                            }

                                            Spacer(modifier = Modifier.height(14.dp))

                                            Text(text = "Agregar Nueva Fecha de Pago:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                            Row(
                                                modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Button(
                                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                                                    shape = RoundedCornerShape(8.dp),
                                                    onClick = {
                                                        val parsed = try { LocalDate.parse(newPayDate) } catch(e: Exception) { LocalDate.now() }
                                                        DatePickerDialog(
                                                            context,
                                                            { _, y, m, d ->
                                                                newPayDate = String.format("%04d-%02d-%02d", y, m + 1, d)
                                                            },
                                                            parsed.year, parsed.monthValue - 1, parsed.dayOfMonth
                                                        ).show()
                                                    },
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Text(newPayDate, fontSize = 11.sp, maxLines = 1)
                                                }

                                                OutlinedTextField(
                                                    value = newPayLabel,
                                                    onValueChange = { newPayLabel = it },
                                                    label = { Text("Etiq. quincena/aguinaldo") },
                                                    singleLine = true,
                                                    modifier = Modifier.weight(1.3f),
                                                    textStyle = LocalTextStyle.current.copy(fontSize = 11.sp)
                                                )

                                                IconButton(
                                                    onClick = {
                                                        if (newPayLabel.isNotEmpty()) {
                                                            viewModel.addPayDate(newPayDate, newPayLabel)
                                                            newPayLabel = ""
                                                            Toast.makeText(context, "Fecha de pago agregada", Toast.LENGTH_SHORT).show()
                                                        }
                                                    },
                                                    modifier = Modifier
                                                        .size(40.dp)
                                                        .clip(CircleShape)
                                                        .background(MaterialTheme.colorScheme.primary)
                                                ) {
                                                    Icon(Icons.Filled.Add, contentDescription = "Guardar Fecha de Pago", tint = Color.White)
                                                }
                                            }

                                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(vertical = 10.dp))

                                            Text(text = "Rango de Fechas Registradas:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)

                                            Column(
                                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(vertical = 6.dp)
                                            ) {
                                                if (allPayDates.isEmpty()) {
                                                    Text("No hay fechas de pago guardadas", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(8.dp))
                                                } else {
                                                    allPayDates.forEach { pd ->
                                                        Row(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .padding(vertical = 2.dp)
                                                                .background(MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(4.dp))
                                                                .padding(start = 8.dp, end = 2.dp, top = 2.dp, bottom = 2.dp),
                                                            horizontalArrangement = Arrangement.SpaceBetween,
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            Column {
                                                                Text(text = pd.label, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                                                Text(text = pd.date, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                            }
                                                            IconButton(onClick = { viewModel.deletePayDate(pd) }) {
                                                                Icon(Icons.Filled.Delete, contentDescription = "Borrar", tint = Color.Red, modifier = Modifier.size(18.dp))
                                                            }
                                                        }
                                                    }
                                                }
                                            }

                                            Spacer(modifier = Modifier.height(4.dp))

                                            TextButton(
                                                onClick = {
                                                    viewModel.resetPayDates()
                                                    Toast.makeText(context, "Fechas restablecidas satisfactoriamente", Toast.LENGTH_SHORT).show()
                                                },
                                                modifier = Modifier.fillMaxWidth(),
                                                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                                            ) {
                                                Icon(Icons.Filled.Refresh, contentDescription = "Reset", modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Restaurar Fechas de Pago 2026 Originales")
                                            }
                                        }
                                    }
                                }
                            }
                            SettingsSubCategory.NOTIFICATIONS -> {
                                item {
                                    Card(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                                    ) {
                                        Column(modifier = Modifier.padding(16.dp)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(Icons.Filled.Notifications, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(text = "Alertas de Turnos", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                                            }

                                            Spacer(modifier = Modifier.height(10.dp))
                                            Text(
                                                text = "Habilita alertas locales para recordarte con anticipación tus días de trabajo en tu dispositivo.",
                                                fontSize = 12.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                lineHeight = 18.sp
                                            )
                                            Spacer(modifier = Modifier.height(14.dp))

                                            Button(
                                                onClick = {
                                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                                        val status = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                                                        if (status != PackageManager.PERMISSION_GRANTED) {
                                                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                                        } else {
                                                            Toast.makeText(context, "Las notificaciones locales del sistema ya se encuentran habilitadas", Toast.LENGTH_SHORT).show()
                                                        }
                                                    } else {
                                                        Toast.makeText(context, "Las notificaciones locales del sistema ya se encuentran habilitadas", Toast.LENGTH_SHORT).show()
                                                    }
                                                },
                                                modifier = Modifier.fillMaxWidth(),
                                                shape = RoundedCornerShape(8.dp)
                                            ) {
                                                Text("Verificar / Solicitar Permisos")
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
