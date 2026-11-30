package com.karelisio.bulle.modules.volet.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Analyse des commandes du sélecteur de sortie intégré (exécutées dans le processus shell). */
class AudioRouteShellTest {
    @Test
    fun ignoresOtherCommands() {
        assertNull(AudioRouteShell.intercept("cmd statusbar click-tile 'a/b'"))
        assertNull(AudioRouteShell.intercept("settings get secure x"))
    }

    @Test
    fun rejectsBadArguments() {
        assertEquals(-1 to "type manquant", AudioRouteShell.intercept("bulle-audio prefer"))
        assertEquals(-1 to "adresse invalide", AudioRouteShell.intercept("bulle-audio prefer 8 a;reboot"))
        assertEquals(-1 to "commande inconnue", AudioRouteShell.intercept("bulle-audio reboot"))
    }
}
