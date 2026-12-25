package com.khaled.frais.features.notifications

import android.app.Notification
import android.app.RemoteInput
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.service.notification.StatusBarNotification

data class CapturedNotificationItem(
    val key: String,
    val packageName: String,
    val appName: String,
    val title: String,
    val text: String,
    val postTime: Long,
    val replyAction: Notification.Action? = null,
    val remoteInput: RemoteInput? = null,
    val sbn: StatusBarNotification,
)

object QuickReplyHelper {
    fun sendQuickReply(
        context: Context,
        action: Notification.Action,
        remoteInput: RemoteInput,
        replyText: String,
    ): Boolean = runCatching {
        val bundle = Bundle().apply {
            putCharSequence(remoteInput.resultKey, replyText)
        }
        val intent = Intent()
        RemoteInput.addResultsToIntent(arrayOf(remoteInput), intent, bundle)
        action.actionIntent.send(context, 0, intent)
        true
    }.getOrDefault(false)
}
