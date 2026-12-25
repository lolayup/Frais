package com.khaled.frais.features.widgets

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.khaled.frais.features.notifications.CapturedNotificationItem
import com.khaled.frais.features.notifications.HNotificationHub
import com.khaled.frais.ui.components.QuickReplyDialog
import com.khaled.frais.utils.HMedia

@Composable
fun NotificationHubWidget(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val notifications by HNotificationHub.notifications.collectAsState()
    val hasPermission = HMedia.isNotificationAccessGranted(context)
    var selectedItemForReply by remember { mutableStateOf<CapturedNotificationItem?>(null) }
    var expandedKeys by remember { mutableStateOf(setOf<String>()) }

    if (!hasPermission || notifications.isEmpty()) return

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 2.dp)
            .animateContentSize(animationSpec = spring(stiffness = Spring.StiffnessMediumLow))
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 280.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 4.dp)
        ) {
            items(notifications, key = { it.key }) { item ->
                val isExpanded = item.key in expandedKeys

                NotificationCard(
                    item = item,
                    isExpanded = isExpanded,
                    onReply = { selectedItemForReply = item },
                    onDismiss = { HNotificationHub.dismissNotification(item.key) },
                    onLongClick = {
                        expandedKeys = if (isExpanded) {
                            expandedKeys - item.key
                        } else {
                            expandedKeys + item.key
                        }
                    }
                )
            }
        }
    }

    selectedItemForReply?.let { item ->
        QuickReplyDialog(
            item = item,
            onDismiss = { selectedItemForReply = null }
        )
    }
}
