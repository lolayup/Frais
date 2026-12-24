package com.khaled.frais.ui.components

import android.graphics.Bitmap
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.khaled.frais.app.FraisData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs

private val artworkCache = android.util.LruCache<Bitmap, Bitmap>(10)

@Composable
fun MediaArtworkBackground(
    artwork: Bitmap?,
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    blurIntensity: Float = 0.8f,
    saturation: Float = 1.0f,
    appTheme: String = FraisData.THEME_BLACK
) {
    var persistentArtwork by remember { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(artwork) {
        if (artwork != null && !artwork.isRecycled) {
            persistentArtwork = artwork
        }
    }
    val activeArtwork = if (artwork != null && !artwork.isRecycled) artwork else persistentArtwork
    val showBackground = enabled && activeArtwork != null && !activeArtwork.isRecycled

    AnimatedVisibility(
        visible = showBackground,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
    ) {
        if (activeArtwork != null && !activeArtwork.isRecycled) {
            var processedBitmap by remember(activeArtwork) { mutableStateOf<Bitmap?>(null) }

            LaunchedEffect(activeArtwork) {
                withContext(Dispatchers.Default) {
                    runCatching {
                        val cached = artworkCache.get(activeArtwork)
                        if (cached != null && !cached.isRecycled) {
                            withContext(Dispatchers.Main) {
                                processedBitmap = cached
                            }
                            return@runCatching
                        }

                        val targetSize = 96
                        val scaled = Bitmap.createScaledBitmap(activeArtwork, targetSize, targetSize, true)

                        val processed = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                            stackBlurBitmap(scaled, 16)
                        } else {
                            scaled
                        }

                        artworkCache.put(activeArtwork, processed)
                        withContext(Dispatchers.Main) {
                            processedBitmap = processed
                        }
                    }
                }
            }

            val currentBitmap = processedBitmap ?: activeArtwork
            val imageBitmap = remember(currentBitmap) { currentBitmap.asImageBitmap() }

            Box(modifier = Modifier.fillMaxSize()) {
                val colorMatrix = remember(saturation) {
                    ColorMatrix().apply { setToSaturation(saturation.coerceIn(0f, 2f)) }
                }

                val clampedBlur = blurIntensity.coerceIn(0f, 1f)
                val blurRadius = (64 * clampedBlur).dp

                val imageModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && clampedBlur > 0f) {
                    Modifier
                        .fillMaxSize()
                        .blur(blurRadius)
                } else {
                    Modifier.fillMaxSize()
                }

                Image(
                    bitmap = imageBitmap,
                    contentDescription = null,
                    modifier = imageModifier,
                    contentScale = ContentScale.Crop,
                    colorFilter = ColorFilter.colorMatrix(colorMatrix)
                )

                val scrimAlpha = when (appTheme) {
                    FraisData.THEME_BLACK -> 0.65f
                    FraisData.THEME_DARK -> 0.50f
                    else -> 0.40f
                }

                val mediaPalette = com.khaled.frais.features.media.MediaAppIdentityManager.mediaPalette.collectAsState().value
                val dominantColor = mediaPalette?.dominant ?: Color.Black
                val vibrantColor = mediaPalette?.vibrant ?: Color.Transparent

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            androidx.compose.ui.graphics.Brush.radialGradient(
                                colors = listOf(
                                    vibrantColor.copy(alpha = 0.25f),
                                    dominantColor.copy(alpha = 0.15f),
                                    Color.Black.copy(alpha = scrimAlpha)
                                ),
                                radius = 1200f
                            )
                        )
                )
            }
        }
    }
}

private fun stackBlurBitmap(sentBitmap: Bitmap, radius: Int): Bitmap {
    if (radius < 1) return sentBitmap
    val bitmap = sentBitmap.copy(sentBitmap.config ?: Bitmap.Config.ARGB_8888, true)
    val w = bitmap.width
    val h = bitmap.height
    val pix = IntArray(w * h)
    bitmap.getPixels(pix, 0, w, 0, 0, w, h)

    val wm = w - 1
    val hm = h - 1
    val wh = w * h
    val div = radius + radius + 1

    val r = IntArray(wh)
    val g = IntArray(wh)
    val b = IntArray(wh)
    var rsum: Int
    var gsum: Int
    var bsum: Int
    var p: Int
    var yp: Int
    var yi: Int
    var yw: Int
    val vmin = IntArray(maxOf(w, h))

    var divsum = (div + 1) shr 1
    divsum *= divsum
    val dv = IntArray(256 * divsum)
    for (idx in 0 until 256 * divsum) {
        dv[idx] = idx / divsum
    }

    yi = 0
    yw = 0

    val stack = Array(div) { IntArray(3) }
    var stackpointer: Int
    var stackstart: Int
    var rbs: Int
    val r1 = radius + 1
    var rsumout: Int
    var gsumout: Int
    var bsumout: Int
    var rsumin: Int
    var gsumin: Int
    var bsumin: Int

    for (yIdx in 0 until h) {
        rsum = 0; gsum = 0; bsum = 0
        rsumin = 0; gsumin = 0; bsumin = 0
        rsumout = 0; gsumout = 0; bsumout = 0
        for (iIdx in -radius..radius) {
            p = pix[yi + minOf(wm, maxOf(iIdx, 0))]
            val sir = stack[iIdx + radius]
            sir[0] = (p and 0xff0000) shr 16
            sir[1] = (p and 0x00ff00) shr 8
            sir[2] = (p and 0x0000ff)
            rbs = r1 - abs(iIdx)
            rsum += sir[0] * rbs
            gsum += sir[1] * rbs
            bsum += sir[2] * rbs
            if (iIdx > 0) {
                rsumin += sir[0]
                gsumin += sir[1]
                bsumin += sir[2]
            } else {
                rsumout += sir[0]
                gsumout += sir[1]
                bsumout += sir[2]
            }
        }
        stackpointer = radius

        for (xIdx in 0 until w) {
            r[yi] = dv[rsum]
            g[yi] = dv[gsum]
            b[yi] = dv[bsum]

            rsum -= rsumout
            gsum -= gsumout
            bsum -= bsumout

            stackstart = stackpointer - radius + div
            val sir = stack[stackstart % div]

            rsumout -= sir[0]
            gsumout -= sir[1]
            bsumout -= sir[2]

            if (yIdx == 0) {
                vmin[xIdx] = minOf(xIdx + radius + 1, wm)
            }
            p = pix[yw + vmin[xIdx]]

            sir[0] = (p and 0xff0000) shr 16
            sir[1] = (p and 0x00ff00) shr 8
            sir[2] = (p and 0x0000ff)

            rsumin += sir[0]
            gsumin += sir[1]
            bsumin += sir[2]

            rsum += rsumin
            gsum += gsumin
            bsum += bsumin

            stackpointer = (stackpointer + 1) % div
            val sirNext = stack[stackpointer % div]

            rsumout += sirNext[0]
            gsumout += sirNext[1]
            bsumout += sirNext[2]

            rsumin -= sirNext[0]
            gsumin -= sirNext[1]
            bsumin -= sirNext[2]

            yi++
        }
        yw += w
    }

    for (xIdx in 0 until w) {
        rsum = 0; gsum = 0; bsum = 0
        rsumin = 0; gsumin = 0; bsumin = 0
        rsumout = 0; gsumout = 0; bsumout = 0
        yp = -radius * w
        for (iIdx in -radius..radius) {
            yi = maxOf(0, yp) + xIdx
            val sir = stack[iIdx + radius]
            sir[0] = r[yi]
            sir[1] = g[yi]
            sir[2] = b[yi]
            rbs = r1 - abs(iIdx)
            rsum += r[yi] * rbs
            gsum += g[yi] * rbs
            bsum += b[yi] * rbs
            if (iIdx > 0) {
                rsumin += sir[0]
                gsumin += sir[1]
                bsumin += sir[2]
            } else {
                rsumout += sir[0]
                gsumout += sir[1]
                bsumout += sir[2]
            }
            if (iIdx < hm) {
                yp += w
            }
        }
        yi = xIdx
        stackpointer = radius
        for (yIdx in 0 until h) {
            pix[yi] = (0xff000000.toInt() and pix[yi]) or (dv[rsum] shl 16) or (dv[gsum] shl 8) or dv[bsum]

            rsum -= rsumout
            gsum -= gsumout
            bsum -= bsumout

            stackstart = stackpointer - radius + div
            val sir = stack[stackstart % div]

            rsumout -= sir[0]
            gsumout -= sir[1]
            bsumout -= sir[2]

            if (xIdx == 0) {
                vmin[yIdx] = minOf(yIdx + r1, hm) * w
            }
            p = xIdx + vmin[yIdx]

            sir[0] = r[p]
            sir[1] = g[p]
            sir[2] = b[p]

            rsumin += sir[0]
            gsumin += sir[1]
            bsumin += sir[2]

            rsum += rsumin
            gsum += gsumin
            bsum += bsumin

            stackpointer = (stackpointer + 1) % div
            val sirNext = stack[stackpointer]

            rsumout += sirNext[0]
            gsumout += sirNext[1]
            bsumout += sirNext[2]

            rsumin -= sirNext[0]
            gsumin -= sirNext[1]
            bsumin -= sirNext[2]

            yi += w
        }
    }

    bitmap.setPixels(pix, 0, w, 0, 0, w, h)
    return bitmap
}
