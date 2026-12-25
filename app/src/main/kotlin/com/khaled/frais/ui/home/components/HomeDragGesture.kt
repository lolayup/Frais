package com.khaled.frais.ui.home.components

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput

fun Modifier.homeDragGesture(
    key: Any?,
    enabled: Boolean = true,
    toRoot: (Offset) -> Offset,
    onLongPress: () -> Unit,
    onDragStart: (Offset) -> Unit,
    onDrag: (Offset) -> Unit,
    onDragEnd: () -> Unit
): Modifier = pointerInput(key, enabled) {
    if (!enabled) return@pointerInput

    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val longPress = awaitLongPressOrCancellation(down.id)
        if (longPress == null) {
            return@awaitEachGesture
        }

        var dragging = false
        val anchor = longPress.position

        try {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == down.id } ?: break

                if (!change.pressed) {
                    change.consume()
                    if (!dragging) {
                        onLongPress()
                    }
                    break
                }

                val distance = (change.position - anchor).getDistance()
                if (!dragging && distance > viewConfiguration.touchSlop) {
                    dragging = true
                    onDragStart(toRoot(change.position))
                }

                if (dragging) {
                    change.consume()
                    onDrag(toRoot(change.position))
                }
            }
        } finally {
            if (dragging) {
                onDragEnd()
            }
        }
    }
}
