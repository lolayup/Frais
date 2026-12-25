package com.khaled.frais.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khaled.frais.features.notifications.CapturedNotificationItem
import com.khaled.frais.features.notifications.HNotificationHub
import com.khaled.frais.utils.HUI

@Composable
fun QuickReplyDialog(
    item: CapturedNotificationItem,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var replyText by remember { mutableStateOf("") }

    NothingDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(
                    text = "REPLY TO ${item.appName.uppercase()}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        text = {
            Column {
                Text(
                    text = "\"${item.text}\"",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = replyText,
                    onValueChange = { replyText = it },
                    placeholder = { Text("Type reply...") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.extraSmall,
                    singleLine = true
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (replyText.isNotBlank()) {
                        val sent = HNotificationHub.sendReply(item, replyText.trim(), context)
                        if (sent) {
                            HUI.showToast("REPLY SENT")
                        } else {
                            HUI.showToast("FAILED TO SEND REPLY")
                        }
                        onDismiss()
                    }
                },
                shape = MaterialTheme.shapes.extraSmall,
                enabled = replyText.isNotBlank()
            ) {
                Text("SEND")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("CANCEL")
            }
        },
        shape = MaterialTheme.shapes.extraSmall
    )
}
