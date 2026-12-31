package com.khaled.frais.features.faces.media

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khaled.frais.utils.HMedia
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.time.Duration.Companion.milliseconds

@Composable
fun MediaProgressRow(
    modifier: Modifier = Modifier,
    accentColor: Color = MaterialTheme.colorScheme.primary,
) {
    val mediaState by HMedia.mediaState.collectAsState()
    var currentPosMs by remember { mutableLongStateOf(0L) }
    var isUserDragging by remember { mutableStateOf(false) }
    var dragPosMs by remember { mutableLongStateOf(0L) }

    LaunchedEffect(
        mediaState.isPlaying,
        mediaState.position,
        mediaState.lastPositionUpdateTime
    ) {
        while (true) {
            if (!isUserDragging) {
                currentPosMs = HMedia.getCurrentPosition()
            }

            if (!mediaState.isPlaying) break
                delay(500.milliseconds)
        }
    }

    val durationMs = mediaState.duration.coerceAtLeast(0L)

    val displayPosMs = if (isUserDragging) {
        dragPosMs
    } else {
        currentPosMs.coerceIn(
            0L,
            if (durationMs > 0) durationMs else Long.MAX_VALUE
        )
    }

    if (durationMs <= 0) {
        LinearProgressIndicator(
            color = accentColor,
            trackColor = accentColor.copy(alpha = 0.20f),
                                modifier = modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp)
                                .height(3.dp)
        )
    } else {
        Row(
            modifier = modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = formatTime(displayPosMs),
                 style = MaterialTheme.typography.labelSmall,
                 color = MaterialTheme.colorScheme.onSurfaceVariant,
                 fontSize = 10.sp
            )

            Slider(
                value = displayPosMs.toFloat(),
                   onValueChange = { newValue ->
                       isUserDragging = true
                       dragPosMs = newValue.toLong()
                   },
                   onValueChangeFinished = {
                       HMedia.seekTo(dragPosMs)
                       isUserDragging = false
                   },
                   valueRange = 0f..durationMs.toFloat(),
                   colors = SliderDefaults.colors(
                       thumbColor = accentColor,
                       activeTrackColor = accentColor,
                       inactiveTrackColor = accentColor.copy(alpha = 0.20f),
                                                  activeTickColor = accentColor,
                                                  inactiveTickColor = accentColor.copy(alpha = 0.20f)
                   ),
                   modifier = Modifier
                   .weight(1f)
                   .height(20.dp)
            )

            Text(
                text = formatTime(durationMs),
                 style = MaterialTheme.typography.labelSmall,
                 color = MaterialTheme.colorScheme.onSurfaceVariant,
                 fontSize = 10.sp
            )
        }
    }
}

private fun formatTime(ms: Long): String {
    if (ms <= 0) return "0:00"

        val totalSeconds = ms / 1000
        val minutes = totalSeconds / 60
        val seconds = totalSeconds % 60

        return String.format(Locale.US, "%d:%02d", minutes, seconds)
}
