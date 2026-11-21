package com.khaled.frais.ui.home.components

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khaled.frais.app.AppInfo
import com.khaled.frais.ui.components.AppIcon
import com.khaled.frais.ui.components.GlassyIconCard
import com.khaled.frais.ui.components.readability
import com.khaled.frais.ui.theme.NothingRed
import com.khaled.frais.utils.AppIconCache

import com.khaled.frais.ui.motion.appLaunchPhysics
import com.khaled.frais.ui.motion.pressPhysics

@Composable
fun FavoriteAppItem(
    app: AppInfo,
    modifier: Modifier = Modifier,
    iconSize: Dp,
    showLabel: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    isGlyphActive: Boolean = false,
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val isFrozen = app.state == AppInfo.State.FROZEN
    val isTimerExpired = app.isTimerExpired

    var dominantColor by remember { mutableStateOf(Color.DarkGray) }
    
    LaunchedEffect(app.packageName) {
        val bitmap = app.applicationInfo?.let { 
            AppIconCache.getOrLoadBitmap(context, it, 0, 100) 
        }
        bitmap?.let { 
            dominantColor = Color(AppIconCache.getDominantColor(it, app.packageName))
        }
    }

    val cardShape = RoundedCornerShape(22.dp)
    val accentColor = if (isTimerExpired) NothingRed else dominantColor

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .fillMaxWidth()
            .pressPhysics()
            .combinedClickable(
                onClick = onClick,
                onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongClick()
                }
            )
            .padding(4.dp)
            .alpha(if (isFrozen) 0.5f else 1f)
    ) {
        GlassyIconCard(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.88f),
            cardShape = cardShape,
            accentColor = accentColor
        ) {
            AppIcon(
                info = app.applicationInfo,
                size = iconSize * 0.72f,
                grayscale = isFrozen,
                isWhitelisted = app.isWhitelisted,
                isGlyphActive = isGlyphActive,
                isNew = app.isNew,
                isTimerExpired = app.isTimerExpired
            )
        }
        
        if (showLabel) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = app.name.uppercase(),
                style = MaterialTheme.typography.labelSmall.readability(),
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 4.dp),
                letterSpacing = 0.5.sp
            )
        }
    }
}
