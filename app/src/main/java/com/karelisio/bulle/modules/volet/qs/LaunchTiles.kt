package com.karelisio.bulle.modules.volet.qs

import android.content.Context
import android.content.Intent
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/**
 * Tuile « lanceur » sans état (projection, portefeuille, enregistreur…) : le toucher ouvre le
 * premier candidat de [targets] qui résout (méthode SETTINGS) ; masquée si aucun ne résout.
 */
abstract class LaunchTile : QsTile {
    override val stateless: Boolean get() = true

    /** Intents candidats, dans l'ordre de préférence. */
    abstract fun targets(context: Context): List<Intent>

    override fun settingsIntent(context: Context): Intent? =
        targets(context).firstOrNull { it.resolveActivity(context.packageManager) != null }

    override fun isSupported(context: Context) = settingsIntent(context) != null

    override fun observe(context: Context): Flow<TileState> = flowOf(TileState())
}

/** Intent de lancement de la première appli installée parmi [packages], ou null. */
fun launchIntentFor(context: Context, vararg packages: String): Intent? =
    packages.firstNotNullOfOrNull { context.packageManager.getLaunchIntentForPackage(it) }
