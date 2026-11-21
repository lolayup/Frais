package com.khaled.frais.services

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class CallActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val notificationManager = CallNotificationManager(context)
        when (intent.action) {
            CallNotificationManager.ACTION_ANSWER -> {
                CallManager.accept()
                CallManager.isCallScreenExpanded = true
                CallManager.bringAppToFront(context)
                notificationManager.setupNotification(lowPriority = true)
            }
            CallNotificationManager.ACTION_DECLINE -> {
                CallManager.reject()
                CallManager.endCall()
                notificationManager.cancelNotification()
            }
        }
    }
}
