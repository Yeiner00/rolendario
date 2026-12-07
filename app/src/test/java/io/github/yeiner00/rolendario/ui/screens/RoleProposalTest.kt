package io.github.yeiner00.rolendario.ui.screens

import io.github.yeiner00.rolendario.data.entity.copyRole
import io.github.yeiner00.rolendario.data.entity.ReferenceType
import io.github.yeiner00.rolendario.data.entity.ShiftConfig
import io.github.yeiner00.rolendario.data.entity.ShiftPattern
import io.github.yeiner00.rolendario.data.entity.withSavedPattern
import io.github.yeiner00.rolendario.utils.ShiftCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class RoleProposalTest {
    private val original = ShiftConfig.DEFAULT.copyRole(referenceDate = "2026-06-04")

    @Test fun `form proposes the start the calendar paints after a saved future change`() {
        val config = original.withSavedPattern(ShiftPattern(8, 8, "2026-06-08", ReferenceType.WORK), "2026-06-08")
        val draft = SettingsDraft.from(config, LocalDate.parse("2026-06-01"))
        assertEquals("2026-06-08", draft.referenceDate)
        assertNull(draft.currentRoleStart)
    }

    @Test fun `form pre-fills the role that governs the proposed date`() {
        val config = original.withSavedPattern(ShiftPattern(2, 2, "2026-06-15", ReferenceType.WORK), "2026-06-15")
        val draft = SettingsDraft.from(config, LocalDate.parse("2026-06-13"))
        assertEquals("2026-06-15", draft.referenceDate)
        assertEquals("2", draft.workDays)
        assertEquals("2", draft.freeDays)
    }

    @Test fun `saving the untouched proposal with a date leaves the calendar unchanged`() {
        val config = original.withSavedPattern(ShiftPattern(2, 2, "2026-06-15", ReferenceType.WORK), "2026-06-15")
        // Propuestas en o después del último cambio; antes de él, guardar reemplaza cambios posteriores.
        for (today in listOf("2026-06-13", "2026-06-16", "2026-07-02").map(LocalDate::parse)) {
            val draft = SettingsDraft.from(config, today)
            val saved = config.withSavedPattern(
                ShiftPattern(draft.workDays.toInt(), draft.freeDays.toInt(), draft.referenceDate, ReferenceType.WORK),
                draft.referenceDate
            )
            val dates = List(120) { today.minusDays(40).plusDays(it.toLong()) }
            assertEquals("$today", ShiftCalculator.calculateGridIsWork(dates, config),
                ShiftCalculator.calculateGridIsWork(dates, saved))
        }
    }
}
