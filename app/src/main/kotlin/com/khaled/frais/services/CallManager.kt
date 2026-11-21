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
import android.telecom.InCallService
import android.telecom.TelecomManager
import android.telecom.VideoProfile
import android.telephony.ServiceState
import android.telephony.TelephonyManager
import androidx.activity.result.ActivityResultLauncher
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

    private val _callState = MutableStateFlow<Int>(Call.STATE_NEW)
    val callState = _callState.asStateFlow()

    private val _currentAudioRoute = MutableStateFlow<AudioRoute>(AudioRoute.EARPIECE)
    val currentAudioRoute = _currentAudioRoute.asStateFlow()

    var outgoingContact by mutableStateOf<DialerContact?>(null)
    var isCallingActive by mutableStateOf(false)
    var isCallScreenExpanded by mutableStateOf(true)
    var isCallCancelledManually by mutableStateOf(false)
    var callAnsweredTimeMs by mutableLongStateOf(0L)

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
        if (!callsList.contains(call)) {
            callsList.add(call)
        }
        call.registerCallback(callCallback)
        updateState()
    }

    fun onCallRemoved(call: Call) {
        call.unregisterCallback(callCallback)
        callsList.remove(call)
        updateState()
    }

    fun onAudioStateChanged(audioState: CallAudioState) {
        val route = AudioRoute.fromRoute(audioState.route) ?: return
        _currentAudioRoute.value = route
    }

    fun muteRinging() {
        (inCallService as? FraisInCallService)?.stopRinging()
    }

    fun getPhoneState(): PhoneState {
        return when (callsList.size) {
            0 -> PhoneState.NoCall
            1 -> PhoneState.SingleCall(callsList.first())
            2 -> {
                val active = callsList.find { it.getStateCompat() == Call.STATE_ACTIVE }
                val newCall = callsList.find { it.getStateCompat() == Call.STATE_CONNECTING || it.getStateCompat() == Call.STATE_DIALING }
                val onHold = callsList.find { it.getStateCompat() == Call.STATE_HOLDING }
                if (active != null && newCall != null) {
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
            if (state == Call.STATE_ACTIVE && callAnsweredTimeMs == 0L) {
                callAnsweredTimeMs = System.currentTimeMillis()
            }
        } else {
            isCallingActive = false
            isCallScreenExpanded = false
            outgoingContact = null
            _callState.value = Call.STATE_NEW
            callAnsweredTimeMs = 0L
        }
    }

    fun getPrimaryCall(): Call? = primaryCall ?: _activeCall.value

    fun getState(): Int = getPrimaryCall()?.getStateCompat() ?: Call.STATE_DISCONNECTED

    private fun getCallAudioState() = inCallService?.callAudioState

    fun getSupportedAudioRoutes(): Array<AudioRoute> {
        return AudioRoute.entries.filter {
            val supportedRouteMask = getCallAudioState()?.supportedRouteMask
            if (supportedRouteMask != null) {
                supportedRouteMask and it.route == it.route
            } else {
                false
            }
        }.toTypedArray()
    }

    fun getCallAudioRoute(): AudioRoute {
        val route = getCallAudioState()?.route ?: return AudioRoute.EARPIECE
        return AudioRoute.fromRoute(route) ?: AudioRoute.EARPIECE
    }

    fun setAudioRoute(newRoute: Int) {
        inCallService?.setAudioRoute(newRoute)
    }

    fun accept() {
        val targetCall = getPrimaryCall()
        targetCall?.answer(VideoProfile.STATE_AUDIO_ONLY)
        if (callAnsweredTimeMs == 0L) {
            callAnsweredTimeMs = System.currentTimeMillis()
        }
        _callState.value = Call.STATE_ACTIVE
    }

    fun reject() {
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
        if (callsList.size > 1) {
            callsList.find { it.getStateCompat() == Call.STATE_HOLDING }?.unhold()
        }
    }

    fun merge() {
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
        targetCall.playDtmfTone(char)
        Handler(Looper.getMainLooper()).postDelayed({
            targetCall.stopDtmfTone()
        }, 300L)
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

    fun setSpeaker(enabled: Boolean, context: Context) {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        audioManager?.let { am ->
            runCatching {
                am.mode = AudioManager.MODE_IN_CALL
                am.isSpeakerphoneOn = enabled
            }
        }
        val route = if (enabled) CallAudioState.ROUTE_SPEAKER else CallAudioState.ROUTE_EARPIECE
        setAudioRoute(route)
    }

    fun setMuted(enabled: Boolean, context: Context) {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        audioManager?.let { am ->
            runCatching {
                am.isMicrophoneMute = enabled
            }
        }
        inCallService?.setMuted(enabled)
    }

    @SuppressLint("MissingPermission")
    private fun isSignalAvailable(context: Context): Boolean {
        return runCatching {
            val telephonyManager = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
                ?: return false

            if (telephonyManager.simState == TelephonyManager.SIM_STATE_ABSENT) {
                return false
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val hasPhoneState = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED
                if (hasPhoneState) {
                    val serviceState = runCatching { telephonyManager.serviceState }.getOrNull()
                    if (serviceState != null && serviceState.state == ServiceState.STATE_OUT_OF_SERVICE) {
                        return false
                    }
                }
            }
            true
        }.getOrDefault(true)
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
        isCallCancelledManually = false
        val cleanNumber = contact.number.replace(Regex("[^0-9+]"), "")
        val cleanContact = contact.copy(number = if (cleanNumber.isNotBlank()) cleanNumber else contact.number)
        outgoingContact = cleanContact
        isCallingActive = true
        isCallScreenExpanded = true
        placeTelecomCall(cleanNumber.ifBlank { contact.number }, context, phoneAccountHandle)
    }

    fun startCallByNumber(number: String, context: Context, phoneAccountHandle: android.telecom.PhoneAccountHandle? = null) {
        isCallCancelledManually = false
        val cleanNumber = number.replace(Regex("[^0-9+]"), "")
        outgoingContact = DialerContact(id = "", name = number, number = if (cleanNumber.isNotBlank()) cleanNumber else number, photoUri = null, timesContacted = 0)
        isCallingActive = true
        isCallScreenExpanded = true
        placeTelecomCall(cleanNumber.ifBlank { number }, context, phoneAccountHandle)
    }

    private fun placeTelecomCall(number: String, context: Context, phoneAccountHandle: android.telecom.PhoneAccountHandle? = null) {
        val cleanNumber = number.replace(Regex("[^0-9+]"), "")
        val targetNumber = if (cleanNumber.isNotBlank()) cleanNumber else number

        if (targetNumber.isBlank()) {
            HUI.showToast("INVALID PHONE NUMBER")
            endCall()
            return
        }

        if (!isSignalAvailable(context)) {
            HUI.showToast("NO SIGNAL - CANNOT PLACE CALL")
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

        if (telecomManager != null) {
            val placed = runCatching {
                val uri = Uri.fromParts("tel", targetNumber, null)
                val extras = android.os.Bundle().apply {
                    if (phoneAccountHandle != null) {
                        putParcelable(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, phoneAccountHandle)
                    }
                }
                telecomManager.placeCall(uri, extras)
                true
            }.getOrDefault(false)

            if (placed) {
                bringAppToFront(context)
                return
            }
        }

        HUI.showToast("FAILED TO PLACE CALL")
        endCall()
    }

    fun endCall() {
        isCallCancelledManually = true
        reject()
        isCallingActive = false
        isCallScreenExpanded = false
        outgoingContact = null
        callAnsweredTimeMs = 0L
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
