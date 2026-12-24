package com.khaled.frais.features.faces

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.khaled.frais.features.notifications.HNotificationHub
import com.khaled.frais.services.CallManager
import com.khaled.frais.utils.HMedia

/**
 * Faces Page: Dedicated page presenting notification faces, media controls, and status widgets.
 */
@Composable
fun FacesPage(
    modifier: Modifier = Modifier
) {
    val activeCall by CallManager.activeCall.collectAsState()
    val isInCall = CallManager.isCallingActive || activeCall != null
    val mediaState by HMedia.mediaState.collectAsState()
    val isMediaPlaying = !isInCall && mediaState.hasSession && mediaState.isPlaying
    val notifications by HNotificationHub.notifications.collectAsState()
    val hasNotifications = notifications.isNotEmpty()

    val currentTopFace = getCurrentTopWidgetFace(
        isInCall = isInCall,
        isMediaPlaying = isMediaPlaying,
        hasNotifications = hasNotifications
    )

    val scrollState = rememberScrollState()
    val widgets by WidgetManager.widgetsState.collectAsState()

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // 1. Active Call Widget
            if (isInCall && currentTopFace != TopWidgetFace.Call) {
                ActiveCallWidget(call = activeCall)
            }

            // 2. Media Control Widget
            if (!isInCall && mediaState.hasSession && currentTopFace != TopWidgetFace.Media) {
                MediaControlWidget()
            }

            // 3. Notification Hub Widget
            if (hasNotifications) {
                NotificationHubWidget()
            }

            // 4. User Added Widgets Stack (Adaptive 2-Column Grid)
            if (widgets.isNotEmpty()) {
                WidgetStack(
                    widgets = widgets,
                    onRemoveWidget = { WidgetManager.removeWidget(it) },
                    onGridConfigChange = { widget, height, span, widthFraction ->
                        WidgetManager.updateWidgetGridConfig(widget, height, span, widthFraction)
                    },
                    onMoveUp = { WidgetManager.moveWidgetUp(it) },
                    onMoveDown = { WidgetManager.moveWidgetDown(it) }
                )
            }

            Spacer(Modifier.height(140.dp))
        }
    }
}
