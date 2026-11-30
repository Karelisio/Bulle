package com.karelisio.bulle

import android.app.Application
import androidx.work.Configuration
import com.karelisio.bulle.core.backup.BackupScheduler
import com.karelisio.bulle.modules.Modules
import com.karelisio.bulle.system.Reliability

class BulleApp : Application(), Configuration.Provider {

    // WorkManager initialisé à la demande (initialiseur App Startup retiré du manifeste).
    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().build()

    override fun onCreate() {
        super.onCreate()
        com.karelisio.bulle.system.CrashLog.install(this)
        com.karelisio.bulle.island.IslandLog.attach(this)
        Modules.registerAll()
        Reliability.scheduleWatchdog(this)
        BackupScheduler.schedule(this)
        // Pourquoi le processus s'est-il arrêté la dernière fois ? (hors fil principal)
        Thread({ com.karelisio.bulle.system.ExitLog.report(this) }, "bulle-exitlog").start()
        if (BuildConfig.DEBUG) enableStrictMode()
    }

    /** Debug seulement : signale E/S et réseau sur le fil principal, objets non fermés. */
    private fun enableStrictMode() {
        android.os.StrictMode.setThreadPolicy(
            android.os.StrictMode.ThreadPolicy.Builder().detectDiskReads().detectDiskWrites().detectNetwork().penaltyLog().build(),
        )
        android.os.StrictMode.setVmPolicy(
            android.os.StrictMode.VmPolicy.Builder().detectLeakedClosableObjects().detectLeakedRegistrationObjects()
                .detectActivityLeaks().penaltyLog().build(),
        )
    }
}
