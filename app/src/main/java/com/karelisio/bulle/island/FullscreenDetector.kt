package com.karelisio.bulle.island

import android.graphics.Rect
import android.view.accessibility.AccessibilityWindowInfo

/**
 * Plein écran détecté via la liste des fenêtres : la barre d'état est une fenêtre système
 * collée en haut, de pleine largeur et peu haute. Absente = plein écran.
 * Seules la position et le type des fenêtres sont consultés, jamais leur contenu.
 * La liste est lue une seule fois par événement par l'appelant (`service.windows` est un appel IPC).
 */
object FullscreenDetector {

    /** Vrai si l'événement concerne une de nos propres fenêtres d'overlay (île, volet). */
    fun isOwnOverlay(windows: List<AccessibilityWindowInfo>?, windowId: Int): Boolean {
        if (windowId < 0 || windows == null) return false
        return windows.any { it.id == windowId && it.type == AccessibilityWindowInfo.TYPE_ACCESSIBILITY_OVERLAY }
    }

    /** null si la liste est indisponible (on garde alors l'autre signal). */
    fun statusBarVisible(windows: List<AccessibilityWindowInfo>?, screenWidth: Int, statusBarHeight: Int): Boolean? {
        if (windows.isNullOrEmpty()) return null
        val r = Rect()
        // Certaines surcouches ont une fenêtre de barre d'état plus haute que la barre elle-même.
        val maxH = (statusBarHeight * 4).coerceAtLeast(1)
        return windows.any { w ->
            w.getBoundsInScreen(r)
            w.type == AccessibilityWindowInfo.TYPE_SYSTEM && r.top <= 0 &&
                r.width() >= screenWidth * 0.8f && r.height() in 1..maxH
        }
    }
}
