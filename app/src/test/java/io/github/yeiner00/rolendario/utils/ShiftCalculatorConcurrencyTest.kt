package io.github.yeiner00.rolendario.utils

import io.github.yeiner00.rolendario.data.entity.copyRole
import io.github.yeiner00.rolendario.data.entity.ReferenceType
import io.github.yeiner00.rolendario.data.entity.ShiftConfig
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class ShiftCalculatorConcurrencyTest {
    @Test fun `concurrent configurations keep their own resolved cycle`() {
        val anchor = LocalDate.of(2026, 1, 1)
        val dates = (-3L..4L).map(anchor::plusDays)
        val work = ShiftConfig.DEFAULT.copyRole(workDays = 1, freeDays = 1, referenceDate = anchor.toString())
        val free = work.copyRole(workDays = 2, freeDays = 2, referenceType = ReferenceType.FREE)
        val expectedWork = listOf(false, true, false, true, false, true, false, true)
        val expectedFree = listOf(false, true, true, false, false, true, true, false)
        val executor = Executors.newFixedThreadPool(4)
        val start = CountDownLatch(1)
        try {
            val jobs = (0..3).map { index -> executor.submit {
                start.await()
                val config = if (index % 2 == 0) work else free
                val expected = if (index % 2 == 0) expectedWork else expectedFree
                repeat(10_000) {
                    assertEquals(expected, ShiftCalculator.calculateGridIsWork(dates, config))
                    assertEquals(index % 2 == 0, ShiftCalculator.isWorkDay(anchor, config))
                }
            } }
            start.countDown()
            // Límite de bloqueo del runner, no presupuesto de rendimiento del producto.
            jobs.forEach { it.get(30, TimeUnit.SECONDS) }
        } finally {
            executor.shutdownNow()
        }
    }
}
