package com.karelisio.bulle.core.island

import android.content.Context
import android.os.Looper
import androidx.compose.runtime.Composable
import androidx.test.core.app.ApplicationProvider
import com.karelisio.bulle.core.settings.BulleSettings
import com.karelisio.bulle.modules.focusmode.FocusState
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Activer un module ne relance pas les autres : leur contenu ne repasse pas par « vide ». */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ContentHubTest {

    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private fun idle() = repeat(5) { shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(100)) }

    private data class Fake(override val key: String, override val moduleId: String) : IslandContent() {
        override val priority = Priority.MEDIA

        @Composable
        override fun Leading() = Unit
    }

    private fun module(id: String, content: Fake, onSubscribe: () -> Unit = {}) = object : IslandModule {
        override val id = id
        override val titleRes = com.karelisio.bulle.R.string.app_name

        // Désactivé par défaut : n'interfère pas avec les autres tests qui partagent le registre.
        override val enabledByDefault = false
        override fun contents(env: ModuleEnv) = flowOf(listOf(content)).onStart { onSubscribe() }
    }

    @Test
    fun togglingOneModuleKeepsTheOthers() {
        val scope = MainScope()
        var subscriptionsA = 0
        ModuleRegistry.register(module("hub_test_a", Fake("a", "hub_test_a")) { subscriptionsA++ })
        ModuleRegistry.register(module("hub_test_b", Fake("b", "hub_test_b")))
        val settings = MutableStateFlow(BulleSettings(modules = mapOf("hub_test_a" to true, "hub_test_b" to false)))
        val hub = ContentHub(ModuleEnv(context, scope, settings), ModuleRegistry, flowOf(FocusState.Off))
        idle()
        val seen = mutableListOf<List<String>>()
        scope.launch { hub.contents.collect { list -> seen += list.map { it.key } } }
        idle()
        assertEquals(listOf("a"), hub.contents.value.map { it.key })

        settings.value = BulleSettings(modules = mapOf("hub_test_a" to true, "hub_test_b" to true))
        idle()
        assertEquals(setOf("a", "b"), hub.contents.value.map { it.key }.toSet())
        settings.value = BulleSettings(modules = mapOf("hub_test_a" to true, "hub_test_b" to false))
        idle()
        assertEquals(listOf("a"), hub.contents.value.map { it.key })

        assertEquals(1, subscriptionsA)
        assertTrue("le contenu de A ne doit jamais disparaître : $seen", seen.all { "a" in it })
        scope.cancel()
    }
}
