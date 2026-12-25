package com.khaled.frais.ui.dialer

import android.telecom.Call
import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khaled.frais.services.CallManager
import com.khaled.frais.ui.theme.NothingRed

@Composable
fun InCallOverlay() {
    val activeCall by CallManager.activeCall.collectAsState()
    val callState by CallManager.callState.collectAsState()
    val isCallingActive = CallManager.isCallingActive

    AnimatedVisibility(
        visible = activeCall != null || isCallingActive,
        enter = slideInVertically { it } + fadeIn(),
        exit = slideOutVertically { it } + fadeOut()
    ) {
        val state = activeCall?.state ?: callState
        val isRinging = state == Call.STATE_RINGING
        val callerName = activeCall?.details?.handle?.schemeSpecificPart
            ?: CallManager.outgoingContact?.name
            ?: CallManager.outgoingContact?.number
            ?: "Unknown"

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.92f))
                .pointerInput(Unit) {
                    detectTapGestures { }
                }
                .padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (isRinging) NothingRed.copy(alpha = 0.15f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                    border = BorderStroke(1.dp, if (isRinging) NothingRed.copy(alpha = 0.6f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
                ) {
                    Text(
                        text = if (isRinging) "INCOMING CALL" else "ACTIVE CALL",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.5.sp,
                        color = if (isRinging) NothingRed else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                }

                Spacer(Modifier.height(24.dp))

                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    modifier = Modifier.size(90.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = (callerName.take(1)).uppercase(),
                            style = MaterialTheme.typography.headlineLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))

                Text(
                    text = callerName,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )

                Spacer(Modifier.height(48.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    if (isRinging) {
                        Surface(
                            onClick = {
                                activeCall?.let { runCatching { it.reject(false, null) } }
                                CallManager.endCall()
                            },
                            shape = CircleShape,
                            color = NothingRed,
                            modifier = Modifier.size(76.dp),
                            shadowElevation = 8.dp
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.CallEnd, null, tint = Color.White, modifier = Modifier.size(34.dp))
                            }
                        }

                        Surface(
                            onClick = {
                                CallManager.accept()
                                CallManager.isCallScreenExpanded = false
                            },
                            shape = CircleShape,
                            color = Color(0xFF34C759),
                            modifier = Modifier.size(76.dp),
                            shadowElevation = 8.dp
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Call, null, tint = Color.White, modifier = Modifier.size(34.dp))
                            }
                        }
                    } else {
                        Surface(
                            onClick = {
                                CallManager.endCall()
                            },
                            shape = CircleShape,
                            color = NothingRed,
                            modifier = Modifier.size(76.dp),
                            shadowElevation = 8.dp
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.CallEnd, null, tint = Color.White, modifier = Modifier.size(34.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
