package com.khaled.frais.ui.motion

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.IntOffset
import kotlin.math.abs
import kotlin.math.sign

/**
 * Centrally configured physics-based spring specifications for Frais,
 * tuned for responsive, fluid, iOS-inspired interactions.
 */
object FraisPhysics {
    // High stiffness, no bounce - immediate gesture tracking & direct touch response
    val ResponsiveSpring: SpringSpec<Float> = spring(
        stiffness = 800f,
        dampingRatio = Spring.DampingRatioNoBouncy
    )

    // Snappy spring for quick selections, button presses, and crisp state snaps
    val SnappySpring: SpringSpec<Float> = spring(
        stiffness = 600f,
        dampingRatio = 0.82f
    )

    // Color spring for smooth state transitions
    val SnappyColorSpring: SpringSpec<Color> = spring(
        stiffness = 600f,
        dampingRatio = 0.82f
    )

    // Fluid spring for page transitions, sheets, and overlay entrances
    val FluidSpring: SpringSpec<Float> = spring(
        stiffness = 380f,
        dampingRatio = 0.85f
    )

    // IntOffset fluid spring for vertical slide animations
    val FluidIntSpring: SpringSpec<IntOffset> = spring(
        stiffness = 380f,
        dampingRatio = 0.85f
    )

    // Bouncy spring for subtle momentum bounce and overscroll feedback
    val BouncySpring: SpringSpec<Float> = spring(
        stiffness = 450f,
        dampingRatio = 0.65f
    )

    // Checks system animation settings for reduced motion preferences
    fun isReducedMotionEnabled(context: Context): Boolean {
        return try {
            val scale = Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1.0f
            )
            scale == 0f
        } catch (_: Exception) {
            false
        }
    }

    // Rubber band math function for natural overscroll and drag resistance
    fun rubberBandClamp(delta: Float, maxOffset: Float, resistance: Float = 0.55f): Float {
        if (delta == 0f) return 0f
        val absDelta = abs(delta)
        val clamped = (1f - (1f / ((absDelta * resistance / maxOffset) + 1f))) * maxOffset
        return clamped * sign(delta)
    }
}
