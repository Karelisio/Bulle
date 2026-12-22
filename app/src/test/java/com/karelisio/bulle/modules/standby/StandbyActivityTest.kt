package com.karelisio.bulle.modules.standby

import android.app.Application
import android.content.Intent
import android.os.Looper
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import com.karelisio.bulle.island.IslandOcclusion
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.concurrent.TimeUnit

/** Veille ne coupe l'île, les Bords et le Halo que tant qu'elle est à l'écran. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class StandbyActivityTest {

    private val app get() = ApplicationProvider.getApplicationContext<Application>()

    @Before
    fun noAnimations() {
        Settings.Global.putFloat(app.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
    }

    @After
    fun reset() {
        StandbyState.setShown("standby", false)
        StandbyState.setShown("autre", false)
        StandbyState.setKeep(true)
    }

    private fun advance(ms: Long) = shadowOf(Looper.getMainLooper()).idleFor(ms, TimeUnit.MILLISECONDS)

    private fun launch(auto: Boolean) =
        Robolectric.buildActivity(StandbyActivity::class.java, Intent().putExtra(StandbyLauncher.EXTRA_AUTO, auto))
            .create().start().resume()

    @Test
    fun leavingWithHomeGivesTheIslandBack() {
        val a = launch(auto = true)
        assertTrue(StandbyState.active.value)
        assertTrue("standby" in IslandOcclusion.active.value)
        a.userLeaving().pause().stop()
        advance(1_000)
        assertFalse(StandbyState.active.value)
        assertFalse("standby" in IslandOcclusion.active.value)
        // Revenue à l'écran : de nouveau prioritaire.
        a.restart().start().resume()
        assertTrue(StandbyState.active.value)
        a.pause().stop().destroy()
        assertFalse(StandbyState.active.value)
    }

    @Test
    fun unpluggedInBackgroundCloses() {
        val a = launch(auto = true)
        a.userLeaving().pause().stop()
        StandbyState.setKeep(false)
        advance(2_000)
        assertTrue(a.get().isFinishing)
    }

    @Test
    fun oneScreenCanTakeOverFromAnother() {
        StandbyState.setShown("standby", true)
        StandbyState.setShown("autre", true)
        StandbyState.setShown("standby", false)
        assertTrue(StandbyState.active.value)
        assertFalse("standby" in IslandOcclusion.active.value)
        assertTrue("autre" in IslandOcclusion.active.value)
        StandbyState.setShown("autre", false)
        assertFalse(StandbyState.active.value)
    }
}
