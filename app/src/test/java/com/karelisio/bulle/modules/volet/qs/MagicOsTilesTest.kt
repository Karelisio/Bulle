package com.karelisio.bulle.modules.volet.qs

import android.content.Context
import android.media.AudioManager
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

class MagicOsTilesTest {

    private val ids = listOf(
        "sound", "eye_comfort", "motion_relief", "cast", "screen_record", "dark_mode", "wallet",
        "ebook", "assist_ball", "device_controls", "power_saver", "extra_dim", "timer", "recorder",
    )

    @Test
    fun registeredButNotByDefault() {
        val all = QsTileRegistry.all.map { it.id }
        assertTrue(all.containsAll(ids))
        assertTrue(ids.none { it in QsTileRegistry.defaultOrder })
        assertEquals(ids, magicOsTiles.map { it.id })
    }

    @Test
    fun soundPermitted() {
        assertTrue(SoundTile.permitted(SoundCycle.NORMAL, dndGranted = false))
        assertFalse(SoundTile.permitted(SoundCycle.VIBRATE, dndGranted = false))
        assertFalse(SoundTile.permitted(SoundCycle.SILENT, dndGranted = false))
        for (mode in listOf(SoundCycle.NORMAL, SoundCycle.VIBRATE, SoundCycle.SILENT)) {
            assertTrue(SoundTile.permitted(mode, dndGranted = true))
        }
    }

    @Test
    fun soundVariants() {
        // État par défaut (pas encore lu) : libellé générique, pas « Silencieux ».
        assertEquals(SoundTile.label, SoundTile.labelFor(TileState()))
        val silent = TileState(active = false, variant = SoundTile.variantOf(SoundCycle.SILENT))
        assertTrue(SoundTile.labelFor(silent) != SoundTile.label)
        assertTrue(SoundTile.iconFor(silent) != SoundTile.icon)
    }

    @Test
    fun keyTileMethod() {
        fun choose(key: SettingKey?, shizuku: ShizukuStatus) = ToggleChooser.choose(
            hasAction = false,
            hasDirect = false,
            directPermitted = false,
            hasShizukuCommand = key?.putCommand(true) != null,
            shizuku = shizuku,
            hasPanel = false,
        )
        val key = SettingKey(SettingsTable.SYSTEM, "eyes_protection_mode", "1", "0")
        assertEquals(ToggleMethod.SHIZUKU, choose(key, ShizukuStatus.READY))
        assertEquals(ToggleMethod.SETTINGS, choose(key, ShizukuStatus.UNAVAILABLE))
        assertEquals(ToggleMethod.SETTINGS, choose(null, ShizukuStatus.READY))
    }

    @Test
    fun shellCommands() {
        assertEquals("cmd uimode night yes", DarkModeTile.shizukuCommand(true))
        assertEquals("settings put global low_power 0", PowerSaverTile.shizukuCommand(false))
        assertEquals("settings put secure reduce_bright_colors_activated 1", ExtraDimTile.shizukuCommand(true))
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MagicOsTilesDeviceTest {

    private val context: Context get() = ApplicationProvider.getApplicationContext()

    @Test
    fun detectedKeyDrivesCommand() {
        // Sans clé détectée : pas de commande, le toucher ouvre la page système.
        assertNull(EbookTile.shizukuCommand(context, true))
        assertEquals(ToggleMethod.SETTINGS, ToggleChooser.choose(EbookTile, context, ShizukuStatus.READY))
        TileKeys.save(context, EbookTile.id, SettingKey(SettingsTable.SYSTEM, "ebook_mode", "1", "0"))
        assertEquals("settings put system ebook_mode 1", EbookTile.shizukuCommand(context, true))
        assertEquals(ToggleMethod.SHIZUKU, ToggleChooser.choose(EbookTile, context, ShizukuStatus.READY))
        TileKeys.clear(context, EbookTile.id)
        assertNull(EbookTile.shizukuCommand(context, true))
        // Clé AOSP par défaut, remplacée par la clé détectée.
        assertEquals("settings put secure night_display_activated 0", EyeComfortTile.shizukuCommand(context, false))
        TileKeys.save(context, EyeComfortTile.id, SettingKey(SettingsTable.SYSTEM, "eyes_protection_mode", "1", "0"))
        assertEquals("settings put system eyes_protection_mode 1", EyeComfortTile.shizukuCommand(context, true))
    }

    @Test
    fun soundCyclesWithoutDndAccess() {
        val am = context.getSystemService(AudioManager::class.java)
        am.ringerMode = AudioManager.RINGER_MODE_NORMAL
        // Sonnerie → vibreur : sans accès Ne pas déranger.
        assertEquals(ToggleMethod.DIRECT, ToggleChooser.choose(SoundTile, context, ShizukuStatus.UNAVAILABLE))
        SoundTile.direct.set(context, true)
        assertEquals(AudioManager.RINGER_MODE_VIBRATE, am.ringerMode)
        // Vibreur → silencieux : accès exigé, page d'autorisation.
        assertEquals(ToggleMethod.GRANT, ToggleChooser.choose(SoundTile, context, ShizukuStatus.UNAVAILABLE))
    }
}
