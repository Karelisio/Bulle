package com.karelisio.bulle.modules.volet.qs

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SettingsDiffTest {

    @Test
    fun parseKeepsEqualsInValue() {
        val map = SettingsDiff.parse("a=1\n\nsans_egal\nb=x=y\n=orphelin\nc=\n")
        assertEquals(mapOf("a" to "1", "b" to "x=y", "c" to ""), map)
    }

    /** Assistant de détection : relevé avant et après la bascule d'un réglage dans MagicOS. */
    @Test
    fun detectionAssistantFindsTheToggle() {
        val common = """
            accelerometer_rotation=1
            alarm_alert=content://media/internal/audio/media/12
            dim_screen=1
            dtmf_tone=1
            font_scale=1.0
            haptic_feedback_enabled=1
            hearing_aid=0
            lockscreen_sounds_enabled=1
            mode_ringer_streams_affected=422
            mute_streams_affected=111
            notification_light_pulse=1
            notification_sound=content://media/internal/audio/media/34
            ringtone=content://media/internal/audio/media/56
            screen_brightness_mode=0
            screen_off_timeout=30000
            sound_effects_enabled=1
            vibrate_when_ringing=0
            volume_music=7
        """.trimIndent()
        val before = SettingsDiff.parse(
            "$common\neyes_protection_mode=0\nscreen_brightness=120\nlast_update_time=1765000000000",
        )
        val after = SettingsDiff.parse(
            "$common\neyes_protection_mode=1\nscreen_brightness=118\nlast_update_time=1765000005000",
        )
        val changes = SettingsDiff.diff(SettingsTable.SYSTEM, before, after)
        assertEquals(3, changes.size)
        assertEquals(
            listOf(SettingChange(SettingsTable.SYSTEM, "eyes_protection_mode", "0", "1")),
            SettingsDiff.candidates(changes),
        )
    }

    @Test
    fun additionAndRemoval() {
        val changes = SettingsDiff.diff(
            SettingsTable.SECURE,
            mapOf("ancien" to "1", "fixe" to "a"),
            mapOf("fixe" to "a", "nouveau" to "on"),
        )
        assertEquals(2, changes.size)
        val removed = changes.single { it.key == "ancien" }
        assertEquals("1", removed.before)
        assertNull(removed.after)
        val added = changes.single { it.key == "nouveau" }
        assertNull(added.before)
        assertEquals("on", added.after)
        assertEquals(SettingsTable.SECURE, added.table)
    }

    @Test
    fun binaryChangesFirst() {
        val changes = listOf(
            SettingChange(SettingsTable.GLOBAL, "mode", "auto", "manuel"),
            SettingChange(SettingsTable.GLOBAL, "bascule", "off", "on"),
        )
        assertEquals(listOf("bascule", "mode"), SettingsDiff.candidates(changes).map { it.key })
    }

    @Test
    fun allNoiseReturnsRawSorted() {
        val changes = listOf(
            SettingChange(SettingsTable.SYSTEM, "boot_count", "3", "4"),
            SettingChange(SettingsTable.SYSTEM, "last_seen", "1", "0"),
        )
        // Tout est écarté : liste brute, binaires d'abord.
        assertEquals(listOf("last_seen", "boot_count"), SettingsDiff.candidates(changes).map { it.key })
    }
}
