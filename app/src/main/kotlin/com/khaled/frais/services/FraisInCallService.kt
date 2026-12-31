package com.khaled.frais.services

import android.app.KeyguardManager
import android.content.Context
import android.os.Build
import android.os.OutcomeReceiver
import android.os.PowerManager
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.CallEndpoint
import android.telecom.CallEndpointException
import android.telecom.InCallService
import androidx.annotation.RequiresApi
import com.khaled.frais.models.PhoneState
import com.khaled.frais.utils.isOutgoing

class FraisInCallService : InCallService() {
    companion object {
        var instance: FraisInCallService? = null
            private set
    }

    private val callNotificationManager by lazy { CallNotificationManager(applicationContext) }
    private val ringtoneManager by lazy { CallRingtoneManager(applicationContext) }

    // Callbacks registered by this particular service instance.
    private val trackedCalls = linkedSetOf<Call>()

    private val callListener = object : Call.Callback() {
        override fun onStateChanged(call: Call, state: Int) {
            super.onStateChanged(call, state)
            refreshGlobalCallUi()
        }
    }

    /**
     * Recomputes ringtone + notification from the GLOBAL call list instead of
     * the single Call that changed state. Fixes:
     *  - ringtone stopping when an existing call moves to HOLDING while
     *    another call is still RINGING (call waiting).
     *  - notification disappearing when a waiting call disconnects while the
     *    primary call is still active.
     */
    private fun refreshGlobalCallUi() {
        val anyRinging = CallManager.hasRingingCall()
        val anyLive = CallManager.hasAnyLiveCall()

        if (anyRinging) {
            ringtoneManager.startRinging()
        } else {
            ringtoneManager.stopRinging()
        }

        if (anyLive) {
            callNotificationManager.setupNotification()
        } else {
            callNotificationManager.cancelNotification()
        }
    }

    override fun onCallAdded(call: Call) {
        super.onCallAdded(call)
        instance = this
        if (CallManager.isCallCancelledManually && call.isOutgoing()) {
            CallManager.isCallCancelledManually = false
            runCatching { call.disconnect() }
            return
        }

        CallManager.inCallService = this
        CallManager.onCallAdded(call)

        // A redelivered call may already be ACTIVE, DIALING or HOLDING.
        // Restore the complete call UI for every call delivered by Telecom.
        CallManager.isCallScreenExpanded = true

        runCatching { callAudioState?.let(CallManager::onAudioStateChanged) }

        if (trackedCalls.add(call)) {
            call.registerCallback(callListener)
        }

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

        // Route initial ringing through the global refresh so logic stays in one place.
        refreshGlobalCallUi()

        CallManager.bringAppToFront(applicationContext)
    }

    override fun onBringToForeground(showDialpad: Boolean) {
        super.onBringToForeground(showDialpad)

        CallManager.isCallScreenExpanded = true
        CallManager.isCallDialpadRequested = showDialpad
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
        if (trackedCalls.remove(call)) {
            call.unregisterCallback(callListener)
        }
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

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    override fun onAvailableCallEndpointsChanged(availableEndpoints: MutableList<CallEndpoint>) {
        super.onAvailableCallEndpointsChanged(availableEndpoints)
        CallManager.onAvailableCallEndpointsChanged(availableEndpoints)
        callNotificationManager.setupNotification()
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    override fun onCallEndpointChanged(callEndpoint: CallEndpoint) {
        super.onCallEndpointChanged(callEndpoint)
        CallManager.onCallEndpointChanged(callEndpoint)
        callNotificationManager.setupNotification()
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    override fun onMuteStateChanged(isMuted: Boolean) {
        super.onMuteStateChanged(isMuted)
        CallManager.onMuteStateChanged(isMuted)
        callNotificationManager.setupNotification()
    }

    @Suppress("DEPRECATION")
    override fun onCallAudioStateChanged(audioState: CallAudioState?) {
        super.onCallAudioStateChanged(audioState)
        if (audioState != null) {
            CallManager.onAudioStateChanged(audioState)
            callNotificationManager.setupNotification()
        }
    }

    override fun onDestroy() {
        super.onDestroy()

        val wasCurrentService = instance === this ||
            CallManager.inCallService === this

        // This returns true when the service is going away while a call
        // still exists. In that case, preserve its ongoing notification.
        val hadLiveCalls = CallManager.onInCallServiceDestroyed(this)

        trackedCalls.toList().forEach { call ->
            runCatching { call.unregisterCallback(callListener) }
        }
        trackedCalls.clear()

        if (wasCurrentService) {
            ringtoneManager.stopRinging()

            if (!hadLiveCalls) {
                callNotificationManager.cancelNotification()
            }
        }

        if (instance === this) {
            instance = null
        }
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    fun requestAudioEndpoint(endpoint: CallEndpoint) {
        runCatching {
            requestCallEndpointChange(
                endpoint,
                mainExecutor,
                object : OutcomeReceiver<Void?, CallEndpointException> {
                    override fun onResult(result: Void?) = Unit
                    override fun onError(error: CallEndpointException) {
                        callNotificationManager.setupNotification()
                    }
                }
            )
        }.onFailure {
            callNotificationManager.setupNotification()
        }
    }

    fun setSpeakerRoute(speakerOn: Boolean) {
        val route = if (speakerOn) {
            com.khaled.frais.models.AudioRoute.SPEAKER
        } else {
            com.khaled.frais.models.AudioRoute.EARPIECE
        }
        CallManager.setAudioRoute(route.route)
    }

    fun setMuteState(muted: Boolean) {
        runCatching { setMuted(muted) }
    }

    fun stopRinging() {
        ringtoneManager.stopRinging()
    }
}
