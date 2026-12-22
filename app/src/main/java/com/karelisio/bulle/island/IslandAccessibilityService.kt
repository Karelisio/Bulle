package com.karelisio.bulle.island

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.hardware.display.DisplayManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityWindowInfo
import com.karelisio.bulle.core.settings.BulleSettings
import com.karelisio.bulle.core.settings.SettingsRepository
import com.karelisio.bulle.island.ui.IslandScene
import com.karelisio.bulle.modules.volet.VoletController
import com.karelisio.bulle.system.Reliability
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.plus
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Cœur de Bulle : affiche l'île dans un overlay d'accessibilité
 * et observe l'appli au premier plan (nom de paquet uniquement).
 */
class IslandAccessibilityService : AccessibilityService() {

    // Une portée par connexion : annulée à chaque déconnexion (onUnbind), recréée à la reconnexion.
    private var scope = newScope()
    /** Vrai entre onServiceConnected et teardown (l'île elle-même est créée après lecture des réglages). */
    private var connected = false
    private var window: IslandWindow? = null
    private var controller: IslandController? = null
    private var volet: com.karelisio.bulle.modules.volet.VoletController? = null
    /** Modules hors île (Halo, Bords, Veille) démarrés pour cette connexion. */
    private val addons = mutableListOf<AutoCloseable>()
    private val screenTick = MutableStateFlow(0)
    /** Sens, définition et encoche lors du dernier [screenTick] venu de l'écran. */
    private var displayShape: List<Any?>? = null
    private var windowListWorks = false
    private var fullscreenJob: kotlinx.coroutines.Job? = null
    private val fullscreenFlaps = FlapGuard(FLAP_LIMIT, FLAP_WINDOW_MS)
    /** Détection en pause après une oscillation (voir [setStatusBarVisible]). */
    private var fullscreenUnstable = false
    /** Dimensions d'écran pour la détection du plein écran, rafraîchies à chaque [screenTick] par le collecteur de géométrie. */
    private var screenInfo: ScreenInfo? = null

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = Unit
        override fun onDisplayRemoved(displayId: Int) = Unit
        override fun onDisplayChanged(displayId: Int) {
            if (displayId != android.view.Display.DEFAULT_DISPLAY) return
            syncScreenActive()
            // Appelé aussi pour la luminosité ou la fréquence d'affichage : seuls le sens, la
            // définition et l'encoche changent la géométrie.
            val d = getSystemService(DisplayManager::class.java).getDisplay(displayId) ?: return
            val shape = listOf(d.rotation, d.mode.physicalWidth, d.mode.physicalHeight, d.cutout)
            if (shape == displayShape) return
            displayShape = shape
            screenTick.value++
        }
    }

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            // Mise en veille : Deck, panneaux et bulles dépliées se referment.
            if (intent.action == Intent.ACTION_SCREEN_OFF) controller?.let { it.closePanel(); it.collapse() }
            // Launcher ou clavier changés depuis le démarrage du service : relus à chaque allumage.
            if (intent.action == Intent.ACTION_SCREEN_ON) {
                HomeApp.refresh(context)
                ForegroundApp.refreshInputMethods(context)
            }
            syncScreenActive()
            refreshLock()
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        // Reconnexion sans déconnexion préalable : on libère d'abord l'ancienne île
        // (sinon fenêtre orpheline, receiver et coroutines en double).
        teardown()
        if (!scope.isActive) scope = newScope()
        connected = true
        IslandLog.log("Service connecté")
        fullscreenFlaps.clear()
        fullscreenUnstable = false
        displayShape = null
        windowListWorks = false
        screenInfo = null
        _running.value = true
        Reliability.ensureRunning(this)
        syncScreenActive()
        getSystemService(DisplayManager::class.java).registerDisplayListener(displayListener, null)
        registerReceiver(
            screenReceiver,
            IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_USER_PRESENT)
            },
        )

        // L'île n'est créée qu'une fois les réglages lus : sinon elle démarre un instant avec les
        // valeurs par défaut (île affichée, modules par défaut lancés) contre l'avis de l'utilisateur.
        scope.launch {
            val initial = runCatching { SettingsRepository.current(this@IslandAccessibilityService) }
                .getOrElse { BulleSettings() }
            if (connected) start(initial)
        }
    }

    private fun start(initial: BulleSettings) {
        val w = IslandWindow(this).also { window = it }
        val c = IslandController(this, scope, w, initial).also { controller = it }
        _controller.value = c
        w.onOutsideTouch = c::onOutsideTouch
        w.onBack = c::onBack
        // Signal de secours (insets) seulement si la liste des fenêtres est indisponible.
        w.onStatusBarVisibility = { visible -> if (!windowListWorks) c.updateScreen { it.copy(statusBarVisible = visible) } }

        // Géométrie : recalculée à chaque rotation / changement d'écran / réglage fin.
        scope.launch {
            combine(
                c.settings.map { Triple(it.position, it.style.size, it.visibility.landscapeTouchMarginDp) }.distinctUntilChanged(),
                screenTick,
            ) { p, _ -> p }
                .collect { (tweak, size, margin) ->
                    val info = CutoutLocator.screenInfo(this@IslandAccessibilityService).also { screenInfo = it }
                    val g = CutoutLocator.geometry(info, tweak, size, margin)
                    c.updateScreen { it.copy(geometry = g, landscape = info.width > info.height) }
                }
        }
        refreshLock()
        ForegroundApp.refreshInputMethods(this)
        HomeApp.refresh(this)
        if (!w.show { IslandScene(c) }) {
            // Fenêtre refusée (système occupé juste après la liaison) : quelques nouveaux essais.
            scope.launch {
                repeat(SHOW_RETRIES) { attempt ->
                    delay(SHOW_RETRY_MS * (attempt + 1))
                    if (window !== w || w.isShown) return@launch
                    IslandLog.log("Île : nouvel essai d'affichage (${attempt + 1})")
                    if (w.show { IslandScene(c) }) return@launch
                }
                IslandLog.log("Île : fenêtre refusée par le système")
            }
        }
        // Volet : créé après l'île ; ne pose aucune fenêtre tant qu'il est désactivé.
        volet = VoletController(this, scope, c).also { it.start(); VoletController.register(it) }
        // Historique des notifications (si activé dans les réglages du Volet).
        com.karelisio.bulle.modules.volet.history.NotificationHistory.start(this, scope, c.storedSettings.map { it.volet })
        // Modules hors île (Halo, Bords, Veille) : mêmes overlays, même service, aucun service en plus.
        val env = AddonEnv(this, scope, c)
        IslandAddons.all.forEach { addon ->
            runCatching { addons += addon.start(env) }
                .onFailure { IslandLog.log("Module ${addon.id} : démarrage impossible (${it.javaClass.simpleName})") }
        }
    }

    /**
     * Plein écran : présence de la fenêtre de barre d'état dans la liste des fenêtres.
     * Hystérésis : affichage immédiat, masquage seulement si la barre reste absente sur deux
     * contrôles espacés. Garde-fou : si la détection oscille, elle est mise en pause quelques
     * minutes (l'île reste affichée plutôt que de scintiller), puis reprend.
     */
    private fun refreshFullscreen(windows: List<AccessibilityWindowInfo>? = null) {
        val c = controller ?: return
        if (fullscreenUnstable) return
        // Dialogue système ouvert par Bulle (sélecteur de sortie audio) : il masque la barre d'état
        // sans être du plein écran. Ni masquage de l'île ni bascule comptée pendant ce temps.
        if (android.os.SystemClock.uptimeMillis() < fullscreenIgnoredUntil) {
            fullscreenJob?.cancel()
            fullscreenJob = null
            return
        }
        val visible = detectStatusBar(windows ?: readWindows()) ?: return
        if (visible) windowListWorks = true
        // Tant que la barre d'état n'a jamais été repérée, le signal n'est pas fiable sur cet appareil.
        if (!windowListWorks) return
        if (visible) {
            fullscreenJob?.cancel()
            fullscreenJob = null
            setStatusBarVisible(c, true)
        } else if (fullscreenJob?.isActive != true && c.screenEnv.value.statusBarVisible) {
            // Anti-rebond : pendant les transitions, la barre peut manquer un instant.
            fullscreenJob = scope.launch {
                delay(600)
                if (detectStatusBar(readWindows()) != false) return@launch
                delay(600)
                if (detectStatusBar(readWindows()) == false) setStatusBarVisible(c, false)
            }
        }
    }

    private fun setStatusBarVisible(c: IslandController, visible: Boolean) {
        if (c.screenEnv.value.statusBarVisible == visible) return
        if (fullscreenFlaps.isFlapping(android.os.SystemClock.uptimeMillis())) {
            fullscreenUnstable = true
            IslandLog.log("Plein écran : détection instable ($FLAP_LIMIT bascules en 1 min), en pause ${FLAP_PAUSE_MS / 60_000} min")
            c.updateScreen { it.copy(statusBarVisible = true) }
            scope.launch {
                delay(FLAP_PAUSE_MS)
                fullscreenUnstable = false
                fullscreenFlaps.clear()
                IslandLog.log("Plein écran : détection reprise")
                refreshFullscreen()
            }
            return
        }
        IslandLog.log(if (visible) "Barre d'état visible" else "Plein écran détecté")
        c.updateScreen { it.copy(statusBarVisible = visible) }
    }

    private fun detectStatusBar(windows: List<AccessibilityWindowInfo>?): Boolean? {
        val info = screenInfo ?: CutoutLocator.screenInfo(this).also { screenInfo = it }
        return FullscreenDetector.statusBarVisible(windows, info.width, info.statusBarHeight)
    }

    /** Liste des fenêtres (appel IPC) : lue une fois par événement, null si indisponible. */
    private fun readWindows(): List<AccessibilityWindowInfo>? = runCatching { windows }.getOrNull()

    private fun refreshLock() {
        val locked = getSystemService(KeyguardManager::class.java).isKeyguardLocked
        controller?.updateScreen { it.copy(locked = locked) }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        screenTick.value++
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        when (event?.eventType) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> {
                ForegroundApp.onWindowChanged(event.packageName?.toString())
                refreshLock()
                refreshFullscreen()
            }
            // Les changements de nos propres fenêtres (animations de l'île, volet) ne disent rien
            // de la barre d'état : les ignorer évite une boucle masquage ↔ affichage.
            AccessibilityEvent.TYPE_WINDOWS_CHANGED -> {
                // Rien à faire sans île ou détection coupée : pas d'appel IPC pour rien.
                if (controller == null || fullscreenUnstable) return
                val windows = if (event.windowId >= 0) readWindows() else null
                if (!FullscreenDetector.isOwnOverlay(windows, event.windowId)) refreshFullscreen(windows)
            }
        }
    }

    override fun onInterrupt() = Unit

    /** Touches volume : déléguées au module « Volume sur l'île » (false = touche laissée au système). */
    override fun onKeyEvent(event: android.view.KeyEvent): Boolean =
        com.karelisio.bulle.modules.volume.VolumeKeys.onKeyEvent(this, event)

    override fun onUnbind(intent: Intent?): Boolean {
        teardown()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        teardown()
        scope.cancel()
        super.onDestroy()
    }

    private fun teardown() {
        if (!connected) return
        connected = false
        IslandLog.log("Service arrêté")
        // Ne touche à l'état global que s'il décrit encore cette instance du service.
        if (_controller.value === controller) {
            _running.value = false
            _controller.value = null
        }
        fullscreenJob?.cancel()
        fullscreenJob = null
        runCatching { getSystemService(DisplayManager::class.java).unregisterDisplayListener(displayListener) }
        runCatching { unregisterReceiver(screenReceiver) }
        com.karelisio.bulle.island.overlay.OverlayWindow.setScreenActive(true)
        addons.asReversed().forEach { runCatching { it.close() } }
        addons.clear()
        if (VoletController.current.value === volet) VoletController.register(null)
        volet?.destroy()
        volet = null
        controller?.release()
        window?.destroy()
        window = null
        controller = null
        // Arrête modules, règles et historique liés à cette connexion (sinon ils tournent
        // jusqu'à onDestroy, ou en double après une reconnexion).
        scope.cancel()
    }

    /** Écran allumé (ou en cours d'allumage) : les overlays tournent ; éteint ou AOD : en pause. */
    private fun syncScreenActive() {
        val display = getSystemService(DisplayManager::class.java).getDisplay(android.view.Display.DEFAULT_DISPLAY)
        val state = display?.state ?: android.view.Display.STATE_ON
        val active = state == android.view.Display.STATE_ON || state == android.view.Display.STATE_VR ||
            state == android.view.Display.STATE_UNKNOWN
        com.karelisio.bulle.island.overlay.OverlayWindow.setScreenActive(active)
    }

    /**
     * Portée de la connexion. Une exception non gérée d'un module est consignée dans le Journal
     * au lieu de faire tomber tout le processus (île, Volet, listener de notifications).
     */
    private fun newScope(): CoroutineScope = MainScope() + CoroutineExceptionHandler { _, e ->
        IslandLog.log("Erreur non gérée : ${e.stackTraceToString().lineSequence().take(8).joinToString("\n")}")
        if (com.karelisio.bulle.BuildConfig.DEBUG) android.util.Log.e("Bulle", "Erreur non gérée", e)
    }

    companion object {
        private const val SHOW_RETRIES = 3

        @Volatile
        private var fullscreenIgnoredUntil = 0L

        /** Ignore la détection du plein écran pendant [ms] (dialogue système ouvert par Bulle). */
        fun ignoreFullscreenFor(ms: Long) {
            fullscreenIgnoredUntil = android.os.SystemClock.uptimeMillis() + ms
        }
        private const val SHOW_RETRY_MS = 1_000L

        /** Au-delà d'un usage normal (galerie, vidéos) ; une vraie oscillation bascule toutes les 1 à 2 s. */
        private const val FLAP_LIMIT = 12
        private const val FLAP_WINDOW_MS = 60_000L
        private const val FLAP_PAUSE_MS = 2 * 60_000L

        private val _running = MutableStateFlow(false)
        /** Vrai tant que le système fait réellement tourner le service. */
        val running: StateFlow<Boolean> = _running.asStateFlow()

        private val _controller = MutableStateFlow<IslandController?>(null)
        /** Contrôleur de l'île en cours (null si le service ne tourne pas). */
        val controller: StateFlow<IslandController?> = _controller.asStateFlow()
    }
}
