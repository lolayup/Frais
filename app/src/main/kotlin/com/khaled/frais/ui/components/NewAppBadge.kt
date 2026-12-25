package com.khaled.frais.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khaled.frais.app.FraisData
import com.khaled.frais.ui.theme.NothingRed

@Composable
fun NewAppBadge(
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    style: String = FraisData.newAppBadgeStyle,
    badgeText: String = "NEW"
) {
    val transition = rememberInfiniteTransition(label = "NewBadgePulse")
    val pulseScale by transition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "PulseScale"
    )

    Box(
        modifier = modifier
            .scale(pulseScale)
            .padding(1.dp),
        contentAlignment = Alignment.Center
    ) {
        if (style.equals("DOT", ignoreCase = true)) {
            Box(
                modifier = Modifier
                    .size((size * 0.22f).coerceAtLeast(8.dp))
                    .clip(CircleShape)
                    .background(NothingRed)
                    .border(1.5.dp, Color.Black, CircleShape)
            )
        } else {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(NothingRed)
                    .border(1.dp, Color.Black.copy(alpha = 0.6f), RoundedCornerShape(4.dp))
                    .padding(
                        horizontal = (size * 0.08f).coerceAtLeast(3.dp),
                        vertical = (size * 0.02f).coerceAtLeast(1.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = (size * 0.18f).coerceIn(7.dp, 10.dp).value.sp,
                    letterSpacing = 0.5.sp
                )
            }
        }
    }
}
