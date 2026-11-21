package com.khaled.frais.island.utils

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import androidx.annotation.ColorInt
import kotlin.math.PI

object BatteryRingDrawer {
    fun drawBatteryRing(
        batteryLevel: Int,
        @ColorInt ringColor: Int,
        @ColorInt trackColor: Int,
        hasStatusIcon: Boolean,
        width: Int,
        height: Int,
        gapDegrees: Float? = null,
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val progressBitmap = drawProgressArc(batteryLevel, ringColor, hasStatusIcon, width, height, gapDegrees)
        val trackBitmap = drawTrackArc(batteryLevel, trackColor, hasStatusIcon, width, height, gapDegrees)

        canvas.drawBitmap(trackBitmap, 0f, 0f, null)
        canvas.drawBitmap(progressBitmap, 0f, 0f, null)

        return bitmap
    }

    private fun drawProgressArc(
        batteryLevel: Int,
        @ColorInt color: Int,
        hasStatusIcon: Boolean,
        width: Int,
        height: Int,
        gapDegrees: Float? = null,
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val clampedLevel = batteryLevel.coerceIn(0, 100)
        if (clampedLevel <= 0) return bitmap

        val strokeWidth = width * 0.08f
        val padding = strokeWidth + (width * 0.02f)
        val rect = RectF(padding, padding, width - padding, height - padding)
        val radius = rect.width() / 2f

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            this.strokeWidth = strokeWidth
            this.color = color
        }

        val topGapDegrees = gapDegrees ?: if (hasStatusIcon) 60f else 0f
        val capAngleDegrees = ((strokeWidth / 2f) / radius) * (180f / PI.toFloat())

        if (clampedLevel >= 100 && !hasStatusIcon) {
            canvas.drawArc(rect, -90f, 360f, false, paint)
            return bitmap
        }

        val segmentGapDegrees = 8f
        val startAngle = -90f + (topGapDegrees / 2)
        val totalAvailableSweep = 360f - topGapDegrees

        val topPadding = if (!hasStatusIcon) segmentGapDegrees / 2f else 0f
        val visualStart = startAngle + topPadding
        val progressSweepRaw = (clampedLevel / 100f) * totalAvailableSweep
        val visualEnd = (startAngle + progressSweepRaw - (segmentGapDegrees / 2)).coerceAtLeast(visualStart)

        val visualSpan = visualEnd - visualStart
        if (visualSpan > (capAngleDegrees * 2)) {
            val drawStart = visualStart + capAngleDegrees
            val drawSweep = (visualEnd - capAngleDegrees) - drawStart
            if (drawSweep > 0) {
                canvas.drawArc(rect, drawStart, drawSweep, false, paint)
            }
        }

        return bitmap
    }

    private fun drawTrackArc(
        batteryLevel: Int,
        @ColorInt color: Int,
        hasStatusIcon: Boolean,
        width: Int,
        height: Int,
        gapDegrees: Float? = null,
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val clampedLevel = batteryLevel.coerceIn(0, 100)
        if (clampedLevel >= 100) return bitmap

        val strokeWidth = width * 0.08f
        val trackStrokeWidth = strokeWidth * 0.5f
        val padding = strokeWidth + (width * 0.02f)
        val rect = RectF(padding, padding, width - padding, height - padding)
        val radius = rect.width() / 2f

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            this.strokeWidth = trackStrokeWidth
            this.color = color
        }

        val topGapDegrees = gapDegrees ?: if (hasStatusIcon) 60f else 0f
        val trackCapAngleDegrees = ((trackStrokeWidth / 2f) / radius) * (180f / PI.toFloat())
        val startAngle = -90f + (topGapDegrees / 2)
        val totalAvailableSweep = 360f - topGapDegrees
        val progressSweepRaw = (clampedLevel / 100f) * totalAvailableSweep
        val segmentGapDegrees = 8f

        val visualStart = (startAngle + progressSweepRaw + (segmentGapDegrees / 2)).coerceAtMost(startAngle + totalAvailableSweep)
        val topPadding = if (!hasStatusIcon) segmentGapDegrees / 2f else 0f
        val visualEnd = startAngle + totalAvailableSweep - topPadding

        val visualSpan = visualEnd - visualStart
        if (visualSpan > (trackCapAngleDegrees * 2)) {
            val drawStart = visualStart + trackCapAngleDegrees
            val drawSweep = (visualEnd - trackCapAngleDegrees) - drawStart
            if (drawSweep > 0) {
                canvas.drawArc(rect, drawStart, drawSweep, false, paint)
            }
        }

        return bitmap
    }
}
