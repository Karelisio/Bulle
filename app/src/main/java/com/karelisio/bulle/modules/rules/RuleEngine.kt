package com.karelisio.bulle.modules.rules

import android.content.Context
import android.os.SystemClock
import com.karelisio.bulle.core.actions.GestureAction
import com.karelisio.bulle.island.ForegroundApp
import com.karelisio.bulle.modules.focusmode.FocusMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Moteur de règles : observe l'environnement ([RuleWorldSources]), publie les effets des règles
 * actives et lance les actions au moment où une règle s'active. L'action « Mode focus » est
 * transmise directement à [FocusMode]. Sans règle activée, aucune source n'est écoutée.
 */
class RuleEngine(
    context: Context,
    private val scope: CoroutineScope,
    private val rules: StateFlow<List<Rule>>,
    private val onEffects: (RuleEffects) -> Unit,
    private val onRun: (GestureAction) -> Unit,
) {
    private val sources = RuleWorldSources(context, scope, rules)
    private var job: Job? = null
    private var activeIds = emptySet<String>()

    fun start() {
        if (job != null) return
        val startedAt = SystemClock.elapsedRealtime()
        job = scope.launch {
            rules.map { r -> r.any { it.enabled } }.distinctUntilChanged().collectLatest { any ->
                if (any) {
                    sources.start()
                    // Le Wi-Fi ou la position arrivent un instant après : sans attendre, une règle « pas
                    // en Wi-Fi » qu'on vient de créer se déclencherait à tort.
                    if (!settling(startedAt)) delay(SOURCES_READY_MS)
                    evaluate(startedAt)
                } else {
                    sources.stop()
                    activeIds = emptySet()
                    onEffects(RuleEffects())
                    FocusMode.setRuleRequest(false)
                }
            }
        }
    }

    private fun settling(startedAt: Long) = RuleLogic.isStartupSettling(SystemClock.elapsedRealtime() - startedAt)

    private suspend fun evaluate(startedAt: Long) {
        combine(rules, sources.world, ForegroundApp.packageName) { r, w, fg -> r to w.copy(foregroundPackage = fg) }
            .collect { (r, w) ->
                val effects = RuleLogic.effects(r, w)
                onEffects(effects)
                FocusMode.setRuleRequest(effects.focus)
                // Front montant : lancer les actions des règles qui viennent de s'activer.
                val (nowActive, runs) = RuleLogic.risingRuns(r, activeIds, w)
                // Au démarrage (service relié, mise à jour de l'appli) les règles déjà vraies ne
                // sont pas des fronts montants : on relève leur état sans rejouer leurs actions,
                // le temps que les sources (Wi-Fi, casque, lieu…) donnent leur vrai état.
                if (settling(startedAt)) {
                    if (runs.isNotEmpty()) com.karelisio.bulle.island.IslandLog.log("Règles : ${runs.size} action(s) ignorée(s) au démarrage")
                } else {
                    runs.forEach(onRun)
                }
                activeIds = nowActive
            }
    }

    fun stop() {
        job?.cancel()
        job = null
        sources.stop()
        FocusMode.setRuleRequest(false)
    }

    private companion object {
        const val SOURCES_READY_MS = 500L
    }
}
