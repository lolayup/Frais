package com.khaled.frais.features.notifications

import android.app.Notification
import android.service.notification.StatusBarNotification
import com.khaled.frais.utils.HMedia






object MediaNotificationFilter {

    fun isMediaNotification(sbn: StatusBarNotification): Boolean {
        val notification = sbn.notification ?: return false

        // Ignore Samsung's standalone Media Ongoing Activity in Notification Hub.
        if (
            sbn.packageName == "com.android.systemui" &&
            notification.channelId == "MediaOngoingActivity"
        ) {
            return true
        }

        val extras = notification.extras ?: return false

        // Ignore Samsung's Media Output notification in the Notification Hub.
        if (
            sbn.packageName == "com.samsung.android.mdx.quickboard" &&
            notification.channelId == "QuickboardService"
        ) {
            return true
        }


        if (extras.containsKey(Notification.EXTRA_MEDIA_SESSION)) {
            return true
        }


        if (Notification.CATEGORY_TRANSPORT == notification.category) {
            return true
        }


        val template = extras.getString(Notification.EXTRA_TEMPLATE)
        if (template != null && template.contains("MediaStyle", ignoreCase = true)) {
            return true
        }


        val currentMediaPackage = HMedia.mediaState.value.packageName
        if (!currentMediaPackage.isNullOrEmpty() && currentMediaPackage == sbn.packageName) {
            if (notification.actions?.any { isMediaAction(it) } == true) {
                return true
            }
        }

        return false
    }

    private fun isMediaAction(action: Notification.Action): Boolean {
        val title = action.title?.toString()?.lowercase() ?: return false
        return title.contains("play") || title.contains("pause") ||
                title.contains("next") || title.contains("previous") ||
                title.contains("skip") || title.contains("stop")
    }
}
