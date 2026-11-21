package com.khaled.frais.ui.components

import androidx.compose.ui.geometry.Offset
import com.khaled.frais.app.AppInfo
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.sqrt

data class QuickOrbitData(
    val isActive: Boolean = false,
    val centerOffset: Offset = Offset.Zero,
    val touchOffset: Offset = Offset.Zero,
    val selectedIndex: Int? = null,
    val apps: List<AppInfo> = emptyList()
)

object QuickOrbitMath {
    private const val START_ANGLE_DEG = -175f
    private const val SWEEP_ANGLE_DEG = 80f

    fun getItemAngle(index: Int, totalItems: Int): Float {
        if (totalItems <= 1) return -135f
        val step = SWEEP_ANGLE_DEG / (totalItems - 1)
        return START_ANGLE_DEG + (index * step)
    }

    fun calculateSelectedIndex(
        dragOffset: Offset,
        totalItems: Int,
        activationRadiusPx: Float
    ): Int? {
        if (totalItems <= 0) return null
        val distance = sqrt(dragOffset.x * dragOffset.x + dragOffset.y * dragOffset.y)
        if (distance < activationRadiusPx) return null

        var angle = Math.toDegrees(atan2(dragOffset.y.toDouble(), dragOffset.x.toDouble())).toFloat()
        if (angle > 0) angle -= 360f

        var closestIndex = 0
        var minAngleDiff = Float.MAX_VALUE

        for (i in 0 until totalItems) {
            val itemAngle = getItemAngle(i, totalItems)
            val diff = abs(angle - itemAngle)
            if (diff < minAngleDiff) {
                minAngleDiff = diff
                closestIndex = i
            }
        }

        return closestIndex
    }
}
