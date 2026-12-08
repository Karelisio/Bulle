package com.karelisio.bulle.modules.volet.qs

import android.app.NotificationManager
import android.app.UiModeManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.content.res.Resources
import android.media.AudioManager
import android.os.PowerManager
import android.provider.MediaStore
import android.provider.Settings
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.BlurOff
import androidx.compose.material.icons.rounded.BrightnessMedium
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.Wallet
import androidx.compose.ui.graphics.vector.ImageVector
import com.karelisio.bulle.R
import com.karelisio.bulle.core.actions.ActionType
import com.karelisio.bulle.ui.MainActivity
import com.karelisio.bulle.ui.Routes
import com.karelisio.bulle.system.OemSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.merge

// ---------------------------------------------------------------------------------------------
// Tuiles inspirées du volet MagicOS (désactivées par défaut, à ajouter depuis l'éditeur).
// Paquets Honor / Huawei : relevés communautaires, non garantis (d'où les replis).
// ---------------------------------------------------------------------------------------------

private val isHonor: Boolean get() = OemSettings.family == OemSettings.Family.HONOR

/** Paquet de la première appli lançable parmi [packages], ou null. */
private fun installedApp(context: Context, packages: List<String>): String? =
    packages.firstOrNull { context.packageManager.getLaunchIntentForPackage(it) != null }

/** Tuile à clé détectée ; [honorOnly] : proposée seulement sur Honor ou une fois la clé détectée. */
private class MagicKeyTile(
    override val id: String,
    override val label: Int,
    override val icon: ImageVector,
    override val defaultKey: SettingKey?,
    private val honorOnly: Boolean,
    private val settings: (Context) -> Intent,
) : KeyTile() {
    override fun settingsIntent(context: Context) = settings(context)
    override fun isSupported(context: Context) = !honorOnly || isHonor || TileKeys.get(context, id) != null
}

/**
 * Lanceur d'appli : la première installée parmi [packages], sinon [fallback] (intents créés à
 * chaque appel) ; appui long : fiche de l'appli trouvée, sinon la cible du toucher.
 */
private open class AppLaunchTile(
    override val id: String,
    override val label: Int,
    override val icon: ImageVector,
    val packages: List<String>,
    private val fallback: () -> List<Intent> = { emptyList() },
) : LaunchTile() {
    override fun targets(context: Context) =
        listOfNotNull(launchIntentFor(context, *packages.toTypedArray())) + fallback()

    /** Fiche de l'appli trouvée, ou null. */
    fun appDetails(context: Context): Intent? = installedApp(context, packages)?.let(AppTiles::appDetails)

    override fun longPressIntent(context: Context): Intent? = appDetails(context) ?: settingsIntent(context)
}

/** Son : sonnerie → vibreur → silencieux (l'accès Ne pas déranger est exigé autour du silencieux). */
object SoundTile : QsTile {
    override val id = "sound"
    override val label = R.string.volet_qs_sound
    override val icon: ImageVector = Icons.Rounded.Notifications

    /** Variante = mode + 1 : 0 (TileState par défaut, avant lecture) affiche « Son », pas « Silencieux ». */
    fun variantOf(mode: Int) = mode + 1

    override fun iconFor(state: TileState): ImageVector = when (state.variant - 1) {
        SoundCycle.VIBRATE -> Icons.Rounded.Vibration
        SoundCycle.SILENT -> Icons.Rounded.NotificationsOff
        else -> icon
    }

    override fun labelFor(state: TileState): Int = when (state.variant - 1) {
        SoundCycle.NORMAL -> R.string.volet_qs_sound_normal
        SoundCycle.VIBRATE -> R.string.volet_qs_sound_vibrate
        SoundCycle.SILENT -> R.string.volet_qs_sound_silent
        else -> label
    }

    /** Bascule permise depuis [mode] (logique pure) : seule l'entrée ou la sortie du silencieux exige l'accès. */
    fun permitted(mode: Int, dndGranted: Boolean) = dndGranted || !SoundCycle.needsDndAccess(mode)

    private fun audio(context: Context) = context.getSystemService(AudioManager::class.java)

    override val direct: DirectToggle = object : DirectToggle {
        override fun permitted(context: Context): Boolean {
            val mode = audio(context)?.ringerMode ?: return false
            val granted = context.getSystemService(NotificationManager::class.java)?.isNotificationPolicyAccessGranted == true
            return this@SoundTile.permitted(mode, granted)
        }

        override fun grantIntent(context: Context) = DndTile.direct.grantIntent(context)

        override fun set(context: Context, enable: Boolean) {
            val am = audio(context) ?: return
            am.ringerMode = SoundCycle.next(am.ringerMode)
        }
    }

    override fun settingsIntent(context: Context) = Intent(Settings.ACTION_SOUND_SETTINGS)

    override fun observe(context: Context) =
        broadcastState(context, listOf(AudioManager.RINGER_MODE_CHANGED_ACTION)) {
            val mode = audio(context)?.ringerMode ?: return@broadcastState TileState(known = false)
            TileState(active = mode != SoundCycle.SILENT, variant = variantOf(mode))
        }
}

/** Confort des yeux : Éclairage nocturne AOSP par défaut, clé MagicOS une fois détectée. */
val EyeComfortTile: DetectableTile = MagicKeyTile(
    "eye_comfort", R.string.volet_qs_eye_comfort, Icons.Rounded.Visibility,
    defaultKey = SettingKey(SettingsTable.SECURE, "night_display_activated", "1", "0"),
    honorOnly = false,
) { firstResolvable(it, Intent(Settings.ACTION_NIGHT_DISPLAY_SETTINGS), Intent(Settings.ACTION_DISPLAY_SETTINGS)) }

/** Soulagement du mal des transports (MagicOS 9+, Accessibilité) : clé à détecter. */
val MotionReliefTile: DetectableTile = MagicKeyTile(
    "motion_relief", R.string.volet_qs_motion_relief, Icons.Rounded.BlurOff,
    defaultKey = null,
    honorOnly = true,
) { Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS) }

/** Mode eBook (MagicOS) : clé à détecter. */
val EbookTile: DetectableTile = MagicKeyTile(
    "ebook", R.string.volet_qs_ebook, Icons.Rounded.AutoStories,
    defaultKey = null,
    honorOnly = true,
) { Intent(Settings.ACTION_DISPLAY_SETTINGS) }

/** Boule d'assistance (MagicOS) : clé à détecter. */
val AssistBallTile: DetectableTile = MagicKeyTile(
    "assist_ball", R.string.volet_qs_assist_ball, Icons.Rounded.RadioButtonChecked,
    defaultKey = null,
    honorOnly = true,
) { firstResolvable(it, Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS), Intent(Settings.ACTION_SETTINGS)) }

/** Projection sans fil : appli de projection Honor / Huawei, sinon page Caster du système. */
val CastTile: QsTile = object : AppLaunchTile(
    "cast", R.string.volet_qs_cast, Icons.Rounded.Cast,
    listOf("com.huawei.android.airsharing", "com.hihonor.android.instantshare"),
    { listOf(Intent(Settings.ACTION_CAST_SETTINGS)) },
) {
    override fun longPressIntent(context: Context) = Intent(Settings.ACTION_CAST_SETTINGS)
}

/** Capture vidéo : enregistreur d'écran Honor / Huawei (pas de MediaProjection ici). */
val ScreenRecordTile: QsTile = AppLaunchTile(
    "screen_record", R.string.volet_qs_screen_record, Icons.Rounded.Videocam,
    listOf("com.hihonor.screenrecorder", "com.huawei.screenrecorder"),
)

/** Portefeuille : Honor, Huawei ou Google ; appui long : paiement sans contact, sinon fiche de l'appli. */
val WalletTile: QsTile = object : AppLaunchTile(
    "wallet", R.string.volet_qs_wallet, Icons.Rounded.Wallet,
    listOf("com.hihonor.wallet", "com.huawei.wallet", "com.google.android.apps.walletnfcrel"),
) {
    override fun longPressIntent(context: Context): Intent =
        firstResolvable(context, *listOfNotNull(Intent(Settings.ACTION_NFC_PAYMENT_SETTINGS), appDetails(context)).toTypedArray())
}

/** Contrôle de l'appareil : appli maison connectée (aucun intent public n'ouvre les commandes). */
val DeviceControlsTile: QsTile = AppLaunchTile(
    "device_controls", R.string.volet_qs_device_controls, Icons.Rounded.Devices,
    listOf("com.hihonor.smarthome", "com.huawei.smarthome", "com.google.android.apps.chromecast.app"),
)

/** Enregistreur vocal Honor / Huawei, sinon l'appli qui répond à RECORD_SOUND. */
val RecorderTile: QsTile = AppLaunchTile(
    "recorder", R.string.volet_qs_recorder, Icons.Rounded.GraphicEq,
    listOf("com.hihonor.soundrecorder", "com.huawei.soundrecorder"),
    { listOf(Intent(MediaStore.Audio.Media.RECORD_SOUND_ACTION)) },
)

/**
 * Minuteur : panneau du module Minuteur de Bulle (modules/focus) dans l'île ; appui long : ses réglages.
 */
val TimerTile: QsTile = object : ActionTile(ActionType.TIMER) {
    override val id = "timer"
    override val label = R.string.volet_qs_timer
    override val icon: ImageVector = Icons.Rounded.Timer

    override fun settingsIntent(context: Context): Intent =
        Intent(context, MainActivity::class.java)
            .putExtra(MainActivity.EXTRA_ROUTE, Routes.FOCUS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
}

/** Mode sombre : `cmd uimode night` via Shizuku ; état relu sur ui_night_mode et la configuration. */
object DarkModeTile : QsTile {
    override val id = "dark_mode"
    override val label = R.string.volet_qs_dark_mode
    override val icon: ImageVector = Icons.Rounded.Contrast
    override fun shizukuCommand(enable: Boolean) = "cmd uimode night ${if (enable) "yes" else "no"}"
    override fun settingsIntent(context: Context) =
        firstResolvable(context, Intent("android.settings.DARK_THEME_SETTINGS"), Intent(Settings.ACTION_DISPLAY_SETTINGS))

    private fun read(context: Context): TileState {
        val mode = context.getSystemService(UiModeManager::class.java)?.nightMode ?: return TileState(known = false)
        val night = when (mode) {
            UiModeManager.MODE_NIGHT_YES -> true
            // Automatique / horaire : thème effectivement appliqué au système.
            UiModeManager.MODE_NIGHT_AUTO, UiModeManager.MODE_NIGHT_CUSTOM ->
                Resources.getSystem().configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
            else -> false
        }
        return TileState(active = night)
    }

    // Changement de configuration : bascule automatique (coucher du soleil, horaire) sans écriture du réglage.
    override fun observe(context: Context): Flow<TileState> = merge(
        settingsState(context, listOf(Settings.Secure.getUriFor("ui_night_mode"))) { read(context) },
        broadcastState(context, listOf(Intent.ACTION_CONFIGURATION_CHANGED)) { read(context) },
    ).distinctUntilChanged()
}

/** Économie d'énergie AOSP (low_power) via Shizuku, sinon page de l'économiseur. */
object PowerSaverTile : QsTile {
    override val id = "power_saver"
    override val label = R.string.volet_qs_power_saver
    override val icon: ImageVector = Icons.Rounded.BatterySaver
    override fun shizukuCommand(enable: Boolean) = "settings put global low_power ${if (enable) 1 else 0}"
    override fun settingsIntent(context: Context) = firstResolvable(
        context,
        Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS),
        Intent(Intent.ACTION_POWER_USAGE_SUMMARY),
    )

    override fun observe(context: Context) =
        broadcastState(context, listOf(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)) {
            val pm = context.getSystemService(PowerManager::class.java) ?: return@broadcastState TileState(known = false)
            TileState(active = pm.isPowerSaveMode)
        }
}

/** Atténuation (« Extra-sombre » AOSP) : clé fixe, non publique, relue via Shizuku. */
object ExtraDimTile : QsTile {
    val KEY = SettingKey(SettingsTable.SECURE, "reduce_bright_colors_activated", "1", "0")
    override val id = "extra_dim"
    override val label = R.string.volet_qs_extra_dim
    override val icon: ImageVector = Icons.Rounded.BrightnessMedium
    override fun shizukuCommand(enable: Boolean) = KEY.putCommand(enable)
    override fun settingsIntent(context: Context) = firstResolvable(
        context,
        Intent("android.settings.REDUCE_BRIGHT_COLORS_SETTINGS"),
        Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS),
    )

    override fun observe(context: Context) = keyState(context, KEY)
}

/** Les 14 tuiles, dans l'ordre de l'éditeur. */
val magicOsTiles: List<QsTile> = listOf(
    SoundTile, EyeComfortTile, MotionReliefTile, CastTile, ScreenRecordTile, DarkModeTile, WalletTile,
    EbookTile, AssistBallTile, DeviceControlsTile, PowerSaverTile, ExtraDimTile, TimerTile, RecorderTile,
)
