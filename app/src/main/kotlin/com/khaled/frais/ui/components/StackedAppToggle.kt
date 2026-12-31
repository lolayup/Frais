package com.khaled.frais.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.khaled.frais.ui.theme.NothingRed

@Composable
fun StackedAppToggle(
    modifier: Modifier = Modifier,
    size: Dp = 64.dp,
    items: List<@Composable () -> Unit>,
    isGlyphActive: Boolean = false,
    onToggle: () -> Unit,
    onLongClick: () -> Unit = {}
) {
    val haptics = LocalHapticFeedback.current
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.2f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000),
            repeatMode = RepeatMode.Reverse
        ),
        label = "alpha"
    )

    Box(
        modifier = modifier
            .size(size)
            .combinedClickable(
                onClick = onToggle,
                onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongClick()
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.padding(2.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                Box(
                    modifier = Modifier.size(size / 2.4f),
                    contentAlignment = Alignment.Center
                ) { items.getOrNull(0)?.invoke() }
                Box(
                    modifier = Modifier.size(size / 2.4f),
                    contentAlignment = Alignment.Center
                ) { items.getOrNull(1)?.invoke() }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                Box(
                    modifier = Modifier.size(size / 2.4f),
                    contentAlignment = Alignment.Center
                ) { items.getOrNull(2)?.invoke() }
                Box(
                    modifier = Modifier.size(size / 2.4f),
                    contentAlignment = Alignment.Center
                ) { items.getOrNull(3)?.invoke() }
            }
        }

        if (isGlyphActive) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(2.dp)
                    .size(7.dp)
                    .background(NothingRed.copy(alpha = pulseAlpha), CircleShape)
            )
        }
    }
}
