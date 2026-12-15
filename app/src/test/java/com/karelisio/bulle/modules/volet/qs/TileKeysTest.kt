package com.karelisio.bulle.modules.volet.qs

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TileKeysTest {

    @Test
    fun encodeDecodeRoundTrip() {
        val key = SettingKey(SettingsTable.SECURE, "eyes_protection_mode", "1", "0")
        assertEquals("secure|eyes_protection_mode|1|0", TileKeys.encode(key))
        assertEquals(key, TileKeys.decode(TileKeys.encode(key)))
    }

    @Test
    fun malformedIsNull() {
        assertNull(TileKeys.decode(""))
        assertNull(TileKeys.decode("system|cle|1"))
        assertNull(TileKeys.decode("system|cle|1|0|x"))
        assertNull(TileKeys.decode("inconnue|cle|1|0"))
        assertNull(TileKeys.decode("system||1|0"))
    }

    @Test
    fun putCommand() {
        val key = SettingKey(SettingsTable.GLOBAL, "magic.mode:x-1", "on", "off")
        assertEquals("settings put global magic.mode:x-1 on", key.putCommand(true))
        assertEquals("settings put global magic.mode:x-1 off", key.putCommand(false))
        // Injection ou espace : refusé.
        assertNull(SettingKey(SettingsTable.SYSTEM, "a; reboot", "1", "0").putCommand(true))
        assertNull(SettingKey(SettingsTable.SYSTEM, "cle", "1 2", "0").putCommand(true))
        assertNull(SettingKey(SettingsTable.SYSTEM, "cle", "1", "").putCommand(false))
    }
}
