package com.karelisio.bulle.modules.volet

import android.content.Context
import android.window.OnBackAnimationCallback
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Retour prédictif : une fois focusable, le geste doit arriver au rappel animé du volet. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class VoletBackCallbackTest {
    @Test
    fun panelBackGestureReachesAnimatedCallback() {
        val context: Context = ApplicationProvider.getApplicationContext()
        // Robolectric ne lit pas android:enableOnBackInvokedCallback du manifeste (API cachée, sdk figé à 35).
        context.applicationInfo.javaClass.getMethod("setEnableOnBackInvokedCallback", Boolean::class.javaPrimitiveType)
            .invoke(context.applicationInfo, true)
        val panel = VoletPanelWindow(context)
        assertTrue(panel.show {})
        panel.setFocusable(true) // même ordre que VoletController.ensurePanel
        val dispatcher = panel.view!!.findOnBackInvokedDispatcher()!!
        val top = dispatcher.javaClass.getMethod("getTopCallback").invoke(dispatcher)
        assertTrue("rappel actif : $top", top is OnBackAnimationCallback)
        panel.destroy()
    }
}
