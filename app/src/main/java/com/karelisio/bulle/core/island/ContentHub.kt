package com.karelisio.bulle.core.island

import android.os.SystemClock
import com.karelisio.bulle.modules.focusmode.FocusLogic
import com.karelisio.bulle.modules.focusmode.FocusMode
import com.karelisio.bulle.modules.focusmode.FocusState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.flow.update

/**
 * Agrège les contenus de tous les modules activés, retire les contenus expirés
 * et ceux que l'utilisateur a balayés. Pendant le mode focus, seuls les contenus essentiels
 * sont publiés : les autres sont retenus (pas supprimés) et reviennent à la fin du focus.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ContentHub(
    env: ModuleEnv,
    registry: ModuleRegistry = ModuleRegistry,
    focus: Flow<FocusState> = FocusMode.observe(env.context),
) {

    private val dismissed = MutableStateFlow<Set<String>>(emptySet())

    // Chaque module ne suit que son propre interrupteur : (dés)activer un module, à la main ou par
    // une règle, ne relance pas les autres (sinon leurs contenus repassaient par « vide » et
    // revenaient comme nouveaux : pulsation et extension automatique à tort).
    private val raw = registry.modules.map { m ->
        env.settings.map { m.isEnabled(it) }.distinctUntilChanged().flatMapLatest { enabled ->
            if (!enabled) {
                flowOf(emptyList())
            } else {
                m.contents(env)
                    .onStart { emit(emptyList()) }
                    .catch { emit(emptyList()) }
            }
        }
    }.let { flows -> if (flows.isEmpty()) flowOf(emptyList()) else combine(flows) { lists -> lists.flatMap { it } } }
        // Un contenu balayé qui disparaît de sa source peut revenir plus tard.
        .onEach { list -> val keys = list.mapTo(HashSet()) { it.key }; dismissed.update { it intersect keys } }

    private val alive = combine(raw, dismissed) { list, d -> list.filter { it.key !in d } }
        .transformLatest { list ->
            var alive = list
            while (true) {
                val now = SystemClock.elapsedRealtime()
                alive = alive.filter { (it.expiresAt ?: Long.MAX_VALUE) > now }
                emit(alive)
                val next = alive.mapNotNull { it.expiresAt }.minOrNull() ?: break
                delay((next - now).coerceAtLeast(1))
            }
        }

    /** État du mode focus vu par l'île (indicateur, diagnostic). */
    private val focusState: StateFlow<FocusState> = focus.stateIn(env.scope, SharingStarted.Eagerly, FocusState.Off)

    val contents: StateFlow<List<IslandContent>> = combine(alive, focusState, FocusLogic::visible)
        .distinctUntilChanged()
        .stateIn(env.scope, SharingStarted.Eagerly, emptyList())

    fun dismiss(key: String) = dismissed.update { it + key }
}
