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





object FraisPhysics {

    val ResponsiveSpring: SpringSpec<Float> = spring(
        stiffness = 800f,
        dampingRatio = Spring.DampingRatioNoBouncy
    )


    val SnappySpring: SpringSpec<Float> = spring(
        stiffness = 600f,
        dampingRatio = 0.82f
    )


    val SnappyColorSpring: SpringSpec<Color> = spring(
        stiffness = 600f,
        dampingRatio = 0.82f
    )


    val FluidSpring: SpringSpec<Float> = spring(
        stiffness = 380f,
        dampingRatio = 0.85f
    )


    val FluidIntSpring: SpringSpec<IntOffset> = spring(
        stiffness = 380f,
        dampingRatio = 0.85f
    )


    val BouncySpring: SpringSpec<Float> = spring(
        stiffness = 450f,
        dampingRatio = 0.65f
    )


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


    fun rubberBandClamp(delta: Float, maxOffset: Float, resistance: Float = 0.55f): Float {
        if (delta == 0f) return 0f
        val absDelta = abs(delta)
        val clamped = (1f - (1f / ((absDelta * resistance / maxOffset) + 1f))) * maxOffset
        return clamped * sign(delta)
    }
}
