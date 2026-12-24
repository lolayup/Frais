package com.khaled.frais.services

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.provider.ContactsContract
import android.telecom.Call
import androidx.core.app.NotificationCompat
import com.khaled.frais.ui.main.MainActivity

class CallNotificationManager(private val context: Context) {
    companion object {
        const val CALL_NOTIFICATION_ID = 42
        const val ACTION_ANSWER = "com.khaled.frais.ACTION_ANSWER_CALL"
        const val ACTION_DECLINE = "com.khaled.frais.ACTION_DECLINE_CALL"
        private const val ACCEPT_CALL_CODE = 0
        private const val DECLINE_CALL_CODE = 1

        private const val CHANNEL_ID_NORMAL = "frais_call_normal"
        private const val CHANNEL_ID_HIGH = "frais_call_high_priority"
    }

    private val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    fun setupNotification(lowPriority: Boolean = false) {
        val primaryCall = CallManager.getPrimaryCall()
        val callState = CallManager.getState()

        if (callState == Call.STATE_DISCONNECTED || primaryCall == null) {
            cancelNotification()
            return
        }

        val rawNumber = primaryCall.details?.handle?.schemeSpecificPart ?: CallManager.outgoingContact?.number ?: ""
        val callerName = CallManager.resolveContactName(context, rawNumber)
        val contactPhoto = resolveContactPhoto(context, rawNumber)

        val isHighPriority = callState == Call.STATE_RINGING && !lowPriority
        val channelId = if (isHighPriority) CHANNEL_ID_HIGH else CHANNEL_ID_NORMAL
        createNotificationChannel(isHighPriority, channelId)

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
        }
        val openAppPendingIntent = PendingIntent.getActivity(
            context,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val acceptCallIntent = Intent(context, CallActionReceiver::class.java).apply {
            action = ACTION_ANSWER
        }
        val acceptPendingIntent = PendingIntent.getBroadcast(
            context,
            ACCEPT_CALL_CODE,
            acceptCallIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val declineCallIntent = Intent(context, CallActionReceiver::class.java).apply {
            action = ACTION_DECLINE
        }
        val declinePendingIntent = PendingIntent.getBroadcast(
            context,
            DECLINE_CALL_CODE,
            declineCallIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val contentText = when (callState) {
            Call.STATE_RINGING -> "Incoming Call..."
            Call.STATE_DIALING, Call.STATE_CONNECTING -> "Dialing..."
            Call.STATE_DISCONNECTED -> "Call ended"
            Call.STATE_DISCONNECTING -> "Call ending..."
            Call.STATE_HOLDING -> "On Hold"
            else -> "Ongoing Call"
        }

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.sym_call_incoming)
            .setContentTitle(callerName.ifBlank { rawNumber.ifBlank { "Unknown Caller" } })
            .setContentText(contentText)
            .setSubText(if (callerName != rawNumber && rawNumber.isNotBlank()) rawNumber else null)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setOngoing(true)
            .setUsesChronometer(callState == Call.STATE_ACTIVE)
            .setPriority(if (isHighPriority) NotificationCompat.PRIORITY_MAX else NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(openAppPendingIntent)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)

        if (contactPhoto != null) {
            builder.setLargeIcon(contactPhoto)
        }

        if (callState == Call.STATE_RINGING) {
            builder.addAction(android.R.drawable.ic_menu_call, "Answer", acceptPendingIntent)
            builder.addAction(android.R.drawable.ic_menu_close_clear_cancel, "Decline", declinePendingIntent)
        } else {
            builder.addAction(android.R.drawable.ic_menu_close_clear_cancel, "End Call", declinePendingIntent)
        }

        if (isHighPriority) {
            builder.setFullScreenIntent(openAppPendingIntent, true)
        }

        val notification = builder.build()
        if (CallManager.getState() == callState) {
            notificationManager.notify(CALL_NOTIFICATION_ID, notification)
        }
    }

    private fun createNotificationChannel(isHighPriority: Boolean, channelId: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val name = if (isHighPriority) "Incoming Call (High Priority)" else "Call Notifications"
            val importance = if (isHighPriority) NotificationManager.IMPORTANCE_HIGH else NotificationManager.IMPORTANCE_DEFAULT
            val channel = NotificationChannel(channelId, name, importance).apply {
                description = "Notifications for phone calls"
                setSound(null, null)
                enableVibration(isHighPriority)
                if (isHighPriority) {
                    vibrationPattern = longArrayOf(0, 1000, 1000)
                }
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            notificationManager.createNotificationChannel(channel)
        }
    }

    fun cancelNotification() {
        notificationManager.cancel(CALL_NOTIFICATION_ID)
    }

    private fun resolveContactPhoto(context: Context, number: String?): Bitmap? {
        if (number.isNullOrBlank()) return null
        return runCatching {
            val uri = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number))
            val cursor = context.contentResolver.query(
                uri,
                arrayOf(ContactsContract.PhoneLookup.PHOTO_URI),
                null, null, null
            )
            cursor?.use {
                if (it.moveToFirst()) {
                    val photoUriStr = it.getString(0)
                    if (!photoUriStr.isNullOrBlank()) {
                        val photoUri = Uri.parse(photoUriStr)
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                            android.graphics.ImageDecoder.decodeBitmap(
                                android.graphics.ImageDecoder.createSource(context.contentResolver, photoUri)
                            )
                        } else {
                            @Suppress("DEPRECATION")
                            android.provider.MediaStore.Images.Media.getBitmap(context.contentResolver, photoUri)
                        }
                    } else null
                } else null
            }
        }.getOrNull()
    }
}
