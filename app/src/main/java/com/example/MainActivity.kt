package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.screens.MainScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.VacationsScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.MainViewModel

enum class AppScreen {
    MAIN,
    SETTINGS,
    VACATIONS
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                var currentScreen by rememberSaveable { mutableStateOf(AppScreen.MAIN) }
                val mainViewModel: MainViewModel = viewModel()

                // Handle hardware back press gracefully
                if (currentScreen != AppScreen.MAIN) {
                    BackHandler {
                        currentScreen = AppScreen.MAIN
                    }
                }

                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    AnimatedContent(
                        targetState = currentScreen,
                        transitionSpec = {
                            if (targetState != AppScreen.MAIN) {
                                (slideIntoContainer(
                                    towards = AnimatedContentTransitionScope.SlideDirection.Start,
                                    animationSpec = tween(400)
                                ) + fadeIn()).togetherWith(
                                    slideOutOfContainer(
                                        towards = AnimatedContentTransitionScope.SlideDirection.Start,
                                        animationSpec = tween(400)
                                    ) + fadeOut()
                                )
                            } else {
                                (slideIntoContainer(
                                    towards = AnimatedContentTransitionScope.SlideDirection.End,
                                    animationSpec = tween(400)
                                ) + fadeIn()).togetherWith(
                                    slideOutOfContainer(
                                        towards = AnimatedContentTransitionScope.SlideDirection.End,
                                        animationSpec = tween(400)
                                    ) + fadeOut()
                                )
                            }
                        },
                        label = "screen_transition"
                    ) { screen ->
                        when (screen) {
                            AppScreen.MAIN -> {
                                MainScreen(
                                    viewModel = mainViewModel,
                                    onNavigateToSettings = { currentScreen = AppScreen.SETTINGS },
                                    onNavigateToCalculator = { currentScreen = AppScreen.VACATIONS }
                                )
                            }
                            AppScreen.SETTINGS -> {
                                SettingsScreen(
                                    viewModel = mainViewModel,
                                    onNavigateBack = { currentScreen = AppScreen.MAIN }
                                )
                            }
                            AppScreen.VACATIONS -> {
                                VacationsScreen(
                                    viewModel = mainViewModel,
                                    onNavigateBack = { currentScreen = AppScreen.MAIN }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
