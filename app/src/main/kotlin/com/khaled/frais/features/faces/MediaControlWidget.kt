package com.khaled.frais.features.faces

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.khaled.frais.ui.theme.NothingRed
import com.khaled.frais.utils.HMedia
import com.khaled.frais.features.faces.media.ActiveMediaControls as ArtworkMediaControls

@Composable
fun MediaControlWidget(
    modifier: Modifier = Modifier,
    height: Int = 0,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val mediaState by HMedia.mediaState.collectAsState()
    var hasPermission by remember { mutableStateOf(HMedia.isNotificationAccessGranted(context)) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val granted = HMedia.isNotificationAccessGranted(context)
                hasPermission = granted
                if (granted) {
                    HMedia.ensureListening()
                    HMedia.findActiveSession()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val heightModifier = if (height > 0) Modifier.height(height.dp) else Modifier.wrapContentHeight()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(heightModifier)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (!hasPermission) {
            MediaPermissionPrompt {
                context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            }
        } else if (!mediaState.hasSession) {
            EmptyMediaState()
        } else {
            ArtworkMediaControls(
                title = mediaState.title,
                artist = mediaState.artist,
                isPlaying = mediaState.isPlaying,
                artwork = mediaState.artwork,
                packageName = mediaState.packageName,
                onPrevious = { HMedia.skipPrevious() },
                onTogglePlayback = { HMedia.togglePlayback() },
                onNext = { HMedia.skipNext() }
            )
        }
    }
}

@Composable
private fun MediaPermissionPrompt(onGrantClick: () -> Unit) {
    Text("PERMISSION REQUIRED", style = MaterialTheme.typography.labelSmall, color = NothingRed, fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(8.dp))
    Button(
        onClick = onGrantClick,
        shape = RoundedCornerShape(4.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
            contentColor = MaterialTheme.colorScheme.primary
        )
    ) {
        Text("GRANT ACCESS", style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun EmptyMediaState() {
    Text(
        text = "NOTHING PLAYING",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontWeight = FontWeight.Bold,
        letterSpacing = 2.sp
    )
    Spacer(Modifier.height(8.dp))
    Icon(
        imageVector = Icons.Default.PlayArrow,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
        modifier = Modifier.size(28.dp)
    )
}
