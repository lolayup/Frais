package com.khaled.frais.features.quicksettings

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khaled.frais.ui.motion.FraisPhysics
import com.khaled.frais.ui.motion.pressPhysics

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun QuickSettingButton(
    title: String,
    icon: ImageVector? = null,
    isActive: Boolean,
    signalLevel: Int? = null,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    customIcon: (@Composable () -> Unit)? = null,
    showNotConnectedBadge: Boolean = false
) {
    val haptics = LocalHapticFeedback.current
    val activeContainerColor = MaterialTheme.colorScheme.primary
    val inactiveContainerColor = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.65f)

    val animatedBgColor = animateColorAsState(
        targetValue = if (isActive) activeContainerColor else inactiveContainerColor,
        animationSpec = FraisPhysics.SnappyColorSpring,
        label = "bgColor",
    )

    val activeBorderColor = MaterialTheme.colorScheme.primary
    val inactiveBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)

    val animatedBorderColor = animateColorAsState(
        targetValue = if (isActive) activeBorderColor else inactiveBorderColor,
        animationSpec = FraisPhysics.SnappyColorSpring,
        label = "borderColor",
    )

    val activeContentColor = MaterialTheme.colorScheme.primary
    val inactiveContentColor = MaterialTheme.colorScheme.onSurfaceVariant
    val inactiveIconColor = if (
        title == "Bluetooth" || title == "Location" || title == "Flash"
    ) {
        androidx.compose.ui.graphics.Color.Gray
    } else {
        inactiveContentColor
    }

    Box(
        modifier = modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(
                color = if (isActive) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                        else MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.4f)
            )
            .combinedClickable(
                onClick = onClick,
                onLongClick = if (onLongClick != null) {
                    {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onLongClick()
                    }
                } else null
            )
            .pressPhysics(),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxSize(),
        ) {
            if (customIcon != null) {
                customIcon()
            } else if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = if (isActive) activeContentColor else inactiveIconColor,
                    modifier = Modifier.size(26.dp),
                )
                if (showNotConnectedBadge && title == "Wi-Fi") {
                    Text(
                        text = "!",
                        color = Color(0xFFFF6B00),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
            }

            if (isActive && signalLevel != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(3.dp)
                        .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(4.dp))
                        .padding(horizontal = 3.dp, vertical = 1.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "$signalLevel",
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 8.sp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
        }
    }
}
