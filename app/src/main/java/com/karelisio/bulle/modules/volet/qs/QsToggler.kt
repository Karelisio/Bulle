package com.karelisio.bulle.modules.volet.qs

import android.content.Intent
import com.karelisio.bulle.modules.volet.VoletHost
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Exécute le toucher et l'appui long d'une tuile selon la méthode choisie par [ToggleChooser]. */
internal class QsToggler(private val host: VoletHost) {
    companion object {
        /** Portée propre : la commande aboutit même si le volet se ferme entre-temps. */
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    }

    private val context get() = host.context

    /** Méthode qu'utiliserait un toucher (lue à chaque fois : droits et Shizuku changent). */
    fun methodFor(tile: QsTile): ToggleMethod = ToggleChooser.choose(tile, context, ShizukuShell.status())

    /** Toucher ; [onFail] (fil principal) signale un échec : bascule refusée, rien à ouvrir. */
    fun tap(tile: QsTile, state: TileState, onFail: () -> Unit = {}) {
        val enable = !state.active
        when (val method = methodFor(tile)) {
            ToggleMethod.ACTION -> tile.action?.let(host::runAction)
            ToggleMethod.DIRECT -> runCatching { tile.direct?.set(context, enable) }.onFailure { onFail() }
            ToggleMethod.SHIZUKU -> {
                val command = tile.shizukuCommand(context, enable) ?: return
                // La demande de permission Shizuku est une activité : le volet (overlay) la masquerait.
                if (ShizukuShell.status() == ShizukuStatus.NEEDS_PERMISSION) host.close()
                scope.launch {
                    // Échec (refus, Shizuku arrêté…) : repli sur le panneau ou la page système.
                    val out = ShizukuShell.run(context, command)
                    if (tile is AppTile) {
                        com.karelisio.bulle.island.IslandLog.log("Tuile ${tile.id} : click-tile → ${out?.trim() ?: "échec"}")
                    }
                    if (out == null) {
                        com.karelisio.bulle.island.IslandLog.log("Tuile ${tile.id} : échec via Shizuku, repli sur la page système")
                        onFail()
                        // Échec déjà signalé : pas de seconde vibration si le repli échoue aussi.
                        open(tile, ToggleChooser.fallback(tile.direct != null, tile.panelIntent() != null)) {}
                    }
                }
            }
            else -> open(tile, method, onFail)
        }
    }

    fun longPress(tile: QsTile, onFail: () -> Unit = {}) {
        // Point d'accès avec Shizuku : mini-panneau (nom du réseau, appareils connectés).
        if (tile === HotspotTile && ShizukuShell.status() == ShizukuStatus.READY) {
            scope.launch {
                val info = TetherShell.parseInfo(ShizukuShell.run(context, TetherShell.INFO_COMMAND))
                if (info != null) HotspotPanel.info.value = info else start(tile.longPressIntent(context), onFail)
            }
            return
        }
        start(tile.longPressIntent(context), onFail)
    }

    private fun open(tile: QsTile, method: ToggleMethod, onFail: () -> Unit) {
        val intent = when (method) {
            ToggleMethod.GRANT -> tile.direct?.grantIntent(context)
            ToggleMethod.PANEL -> tile.panelIntent()
            else -> null
        } ?: tile.settingsIntent(context)
        start(intent, onFail)
    }

    /** Ouvre [intent] (le volet se ferme) ; rien à ouvrir ou aucune activité : [onFail], volet laissé ouvert. */
    private fun start(intent: Intent?, onFail: () -> Unit) {
        if (intent?.resolveActivity(context.packageManager) == null) onFail() else host.startActivity(intent)
    }
}
