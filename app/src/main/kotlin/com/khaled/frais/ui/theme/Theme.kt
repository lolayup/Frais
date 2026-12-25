package com.khaled.frais.ui.theme

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.khaled.frais.app.FraisData
import com.khaled.frais.utils.HMedia

private val lightScheme = lightColorScheme(
    primary = primaryLight,
    onPrimary = onPrimaryLight,
    primaryContainer = primaryContainerLight,
    onPrimaryContainer = onPrimaryContainerLight,
    secondary = secondaryLight,
    onSecondary = onSecondaryLight,
    secondaryContainer = secondaryContainerLight,
    onSecondaryContainer = onSecondaryContainerLight,
    tertiary = tertiaryLight,
    onTertiary = onTertiaryLight,
    tertiaryContainer = tertiaryContainerLight,
    onTertiaryContainer = onTertiaryContainerLight,
    error = errorLight,
    onError = onErrorLight,
    errorContainer = errorContainerLight,
    onErrorContainer = onErrorContainerLight,
    background = backgroundLight,
    onBackground = onBackgroundLight,
    surface = surfaceLight,
    onSurface = onSurfaceLight,
    surfaceVariant = surfaceVariantLight,
    onSurfaceVariant = onSurfaceVariantLight,
    outline = outlineLight,
    outlineVariant = outlineVariantLight,
    scrim = scrimLight,
    inverseSurface = inverseSurfaceLight,
    inverseOnSurface = inverseOnSurfaceLight,
    inversePrimary = inversePrimaryLight,
    surfaceDim = surfaceDimLight,
    surfaceBright = surfaceBrightLight,
    surfaceContainerLowest = surfaceContainerLowestLight,
    surfaceContainerLow = surfaceContainerLowLight,
    surfaceContainer = surfaceContainerLight,
    surfaceContainerHigh = surfaceContainerHighLight,
    surfaceContainerHighest = surfaceContainerHighestLight,
)

private val darkScheme = darkColorScheme(
    primary = primaryDark,
    onPrimary = onPrimaryDark,
    primaryContainer = primaryContainerDark,
    onPrimaryContainer = onPrimaryContainerDark,
    secondary = secondaryDark,
    onSecondary = onSecondaryDark,
    secondaryContainer = secondaryContainerDark,
    onSecondaryContainer = onSecondaryContainerDark,
    tertiary = tertiaryDark,
    onTertiary = onTertiaryDark,
    tertiaryContainer = tertiaryContainerDark,
    onTertiaryContainer = onTertiaryContainerDark,
    error = errorDark,
    onError = onErrorDark,
    errorContainer = errorContainerDark,
    onErrorContainer = onErrorContainerDark,
    background = backgroundDark,
    onBackground = onBackgroundDark,
    surface = surfaceDark,
    onSurface = onSurfaceDark,
    surfaceVariant = surfaceVariantDark,
    onSurfaceVariant = onSurfaceVariantDark,
    outline = outlineDark,
    outlineVariant = outlineVariantDark,
    scrim = scrimDark,
    inverseSurface = inverseSurfaceDark,
    inverseOnSurface = inverseOnSurfaceDark,
    inversePrimary = inversePrimaryDark,
    surfaceDim = surfaceDimDark,
    surfaceBright = surfaceBrightDark,
    surfaceContainerLowest = surfaceContainerLowestDark,
    surfaceContainerLow = surfaceContainerLowDark,
    surfaceContainer = surfaceContainerDark,
    surfaceContainerHigh = surfaceContainerHighDark,
    surfaceContainerHighest = surfaceContainerHighestDark,
)

private val blackScheme = darkScheme.copy(
    background = backgroundBlack,
    surface = surfaceBlack,
    surfaceDim = backgroundBlack,
    surfaceContainerLowest = surfaceContainerLowestBlack,
    surfaceContainerLow = surfaceContainerLowBlack,
    surfaceContainer = surfaceContainerBlack,
    surfaceContainerHigh = surfaceContainerHighBlack,
    surfaceContainerHighest = surfaceContainerHighestBlack,
    onBackground = Color.White,
    onSurface = Color.White,
    onSurfaceVariant = Color(0xFFEEEEEE)
)

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(2.dp),
    small = RoundedCornerShape(4.dp),
    medium = RoundedCornerShape(8.dp),
    large = RoundedCornerShape(12.dp),
    extraLarge = RoundedCornerShape(16.dp)
)

data class WallpaperInfo(
    val hasWallpaper: Boolean = false,
    val isLight: Boolean = false
)

val LocalWallpaperInfo = staticCompositionLocalOf { WallpaperInfo() }


private fun expressivePrimary(source: Color): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(source.toArgb(), hsv)

    // Keep the original hue while making the accent vivid and visible.
    hsv[1] = hsv[1].coerceAtLeast(0.82f)
    hsv[2] = hsv[2].coerceIn(0.82f, 0.98f)

    return Color(android.graphics.Color.HSVToColor(hsv))
}

private fun contrastingForeground(background: Color): Color {
    fun contrast(foreground: Color): Float {
        val a = background.luminance()
        val b = foreground.luminance()
        return (maxOf(a, b) + 0.05f) / (minOf(a, b) + 0.05f)
    }

    return if (contrast(Color.Black) >= contrast(Color.White)) {
        Color.Black
    } else {
        Color.White
    }
}

@Composable
fun AppTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    appTheme: String = FraisData.appTheme,
    @Suppress("UNUSED_PARAMETER") dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val isDark = when (appTheme) {
        FraisData.THEME_DARK, FraisData.THEME_BLACK -> true
        else -> darkTheme
    }

    val useMaterialYou = FraisData.useMaterialYou
    val customAccent = FraisData.customAccentColor

    val baseScheme = when {
        useMaterialYou && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        appTheme == FraisData.THEME_BLACK -> blackScheme
        else -> darkScheme
    }

    val accentOverride = remember(customAccent) {
        if (customAccent.isNotBlank()) {
            runCatching { Color(android.graphics.Color.parseColor(customAccent)) }.getOrNull()
        } else null
    }

    val rawScheme = if (accentOverride != null && !useMaterialYou) {
        val override: Color = accentOverride
        baseScheme.copy(
            primary = override,
            primaryContainer = override.copy(alpha = 0.25f),
            secondary = override,
            secondaryContainer = override.copy(alpha = 0.2f),
            tertiary = override
        )
    } else {
        baseScheme
    }

    val schemeWithCustom = rawScheme.copy(
        primary = expressivePrimary(rawScheme.primary),
        onPrimary = contrastingForeground(expressivePrimary(rawScheme.primary))
    )

    val mediaPalette by com.khaled.frais.features.media.MediaAppIdentityManager.mediaPalette.collectAsState()

    val isMediaActive = mediaPalette != null

    val targetPrimary = if (isMediaActive) expressivePrimary(mediaPalette!!.dominant) else schemeWithCustom.primary
    val targetSecondary = if (isMediaActive) mediaPalette!!.vibrant else schemeWithCustom.secondary

    val animatedPrimary by animateColorAsState(
        targetValue = targetPrimary,
        animationSpec = tween(durationMillis = 600),
        label = "animatedPrimary"
    )
    val animatedSecondary by animateColorAsState(
        targetValue = targetSecondary,
        animationSpec = tween(durationMillis = 600),
        label = "animatedSecondary"
    )

    val colorScheme = if (isMediaActive) {
        val palette = mediaPalette!!
        val scrimAlpha = when (appTheme) {
            FraisData.THEME_BLACK -> 0.70f
            FraisData.THEME_DARK -> 0.55f
            else -> 0.45f
        }
        val isLightBg = (palette.artLuminance * (1f - scrimAlpha)) > 0.45f

        val textColor = if (isLightBg) Color(0xFF111111) else Color.White
        val textVariantColor = if (isLightBg) Color(0xFF333333) else Color(0xFFEEEEEE)

        schemeWithCustom.copy(
            primary = animatedPrimary,
            primaryContainer = animatedPrimary.copy(alpha = 0.3f),
            secondary = animatedSecondary,
            secondaryContainer = animatedSecondary.copy(alpha = 0.2f),
            onPrimary = contrastingForeground(animatedPrimary),
            onSecondary = textColor,
            onSurface = textColor,
            onBackground = textColor,
            onSurfaceVariant = textVariantColor
        )
    } else {
        schemeWithCustom.copy(
            primary = animatedPrimary,
            secondary = animatedSecondary,
            background = Color.Black,
            surface = Color.Black,
            surfaceDim = Color.Black,
            surfaceContainerLowest = Color.Black,
            surfaceContainerLow = Color(0xFF0D0D0D),
            surfaceContainer = Color(0xFF141414),
            surfaceContainerHigh = Color(0xFF1C1C1C),
            surfaceContainerHighest = Color(0xFF242424),
            onBackground = Color.White,
            onSurface = Color.White,
            onSurfaceVariant = Color(0xFFEEEEEE),
            onPrimary = contrastingForeground(animatedPrimary),
            onSecondary = Color.White
        )
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
