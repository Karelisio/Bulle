package com.karelisio.bulle.system

import android.app.ApplicationExitInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Libellés des raisons d'arrêt notées dans le Journal. */
class ExitLogTest {
    @Test
    fun reasonLabels() {
        assertEquals("manque de mémoire", ExitLog.reasonLabel(ApplicationExitInfo.REASON_LOW_MEMORY))
        assertEquals("appli figée (ANR)", ExitLog.reasonLabel(ApplicationExitInfo.REASON_ANR))
        assertTrue(ExitLog.reasonLabel(999).contains("999"))
    }
}
