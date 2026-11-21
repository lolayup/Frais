package com.khaled.frais.ui.motion

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import kotlinx.coroutines.launch

/**
 * Custom gesture modifiers for tactile press feedback, interactive gesture dismissals,
 * and physics-based app launch zoom animations.
 */

fun Modifier.pressPhysics(
    pressedScale: Float = 0.94f,
    enabled: Boolean = true
): Modifier = composed {
    if (!enabled) return@composed Modifier

    val scaleAnim = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current

    this
        .graphicsLayer {
            scaleX = scaleAnim.value
            scaleY = scaleAnim.value
        }
        .pointerInput(enabled) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                scope.launch {
                    scaleAnim.animateTo(
                        targetValue = pressedScale,
                        animationSpec = FraisPhysics.ResponsiveSpring
                    )
                }

                waitForUpOrCancellation()
                scope.launch {
                    scaleAnim.animateTo(
                        targetValue = 1f,
                        animationSpec = FraisPhysics.SnappySpring
                    )
                }
            }
        }
}

fun Modifier.interactiveDismiss(
    onDismiss: () -> Unit,
    dismissThresholdPx: Float = 300f,
    enabled: Boolean = true
): Modifier = composed {
    if (!enabled) return@composed Modifier

    val offsetYAnim = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()

    this
        .graphicsLayer {
            val dragY = offsetYAnim.value
            translationY = if (dragY < 0f) {
                FraisPhysics.rubberBandClamp(dragY, maxOffset = 400f)
            } else {
                dragY
            }
            alpha = (1f - (dragY / (dismissThresholdPx * 2f))).coerceIn(0.2f, 1f)
        }
        .pointerInput(enabled) {
            detectVerticalDragGestures(
                onDragEnd = {
                    val currentY = offsetYAnim.value
                    if (currentY > dismissThresholdPx) {
                        onDismiss()
                    } else {
                        scope.launch {
                            offsetYAnim.animateTo(
                                targetValue = 0f,
                                animationSpec = FraisPhysics.FluidSpring
                            )
                        }
                    }
                },
                onDragCancel = {
                    scope.launch {
                        offsetYAnim.animateTo(0f, FraisPhysics.FluidSpring)
                    }
                },
                onVerticalDrag = { _, dragAmount ->
                    scope.launch {
                        offsetYAnim.snapTo(offsetYAnim.value + dragAmount)
                    }
                }
            )
        }
}

fun Modifier.appLaunchPhysics(isLaunching: Boolean): Modifier = composed {
    val scaleAnim = remember { Animatable(1f) }
    val alphaAnim = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(isLaunching) {
        if (isLaunching) {
            scope.launch {
                scaleAnim.animateTo(1.35f, FraisPhysics.ResponsiveSpring)
            }
            scope.launch {
                alphaAnim.animateTo(0f, FraisPhysics.SnappySpring)
            }
        } else {
            scaleAnim.snapTo(1f)
            alphaAnim.snapTo(1f)
        }
    }

    this.graphicsLayer {
        scaleX = scaleAnim.value
        scaleY = scaleAnim.value
        alpha = alphaAnim.value
    }
}
