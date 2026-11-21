package com.khaled.frais.ui.dialer

import android.os.Build
import android.provider.CallLog
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PhoneMissed
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khaled.frais.ui.components.NothingDivider
import com.khaled.frais.ui.theme.NothingRed
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RecentCallsList(
    recentCalls: List<RecentCallItem>,
    onCallClick: (DialerContact) -> Unit,
    onDeleteRecent: (RecentCallItem) -> Unit = {},
    modifier: Modifier = Modifier
) {
    if (recentCalls.isEmpty()) {
        Box(
            modifier = modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Text("NO RECENT CALLS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }

    val dateFormatter = SimpleDateFormat("MMM d, yyyy • HH:mm", Locale.getDefault())
    val haptics = LocalHapticFeedback.current
    var selectedRecentForOptions by remember { mutableStateOf<RecentCallItem?>(null) }
    var dismissedMissedCallId by remember(recentCalls) { mutableStateOf<String?>(null) }

    val lastMissedCall = remember(recentCalls, dismissedMissedCallId) {
        recentCalls.firstOrNull { item ->
            if (item.id == dismissedMissedCallId) return@firstOrNull false
            val isRejected = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) item.type == CallLog.Calls.REJECTED_TYPE else false
            val isMissed = item.type == CallLog.Calls.MISSED_TYPE || isRejected
            val isBlocked = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) item.type == CallLog.Calls.BLOCKED_TYPE else false
            
            if (!(isMissed || isBlocked)) return@firstOrNull false

            val normalizedItemNum = item.number.replace(Regex("[^0-9+]"), "")
            val hasCalledBack = recentCalls.any { other ->
                val otherNum = other.number.replace(Regex("[^0-9+]"), "")
                other.type == CallLog.Calls.OUTGOING_TYPE && otherNum == normalizedItemNum && other.date >= item.date
            }

            !hasCalledBack
        }
    }

    val filteredRecents = remember(recentCalls, lastMissedCall) {
        if (lastMissedCall != null) {
            recentCalls.filter { it.id != lastMissedCall.id }
        } else {
            recentCalls
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        if (lastMissedCall != null) {
            Text(
                text = "MISSED CALL",
                style = MaterialTheme.typography.labelSmall,
                color = NothingRed,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .combinedClickable(
                        onClick = {
                            dismissedMissedCallId = lastMissedCall.id
                            onCallClick(DialerContact(lastMissedCall.id, lastMissedCall.name, lastMissedCall.number, null, 0))
                        },
                        onLongClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            selectedRecentForOptions = lastMissedCall
                        }
                    )
            ) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, NothingRed.copy(alpha = 0.5f)),
                    tonalElevation = 6.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = NothingRed.copy(alpha = 0.15f),
                                modifier = Modifier.size(48.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.PhoneMissed,
                                        contentDescription = "Missed call",
                                        tint = NothingRed,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                            Column(
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = lastMissedCall.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    softWrap = true
                                )
                                Text(
                                    text = com.khaled.frais.utils.HFormatting.formatPhoneNumber(lastMissedCall.number),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontFamily = FontFamily.Monospace,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    softWrap = true
                                )
                                Text(
                                    text = "Missed at ${dateFormatter.format(Date(lastMissedCall.date))}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    softWrap = true
                                )
                            }
                        }

                        Button(
                            onClick = {
                                dismissedMissedCallId = lastMissedCall.id
                                onCallClick(DialerContact(lastMissedCall.id, lastMissedCall.name, lastMissedCall.number, null, 0))
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = NothingRed),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                            modifier = Modifier.fillMaxWidth().height(42.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Call,
                                contentDescription = "Call back",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("CALL BACK", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
        }

        if (filteredRecents.isNotEmpty()) {
            Text(
                text = "RECENTS",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)
            )

            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp)
            ) {
                items(filteredRecents, key = { it.id }) { item ->
                    val isRejected = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) item.type == CallLog.Calls.REJECTED_TYPE else false
                    val isMissed = item.type == CallLog.Calls.MISSED_TYPE || isRejected
                    val isBlocked = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) item.type == CallLog.Calls.BLOCKED_TYPE else false

                    val isOutgoing = item.type == CallLog.Calls.OUTGOING_TYPE
                    val isIncoming = !isOutgoing

                    val isAnswered = when {
                        isMissed || isRejected || isBlocked -> false
                        isOutgoing -> item.duration > 0L
                        else -> true
                    }

                    val iconColor = if (isAnswered) Color(0xFF4CAF50) else NothingRed
                    val handIcon = Icons.Default.TouchApp

                    ListItem(
                        headlineContent = {
                            Text(
                                text = item.name,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        supportingContent = {
                            Text(
                                text = "${com.khaled.frais.utils.HFormatting.formatPhoneNumber(item.number)} • ${dateFormatter.format(Date(item.date))}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        leadingContent = {
                            Surface(
                                shape = CircleShape,
                                color = iconColor.copy(alpha = 0.15f),
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = handIcon,
                                        contentDescription = if (isIncoming) "Incoming call" else "Outgoing call",
                                        tint = iconColor,
                                        modifier = Modifier
                                            .size(20.dp)
                                            .graphicsLayer(
                                                scaleX = if (isIncoming) 1f else -1f
                                            )
                                    )
                                }
                            }
                        },
                        trailingContent = {
                            if (item.duration > 0) {
                                val durationStr = if (item.duration >= 60) {
                                    "${item.duration / 60}m ${item.duration % 60}s"
                                } else {
                                    "${item.duration}s"
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                                ) {
                                    Text(
                                        text = durationStr,
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp
                                    )
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .combinedClickable(
                                onClick = {
                                    onCallClick(DialerContact(item.id, item.name, item.number, null, 0))
                                },
                                onLongClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    selectedRecentForOptions = item
                                }
                            )
                    )
                    NothingDivider(modifier = Modifier.padding(horizontal = 16.dp))
                }
            }
        } else {
            Spacer(modifier = Modifier.weight(1f))
        }
    }

    if (selectedRecentForOptions != null) {
        RecentItemOptionsDialog(
            recentCall = selectedRecentForOptions!!,
            onDismiss = { selectedRecentForOptions = null },
            onDeleteRecent = {
                val item = selectedRecentForOptions!!
                selectedRecentForOptions = null
                onDeleteRecent(item)
            }
        )
    }
}
