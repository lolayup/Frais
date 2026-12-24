package com.khaled.frais.ui.dialer

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.CallLog
import android.provider.ContactsContract
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khaled.frais.services.CallManager
import com.khaled.frais.ui.components.GlyphEngine
import com.khaled.frais.ui.components.GlyphMatrix
import com.khaled.frais.ui.theme.NothingRed
import kotlinx.coroutines.launch
import java.util.*
import kotlin.math.abs

data class GroupedRecentCallItem(
    val primaryItem: RecentCallItem,
    val count: Int,
    val items: List<RecentCallItem>
)

fun groupConsecutiveRecentCalls(calls: List<RecentCallItem>): List<GroupedRecentCallItem> {
    if (calls.isEmpty()) return emptyList()
    val grouped = mutableListOf<GroupedRecentCallItem>()
    var currentGroup = mutableListOf<RecentCallItem>()
    var currentNum = ""

    fun normalizeNum(num: String): String = num.replace(Regex("[^0-9+]"), "").takeLast(10)

    for (call in calls) {
        val norm = normalizeNum(call.number)
        if (currentGroup.isEmpty()) {
            currentGroup.add(call)
            currentNum = norm
        } else if (norm.isNotBlank() && norm == currentNum) {
            currentGroup.add(call)
        } else {
            grouped.add(GroupedRecentCallItem(primaryItem = currentGroup.first(), count = currentGroup.size, items = currentGroup.toList()))
            currentGroup = mutableListOf(call)
            currentNum = norm
        }
    }
    if (currentGroup.isNotEmpty()) {
        grouped.add(GroupedRecentCallItem(primaryItem = currentGroup.first(), count = currentGroup.size, items = currentGroup.toList()))
    }
    return grouped
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RecentCallsList(
    recentCalls: List<RecentCallItem>,
    dismissedMissedCallIds: Set<String> = emptySet(),
    onDismissMissed: (String) -> Unit = {},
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

    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    var expandedItemId by remember { mutableStateOf<String?>(null) }

    val unansweredCalls = remember(recentCalls, dismissedMissedCallIds) {
        recentCalls.filter { item ->
            if (item.id in dismissedMissedCallIds) return@filter false
            val isRejected = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) item.type == CallLog.Calls.REJECTED_TYPE else false
            val isMissed = item.type == CallLog.Calls.MISSED_TYPE || isRejected
            val isBlocked = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) item.type == CallLog.Calls.BLOCKED_TYPE else false
            
            if (!(isMissed || isBlocked)) return@filter false

            val normalizedItemNum = item.number.replace(Regex("[^0-9+]"), "")
            val hasCalledBack = recentCalls.any { other ->
                val otherNum = other.number.replace(Regex("[^0-9+]"), "")
                other.type == CallLog.Calls.OUTGOING_TYPE && otherNum == normalizedItemNum && other.date >= item.date
            }

            !hasCalledBack
        }
    }

    val lastMissedCall = unansweredCalls.firstOrNull()
    val nextMissedCall = if (unansweredCalls.size > 1) unansweredCalls[1] else null
    val missedCount = unansweredCalls.size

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

            val density = LocalDensity.current
            val offsetX = remember(lastMissedCall.id) { Animatable(0f) }
            val offsetY = remember(lastMissedCall.id) { Animatable(0f) }
            val coroutineScope = rememberCoroutineScope()

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            ) {
                if (nextMissedCall != null) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer {
                                scaleX = 0.94f
                                scaleY = 0.94f
                                translationY = 12.dp.toPx()
                                alpha = 0.45f
                            },
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, NothingRed.copy(alpha = 0.3f)),
                        tonalElevation = 2.dp
                    ) {
                        Box(modifier = Modifier.height(110.dp)) {}
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            translationX = offsetX.value
                            translationY = offsetY.value
                            rotationY = (offsetX.value / 15f).coerceIn(-45f, 45f)
                            rotationX = (-offsetY.value / 15f).coerceIn(-45f, 45f)
                            cameraDistance = 8f * density.density
                            alpha = 1f - (abs(offsetX.value) / 600f + abs(offsetY.value) / 480f).coerceIn(0f, 0.9f)
                        }
                        .pointerInput(lastMissedCall.id) {
                            detectVerticalDragGestures(
                                onVerticalDrag = { change, dragAmount ->
                                    change.consume()
                                    coroutineScope.launch {
                                        offsetY.snapTo(offsetY.value + dragAmount)
                                    }
                                },
                                onDragEnd = {
                                    coroutineScope.launch {
                                        if (abs(offsetX.value) > 160f || abs(offsetY.value) > 120f) {
                                            val targetX = if (offsetX.value > 0f) 1000f else -1000f
                                            offsetX.animateTo(targetX, tween(200))
                                            onDismissMissed(lastMissedCall.id)
                                            offsetX.snapTo(0f)
                                            offsetY.snapTo(0f)
                                        } else {
                                            launch { offsetX.animateTo(0f, spring()) }
                                            launch { offsetY.animateTo(0f, spring()) }
                                        }
                                    }
                                },
                                onDragCancel = {
                                    coroutineScope.launch {
                                        launch { offsetX.animateTo(0f, spring()) }
                                        launch { offsetY.animateTo(0f, spring()) }
                                    }
                                }
                            )
                        }
                        .clickable {
                            if (abs(offsetX.value) < 10f && abs(offsetY.value) < 10f) {
                                onDismissMissed(lastMissedCall.id)
                                onCallClick(DialerContact(lastMissedCall.id, lastMissedCall.name, lastMissedCall.number, null, 0))
                            }
                        }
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
                                GlyphMatrix(
                                    modifier = Modifier.size(40.dp),
                                    pattern = GlyphEngine.Patterns.PHONE_INCOMING,
                                    secondaryPattern = GlyphEngine.Patterns.ALERT_DOT,
                                    accentColor = NothingRed,
                                    isPulsing = true
                                )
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
                                        text = com.khaled.frais.utils.HFormatting.formatPhoneNumberAnnotated(
                                            lastMissedCall.number,
                                            baseColor = MaterialTheme.colorScheme.onSurface,
                                            boldColor = MaterialTheme.colorScheme.primary
                                        ),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontFamily = FontFamily.Monospace,
                                        softWrap = true
                                    )
                                    Text(
                                        text = "Missed at ${com.khaled.frais.utils.HFormatting.formatCallDate(lastMissedCall.date)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        softWrap = true
                                    )
                                }
                            }

                            Button(
                                onClick = {
                                    onDismissMissed(lastMissedCall.id)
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

                if (missedCount > 1) {
                    Surface(
                        shape = CircleShape,
                        color = NothingRed,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(12.dp)
                            .size(24.dp),
                        shadowElevation = 4.dp
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = missedCount.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
        }

        val groupedRecents = remember(filteredRecents) { groupConsecutiveRecentCalls(filteredRecents) }

        if (groupedRecents.isNotEmpty()) {
            Text(
                text = "RECENTS",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)
            )

            val listState = androidx.compose.foundation.lazy.rememberLazyListState()
            val firstItemId = remember(filteredRecents) { filteredRecents.firstOrNull()?.id }

            LaunchedEffect(firstItemId) {
                if (firstItemId != null) {
                    listState.animateScrollToItem(0)
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp)
            ) {
                items(groupedRecents, key = { it.primaryItem.id }) { grouped ->
                    val item = grouped.primaryItem
                    val isExpanded = expandedItemId == item.id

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

                    val iconColor = if (isAnswered) Color(0xFF34C759) else NothingRed
                    val isRegisteredContact = item.name.isNotBlank() && item.name != item.number && item.name != "Unknown"

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .animateContentSize(animationSpec = spring())
                            .clickable {
                                expandedItemId = if (isExpanded) null else item.id
                            },
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFF141416),
                        border = BorderStroke(0.5.dp, if (isExpanded) Color(0xFF7C7CFF).copy(alpha = 0.5f) else Color.White.copy(alpha = 0.08f)),
                        tonalElevation = 0.dp
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = iconColor.copy(alpha = 0.12f),
                                    modifier = Modifier.size(42.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        val glyphPattern = if (isIncoming) {
                                            GlyphEngine.Patterns.ARROW_DOWN
                                        } else {
                                            GlyphEngine.Patterns.ARROW_UP
                                        }
                                        GlyphMatrix(
                                            modifier = Modifier.size(22.dp),
                                            pattern = glyphPattern,
                                            accentColor = iconColor
                                        )
                                    }
                                }

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = item.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )

                                    Text(
                                        text = item.number,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontFamily = FontFamily.Monospace,
                                        color = Color(0xFF9A9AA8),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Column(
                                    horizontalAlignment = Alignment.End,
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        if (grouped.count > 1) {
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = Color(0xFF5C5CFF).copy(alpha = 0.2f),
                                                border = BorderStroke(0.5.dp, Color(0xFF5C5CFF).copy(alpha = 0.4f))
                                            ) {
                                                Text(
                                                    text = "${grouped.count}x",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color(0xFF8B8BFF),
                                                    fontSize = 10.sp,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }

                                        Text(
                                            text = com.khaled.frais.utils.HFormatting.formatCallDate(item.date),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFF8A8A9E),
                                            fontSize = 11.sp
                                        )
                                    }

                                    val totalGroupDuration = grouped.items.sumOf { it.duration }
                                    if (totalGroupDuration > 0) {
                                        val durationStr = if (totalGroupDuration >= 60) {
                                            "${totalGroupDuration / 60}m ${totalGroupDuration % 60}s"
                                        } else {
                                            "${totalGroupDuration}s"
                                        }
                                        Text(
                                            text = durationStr,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontFamily = FontFamily.Monospace,
                                            color = Color(0xFF7A7A8E),
                                            fontSize = 10.sp
                                        )
                                    }
                                }
                            }

                            if (isExpanded) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(vertical = 12.dp),
                                    thickness = 0.5.dp,
                                    color = Color.White.copy(alpha = 0.08f)
                                )

                                // Grouped Call Statistics Summary Badges
                                val incCount = grouped.items.count { it.type == CallLog.Calls.INCOMING_TYPE }
                                val outCount = grouped.items.count { it.type == CallLog.Calls.OUTGOING_TYPE }
                                val missedCountGrp = grouped.items.count {
                                    it.type == CallLog.Calls.MISSED_TYPE || (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && it.type == CallLog.Calls.REJECTED_TYPE)
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (incCount > 0) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = Color(0xFF34C759).copy(alpha = 0.15f)
                                        ) {
                                            Text(
                                                text = "INCOMING: $incCount",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF34C759),
                                                fontSize = 10.sp,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }

                                    if (outCount > 0) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = Color(0xFF7C7CFF).copy(alpha = 0.15f)
                                        ) {
                                            Text(
                                                text = "OUTGOING: $outCount",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF9E8BFF),
                                                fontSize = 10.sp,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }

                                    if (missedCountGrp > 0) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = NothingRed.copy(alpha = 0.15f)
                                        ) {
                                            Text(
                                                text = "MISSED: $missedCountGrp",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = NothingRed,
                                                fontSize = 10.sp,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                }

                                Spacer(Modifier.height(10.dp))

                                // Individual Calls Breakdown
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    grouped.items.forEach { subCall ->
                                        val subIsOutgoing = subCall.type == CallLog.Calls.OUTGOING_TYPE
                                        val subIsMissed = subCall.type == CallLog.Calls.MISSED_TYPE || (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && subCall.type == CallLog.Calls.REJECTED_TYPE)
                                        val isUnanswered = subIsMissed || subCall.duration == 0L
                                        val subColor = if (isUnanswered) NothingRed else Color(0xFF34C759)
                                        val subLabel = when {
                                            subIsMissed -> "MISSED"
                                            subIsOutgoing -> if (subCall.duration == 0L) "UNANSWERED OUTGOING" else "OUTGOING"
                                            else -> if (subCall.duration == 0L) "UNANSWERED INCOMING" else "INCOMING"
                                        }
                                        val subDurationStr = if (subCall.duration >= 60) {
                                            "${subCall.duration / 60}m ${subCall.duration % 60}s"
                                        } else if (subCall.duration > 0) {
                                            "${subCall.duration}s"
                                        } else {
                                            "0s"
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Surface(
                                                    shape = CircleShape,
                                                    color = subColor,
                                                    modifier = Modifier.size(6.dp)
                                                ) {}
                                                Text(
                                                    text = "$subLabel • ${com.khaled.frais.utils.HFormatting.formatCallDate(subCall.date)}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Color(0xFF9A9AA8),
                                                    fontSize = 10.sp
                                                )
                                            }

                                            Text(
                                                text = subDurationStr,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontFamily = FontFamily.Monospace,
                                                color = Color(0xFF7A7A8E),
                                                fontSize = 10.sp
                                            )
                                        }
                                    }
                                }

                                Spacer(Modifier.height(14.dp))

                                // Quick Actions Bar (Left to Right: Delete/Save -> Message -> Call)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // Delete Log Button (Far Left)
                                    IconButton(
                                        onClick = {
                                            expandedItemId = null
                                            onDeleteRecent(item)
                                        },
                                        modifier = Modifier.size(38.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = "Delete",
                                            tint = NothingRed,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }

                                    // Add Contact / SAVE Button (If Unregistered)
                                    if (!isRegisteredContact) {
                                        Button(
                                            onClick = {
                                                runCatching {
                                                    val intent = Intent(Intent.ACTION_INSERT, ContactsContract.Contacts.CONTENT_URI).apply {
                                                        putExtra(ContactsContract.Intents.Insert.PHONE, item.number)
                                                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                                                    }
                                                    context.startActivity(intent)
                                                }
                                            },
                                            modifier = Modifier.height(38.dp),
                                            shape = RoundedCornerShape(12.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = Color(0xFF7C7CFF).copy(alpha = 0.2f),
                                                contentColor = Color(0xFF9E8BFF)
                                            )
                                        ) {
                                            Icon(Icons.Default.PersonAdd, contentDescription = "Add Contact", modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("SAVE", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                        }
                                    }

                                    Spacer(Modifier.weight(1f))

                                    // Message Button (Center)
                                    Button(
                                        onClick = {
                                            runCatching {
                                                val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${item.number}")).apply {
                                                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                                                }
                                                context.startActivity(intent)
                                            }
                                        },
                                        modifier = Modifier.height(38.dp),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = Color(0xFF7C7CFF).copy(alpha = 0.2f),
                                            contentColor = Color(0xFF9E8BFF)
                                        )
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.Message, contentDescription = "Message", modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("MESSAGE", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                    }

                                    // Call Button (Far Right: Short Click -> Call Flow, Long Click -> Direct Call)
                                    Surface(
                                        modifier = Modifier
                                            .height(38.dp)
                                            .combinedClickable(
                                                onClick = {
                                                    onCallClick(DialerContact(item.id, item.name, item.number, null, 0))
                                                },
                                                onLongClick = {
                                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    CallManager.startCall(DialerContact(item.id, item.name, item.number, null, 0), context)
                                                }
                                            ),
                                        shape = RoundedCornerShape(12.dp),
                                        color = Color(0xFF34C759)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxHeight()
                                                .padding(horizontal = 14.dp),
                                            horizontalArrangement = Arrangement.Center,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(Icons.Default.Call, contentDescription = "Call", tint = Color.White, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("CALL", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = Color.White)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            Spacer(modifier = Modifier.weight(1f))
        }
    }
}
