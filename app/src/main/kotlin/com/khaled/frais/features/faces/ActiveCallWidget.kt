package com.khaled.frais.features.faces

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.AudioManager
import android.os.PowerManager
import android.telecom.Call
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.khaled.frais.models.AudioRoute
import com.khaled.frais.services.CallManager
import com.khaled.frais.ui.theme.NothingRed
import kotlinx.coroutines.delay

@Composable
fun ActiveCallWidget(
    call: Call?,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }

    var isMuted by remember { mutableStateOf(audioManager.isMicrophoneMute) }
    val currentRoute by CallManager.currentAudioRoute.collectAsState()
    val isSpeakerOn = currentRoute == AudioRoute.SPEAKER || currentRoute == AudioRoute.BLUETOOTH
    var showAudioMenu by remember { mutableStateOf(false) }

    val audioLabel = when (currentRoute) {
        AudioRoute.BLUETOOTH -> "BLUETOOTH"
        AudioRoute.SPEAKER -> "SPEAKER ON"
        AudioRoute.WIRED_HEADSET -> "HEADSET"
        else -> "SPEAKER"
    }
    val audioIcon = when (currentRoute) {
        AudioRoute.BLUETOOTH -> Icons.Default.BluetoothAudio
        else -> Icons.AutoMirrored.Filled.VolumeUp
    }

    DisposableEffect(currentRoute) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        val proximitySensor = sensorManager.getDefaultSensor(Sensor.TYPE_PROXIMITY)

        val wakeLock = powerManager.newWakeLock(
            PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK,
            "Frais::CallProximityWakelock"
        )

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent?) {
                event?.let {
                    val distance = it.values[0]
                    val maxRange = proximitySensor?.maximumRange ?: 5f
                    if (distance < maxRange && distance < 4.0f) {
                        if (!wakeLock.isHeld) {
                            runCatching { wakeLock.acquire(10 * 60 * 1000L) }
                        }
                    } else {
                        if (wakeLock.isHeld) {
                            runCatching { wakeLock.release() }
                        }
                    }
                }
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }

        if (currentRoute == AudioRoute.EARPIECE && proximitySensor != null) {
            sensorManager.registerListener(listener, proximitySensor, SensorManager.SENSOR_DELAY_NORMAL)
        }

        onDispose {
            if (proximitySensor != null) {
                sensorManager.unregisterListener(listener)
            }
            if (wakeLock.isHeld) {
                runCatching { wakeLock.release() }
            }
        }
    }

    val contact = CallManager.outgoingContact
    val rawNumber = call?.details?.handle?.schemeSpecificPart ?: contact?.number ?: ""
    var resolvedCallerName by remember(rawNumber) { mutableStateOf(contact?.name ?: if (rawNumber.isNotBlank()) rawNumber else "IN CALL") }

    LaunchedEffect(rawNumber) {
        if (rawNumber.isNotBlank()) {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                val name = CallManager.resolveContactName(context, rawNumber)
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                    resolvedCallerName = name
                }
            }
        }
    }

    val activeCallState by CallManager.callState.collectAsState()
    val isAnswered = activeCallState == android.telecom.Call.STATE_ACTIVE ||
            call?.state == android.telecom.Call.STATE_ACTIVE ||
            CallManager.callAnsweredTimeMs > 0L

    var secondsElapsed by remember { mutableIntStateOf(0) }
    LaunchedEffect(isAnswered) {
        if (isAnswered) {
            val startTime = if (CallManager.callAnsweredTimeMs > 0L) CallManager.callAnsweredTimeMs else System.currentTimeMillis()
            while (true) {
                secondsElapsed = ((System.currentTimeMillis() - startTime) / 1000L).toInt().coerceAtLeast(0)
                delay(1000)
            }
        } else {
            secondsElapsed = 0
        }
    }
    val timeFormatted = String.format("%02d:%02d", secondsElapsed / 60, secondsElapsed % 60)

    val statusHeaderText = when {
        isAnswered -> "ONGOING CALL • $timeFormatted"
        call?.state == android.telecom.Call.STATE_RINGING -> "RINGING..."
        call?.state == android.telecom.Call.STATE_DIALING -> "DIALING..."
        else -> "CALLING..."
    }

    Surface(
        onClick = { CallManager.isCallScreenExpanded = true },
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
        tonalElevation = 8.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = statusHeaderText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = resolvedCallerName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (rawNumber.isNotBlank() && rawNumber != resolvedCallerName) {
                        Text(
                            text = rawNumber,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Button(
                    onClick = { CallManager.endCall() },
                    modifier = Modifier.height(40.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = NothingRed)
                ) {
                    Icon(Icons.Default.CallEnd, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("END", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = {
                        isMuted = !isMuted
                        CallManager.setMuted(isMuted, context)
                    },
                    shape = RoundedCornerShape(12.dp),
                    color = if (isMuted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.weight(1f).height(38.dp).padding(end = 6.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Icon(
                            imageVector = if (isMuted) Icons.Default.MicOff else Icons.Default.Mic,
                            contentDescription = "Mute",
                            tint = if (isMuted) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isMuted) "MUTED" else "MUTE",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isMuted) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Box(modifier = Modifier.weight(1f).padding(start = 6.dp)) {
                    Surface(
                        onClick = {
                            if (CallManager.isBluetoothConnected()) {
                                showAudioMenu = true
                            } else {
                                val nextRoute = if (currentRoute == AudioRoute.SPEAKER) {
                                    android.telecom.CallAudioState.ROUTE_EARPIECE
                                } else {
                                    android.telecom.CallAudioState.ROUTE_SPEAKER
                                }
                                CallManager.setAudioRoute(nextRoute)
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSpeakerOn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth().height(38.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            Icon(
                                imageVector = audioIcon,
                                contentDescription = "Speaker",
                                tint = if (isSpeakerOn) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = audioLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isSpeakerOn) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = showAudioMenu,
                        onDismissRequest = { showAudioMenu = false }
                    ) {
                        CallManager.getSupportedAudioRoutes().forEach { route ->
                            val isSelected = currentRoute == route
                            val label = when (route) {
                                AudioRoute.SPEAKER -> "Speaker"
                                AudioRoute.EARPIECE -> "Earpiece"
                                AudioRoute.BLUETOOTH -> "Bluetooth"
                                AudioRoute.WIRED_HEADSET -> "Wired Headset"
                            }
                            DropdownMenuItem(
                                text = { Text(label, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal) },
                                onClick = {
                                    showAudioMenu = false
                                    CallManager.setAudioRoute(route.route)
                                },
                                leadingIcon = {
                                    if (isSelected) {
                                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
