package com.example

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
        assertEquals(-6.0, result.overrunP95, .01)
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
}
