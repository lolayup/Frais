package com.khaled.frais.ui.dialer

import com.khaled.frais.app.FraisData

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.AudioManager
import android.net.Uri
import android.provider.ContactsContract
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
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.automirrored.filled.CallMerge
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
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
import com.khaled.frais.services.SimManager
import com.khaled.frais.ui.components.GlyphEngine
import com.khaled.frais.ui.components.GlyphMatrix
import com.khaled.frais.ui.theme.NothingRed
import com.khaled.frais.utils.getStateCompat
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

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

    // Remember the last non-speaker route so the avatar can restore it.
    val previousAudioRoute = remember {
        mutableStateOf(AudioRoute.EARPIECE)
    }

    LaunchedEffect(currentRoute) {
        if (currentRoute != AudioRoute.SPEAKER) {
            previousAudioRoute.value = currentRoute
        }
    }

    val isSpeakerOn = currentRoute == AudioRoute.SPEAKER

    val toggleSpeaker = {
        val targetRoute = if (currentRoute == AudioRoute.SPEAKER) {
            previousAudioRoute.value.takeIf {
                it != AudioRoute.SPEAKER
            } ?: AudioRoute.EARPIECE
        } else {
            previousAudioRoute.value = currentRoute
            AudioRoute.SPEAKER
        }

        CallManager.setAudioRoute(targetRoute.route)
    }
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

    LaunchedEffect(CallManager.isCallDialpadRequested) {
        if (CallManager.isCallDialpadRequested) {
            showKeypadSheet = true
            CallManager.isCallDialpadRequested = false
        }
    }

    val phoneState by CallManager.phoneState.collectAsState()
    val activeCall by CallManager.activeCall.collectAsState()
    val waitingCall by CallManager.waitingCall.collectAsState()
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

    val waitingNumber = waitingCall
        ?.details
        ?.handle
        ?.schemeSpecificPart
        .orEmpty()

    val waitingContactInfo by produceState<Pair<String, String?>>(
        initialValue = "WAITING" to null,
        waitingNumber
    ) {
        value = "WAITING" to null

        if (waitingNumber.isNotBlank()) {
            value = withContext(Dispatchers.IO) {
                runCatching {
                    val lookupUri = Uri.withAppendedPath(
                        ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
                        Uri.encode(waitingNumber)
                    )

                    context.contentResolver.query(
                        lookupUri,
                        arrayOf(
                            ContactsContract.PhoneLookup.DISPLAY_NAME,
                            ContactsContract.PhoneLookup.PHOTO_URI
                        ),
                        null,
                        null,
                        null
                    )?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val nameColumn = cursor.getColumnIndex(
                                ContactsContract.PhoneLookup.DISPLAY_NAME
                            )
                            val photoColumn = cursor.getColumnIndex(
                                ContactsContract.PhoneLookup.PHOTO_URI
                            )

                            val name = if (nameColumn >= 0) {
                                cursor.getString(nameColumn)
                            } else null

                            val photo = if (photoColumn >= 0) {
                                cursor.getString(photoColumn)
                            } else null

                            (name?.takeIf { it.isNotBlank() } ?: waitingNumber) to photo
                        } else {
                            waitingNumber to null
                        }
                    } ?: (waitingNumber to null)
                }.getOrDefault(waitingNumber to null)
            }
        }
    }

    val waitingContactName = waitingContactInfo.first
    val waitingPhotoUri = waitingContactInfo.second

    val callerPhotoUri by produceState(
        contact?.photoUri,
        rawNumber,
        contact?.photoUri
    ) {
        value = contact?.photoUri

        if (value.isNullOrBlank() && rawNumber.isNotBlank()) {
            value = withContext(Dispatchers.IO) {
                runCatching {
                    val lookupUri = Uri.withAppendedPath(
                        ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
                        Uri.encode(rawNumber)
                    )

                    context.contentResolver.query(
                        lookupUri,
                        arrayOf(ContactsContract.PhoneLookup.PHOTO_URI),
                        null,
                        null,
                        null
                    )?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val column = cursor.getColumnIndex(
                                ContactsContract.PhoneLookup.PHOTO_URI
                            )
                            if (column >= 0) cursor.getString(column) else null
                        } else null
                    }
                }.getOrNull()
            }
        }
    }

    val ownPhotoUri by produceState<String?>(
        initialValue = null,
        rawNumber,
        contact?.photoUri
    ) {
        value = null

        val ownNumbers = withContext(Dispatchers.IO) {
            SimManager.getOwnPhoneNumbers(context)
        }

        for (ownNumber in ownNumbers) {
            val matchingPhoto = withContext(Dispatchers.IO) {
                findPhoneContactPhotoUri(context, ownNumber)
            }

            if (!matchingPhoto.isNullOrBlank()) {
                value = matchingPhoto
                break
            }
        }
    }

    val isRinging =
        waitingCall?.getStateCompat() == Call.STATE_RINGING ||
        callState == Call.STATE_RINGING ||
        activeCall?.getStateCompat() == Call.STATE_RINGING
    val isAnswered = callState == Call.STATE_ACTIVE ||
            activeCall?.getStateCompat() == Call.STATE_ACTIVE ||
            CallManager.callAnsweredTimeMs > 0L

    val callBackdropPhase = remember { Animatable(0f) }

    val callBackdropReveal by animateFloatAsState(
        targetValue = if (isAnswered) 1f else 0f,
        animationSpec = tween(
            durationMillis = 1100,
            easing = FastOutSlowInEasing
        ),
        label = "CallBackdropReveal"
    )

    val callBackdropBaseColor = MaterialTheme.colorScheme.background

    LaunchedEffect(isAnswered) {
        if (isAnswered) {
            callBackdropPhase.snapTo(0f)
            callBackdropPhase.animateTo(
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(
                        durationMillis = 24000,
                        easing = LinearEasing
                    ),
                    repeatMode = RepeatMode.Reverse
                )
            )
        } else {
            callBackdropPhase.snapTo(0f)
        }
    }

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
    val canSendDtmf = isAnswered && !isHoldActive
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

    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(isRinging) {
        if (isRinging) {
            focusRequester.requestFocus()
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .drawBehind {
                drawCallGeometricBackground(
                    phase = callBackdropPhase.value,
                    reveal = callBackdropReveal,
                    baseColor = callBackdropBaseColor
                )
            }
            .focusRequester(focusRequester)
            .focusable()
            .onKeyEvent { event ->
                if (
                    isRinging &&
                    (
                        event.nativeKeyEvent.keyCode == android.view.KeyEvent.KEYCODE_VOLUME_DOWN ||
                        event.nativeKeyEvent.keyCode == android.view.KeyEvent.KEYCODE_VOLUME_UP
                    )
                ) {
                    CallManager.muteRinging()
                    true
                } else {
                    false
                }
            },
        color = Color.Transparent
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (isAnswered) {
                Text(
                    text = timeFormatted,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Medium,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 2.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            CallMotionStage(
                modifier = Modifier.weight(1f),
                isIncoming = isRinging && waitingCall == null,
                isConnected = isAnswered || isHoldActive,
                isOnHold = isCallHolding,
                callerName = effectiveContact.name,
                callerPhotoUri = callerPhotoUri,
                ownPhotoUri = ownPhotoUri,
                isCallWaiting = waitingCall?.getStateCompat() == Call.STATE_RINGING,
                waitingContactName = waitingContactName,
                waitingPhotoUri = waitingPhotoUri,
                onWaitingMerge = {
                    val incoming = waitingCall
                    val existing = activeCall
                    if (incoming != null && existing != null) {
                        CallManager.answerWaitingAndMerge(incoming, existing)
                    }
                },
                onWaitingReject = {
                    CallManager.rejectWaitingCall(waitingCall)
                },
                onWaitingReplace = {
                    val incoming = waitingCall
                    val existing = activeCall
                    if (incoming != null && existing != null) {
                        CallManager.answerWaitingAndReplace(incoming, existing)
                    }
                },
                isSpeakerOn = isSpeakerOn,
                isMuted = isMuted,
                onOwnAvatarClick = {
                    val nextMuted = !isMuted
                    CallManager.setMuted(nextMuted, context)
                    isMuted = audioManager.isMicrophoneMute
                },
                onCallerAvatarClick = {
                    toggleSpeaker()
                },
                onCallerAvatarLongClick = {
                    dtmfDigits = ""
                    showKeypadSheet = true
                },
                elasticRibbonEnabled = FraisData.elasticCallRibbon,
                onAnswer = {
                    CallManager.accept()
                },
                onReject = {
                    onEndCall()
                },
                onCancel = {
                    onEndCall()
                }
            )
        }
    }

    if (showKeypadSheet) {
        ModalBottomSheet(
            onDismissRequest = {
                showKeypadSheet = false
                dtmfDigits = ""
            },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = "IN-CALL DIALER",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.5.sp
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = dtmfDigits,
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontSize = 32.sp
                        ),
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1
                    )
                }

                DialerKeypadGrid(
                    modifier = Modifier.fillMaxWidth(),
                    enabled = canSendDtmf,
                    onDigitClick = { digit ->
                        dtmfDigits += digit
                        CallManager.keypad(digit.first())
                    }
                )

                // Same footer geometry as the regular dialer.
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Spacer(Modifier.size(76.dp))
                    Spacer(Modifier.size(76.dp))

                    Box(
                        modifier = Modifier.size(76.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (dtmfDigits.isNotEmpty()) {
                            IconButton(
                                onClick = {
                                    dtmfDigits = dtmfDigits.dropLast(1)
                                },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Backspace,
                                    contentDescription = "Delete",
                                    tint = Color(0xFF9E8BFF),
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                    }
                }

                if (!canSendDtmf) {
                    Text(
                        text = if (isHoldActive) {
                            "Resume the call to send keypad tones."
                        } else {
                            "Keypad tones become available after the call is answered."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

private fun findPhoneContactPhotoUri(
    context: Context,
    phoneNumber: String
): String? {
    if (phoneNumber.isBlank()) return null

    return runCatching {
        val lookupUri = Uri.withAppendedPath(
            ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
            Uri.encode(phoneNumber)
        )

        context.contentResolver.query(
            lookupUri,
            arrayOf(ContactsContract.PhoneLookup.PHOTO_URI),
            null,
            null,
            null
        )?.use { cursor ->
            val photoColumn = cursor.getColumnIndex(
                ContactsContract.PhoneLookup.PHOTO_URI
            )

            if (photoColumn < 0) {
                null
            } else {
                var photoUri: String? = null

                while (cursor.moveToNext() && photoUri.isNullOrBlank()) {
                    photoUri = cursor.getString(photoColumn)
                        ?.takeIf { it.isNotBlank() }
                }

                photoUri
            }
        }
    }.getOrNull()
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


/**
 * Animated faceted gradient backdrop for an answered call.
 * Drawn behind all existing call UI.
 */
private fun DrawScope.drawCallGeometricBackground(
    phase: Float,
    reveal: Float,
    baseColor: Color
) {
    drawRect(color = baseColor)

    if (reveal <= 0.001f) return

    val w = size.width
    val h = size.height

    val waveX = kotlin.math.sin(phase.toDouble() * 2.0 * Math.PI).toFloat()
    val waveY = kotlin.math.cos(phase.toDouble() * 2.0 * Math.PI).toFloat()

    val driftX = w * 0.035f * waveX
    val driftY = h * 0.025f * waveY

    val centerX = w * 0.49f + driftX
    val centerY = h * 0.48f + driftY

    // Deep moving gradient.
    drawRect(
        brush = Brush.linearGradient(
            colors = listOf(
                Color(0xFF081323),
                Color(0xFF17102E),
                Color(0xFF0A2634),
                Color(0xFF10142C)
            ),
            start = Offset(-w * 0.12f + driftX, 0f),
            end = Offset(w * 1.08f - driftX, h + driftY)
        ),
        alpha = reveal
    )

    // Purple light field.
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFF6552D8).copy(alpha = 0.34f),
                Color.Transparent
            ),
            center = Offset(w * 0.16f + driftX, h * 0.18f + driftY),
            radius = w * 0.72f
        ),
        radius = w * 0.72f,
        center = Offset(w * 0.16f + driftX, h * 0.18f + driftY),
        alpha = reveal
    )

    // Cyan light field.
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFF12AFC0).copy(alpha = 0.27f),
                Color.Transparent
            ),
            center = Offset(w * 0.87f - driftX, h * 0.77f - driftY),
            radius = w * 0.62f
        ),
        radius = w * 0.62f,
        center = Offset(w * 0.87f - driftX, h * 0.77f - driftY),
        alpha = reveal
    )

    // Upper-left facet.
    val upperLeft = Path().apply {
        moveTo(0f, 0f)
        lineTo(w * 0.64f, 0f)
        lineTo(centerX, centerY)
        lineTo(0f, h * 0.61f)
        close()
    }

    drawPath(
        path = upperLeft,
        brush = Brush.linearGradient(
            colors = listOf(
                Color(0xFF5143A9).copy(alpha = 0.48f),
                Color(0xFF244A80).copy(alpha = 0.22f)
            ),
            start = Offset(0f, 0f),
            end = Offset(centerX, centerY)
        ),
        alpha = reveal
    )

    // Upper-right facet.
    val upperRight = Path().apply {
        moveTo(w * 0.64f, 0f)
        lineTo(w, 0f)
        lineTo(w, h * 0.39f)
        lineTo(centerX, centerY)
        close()
    }

    drawPath(
        path = upperRight,
        brush = Brush.linearGradient(
            colors = listOf(
                Color(0xFF176C88).copy(alpha = 0.36f),
                Color(0xFF30316C).copy(alpha = 0.26f)
            ),
            start = Offset(w * 0.64f, 0f),
            end = Offset(w, h * 0.55f)
        ),
        alpha = reveal
    )

    // Lower-left facet.
    val lowerLeft = Path().apply {
        moveTo(0f, h * 0.61f)
        lineTo(centerX, centerY)
        lineTo(w * 0.38f, h)
        lineTo(0f, h)
        close()
    }

    drawPath(
        path = lowerLeft,
        brush = Brush.linearGradient(
            colors = listOf(
                Color(0xFF392D76).copy(alpha = 0.40f),
                Color(0xFF172B4B).copy(alpha = 0.38f)
            ),
            start = Offset(0f, h * 0.55f),
            end = Offset(w * 0.45f, h)
        ),
        alpha = reveal
    )

    // Lower-right facet.
    val lowerRight = Path().apply {
        moveTo(centerX, centerY)
        lineTo(w, h * 0.39f)
        lineTo(w, h)
        lineTo(w * 0.38f, h)
        close()
    }

    drawPath(
        path = lowerRight,
        brush = Brush.linearGradient(
            colors = listOf(
                Color(0xFF126477).copy(alpha = 0.34f),
                Color(0xFF22254F).copy(alpha = 0.40f)
            ),
            start = Offset(w * 0.58f, h * 0.35f),
            end = Offset(w, h)
        ),
        alpha = reveal
    )

    // Fine geometric separators.
    val separatorColor = Color.White.copy(alpha = 0.13f * reveal)
    val separatorWidth = 1.dp.toPx()

    drawLine(
        color = separatorColor,
        start = Offset(0f, h * 0.61f),
        end = Offset(centerX, centerY),
        strokeWidth = separatorWidth
    )

    drawLine(
        color = separatorColor,
        start = Offset(w * 0.64f, 0f),
        end = Offset(centerX, centerY),
        strokeWidth = separatorWidth
    )

    drawLine(
        color = separatorColor,
        start = Offset(centerX, centerY),
        end = Offset(w, h * 0.39f),
        strokeWidth = separatorWidth
    )

    drawLine(
        color = separatorColor,
        start = Offset(centerX, centerY),
        end = Offset(w * 0.38f, h),
        strokeWidth = separatorWidth
    )

    drawLine(
        color = separatorColor,
        start = Offset(w * 0.38f, h),
        end = Offset(w, h),
        strokeWidth = separatorWidth
    )

    // Dark vignette for readable call controls.
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                Color.Black.copy(alpha = 0.10f),
                Color.Transparent,
                Color.Black.copy(alpha = 0.23f)
            )
        ),
        alpha = reveal
    )
}
