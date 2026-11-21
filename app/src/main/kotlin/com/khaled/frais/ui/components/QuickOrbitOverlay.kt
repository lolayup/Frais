package com.khaled.frais.ui.components

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.khaled.frais.app.AppInfo
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun QuickOrbitOverlay(
    isActive: Boolean,
    apps: List<AppInfo>,
    selectedIndex: Int?,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = isActive,
        enter = fadeIn(tween(150)) + scaleIn(tween(200), initialScale = 0.8f),
        exit = fadeOut(tween(150)) + scaleOut(tween(150), targetScale = 0.8f),
        modifier = modifier.fillMaxSize()
    ) {
        val radiusDp = 135.dp

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.45f))
        ) {
            val selectedApp = selectedIndex?.let { apps.getOrNull(it) }

            // Center status label
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 220.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Text(
                        text = selectedApp?.name?.uppercase() ?: "SLIDE TO LAUNCH",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (selectedApp != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            }

            // Radial orbit items pointing directly from Search icon
            val total = apps.size
            apps.forEachIndexed { index, app ->
                val isSelected = index == selectedIndex
                val angleDeg = QuickOrbitMath.getItemAngle(index, total)
                val angleRad = Math.toRadians(angleDeg.toDouble())

                val itemX = (radiusDp.value * cos(angleRad)).dp
                val itemY = (radiusDp.value * sin(angleRad)).dp

                val scale by animateFloatAsState(
                    targetValue = if (isSelected) 1.35f else 1f,
                    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                    label = "orbit_scale"
                )

                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 28.dp, bottom = 52.dp)
                        .offset(x = itemX, y = itemY)
                        .scale(scale)
                ) {
                    OrbitItem(app = app, isSelected = isSelected)
                }
            }
        }
    }
}

@Composable
private fun OrbitItem(app: AppInfo, isSelected: Boolean) {
    Surface(
        shape = CircleShape,
        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
        border = BorderStroke(
            width = if (isSelected) 2.dp else 1.dp,
            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        shadowElevation = if (isSelected) 12.dp else 4.dp,
        modifier = Modifier.size(56.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            AppIcon(
                info = app.applicationInfo,
                size = 40.dp,
                grayscale = app.state == AppInfo.State.FROZEN
            )
        }
    }
}
