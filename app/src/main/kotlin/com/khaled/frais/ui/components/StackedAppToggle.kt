package com.khaled.frais.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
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
    val folderShape = RoundedCornerShape(18.dp)

    Box(
        modifier = modifier
            .size(size + 16.dp)
            .combinedClickable(
                onClick = onToggle,
                onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongClick()
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        // Glassy Folder Container
        Surface(
            modifier = Modifier.size(size + 8.dp),
            shape = folderShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.55f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
            tonalElevation = 3.dp
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                // Show a 2x2 grid of icons
                Column(
                    modifier = Modifier.padding(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box(modifier = Modifier.size(size / 2.8f)) { items.getOrNull(0)?.invoke() }
                        Box(modifier = Modifier.size(size / 2.8f)) { items.getOrNull(1)?.invoke() }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box(modifier = Modifier.size(size / 2.8f)) { items.getOrNull(2)?.invoke() }
                        Box(modifier = Modifier.size(size / 2.8f)) { items.getOrNull(3)?.invoke() }
                    }
                }

                // Notification Pulse Dot
                if (isGlyphActive) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(6.dp)
                            .size(7.dp)
                            .background(NothingRed.copy(alpha = pulseAlpha), CircleShape)
                    )
                }
            }
        }
    }
}
