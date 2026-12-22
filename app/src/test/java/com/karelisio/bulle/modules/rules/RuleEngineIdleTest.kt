package com.karelisio.bulle.modules.rules

import android.app.Application
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.concurrent.TimeUnit

/** Les sources des règles (écouteurs système) ne tournent que s'il y a une règle activée. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RuleEngineIdleTest {

    private val app get() = ApplicationProvider.getApplicationContext<Application>()
    private fun advance(ms: Long) = shadowOf(Looper.getMainLooper()).idleFor(ms, TimeUnit.MILLISECONDS)

    @Test
    fun sourcesFollowEnabledRules() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val rules = MutableStateFlow(emptyList<Rule>())
        var effects = RuleEffects(visibility = true)
        val engine = RuleEngine(app, scope, rules, onEffects = { effects = it }, onRun = {})
        val before = shadowOf(app).registeredReceivers.size
        engine.start()
        advance(5_000)
        assertEquals(before, shadowOf(app).registeredReceivers.size)
        assertEquals(RuleEffects(), effects)

        val always = Rule(
            conditions = listOf(RuleCondition(RuleTrigger.DaysOfWeek(setOf(1, 2, 3, 4, 5, 6, 7)))),
            actions = listOf(RuleAction.HideIsland),
        )
        rules.value = listOf(always)
        advance(1_000)
        assertTrue(shadowOf(app).registeredReceivers.size > before)
        assertEquals(false, effects.visibility)

        rules.value = listOf(always.copy(enabled = false))
        advance(1_000)
        assertEquals(before, shadowOf(app).registeredReceivers.size)
        assertEquals(RuleEffects(), effects)
        engine.stop()
        scope.cancel()
    }
}
