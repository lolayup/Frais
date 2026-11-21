package com.khaled.frais.features.widgets

import android.telecom.Call
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.khaled.frais.services.CallManager
import com.khaled.frais.ui.theme.NothingRed

@Composable
fun IncomingCallWidget(
    call: Call,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val rawNumber = call.details?.handle?.schemeSpecificPart ?: "Unknown"
    var resolvedName by remember(rawNumber) { mutableStateOf(rawNumber) }

    LaunchedEffect(rawNumber) {
        if (rawNumber.isNotBlank() && rawNumber != "Unknown") {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                val name = CallManager.resolveContactName(context, rawNumber)
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                    resolvedName = name
                }
            }
        }
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, NothingRed.copy(alpha = 0.5f)),
        tonalElevation = 8.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "INCOMING CALL",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = NothingRed
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = resolvedName,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (rawNumber.isNotBlank() && rawNumber != "Unknown" && rawNumber != resolvedName) {
                        Text(
                            text = rawNumber,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Cancel / Reject Button
                Button(
                    onClick = { runCatching { call.reject(false, null) } },
                    modifier = Modifier.weight(1f).height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = NothingRed)
                ) {
                    Icon(Icons.Default.CallEnd, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("CANCEL", fontWeight = FontWeight.Bold)
                }

                // Answer / Accept Button
                Button(
                    onClick = { CallManager.accept() },
                    modifier = Modifier.weight(1f).height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF34C759))
                ) {
                    Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("ANSWER", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
