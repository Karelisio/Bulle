package com.karelisio.bulle.modules.volet.settings

import com.karelisio.bulle.modules.volet.qs.SettingChange
import com.karelisio.bulle.modules.volet.qs.SettingKey
import com.karelisio.bulle.modules.volet.qs.SettingsTable
import com.karelisio.bulle.modules.volet.qs.SettingsTable.GLOBAL
import com.karelisio.bulle.modules.volet.qs.SettingsTable.SECURE
import com.karelisio.bulle.modules.volet.qs.SettingsTable.SYSTEM
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Assistant de détection des clés MagicOS : machine à états sur des relevés `settings list` réalistes. */
class KeyDetectionTest {

    private val system = """
        accelerometer_rotation=1
        alarm_alert=content://media/internal/audio/media/12
        dim_screen=1
        font_scale=1.0
        haptic_feedback_enabled=1
        notification_sound=content://media/internal/audio/media/34
        screen_brightness_mode=0
        screen_off_timeout=30000
        sound_effects_enabled=1
        volume_music=7
    """.trimIndent()

    private val secure = """
        accessibility_enabled=0
        android_id=3f2b9c1d8e7a6b5c
        default_input_method=com.google.android.inputmethod.latin/com.android.inputmethod.latin.LatinIME
        doze_always_on=0
        night_display_activated=0
        ui_night_mode=1
    """.trimIndent()

    private val global = """
        adb_enabled=1
        airplane_mode_on=0
        bluetooth_on=1
        development_settings_enabled=1
        wifi_on=1
    """.trimIndent()

    private fun outputs(system: String, secure: String = this.secure, global: String = this.global) =
        mapOf(SYSTEM to system, SECURE to secure, GLOBAL to global)

    /** Avant / après : eyes_protection_mode passe de 0 à 1 au milieu du bruit (luminosité, horodatages). */
    private val before = outputs("$system\neyes_protection_mode=0\nscreen_brightness=120\nlast_update_time=1765000000000")
    private val after = outputs(
        "$system\neyes_protection_mode=1\nscreen_brightness=96\nlast_update_time=1765000042317",
        secure = "$secure\nlast_setup_shown_timestamp=1765000041999",
    )

    /** Choix de la tuile puis les deux relevés. */
    private fun run(before: Map<SettingsTable, String?>, after: Map<SettingsTable, String?>): KeyDetection {
        val first = KeyDetection.ChooseTile.pick("eye_comfort") as KeyDetection.FirstSnapshot
        val wait = first.done(before) as KeyDetection.WaitToggle
        val second = wait.toggled() as KeyDetection.SecondSnapshot
        return second.done(after)
    }

    @Test
    fun realisticCaseFindsEyesProtectionMode() {
        val results = run(before, after) as KeyDetection.Results
        assertEquals("eye_comfort", results.tileId)
        assertEquals(listOf(SettingChange(SYSTEM, "eyes_protection_mode", "0", "1")), results.candidates)

        val question = results.choose(results.candidates.single()) as KeyDetection.ChooseOnValue
        val saved = question.answer(activated = true)
        assertEquals("eye_comfort", saved.tileId)
        assertEquals(SettingKey(SYSTEM, "eyes_protection_mode", "1", "0"), saved.key)
        assertEquals("settings put system eyes_protection_mode 1", saved.key.putCommand(true))
    }

    @Test
    fun answerNoSwapsOnAndOff() {
        val results = run(before, after) as KeyDetection.Results
        val question = results.choose(results.candidates.single()) as KeyDetection.ChooseOnValue
        assertEquals(SettingKey(SYSTEM, "eyes_protection_mode", "0", "1"), question.answer(activated = false).key)
    }

    @Test
    fun noChangeIsAnErrorWithRetry() {
        // Rien ne change entre les deux relevés.
        val step = run(before, before)
        assertEquals(KeyDetection.Error("eye_comfort", KeyDetection.Problem.NO_CHANGE), step)
        // Réessai : nouveau premier relevé pour la même tuile.
        assertEquals(KeyDetection.FirstSnapshot("eye_comfort"), (step as KeyDetection.Error).retry())
    }

    @Test
    fun shizukuFailureIsAnError() {
        val first = KeyDetection.FirstSnapshot("ebook")
        assertEquals(
            KeyDetection.Error("ebook", KeyDetection.Problem.SHIZUKU),
            first.done(mapOf(SYSTEM to system, SECURE to null, GLOBAL to global)),
        )
        val wait = first.done(before) as KeyDetection.WaitToggle
        assertEquals(
            KeyDetection.Error("ebook", KeyDetection.Problem.SHIZUKU),
            wait.toggled().let { it as KeyDetection.SecondSnapshot }.done(mapOf(SYSTEM to system)),
        )
    }

    @Test
    fun severalCandidatesLetTheUserChoose() {
        val twoToggles = outputs(
            "$system\neyes_protection_mode=1\nscreen_brightness=96\nlast_update_time=1765000042317",
            secure = secure.replace("night_display_activated=0", "night_display_activated=1"),
        )
        val results = run(before, twoToggles) as KeyDetection.Results
        assertEquals(
            setOf(SettingChange(SYSTEM, "eyes_protection_mode", "0", "1"), SettingChange(SECURE, "night_display_activated", "0", "1")),
            results.candidates.toSet(),
        )
        val chosen = results.candidates.first { it.table == SECURE }
        val saved = (results.choose(chosen) as KeyDetection.ChooseOnValue).answer(activated = true)
        assertEquals(SettingKey(SECURE, "night_display_activated", "1", "0"), saved.key)
    }

    @Test
    fun addedKeyGetsZeroAsOff() {
        val added = outputs("$system\nscreen_brightness=120\nlast_update_time=1765000000000\nmagic_ebook_mode=1")
        val beforeWithoutKey = outputs("$system\nscreen_brightness=120\nlast_update_time=1765000000000")
        val results = run(beforeWithoutKey, added) as KeyDetection.Results
        assertEquals(listOf(SettingChange(SYSTEM, "magic_ebook_mode", null, "1")), results.candidates)
        val question = results.choose(results.candidates.single()) as KeyDetection.ChooseOnValue
        assertEquals("0", question.before)
        assertEquals(SettingKey(SYSTEM, "magic_ebook_mode", "1", "0"), question.answer(activated = true).key)
    }

    @Test
    fun removedKeyGetsZeroAndOtherMissingValuesAreRefused() {
        assertEquals("1" to "0", KeyDetection.values(SettingChange(SYSTEM, "k", "1", null)))
        assertNull(KeyDetection.values(SettingChange(SYSTEM, "k", null, "2")))
        assertNull(KeyDetection.values(SettingChange(SYSTEM, "k", "on", null)))

        val results = KeyDetection.Results("ebook", listOf(SettingChange(SYSTEM, "mode", null, "2")))
        assertEquals(results.copy(rejected = KeyDetection.Problem.MISSING_VALUE), results.choose(results.candidates.single()))
    }

    @Test
    fun unsafeValuesAreRefused() {
        val results = KeyDetection.Results(
            "ebook",
            listOf(SettingChange(SYSTEM, "mode", "a b", "1"), SettingChange(SYSTEM, "x;rm", "0", "1")),
        )
        results.candidates.forEach { change ->
            val step = results.choose(change)
            assertTrue(step is KeyDetection.Results)
            assertEquals(KeyDetection.Problem.UNSAFE_VALUE, (step as KeyDetection.Results).rejected)
        }
    }

    @Test
    fun listCommandPerTable() {
        assertEquals(
            listOf("settings list system", "settings list secure", "settings list global"),
            SettingsTable.entries.map(KeyDetection::listCommand),
        )
    }
}
