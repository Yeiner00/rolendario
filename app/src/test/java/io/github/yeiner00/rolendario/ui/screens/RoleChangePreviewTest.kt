package io.github.yeiner00.rolendario.ui.screens

import io.github.yeiner00.rolendario.data.entity.ReferenceType
import io.github.yeiner00.rolendario.data.entity.ShiftChange
import io.github.yeiner00.rolendario.data.entity.ShiftConfig
import io.github.yeiner00.rolendario.data.entity.ShiftPattern
import io.github.yeiner00.rolendario.data.entity.withSavedPattern
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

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
        assertNull(replacedChangesMessage(replacedChanges(history, "2026-09-01")))
        assertEquals("Se reemplazará el cambio guardado del 2026-08-01.",
            replacedChangesMessage(replacedChanges(history, "2026-06-15")))
        assertEquals("Se reemplazarán 2 cambios guardados (desde el 2026-05-01).",
            replacedChangesMessage(replacedChanges(history, "2026-05-01")))
    }

    @Test fun `invalid date replaces nothing`() {
        assertEquals(emptyList<ShiftChange>(), replacedChanges(history, "2026-02-30"))
    }
}
