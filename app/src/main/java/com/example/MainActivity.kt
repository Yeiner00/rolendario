package com.example

import android.app.Application
import android.os.Bundle
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.SystemBarStyle
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.toMutableStateList
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.example.ui.anim.rememberReducedMotion
import com.example.ui.screens.MainScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.MainViewModel
import com.example.notifications.DayNoteReminders
import java.time.LocalDate

enum class AppScreen {
    MAIN,
    SETTINGS
}

// Enum names are stable Bundle values; no serialization plugin is needed for two destinations.
private val ScreenStackSaver = listSaver<SnapshotStateList<AppScreen>, String>(
    save = { stack -> stack.map { it.name } },
    restore = { names -> names.map { AppScreen.valueOf(it) }.toMutableStateList() }
)

class MainActivity : ComponentActivity() {
    private lateinit var mainViewModel: MainViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application
        mainViewModel = ViewModelProvider(this, MainViewModelFactory(app))[MainViewModel::class.java]
        if (savedInstanceState == null) openNoteIntent(intent)
        setContent {
            val themeMode by mainViewModel.themeMode.collectAsStateWithLifecycle()
            val darkTheme = themeMode.isDark
            SideEffect {
                val barStyle = if (darkTheme) SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    else SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
            }
            MyApplicationTheme(theme = themeMode) {
                // Single activity-scoped instance shared by all destinations (same as before).
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    AppNavHost(mainViewModel = mainViewModel)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        openNoteIntent(intent)
    }

    private fun openNoteIntent(intent: Intent) {
        val date = intent.getStringExtra(DayNoteReminders.EXTRA_DATE) ?: return
        runCatching { LocalDate.parse(date) }.getOrNull()?.let(mainViewModel::openNoteDate)
        intent.removeExtra(DayNoteReminders.EXTRA_DATE)
    }
}

private class MainViewModelFactory(
    private val application: Application
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return MainViewModel(application) as T
    }
}

@Composable
internal fun AppNavHost(mainViewModel: MainViewModel) {
    val backStack = rememberSaveable(AppScreen.MAIN, saver = ScreenStackSaver) {
        mutableStateListOf(AppScreen.MAIN)
    }
    val noteRequest by mainViewModel.noteOpenRequest.collectAsStateWithLifecycle()
    LaunchedEffect(noteRequest) {
        if (noteRequest != null) {
            backStack.clear()
            backStack.add(AppScreen.MAIN)
            mainViewModel.consumeNoteOpenRequest()
        }
    }
    // Honor system "Remove animations": crossfade only when animator scale is 0.
    val reduceMotion = rememberReducedMotion()

    val duration = if (reduceMotion) 0 else 400
    val navigateBack: () -> Unit = {
        if (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
    }
    NavDisplay(
        backStack = backStack,
        onBack = navigateBack,
        entryDecorators = listOf(rememberSaveableStateHolderNavEntryDecorator()),
        transitionSpec = { fadeIn(tween(duration)) togetherWith fadeOut(tween(duration)) },
        popTransitionSpec = { fadeIn(tween(duration)) togetherWith fadeOut(tween(duration)) },
        predictivePopTransitionSpec = { fadeIn(tween(duration)) togetherWith fadeOut(tween(duration)) },
        entryProvider = entryProvider {
            entry(AppScreen.MAIN) {
                MainScreen(
                    viewModel = mainViewModel,
                    onNavigateToSettings = {
                        if (backStack.last() != AppScreen.SETTINGS) backStack.add(AppScreen.SETTINGS)
                    }
                )
            }
            entry(AppScreen.SETTINGS) {
                SettingsScreen(viewModel = mainViewModel, onNavigateBack = navigateBack)
            }
        }
    )
}
