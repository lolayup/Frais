package com.khaled.frais.services

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.khaled.frais.features.notifications.HNotificationHub
import com.khaled.frais.utils.HMedia

class FraisNotificationListener : NotificationListenerService() {
    override fun onListenerConnected() {
        super.onListenerConnected()
        HMedia.ensureListening()
        HMedia.findActiveSession()
        HNotificationHub.setListener(this)
        HNotificationHub.updateNotifications(activeNotifications)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        HMedia.findActiveSession()
        HNotificationHub.setListener(this)
        HNotificationHub.updateNotifications(activeNotifications)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        super.onNotificationRemoved(sbn)
        HMedia.findActiveSession()
        HNotificationHub.setListener(this)
        HNotificationHub.updateNotifications(activeNotifications)
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        HMedia.findActiveSession()
        HNotificationHub.setListener(null)
        HNotificationHub.clear()
    }
}
