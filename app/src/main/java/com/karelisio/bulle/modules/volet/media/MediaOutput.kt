package com.karelisio.bulle.modules.volet.media

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.MediaRouter2
import android.media.session.MediaController
import android.media.session.MediaController.PlaybackInfo
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

/** Famille d'appareil de sortie audio (choisit l'icône du bouton). */
enum class OutputKind { PHONE, HEADPHONES, BLUETOOTH, USB, TV, CAST }

/** Sortie audio courante : famille et nom lisible (null = nom générique selon la famille). */
data class AudioOutput(val kind: OutputKind, val name: String?)

/** Appareil de sortie vu par AudioManager, réduit à ce qui sert au choix (testable sans Android). */
data class OutputCandidate(val type: Int, val name: String?)

/** Détection de la sortie audio du lecteur et ouverture du sélecteur de sortie système. */
object MediaOutput {

    private const val TAG = "BulleVolet"

    /** Sélecteur de sortie de Paramètres (Android 11+ chez Google ; présent ou non selon le constructeur). */
    const val ACTION_MEDIA_OUTPUT = "com.android.settings.panel.action.MEDIA_OUTPUT"
    const val EXTRA_PACKAGE_NAME = "com.android.settings.panel.extra.PACKAGE_NAME"

    /**
     * Sortie retenue parmi les appareils de sortie connectés, par ordre de priorité du routage
     * média d'Android : Bluetooth > casque filaire > USB > HDMI > haut-parleur du téléphone.
     */
    // Constantes copiées à la compilation : simplement jamais rencontrées sur une version plus ancienne.
    @SuppressLint("InlinedApi")
    fun pick(devices: List<OutputCandidate>): AudioOutput {
        fun first(vararg types: Int) = devices.firstOrNull { it.type in types }
        first(
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
            AudioDeviceInfo.TYPE_BLE_HEADSET,
            AudioDeviceInfo.TYPE_BLE_SPEAKER,
            AudioDeviceInfo.TYPE_BLE_BROADCAST,
            AudioDeviceInfo.TYPE_HEARING_AID,
        )?.let { return AudioOutput(OutputKind.BLUETOOTH, it.name.clean()) }
        first(AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_WIRED_HEADSET)
            ?.let { return AudioOutput(OutputKind.HEADPHONES, null) }
        first(AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_ACCESSORY)
            ?.let { return AudioOutput(OutputKind.USB, it.name.clean()) }
        first(AudioDeviceInfo.TYPE_HDMI, AudioDeviceInfo.TYPE_HDMI_ARC, AudioDeviceInfo.TYPE_HDMI_EARC)
            ?.let { return AudioOutput(OutputKind.TV, it.name.clean()) }
        return AudioOutput(OutputKind.PHONE, null)
    }

    /** Lecture à distance (Cast, enceinte connectée) : la sortie est l'appareil distant. */
    fun remoteOutput(controller: MediaController?): AudioOutput? {
        val info = runCatching { controller?.playbackInfo }.getOrNull() ?: return null
        if (info.playbackType != PlaybackInfo.PLAYBACK_TYPE_REMOTE) return null
        // Le nom de l'appareil distant n'est pas exposé publiquement : nom générique.
        return AudioOutput(OutputKind.CAST, null)
    }

    /** Sortie locale courante (appareils de sortie connectés). */
    fun current(context: Context): AudioOutput {
        val am = context.getSystemService(AudioManager::class.java) ?: return AudioOutput(OutputKind.PHONE, null)
        val devices = runCatching { am.getDevices(AudioManager.GET_DEVICES_OUTPUTS) }.getOrNull().orEmpty()
        return pick(devices.filter { it.isSink }.map { OutputCandidate(it.type, it.productName?.toString()) })
    }

    /** Sortie locale, mise à jour à chaque branchement / débranchement d'appareil. */
    fun observe(context: Context): Flow<AudioOutput> = callbackFlow {
        val am = context.getSystemService(AudioManager::class.java)
        if (am == null) {
            trySend(AudioOutput(OutputKind.PHONE, null))
            awaitClose { }
            return@callbackFlow
        }
        val callback = object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
                trySend(current(context))
            }

            override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
                trySend(current(context))
            }
        }
        trySend(current(context))
        am.registerAudioDeviceCallback(callback, Handler(Looper.getMainLooper()))
        awaitClose { am.unregisterAudioDeviceCallback(callback) }
    }.distinctUntilChanged()

    /**
     * Intent du sélecteur de sortie système pour le lecteur [packageName], s'il existe sur l'appareil
     * (Android 14+ ; MagicOS ne l'expose pas toujours). Null sinon.
     */
    fun switcherIntent(context: Context, packageName: String): Intent? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return null
        val intent = Intent(ACTION_MEDIA_OUTPUT).putExtra(EXTRA_PACKAGE_NAME, packageName)
        return intent.takeIf { runCatching { it.resolveActivity(context.packageManager) }.getOrNull() != null }
    }

    /** Sélecteur système de MediaRouter2 (Android 14+) ; vrai s'il s'est affiché. */
    fun showRouterSwitcher(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return false
        return runCatching { MediaRouter2.getInstance(context).showSystemOutputSwitcher() }
            .onFailure { Log.d(TAG, "Sélecteur de sortie indisponible", it) }
            .getOrDefault(false)
    }

    /**
     * Ouvre le choix de la sortie audio. [startActivity] lance une activité en fermant l'île ou le volet.
     *  1. sélecteur de MediaRouter2 (réussit si Bulle est au premier plan) ;
     *  2. sinon (Android 14+) relais [OutputSwitchActivity], qui amène Bulle au premier plan puis réessaie ;
     *  3. sinon panneau « Sortie audio » de Paramètres, SystemUI, réglages Bluetooth.
     */
    fun openSwitcher(context: Context, packageName: String, close: () -> Unit, startActivity: (Intent) -> Unit) {
        diagnoseRouting(context, packageName)
        val shown = showRouterSwitcher(context)
        com.karelisio.bulle.island.IslandLog.log("Sortie audio : MediaRouter2 → $shown")
        if (shown) {
            close()
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            com.karelisio.bulle.island.IslandLog.log("Sortie audio : relais au premier plan")
            startActivity(OutputSwitchActivity.intent(context, packageName))
            return
        }
        openFallback(context, packageName, startActivity)
    }

    @Volatile
    private var diagnosed = false

    /**
     * Étude du sélecteur de sortie intégré (une fois par session, Shizuku prêt) : note dans le
     * Journal ce que le système permet au shell (services de routage, appareils de sortie).
     */
    private fun diagnoseRouting(context: Context, packageName: String) {
        if (diagnosed) return
        if (com.karelisio.bulle.modules.volet.qs.ShizukuShell.status() != com.karelisio.bulle.modules.volet.qs.ShizukuStatus.READY) return
        diagnosed = true
        val app = context.applicationContext
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Default).launch {
            ROUTING_PROBES.forEach { (label, cmd) ->
                val out = com.karelisio.bulle.modules.volet.qs.ShizukuShell.run(app, cmd.replace("{pkg}", packageName))
                val text = out?.lineSequence()?.filter { it.isNotBlank() }?.take(12)?.joinToString(" | ")?.take(600) ?: "échec"
                com.karelisio.bulle.island.IslandLog.log("Diagnostic sortie ($label) : $text")
            }
        }
    }

    /** Commandes de lecture seule (aucun changement de sortie). */
    private val ROUTING_PROBES = listOf(
        "media_router" to "cmd media_router help 2>&1; echo exit=${'$'}?",
        "routes" to "dumpsys media_router 2>&1 | grep -iE 'route|session|{pkg}' | head -40",
        "audio" to "cmd audio help 2>&1 | head -40",
        "bt" to "cmd bluetooth_manager help 2>&1 | head -20",
        "perm" to "dumpsys package com.android.shell 2>/dev/null | grep -iE 'MEDIA_CONTENT_CONTROL|MEDIA_ROUTING_CONTROL|BLUETOOTH_PRIVILEGED|MODIFY_AUDIO_ROUTING' | head",
    )

    /** Depuis l'île (bulles Volume et Média) : [close] replie l'île avant d'ouvrir un écran. */
    fun openFromIsland(context: Context, packageName: String, close: () -> Unit) =
        openSwitcher(context, packageName, close) { intent ->
            close()
            runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                .onFailure { com.karelisio.bulle.island.IslandLog.log("Sortie audio : ouverture refusée (${it.javaClass.simpleName})") }
        }

    /** Replis sans MediaRouter2 : panneau de Paramètres, boîte de SystemUI, réglages Bluetooth. */
    fun openFallback(context: Context, packageName: String, startActivity: (Intent) -> Unit) {
        switcherIntent(context, packageName)?.let {
            com.karelisio.bulle.island.IslandLog.log("Sortie audio : panneau Paramètres")
            startActivity(it)
            return
        }
        val sent = runCatching {
            context.sendBroadcast(
                Intent("com.android.systemui.action.LAUNCH_MEDIA_OUTPUT_DIALOG")
                    .setPackage("com.android.systemui")
                    .putExtra("package_name", packageName),
            )
        }.isSuccess
        com.karelisio.bulle.island.IslandLog.log("Sortie audio : diffusion SystemUI ($sent) puis Bluetooth")
        startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
    }

    private fun String?.clean(): String? = this?.trim()?.takeIf { it.isNotEmpty() && !it.equals(Build.MODEL, ignoreCase = true) }
}
