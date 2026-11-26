package io.github.yeiner00.rolendario

import org.junit.Assert.*
import org.junit.Test

class GestureFrameStatsTest {
    @Test fun `refresh fallback detects misses at 90 and 120 Hz`() {
        val stats = GestureFrameStats()
        for (rate in listOf(60f, 90f, 120f)) stats.record(12_000_000, 1_000_000, -1, rate, 0)
        val result = stats.summarize()
        assertEquals(3, result.frames)
        assertEquals(2, result.deadlineMisses)
        assertEquals("refresh_rate", result.budgetSource)
        assertEquals(60.0, result.refreshRateMin, .01)
        assertEquals(120.0, result.refreshRateMax, .01)
    }

    @Test fun `platform deadline takes precedence over nominal refresh`() {
        val stats = GestureFrameStats()
        stats.record(12_000_000, 1_000_000, 20_000_000, 120f, 0)
        stats.record(12_000_000, 1_000_000, 10_000_000, 60f, 0)
        val result = stats.summarize()
        assertEquals(1, result.deadlineMisses)
        assertEquals("deadline", result.budgetSource)
    }

    @Test fun `invalid reports preserve lost sample counts without corrupting percentiles`() {
        val stats = GestureFrameStats()
        stats.record(-1, 0, -1, 60f, 3)
        stats.record(8_000_000, -1, -1, 60f, 2)
        stats.record(8_000_000, 2_000_000, -1, Float.NaN, 0)
        stats.record(10_000_000, 2_000_000, 16_000_000, 60f, 1)
        val result = stats.summarize()
        assertEquals(1, result.frames)
        assertEquals(3, result.invalidReports)
        assertEquals(6, result.droppedReports)
        assertEquals(10.0, result.p95, .01)
        assertEquals(2.0, result.layoutP95, .01)
        assertTrue(result.overrunP95.isNaN())
        assertEquals(-1, result.deadlineMisses)
        assertEquals("incomplete_reports", result.budgetStatus)
    }

    @Test fun `mixed budgets and exact deadline misses are explicit`() {
        val stats = GestureFrameStats()
        stats.record(10_000_000, 1_000_000, 10_000_000, 120f, 0)
        stats.record(10_000_000, 1_000_000, -1, 60f, 0)
        assertEquals("mixed", stats.summarize().budgetSource)
        assertEquals(1, stats.summarize().deadlineMisses)
    }

    @Test(expected = IllegalStateException::class)
    fun `empty samples cannot produce a successful benchmark summary`() {
        GestureFrameStats().summarize()
    }

    @Test fun `seconds long deadlines retain duration but cannot certify zero misses`() {
        val stats = GestureFrameStats(true)
        stats.record(22_000_000, 120_000, 8_000_000_000, 120f, 0)
        val result = stats.summarize()
        assertEquals(1, result.frames)
        assertEquals(22.0, result.p95, .001)
        assertEquals(8000.0, result.rawDeadlineP95, .001)
        assertEquals(1, result.rejectedDeadlines)
        assertEquals(0, result.budgetFrames)
        assertEquals("unavailable", result.budgetSource)
        assertEquals("suspect_deadline", result.budgetStatus)
        assertTrue(result.format().contains("deadlineMisses=unavailable"))
        assertTrue(result.overrunP95.isNaN())
    }

    @Test fun `missing modern deadline never silently falls back to refresh`() {
        val stats = GestureFrameStats(true)
        stats.record(12_000_000, 100_000, -1, 120f, 0)
        val result = stats.summarize()
        assertEquals(1, result.frames)
        assertEquals(1, result.unavailableDeadlines)
        assertEquals("missing_deadline", result.budgetStatus)
        assertEquals("unavailable", result.budgetSource)
        assertEquals(-1, result.deadlineMisses)
    }

    @Test fun `partial budgets expose raw range without reporting a whole journey miss count`() {
        val stats = GestureFrameStats(true)
        stats.record(12_000_000, 100_000, 20_000_000, 120f, 0)
        stats.record(30_000_000, 100_000, GestureFrameStats.MAX_PLAUSIBLE_DEADLINE_NANOS, 120f, 0)
        val result = stats.summarize()
        assertEquals(2, result.frames)
        assertEquals(1, result.budgetFrames)
        assertEquals(20.0, result.rawDeadlineMin, .001)
        assertEquals(100.0, result.rawDeadlineMax, .001)
        assertEquals(-1, result.deadlineMisses)
        assertTrue(result.overrunP95.isNaN())
    }

    @Test fun `lost frame reports prevent complete budget conclusions`() {
        val stats = GestureFrameStats(true)
        stats.record(12_000_000, 100_000, 20_000_000, 120f, 1)
        val result = stats.summarize()
        assertEquals("incomplete_reports", result.budgetStatus)
        assertEquals(-1, result.deadlineMisses)
        assertTrue(result.overrunP95.isNaN())
    }

    @Test fun `subsecond outliers are suspect while multi period platform budgets stay valid`() {
        val stats = GestureFrameStats(true)
        stats.record(30_000_000, 100_000, 40_000_000, 120f, 0)
        assertEquals("usable", stats.summarize().budgetStatus)
        assertEquals(0, stats.summarize().deadlineMisses)
        stats.record(30_000_000, 100_000, 250_000_000, 120f, 0)
        assertEquals("suspect_deadline", stats.summarize().budgetStatus)
        assertEquals(1, stats.summarize().rejectedDeadlines)
        assertEquals(-1, stats.summarize().deadlineMisses)
    }
}
