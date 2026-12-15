package com.karelisio.bulle.modules.volet.qs

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SoundCycleTest {

    @Test
    fun fullCycle() {
        assertEquals(SoundCycle.VIBRATE, SoundCycle.next(SoundCycle.NORMAL))
        assertEquals(SoundCycle.SILENT, SoundCycle.next(SoundCycle.VIBRATE))
        assertEquals(SoundCycle.NORMAL, SoundCycle.next(SoundCycle.SILENT))
    }

    @Test
    fun unknownModeGoesToNormal() {
        assertEquals(SoundCycle.NORMAL, SoundCycle.next(7))
        assertEquals(SoundCycle.NORMAL, SoundCycle.next(-1))
    }

    @Test
    fun dndAccess() {
        // Entrée dans le silencieux (depuis le vibreur) ou sortie : accès Ne pas déranger.
        assertTrue(SoundCycle.needsDndAccess(SoundCycle.VIBRATE))
        assertTrue(SoundCycle.needsDndAccess(SoundCycle.SILENT))
        assertFalse(SoundCycle.needsDndAccess(SoundCycle.NORMAL))
        assertFalse(SoundCycle.needsDndAccess(42))
    }
}
