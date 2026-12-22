package com.karelisio.bulle.modules.standby

import android.app.KeyguardManager
import android.content.Intent
import android.content.IntentFilter
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import com.karelisio.bulle.core.settings.SettingsRepository
import com.karelisio.bulle.island.IslandAccessibilityService
import com.karelisio.bulle.island.IslandLog
import com.karelisio.bulle.modules.alerts.broadcasts
import com.karelisio.bulle.modules.battery.BatteryReader
import com.karelisio.bulle.modules.battery.PowerSource
import com.karelisio.bulle.modules.standby.ui.StandbyScreen
import com.karelisio.bulle.modules.standby.ui.rememberStandbyInputs
import com.karelisio.bulle.system.OemSettings
import com.karelisio.bulle.ui.theme.BulleTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Veille, activité de secours (MagicOS peut masquer le réglage d'économiseur d'écran) :
 * plein écran au-dessus de l'écran de verrouillage, écran maintenu allumé. Lancée d'elle-même
 * (branché + horizontale), elle se ferme au débranchement ou au retour à la verticale ; lancée à
 * la main (geste, tuile, test), elle reste jusqu'à Retour (sur batterie, l'écran finit par s'éteindre).
 */
class StandbyActivity : ComponentActivity() {

    private val exiting = mutableStateOf(false)
    private val leaving = mutableStateOf(false)
    /** Lancée d'elle-même (branché + horizontale) ; relu à chaque lancement ([onNewIntent]). */
    private val auto = MutableStateFlow(false)
    /** Accueil / Récents pressés : l'utilisateur quitte Veille volontairement. */
    private var userLeft = false
    private val reclaims = ArrayDeque<Long>()
    private val handler = android.os.Handler(android.os.Looper.getMainLooper())
    private val startedAt = android.os.SystemClock.elapsedRealtime()
    private val lux = MutableStateFlow<Float?>(null)
    private var sensors: SensorManager? = null

    private val light = object : SensorEventListener {
        override fun onSensorChanged(e: SensorEvent) {
            lux.value = e.values.firstOrNull()
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.attributes = window.attributes.apply {
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        }
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        auto.value = intent.getBooleanExtra(StandbyLauncher.EXTRA_AUTO, false)
        val locked = getSystemService(KeyguardManager::class.java)?.isKeyguardLocked == true
        // Vérification des autorisations MagicOS : Veille s'est bien affichée.
        if (auto.value) OemSettings.recordProof(this, OemSettings.Proof.BACKGROUND_POPUP)
        if (locked) OemSettings.recordProof(this, OemSettings.Proof.LOCKSCREEN)
        com.karelisio.bulle.system.ModuleUsage.record(this, com.karelisio.bulle.system.TrackedModule.STANDBY)
        IslandLog.log("Veille : affichée" + if (auto.value) " (automatique)" else "")

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = exit()
        })
        // Lancée d'elle-même, puis débranchée ou revenue à la verticale : l'animation de sortie démarre
        // aussitôt et Veille se referme si c'est confirmé (0,8 s) ; reposé entre-temps, elle revient.
        // Une notification, le verrouillage ou l'appli au premier plan ne la ferment jamais.
        lifecycleScope.launch {
            combine(auto, StandbyState.keep) { a, keep -> a && !keep }.distinctUntilChanged().collectLatest { leave ->
                leaving.value = leave
                if (!leave) return@collectLatest
                delay(StandbyLogic.LEAVE_CONFIRM_MS)
                IslandLog.log("Veille : fermée (débranchée ou verticale)")
                exit()
            }
        }
        // Sur batterie (lancée à la main) : l'écran n'est plus maintenu allumé au-delà d'un moment,
        // la mise en veille normale du téléphone reprend. Rebranché, il l'est de nouveau.
        lifecycleScope.launch {
            broadcasts(this@StandbyActivity, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
                .map { (BatteryReader.parse(it)?.source ?: PowerSource.NONE) != PowerSource.NONE }
                .distinctUntilChanged()
                .collectLatest { plugged ->
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    if (plugged) return@collectLatest
                    delay(StandbyLogic.BATTERY_SCREEN_ON_MS)
                    IslandLog.log("Veille : sur batterie, écran laissé libre de s'éteindre")
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
        }
        sensors = getSystemService(SensorManager::class.java)
        setContent { BulleTheme(dark = true) { Content() } }
    }

    @Composable
    private fun Content() {
        val scope = rememberCoroutineScope()
        val inputs = rememberStandbyInputs(lux)
        val s = inputs.settings
        val night = inputs.night
        val controller by IslandAccessibilityService.controller.collectAsState()
        LaunchedEffect(night) {
            window.attributes = window.attributes.apply {
                screenBrightness = if (night) 0.01f else WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            }
            IslandLog.log(if (night) "Veille : mode nuit" else "Veille : mode jour")
        }
        val islandRect = remember(controller) {
            controller?.state?.value?.geometry?.takeIf { it.width > 0 }?.let { g ->
                Rect(Offset((g.centerX - g.width / 2).toFloat(), g.top.toFloat()), Size(g.width.toFloat(), g.height.toFloat()))
            }
        }
        // Musique coupée à l'ouverture de Veille (lecteur qui se met en pause quand une activité
        // passe devant) : relancée une fois si personne n'a touché les commandes.
        val music = inputs.contents.filterIsInstance<com.karelisio.bulle.modules.music.MusicContent>().firstOrNull()
        val wasPlaying = remember(controller) { music?.playback?.isPlaying == true }
        var resumed by remember { mutableStateOf(false) }
        LaunchedEffect(music?.playback?.isPlaying) {
            val m = music ?: return@LaunchedEffect
            val now = android.os.SystemClock.elapsedRealtime()
            if (!resumed && StandbyLogic.shouldResume(wasPlaying, m.playback.isPlaying, startedAt, now, StandbyState.lastMediaTouch)) {
                resumed = true
                IslandLog.log("Veille : lecture reprise (coupée à l'ouverture par ${m.track.packageName})")
                runCatching { m.controller.transportControls.play() }
            }
        }
        val locked = getSystemService(KeyguardManager::class.java)?.isKeyguardLocked == true
        StandbyScreen(
            inputs.copy(locked = locked, islandRect = islandRect),
            exiting = exiting.value,
            onExited = { finish() },
            leaving = leaving.value,
            onClockChange = { c ->
                if (c != s.clock) scope.launch { SettingsRepository.update(this@StandbyActivity) { it.copy(standby = it.standby.copy(clock = c)) } }
            },
        )
    }

    /** Sortie : l'animation inverse (l'écran redevient l'île), puis fermeture ; directe en arrière-plan. */
    private fun exit() {
        if (exiting.value) return
        exiting.value = true
        // Les animations Compose sont suspendues hors écran : la fermeture n'arriverait jamais.
        if (!lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) finish()
    }

    override fun onResume() {
        super.onResume()
        sensors?.getDefaultSensor(Sensor.TYPE_LIGHT)?.let { sensors?.registerListener(light, it, SensorManager.SENSOR_DELAY_NORMAL) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        auto.value = intent.getBooleanExtra(StandbyLauncher.EXTRA_AUTO, false)
        userLeft = false
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        userLeft = true
    }

    override fun onStart() {
        super.onStart()
        handler.removeCallbacksAndMessages(null)
        StandbyState.setShown(SCREEN, true)
        userLeft = false
    }

    /**
     * Passée derrière une fenêtre du système (écran de verrouillage remonté par une notification
     * prioritaire, souvent en portrait) : Veille repasse devant si elle doit rester affichée.
     * Sinon elle rend la main à l'île, aux Bords, au Volet et au Halo.
     */
    override fun onStop() {
        super.onStop()
        if (isFinishing) return
        handler.postDelayed({
            val now = android.os.SystemClock.elapsedRealtime()
            while (reclaims.isNotEmpty() && now - reclaims.first() > 60_000L) reclaims.removeFirst()
            val interactive = getSystemService(android.os.PowerManager::class.java)?.isInteractive == true
            // Une autre appli ouverte (geste de l'île, Bords…) : on la laisse. L'écran de verrouillage
            // et la barre système ne comptent pas (ignorés par ForegroundApp).
            val fg = com.karelisio.bulle.island.ForegroundApp.packageName.value
            val foreign = fg != null && fg != packageName
            if (StandbyLogic.shouldReclaim(auto.value, exiting.value, userLeft, StandbyState.keep.value, interactive, reclaims.size, foreign) && !isFinishing && !isDestroyed) {
                reclaims.addLast(now)
                IslandLog.log("Veille : passée derrière le système, retour au premier plan")
                StandbyLauncher.reclaim(applicationContext)
                // Retour refusé par le système (onStart n'arrive pas) : l'île ne doit pas rester masquée.
                handler.postDelayed({ StandbyState.setShown(SCREEN, false) }, RECLAIM_GRACE_MS)
            } else {
                StandbyState.setShown(SCREEN, false)
                IslandLog.log("Veille : en arrière-plan" + if (foreign) " (derrière $fg)" else "")
            }
        }, RECLAIM_DELAY_MS)
    }

    override fun onPause() {
        sensors?.unregisterListener(light)
        super.onPause()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        StandbyState.setShown(SCREEN, false)
        IslandLog.log("Veille : fermée")
        super.onDestroy()
    }

    companion object {
        private const val SCREEN = "standby"
        private const val RECLAIM_DELAY_MS = 500L
        private const val RECLAIM_GRACE_MS = 2_000L
    }
}
