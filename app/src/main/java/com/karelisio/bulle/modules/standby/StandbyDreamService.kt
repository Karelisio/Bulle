package com.karelisio.bulle.modules.standby

import android.service.dreams.DreamService
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import com.karelisio.bulle.island.IslandLog
import com.karelisio.bulle.island.overlay.OverlayOwner
import com.karelisio.bulle.modules.standby.ui.StandbyScreen
import com.karelisio.bulle.modules.standby.ui.rememberStandbyInputs
import com.karelisio.bulle.ui.theme.BulleTheme

/**
 * Veille comme économiseur d'écran Android (Paramètres › Affichage › Économiseur d'écran,
 * quand le système le propose). Même écran que l'activité de secours ; le cycle de vie Compose
 * est celui des overlays de l'île ([OverlayOwner]).
 */
class StandbyDreamService : DreamService() {

    private val owner = OverlayOwner()

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        isInteractive = true
        isFullscreen = true
        isScreenBright = true
        owner.onCreate()
        val view = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setContent {
                BulleTheme(dark = true) {
                    StandbyScreen(rememberStandbyInputs(), exiting = false, onExited = {})
                }
            }
        }
        owner.attachTo(view)
        setContentView(view)
        owner.onResume()
    }

    override fun onDreamingStarted() {
        super.onDreamingStarted()
        StandbyState.setDreaming(true)
        com.karelisio.bulle.system.ModuleUsage.record(this, com.karelisio.bulle.system.TrackedModule.STANDBY)
        StandbyState.setShown(SCREEN, true)
        IslandLog.log("Veille : économiseur d'écran")
    }

    override fun onDreamingStopped() {
        StandbyState.setDreaming(false)
        StandbyState.setShown(SCREEN, false)
        // Économiseur interrompu (notification qui réveille l'écran…) alors que le téléphone est
        // toujours branché à l'horizontale et verrouillé : l'activité Veille reprend le relais.
        val app = applicationContext
        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
            val locked = app.getSystemService(android.app.KeyguardManager::class.java)?.isKeyguardLocked == true
            if (locked && StandbyState.keep.value && StandbyState.conditions.value && !StandbyState.active.value) {
                IslandLog.log("Veille : économiseur interrompu, reprise par l'activité")
                StandbyLauncher.launchAuto(app)
            }
        }, 1_200L)
        super.onDreamingStopped()
    }

    override fun onDetachedFromWindow() {
        owner.onDestroy()
        super.onDetachedFromWindow()
    }

    private companion object {
        const val SCREEN = "standby-dream"
    }
}
