package com.khaled.frais.features.widgets

import androidx.compose.animation.*
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import com.khaled.frais.services.CallManager
import com.khaled.frais.ui.components.GlyphState
import com.khaled.frais.utils.HMedia

@Composable
fun AutoMediaGlyphWidget(
    isLoading: Boolean,
    isFreezing: Boolean,
    transientState: GlyphState?,
    currentFilter: String?,
    appCount: Int,
    actionableAppsCount: Int,
    modifier: Modifier = Modifier,
    actionablePrivateAppsCount: Int = 0,
    isPrivateAuthenticated: Boolean = false,
    totalAppCount: Int = 0,
    totalFilterCount: Int = 0,
    filterAppCount: Int = appCount,
    systemAppsCount: Int = 0,
    frozenAppsCount: Int = 0,
) {
    val mediaState by HMedia.mediaState.collectAsState()
    val activeCall by CallManager.activeCall.collectAsState()
    val isInCall = CallManager.isCallingActive || activeCall != null
    val isMediaPlaying = !isInCall && mediaState.hasSession && mediaState.isPlaying

    AnimatedContent(
        targetState = isMediaPlaying,
        transitionSpec = {
            (fadeIn() + slideInVertically { it / 2 }) togetherWith (fadeOut() + slideOutVertically { -it / 2 })
        },
        label = "MediaGlyphSwitch",
        modifier = modifier.fillMaxWidth()
    ) { playing ->
        if (playing) {
            MediaControlWidget()
        } else {
            StatusInfoBarWidget()
        }
    }
}
