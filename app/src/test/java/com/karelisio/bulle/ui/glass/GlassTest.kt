package com.karelisio.bulle.ui.glass

import com.karelisio.bulle.core.settings.AppLook
import com.karelisio.bulle.core.settings.BulleSettings
import com.karelisio.bulle.core.settings.LookSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot

/** Logique pure du verre : lumière, flou, choix du style. */
class GlassTest {

    @Test
    fun materialStaysTheDefault() {
        assertEquals(AppLook.MATERIAL, BulleSettings().look.look)
        assertNull(BulleSettings().look.glassState())
        assertEquals(1f, LookSettings(AppLook.GLASS, reflections = 4f).glassState()!!.strength)
    }

    @Test
    fun lightFollowsTiltAndStaysUnit() {
        assertTrue(GlassLight.REST.x < 0f && GlassLight.REST.y < 0f)
        assertTrue(GlassLight.of(5f, 7f).x > GlassLight.REST.x)
        for (gx in -10..10 step 2) for (gy in -10..10 step 2) {
            val l = GlassLight.of(gx.toFloat(), gy.toFloat())
            assertEquals(1f, hypot(l.x, l.y), 0.001f)
        }
    }

    @Test
    fun blurKeepsFlatColorsAndSpreadsEdges() {
        val flat = IntArray(12 * 7) { 0xFF336699.toInt() }
        GlassCapture.boxBlur(flat, 12, 7, 3)
        assertTrue(flat.all { it == 0xFF336699.toInt() })

        val split = IntArray(20 * 5) { if (it % 20 < 10) 0xFF000000.toInt() else 0xFFFFFFFF.toInt() }
        GlassCapture.boxBlur(split, 20, 5, 3)
        val row = split.take(20).map { it and 0xFF }
        assertEquals(0, row.first())
        assertEquals(255, row.last())
        assertEquals(row.sorted(), row)
        assertTrue(row[9] in 1..254)
    }
}
