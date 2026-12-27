package com.khaled.frais.ui.dialer

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

fun Modifier.swipeToCall(
    onSwipeCall: () -> Unit
): Modifier = composed {
    val offset = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val threshold = with(density) { 112.dp.toPx() }
    val latestOnSwipeCall by rememberUpdatedState(onSwipeCall)

    this
        .drawWithContent {
            drawContent()

            val progress = (offset.value / threshold).coerceIn(0f, 1f)

            if (progress > 0f) {
                // Gradual green tint across the card.
                drawRect(
                    color = Color(0xFF16A34A).copy(alpha = progress * 0.18f)
                )

                // Call indicator.
                val iconSize = 38.dp.toPx()
                val left = 14.dp.toPx()
                val top = (size.height - iconSize) / 2f

                drawRoundRect(
                    color = Color(0xFF16A34A).copy(alpha = progress * 0.95f),
                    topLeft = androidx.compose.ui.geometry.Offset(left, top),
                    size = androidx.compose.ui.geometry.Size(iconSize, iconSize),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(
                        12.dp.toPx()
                    )
                )

                // Handset icon.
                val s = iconSize
                val handset = Path().apply {
                    moveTo(left + s * 0.27f, top + s * 0.19f)
                    cubicTo(
                        left + s * 0.19f, top + s * 0.25f,
                        left + s * 0.23f, top + s * 0.43f,
                        left + s * 0.38f, top + s * 0.60f
                    )
                    cubicTo(
                        left + s * 0.55f, top + s * 0.77f,
                        left + s * 0.73f, top + s * 0.81f,
                        left + s * 0.80f, top + s * 0.71f
                    )
                    lineTo(left + s * 0.67f, top + s * 0.54f)
                    lineTo(left + s * 0.53f, top + s * 0.62f)
                    cubicTo(
                        left + s * 0.43f, top + s * 0.55f,
                        left + s * 0.35f, top + s * 0.46f,
                        left + s * 0.30f, top + s * 0.36f
                    )
                    lineTo(left + s * 0.38f, top + s * 0.23f)
                    close()
                }

                drawPath(
                    path = handset,
                    color = Color.White.copy(alpha = progress),
                    style = Stroke(
                        width = 2.4.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
            }
        }
        .graphicsLayer {
            translationX = offset.value
        }
        .pointerInput(threshold) {
            detectHorizontalDragGestures(
                onDragStart = {
                    scope.launch { offset.stop() }
                },
                onHorizontalDrag = { change, dragAmount ->
                    change.consume()
                    scope.launch {
                        offset.snapTo(
                            (offset.value + dragAmount)
                                .coerceIn(0f, threshold * 1.8f)
                        )
                    }
                },
                onDragEnd = {
                    scope.launch {
                        if (offset.value >= threshold) {
                            offset.animateTo(threshold * 1.8f, tween(120))
                            latestOnSwipeCall()
                        }
                        offset.animateTo(0f, spring())
                    }
                },
                onDragCancel = {
                    scope.launch {
                        offset.animateTo(0f, spring())
                    }
                }
            )
        }
}
