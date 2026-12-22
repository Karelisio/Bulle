package com.karelisio.bulle.ui.components

import android.content.Context
import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.runtime.Composable
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.karelisio.bulle.core.a11y.SystemAccessibility
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos

/** Pause entre deux images : ~30 images/s au lieu de 60 à 120, l'écran LTPO peut ralentir. */
private const val SLOW_FRAME_PAUSE_MS = 25L

/**
 * Animations décoratives à figer : « Supprimer les animations » ou économie d'énergie, suivis en direct.
 * Pour ce qui tourne en continu dans l'île compacte ; ailleurs, [rememberReduceMotion] suffit.
 */
@Composable
fun rememberCalm(): Boolean {
    val context: Context = LocalContext.current
    val saver by remember(context) { SystemAccessibility.powerSaveState(context) }.collectAsState()
    return rememberReduceMotion() || saver
}

/** Appelle [onFrame] (secondes écoulées) à ~30 images/s, sans fin ; suspendu écran éteint comme toute animation. */
suspend fun slowFrames(onFrame: (dt: Float) -> Unit) {
    var last = withInfiniteAnimationFrameNanos { it }
    while (true) {
        delay(SLOW_FRAME_PAUSE_MS)
        withInfiniteAnimationFrameNanos { now ->
            onFrame((now - last) / 1e9f)
            last = now
        }
    }
}

/**
 * Phase 0 → 1 qui recommence toutes les [periodMs], à cadence réduite. Figée à [still] si [enabled]
 * est faux ou selon [rememberCalm]. À lire au dessin.
 */
@Composable
fun rememberSlowPhase(periodMs: Int, enabled: Boolean = true, still: Float = 0f): FloatState {
    val run = enabled && !rememberCalm()
    val phase = remember { mutableFloatStateOf(still) }
    LaunchedEffect(run, periodMs, still) {
        if (!run) {
            phase.floatValue = still
        } else {
            slowFrames { dt -> phase.floatValue = (phase.floatValue + dt * 1000f / periodMs) % 1f }
        }
    }
    return phase
}

/** Aller-retour doux 0 → 1 → 0 sur une phase 0 → 1. */
fun wave(phase: Float): Float = 0.5f - 0.5f * cos(2 * PI.toFloat() * phase)
