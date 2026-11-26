package io.github.yeiner00.rolendario.ui.anim

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MotionTest {
    @Test
    fun `escala 0 es movimiento reducido`() {
        assertTrue(isReducedMotion(0f))
    }

    @Test
    fun `escala 1 no es movimiento reducido`() {
        assertFalse(isReducedMotion(1f))
    }
}
