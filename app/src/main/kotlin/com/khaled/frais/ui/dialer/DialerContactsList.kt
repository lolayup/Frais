package com.khaled.frais.ui.dialer

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khaled.frais.services.CallManager
import com.khaled.frais.ui.theme.NothingRed

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DialerContactsList(
    contacts: List<DialerContact>,
    query: String,
    onContactClick: (DialerContact) -> Unit,
    modifier: Modifier = Modifier,
    onContactLongClick: (DialerContact) -> Unit = onContactClick
) {
    val haptics = LocalHapticFeedback.current
    val context = LocalContext.current
    var sortByFreq by remember { mutableStateOf(true) }
    var expandedContactId by remember { mutableStateOf<String?>(null) }

    val filtered = remember(contacts, query, sortByFreq) {
        val cleanQuery = query.trim()
        val digitsQuery = cleanQuery.replace(Regex("[^0-9]"), "")
        val baseList = if (cleanQuery.isBlank()) {
            contacts.distinctBy { it.number.replace(Regex("[^0-9]"), "").takeLast(10) }
        } else {
            contacts.filter {
                it.name.contains(cleanQuery, ignoreCase = true) ||
                it.number.contains(cleanQuery) ||
                (digitsQuery.isNotBlank() && it.number.replace(Regex("[^0-9]"), "").contains(digitsQuery))
            }.distinctBy { it.number.replace(Regex("[^0-9]"), "").takeLast(10) }
        }

        if (sortByFreq) {
            baseList.sortedWith(
                compareByDescending<DialerContact> { it.timesContacted }
                    .thenBy { it.name.lowercase() }
            )
        } else {
            baseList.sortedBy { it.name.lowercase() }
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (sortByFreq) "FREQUENT CONTACTS" else "CONTACTS (A-Z)",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Surface(
                    onClick = { sortByFreq = true },
                    shape = RoundedCornerShape(10.dp),
                    color = if (sortByFreq) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                ) {
                    Text(
                        text = "FREQUENT",
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (sortByFreq) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                Surface(
                    onClick = { sortByFreq = false },
                    shape = RoundedCornerShape(10.dp),
                    color = if (!sortByFreq) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                ) {
                    Text(
                        text = "A-Z",
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (!sortByFreq) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp)
        ) {
            items(filtered, key = { "${it.id}_${it.number}" }) { contact ->
                val isExpanded = expandedContactId == contact.id

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .animateContentSize(animationSpec = spring())
                        .clickable {
                            expandedContactId = if (isExpanded) null else contact.id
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
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                                modifier = Modifier.size(42.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = contact.name.take(1).uppercase(),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FontFamily.Monospace,
                                        color = Color.White
                                    )
                                }
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = contact.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )

                                Text(
                                    text = com.khaled.frais.utils.HFormatting.formatPhoneNumber(contact.number),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = Color(0xFF9A9AA8),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            if (contact.timesContacted > 0) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color(0xFF5C5CFF).copy(alpha = 0.2f),
                                    border = BorderStroke(0.5.dp, Color(0xFF5C5CFF).copy(alpha = 0.4f))
                                ) {
                                    Text(
                                        text = "${contact.timesContacted}x",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF8B8BFF),
                                        fontSize = 10.sp,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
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

                            // Quick Actions Bar (Delete -> Message -> Call)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Delete / Remove Contact Option (Far Left)
                                IconButton(
                                    onClick = {
                                        expandedContactId = null
                                        onContactLongClick(contact)
                                    },
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Delete Contact",
                                        tint = NothingRed,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }

                                Spacer(Modifier.weight(1f))

                                // Message Button (Center)
                                Button(
                                    onClick = {
                                        runCatching {
                                            val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${contact.number}")).apply {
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
                                                onContactClick(contact)
                                            },
                                            onLongClick = {
                                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                CallManager.startCall(contact, context)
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
    }
}
