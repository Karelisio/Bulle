package com.karelisio.bulle.island

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FlapGuardTest {

    @Test
    fun quickOscillationIsDetectedThenForgotten() {
        val g = FlapGuard(limit = 3, windowMs = 60_000)
        assertFalse(g.isFlapping(0))
        assertFalse(g.isFlapping(1_000))
        assertTrue(g.isFlapping(2_000))
        g.clear()
        assertFalse(g.isFlapping(3_000))
    }

    @Test
    fun normalUseNeverTriggers() {
        val g = FlapGuard(limit = 3, windowMs = 60_000)
        repeat(20) { assertFalse(g.isFlapping(it * 40_000L)) }
    }
}
