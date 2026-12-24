package com.khaled.frais.ui.dialer

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.AudioManager
import android.os.PowerManager
import android.telecom.Call
import androidx.activity.compose.BackHandler
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallMerge
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.focusable
import androidx.compose.ui.focus.FocusRequester
import com.khaled.frais.utils.isConference
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khaled.frais.models.AudioRoute
import com.khaled.frais.models.PhoneState
import com.khaled.frais.services.CallManager
import com.khaled.frais.ui.components.GlyphEngine
import com.khaled.frais.ui.components.GlyphMatrix
import com.khaled.frais.ui.theme.NothingRed
import com.khaled.frais.utils.getStateCompat
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CallInterfaceScreen(
    contact: DialerContact?,
    onEndCall: () -> Unit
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
    var isOnHoldState by remember { mutableStateOf(false) }
    var isMergeActive by remember { mutableStateOf(false) }
    var showKeypadSheet by remember { mutableStateOf(false) }
    var dtmfDigits by remember { mutableStateOf("") }

    val phoneState by CallManager.phoneState.collectAsState()
    val activeCall by CallManager.activeCall.collectAsState()
    val callState by CallManager.callState.collectAsState()

    BackHandler(enabled = CallManager.isCallScreenExpanded) {
        CallManager.isCallScreenExpanded = false
    }

    val rawNumber = activeCall?.details?.handle?.schemeSpecificPart ?: contact?.number ?: ""
    val resolvedName = remember(rawNumber, contact) {
        if (contact != null && contact.name.isNotBlank() && contact.name != contact.number) {
            contact.name
        } else if (rawNumber.isNotBlank()) {
            CallManager.resolveContactName(context, rawNumber)
        } else {
            "UNKNOWN"
        }
    }
    val effectiveContact = remember(resolvedName, rawNumber, contact) {
        contact?.copy(name = resolvedName, number = if (contact.number.isNotBlank()) contact.number else rawNumber)
            ?: DialerContact(id = "", name = resolvedName, number = rawNumber, photoUri = null, timesContacted = 0)
    }

    val isRinging = callState == Call.STATE_RINGING || activeCall?.getStateCompat() == Call.STATE_RINGING
    val isAnswered = callState == Call.STATE_ACTIVE ||
            activeCall?.getStateCompat() == Call.STATE_ACTIVE ||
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

    val isCallHolding = callState == Call.STATE_HOLDING || activeCall?.getStateCompat() == Call.STATE_HOLDING
    val isHoldActive = isOnHoldState || isCallHolding
    val isConferenceCall = activeCall?.isConference() == true
    val isMergedNow = isMergeActive || isConferenceCall

    val timeFormatted = String.format("%02d:%02d", secondsElapsed / 60, secondsElapsed % 60)

    val statusText = when {
        isHoldActive -> "ON HOLD • $timeFormatted"
        isMergedNow -> "CONFERENCE CALL • $timeFormatted"
        isAnswered -> "CONNECTED • $timeFormatted"
        isRinging -> "INCOMING CALL"
        activeCall?.getStateCompat() == Call.STATE_DIALING -> "DIALING..."
        activeCall?.getStateCompat() == Call.STATE_CONNECTING -> "CONNECTING..."
        else -> "CALLING..."
    }

    // Proximity sensor wake lock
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

    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(isRinging) {
        if (isRinging) {
            focusRequester.requestFocus()
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .focusRequester(focusRequester)
            .focusable()
            .onKeyEvent { event ->
                if (isRinging && (event.nativeKeyEvent.keyCode == android.view.KeyEvent.KEYCODE_VOLUME_DOWN || event.nativeKeyEvent.keyCode == android.view.KeyEvent.KEYCODE_VOLUME_UP)) {
                    CallManager.muteRinging()
                    true
                } else {
                    false
                }
            },
        color = MaterialTheme.colorScheme.background
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(24.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Top Navigation Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { CallManager.isCallScreenExpanded = false },
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    ) {
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = "Minimize",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
                    ) {
                        Text(
                            text = "FRAIS TELECOM",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }

                    Spacer(modifier = Modifier.size(44.dp))
                }

                // Middle: Caller Card Header
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = 16.dp)
                ) {
                    // Contact Avatar Badge
                    // GlyphMatrix Avatar Centerpiece with Ambient Glow & Concentric Rings
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.size(130.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(110.dp)
                                .background(
                                    Brush.radialGradient(
                                        colors = listOf(
                                            (if (isRinging) NothingRed else MaterialTheme.colorScheme.primary).copy(alpha = 0.25f),
                                            Color.Transparent
                                        )
                                    ),
                                    shape = CircleShape
                                )
                        )
                        Surface(
                            shape = CircleShape,
                            color = Color.Transparent,
                            border = BorderStroke(1.dp, (if (isRinging) NothingRed else MaterialTheme.colorScheme.primary).copy(alpha = 0.3f)),
                            modifier = Modifier.size(120.dp)
                        ) {}
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.6f),
                            border = BorderStroke(
                                1.5.dp,
                                if (isRinging) NothingRed else MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                            ),
                            modifier = Modifier.size(96.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                val initial = effectiveContact.name.take(1).uppercase()
                                Text(
                                    text = initial.ifBlank { "?" },
                                    style = MaterialTheme.typography.displaySmall,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                    letterSpacing = 2.sp,
                                    color = if (isRinging) NothingRed else MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(24.dp))

                    Text(
                        text = effectiveContact.name,
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(Modifier.height(8.dp))

                    Text(
                        text = effectiveContact.number,
                        style = MaterialTheme.typography.titleMedium,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(Modifier.height(20.dp))

                    val infiniteTransition = rememberInfiniteTransition(label = "StatusPillAnimation")
                    val dotAlpha by infiniteTransition.animateFloat(
                        initialValue = 0.3f,
                        targetValue = 1f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(durationMillis = 750, easing = LinearEasing),
                            repeatMode = RepeatMode.Reverse
                        ),
                        label = "DotAlpha"
                    )
                    val pillAlpha by infiniteTransition.animateFloat(
                        initialValue = 0.1f,
                        targetValue = 0.25f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(durationMillis = 1200, easing = LinearEasing),
                            repeatMode = RepeatMode.Reverse
                        ),
                        label = "PillAlpha"
                    )

                    // Status Badge Pill
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = (if (isRinging) NothingRed else MaterialTheme.colorScheme.primary).copy(alpha = pillAlpha),
                        border = BorderStroke(
                            1.dp,
                            if (isRinging) NothingRed.copy(alpha = 0.6f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                        )
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = if (isRinging) NothingRed else MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .size(8.dp)
                                    .alpha(dotAlpha)
                            ) {}
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp,
                                color = if (isRinging) NothingRed else MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    if (phoneState is PhoneState.TwoCalls) {
                        val twoCalls = phoneState as PhoneState.TwoCalls
                        val ringingCall = if (twoCalls.active.getStateCompat() == Call.STATE_RINGING) twoCalls.active 
                                          else if (twoCalls.onHold.getStateCompat() == Call.STATE_RINGING) twoCalls.onHold 
                                          else null

                        if (ringingCall != null) {
                            val waitingNumber = ringingCall.details?.handle?.schemeSpecificPart ?: ""
                            val waitingName = remember(waitingNumber) { CallManager.resolveContactName(context, waitingNumber) }

                            Spacer(Modifier.height(14.dp))
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = NothingRed.copy(alpha = 0.15f),
                                border = BorderStroke(1.dp, NothingRed.copy(alpha = 0.5f))
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "CALL WAITING: ${waitingName.ifBlank { waitingNumber }}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = NothingRed,
                                        letterSpacing = 1.sp
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Button(
                                            onClick = {
                                                isMergeActive = true
                                                CallManager.merge()
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF34C759)),
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.height(36.dp)
                                        ) {
                                            Icon(Icons.AutoMirrored.Filled.CallMerge, contentDescription = "Merge", modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("ANSWER & MERGE", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                        }

                                        Button(
                                            onClick = {
                                                CallManager.reject()
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = NothingRed),
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.height(36.dp)
                                        ) {
                                            Icon(Icons.Default.CallEnd, contentDescription = "Decline", modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("DECLINE", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        } else {
                            val onHoldNumber = twoCalls.onHold.details?.handle?.schemeSpecificPart ?: ""
                            val onHoldName = remember(onHoldNumber) { CallManager.resolveContactName(context, onHoldNumber) }
                            Spacer(Modifier.height(14.dp))
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (isMergedNow) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = BorderStroke(1.dp, if (isMergedNow) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
                            ) {
                                Text(
                                    text = if (isMergedNow) "CONFERENCE CALL (2 PEOPLE)" else "ON HOLD: $onHoldName",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isMergedNow) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }

                // Controls Block
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                    modifier = Modifier.padding(bottom = 12.dp)
                ) {
                    // Control Grid Buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        NothingCallControlButton(
                            icon = if (isMuted) Icons.Default.MicOff else Icons.Default.Mic,
                            label = if (isMuted) "MUTED" else "MUTE",
                            isActive = isMuted,
                            onClick = {
                                isMuted = !isMuted
                                CallManager.setMuted(isMuted, context)
                            }
                        )
                        Box {
                            NothingCallControlButton(
                                icon = audioIcon,
                                label = audioLabel,
                                isActive = isSpeakerOn,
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
                                }
                            )
                            if (showAudioMenu) {
                                AudioRouteSelectorDialog(
                                    currentRoute = currentRoute,
                                    onDismiss = { showAudioMenu = false }
                                )
                            }
                        }
                        NothingCallControlButton(
                            icon = if (isHoldActive) Icons.Default.PlayArrow else Icons.Default.Pause,
                            label = if (isHoldActive) "RESUME" else "HOLD",
                            isActive = isHoldActive,
                            onClick = {
                                isOnHoldState = CallManager.toggleHold()
                            }
                        )
                        NothingCallControlButton(
                            icon = Icons.Default.Dialpad,
                            label = if (showKeypadSheet) "HIDE" else "KEYPAD",
                            isActive = showKeypadSheet,
                            onClick = {
                                showKeypadSheet = !showKeypadSheet
                            }
                        )
                    }

                    if (phoneState is PhoneState.TwoCalls) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            NothingCallControlButton(
                                icon = Icons.Default.SwapCalls,
                                label = "SWAP",
                                isActive = false,
                                onClick = {
                                    isMergeActive = false
                                    CallManager.swap()
                                }
                            )
                            NothingCallControlButton(
                                icon = Icons.AutoMirrored.Filled.CallMerge,
                                label = "MERGE",
                                isActive = isMergedNow,
                                onClick = {
                                    isMergeActive = true
                                    CallManager.merge()
                                }
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    // Primary Action Buttons
                    if (isRinging) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                onClick = {
                                    CallManager.reject()
                                    onEndCall()
                                },
                                shape = CircleShape,
                                color = NothingRed,
                                modifier = Modifier.size(76.dp),
                                shadowElevation = 10.dp
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.CallEnd,
                                        contentDescription = "Decline Call",
                                        tint = Color.White,
                                        modifier = Modifier.size(36.dp)
                                    )
                                }
                            }

                            Surface(
                                onClick = {
                                    CallManager.accept()
                                },
                                shape = CircleShape,
                                color = Color(0xFF34C759),
                                modifier = Modifier.size(76.dp),
                                shadowElevation = 10.dp
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Call,
                                        contentDescription = "Answer Call",
                                        tint = Color.White,
                                        modifier = Modifier.size(36.dp)
                                    )
                                }
                            }
                        }
                    } else {
                        Surface(
                            onClick = {
                                CallManager.endCall()
                                onEndCall()
                            },
                            shape = CircleShape,
                            color = NothingRed,
                            modifier = Modifier.size(80.dp),
                            shadowElevation = 12.dp
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.CallEnd,
                                    contentDescription = "End Call",
                                    tint = Color.White,
                                    modifier = Modifier.size(38.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // In-Call Dialpad Sheet
        if (showKeypadSheet) {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(
                onDismissRequest = { showKeypadSheet = false },
                sheetState = sheetState,
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = dtmfDigits.ifBlank { "IN-CALL DIALPAD" },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(16.dp))
                    DialerKeypad(
                        enteredNumber = dtmfDigits,
                        onDigitClick = { digit ->
                            dtmfDigits += digit
                            if (digit.isNotEmpty()) {
                                CallManager.keypad(digit.first())
                            }
                        },
                        onDeleteClick = {
                            if (dtmfDigits.isNotEmpty()) dtmfDigits = dtmfDigits.dropLast(1)
                        },
                        onCallClick = {
                            if (dtmfDigits.isNotBlank()) {
                                CallManager.sendDtmfString(dtmfDigits)
                            }
                            showKeypadSheet = false
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun NothingCallControlButton(
    icon: ImageVector,
    label: String,
    isActive: Boolean = false,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            onClick = onClick,
            shape = CircleShape,
            color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(
                1.dp,
                if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
            ),
            modifier = Modifier.size(62.dp),
            shadowElevation = if (isActive) 6.dp else 0.dp
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (isActive) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.5.sp,
            color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
