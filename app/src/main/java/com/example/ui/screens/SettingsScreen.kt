package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.anim.rememberReducedMotion
import com.example.ui.viewmodel.ConfigSaveState
import com.example.ui.viewmodel.MainViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: MainViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val config by viewModel.shiftConfig.collectAsStateWithLifecycle()

    var draft by rememberSaveable(viewModel, stateSaver = SettingsDraft.Saver) { mutableStateOf(SettingsDraft.from(config)) }
    LaunchedEffect(config) { draft = draft.merge(config) }
    val patternSaveState by viewModel.patternSaveState.collectAsStateWithLifecycle()
    val labelsSaveState by viewModel.labelsSaveState.collectAsStateWithLifecycle()
    val patternSaving = patternSaveState == ConfigSaveState.Saving
    val labelsSaving = labelsSaveState == ConfigSaveState.Saving

    // Navigation sub-screen state
    var currentSubScreen by rememberSaveable(viewModel) { mutableStateOf<SettingsSubCategory?>(null) }
    val snackbarHostState = remember(viewModel) { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val reducedMotion = rememberReducedMotion()

    LaunchedEffect(patternSaveState) {
        when (val result = patternSaveState) {
            is ConfigSaveState.Success -> {
                draft = draft.acceptPattern(result.config)
                if (currentSubScreen == SettingsSubCategory.SHIFT_CONFIG) currentSubScreen = null
                scope.launch { snackbarHostState.showSnackbar("Configuración del rol guardada") }
                viewModel.consumePatternSave(result)
            }
            ConfigSaveState.Error -> {
                scope.launch { snackbarHostState.showSnackbar("No se pudo guardar. Inténtalo de nuevo.", withDismissAction = true) }
                viewModel.consumePatternSave(patternSaveState)
            }
            else -> Unit
        }
    }
    LaunchedEffect(labelsSaveState) {
        when (val result = labelsSaveState) {
            is ConfigSaveState.Success -> {
                draft = draft.acceptLabels(result.config)
                scope.launch { snackbarHostState.showSnackbar("Etiquetas guardadas") }
                viewModel.consumeLabelsSave(result)
            }
            ConfigSaveState.Error -> {
                scope.launch { snackbarHostState.showSnackbar("No se pudo guardar. Inténtalo de nuevo.", withDismissAction = true) }
                viewModel.consumeLabelsSave(labelsSaveState)
            }
            else -> Unit
        }
    }

    // El gesto/botón del sistema retrocede primero dentro de Ajustes.
    BackHandler(enabled = currentSubScreen != null) {
        currentSubScreen = null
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
                    } else {
                        (fadeIn(animationSpec = tween(150))).togetherWith(fadeOut(animationSpec = tween(150)))
                    }
                },
                label = "settings_subscreen_transition",
                modifier = Modifier.fillMaxSize()
            ) { subScreen ->
                if (subScreen == null) {
                    // MAIN LIST OF OPTIONS
                    SettingsOptions { currentSubScreen = it }
                } else {
                    // ACTIVE SUB-SCREEN FOR SPECIFIC SETTING
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        item {
                            when (subScreen) {
                                SettingsSubCategory.SHIFT_CONFIG -> ShiftPatternSettings(
                                    draft = draft,
                                    onDraftChange = { draft = it },
                                    patternSaving = patternSaving,
                                    onSave = {
                                        snackbarHostState.currentSnackbarData?.dismiss()
                                        viewModel.saveShiftConfig(draft.workDays.trim().toInt(), draft.freeDays.trim().toInt(),
                                            draft.referenceDate.trim(), draft.referenceType)
                                    }
                                )
                                SettingsSubCategory.LABELS -> LabelSettings(
                                    draft = draft,
                                    onDraftChange = { draft = it },
                                    labelsSaving = labelsSaving,
                                    onSave = {
                                        snackbarHostState.currentSnackbarData?.dismiss()
                                        viewModel.saveLabels(draft.workLabel, draft.freeLabel)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
