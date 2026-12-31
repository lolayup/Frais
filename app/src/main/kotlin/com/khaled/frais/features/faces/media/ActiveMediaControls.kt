package com.khaled.frais.features.faces.media

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khaled.frais.utils.AppIconCache

@Composable
fun ActiveMediaControls(
    title: String?,
    artist: String?,
    isPlaying: Boolean,
    artwork: android.graphics.Bitmap?,
    packageName: String?,
    onPrevious: () -> Unit,
    onTogglePlayback: () -> Unit,
    onNext: () -> Unit,
) {
    val context = LocalContext.current
    val targetColor = remember(artwork, packageName) {
        if (artwork != null) {
            Color(AppIconCache.getDominantColor(artwork, packageName ?: "media"))
        } else {
            Color.DarkGray
        }
    }
    val dominantColor by androidx.compose.animation.animateColorAsState(
        targetValue = targetColor,
        animationSpec = androidx.compose.animation.core.tween(durationMillis = 600, easing = androidx.compose.animation.core.FastOutSlowInEasing),
        label = "MediaDominantColorAnim"
    )

    val isLight = dominantColor.luminance() > 0.5f
    val borderColor = if (isLight) Color.Black.copy(alpha = 0.15f) else Color.White.copy(alpha = 0.2f)
    val cardShape = RoundedCornerShape(20.dp)
    val accentColor = if (isLight) dominantColor.copy(alpha = 0.9f) else dominantColor

    val launchMediaApp = {
        if (!packageName.isNullOrBlank()) {
            context.packageManager.getLaunchIntentForPackage(packageName)?.let { intent ->
                intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
            }
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { launchMediaApp() },
        shape = cardShape,
        color = Color(0xFF101114),
        border = BorderStroke(1.dp, borderColor)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            dominantColor.copy(alpha = 0.28f),
                            Color(0xFF08090B)
                        )
                    )
                )
                .padding(14.dp)
        ) {
            if (artwork != null && !artwork.isRecycled) {
                Box(
                    modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxWidth(0.40f)
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(16.dp))
                ) {
                    Image(
                        bitmap = artwork.asImageBitmap(),
                          contentDescription = "Album artwork",
                          contentScale = ContentScale.Crop,
                          modifier = Modifier.fillMaxSize()
                    )

                    Box(
                        modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.horizontalGradient(
                                colorStops = arrayOf(
                                    0f to dominantColor.copy(alpha = 0.96f),
                                                     0.38f to dominantColor.copy(alpha = 0.78f),
                                                     0.72f to dominantColor.copy(alpha = 0.34f),
                                                     1f to dominantColor.copy(alpha = 0.06f)
                                )
                            )
                        )
                    )
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { launchMediaApp() }
                    ) {
                        Text(
                            text = title?.uppercase() ?: "UNKNOWN TRACK",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = artist?.uppercase() ?: "UNKNOWN ARTIST",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(Modifier.width(12.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        IconButton(onClick = onPrevious, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Default.SkipPrevious, null, modifier = Modifier.size(22.dp), tint = MaterialTheme.colorScheme.onSurface)
                        }

                        Surface(
                            onClick = onTogglePlayback,
                            shape = CircleShape,
                            color = accentColor.copy(alpha = 0.2f),
                            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.4f)),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(22.dp),
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        IconButton(onClick = onNext, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Default.SkipNext, null, modifier = Modifier.size(22.dp), tint = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }

                MediaProgressRow(accentColor = accentColor)
                VolumeControlRow(accentColor = accentColor)
            }
        }
    }
}
