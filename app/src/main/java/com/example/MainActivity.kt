package com.example

import android.app.Application
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.tween
import androidx.compose.animation.*
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.ui.screens.MainScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.MainViewModel

enum class AppScreen(val route: String) {
    MAIN("main"),
    SETTINGS("settings")
}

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
    val navController = rememberNavController()
    // Honor system "Remove animations": crossfade only when animator scale is 0.
    val context = LocalContext.current
    val reduceMotion = remember {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE, 1f
        ) == 0f
    }

    NavHost(
        navController = navController,
        startDestination = AppScreen.MAIN.route
    ) {
        composable(
            route = AppScreen.MAIN.route,
            exitTransition = {
                if (reduceMotion) fadeOut(tween(0)) else fadeOut(tween(150))
            },
            popEnterTransition = {
                if (reduceMotion) fadeIn(tween(0)) else fadeIn(tween(150))
            }
        ) {
            MainScreen(
                viewModel = mainViewModel,
                onNavigateToSettings = { navController.navigate(AppScreen.SETTINGS.route) }
            )
        }
        composable(
            route = AppScreen.SETTINGS.route,
            enterTransition = {
                if (reduceMotion) fadeIn(tween(0)) else fadeIn(tween(150))
            },
            popExitTransition = {
                if (reduceMotion) fadeOut(tween(0)) else fadeOut(tween(150))
            }
        ) {
            SettingsScreen(
                viewModel = mainViewModel,
                onNavigateBack = { navController.popBackStack() }
            )
        }
    }
}
