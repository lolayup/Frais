package com.khaled.frais.features.lockscreen

import android.app.Notification
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

data class LockscreenNotificationItem(
    val id: String,
    val packageName: String,
    val title: String,
    val text: String,
    val postTime: Long,
)

object HNotifications {
    private val _notifications = MutableStateFlow<List<LockscreenNotificationItem>>(emptyList())
    val notifications = _notifications.asStateFlow()

    fun updateNotifications(sbns: Array<StatusBarNotification>?) {
        if (sbns == null) {
            _notifications.value = emptyList()
            return
        }

        val items = sbns.mapNotNull { sbn ->
            val notification = sbn.notification ?: return@mapNotNull null
            val extras = notification.extras ?: return@mapNotNull null

            if (sbn.isOngoing || ((notification.flags and Notification.FLAG_ONGOING_EVENT) != 0)) {
                return@mapNotNull null
            }

            val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
            val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()

            if (title.isNullOrEmpty() && text.isNullOrEmpty()) return@mapNotNull null

            LockscreenNotificationItem(
                id = sbn.key ?: "${sbn.packageName}_${sbn.id}",
                packageName = sbn.packageName,
                title = title ?: "Notification",
                text = text ?: "",
                postTime = sbn.postTime,
            )
        }.distinctBy { it.id }.take(5)

        _notifications.value = items
    }

    fun clear() {
        _notifications.value = emptyList()
    }
}
