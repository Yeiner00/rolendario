package io.github.yeiner00.rolendario.ui.screens

import org.robolectric.annotation.Config
import org.robolectric.RobolectricTestRunner
import org.junit.runner.RunWith
import io.github.yeiner00.rolendario.data.entity.copyRole
import io.github.yeiner00.rolendario.data.entity.ReferenceType
import io.github.yeiner00.rolendario.data.entity.ShiftChange
import io.github.yeiner00.rolendario.data.entity.ShiftConfig
import io.github.yeiner00.rolendario.data.entity.ShiftPattern
import io.github.yeiner00.rolendario.data.entity.withSavedPattern
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RoleChangePreviewTest {
    private val history = ShiftConfig.DEFAULT.copy(changes = listOf(
        ShiftChange("2026-05-01", ShiftPattern(5, 2, "2026-05-01", ReferenceType.WORK)),
        ShiftChange("2026-08-01", ShiftPattern(4, 4, "2026-08-01", ReferenceType.WORK))
    ))

    @Test fun `replaced changes are exactly the ones a dated save drops`() {
        for (date in listOf("2026-04-01", "2026-05-01", "2026-06-15", "2026-08-01", "2026-09-01")) {
            val saved = history.withSavedPattern(ShiftPattern(3, 3, date, ReferenceType.WORK), date)
            val kept = saved.changes.dropLast(1)
            assertEquals(date, history.changes - kept.toSet(), replacedChanges(history, date))
        }
    }

    @Test fun `messages count the replaced changes`() {
        assertNull(replacedChangesMessage(testResources, replacedChanges(history, "2026-09-01")))
        assertEquals("Se reemplazará el cambio guardado del 2026-08-01.",
            replacedChangesMessage(testResources, replacedChanges(history, "2026-06-15")))
        assertEquals("Se reemplazarán 2 cambios guardados (desde el 2026-05-01).",
            replacedChangesMessage(testResources, replacedChanges(history, "2026-05-01")))
    }

    @Test fun `invalid date replaces nothing`() {
        assertEquals(emptyList<ShiftChange>(), replacedChanges(history, "2026-02-30"))
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TransitionPreviewTest {
    private fun date(value: String) = java.time.LocalDate.parse(value)
    private val original = ShiftConfig.DEFAULT.copyRole(referenceDate = "2026-06-04")

    @Test fun `start in the middle of an old work block frees its prefix`() {
        val preview = transitionPreview(original, 8, 8, "2026-06-08")!!
        assertEquals(List(4) { date("2026-06-04").plusDays(it.toLong()) }, preview.becomeFree)
        assertEquals(emptyList<java.time.LocalDate>(), preview.becomeWork)
        assertEquals("Del 2026-06-04 al 2026-06-07 quedarán como libres (en el rol anterior eran de trabajo).",
            transitionPreviewMessage(testResources, preview))
    }

    @Test fun `start during rest or at a block start changes nothing before it`() {
        for (start in listOf("2026-06-04", "2026-06-12", "2026-06-15", "2026-06-20")) {
            assertNull(start, transitionPreviewMessage(testResources, transitionPreview(original, 5, 3, start)))
        }
    }

    @Test fun `single freed day uses the singular`() {
        assertEquals("El 2026-06-04 quedará como libre (en el rol anterior era de trabajo).",
            transitionPreviewMessage(testResources, transitionPreview(original, 8, 8, "2026-06-05")))
    }

    @Test fun `a second change only frees days of the role it interrupts`() {
        // El cambio del 06-08 ya liberó del 05-27 al 06-07; uno nuevo el 06-10 solo libera 06-08 y 06-09.
        val changed = original.withSavedPattern(ShiftPattern(8, 8, "2026-06-08", ReferenceType.WORK), "2026-06-08")
        val preview = transitionPreview(changed, 8, 8, "2026-06-10")!!
        assertEquals(listOf(date("2026-06-08"), date("2026-06-09")), preview.becomeFree)
        assertEquals(emptyList<java.time.LocalDate>(), preview.becomeWork)
        // Uno anterior que reemplaza al del 06-08 deja libres los mismos días que ya lo eran.
        assertNull(transitionPreviewMessage(testResources, transitionPreview(changed, 4, 4, "2026-06-06")))
    }

    @Test fun `invalid input gives no preview`() {
        assertNull(transitionPreview(original, 0, 8, "2026-06-08"))
        assertNull(transitionPreview(original, 8, 8, "2026-02-30"))
    }
}
