package com.karelisio.bulle.modules.volet.media

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import com.karelisio.bulle.island.IslandLog
import com.karelisio.bulle.modules.volet.qs.ShizukuShell
import com.karelisio.bulle.modules.volet.qs.ShizukuStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Un appareil de sortie proposé par le sélecteur intégré. */
data class RouteDevice(val type: Int, val address: String, val name: String?, val kind: OutputKind)

/**
 * Sélecteur de sortie intégré (Shizuku) : liste des appareils de sortie connectés et choix de celui
 * qui reçoit le son des médias. Sans Shizuku, Bulle garde le sélecteur du système.
 */
object AudioRoutes {
    /** Appareil choisi dans Bulle (null : choix du système). */
    @Volatile
    var preferred: RouteDevice? = null
        private set

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var watching: AudioDeviceCallback? = null

    fun available(): Boolean = ShizukuShell.status() == ShizukuStatus.READY

    @SuppressLint("InlinedApi")
    private val supported = mapOf(
        AudioDeviceInfo.TYPE_BUILTIN_SPEAKER to OutputKind.PHONE,
        AudioDeviceInfo.TYPE_WIRED_HEADPHONES to OutputKind.HEADPHONES,
        AudioDeviceInfo.TYPE_WIRED_HEADSET to OutputKind.HEADPHONES,
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP to OutputKind.BLUETOOTH,
        AudioDeviceInfo.TYPE_BLE_HEADSET to OutputKind.BLUETOOTH,
        AudioDeviceInfo.TYPE_BLE_SPEAKER to OutputKind.BLUETOOTH,
        AudioDeviceInfo.TYPE_HEARING_AID to OutputKind.BLUETOOTH,
        AudioDeviceInfo.TYPE_USB_HEADSET to OutputKind.USB,
        AudioDeviceInfo.TYPE_USB_DEVICE to OutputKind.USB,
        AudioDeviceInfo.TYPE_HDMI to OutputKind.TV,
    )

    /** Appareils de sortie connectés, le téléphone en premier. */
    fun devices(context: Context): List<RouteDevice> {
        val am = context.getSystemService(AudioManager::class.java) ?: return emptyList()
        val all = runCatching { am.getDevices(AudioManager.GET_DEVICES_OUTPUTS) }.getOrNull().orEmpty()
        return all.filter { it.isSink && it.type in supported }
            .map { d ->
                val kind = supported.getValue(d.type)
                val name = if (kind == OutputKind.PHONE || kind == OutputKind.HEADPHONES) null else d.productName?.toString()?.trim()?.takeIf { it.isNotEmpty() }
                RouteDevice(d.type, d.address.orEmpty(), name, kind)
            }
            .distinctBy { it.kind to (it.name ?: it.address) }
            .sortedBy { it.kind.ordinal }
    }

    /** L'appareil correspond-il à la sortie affichée ? */
    fun matches(device: RouteDevice, output: AudioOutput): Boolean =
        device.kind == output.kind && (output.name == null || device.name == null || device.name == output.name)

    /** Sortie retenue par Bulle si l'appareil choisi est toujours connecté, sinon null. */
    fun preferredOutput(connected: List<OutputCandidate>): AudioOutput? {
        val p = preferred ?: return null
        if (p.kind != OutputKind.PHONE && connected.none { it.type == p.type }) return null
        return AudioOutput(p.kind, p.name)
    }

    /**
     * Envoie le son des médias vers [device]. L'appareil que le système choisirait de lui-même
     * rend simplement la main au système (aucune préférence laissée derrière).
     */
    suspend fun select(context: Context, device: RouteDevice): Boolean {
        val app = context.applicationContext
        val connected = devices(app)
        val systemChoice = MediaOutput.pick(connected.map { OutputCandidate(it.type, it.name) })
        val backToSystem = matches(device, systemChoice)
        val command = if (backToSystem) "${AudioRouteShell.PREFIX} clear" else "${AudioRouteShell.PREFIX} prefer ${device.type} ${device.address}"
        val out = ShizukuShell.run(app, command)
        IslandLog.log("Sortie audio intégrée : ${device.kind} ${device.name.orEmpty()} → ${out?.trim() ?: "échec"}")
        if (out == null) return false
        preferred = if (backToSystem) null else device
        if (preferred != null) watch(app) else unwatch(app)
        MediaOutput.refresh(app)
        return true
    }

    /**
     * Sorties vraiment nouvelles parmi [added] (logique pure, testée) : Android appelle aussi
     * onAudioDevicesAdded à l'enregistrement, avec les appareils déjà connectés ([known]).
     */
    fun newOutputs(added: List<Pair<Int, Int>>, known: Set<Int>): List<Int> =
        added.filter { (id, type) -> type in supported && type != AudioDeviceInfo.TYPE_BUILTIN_SPEAKER && id !in known }
            .map { it.first }

    @Volatile
    private var resetting = false

    /** Nouvel appareil branché ou connecté : il reprend le son, comme le ferait le système. */
    private fun watch(context: Context) {
        if (watching != null) return
        val am = context.getSystemService(AudioManager::class.java) ?: return
        val known = runCatching { am.getDevices(AudioManager.GET_DEVICES_OUTPUTS) }.getOrNull().orEmpty()
            .mapTo(HashSet()) { it.id }
        val callback = object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
                val sinks = addedDevices.orEmpty().filter { it.isSink }
                val fresh = newOutputs(sinks.map { it.id to it.type }, known)
                sinks.forEach { known += it.id }
                if (fresh.isEmpty() || preferred == null || resetting) return
                resetting = true
                scope.launch {
                    try {
                        if (ShizukuShell.run(context, "${AudioRouteShell.PREFIX} clear") != null) {
                            IslandLog.log("Sortie audio intégrée : nouvel appareil, choix rendu au système")
                            preferred = null
                            unwatch(context)
                            MediaOutput.refresh(context)
                        }
                    } finally {
                        resetting = false
                    }
                }
            }

            override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
                removedDevices.orEmpty().forEach { known -= it.id }
            }
        }
        watching = callback
        am.registerAudioDeviceCallback(callback, Handler(Looper.getMainLooper()))
    }

    private fun unwatch(context: Context) {
        val cb = watching ?: return
        watching = null
        runCatching { context.getSystemService(AudioManager::class.java)?.unregisterAudioDeviceCallback(cb) }
    }
}
