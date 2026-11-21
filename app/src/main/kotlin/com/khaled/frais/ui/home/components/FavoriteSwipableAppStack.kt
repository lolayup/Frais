package com.khaled.frais.ui.home.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.rememberPagerState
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
import com.khaled.frais.ui.components.readability
import com.khaled.frais.utils.AppIconCache

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FavoriteSwipableAppStack(
    apps: List<AppInfo>,
    modifier: Modifier = Modifier,
    iconSize: Dp,
    showLabel: Boolean,
    onClick: (AppInfo) -> Unit,
    onLongClick: () -> Unit,
    onAppLongClick: ((AppInfo) -> Unit)? = null,
    isGlyphActive: Boolean = false,
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val pagerState = rememberPagerState(pageCount = { apps.size })

    val currentApp = apps.getOrNull(pagerState.currentPage) ?: apps.firstOrNull() ?: return
    val isFrozen = currentApp.state == AppInfo.State.FROZEN

    var dominantColor by remember { mutableStateOf(Color.DarkGray) }

    LaunchedEffect(currentApp.packageName) {
        val bitmap = currentApp.applicationInfo?.let {
            AppIconCache.getOrLoadBitmap(context, it, 0, 100)
        }
        if (bitmap != null) {
            dominantColor = Color(AppIconCache.getDominantColor(bitmap, currentApp.packageName))
        }
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .fillMaxWidth()
            .padding(4.dp)
            .alpha(if (isFrozen) 0.5f else 1f)
    ) {
        FavoriteStackCard(
            apps = apps,
            pagerState = pagerState,
            dominantColor = dominantColor,
            iconSize = iconSize,
            isGlyphActive = isGlyphActive,
            onClick = onClick,
            onLongClick = onLongClick,
            onAppLongClick = onAppLongClick,
        )

        if (showLabel) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = currentApp.name.uppercase(),
                style = MaterialTheme.typography.labelSmall.readability(),
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .padding(horizontal = 4.dp)
                    .combinedClickable(
                        onClick = { onClick(currentApp) },
                        onLongClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onLongClick()
                        }
                    ),
                letterSpacing = 0.5.sp
            )
        }
    }
}
