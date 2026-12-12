package io.github.yeiner00.rolendario

import io.github.yeiner00.rolendario.ui.screens.AppLocale
import android.app.Application
import android.text.format.DateFormat
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import io.github.yeiner00.rolendario.ui.screens.LocalUse24Hour
import android.os.Build
import android.os.Bundle
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.SystemBarStyle
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.CreationExtras
import io.github.yeiner00.rolendario.ui.screens.MainScreen
import io.github.yeiner00.rolendario.ui.screens.WelcomeScreen
import io.github.yeiner00.rolendario.ui.theme.RolendarioTheme
import io.github.yeiner00.rolendario.ui.theme.splashStyle
import io.github.yeiner00.rolendario.ui.viewmodel.MainViewModel
import io.github.yeiner00.rolendario.notifications.DayNoteReminders
import java.time.LocalDate

class MainActivity : ComponentActivity() {
    private lateinit var mainViewModel: MainViewModel

    private val use24Hour = mutableStateOf(true)

    override fun onResume() {
        super.onResume()
        use24Hour.value = DateFormat.is24HourFormat(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        AppLocale.update(resources)
        use24Hour.value = DateFormat.is24HourFormat(this)
        enableEdgeToEdge()
        val app = application
        mainViewModel = ViewModelProvider(this, MainViewModelFactory(app))[MainViewModel::class.java]
        // Al recrearse (rotación o tras morir el proceso) llega el mismo intent con estado guardado:
        // el ViewModel decide si ya lo atendió, así un aviso abre su día aunque haya Bundle.
        openNoteIntent(intent, isRecreation = savedInstanceState != null)
        setContent {
            val themeMode by mainViewModel.themeMode.collectAsStateWithLifecycle()
            val darkTheme = themeMode.isDark
            LaunchedEffect(themeMode) {
                // Android 13+ recuerda este estilo para el próximo arranque, así la
                // pantalla de inicio ya usa el fondo del tema elegido.
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    splashScreen.setSplashScreenTheme(themeMode.splashStyle())
                }
            }
            SideEffect {
                val barStyle = if (darkTheme) SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    else SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
            }
            RolendarioTheme(theme = themeMode) {
                // Una instancia compartida por el calendario y sus diálogos.
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    CompositionLocalProvider(LocalUse24Hour provides use24Hour.value) {
                        RolendarioApp(mainViewModel = mainViewModel)
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        openNoteIntent(intent, isRecreation = false)
    }

    private fun openNoteIntent(intent: Intent, isRecreation: Boolean) {
        val raw = intent.getStringExtra(DayNoteReminders.EXTRA_DATE) ?: return
        val date = runCatching { LocalDate.parse(raw) }.getOrNull() ?: return
        // Un anual repite el data de su nota cada año: la fecha del aviso completa la identidad.
        mainViewModel.openNoteFromIntent(intent.dataString?.let { "$it#$raw" }, date, isRecreation)
        intent.removeExtra(DayNoteReminders.EXTRA_DATE)
    }
}

private class MainViewModelFactory(
    private val application: Application
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
        return MainViewModel(application, extras.createSavedStateHandle()) as T
    }
}

@Composable
internal fun RolendarioApp(mainViewModel: MainViewModel) {
    val needsWelcome by mainViewModel.needsWelcome.collectAsStateWithLifecycle()
    if (needsWelcome) WelcomeScreen(mainViewModel) else MainScreen(viewModel = mainViewModel)
}
