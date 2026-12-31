package com.khaled.frais.services

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.ContactsContract
import android.telecom.Call
import android.util.TypedValue
import android.widget.RemoteViews
import androidx.appcompat.R as AppCompatR
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.google.android.material.R as MaterialR
import com.khaled.frais.R
import com.khaled.frais.models.AudioRoute
import com.khaled.frais.utils.getStateCompat
import com.khaled.frais.ui.main.MainActivity
import kotlin.math.max

class CallNotificationManager(private val context: Context) {
    companion object {
        const val CALL_NOTIFICATION_ID = 42
        const val ACTION_ANSWER = "com.khaled.frais.ACTION_ANSWER_CALL"
        const val ACTION_DECLINE = "com.khaled.frais.ACTION_DECLINE_CALL"
        const val ACTION_TOGGLE_MUTE = "com.khaled.frais.ACTION_TOGGLE_CALL_MUTE"
        const val ACTION_TOGGLE_SPEAKER = "com.khaled.frais.ACTION_TOGGLE_CALL_SPEAKER"
        const val ACTION_END_CALL = "com.khaled.frais.ACTION_END_ACTIVE_CALL"

        private const val ACCEPT_CALL_CODE = 0
        private const val DECLINE_CALL_CODE = 1
        private const val TOGGLE_MUTE_CODE = 2
        private const val TOGGLE_SPEAKER_CODE = 3
        private const val END_CALL_CODE = 4

        private const val CHANNEL_ID_NORMAL = "frais_call_normal"
        private const val CHANNEL_ID_HIGH = "frais_call_high_priority"
    }

    private val notificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    fun setupNotification(lowPriority: Boolean = false) {
        // Prefer showing a ringing waiting call so the user can answer/decline
        // from the notification shade during call waiting.
        val ringingCall = CallManager.findRingingCall()
        val actualPrimary = CallManager.getPrimaryCall()

        val displayCall = ringingCall ?: actualPrimary
        val callState = displayCall?.getStateCompat() ?: Call.STATE_DISCONNECTED

        if (callState == Call.STATE_DISCONNECTED || displayCall == null) {
            cancelNotification()
            return
        }

        val rawNumber = displayCall.details?.handle?.schemeSpecificPart
            ?: CallManager.outgoingContact?.number.orEmpty()
        val resolvedName = CallManager.resolveContactName(context, rawNumber)
        val contactPhoto = resolveContactPhoto(context, rawNumber)
        val isIncoming = callState == Call.STATE_RINGING
        val displayName = resolvedName.takeIf { it.isNotBlank() && it != rawNumber }
            ?: if (isIncoming && rawNumber.isNotBlank()) rawNumber else "Unknown Caller"

        val isHighPriority = isIncoming && !lowPriority
        val channelId = if (isHighPriority) CHANNEL_ID_HIGH else CHANNEL_ID_NORMAL
        createNotificationChannel(isHighPriority, channelId)

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
        }
        val openAppPendingIntent = PendingIntent.getActivity(
            context,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.sym_call_incoming)
            .setContentTitle(displayName)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setOngoing(true)
            .setPriority(
                if (isHighPriority) NotificationCompat.PRIORITY_MAX
                else NotificationCompat.PRIORITY_DEFAULT
            )
            .setContentIntent(openAppPendingIntent)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)

        if (isIncoming) {
            // Preserve the existing incoming-call experience and its Answer/Decline actions.
            val answerPendingIntent = actionPendingIntent(ACTION_ANSWER, ACCEPT_CALL_CODE)
            val declinePendingIntent = actionPendingIntent(ACTION_DECLINE, DECLINE_CALL_CODE)
            builder
                .setContentText("Incoming Call...")
                .setSubText(if (resolvedName != rawNumber && rawNumber.isNotBlank()) rawNumber else null)
            if (contactPhoto != null) builder.setLargeIcon(contactPhoto)
            builder.addAction(android.R.drawable.ic_menu_call, "Answer", answerPendingIntent)
            builder.addAction(android.R.drawable.ic_menu_close_clear_cancel, "Decline", declinePendingIntent)
            if (isHighPriority) builder.setFullScreenIntent(openAppPendingIntent, true)
        } else {
            val isMuted = CallManager.isMuted.value
            val isSpeakerOn = CallManager.getCallAudioRoute() == AudioRoute.SPEAKER
            val isConnected = callState == Call.STATE_ACTIVE || callState == Call.STATE_HOLDING
            val status = when (callState) {
                Call.STATE_DIALING, Call.STATE_CONNECTING -> "Calling"
                Call.STATE_HOLDING -> "On hold"
                Call.STATE_DISCONNECTING -> "Ending call"
                else -> "LIVE"
            }
            val compact = buildCallRemoteViews(
                R.layout.notification_call_compact,
                displayName,
                contactPhoto,
                callState,
                status,
                isConnected,
                isMuted,
                isSpeakerOn
            )
            val expanded = buildCallRemoteViews(
                R.layout.notification_call_expanded,
                displayName,
                contactPhoto,
                callState,
                status,
                isConnected,
                isMuted,
                isSpeakerOn
            )

            builder
                .setContentText(status)
                .setShowWhen(false)
                .setStyle(NotificationCompat.DecoratedCustomViewStyle())
                .setCustomContentView(compact)
                .setCustomBigContentView(expanded)
                .setCustomHeadsUpContentView(compact)
        }

        val notification = builder.build()
        // Validate the display target hasn't changed while we were building.
        val nowRing = CallManager.findRingingCall()
        val nowPrimary = CallManager.getPrimaryCall()
        val stillValid = if (ringingCall != null) {
            nowRing === ringingCall
        } else {
            nowRing == null && nowPrimary === actualPrimary
        }
        if (stillValid) {
            notificationManager.notify(CALL_NOTIFICATION_ID, notification)
        }
    }

    private fun buildCallRemoteViews(
        layoutId: Int,
        displayName: String,
        contactPhoto: Bitmap?,
        callState: Int,
        status: String,
        isConnected: Boolean,
        isMuted: Boolean,
        isSpeakerOn: Boolean
    ): RemoteViews {
        val views = RemoteViews(context.packageName, layoutId)
        val colors = resolveNotificationColors()
        val avatarSize = if (layoutId == R.layout.notification_call_expanded) 50 else 34
        views.setImageViewBitmap(
            R.id.call_avatar,
            createAvatarBitmap(displayName, contactPhoto, avatarSize, colors.primaryContainer, colors.onPrimaryContainer)
        )
        views.setContentDescription(R.id.call_avatar, "Photo of $displayName")
        views.setTextViewText(R.id.call_name, displayName)
        views.setTextColor(R.id.call_name, colors.onSurface)
        views.setTextViewText(R.id.call_status, status)
        views.setTextColor(
            R.id.call_status,
            if (callState == Call.STATE_ACTIVE) colors.primary else colors.onSurfaceVariant
        )
        views.setTextColor(R.id.call_duration, colors.onSurfaceVariant)

        val shouldShowTimer = isConnected && CallManager.callAnsweredTimeMs > 0L
        if (shouldShowTimer) {
            val elapsedSinceAnswer = (System.currentTimeMillis() - CallManager.callAnsweredTimeMs).coerceAtLeast(0L)
            val chronometerBase = SystemClock.elapsedRealtime() - elapsedSinceAnswer
            views.setChronometer(R.id.call_duration, chronometerBase, null, true)
            views.setViewVisibility(R.id.call_duration, android.view.View.VISIBLE)
        } else {
            views.setViewVisibility(R.id.call_duration, android.view.View.GONE)
        }

        if (isConnected) {
            views.setImageViewResource(
                R.id.call_waveform,
                if (isMuted) R.drawable.ic_call_waveform_muted else R.drawable.ic_call_waveform
            )
            views.setInt(
                R.id.call_waveform,
                "setColorFilter",
                if (isMuted) colors.onSurfaceVariant else colors.primary
            )
            views.setViewVisibility(R.id.call_waveform, android.view.View.VISIBLE)
        } else {
            views.setViewVisibility(R.id.call_waveform, android.view.View.GONE)
        }

        val muteDescription = if (isMuted) "Unmute microphone" else "Mute microphone"
        val speakerDescription = if (isSpeakerOn) "Turn speaker off" else "Turn speaker on"
        views.setImageViewBitmap(
            R.id.call_action_mute,
            createActionBitmap(
                R.drawable.ic_call_mic,
                if (isMuted) colors.primaryContainer else colors.surfaceVariant,
                if (isMuted) colors.onPrimaryContainer else colors.onSurfaceVariant,
                36
            )
        )
        views.setContentDescription(R.id.call_action_mute, muteDescription)
        views.setImageViewBitmap(
            R.id.call_action_speaker,
            createActionBitmap(
                R.drawable.ic_call_speaker,
                if (isSpeakerOn) colors.primaryContainer else colors.surfaceVariant,
                if (isSpeakerOn) colors.onPrimaryContainer else colors.onSurfaceVariant,
                36
            )
        )
        views.setContentDescription(R.id.call_action_speaker, speakerDescription)
        views.setImageViewBitmap(
            R.id.call_action_end,
            createActionBitmap(R.drawable.ic_call_end, colors.error, colors.onError, 40)
        )
        views.setContentDescription(R.id.call_action_end, "End call")

        views.setOnClickPendingIntent(R.id.call_action_mute, actionPendingIntent(ACTION_TOGGLE_MUTE, TOGGLE_MUTE_CODE))
        views.setOnClickPendingIntent(R.id.call_action_speaker, actionPendingIntent(ACTION_TOGGLE_SPEAKER, TOGGLE_SPEAKER_CODE))
        views.setOnClickPendingIntent(R.id.call_action_end, actionPendingIntent(ACTION_END_CALL, END_CALL_CODE))
        return views
    }

    private data class NotificationColors(
        val primary: Int,
        val primaryContainer: Int,
        val onPrimaryContainer: Int,
        val onSurface: Int,
        val surfaceVariant: Int,
        val onSurfaceVariant: Int,
        val error: Int,
        val onError: Int
    )

    private fun resolveNotificationColors(): NotificationColors {
        fun resolve(attribute: Int, fallback: Int): Int {
            val value = TypedValue()
            if (!context.theme.resolveAttribute(attribute, value, true)) return fallback
            return if (value.resourceId != 0) {
                runCatching { ContextCompat.getColor(context, value.resourceId) }.getOrDefault(fallback)
            } else value.data
        }
        return NotificationColors(
            primary = resolve(AppCompatR.attr.colorPrimary, Color.rgb(103, 80, 164)),
            primaryContainer = resolve(MaterialR.attr.colorPrimaryContainer, Color.rgb(234, 221, 255)),
            onPrimaryContainer = resolve(MaterialR.attr.colorOnPrimaryContainer, Color.rgb(33, 0, 93)),
            onSurface = resolve(MaterialR.attr.colorOnSurface, Color.rgb(29, 27, 32)),
            surfaceVariant = resolve(MaterialR.attr.colorSurfaceVariant, Color.rgb(231, 224, 236)),
            onSurfaceVariant = resolve(MaterialR.attr.colorOnSurfaceVariant, Color.rgb(73, 69, 79)),
            error = resolve(android.R.attr.colorError, Color.rgb(179, 38, 30)),
            onError = resolve(MaterialR.attr.colorOnError, Color.WHITE)
        )
    }

    private fun createActionBitmap(
        iconResource: Int,
        backgroundColor: Int,
        iconColor: Int,
        sizeDp: Int
    ): Bitmap {
        val size = dp(sizeDp)
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = backgroundColor }
        canvas.drawCircle(size / 2f, size / 2f, size / 2f, paint)

        val iconSize = dp(20)
        val drawable = ContextCompat.getDrawable(context, iconResource)?.mutate()
        if (drawable != null) {
            drawable.setTint(iconColor)
            val left = (size - iconSize) / 2
            val top = (size - iconSize) / 2
            drawable.setBounds(left, top, left + iconSize, top + iconSize)
            drawable.draw(canvas)
        }
        return bitmap
    }

    private fun createAvatarBitmap(
        displayName: String,
        photo: Bitmap?,
        sizeDp: Int,
        backgroundColor: Int,
        textColor: Int
    ): Bitmap {
        val size = dp(sizeDp)
        val output = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        if (photo != null && !photo.isRecycled) {
            val scale = max(size.toFloat() / photo.width, size.toFloat() / photo.height)
            val dx = (size - photo.width * scale) / 2f
            val dy = (size - photo.height * scale) / 2f
            val matrix = Matrix().apply {
                setScale(scale, scale)
                postTranslate(dx, dy)
            }
            paint.shader = BitmapShader(photo, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
                setLocalMatrix(matrix)
            }
            canvas.drawCircle(size / 2f, size / 2f, size / 2f, paint)
        } else {
            paint.color = backgroundColor
            canvas.drawCircle(size / 2f, size / 2f, size / 2f, paint)
            val initial = displayName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"
            paint.shader = null
            paint.color = textColor
            paint.textAlign = Paint.Align.CENTER
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            paint.textSize = size * 0.48f
            val baseline = size / 2f - (paint.ascent() + paint.descent()) / 2f
            canvas.drawText(initial, size / 2f, baseline, paint)
        }
        return output
    }

    private fun dp(value: Int): Int =
        (value * context.resources.displayMetrics.density + 0.5f).toInt()

    private fun actionPendingIntent(action: String, requestCode: Int): PendingIntent {
        val intent = Intent(context, CallActionReceiver::class.java).apply {
            this.action = action
            setPackage(context.packageName)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun createNotificationChannel(isHighPriority: Boolean, channelId: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val name = if (isHighPriority) "Incoming Call (High Priority)" else "Call Notifications"
            val importance = if (isHighPriority) NotificationManager.IMPORTANCE_HIGH else NotificationManager.IMPORTANCE_DEFAULT
            val channel = NotificationChannel(channelId, name, importance).apply {
                description = "Notifications for phone calls"
                setSound(null, null)
                enableVibration(isHighPriority)
                if (isHighPriority) vibrationPattern = longArrayOf(0, 1000, 1000)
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
                            ) { decoder, _, _ ->
                                decoder.allocator = android.graphics.ImageDecoder.ALLOCATOR_SOFTWARE
                            }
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
