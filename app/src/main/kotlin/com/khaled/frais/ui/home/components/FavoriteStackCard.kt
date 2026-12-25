package com.khaled.frais.ui.home.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.khaled.frais.app.AppInfo
import com.khaled.frais.ui.components.AppIcon

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FavoriteStackCard(
    apps: List<AppInfo>,
    pagerState: PagerState,
    dominantColor: Color,
    iconSize: Dp,
    isGlyphActive: Boolean,
    onClick: (AppInfo) -> Unit,
    onLongClick: () -> Unit,
    onAppLongClick: ((AppInfo) -> Unit)?,
    enableLongClick: Boolean = true,
) {
    val haptics = LocalHapticFeedback.current
    val isLight = dominantColor.luminance() > 0.5f
    val borderColor = if (isLight) Color.Black.copy(alpha = 0.1f) else Color.White.copy(alpha = 0.15f)
    val cardShape = RoundedCornerShape(24.dp)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                    }
                )
            }
            .aspectRatio(0.85f),
        shape = cardShape,
        color = dominantColor.copy(alpha = 0.15f),
        border = BorderStroke(1.dp, borderColor)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .combinedClickable(
                    onClick = {
                        val current = apps.getOrNull(pagerState.currentPage) ?: return@combinedClickable
                        onClick(current)
                    },
                    onLongClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onLongClick()
                    }
                )
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                dominantColor.copy(alpha = 0.3f),
                                dominantColor.copy(alpha = 0.05f)
                            )
                        )
                    )
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .background(dominantColor.copy(alpha = 0.2f))
                    .align(Alignment.TopCenter)
            )

            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                val app = apps.getOrNull(page) ?: return@HorizontalPager
                val appFrozen = app.state == AppInfo.State.FROZEN

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = 8.dp)
                        .combinedClickable(
                            onClick = { onClick(app) },
                            onLongClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                if (onAppLongClick != null) {
                                    onAppLongClick(app)
                                } else {
                                    onLongClick()
                                }
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    AppIcon(
                        info = app.applicationInfo,
                        size = iconSize * 0.7f,
                        grayscale = appFrozen,
                        isWhitelisted = app.isWhitelisted,
                        isGlyphActive = isGlyphActive,
                        isNew = app.isNew
                    )
                }
            }

            if (apps.size > 1) {
                Row(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    repeat(apps.size) { iteration ->
                        val dotColor = if (pagerState.currentPage == iteration)
                            MaterialTheme.colorScheme.primary
                        else
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)

                        Canvas(modifier = Modifier.size(3.dp)) {
                            drawCircle(dotColor)
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .border(
                        width = 0.5.dp,
                        color = Color.White.copy(alpha = 0.1f),
                        shape = cardShape
                    )
            )
        }
    }
}
