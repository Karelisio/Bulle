package com.karelisio.bulle.notifications

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.karelisio.bulle.system.Reliability

/** Écoute les notifications (et donne accès aux sessions média). */
class BulleNotificationListener : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        NotificationRepository.listener = this
        NotifLocalHide.init(this)
        val all = runCatching { activeNotifications?.toList() }.getOrNull().orEmpty()
        NotificationRepository.onConnected(all, packageName)
        Reliability.ensureRunning(this)
    }

    override fun onListenerDisconnected() {
        NotificationRepository.listener = null
        NotificationRepository.onDisconnected()
        super.onListenerDisconnected()
        // Délié par le système ou la surcouche (MagicOS) alors que l'accès est toujours accordé :
        // on redemande la liaison tout de suite au lieu d'attendre la surveillance (15 min).
        if (NotificationRepository.isAccessGranted(this)) {
            runCatching { requestRebind(NotificationRepository.component(this)) }
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null || sbn.packageName == packageName) return
        NotificationRepository.onPosted(sbn)
    }

    override fun onNotificationRankingUpdate(rankingMap: RankingMap?) {
        NotificationRepository.onRankingUpdate()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?, rankingMap: RankingMap?, reason: Int) {
        if (sbn == null || sbn.packageName == packageName) return
        NotificationRepository.onRemoved(sbn, reason)
    }
}
