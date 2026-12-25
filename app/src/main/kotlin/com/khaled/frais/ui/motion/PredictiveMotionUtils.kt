package com.khaled.frais.ui.motion

import kotlin.math.abs




object PredictiveMotionUtils {




    fun predictGestureCompletion(
        progress: Float,
        velocity: Float,
        distanceThreshold: Float = 0.35f,
        velocityThreshold: Float = 800f
    ): Boolean {
        if (abs(velocity) > velocityThreshold) {
            return velocity > 0f
        }
        return progress >= distanceThreshold
    }




    fun projectInertiaOffset(initialVelocity: Float, friction: Float = 0.92f): Float {
        var velocity = initialVelocity
        var offset = 0f
        while (abs(velocity) > 10f) {
            offset += velocity * 0.016f
            velocity *= friction
        }
        return offset
    }
}
