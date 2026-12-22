package com.karelisio.bulle.ui.glass

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.HardwareRenderer
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RenderNode
import android.media.ImageReader
import android.os.Looper
import android.provider.Settings
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.karelisio.bulle.core.actions.GestureAction
import com.karelisio.bulle.core.settings.AppLook
import com.karelisio.bulle.core.settings.BulleSettings
import com.karelisio.bulle.core.settings.LookSettings
import com.karelisio.bulle.core.settings.SettingsRepository
import com.karelisio.bulle.island.IslandController
import com.karelisio.bulle.island.IslandGeometry
import com.karelisio.bulle.island.IslandWindow
import com.karelisio.bulle.island.ui.IslandScene
import com.karelisio.bulle.modules.focus.FocusPanel
import com.karelisio.bulle.modules.volet.VoletHost
import com.karelisio.bulle.modules.volet.VoletSettings
import com.karelisio.bulle.modules.volet.VoletZone
import com.karelisio.bulle.modules.volet.notifications.NotifCard
import com.karelisio.bulle.modules.volet.notifications.NotifDims
import com.karelisio.bulle.modules.volet.notifications.sampleNotifItem
import com.karelisio.bulle.modules.volet.qs.QuickSettingsSection
import com.karelisio.bulle.modules.volet.ui.VoletPanelContent
import com.karelisio.bulle.testing.ComposeDispatcherReset
import com.karelisio.bulle.ui.settings.StyleScreen
import com.karelisio.bulle.ui.theme.BulleTheme
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Rendu réel (Skia) du style Liquid Glass : Volet, île et écrans de l'appli. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w400dp-h800dp-night-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class GlassRenderTest {

    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private fun idle(ms: Long = 600) = shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(ms))

    @Before
    fun setUp() {
        ComposeDispatcherReset.unstick()
        Settings.Global.putFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        runBlocking { SettingsRepository.update(context) { it.copy(look = LookSettings(AppLook.GLASS)) } }
    }

    @After
    fun tearDown() {
        runBlocking { SettingsRepository.update(context) { BulleSettings() } }
    }

    private class TestHost(override val context: Context) : VoletHost {
        override var expansion by mutableFloatStateOf(2f)
        override val zone = VoletZone.QUICK_SETTINGS
        // Voile Material presque opaque : il ne doit pas assombrir le verre.
        override val settings = VoletSettings(enabled = true, scrimOpacity = 0.95f)
        override val locked = false
        override val focusKey: String? = null
        override var editingTiles = false
        override fun close() = Unit
        override fun expandFull() = Unit
        override fun collapseToHalf() = Unit
        override fun dragBy(dyPx: Float) = Unit
        override fun settle(velocityPxPerSec: Float) = Unit
        override fun send(intent: PendingIntent?, fillIn: Intent?, closeAfter: Boolean) = false
        override fun startActivity(intent: Intent) = Unit
        override fun runAction(action: GestureAction) = Unit
        override fun requestKeyboard(show: Boolean) = Unit
        override fun openSystemShade() = Unit
    }

    private fun activity() = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()

    /** Rendu matériel : un canevas logiciel n'accepte pas les shaders. */
    private fun renderHardware(view: View): Bitmap {
        val w = view.width
        val h = view.height
        val node = RenderNode("shot").apply { setPosition(0, 0, w, h) }
        view.draw(node.beginRecording(w, h))
        node.endRecording()
        ImageReader.newInstance(w, h, PixelFormat.RGBA_8888, 1).use { reader ->
            val renderer = HardwareRenderer()
            renderer.setSurface(reader.surface)
            renderer.setContentRoot(node)
            renderer.createRenderRequest().setWaitForPresent(true).syncAndDraw()
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            reader.acquireNextImage().use { image -> bmp.copyPixelsFromBuffer(image.planes[0].buffer) }
            renderer.destroy()
            return bmp
        }
    }

    /** Image de la fenêtre ; enregistrée si GLASS_SHOTS donne un dossier. */
    private fun shot(activity: ComponentActivity, name: String): Bitmap {
        val view = activity.window.decorView
        val bmp = renderHardware(view)
        System.getenv("GLASS_SHOTS")?.let { dir ->
            File(dir, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        return bmp
    }

    /** Faux écran : moitié gauche rouge, moitié droite verte. */
    private fun backdrop(w: Int, h: Int, left: Int = 0xFFD32F2F.toInt(), right: Int = 0xFF2E7D32.toInt()): GlassBackdrop {
        val b = Bitmap.createBitmap(w / 4, h / 4, Bitmap.Config.ARGB_8888)
        Canvas(b).apply {
            drawColor(left)
            drawRect(b.width / 2f, 0f, b.width.toFloat(), b.height.toFloat(), Paint().apply { color = right })
        }
        return GlassBackdrop(b, w, h, GlassCapture.veil(b))
    }

    @Test
    fun shaderCompiles() = assertTrue(GlassSupported)

    @Test
    fun voletTilesReflectTheScreen() {
        val activity = activity()
        val host = TestHost(activity)
        val state = GlassState(0.7f)
        val item = sampleNotifItem("k", "Messages", "Alice", "On se retrouve à 19 h ?", null)
        activity.setContent {
            BulleTheme(dark = true, dynamic = false) {
                CompositionLocalProvider(LocalGlass provides state) {
                    Column(Modifier.padding(12.dp)) {
                        QuickSettingsSection(host, Modifier.fillMaxWidth())
                        NotifCard(item, host, NotifDims.of(host.settings), focused = false, initiallyExpanded = false)
                    }
                }
            }
        }
        idle()
        val before = shot(activity, "volet_sans_capture")
        state.set(backdrop(before.width, before.height))
        idle()
        val after = shot(activity, "volet")
        // Dominante rouge à gauche, verte à droite : les tuiles montrent bien la capture.
        var red = 0
        var green = 0
        for (y in 100 until 700 step 7) {
            val l = after.getPixel(after.width / 4, y)
            val r = after.getPixel(after.width * 3 / 4, y)
            if ((l shr 16 and 0xFF) > (l shr 8 and 0xFF) + 15) red++
            if ((r shr 8 and 0xFF) > (r shr 16 and 0xFF) + 15) green++
        }
        assertTrue("rouge=$red vert=$green", red > 20 && green > 20)
        host.expansion = 1f
        Snapshot.sendApplyNotifications()
        idle()
        shot(activity, "volet_replie")
    }

    /** Sans flou système (MagicOS), le fond du Volet montre l'écran au lieu d'un voile presque noir. */
    @Test
    fun voletBackgroundShowsTheScreen() {
        val activity = activity()
        activity.actionBar?.hide()
        val host = TestHost(activity)
        val state = GlassState(0.7f)
        activity.setContent {
            BulleTheme(dark = true, dynamic = false) {
                CompositionLocalProvider(LocalGlass provides state) { VoletPanelContent(host, backProgress = { 0f }) }
            }
        }
        idle()
        val w = activity.window.decorView.width
        val h = activity.window.decorView.height
        state.set(backdrop(w, h))
        Snapshot.sendApplyNotifications()
        idle()
        val image = shot(activity, "volet_fond")
        val l = image.getPixel(6, h - 60)
        val r = image.getPixel(w - 6, h - 60)
        assertTrue("gauche=${Integer.toHexString(l)}", (l shr 16 and 0xFF) > 110 && (l shr 16 and 0xFF) > (l shr 8 and 0xFF) + 40)
        assertTrue("droite=${Integer.toHexString(r)}", (r shr 8 and 0xFF) > 60 && (r shr 8 and 0xFF) > (r shr 16 and 0xFF) + 20)
        // Pire cas pour la lecture : écran blanc, le voile se renforce sans redevenir noir.
        state.set(backdrop(w, h, -1, -1))
        Snapshot.sendApplyNotifications()
        idle()
        val white = shot(activity, "volet_fond_blanc").getPixel(6, h - 60) and 0xFF
        assertTrue("blanc=$white", white in 50..100)
    }

    @Test
    fun veilThickensOnlyWhenTheScreenFightsTheTheme() {
        fun veil(color: Int) = GlassCapture.veil(Bitmap.createBitmap(IntArray(64 * 128) { color }, 64, 128, Bitmap.Config.ARGB_8888))
        val black = veil(0xFF000000.toInt())
        val white = veil(-1)
        assertEquals(0.25f, black.scrim(0.25f, darkTheme = true), 0.01f)
        assertEquals(0.7f, white.scrim(0.25f, darkTheme = true), 0.01f)
        assertEquals(0.25f, white.scrim(0.25f, darkTheme = false), 0.01f)
        assertEquals(0.9f, white.scrim(0.9f, darkTheme = true), 0.01f)
    }

    @Test
    fun appScreensRender() {
        val activity = activity()
        activity.setContent { BulleTheme(dark = true, dynamic = false) { GlassApp { StyleScreen(onBack = {}) } } }
        repeat(20) {
            idle(50)
            Thread.sleep(10)
        }
        val image = shot(activity, "appli")
        // Le fond coloré de l'appli est bien dessiné (pas un écran uni).
        assertTrue((0 until image.height step 40).map { image.getPixel(4, it) }.distinct().size > 5)
    }

    @Test
    fun islandRenders() {
        val activity = activity()
        val scope = MainScope()
        val settings = runBlocking { SettingsRepository.current(activity) }
        val controller = IslandController(activity, scope, IslandWindow(activity), settings)
        controller.updateScreen {
            it.copy(geometry = IslandGeometry(centerX = 600, top = 10, width = 180, height = 90, screenWidth = 1200, density = 3f))
        }
        activity.setContent { IslandScene(controller) }
        idle()
        controller.openPanel(FocusPanel)
        idle()
        assertTrue(controller.state.value.expanded)
        shot(activity, "ile")
        scope.cancel()
    }
}
