package com.karelisio.bulle.system

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import com.karelisio.bulle.R
import com.karelisio.bulle.island.IslandLog
import com.karelisio.bulle.ui.MainActivity

/**
 * Service au premier plan très léger : sa seule raison d'être est de rendre
 * le processus moins « tuable » (MagicOS en particulier). Notification discrète.
 */
class KeepAliveService : Service() {

    override fun onCreate() {
        super.onCreate()
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, getString(R.string.keepalive_channel), NotificationManager.IMPORTANCE_MIN).apply {
                description = getString(R.string.keepalive_channel_desc)
                setShowBadge(false)
            },
        )
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_bulle)
            .setContentTitle(getString(R.string.keepalive_title))
            .setContentText(getString(R.string.keepalive_text))
            .setContentIntent(open)
            .setOngoing(true)
            .setShowWhen(false)
            .setCategory(Notification.CATEGORY_SERVICE)
            .setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_DEFERRED)
            .build()
        try {
            if (Build.VERSION.SDK_INT >= 34) {
                startForeground(ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            } else {
                startForeground(ID, notification)
            }
            running = true
        } catch (e: Exception) {
            Log.w(TAG, "startForeground refusé", e)
            IslandLog.log("Service de maintien refusé par le système (${e.javaClass.simpleName})")
            stopSelf()
        }
    }

    override fun onDestroy() {
        running = false
        super.onDestroy()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val TAG = "KeepAlive"
        private const val CHANNEL = "keepalive"
        private const val ID = 1

        /** Déjà au premier plan : inutile d'engager une nouvelle promesse startForeground (plantage si refusée). */
        @Volatile
        private var running = false

        fun start(context: Context) {
            if (running) return
            try {
                context.startForegroundService(Intent(context, KeepAliveService::class.java))
            } catch (e: Exception) {
                // ForegroundServiceStartNotAllowedException depuis l'arrière-plan : la surveillance réessaiera.
                Log.w(TAG, "Démarrage impossible pour l'instant", e)
            }
        }
    }
}
