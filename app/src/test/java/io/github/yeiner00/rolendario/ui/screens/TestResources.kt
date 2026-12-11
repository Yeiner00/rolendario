package io.github.yeiner00.rolendario.ui.screens

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import androidx.test.core.app.ApplicationProvider
import java.util.Locale

/** Textos de la app en español de Costa Rica, el idioma de las pruebas (robolectric.properties). */
internal val testResources: Resources
    get() = ApplicationProvider.getApplicationContext<Context>().resources

/** Los mismos textos en inglés de Estados Unidos. */
internal fun englishResources(): Resources {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val configuration = Configuration(context.resources.configuration).apply { setLocale(Locale.US) }
    return context.createConfigurationContext(configuration).resources
}
