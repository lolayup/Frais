package com.khaled.frais.features.faces.call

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khaled.frais.models.AudioRoute
import com.khaled.frais.services.CallManager
import com.khaled.frais.ui.components.GlyphEngine
import com.khaled.frais.ui.components.GlyphMatrix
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

    val activeGlyphPattern = when {
        isMuted -> GlyphEngine.Patterns.PHONE_MUTED
        isSpeakerOn -> GlyphEngine.Patterns.PHONE_SPEAKER
        else -> GlyphEngine.Patterns.PHONE_ACTIVE
    }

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

    DisposableEffect(Unit) {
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

        if (proximitySensor != null) {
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
    val isAnswered = activeCallState == Call.STATE_ACTIVE ||
            call?.state == Call.STATE_ACTIVE ||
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
        call?.state == Call.STATE_RINGING -> "RINGING..."
        call?.state == Call.STATE_DIALING -> "DIALING..."
        else -> "CALLING..."
    }

    Surface(
        onClick = { CallManager.isCallScreenExpanded = true },
        modifier = modifier
            .fillMaxWidth()
            .pointerInput(Unit) {
                // consume touch so it doesn't pass through
            },
        shape = RoundedCornerShape(24.dp),
        color = Color.Transparent,
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)),
        shadowElevation = 0.dp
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
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(6.dp)
                        ) {}
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = statusHeaderText,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    GlyphMatrix(
                        modifier = Modifier.size(34.dp),
                        pattern = activeGlyphPattern,
                        accentColor = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(10.dp))
                    Button(
                        onClick = { CallManager.endCall() },
                        modifier = Modifier.height(38.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = NothingRed)
                    ) {
                        Icon(Icons.Default.CallEnd, contentDescription = "End Call", modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("END", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.Start,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = resolvedCallerName,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (rawNumber.isNotBlank() && rawNumber != resolvedCallerName) {
                        Text(
                            text = rawNumber,
                            style = MaterialTheme.typography.bodyMedium,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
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
                    shape = RoundedCornerShape(14.dp),
                    color = if (isMuted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    border = BorderStroke(1.dp, if (isMuted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)),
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
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSpeakerOn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        border = BorderStroke(1.dp, if (isSpeakerOn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)),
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
