package com.khaled.frais.features.faces

import android.telecom.Call
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.khaled.frais.services.CallManager
import com.khaled.frais.ui.components.GlyphState
import com.khaled.frais.utils.HMedia

enum class TopWidgetFace {
    Call,
    Media,
    Notification,
    StatusInfoBar
}

fun getCurrentTopWidgetFace(
    isInCall: Boolean,
    isMediaPlaying: Boolean,
    hasNotifications: Boolean = false
): TopWidgetFace {
    return when {
        isInCall -> TopWidgetFace.Call
        isMediaPlaying && !isInCall -> TopWidgetFace.Media
        else -> TopWidgetFace.StatusInfoBar
    }
}

@Composable
fun TopWidgetContainer(
    isLoading: Boolean,
    isFreezing: Boolean,
    transientState: GlyphState? = null,
    currentFilter: String?,
    appCount: Int,
    isPrivateAuthenticated: Boolean,
    filterAppCount: Int,
    actionableAppsCount: Int,
    actionablePrivateAppsCount: Int,
    totalAppCount: Int,
    totalFilterCount: Int,
    systemAppsCount: Int,
    frozenAppsCount: Int,
    showStatusInfo: Boolean = true,
    modifier: Modifier = Modifier
) {
    val mediaState by HMedia.mediaState.collectAsState()
    val activeCall by CallManager.activeCall.collectAsState()
    val activeCallState by CallManager.callState.collectAsState()
    val isRinging = (activeCall?.state == Call.STATE_RINGING || activeCallState == Call.STATE_RINGING) &&
                    activeCallState != Call.STATE_ACTIVE &&
                    activeCall?.state != Call.STATE_ACTIVE &&
                    CallManager.callAnsweredTimeMs == 0L
    val isInCall = CallManager.isCallingActive || activeCall != null
    val isMediaPlaying = !isInCall && mediaState.hasSession && mediaState.isPlaying

    val currentTopFace = getCurrentTopWidgetFace(
        isInCall = isInCall,
        isMediaPlaying = isMediaPlaying
    )

    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        when (currentTopFace) {
            TopWidgetFace.Call -> {
                if (isRinging && activeCall != null) {
                    IncomingCallWidget(call = activeCall!!)
                } else {
                    ActiveCallWidget(call = activeCall)
                }
            }
            TopWidgetFace.Media, TopWidgetFace.Notification, TopWidgetFace.StatusInfoBar -> {
                AutoMediaGlyphWidget(
                    isLoading = isLoading,
                    isFreezing = isFreezing,
                    transientState = transientState,
                    currentFilter = currentFilter,
                    appCount = appCount,
                    isPrivateAuthenticated = isPrivateAuthenticated,
                    filterAppCount = filterAppCount,
                    actionableAppsCount = actionableAppsCount,
                    actionablePrivateAppsCount = actionablePrivateAppsCount,
                    totalAppCount = totalAppCount,
                    totalFilterCount = totalFilterCount,
                    systemAppsCount = systemAppsCount,
                    frozenAppsCount = frozenAppsCount,
                    showStatusInfo = showStatusInfo
                )
            }
        }
    }
}
