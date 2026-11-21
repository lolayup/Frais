package com.khaled.frais.ui.motion

import kotlin.math.abs

/**
 * Velocity and position prediction utilities for gesture-driven motion.
 */
object PredictiveMotionUtils {
    /**
     * Predicts whether a gesture should complete (target = 1f) or revert (target = 0f)
     * based on current progress, velocity, and distance threshold.
     */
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

    /**
     * Calculates projected target offset based on inertia and friction.
     */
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
