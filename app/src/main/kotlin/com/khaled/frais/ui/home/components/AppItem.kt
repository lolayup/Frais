package com.khaled.frais.ui.home.components

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khaled.frais.app.AppInfo
import com.khaled.frais.app.FraisData
import com.khaled.frais.ui.components.AppIcon
import com.khaled.frais.ui.components.readability
import com.khaled.frais.ui.theme.NothingRed
import me.zhanghai.compose.preference.rememberPreferenceState

import com.khaled.frais.ui.motion.appLaunchPhysics
import com.khaled.frais.ui.motion.pressPhysics

@Composable
internal fun AppItem(
    app: AppInfo,
    iconSize: androidx.compose.ui.unit.Dp,
    showLabel: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    labelColor: Color = Color.Unspecified,
    isGlyphActive: Boolean = false,
    modifier: Modifier = Modifier
) {
    val isFrozen = app.state == AppInfo.State.FROZEN
    val isTimerExpired = app.isTimerExpired
    val haptics = LocalHapticFeedback.current
    val wallpaperUri by rememberPreferenceState(FraisData.WALLPAPER_URI, "")

    Column(
        modifier = modifier
            .fillMaxWidth()
            .pressPhysics()
            .combinedClickable(
                onClick = {
                    com.khaled.frais.utils.HHaptics.click()
                    onClick()
                },
                onLongClick = {
                    com.khaled.frais.utils.HHaptics.heavyClick()
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongClick()
                }
            )
            .padding(vertical = 8.dp)
            .alpha(if (isFrozen) 0.5f else 1f),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = if (isTimerExpired) Modifier.border(2.dp, NothingRed, CircleShape) else Modifier
        ) {
            AppIcon(
                info = app.applicationInfo,
                size = iconSize,
                grayscale = isFrozen,
                isWhitelisted = app.isWhitelisted,
                isGlyphActive = isGlyphActive,
                isNew = app.isNew,
                isTimerExpired = app.isTimerExpired
            )
        }
        
        if (showLabel) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = app.name.uppercase(),
                style = MaterialTheme.typography.labelSmall.readability(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }
    }
}
