package com.example

import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.toMutableStateList
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.example.ui.anim.rememberReducedMotion
import com.example.ui.screens.MainScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.MainViewModel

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
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application
        setContent {
            MyApplicationTheme {
                // Single activity-scoped instance shared by all destinations (same as before).
                val mainViewModel: MainViewModel = viewModel(
                    factory = MainViewModelFactory(app)
                )

                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    AppNavHost(mainViewModel = mainViewModel)
                }
            }
        }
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
