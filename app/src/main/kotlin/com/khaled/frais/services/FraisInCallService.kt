package com.khaled.frais.services

import android.app.KeyguardManager
import android.content.Context
import android.os.PowerManager
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.InCallService
import com.khaled.frais.models.PhoneState
import com.khaled.frais.utils.isOutgoing

class FraisInCallService : InCallService() {
    companion object {
        var instance: FraisInCallService? = null
            private set
    }

    private val callNotificationManager by lazy { CallNotificationManager(applicationContext) }
    private val ringtoneManager by lazy { CallRingtoneManager(applicationContext) }

    private val callListener = object : Call.Callback() {
        override fun onStateChanged(call: Call, state: Int) {
            super.onStateChanged(call, state)
            if (state == Call.STATE_DISCONNECTED || state == Call.STATE_DISCONNECTING) {
                callNotificationManager.cancelNotification()
                ringtoneManager.stopRinging()
            } else {
                callNotificationManager.setupNotification()
                if (state == Call.STATE_RINGING) {
                    ringtoneManager.startRinging()
                } else {
                    ringtoneManager.stopRinging()
                }
            }
        }
    }

    override fun onCallAdded(call: Call) {
        super.onCallAdded(call)
        instance = this
        if (CallManager.isCallCancelledManually) {
            CallManager.isCallCancelledManually = false
            runCatching { call.disconnect() }
            return
        }

        CallManager.onCallAdded(call)
        CallManager.inCallService = this
        call.registerCallback(callListener)

        val isIncoming = !call.isOutgoing()
        val powerManager = getSystemService(Context.POWER_SERVICE) as? PowerManager
        val keyguardManager = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager

        val isInteractive = powerManager?.isInteractive ?: true
        val isDeviceLocked = keyguardManager?.isKeyguardLocked ?: false

        val lowPriority = when {
            isIncoming && (!isInteractive || isDeviceLocked) -> false
            !isIncoming && (!isInteractive || isDeviceLocked) -> false
            isIncoming -> false
            else -> true
        }

        callNotificationManager.setupNotification(lowPriority)

        if (isIncoming || call.state == Call.STATE_RINGING) {
            CallManager.isCallScreenExpanded = true
            powerManager?.let { pm ->
                runCatching {
                    @Suppress("DEPRECATION")
                    val wakeLock = pm.newWakeLock(
                        PowerManager.FULL_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP or PowerManager.ON_AFTER_RELEASE,
                        "Frais:IncomingCallWakeLock"
                    )
                    wakeLock.acquire(5000L)
                }
            }
        }

        if (call.state == Call.STATE_RINGING) {
            ringtoneManager.startRinging()
        }

        CallManager.bringAppToFront(applicationContext)
    }

    override fun onSilenceRinger() {
        super.onSilenceRinger()

        if (com.khaled.frais.app.FraisData.muteRingtoneWithVolumeButtons) {
            ringtoneManager.silenceRingtone()
        }
    }

    override fun onCallRemoved(call: Call) {
        super.onCallRemoved(call)
        call.unregisterCallback(callListener)
        CallManager.onCallRemoved(call)

        if (CallManager.getPhoneState() is PhoneState.NoCall) {
            CallManager.inCallService = null
            callNotificationManager.cancelNotification()
            ringtoneManager.stopRinging()
            if (instance == this) instance = null
        } else {
            callNotificationManager.setupNotification()
            CallManager.bringAppToFront(applicationContext)
        }
    }

    @Suppress("DEPRECATION")
    override fun onCallAudioStateChanged(audioState: CallAudioState?) {
        super.onCallAudioStateChanged(audioState)
        if (audioState != null) {
            CallManager.onAudioStateChanged(audioState)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        ringtoneManager.stopRinging()
        callNotificationManager.cancelNotification()
        if (CallManager.inCallService == this) {
            CallManager.inCallService = null
        }
        if (instance == this) instance = null
    }

    fun setSpeakerRoute(speakerOn: Boolean) {
        val route = if (speakerOn) CallAudioState.ROUTE_SPEAKER else CallAudioState.ROUTE_EARPIECE
        runCatching { setAudioRoute(route) }
    }

    fun setMuteState(muted: Boolean) {
        runCatching { setMuted(muted) }
    }

    fun stopRinging() {
        ringtoneManager.stopRinging()
    }
}
