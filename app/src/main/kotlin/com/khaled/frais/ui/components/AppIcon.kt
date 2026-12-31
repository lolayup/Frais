package com.khaled.frais.ui.components

import android.content.pm.ApplicationInfo
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.khaled.frais.BuildConfig
import com.khaled.frais.app.FraisData
import me.zhanghai.compose.preference.rememberPreferenceState
import com.khaled.frais.utils.AppIconCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun AppIcon(
    info: ApplicationInfo?,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    grayscale: Boolean = false,
    isWhitelisted: Boolean = false,
    isGlyphActive: Boolean = false,
    isNew: Boolean = false,
) {
    val isFrais = info?.packageName == BuildConfig.APPLICATION_ID

    if (isFrais && isGlyphActive) {
        GlyphMatrix(
            modifier = modifier.size(size),
            pattern = GlyphEngine.Patterns.EYES_OPEN,
            secondaryPattern = GlyphEngine.Patterns.ALERT_DOT,
            isPulsing = true
        )
    } else {
        val context = LocalContext.current
        val density = LocalDensity.current
        val colorScheme = MaterialTheme.colorScheme
        val themedAppIcons by rememberPreferenceState(FraisData.THEMED_APP_ICONS, false)
        val pixelSize = with(density) { size.roundToPx() }
        val iconVersion = AppIconCache.iconVersion

        var bitmap by remember(info?.packageName, pixelSize, iconVersion) {
            mutableStateOf(
                info?.let { AppIconCache.getCached(it.packageName, 0, pixelSize) }
            )
        }

        var isThemedIcon by remember(info?.packageName, pixelSize, iconVersion) {
            mutableStateOf(false)
        }

        LaunchedEffect(info?.packageName, pixelSize, iconVersion, themedAppIcons) {
            if (info == null) {
                bitmap = null
                isThemedIcon = false
                return@LaunchedEffect
            }

            if (themedAppIcons) {
                val monochromeBitmap = withContext(Dispatchers.IO) {
                    AppIconCache.getOrLoadMonochromeBitmap(
                        context, info, 0, pixelSize
                    )
                }

                if (monochromeBitmap != null) {
                    bitmap = monochromeBitmap
                    isThemedIcon = true
                    return@LaunchedEffect
                }
            }

            bitmap = withContext(Dispatchers.IO) {
                AppIconCache.getOrLoadBitmap(
                    context, info, 0, pixelSize
                )
            }
            isThemedIcon = false
        }

        val grayscaleFilter = remember(grayscale) {
            if (grayscale) {
                ColorFilter.colorMatrix(
                    ColorMatrix().apply { setToSaturation(0f) }
                )
            } else null
        }

        Box(
            contentAlignment = Alignment.BottomEnd,
            modifier = modifier.size(size)
        ) {
            if (bitmap != null) {
                if (isThemedIcon) {
                    Image(
                        bitmap = bitmap!!.asImageBitmap(),
                        contentDescription = null,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = 1.35f
                                scaleY = 1.35f
                            },
                        colorFilter = ColorFilter.tint(colorScheme.primary)
                    )
                } else {
                    Image(
                        bitmap = bitmap!!.asImageBitmap(),
                        contentDescription = null,
                        modifier = Modifier
                            .fillMaxSize()
                            .alpha(if (grayscale) 0.6f else 1f),
                        colorFilter = grayscaleFilter
                    )
                }
            }

            if (isNew) {
                NewAppBadge(
                    size = size,
                    badgeText = "NEW",
                    modifier = Modifier.align(Alignment.TopEnd)
                )
            }


        }
    }
}
