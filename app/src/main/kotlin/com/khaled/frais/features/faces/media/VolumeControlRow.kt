package com.khaled.frais.features.faces.media

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khaled.frais.ui.theme.NothingRed
import com.khaled.frais.utils.HVolume

@Composable
fun VolumeControlRow(
    modifier: Modifier = Modifier,
    accentColor: Color = MaterialTheme.colorScheme.primary,
) {
    val context = LocalContext.current
    val volumeState by HVolume.volumeState.collectAsState()

    LaunchedEffect(Unit) {
        HVolume.init(context)
    }

    val icon = when {
        volumeState.isMuted || volumeState.currentVolume == 0 ->
        Icons.AutoMirrored.Filled.VolumeOff

        volumeState.currentVolume < (volumeState.maxVolume / 2) ->
        Icons.AutoMirrored.Filled.VolumeDown

        else ->
            Icons.AutoMirrored.Filled.VolumeUp
    }

    val volumePercentage = if (volumeState.maxVolume > 0) {
        (
            volumeState.currentVolume.toFloat() /
            volumeState.maxVolume * 100
        ).toInt()
    } else {
        0
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        IconButton(
            onClick = { HVolume.toggleMute(context) },
                   modifier = Modifier.size(32.dp)
        ) {
            Icon(
                imageVector = icon,
                 contentDescription = "Volume",
                 tint = if (volumeState.isMuted) NothingRed else accentColor,
                 modifier = Modifier.size(18.dp)
            )
        }

        val volumeRange = (
            volumeState.maxVolume - volumeState.minVolume
        ).coerceAtLeast(1)

        val currentPercent = (
            (volumeState.currentVolume - volumeState.minVolume).toFloat() /
            volumeRange * 100f
        ).coerceIn(0f, 100f)

        Slider(
            value = (currentPercent / 10f).toInt() * 10f,
               onValueChange = { newValue ->
                   val percent = (newValue / 10f).toInt() * 10

                   val targetVolume = volumeState.minVolume +
                   (volumeRange * percent / 100f).toInt()

                   HVolume.setVolume(context, targetVolume)
               },
               valueRange = 0f..100f,
               steps = 9,
               colors = SliderDefaults.colors(
                   thumbColor = accentColor,
                   activeTrackColor = accentColor,
                   inactiveTrackColor = accentColor.copy(alpha = 0.20f),
                                              activeTickColor = accentColor,
                                              inactiveTickColor = accentColor.copy(alpha = 0.20f)
               ),
               modifier = Modifier
               .weight(1f)
               .height(22.dp)
        )

        Text(
            text = "$volumePercentage%",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 10.sp,
            modifier = Modifier.width(32.dp)
        )
    }
}
