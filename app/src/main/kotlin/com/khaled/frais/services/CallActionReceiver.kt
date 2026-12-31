package com.khaled.frais.services

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.khaled.frais.models.AudioRoute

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
                // reject() already targets the ringing call. Do not call endCall() here:
                // endCall() itself invokes reject(), which used to issue the operation twice.
                CallManager.reject()
                notificationManager.cancelNotification()
            }

            CallNotificationManager.ACTION_TOGGLE_MUTE -> {
                CallManager.setMuted(!CallManager.isMuted.value, context)
                notificationManager.setupNotification(lowPriority = true)
            }

            CallNotificationManager.ACTION_TOGGLE_SPEAKER -> {
                val targetRoute = if (CallManager.getCallAudioRoute() == AudioRoute.SPEAKER) {
                    AudioRoute.EARPIECE
                } else {
                    AudioRoute.SPEAKER
                }
                CallManager.setAudioRoute(targetRoute.route)
                notificationManager.setupNotification(lowPriority = true)
            }

            CallNotificationManager.ACTION_END_CALL -> {
                CallManager.endCall()
                notificationManager.cancelNotification()
            }
        }
    }
}
