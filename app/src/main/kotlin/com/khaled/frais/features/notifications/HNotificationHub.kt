package com.khaled.frais.features.notifications

import android.app.Notification
import android.app.RemoteInput
import android.content.Context
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.khaled.frais.FraisApp.Companion.app
import com.khaled.frais.utils.HPackages
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.lang.ref.WeakReference

object HNotificationHub {
    private val _notifications = MutableStateFlow<List<CapturedNotificationItem>>(emptyList())
    val notifications = _notifications.asStateFlow()

    private var listenerRef: WeakReference<NotificationListenerService>? = null

    fun setListener(listener: NotificationListenerService?) {
        listenerRef = listener?.let { WeakReference(it) }
    }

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

            if (sbn.packageName == app.packageName) return@mapNotNull null

            // Exclude media playback/music player notifications from the Notifications widget
            if (MediaNotificationFilter.isMediaNotification(sbn)) {
                return@mapNotNull null
            }

            val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
            val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()

            if (title.isNullOrEmpty() && text.isNullOrEmpty()) return@mapNotNull null

            val actions = notification.actions ?: emptyArray()
            var replyAction: Notification.Action? = null
            var remoteInput: RemoteInput? = null

            for (act in actions) {
                val inputs = act.remoteInputs ?: continue
                for (input in inputs) {
                    if (input.allowFreeFormInput) {
                        replyAction = act
                        remoteInput = input
                        break
                    }
                }
                if (replyAction != null) break
            }

            val appInfo = HPackages.getApplicationInfoOrNull(sbn.packageName)
            val appName = appInfo?.loadLabel(app.packageManager)?.toString() ?: sbn.packageName

            CapturedNotificationItem(
                key = sbn.key ?: "${sbn.packageName}_${sbn.id}",
                packageName = sbn.packageName,
                appName = appName,
                title = title ?: appName,
                text = text ?: "",
                postTime = sbn.postTime,
                replyAction = replyAction,
                remoteInput = remoteInput,
                sbn = sbn,
            )
        }.distinctBy { it.key }.take(8)

        _notifications.value = items
    }

    fun dismissNotification(key: String) {
        runCatching {
            listenerRef?.get()?.cancelNotification(key)
        }
        _notifications.value = _notifications.value.filter { it.key != key }
    }

    fun sendReply(item: CapturedNotificationItem, replyText: String, context: Context): Boolean {
        val action = item.replyAction ?: return false
        val input = item.remoteInput ?: return false
        val success = QuickReplyHelper.sendQuickReply(context, action, input, replyText)
        if (success) {
            dismissNotification(item.key)
        }
        return success
    }

    fun clear() {
        _notifications.value = emptyList()
    }
}
