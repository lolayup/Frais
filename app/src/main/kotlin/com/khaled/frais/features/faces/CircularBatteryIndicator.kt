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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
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
    modifier: Modifier = Modifier,
    size: Dp = 72.dp,
    showText: Boolean = size >= 36.dp,
    downloadProgress: Float? = null // null: battery, -1f: indeterminate download, 0f..1f: download progress
) {
    val isDownloading = downloadProgress != null
    val isIndeterminate = downloadProgress == -1f

    val animatedProgress by animateFloatAsState(
        targetValue = if (isDownloading && !isIndeterminate) (downloadProgress ?: 0f).coerceIn(0f, 1f) else (batteryLevel / 100f).coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing),
        label = "Progress"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "IndeterminateDownload")
    val indeterminateRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "IndeterminateRotation"
    )

    val color = when {
        isDownloading -> Color(0xFF00E5FF)
        isCharging -> Color(0xFF00E5FF)
        batteryLevel <= 20 -> Color(0xFFE30613)
        batteryLevel <= 50 -> Color(0xFFFF9800)
        else -> Color(0xFF34C759)
    }

    Box(
        modifier = modifier
            .size(size)
            .semantics {
                contentDescription = if (isDownloading) {
                    if (isIndeterminate) "Downloading" else "Download progress ${(animatedProgress * 100).toInt()} percent"
                } else {
                    "Battery level $batteryLevel percent${if (isCharging) ", charging" else ""}"
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = if (size < 36.dp) 2.5.dp.toPx() else 8.dp.toPx()
            val diameter = size.toPx() - strokeWidth
            val topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)
            val arcSize = Size(diameter, diameter)

            drawArc(
                color = color.copy(alpha = 0.2f),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )

            if (isIndeterminate) {
                drawArc(
                    color = color,
                    startAngle = indeterminateRotation,
                    sweepAngle = 120f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
            } else {
                drawArc(
                    color = color,
                    startAngle = -90f,
                    sweepAngle = animatedProgress * 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
            }
        }

        if (showText && !isDownloading) {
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
        } else if (isSuperFastCharging && !isDownloading) {
            Icon(
                imageVector = Icons.Default.Bolt,
                contentDescription = "Super Fast Charging",
                tint = Color(0xFFFFB300),
                modifier = Modifier.size(size * 0.55f)
            )
        }
    }
}
