package com.khaled.frais.ui.home.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.Dp
import com.khaled.frais.app.AppInfo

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
    enableLongClick: Boolean = true,
    enableStackLongClick: Boolean = true,
    onAppDragStart: ((AppInfo, Offset) -> Unit)? = null,
    onAppDrag: ((Offset) -> Unit)? = null,
    onAppDragEnd: (() -> Unit)? = null,
) {
    SwipableAppStack(
        apps = apps,
        modifier = modifier,
        iconSize = iconSize,
        showLabel = showLabel,
        onClick = onClick,
        onLongClick = onLongClick,
        onAppLongClick = onAppLongClick,
        isGlyphActive = isGlyphActive,
        enableLongClick = enableLongClick,
        enableStackLongClick = enableStackLongClick,
        onAppDragStart = onAppDragStart,
        onAppDrag = onAppDrag,
        onAppDragEnd = onAppDragEnd
    )
}
