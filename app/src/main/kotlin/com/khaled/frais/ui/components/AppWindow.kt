package com.khaled.frais.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.khaled.frais.app.AppInfo

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppWindow(
    appName: String,
    applicationInfo: android.content.pm.ApplicationInfo?,
    backgroundColor: Color,
    onClick: () -> Unit,
    onLongClick: () -> Unit = {},
    showLabel: Boolean = true,
    grayscale: Boolean = false,
    isWhitelisted: Boolean = false,
    isGlyphActive: Boolean = false,
    isNew: Boolean = false,
    windowAlpha: Float = 1f,
    labelStyle: TextStyle = MaterialTheme.typography.labelSmall,
    windowWidth: Dp = 88.dp,
    iconSize: Dp = 36.dp,
    modifier: Modifier = Modifier,
    footer: @Composable ColumnScope.() -> Unit = {}
) {
    val isLight = backgroundColor.luminance() > 0.5f
    val borderColor = if (isLight) {
        Color.Black.copy(alpha = 0.1f)
    } else {
        Color.White.copy(alpha = 0.15f)
    }

    Column(
        horizontalAlignment = Alignment.Start,
        modifier = modifier
            .width(windowWidth)
            .alpha(windowAlpha)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.9f)
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = onLongClick
                ),
            shape = MaterialTheme.shapes.medium,
            color = backgroundColor.copy(alpha = 0.15f),
            border = BorderStroke(1.dp, borderColor)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    backgroundColor.copy(alpha = 0.3f),
                                    backgroundColor.copy(alpha = 0.05f)
                                )
                            )
                        )
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .background(backgroundColor.copy(alpha = 0.2f))
                        .align(Alignment.TopCenter)
                )

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    AppIcon(
                        info = applicationInfo,
                        size = iconSize,
                        grayscale = grayscale,
                        isWhitelisted = isWhitelisted,
                        isGlyphActive = isGlyphActive,
                        isNew = isNew
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .border(
                            width = 0.5.dp,
                            color = Color.White.copy(alpha = 0.1f),
                            shape = MaterialTheme.shapes.medium
                        )
                )
            }
        }

        if (showLabel) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = appName.uppercase(),
                style = labelStyle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Start,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp)
            )
        }

        footer()
    }
}
