package io.github.yeiner00.rolendario

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ApplicationProvider
import io.github.yeiner00.rolendario.notifications.DayNoteReminders
import io.github.yeiner00.rolendario.ui.viewmodel.MainViewModel
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** El aviso abre su día aunque la actividad vuelva con estado guardado. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ReminderIntentActivityTest {
    private val day = LocalDate.parse("2026-12-24")
    private val reminder = Intent(ApplicationProvider.getApplicationContext(), MainActivity::class.java)
        .setData(Uri.parse("rolendario://day/n1"))
        .putExtra(DayNoteReminders.EXTRA_DATE, day.toString())

    private fun MainActivity.model() = ViewModelProvider(this)[MainViewModel::class.java]

    // Sin vaciar la cola, la cancelación de Compose de las actividades destruidas se pierde entre
    // pruebas y deja recomposers vivos que confunden a las pruebas de rendimiento.
    @org.junit.After fun noComposeLeftRunning() {
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        assertEquals(0, androidx.compose.runtime.Recomposer.runningRecomposers.value.size)
    }

    @Test fun `a reminder opens its day when the activity is recreated with saved state`() {
        // La app estaba abierta en otro día y el sistema mató el proceso.
        val before = Robolectric.buildActivity(MainActivity::class.java).setup()
        before.get().model().selectDate(day.minusDays(10))
        val saved = Bundle().also { before.saveInstanceState(it) }
        before.pause().stop().destroy()

        val restored = Robolectric.buildActivity(MainActivity::class.java, reminder).setup(saved)
        assertEquals(day, restored.get().model().selectedDate.value)
        restored.pause().stop().destroy()
    }

    @Test fun `rotating after opening a reminder does not move the calendar again`() {
        val controller = Robolectric.buildActivity(MainActivity::class.java, reminder).setup()
        val model = controller.get().model()
        assertEquals(day, model.selectedDate.value)
        val sequence = model.noteOpenSequence.value
        model.selectDate(day.plusDays(3))

        controller.recreate()
        val after = controller.get().model()
        assertEquals(day.plusDays(3), after.selectedDate.value)
        assertEquals(sequence, after.noteOpenSequence.value)
        controller.pause().stop().destroy()
    }
}
