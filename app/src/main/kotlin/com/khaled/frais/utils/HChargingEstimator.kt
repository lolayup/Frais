package com.khaled.frais.utils

import android.content.Context
import android.os.BatteryManager
import android.os.Build
import java.util.Calendar
import java.util.Locale

object HChargingEstimator {

    fun getChargingEstimateMs(context: Context, batteryLevel: Int, isCharging: Boolean): Long? {
        if (!isCharging || batteryLevel >= 100) return null

        val batteryManager = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        val remainingMs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching { batteryManager?.computeChargeTimeRemaining() }.getOrNull()
        } else {
            null
        }

        if (remainingMs != null && remainingMs > 0L) return remainingMs

        // Fallback estimate if system API is unavailable (-1L): ~1.2 mins per 1%
        val remainingPercent = (100 - batteryLevel).coerceAtLeast(0)
        return remainingPercent * 72_000L
    }

    fun getProjectedClockProgress(remainingMs: Long): Float {
        val cal = Calendar.getInstance()
        val currentSecsInDay = cal.get(Calendar.HOUR_OF_DAY) * 3600 + cal.get(Calendar.MINUTE) * 60 + cal.get(Calendar.SECOND)
        val remainingSecs = (remainingMs / 1000L).toInt()
        val projectedSecsInDay = (currentSecsInDay + remainingSecs) % 86400
        return (projectedSecsInDay / 86400f).coerceIn(0f, 1f)
    }

    fun getFullChargeClockTime(remainingMs: Long, is12Hour: Boolean): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.MILLISECOND, remainingMs.toInt())
        val hour24 = cal.get(Calendar.HOUR_OF_DAY)
        val minute = cal.get(Calendar.MINUTE)

        return if (is12Hour) {
            val hour12 = if (hour24 == 0) 12 else if (hour24 > 12) hour24 - 12 else hour24
            val amPm = if (hour24 < 12) "AM" else "PM"
            String.format(Locale.US, "%d:%02d %s", hour12, minute, amPm)
        } else {
            String.format(Locale.US, "%02d:%02d", hour24, minute)
        }
    }
}
