package com.khaled.frais.features.media

import android.graphics.Bitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.palette.graphics.Palette

data class MediaThemePalette(
    val dominant: Color,
    val vibrant: Color,
    val lightAccent: Color,
    val onDominant: Color,
    val isLight: Boolean,
    val artLuminance: Float = 0.2f
) {
    companion object {
        fun fromBitmap(bitmap: Bitmap): MediaThemePalette {
            val palette = Palette.from(bitmap).generate()
            val dominantInt = palette.getDominantColor(0xFF141416.toInt())
            val vibrantInt = palette.getVibrantColor(
                palette.getLightVibrantColor(
                    palette.getDarkVibrantColor(dominantInt)
                )
            )
            val mutedInt = palette.getMutedColor(
                palette.getDarkMutedColor(vibrantInt)
            )

            val rawDominant = Color(dominantInt)
            val rawVibrant = Color(vibrantInt)

            val dominantColor = shiftColorLight(rawDominant)
            val vibrantColor = shiftColorLight(rawVibrant)

            val artLuminance = calculateBitmapLuminance(bitmap)
            val isLight = artLuminance > 0.5f
            val textColor = if (isLight) Color(0xFF111111) else Color.White

            return MediaThemePalette(
                dominant = dominantColor,
                vibrant = vibrantColor,
                lightAccent = Color(mutedInt),
                onDominant = textColor,
                isLight = isLight,
                artLuminance = artLuminance
            )
        }

        private fun calculateBitmapLuminance(bitmap: Bitmap): Float {
            if (bitmap.isRecycled) return 0.2f
            return runCatching {
                val targetSize = 32
                val scaled = if (bitmap.width > targetSize || bitmap.height > targetSize) {
                    Bitmap.createScaledBitmap(bitmap, targetSize, targetSize, false)
                } else bitmap

                val pixels = IntArray(scaled.width * scaled.height)
                scaled.getPixels(pixels, 0, scaled.width, 0, 0, scaled.width, scaled.height)
                var total = 0.0
                for (p in pixels) {
                    val r = (p shr 16 and 0xFF) / 255.0
                    val g = (p shr 8 and 0xFF) / 255.0
                    val b = (p and 0xFF) / 255.0
                    total += (0.2126 * r + 0.7152 * g + 0.0722 * b)
                }
                (total / pixels.size).toFloat()
            }.getOrDefault(0.2f)
        }

        private fun shiftColorLight(color: Color): Color {
            val hsv = FloatArray(3)
            android.graphics.Color.colorToHSV(color.toArgb(), hsv)
            if (hsv[1] > 0.85f) {
                hsv[1] = 0.70f
            }
            if (hsv[2] < 0.15f) {
                hsv[2] = 0.25f
            }
            return Color(android.graphics.Color.HSVToColor(hsv))
        }
    }
}
