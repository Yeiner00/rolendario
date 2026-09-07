package com.example

import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.*
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.ui.screens.MainScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.VacationsScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.MainViewModel

enum class AppScreen(val route: String) {
    MAIN("main"),
    SETTINGS("settings"),
    VACATIONS("vacations")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                // Single activity-scoped instance shared by all destinations (same as before).
                val mainViewModel: MainViewModel = viewModel()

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

@Composable
private fun AppNavHost(mainViewModel: MainViewModel) {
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
                if (reduceMotion) fadeOut(animationSpec = tween(150))
                else slideOutOfContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.Start,
                    animationSpec = tween(400)
                ) + fadeOut()
            },
            popEnterTransition = {
                if (reduceMotion) fadeIn(animationSpec = tween(150))
                else slideIntoContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.End,
                    animationSpec = tween(400)
                ) + fadeIn()
            }
        ) {
            MainScreen(
                viewModel = mainViewModel,
                onNavigateToSettings = { navController.navigate(AppScreen.SETTINGS.route) },
                onNavigateToCalculator = { navController.navigate(AppScreen.VACATIONS.route) }
            )
        }
        composable(
            route = AppScreen.SETTINGS.route,
            enterTransition = {
                if (reduceMotion) fadeIn(animationSpec = tween(150))
                else slideIntoContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.Start,
                    animationSpec = tween(400)
                ) + fadeIn()
            },
            popExitTransition = {
                if (reduceMotion) fadeOut(animationSpec = tween(150))
                else slideOutOfContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.End,
                    animationSpec = tween(400)
                ) + fadeOut()
            }
        ) {
            SettingsScreen(
                viewModel = mainViewModel,
                onNavigateBack = { navController.popBackStack() }
            )
        }
        composable(
            route = AppScreen.VACATIONS.route,
            enterTransition = {
                if (reduceMotion) fadeIn(animationSpec = tween(150))
                else slideIntoContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.Start,
                    animationSpec = tween(400)
                ) + fadeIn()
            },
            popExitTransition = {
                if (reduceMotion) fadeOut(animationSpec = tween(150))
                else slideOutOfContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.End,
                    animationSpec = tween(400)
                ) + fadeOut()
            }
        ) {
            VacationsScreen(
                viewModel = mainViewModel,
                onNavigateBack = { navController.popBackStack() }
            )
        }
    }
}
