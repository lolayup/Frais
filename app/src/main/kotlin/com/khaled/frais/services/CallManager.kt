package com.khaled.frais.services

import android.Manifest
import android.annotation.SuppressLint
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.ContactsContract
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.CallEndpoint
import android.telecom.InCallService
import android.telecom.TelecomManager
import android.telecom.VideoProfile
import androidx.activity.result.ActivityResultLauncher
import androidx.annotation.RequiresApi
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import com.khaled.frais.models.AudioRoute
import com.khaled.frais.models.PhoneState
import com.khaled.frais.ui.dialer.DialerContact
import com.khaled.frais.utils.getStateCompat
import com.khaled.frais.utils.hasCapability
import com.khaled.frais.utils.isConference
import com.khaled.frais.utils.HUI
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.CopyOnWriteArrayList

@SuppressLint("StaticFieldLeak")
object CallManager {
    var inCallService: InCallService? = null
    private var primaryCall: Call? = null
    private val callsList = CopyOnWriteArrayList<Call>()

    private val _phoneState = MutableStateFlow<PhoneState>(PhoneState.NoCall)
    val phoneState = _phoneState.asStateFlow()

    private val _activeCall = MutableStateFlow<Call?>(null)
    val activeCall = _activeCall.asStateFlow()

    private val _waitingCall = MutableStateFlow<Call?>(null)
    val waitingCall = _waitingCall.asStateFlow()

    private val _callState = MutableStateFlow<Int>(Call.STATE_NEW)
    val callState = _callState.asStateFlow()

    private val _callEndedEvent = MutableStateFlow(0L)
    val callEndedEvent = _callEndedEvent.asStateFlow()

    private val _currentAudioRoute = MutableStateFlow<AudioRoute>(AudioRoute.EARPIECE)
    val currentAudioRoute = _currentAudioRoute.asStateFlow()

    private val _isMuted = MutableStateFlow(false)
    val isMuted = _isMuted.asStateFlow()

    @Volatile
    private var availableCallEndpoints: List<CallEndpoint> = emptyList()

    var outgoingContact by mutableStateOf<DialerContact?>(null)
    var isCallingActive by mutableStateOf(false)
    var isCallScreenExpanded by mutableStateOf(true)
    var isCallDialpadRequested by mutableStateOf(false)
    var isCallCancelledManually by mutableStateOf(false)
    var callAnsweredTimeMs by mutableLongStateOf(0L)

    private class PendingReplacement(
        val incoming: Call,
        val previous: Call
    )

    private class PendingMerge(
        val current: Call,
        val incoming: Call
    )

    private var pendingReplacement: PendingReplacement? = null
    private var pendingMerge: PendingMerge? = null

    private val callCallback = object : Call.Callback() {
        override fun onStateChanged(call: Call, state: Int) {
            updateState()
        }

        override fun onDetailsChanged(call: Call, details: Call.Details) {
            updateState()
        }

        override fun onConferenceableCallsChanged(call: Call, conferenceableCalls: MutableList<Call>) {
            updateState()
        }
    }

    fun onCallAdded(call: Call) {
        if (callsList.addIfAbsent(call)) {
            call.registerCallback(callCallback)
        }
        updateState()
    }

    fun onCallRemoved(call: Call) {
        if (callsList.remove(call)) {
            call.unregisterCallback(callCallback)
        }
        updateState()
    }

    /**
     * Detaches references owned by a destroyed InCallService.
     *
     * Telecom may reconnect the service and deliver the still-live Calls
     * again. Preserve scalar session state until that happens.
     */
    fun onInCallServiceDestroyed(service: InCallService): Boolean {
        if (inCallService !== service) return false

        val hadLiveCalls = callsList.isNotEmpty() ||
            _activeCall.value != null ||
            isCallingActive

        callsList.forEach { call ->
            runCatching { call.unregisterCallback(callCallback) }
        }

        callsList.clear()
        primaryCall = null
        pendingReplacement = null
        pendingMerge = null
        inCallService = null

        // Never retain stale Telecom Call objects across service reconnection.
        _activeCall.value = null
        _waitingCall.value = null
        _phoneState.value = PhoneState.NoCall

        if (!hadLiveCalls) {
            isCallingActive = false
            isCallScreenExpanded = false
            isCallDialpadRequested = false
            outgoingContact = null
            _callState.value = Call.STATE_NEW
            callAnsweredTimeMs = 0L
            _isMuted.value = false
            _currentAudioRoute.value = AudioRoute.EARPIECE
        }

        return hadLiveCalls
    }

    fun onAudioStateChanged(audioState: CallAudioState) {
        AudioRoute.fromRoute(audioState.route)?.let { _currentAudioRoute.value = it }
        _isMuted.value = audioState.isMuted
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    fun onAvailableCallEndpointsChanged(endpoints: List<CallEndpoint>) {
        availableCallEndpoints = endpoints.toList()
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    fun onCallEndpointChanged(endpoint: CallEndpoint) {
        endpointTypeToRoute(endpoint.endpointType)?.let { _currentAudioRoute.value = it }
    }

    fun onMuteStateChanged(muted: Boolean) {
        _isMuted.value = muted
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private fun endpointTypeToRoute(type: Int): AudioRoute? = when (type) {
        CallEndpoint.TYPE_EARPIECE -> AudioRoute.EARPIECE
        CallEndpoint.TYPE_SPEAKER -> AudioRoute.SPEAKER
        CallEndpoint.TYPE_BLUETOOTH -> AudioRoute.BLUETOOTH
        CallEndpoint.TYPE_WIRED_HEADSET -> AudioRoute.WIRED_HEADSET
        else -> null
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private fun routeToEndpointType(route: AudioRoute): Int = when (route) {
        AudioRoute.EARPIECE -> CallEndpoint.TYPE_EARPIECE
        AudioRoute.SPEAKER -> CallEndpoint.TYPE_SPEAKER
        AudioRoute.BLUETOOTH -> CallEndpoint.TYPE_BLUETOOTH
        AudioRoute.WIRED_HEADSET -> CallEndpoint.TYPE_WIRED_HEADSET
    }

    fun muteRinging() {
        (inCallService as? FraisInCallService)?.stopRinging()
    }

    fun getPhoneState(): PhoneState {
        return when (callsList.size) {
            0 -> PhoneState.NoCall
            1 -> PhoneState.SingleCall(callsList.first())
            2 -> {
                val ringing = callsList.find { it.getStateCompat() == Call.STATE_RINGING }
                val active = callsList.find { it.getStateCompat() == Call.STATE_ACTIVE }
                val newCall = callsList.find { it.getStateCompat() == Call.STATE_CONNECTING || it.getStateCompat() == Call.STATE_DIALING }
                val onHold = callsList.find { it.getStateCompat() == Call.STATE_HOLDING }

                if (ringing != null) {
                    // Keep the existing call as primary.
                    // The ringing call is tracked separately as call waiting.
                    val existing = callsList.firstOrNull { it !== ringing }
                    if (existing != null) {
                        PhoneState.TwoCalls(existing, ringing)
                    } else {
                        PhoneState.SingleCall(ringing)
                    }
                } else if (active != null && newCall != null) {
                    PhoneState.TwoCalls(newCall, active)
                } else if (newCall != null && onHold != null) {
                    PhoneState.TwoCalls(newCall, onHold)
                } else if (active != null && onHold != null) {
                    PhoneState.TwoCalls(active, onHold)
                } else {
                    PhoneState.TwoCalls(callsList[0], callsList[1])
                }
            }
            else -> {
                val conference = callsList.find { it.isConference() } ?: return PhoneState.NoCall
                val secondCall = if (conference.children.size + 1 != callsList.size) {
                    callsList.filter { !it.isConference() }
                        .subtract(conference.children.toSet())
                        .firstOrNull()
                } else {
                    null
                }
                if (secondCall == null) {
                    PhoneState.SingleCall(conference)
                } else {
                    val newCallState = secondCall.getStateCompat()
                    if (newCallState == Call.STATE_ACTIVE || newCallState == Call.STATE_CONNECTING || newCallState == Call.STATE_DIALING) {
                        PhoneState.TwoCalls(secondCall, conference)
                    } else {
                        PhoneState.TwoCalls(conference, secondCall)
                    }
                }
            }
        }
    }

    private fun updateState() {
        callsList.removeAll { it.getStateCompat() == Call.STATE_DISCONNECTED }

        val ringingCall = callsList.firstOrNull {
            it.getStateCompat() == Call.STATE_RINGING
        }

        _waitingCall.value = ringingCall?.takeIf { ringing ->
            callsList.any { it !== ringing }
        }

        val currentState = getPhoneState()
        _phoneState.value = currentState

        val newPrimary = when (currentState) {
            is PhoneState.NoCall -> null
            is PhoneState.SingleCall -> currentState.call
            is PhoneState.TwoCalls -> currentState.active
        }

        primaryCall = newPrimary
        _activeCall.value = newPrimary

        if (newPrimary != null) {
            val state = newPrimary.getStateCompat()
            _callState.value = state
            isCallingActive = true
            if (state == Call.STATE_ACTIVE) {
                val connectTimeMs = runCatching {
                    newPrimary.details.connectTimeMillis
                }.getOrDefault(0L)

                if (connectTimeMs > 0L) {
                    callAnsweredTimeMs = connectTimeMs
                } else if (callAnsweredTimeMs == 0L) {
                    callAnsweredTimeMs = System.currentTimeMillis()
                }
            }
        } else {
            isCallingActive = false
            isCallScreenExpanded = false
            isCallDialpadRequested = false
            outgoingContact = null
            _callState.value = Call.STATE_NEW
            callAnsweredTimeMs = 0L
            _isMuted.value = false
            _currentAudioRoute.value = AudioRoute.EARPIECE
            availableCallEndpoints = emptyList()
            _callEndedEvent.value = System.currentTimeMillis()
        }

        processPendingCallActions()
    }

    private fun processPendingCallActions() {
        val replacement = pendingReplacement

        if (replacement != null) {
            when (replacement.incoming.getStateCompat()) {
                Call.STATE_ACTIVE -> {
                    // Only disconnect A after Android confirms B is active.
                    pendingReplacement = null

                    val oldState = replacement.previous.getStateCompat()
                    if (
                        oldState != Call.STATE_DISCONNECTED &&
                        oldState != Call.STATE_DISCONNECTING
                    ) {
                        runCatching {
                            replacement.previous.disconnect()
                        }
                    }
                }

                Call.STATE_DISCONNECTED,
                Call.STATE_DISCONNECTING -> {
                    // Answering B failed or it ended. Preserve A.
                    pendingReplacement = null
                }
            }
        }

        tryPendingMerge()
    }

    private fun tryPendingMerge() {
        val pending = pendingMerge ?: return

        when (pending.incoming.getStateCompat()) {
            Call.STATE_DISCONNECTED,
            Call.STATE_DISCONNECTING -> {
                pendingMerge = null
                return
            }

            Call.STATE_ACTIVE -> Unit
            else -> return
        }

        val currentCanConference = runCatching {
            pending.current.conferenceableCalls.any {
                it === pending.incoming
            }
        }.getOrDefault(false)

        val incomingCanConference = runCatching {
            pending.incoming.conferenceableCalls.any {
                it === pending.current
            }
        }.getOrDefault(false)

        if (!currentCanConference && !incomingCanConference) {
            return
        }

        pendingMerge = null

        val result = runCatching {
            if (currentCanConference) {
                pending.current.conference(pending.incoming)
            } else {
                pending.incoming.conference(pending.current)
            }
        }

        if (result.isFailure) {
            HUI.showToast("MERGE FAILED - CALLS KEPT SEPARATE")
        }
    }

    fun getPrimaryCall(): Call? = primaryCall ?: _activeCall.value

    fun getState(): Int = getPrimaryCall()?.getStateCompat() ?: Call.STATE_DISCONNECTED

    fun findRingingCall(): Call? = callsList.firstOrNull {
        it.getStateCompat() == Call.STATE_RINGING
    }

    fun hasRingingCall(): Boolean = callsList.any {
        it.getStateCompat() == Call.STATE_RINGING
    }

    fun hasAnyLiveCall(): Boolean = callsList.any {
        val s = it.getStateCompat()
        s != Call.STATE_DISCONNECTED && s != Call.STATE_DISCONNECTING
    }

    private fun getCallAudioState() = inCallService?.callAudioState

    fun getSupportedAudioRoutes(): Array<AudioRoute> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            return availableCallEndpoints
                .mapNotNull { endpointTypeToRoute(it.endpointType) }
                .distinct()
                .toTypedArray()
        }
        return AudioRoute.entries.filter {
            val supportedRouteMask = getCallAudioState()?.supportedRouteMask
            supportedRouteMask != null && supportedRouteMask and it.route == it.route
        }.toTypedArray()
    }

    fun isBluetoothConnected(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            return availableCallEndpoints.any {
                it.endpointType == CallEndpoint.TYPE_BLUETOOTH || it.endpointType == CallEndpoint.TYPE_WIRED_HEADSET
            } || _currentAudioRoute.value == AudioRoute.BLUETOOTH
        }
        val supportedMask = getCallAudioState()?.supportedRouteMask ?: 0
        return (supportedMask and CallAudioState.ROUTE_BLUETOOTH) != 0 ||
            (supportedMask and CallAudioState.ROUTE_WIRED_HEADSET) != 0 ||
            _currentAudioRoute.value == AudioRoute.BLUETOOTH
    }

    fun getCallAudioRoute(): AudioRoute {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            return _currentAudioRoute.value
        }
        val route = getCallAudioState()?.route ?: return _currentAudioRoute.value
        return AudioRoute.fromRoute(route) ?: _currentAudioRoute.value
    }

    fun setAudioRoute(newRoute: Int) {
        val route = AudioRoute.fromRoute(newRoute) ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val endpoint = availableCallEndpoints.firstOrNull { it.endpointType == routeToEndpointType(route) } ?: return
            (inCallService as? FraisInCallService)?.requestAudioEndpoint(endpoint)
        } else {
            inCallService?.setAudioRoute(newRoute)
        }
    }

    fun accept() {
        val targetCall = callsList.find { it.getStateCompat() == Call.STATE_RINGING } ?: getPrimaryCall()
        targetCall?.answer(VideoProfile.STATE_AUDIO_ONLY)
        if (callAnsweredTimeMs == 0L) {
            callAnsweredTimeMs = System.currentTimeMillis()
        }
        // Optimistically clear waiting call; updateState will re-set it if the
        // ringing call is still ringing (e.g. answer was rejected by Telecom).
        if (targetCall != null && targetCall === _waitingCall.value) {
            _waitingCall.value = null
        }
        _callState.value = Call.STATE_ACTIVE
    }

    fun rejectWaitingCall(
        waiting: Call? = _waitingCall.value
    ): Boolean {
        val target = waiting ?: return false

        if (target.getStateCompat() != Call.STATE_RINGING) {
            return false
        }

        return runCatching {
            target.reject(false, null)
            true
        }.getOrDefault(false)
    }

    fun answerWaitingAndReplace(
        waiting: Call?,
        previous: Call?
    ): Boolean {
        val incoming = waiting ?: return false
        val current = previous ?: return false

        if (
            incoming.getStateCompat() != Call.STATE_RINGING ||
            incoming === current
        ) {
            return false
        }

        pendingMerge = null
        pendingReplacement = PendingReplacement(incoming, current)

        val accepted = runCatching {
            incoming.answer(VideoProfile.STATE_AUDIO_ONLY)
            true
        }.getOrDefault(false)

        if (!accepted) {
            pendingReplacement = null
        }

        return accepted
    }

    fun answerWaitingAndMerge(
        waiting: Call?,
        current: Call?
    ): Boolean {
        val incoming = waiting ?: return false
        val existing = current ?: return false

        if (
            incoming.getStateCompat() != Call.STATE_RINGING ||
            incoming === existing
        ) {
            return false
        }

        pendingReplacement = null
        val pending = PendingMerge(existing, incoming)
        pendingMerge = pending

        val accepted = runCatching {
            incoming.answer(VideoProfile.STATE_AUDIO_ONLY)
            true
        }.getOrDefault(false)

        if (!accepted) {
            pendingMerge = null
            return false
        }

        // Allow Telecom to publish conferenceable calls.
        // If merging is unsupported, both calls remain separate.
        Handler(Looper.getMainLooper()).postDelayed({
            if (pendingMerge === pending) {
                tryPendingMerge()

                if (pendingMerge === pending) {
                    pendingMerge = null
                    HUI.showToast(
                        "CONFERENCE NOT AVAILABLE - CALLS KEPT SEPARATE"
                    )
                }
            }
        }, 3500L)

        return true
    }

    fun reject() {
        val ringingCall = callsList.find { it.getStateCompat() == Call.STATE_RINGING }
        if (ringingCall != null) {
            ringingCall.reject(false, null)
        } else {
            val targetCall = getPrimaryCall()
            if (targetCall != null) {
                val state = getState()
                if (state == Call.STATE_RINGING) {
                    targetCall.reject(false, null)
                } else if (state != Call.STATE_DISCONNECTED && state != Call.STATE_DISCONNECTING) {
                    targetCall.disconnect()
                }
            }
        }
    }

    fun toggleHold(): Boolean {
        val targetCall = getPrimaryCall() ?: return false
        val isOnHold = getState() == Call.STATE_HOLDING
        if (isOnHold) {
            targetCall.unhold()
        } else {
            targetCall.hold()
        }
        return !isOnHold
    }

    fun swap() {
        if (callsList.size < 2) return
        val active = callsList.firstOrNull { it.getStateCompat() == Call.STATE_ACTIVE }
        val held = callsList.firstOrNull { it.getStateCompat() == Call.STATE_HOLDING }
        if (active != null && held != null) {
            runCatching { active.hold() }
            runCatching { held.unhold() }
        } else {
            held?.unhold()
        }
    }

    fun merge() {
        val ringingCall = callsList.find { it.getStateCompat() == Call.STATE_RINGING }
        if (ringingCall != null) {
            ringingCall.answer(VideoProfile.STATE_AUDIO_ONLY)
            Handler(Looper.getMainLooper()).postDelayed({
                val targetCall = getPrimaryCall() ?: return@postDelayed
                val conferenceableCalls = targetCall.conferenceableCalls
                if (conferenceableCalls.isNotEmpty()) {
                    targetCall.conference(conferenceableCalls.first())
                } else if (targetCall.hasCapability(Call.Details.CAPABILITY_MERGE_CONFERENCE)) {
                    targetCall.mergeConference()
                }
            }, 600L)
            return
        }

        val targetCall = getPrimaryCall() ?: return
        val conferenceableCalls = targetCall.conferenceableCalls
        if (conferenceableCalls.isNotEmpty()) {
            targetCall.conference(conferenceableCalls.first())
        } else {
            if (targetCall.hasCapability(Call.Details.CAPABILITY_MERGE_CONFERENCE)) {
                targetCall.mergeConference()
            }
        }
    }

    fun keypad(char: Char) {
        val targetCall = getPrimaryCall() ?: return
        if (char in '0'..'9' || char == '*' || char == '#') {
            runCatching {
                targetCall.playDtmfTone(char)
                Handler(Looper.getMainLooper()).postDelayed({
                    runCatching { targetCall.stopDtmfTone() }
                }, 200L)
            }
        }
    }

    fun sendDtmfString(digits: String) {
        val targetCall = getPrimaryCall() ?: return
        val clean = digits.filter { it in '0'..'9' || it == '*' || it == '#' }
        clean.forEachIndexed { index, char ->
            Handler(Looper.getMainLooper()).postDelayed({
                runCatching {
                    targetCall.playDtmfTone(char)
                    Handler(Looper.getMainLooper()).postDelayed({
                        runCatching { targetCall.stopDtmfTone() }
                    }, 150L)
                }
            }, index * 250L)
        }
    }

    fun resolveContactName(context: Context, number: String?): String {
        if (number.isNullOrBlank()) return "Unknown"

        val outgoing = outgoingContact
        if (outgoing != null && (outgoing.number == number || outgoing.name.isNotBlank())) {
            if (outgoing.name.isNotBlank() && outgoing.name != outgoing.number) {
                return outgoing.name
            }
        }

        val resolvedName = runCatching {
            val uri = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number))
            val cursor = context.contentResolver.query(
                uri,
                arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME),
                null, null, null
            )
            cursor?.use {
                if (it.moveToFirst()) {
                    val nameCol = it.getColumnIndex(ContactsContract.PhoneLookup.DISPLAY_NAME)
                    if (nameCol != -1) it.getString(nameCol) else null
                } else null
            }
        }.getOrNull()

        if (!resolvedName.isNullOrBlank()) {
            return resolvedName
        }

        return number
    }

    fun setSpeaker(enabled: Boolean, @Suppress("UNUSED_PARAMETER") context: Context) {
        val route = if (enabled) AudioRoute.SPEAKER else AudioRoute.EARPIECE
        setAudioRoute(route.route)
    }

    fun setMuted(enabled: Boolean, @Suppress("UNUSED_PARAMETER") context: Context) {
        // Telecom owns call microphone state. The callback confirms the actual state.
        _isMuted.value = enabled
        inCallService?.setMuted(enabled)
    }

    fun isDefaultDialer(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = context.getSystemService(Context.ROLE_SERVICE) as? RoleManager
            roleManager?.isRoleHeld(RoleManager.ROLE_DIALER) == true
        } else {
            val telecomManager = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
            telecomManager?.defaultDialerPackage == context.packageName
        }
    }

    fun requestDefaultDialer(context: Context, launcher: ActivityResultLauncher<Intent>? = null) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = context.getSystemService(Context.ROLE_SERVICE) as? RoleManager
            if (roleManager?.isRoleAvailable(RoleManager.ROLE_DIALER) == true && !roleManager.isRoleHeld(RoleManager.ROLE_DIALER)) {
                val intent = roleManager.createRequestRoleIntent(RoleManager.ROLE_DIALER)
                runCatching {
                    if (launcher != null) {
                        launcher.launch(intent)
                    } else {
                        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        context.startActivity(intent)
                    }
                }
            }
        } else {
            val intent = Intent(TelecomManager.ACTION_CHANGE_DEFAULT_DIALER).apply {
                putExtra(TelecomManager.EXTRA_CHANGE_DEFAULT_DIALER_PACKAGE_NAME, context.packageName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(intent) }
        }
    }

    fun bringAppToFront(context: Context) {
        runCatching {
            val intent = Intent(context, com.khaled.frais.ui.main.MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
            context.startActivity(intent)
        }
    }

    fun startCall(contact: DialerContact, context: Context, phoneAccountHandle: android.telecom.PhoneAccountHandle? = null) {
        startCallByNumber(contact.number, context, phoneAccountHandle)
    }

    fun startCallByNumber(number: String, context: Context, phoneAccountHandle: android.telecom.PhoneAccountHandle? = null) {
        isCallCancelledManually = false
        val cleanNumber = number.trim()

        if (cleanNumber.isBlank()) {
            HUI.showToast("INVALID PHONE NUMBER")
            endCall()
            return
        }

        val isUssd = isUssdOrMmiCode(cleanNumber)
        val isPhone = isPhoneNumber(cleanNumber)

        if (!isUssd && !isPhone) {
            HUI.showToast("INVALID PHONE NUMBER")
            endCall()
            return
        }

        if (isUssd) {
            executeUssdCode(cleanNumber, context, phoneAccountHandle)
            return
        }

        val cleanPhoneDigits = cleanNumber.replace(Regex("[^0-9+*#]"), "")
        outgoingContact = DialerContact(id = "", name = number, number = if (cleanPhoneDigits.isNotBlank()) cleanPhoneDigits else number, photoUri = null, timesContacted = 0)
        isCallingActive = true
        isCallScreenExpanded = true
        placeTelecomCall(cleanPhoneDigits.ifBlank { number }, context, phoneAccountHandle)
    }

    private fun isUssdOrMmiCode(number: String): Boolean {
        val trimmed = number.trim()
        if (!trimmed.startsWith("*") && !trimmed.startsWith("#")) return false
        val ussdRegex = Regex("^([*#]+)[0-9*#]+([*#]*)$")
        return ussdRegex.matches(trimmed)
    }

    private fun isPhoneNumber(number: String): Boolean {
        val digits = number.replace(Regex("[^0-9]"), "")
        return digits.length >= 3
    }

    private fun executeUssdCode(code: String, context: Context, phoneAccountHandle: android.telecom.PhoneAccountHandle? = null) {
        isCallingActive = false
        isCallScreenExpanded = false
        outgoingContact = null

        val telecomManager = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
        val hasPermission = ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED

        if (!hasPermission) {
            HUI.showToast("CALL PHONE PERMISSION REQUIRED")
            return
        }

        val handled = runCatching {
            if (telecomManager != null) {
                if (telecomManager.handleMmi(code)) {
                    true
                } else {
                    val uri = Uri.parse("tel:" + Uri.encode(code))
                    val extras = android.os.Bundle().apply {
                        if (phoneAccountHandle != null) {
                            putParcelable(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, phoneAccountHandle)
                        }
                    }
                    telecomManager.placeCall(uri, extras)
                    true
                }
            } else {
                false
            }
        }.getOrDefault(false)

        if (!handled) {
            runCatching {
                val intent = Intent(Intent.ACTION_CALL, Uri.parse("tel:" + Uri.encode(code))).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    if (phoneAccountHandle != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        putExtra(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, phoneAccountHandle)
                    }
                }
                context.startActivity(intent)
            }.onFailure {
                HUI.showToast("FAILED TO EXECUTE USSD CODE")
            }
        }
    }

    private fun placeTelecomCall(number: String, context: Context, phoneAccountHandle: android.telecom.PhoneAccountHandle? = null) {
        val cleanNumber = number.replace(Regex("[^0-9+*#]"), "")
        val targetNumber = if (cleanNumber.isNotBlank()) cleanNumber else number

        if (targetNumber.isBlank()) {
            HUI.showToast("INVALID PHONE NUMBER")
            endCall()
            return
        }

        if (!isDefaultDialer(context)) {
            requestDefaultDialer(context)
        }

        val telecomManager = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
        val hasPermission = ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED

        if (!hasPermission) {
            HUI.showToast("CALL PHONE PERMISSION REQUIRED")
            endCall()
            return
        }

        val placed = runCatching {
            if (telecomManager != null) {
                val uri = Uri.fromParts("tel", targetNumber, null)
                val extras = android.os.Bundle().apply {
                    if (phoneAccountHandle != null) {
                        putParcelable(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, phoneAccountHandle)
                    }
                }
                telecomManager.placeCall(uri, extras)
                true
            } else {
                false
            }
        }.getOrDefault(false)

        if (!placed) {
            runCatching {
                val intent = Intent(Intent.ACTION_CALL, Uri.parse("tel:$targetNumber")).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            }.onFailure {
                HUI.showToast("FAILED TO PLACE CALL")
                endCall()
            }
        }

        bringAppToFront(context)
    }

    fun endCall() {
        isCallCancelledManually =
            outgoingContact != null && isCallingActive && callsList.isEmpty()
        reject()
        isCallingActive = false
        isCallScreenExpanded = false
        isCallDialpadRequested = false
        outgoingContact = null
        callAnsweredTimeMs = 0L
        pendingReplacement = null
        pendingMerge = null
        _waitingCall.value = null
        _callState.value = Call.STATE_NEW
        _phoneState.value = PhoneState.NoCall
        _activeCall.value = null
        callsList.clear()
    }

    fun hasSystemAlertPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            android.provider.Settings.canDrawOverlays(context)
        } else {
            true
        }
    }

    fun requestSystemAlertPermission(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !hasSystemAlertPermission(context)) {
            runCatching {
                val intent = Intent(
                    android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:${context.packageName}")
                ).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            }
        }
    }
}
