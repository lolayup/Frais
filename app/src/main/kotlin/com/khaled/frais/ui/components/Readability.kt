package com.khaled.frais.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import com.khaled.frais.ui.theme.LocalWallpaperInfo

@Composable
fun adaptiveColor(default: Color = MaterialTheme.colorScheme.onSurface): Color {
    val wallpaperInfo = LocalWallpaperInfo.current
    return if (wallpaperInfo.hasWallpaper) {
        if (wallpaperInfo.isLight) Color.Black else Color.White
    } else {
        default
    }
}

@Composable
fun readabilityShadow(
    color: Color = if (LocalWallpaperInfo.current.isLight) Color.White.copy(alpha = 0.5f) else Color.Black.copy(alpha = 0.5f),
    offset: Offset = Offset(2f, 2f),
    blurRadius: Float = 4f,
): Shadow? {
    return if (LocalWallpaperInfo.current.hasWallpaper) {
        Shadow(color = color, offset = offset, blurRadius = blurRadius)
    } else {
        null
    }
}

@Composable
fun TextStyle.readability(): TextStyle {
    return this.copy(
        color = adaptiveColor(this.color),
        shadow = readabilityShadow()
    )
}
