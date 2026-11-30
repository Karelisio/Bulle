package com.karelisio.bulle.system

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import com.karelisio.bulle.island.IslandLog
import java.text.DateFormat
import java.util.Date

/**
 * Arrêts précédents du processus (Android 11+) : tué par le système ou la surcouche (MagicOS),
 * manque de mémoire, ANR, plantage natif… Chaque nouvel arrêt est noté une fois dans le Journal
 * (Réglages › Fiabilité › Journal), pour comprendre pourquoi l'île a disparu.
 */
object ExitLog {
    private const val PREFS = "bulle_exit_log"
    private const val KEY_LAST = "last_timestamp"
    private const val MAX = 5

    /** À appeler hors du fil principal (lecture système et préférences). */
    fun report(context: Context) {
        runCatching {
            val app = context.applicationContext
            val am = app.getSystemService(ActivityManager::class.java) ?: return
            val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val last = prefs.getLong(KEY_LAST, 0L)
            val exits = am.getHistoricalProcessExitReasons(app.packageName, 0, MAX)
                .filter { it.timestamp > last && it.processName == app.packageName }
            if (exits.isEmpty()) return
            exits.sortedBy { it.timestamp }.forEach { IslandLog.log(describe(it)) }
            prefs.edit().putLong(KEY_LAST, exits.maxOf { it.timestamp }).apply()
        }
    }

    private fun describe(e: ApplicationExitInfo): String {
        val date = DateFormat.getDateTimeInstance().format(Date(e.timestamp))
        val detail = e.description?.takeIf { it.isNotBlank() }?.let { " — ${it.take(160)}" }.orEmpty()
        return "Arrêt précédent ($date) : ${reasonLabel(e.reason)}$detail"
    }

    /** Libellé lisible d'une raison d'arrêt (logique pure, testée). */
    fun reasonLabel(reason: Int): String = when (reason) {
        ApplicationExitInfo.REASON_LOW_MEMORY -> "manque de mémoire"
        ApplicationExitInfo.REASON_CRASH -> "plantage"
        ApplicationExitInfo.REASON_CRASH_NATIVE -> "plantage natif"
        ApplicationExitInfo.REASON_ANR -> "appli figée (ANR)"
        ApplicationExitInfo.REASON_SIGNALED -> "tué par un signal (souvent la surcouche du constructeur)"
        ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE -> "ressources excessives"
        ApplicationExitInfo.REASON_USER_REQUESTED -> "arrêt forcé ou mise à jour"
        ApplicationExitInfo.REASON_USER_STOPPED -> "arrêté par l'utilisateur"
        ApplicationExitInfo.REASON_DEPENDENCY_DIED -> "dépendance arrêtée"
        ApplicationExitInfo.REASON_PERMISSION_CHANGE -> "autorisation modifiée"
        ApplicationExitInfo.REASON_INITIALIZATION_FAILURE -> "échec d'initialisation"
        ApplicationExitInfo.REASON_FREEZER -> "gelé par le système"
        ApplicationExitInfo.REASON_PACKAGE_UPDATED -> "mise à jour de l'appli"
        ApplicationExitInfo.REASON_EXIT_SELF -> "fermeture normale"
        ApplicationExitInfo.REASON_OTHER -> "tué par le système"
        else -> "raison inconnue ($reason)"
    }
}
