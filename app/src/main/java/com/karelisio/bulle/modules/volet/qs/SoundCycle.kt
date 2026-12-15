package com.karelisio.bulle.modules.volet.qs

/** Cycle du mode de son au toucher (logique pure ; valeurs d'AudioManager.RINGER_MODE_*). */
object SoundCycle {
    const val SILENT = 0
    const val VIBRATE = 1
    const val NORMAL = 2

    /** Sonnerie → vibreur → silencieux → sonnerie ; valeur inconnue → sonnerie. */
    fun next(mode: Int): Int = when (mode) {
        NORMAL -> VIBRATE
        VIBRATE -> SILENT
        else -> NORMAL
    }

    /** Vrai si le passage exige l'accès Ne pas déranger (entrée ou sortie du silencieux). */
    fun needsDndAccess(current: Int): Boolean = next(current) == SILENT || current == SILENT
}
