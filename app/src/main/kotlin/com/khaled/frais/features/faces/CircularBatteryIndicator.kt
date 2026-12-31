package com.khaled.frais.features.faces

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun CircularBatteryIndicator(
    batteryLevel: Int,
    isCharging: Boolean,
    isSuperFastCharging: Boolean = false,
    isBatterySaverOn: Boolean = false,
    modifier: Modifier = Modifier,
    size: Dp = 72.dp,
    showText: Boolean = size >= 36.dp,
) {
    val animatedProgress by animateFloatAsState(
        targetValue = (batteryLevel / 100f).coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing),
        label = "BatteryProgress"
    )


    val color = when {
        isCharging -> Color(0xFF00E5FF)
        isBatterySaverOn -> MaterialTheme.colorScheme.primary
        else -> Color(0xFF8E8E93)
    }

    Box(
        modifier = modifier
            .size(size)
            .semantics {
                contentDescription = "Battery level $batteryLevel percent${if (isCharging) ", charging" else ""}"
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val radius = this.size.minDimension / 2f - 1.5.dp.toPx()
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val diameter = radius * 2f

            val circlePath = Path().apply {
                addOval(
                    androidx.compose.ui.geometry.Rect(
                        center.x - radius,
                        center.y - radius,
                        center.x + radius,
                        center.y + radius
                    )
                )
            }

            drawCircle(
                color = color.copy(alpha = 0.14f),
                radius = radius,
                center = center
            )

            clipPath(circlePath) {
                val bandHeight = diameter / 10f
                val gap = 0.55.dp.toPx()
                val filledLevels = kotlin.math.ceil(animatedProgress * 10f)
                    .toInt().coerceIn(0, 10)

                for (level in 0 until filledLevels) {
                    val bandTop = center.y + radius - (level + 1) * bandHeight

                    drawRect(
                        color = color,
                        topLeft = Offset(
                            center.x - radius,
                            bandTop + gap / 2f
                        ),
                        size = Size(diameter, bandHeight - gap)
                    )
                }
            }

            drawCircle(
                color = color,
                radius = radius,
                center = center,
                style = Stroke(width = 1.35.dp.toPx())
            )
        }

        if (showText) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "$batteryLevel%",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (isSuperFastCharging) {
                        Spacer(Modifier.width(2.dp))
                        Icon(
                            imageVector = Icons.Default.Bolt,
                            contentDescription = "Super Fast Charging",
                            tint = Color(0xFFFFB300),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                if (isCharging) {
                    Text(
                        text = if (isSuperFastCharging) "S-FAST" else "CHG",
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 9.sp,
                        color = Color(0xFF00E5FF),
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        } else if (isSuperFastCharging) {
            Icon(
                imageVector = Icons.Default.Bolt,
                contentDescription = "Super Fast Charging",
                tint = Color(0xFFFFB300),
                modifier = Modifier.size(size * 0.55f)
            )
        }
    }
}
