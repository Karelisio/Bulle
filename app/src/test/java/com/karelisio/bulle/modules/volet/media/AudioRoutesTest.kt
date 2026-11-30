package com.karelisio.bulle.modules.volet.media

import android.media.AudioDeviceInfo
import org.junit.Assert.assertEquals
import org.junit.Test

/** Détection d'un appareil de sortie vraiment nouveau (et non déjà connecté à l'enregistrement). */
class AudioRoutesTest {
    private val bt = AudioDeviceInfo.TYPE_BLUETOOTH_A2DP
    private val speaker = AudioDeviceInfo.TYPE_BUILTIN_SPEAKER

    @Test
    fun alreadyConnectedIsNotNew() {
        // Rappel initial d'Android : écouteurs déjà connectés → rien de nouveau.
        assertEquals(emptyList<Int>(), AudioRoutes.newOutputs(listOf(7 to bt, 2 to speaker), known = setOf(7, 2)))
    }

    @Test
    fun reconnectedHeadphonesAreNew() {
        assertEquals(listOf(9), AudioRoutes.newOutputs(listOf(9 to bt), known = setOf(2)))
    }

    @Test
    fun speakerNeverTakesOver() {
        assertEquals(emptyList<Int>(), AudioRoutes.newOutputs(listOf(3 to speaker), known = emptySet()))
    }
}
