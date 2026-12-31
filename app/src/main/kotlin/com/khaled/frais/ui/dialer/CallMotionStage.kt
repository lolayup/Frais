package com.khaled.frais.ui.dialer

import android.graphics.BitmapFactory
import android.media.AudioManager
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalDensity
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.hypot
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun CallMotionStage(
    isIncoming: Boolean,
    isConnected: Boolean,
    callerName: String,
    onAnswer: () -> Unit,
    onReject: () -> Unit,
    onCancel: () -> Unit,
    callerPhotoUri: String? = null,
    ownPhotoUri: String? = null,
    isSpeakerOn: Boolean = false,
    isMuted: Boolean = false,
    onOwnAvatarClick: () -> Unit = {},
    onCallerAvatarClick: () -> Unit = {},
    onCallerAvatarLongClick: () -> Unit = {},
    isCallWaiting: Boolean = false,
    waitingContactName: String = "WAITING",
    waitingPhotoUri: String? = null,
    onWaitingMerge: () -> Unit = {},
    onWaitingReject: () -> Unit = {},
    onWaitingReplace: () -> Unit = {},
    elasticRibbonEnabled: Boolean = false,
    isOnHold: Boolean = false,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .clipToBounds()
    ) {
        val density = LocalDensity.current
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }
        val avatarPx = with(density) { 84.dp.toPx() }
        val avatarWidthPx = with(density) { 96.dp.toPx() }
        val avatarHeightPx = with(density) { 110.dp.toPx() }
        val roamPaddingPx = with(density) { 12.dp.toPx() }

        val roamMinX = roamPaddingPx
        val roamMinY = roamPaddingPx
        val roamMaxX = (widthPx - avatarWidthPx - roamPaddingPx)
            .coerceAtLeast(roamMinX)
        val roamMaxY = (heightPx - avatarHeightPx - roamPaddingPx)
            .coerceAtLeast(roamMinY)

        val roamCenterX = (roamMinX + roamMaxX) / 2f
        val roamCenterY = (roamMinY + roamMaxY) / 2f
        val roamRadiusX = (roamMaxX - roamMinX) * 0.46f
        val roamRadiusY = (roamMaxY - roamMinY) * 0.46f

        // Adjust the actual in-call voice volume, not media or ringtone volume.
        val context = LocalContext.current
        val audioManager = remember(context) {
            context.getSystemService(android.content.Context.AUDIO_SERVICE)
                as AudioManager
        }

        val maxCallVolume = remember(audioManager) {
            audioManager.getStreamMaxVolume(
                AudioManager.STREAM_VOICE_CALL
            ).coerceAtLeast(1)
        }

        var currentCallVolume by remember(audioManager) {
            mutableIntStateOf(
                audioManager.getStreamVolume(AudioManager.STREAM_VOICE_CALL)
            )
        }

        var isVolumeGestureActive by remember {
            mutableStateOf(false)
        }

        val volumeStepPx = with(density) { 30.dp.toPx() }

        val volumeProgress = (
            currentCallVolume.toFloat() / maxCallVolume
        ).coerceIn(0f, 1f)

        // Smoothly enlarge the caller avatar while speaker is enabled.
        val callerAvatarScale by animateFloatAsState(
            targetValue = if (isSpeakerOn) 1.22f else 1f,
            animationSpec = spring(
                dampingRatio = 0.72f,
                stiffness = 180f
            ),
            label = "CallerSpeakerScale"
        )

        var ownDragOffset by remember(isIncoming, isConnected) {
            mutableStateOf(Offset.Zero)
        }

        var isOwnDragging by remember(isIncoming, isConnected) {
            mutableStateOf(false)
        }

        val visualOwnDragOffset by animateOffsetAsState(
            targetValue = if (isOwnDragging) ownDragOffset else Offset.Zero,
            animationSpec = if (isOwnDragging) {
                snap()
            } else {
                spring(
                    dampingRatio = 0.82f,
                    stiffness = 230f
                )
            },
            label = "OwnAvatarReturn"
        )

        var dragOffset by remember(isIncoming, isConnected) {
            mutableStateOf(Offset.Zero)
        }

        var isDragging by remember(isIncoming, isConnected) {
            mutableStateOf(false)
        }

        // Follow the finger immediately while dragging, then spring home.
        val visualDragOffset by animateOffsetAsState(
            targetValue = if (isDragging) dragOffset else Offset.Zero,
            animationSpec = if (isDragging) {
                snap()
            } else {
                spring(
                    dampingRatio = 0.82f,
                    stiffness = 230f
                )
            },
            label = "AvatarReturn"
        )

        var waitingDragOffset by remember(isCallWaiting) {
            mutableStateOf(Offset.Zero)
        }

        var isWaitingDragging by remember(isCallWaiting) {
            mutableStateOf(false)
        }

        var waitingReplaceAnimation by remember(isCallWaiting) {
            mutableStateOf(false)
        }

        val visualWaitingDragOffset by animateOffsetAsState(
            targetValue = waitingDragOffset,
            animationSpec = if (isWaitingDragging) {
                snap()
            } else {
                spring(
                    dampingRatio = 0.82f,
                    stiffness = 210f
                )
            },
            label = "WaitingAvatarMotion"
        )

        val waitingScope = rememberCoroutineScope()

        val latestWaitingMerge by rememberUpdatedState(onWaitingMerge)
        val latestWaitingReject by rememberUpdatedState(onWaitingReject)
        val latestWaitingReplace by rememberUpdatedState(onWaitingReplace)

        val latestAnswer by rememberUpdatedState(onAnswer)
        val latestReject by rememberUpdatedState(onReject)
        val latestCancel by rememberUpdatedState(onCancel)

        // Ribbon animation has its own phase. Avatar roaming is random,
        // slow and independent from the ribbon.
        val ribbonTransition = rememberInfiniteTransition(label = "CallRibbon")
        val ribbonPhase by ribbonTransition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * kotlin.math.PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(7600, easing = LinearEasing)
            ),
            label = "RibbonPhase"
        )

        val roamWidth = (roamMaxX - roamMinX).coerceAtLeast(0f)
        val roamHeight = (roamMaxY - roamMinY).coerceAtLeast(0f)

        // Keep a horizontal safety gap so the two avatars never overlap
        // while travelling between their random destinations.
        val minWanderGapX = minOf(
            avatarWidthPx * 1.08f,
            roamWidth * 0.46f
        )

        val initialOwnWander = Offset(
            x = roamMinX + roamWidth * 0.22f,
            y = roamMinY + roamHeight * 0.42f
        )

        val initialCallerWander = Offset(
            x = roamMinX + roamWidth * 0.78f,
            y = roamMinY + roamHeight * 0.58f
        )

        var ownWanderTarget by remember(widthPx, heightPx) {
            mutableStateOf(initialOwnWander)
        }

        var callerWanderTarget by remember(widthPx, heightPx) {
            mutableStateOf(initialCallerWander)
        }

        var wanderDurationMillis by remember(widthPx, heightPx) {
            mutableIntStateOf(24000)
        }

        val ownWanderPosition by animateOffsetAsState(
            targetValue = ownWanderTarget,
            animationSpec = tween(
                durationMillis = wanderDurationMillis,
                easing = FastOutSlowInEasing
            ),
            label = "OwnRandomWander"
        )

        val callerWanderPosition by animateOffsetAsState(
            targetValue = callerWanderTarget,
            animationSpec = tween(
                durationMillis = wanderDurationMillis,
                easing = FastOutSlowInEasing
            ),
            label = "CallerRandomWander"
        )

        LaunchedEffect(isConnected, isCallWaiting, widthPx, heightPx) {
            if (!isConnected && !isCallWaiting) {
                while (true) {
                    val ownMaxX = (
                        roamMaxX - minWanderGapX
                    ).coerceAtLeast(roamMinX)

                    val nextOwnX = roamMinX +
                        kotlin.random.Random.nextFloat() *
                        (ownMaxX - roamMinX).coerceAtLeast(0f)

                    val callerMinX = (
                        nextOwnX + minWanderGapX
                    ).coerceAtMost(roamMaxX)

                    val nextCallerX = callerMinX +
                        kotlin.random.Random.nextFloat() *
                        (roamMaxX - callerMinX).coerceAtLeast(0f)

                    val nextOwnY = roamMinY +
                        kotlin.random.Random.nextFloat() * roamHeight

                    val nextCallerY = roamMinY +
                        kotlin.random.Random.nextFloat() * roamHeight

                    // Each destination is selected independently.
                    // The caller remains to the right of YOU to prevent
                    // their paths from crossing and avatars overlapping.
                    val duration = kotlin.random.Random.nextInt(
                        16500,
                        27501
                    )

                    wanderDurationMillis = duration

                    ownWanderTarget = Offset(nextOwnX, nextOwnY)
                    callerWanderTarget = Offset(nextCallerX, nextCallerY)

                    // Pause briefly at each destination before choosing
                    // two completely new positions.
                    kotlinx.coroutines.delay(
                        duration.toLong() +
                            kotlin.random.Random.nextLong(1500L, 4001L)
                    )
                }
            }
        }

        val ribbonPull by animateFloatAsState(
            targetValue = if (elasticRibbonEnabled && isConnected) 1f else 0f,
            animationSpec = spring(
                dampingRatio = 0.78f,
                stiffness = 75f
            ),
            label = "RibbonPull"
        )

        val originalOwnCenter = 0.35f
        val originalCallerCenter = 0.65f

        val ownCenter = originalOwnCenter + (0.42f - originalOwnCenter) * ribbonPull
        val callerCenter = originalCallerCenter + (0.58f - originalCallerCenter) * ribbonPull

        // Slow random roaming positions.
        val ownRoamX = ownWanderPosition.x
        val ownRoamY = ownWanderPosition.y

        val callerRoamX = callerWanderPosition.x
        val callerRoamY = callerWanderPosition.y

        val ownX = if (isCallWaiting) {
            widthPx * 0.42f - avatarPx / 2f
        } else if (isConnected) {
            widthPx * ownCenter - avatarPx / 2f
        } else {
            ownRoamX
        }

        val ownY = if (isCallWaiting) {
            heightPx * 0.68f - avatarPx / 2f
        } else if (isConnected) {
            heightPx * 0.5f - avatarPx / 2f
        } else {
            ownRoamY
        }

        val callerBaseX = if (isCallWaiting) {
            widthPx * 0.20f - avatarPx / 2f
        } else if (isConnected) {
            widthPx * callerCenter - avatarPx / 2f
        } else {
            callerRoamX
        }

        val callerBaseY = if (isCallWaiting) {
            heightPx * 0.24f - avatarPx / 2f
        } else if (isConnected) {
            heightPx * 0.5f - avatarPx / 2f
        } else {
            callerRoamY
        }

        val waitingBaseX = (
            widthPx * 0.72f - avatarPx / 2f
        ).coerceIn(0f, (widthPx - avatarWidthPx).coerceAtLeast(0f))

        val waitingBaseY = (
            heightPx * 0.24f - avatarPx / 2f
        ).coerceIn(0f, (heightPx - avatarHeightPx).coerceAtLeast(0f))

        val latestOwnX by rememberUpdatedState(ownX)
        val latestOwnY by rememberUpdatedState(ownY)

        val renderedOwnX = ownX + visualOwnDragOffset.x
        val renderedOwnY = ownY + visualOwnDragOffset.y

        val mysteryProgress by animateFloatAsState(
            targetValue = if (isOnHold) 1f else 0f,
            animationSpec = tween(durationMillis = 450, easing = FastOutSlowInEasing),
            label = "MysteryAvatarProgress"
        )

        val mysteryBaseX = widthPx * 0.5f - avatarPx / 2f
        val mysteryBaseY = heightPx * 0.78f - avatarPx / 2f

        val waitingAvatarX = waitingBaseX + visualWaitingDragOffset.x
        val waitingAvatarY = waitingBaseY + visualWaitingDragOffset.y

        val contactApproachRadius = with(density) { 155.dp.toPx() }

        val distanceWaitingToContact = hypot(
            waitingAvatarX - (callerBaseX + visualDragOffset.x),
            waitingAvatarY - (callerBaseY + visualDragOffset.y)
        )

        val contactApproachProgress = if (isCallWaiting && isWaitingDragging) {
            (
                (contactApproachRadius - distanceWaitingToContact) /
                    contactApproachRadius
            ).coerceIn(0f, 1f)
        } else {
            0f
        }

        val contactDisplacementProgress by animateFloatAsState(
            targetValue = if (waitingReplaceAnimation) {
                1f
            } else {
                contactApproachProgress
            },
            animationSpec = spring(
                dampingRatio = 0.78f,
                stiffness = 180f
            ),
            label = "ExistingContactDisplacement"
        )

        val contactPushX = -with(density) {
            32.dp.toPx()
        } * contactDisplacementProgress

        val contactPushY = -with(density) {
            12.dp.toPx()
        } * contactDisplacementProgress

        val contactAvatarX =
            callerBaseX + visualDragOffset.x + contactPushX

        val contactAvatarY =
            callerBaseY + visualDragOffset.y + contactPushY

        // Always track the actual animated positions of both avatars.
        val latestCallerBaseX by rememberUpdatedState(callerBaseX)
        val latestCallerBaseY by rememberUpdatedState(callerBaseY)
        val latestRenderedOwnX by rememberUpdatedState(renderedOwnX)
        val latestRenderedOwnY by rememberUpdatedState(renderedOwnY)

        // AvatarBubble is 96dp wide, with an 88dp avatar circle.
        val avatarCenterOffsetX = avatarWidthPx / 2f
        val avatarCenterOffsetY = with(density) { 44.dp.toPx() }

        // The caller must physically reach YOU's avatar.
        val answerDropRadius = with(density) { 84.dp.toPx() }
        val answerGlowRadius = with(density) { 185.dp.toPx() }
        val answerGlowSize = 220.dp
        val answerGlowSizePx = with(density) { answerGlowSize.toPx() }

        val answerTargetDistance = hypot(
            (contactAvatarX + avatarCenterOffsetX) -
                (renderedOwnX + avatarCenterOffsetX),
            (contactAvatarY + avatarCenterOffsetY) -
                (renderedOwnY + avatarCenterOffsetY)
        )

        val answerTargetProgress = if (
            isIncoming && !isConnected && isDragging
        ) {
            (
                (answerGlowRadius - answerTargetDistance) /
                    (answerGlowRadius - answerDropRadius)
            ).coerceIn(0f, 1f)
        } else {
            0f
        }

        val animatedAnswerTargetProgress by animateFloatAsState(
            targetValue = answerTargetProgress,
            animationSpec = spring(
                dampingRatio = 0.72f,
                stiffness = 220f
            ),
            label = "AnswerTargetGlowProgress"
        )

        // A gentle green pulse while the caller approaches YOU.
        val answerGlowPulse by ribbonTransition.animateFloat(
            initialValue = 0.72f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = 650,
                    easing = FastOutSlowInEasing
                ),
                repeatMode = RepeatMode.Reverse
            ),
            label = "AnswerTargetGlowPulse"
        )

        // A deliberate downward swipe ends or rejects the current call.
        // Keep the threshold reachable regardless of the stage height.
        val rejectThreshold = (heightPx * 0.24f).coerceIn(
            with(density) { 110.dp.toPx() },
            with(density) { 180.dp.toPx() }
        )

        val rejectProgress = (visualDragOffset.y / rejectThreshold).coerceIn(0f, 1f)
        val waitingRejectProgress = if (isCallWaiting) {
            (visualWaitingDragOffset.y / rejectThreshold).coerceIn(0f, 1f)
        } else {
            0f
        }
        val rejectionGlow = maxOf(rejectProgress, waitingRejectProgress)

        // Full-stage background gesture layer.
        // Avatar children are drawn above it and keep their own gestures.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(isConnected, audioManager, volumeStepPx) {
                    if (isConnected) {
                        var dragAccumulator = 0f

                        detectVerticalDragGestures(
                            onDragStart = {
                                dragAccumulator = 0f
                                isVolumeGestureActive = true
                                currentCallVolume = audioManager.getStreamVolume(
                                    AudioManager.STREAM_VOICE_CALL
                                )
                            },
                            onVerticalDrag = { change, dragAmount ->
                                change.consume()
                                dragAccumulator += dragAmount

                                // Up = louder.
                                while (dragAccumulator <= -volumeStepPx) {
                                    runCatching {
                                        audioManager.adjustStreamVolume(
                                            AudioManager.STREAM_VOICE_CALL,
                                            AudioManager.ADJUST_RAISE,
                                            0
                                        )
                                    }

                                    currentCallVolume = audioManager.getStreamVolume(
                                        AudioManager.STREAM_VOICE_CALL
                                    )
                                    dragAccumulator += volumeStepPx
                                }

                                // Down = quieter.
                                while (dragAccumulator >= volumeStepPx) {
                                    runCatching {
                                        audioManager.adjustStreamVolume(
                                            AudioManager.STREAM_VOICE_CALL,
                                            AudioManager.ADJUST_LOWER,
                                            0
                                        )
                                    }

                                    currentCallVolume = audioManager.getStreamVolume(
                                        AudioManager.STREAM_VOICE_CALL
                                    )
                                    dragAccumulator -= volumeStepPx
                                }
                            },
                            onDragEnd = {
                                currentCallVolume = audioManager.getStreamVolume(
                                    AudioManager.STREAM_VOICE_CALL
                                )
                                isVolumeGestureActive = false
                            },
                            onDragCancel = {
                                isVolumeGestureActive = false
                            }
                        )
                    }
                }
        )

        // Temporary volume HUD.
        if (isVolumeGestureActive) {
            Surface(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 16.dp),
                shape = CircleShape,
                color = Color(0xE6101724),
                border = BorderStroke(
                    1.dp,
                    Color.White.copy(alpha = 0.14f)
                ),
                shadowElevation = 8.dp
            ) {
                Row(
                    modifier = Modifier.padding(
                        horizontal = 16.dp,
                        vertical = 11.dp
                    ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "CALL VOLUME",
                        color = Color.White,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.1.sp
                    )

                    Canvas(
                        modifier = Modifier
                            .width(76.dp)
                            .height(4.dp)
                    ) {
                        drawRect(
                            color = Color.White.copy(alpha = 0.20f)
                        )

                        if (volumeProgress > 0f) {
                            drawRect(
                                color = Color(0xFF65C5FF),
                                size = size.copy(
                                    width = size.width * volumeProgress
                                )
                            )
                        }
                    }

                    Text(
                        text = "${(volumeProgress * 100f).roundToInt()}%",
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        if (rejectionGlow > 0f) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(280.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color(0xFFFF2020).copy(alpha = rejectionGlow * 0.30f),
                                Color(0xFFFF2020).copy(alpha = rejectionGlow * 0.85f)
                            )
                        )
                    )
            )
        }

        if (elasticRibbonEnabled && isConnected) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val ownStartX = renderedOwnX + avatarPx / 2f
                val ownStartY = renderedOwnY + avatarPx / 2f
                val mysteryTargetX = mysteryBaseX + avatarPx / 2f
                val mysteryTargetY = mysteryBaseY + avatarPx / 2f
                val startX = ownStartX + (mysteryTargetX - ownStartX) * mysteryProgress
                val startY = ownStartY + (mysteryTargetY - ownStartY) * mysteryProgress
                val endX = contactAvatarX + avatarPx / 2f
                val endY = contactAvatarY + avatarPx / 2f

                val middleX = (startX + endX) / 2f
                val wave = with(density) { 15.dp.toPx() } * sin(ribbonPhase * 2f)
                val wave2 = with(density) { 8.dp.toPx() } * cos(ribbonPhase * 1.4f)

                val ribbonPath = Path().apply {
                    moveTo(startX, startY)
                    cubicTo(
                        middleX - wave,
                        startY + wave2,
                        middleX + wave,
                        endY - wave2,
                        endX,
                        endY
                    )
                }

                // Soft outer glow
                drawPath(
                    path = ribbonPath,
                    color = Color(0xFF55B8FF).copy(alpha = 0.18f),
                    style = Stroke(
                        width = with(density) { 15.dp.toPx() },
                        cap = StrokeCap.Round
                    )
                )

                // Main flexible light strip
                drawPath(
                    path = ribbonPath,
                    color = Color(0xFF65C5FF).copy(alpha = 0.82f),
                    style = Stroke(
                        width = with(density) { 4.dp.toPx() },
                        cap = StrokeCap.Round
                    )
                )

                // Thin luminous center
                drawPath(
                    path = ribbonPath,
                    color = Color.White.copy(alpha = 0.48f),
                    style = Stroke(
                        width = with(density) { 1.dp.toPx() },
                        cap = StrokeCap.Round
                    )
                )
            }
        }

        if (animatedAnswerTargetProgress > 0.01f) {
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            (
                                renderedOwnX + avatarCenterOffsetX -
                                    answerGlowSizePx / 2f
                            ).roundToInt(),
                            (
                                renderedOwnY + avatarCenterOffsetY -
                                    answerGlowSizePx / 2f
                            ).roundToInt()
                        )
                    }
                    .size(answerGlowSize)
                    .graphicsLayer {
                        alpha = (
                            animatedAnswerTargetProgress *
                                (0.72f + 0.28f * answerGlowPulse)
                        ).coerceIn(0f, 1f)

                        scaleX = 0.88f + 0.12f * answerGlowPulse
                        scaleY = 0.88f + 0.12f * answerGlowPulse
                    }
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                Color(0xFF35E879).copy(alpha = 0.48f),
                                Color(0xFF35E879).copy(alpha = 0.22f),
                                Color.Transparent
                            )
                        ),
                        CircleShape
                    )
            )
        }

        if (mysteryProgress > 0.01f) {
            Surface(
                modifier = Modifier
                    .offset { IntOffset(mysteryBaseX.roundToInt(), mysteryBaseY.roundToInt()) }
                    .size(96.dp)
                    .graphicsLayer {
                        alpha = mysteryProgress
                        scaleX = 0.55f + 0.45f * mysteryProgress
                        scaleY = 0.55f + 0.45f * mysteryProgress
                    },
                shape = CircleShape,
                color = Color(0xFF3E3E3E),
                border = BorderStroke(2.dp, Color(0xFF7A7A7A).copy(alpha = 0.6f))
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Person,
                        contentDescription = "Unknown",
                        tint = Color(0xFFBDBDBD),
                        modifier = Modifier.size(46.dp)
                    )
                }
            }
        }

        AvatarBubble(
            initial = "Y",
            label = if (isMuted) "YOU · MUTED" else "YOU",
            tint = if (isMuted) {
                Color(0xFFFF5555)
            } else {
                Color(0xFF55B8FF)
            },
            photoUri = ownPhotoUri,
            onClick = onOwnAvatarClick,
            modifier = Modifier
                .offset {
                    IntOffset(
                        renderedOwnX.roundToInt(),
                        renderedOwnY.roundToInt()
                    )
                }
                .pointerInput(isIncoming, isConnected, widthPx, heightPx) {
                    detectDragGestures(
                        onDragStart = {
                            ownDragOffset = Offset.Zero
                            isOwnDragging = true
                        },
                        onDrag = { change, amount ->
                            change.consume()

                            val newX = (
                                latestOwnX + ownDragOffset.x + amount.x
                            ).coerceIn(roamMinX, roamMaxX)

                            val newY = (
                                latestOwnY + ownDragOffset.y + amount.y
                            ).coerceIn(roamMinY, roamMaxY)

                            ownDragOffset = Offset(
                                newX - latestOwnX,
                                newY - latestOwnY
                            )
                        },
                        onDragEnd = {
                            isOwnDragging = false
                        },
                        onDragCancel = {
                            isOwnDragging = false
                        }
                    )
                }
        )

        AvatarBubble(
            initial = callerName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "•",
            label = callerName.trim().ifBlank { if (isIncoming) "CALLER" else "CONTACT" },
            tint = when {
                isSpeakerOn -> Color(0xFF65DDA8)
                isIncoming -> Color(0xFFFF5555)
                else -> Color(0xFF55B8FF)
            },
            photoUri = callerPhotoUri,
            onClick = onCallerAvatarClick,
            onLongClick = onCallerAvatarLongClick,
            scale = callerAvatarScale,
            modifier = Modifier
                .offset {
                    IntOffset(
                        contactAvatarX.roundToInt(),
                        contactAvatarY.roundToInt()
                    )
                }
                .pointerInput(isIncoming, isConnected, widthPx, heightPx) {
                    detectDragGestures(
                        onDragStart = {
                            dragOffset = Offset.Zero
                            isDragging = true
                        },
                        onDrag = { change, amount ->
                            change.consume()
                            dragOffset = Offset(
                                x = (dragOffset.x + amount.x)
                                    .coerceIn(-widthPx * 1.5f, widthPx * 1.5f),
                                y = (dragOffset.y + amount.y)
                                    .coerceIn(-heightPx * 1.5f, heightPx * 1.5f)
                            )
                        },
                        onDragEnd = {
                            val x = dragOffset.x
                            val y = dragOffset.y

                            // Read the latest animated positions at release time.
                            val currentCallerX = latestCallerBaseX
                            val currentCallerY = latestCallerBaseY
                            val currentOwnX = latestRenderedOwnX
                            val currentOwnY = latestRenderedOwnY

                            val callerCenterX =
                                currentCallerX + x + avatarCenterOffsetX
                            val callerCenterY =
                                currentCallerY + y + avatarCenterOffsetY

                            val ownCenterX =
                                currentOwnX + avatarCenterOffsetX
                            val ownCenterY =
                                currentOwnY + avatarCenterOffsetY

                            val distanceToYou = hypot(
                                callerCenterX - ownCenterX,
                                callerCenterY - ownCenterY
                            )

                            val droppedOnYou =
                                distanceToYou <= answerDropRadius

                            val draggedOutside =
                                currentCallerX + x < -avatarPx ||
                                currentCallerX + x > widthPx ||
                                currentCallerY + y < -avatarPx ||
                                currentCallerY + y > heightPx

                            // The caller avatar returns with a spring if no target is hit.
                            isDragging = false

                            when {
                                // Answer only when the caller is dropped onto YOU.
                                isIncoming && !isConnected && droppedOnYou -> {
                                    dragOffset = Offset.Zero
                                    latestAnswer()
                                }

                                // Incoming call: swipe down to reject.
                                isIncoming && !isConnected &&
                                    y >= rejectThreshold -> {
                                    dragOffset = Offset.Zero
                                    latestReject()
                                }

                                // Outgoing or connected call: swipe CONTACT down to end.
                                !isIncoming && y >= rejectThreshold -> {
                                    dragOffset = Offset.Zero
                                    latestCancel()
                                }

                                // Preserve the existing swipe-out cancellation as well.
                                !isIncoming && draggedOutside -> {
                                    dragOffset = Offset.Zero
                                    latestCancel()
                                }

                                else -> {
                                    dragOffset = Offset.Zero
                                }
                            }
                        },
                        onDragCancel = {
                            isDragging = false
                            dragOffset = Offset.Zero
                        }
                    )
                }
        )

        if (isCallWaiting) {
            AvatarBubble(
                initial = waitingContactName
                    .trim()
                    .firstOrNull()
                    ?.uppercaseChar()
                    ?.toString() ?: "+",
                label = waitingContactName.trim().ifBlank { "WAITING" },
                tint = Color(0xFF65C5FF),
                photoUri = waitingPhotoUri,
                modifier = Modifier
                    .offset {
                        IntOffset(
                            waitingAvatarX.roundToInt(),
                            waitingAvatarY.roundToInt()
                        )
                    }
                    .pointerInput(isCallWaiting, widthPx, heightPx) {
                        detectDragGestures(
                            onDragStart = {
                                waitingReplaceAnimation = false
                                waitingDragOffset = visualWaitingDragOffset
                                isWaitingDragging = true
                            },
                            onDrag = { change, amount ->
                                change.consume()

                                waitingDragOffset = Offset(
                                    x = (waitingDragOffset.x + amount.x)
                                        .coerceIn(-widthPx * 1.2f, widthPx * 1.2f),
                                    y = (waitingDragOffset.y + amount.y)
                                        .coerceIn(-heightPx * 1.2f, heightPx * 1.2f)
                                )
                            },
                            onDragEnd = {
                                val x = waitingDragOffset.x
                                val y = waitingDragOffset.y

                                val releasedCenterX =
                                    waitingBaseX + x + avatarPx / 2f
                                val releasedCenterY =
                                    waitingBaseY + y + avatarPx / 2f

                                val youCenterX =
                                    renderedOwnX + avatarPx / 2f
                                val youCenterY =
                                    renderedOwnY + avatarPx / 2f

                                val contactCenterX =
                                    contactAvatarX + avatarPx / 2f
                                val contactCenterY =
                                    contactAvatarY + avatarPx / 2f

                                val distanceToYou = hypot(
                                    releasedCenterX - youCenterX,
                                    releasedCenterY - youCenterY
                                )

                                val distanceToContact = hypot(
                                    releasedCenterX - contactCenterX,
                                    releasedCenterY - contactCenterY
                                )

                                val targetThreshold = with(density) {
                                    150.dp.toPx()
                                }

                                isWaitingDragging = false

                                when {
                                    // Drop B onto YOU: answer and try merging.
                                    distanceToYou <= targetThreshold -> {
                                        waitingDragOffset = Offset(
                                            renderedOwnX - waitingBaseX,
                                            renderedOwnY - waitingBaseY
                                        )

                                        waitingScope.launch {
                                            delay(340L)
                                            latestWaitingMerge()
                                        }
                                    }

                                    // Drop B onto A: push A aside, then replace A.
                                    distanceToContact <= targetThreshold -> {
                                        waitingReplaceAnimation = true

                                        waitingDragOffset = Offset(
                                            contactAvatarX - waitingBaseX,
                                            contactAvatarY - waitingBaseY
                                        )

                                        waitingScope.launch {
                                            delay(430L)
                                            latestWaitingReplace()
                                        }
                                    }

                                    // Swipe B downward: reject B only.
                                    y >= rejectThreshold -> {
                                        waitingDragOffset = Offset(
                                            x,
                                            heightPx + avatarHeightPx - waitingBaseY
                                        )

                                        waitingScope.launch {
                                            delay(280L)
                                            latestWaitingReject()
                                        }
                                    }

                                    else -> {
                                        waitingDragOffset = Offset.Zero
                                    }
                                }
                            },
                            onDragCancel = {
                                isWaitingDragging = false
                                waitingDragOffset = Offset.Zero
                                waitingReplaceAnimation = false
                            }
                        )
                    }
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AvatarBubble(
    initial: String,
    label: String,
    tint: Color,
    photoUri: String? = null,
    onClick: () -> Unit = {},
    onLongClick: () -> Unit = {},
    scale: Float = 1f,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    val avatarBitmap by produceState<android.graphics.Bitmap?>(
        initialValue = null,
        photoUri
    ) {
        value = if (photoUri.isNullOrBlank()) {
            null
        } else {
            withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(Uri.parse(photoUri))?.use {
                        BitmapFactory.decodeStream(it)
                    }
                }.getOrNull()
            }
        }
    }

    Column(
        modifier = modifier.width(96.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(88.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            tint.copy(alpha = 0.34f),
                            Color.Transparent
                        )
                    ),
                    CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = CircleShape,
                color = Color(0xFF171A20),
                border = BorderStroke(2.dp, tint.copy(alpha = 0.9f)),
                modifier = Modifier
                    .size(76.dp)
                    .combinedClickable(
                        onClick = onClick,
                        onLongClick = onLongClick
                    ),
                shadowElevation = 16.dp
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF171A20)),
                    contentAlignment = Alignment.Center
                ) {
                    if (avatarBitmap != null) {
                        Image(
                            bitmap = avatarBitmap!!.asImageBitmap(),
                            contentDescription = "$label photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                        )
                    } else {
                        Text(
                            text = initial,
                            color = Color.White,
                            fontSize = 30.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        Text(
            text = label,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f),
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.6.sp
        )
    }
}
