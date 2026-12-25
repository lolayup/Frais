package com.khaled.frais.ui.home.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khaled.frais.app.AppInfo
import com.khaled.frais.ui.components.AppIcon
import com.khaled.frais.ui.components.readability

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SwipableAppStack(
    apps: List<AppInfo>,
    modifier: Modifier = Modifier,
    iconSize: Dp,
    showLabel: Boolean,
    onClick: (AppInfo) -> Unit,
    onLongClick: () -> Unit,
    onAppLongClick: ((AppInfo) -> Unit)? = null,
    isGlyphActive: Boolean = false,
    enableLongClick: Boolean = true,
    enableStackLongClick: Boolean = true,
    onAppDragStart: ((AppInfo, Offset) -> Unit)? = null,
    onAppDrag: ((Offset) -> Unit)? = null,
    onAppDragEnd: (() -> Unit)? = null,
) {
    val pagerState = rememberPagerState { apps.size }
    val haptics = LocalHapticFeedback.current

    var lastPage by remember { mutableIntStateOf(pagerState.currentPage) }
    LaunchedEffect(pagerState.currentPage) {
        if (pagerState.currentPage != lastPage) {
            lastPage = pagerState.currentPage
            com.khaled.frais.utils.HHaptics.tick()
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier.size(iconSize),
            contentAlignment = Alignment.Center
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                val app = apps.getOrNull(page) ?: return@HorizontalPager
                val isFrozen = app.state == AppInfo.State.FROZEN
                val appCoordinates = remember(app.packageName) {
                    mutableStateOf<LayoutCoordinates?>(null)
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .onGloballyPositioned { appCoordinates.value = it }
                        .homeDragGesture(
                            key = "stack-${app.packageName}",
                            enabled = onAppDragStart != null &&
                                onAppDrag != null && onAppDragEnd != null,
                            toRoot = { offset ->
                                appCoordinates.value?.localToRoot(offset) ?: offset
                            },
                            onLongPress = {
                                onAppLongClick?.invoke(app) ?: onLongClick()
                            },
                            onDragStart = { position ->
                                onAppDragStart?.invoke(app, position)
                            },
                            onDrag = { position ->
                                onAppDrag?.invoke(position)
                            },
                            onDragEnd = {
                                onAppDragEnd?.invoke()
                            }
                        )
                        .combinedClickable(
                            onClick = { onClick(app) },
                            onLongClick = if (enableLongClick) {
                                {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    if (onAppLongClick != null) {
                                        onAppLongClick(app)
                                    } else {
                                        onLongClick()
                                    }
                                }
                            } else null
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    AppIcon(
                        info = app.applicationInfo,
                        size = iconSize,
                        grayscale = isFrozen,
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
                        .padding(bottom = 2.dp)
                        .combinedClickable(
                            onClick = {},
                            onLongClick = if (enableStackLongClick) {
                                {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onLongClick()
                                }
                            } else null
                        ),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    repeat(apps.size) { iteration ->
                        val color = if (pagerState.currentPage == iteration)
                            MaterialTheme.colorScheme.primary
                        else
                            MaterialTheme.colorScheme.outlineVariant

                        Canvas(modifier = Modifier.size(3.dp)) {
                            drawCircle(color)
                        }
                    }
                }
            }
        }

        if (showLabel && apps.isNotEmpty()) {
            Spacer(modifier = Modifier.height(4.dp))
            val app = apps.getOrNull(pagerState.currentPage) ?: apps.first()
            Text(
                text = app.name.uppercase(),
                style = MaterialTheme.typography.labelSmall.readability(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .padding(horizontal = 4.dp)
                    .combinedClickable(
                        onClick = { onClick(app) },
                        onLongClick = if (enableLongClick) {
                            {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onLongClick()
                            }
                        } else null
                    ),
                fontSize = 8.sp
            )
        }
    }
}
