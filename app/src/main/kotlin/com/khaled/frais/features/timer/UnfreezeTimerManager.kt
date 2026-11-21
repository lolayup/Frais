
package com.khaled.frais.features.timer

import android.os.SystemClock
import com.khaled.frais.app.AppInfo

object UnfreezeTimerManager {

    fun onAppUnfrozen(app: AppInfo) {
        if (app.unfrozenAt <= 0L) {
            app.unfrozenAt = SystemClock.elapsedRealtime()
        }
    }

    fun onAppFrozen(app: AppInfo) {
        app.unfrozenAt = 0L
    }

    fun getUnfrozenDurationMs(app: AppInfo): Long {
        if (app.state != AppInfo.State.UNFROZEN) return 0L

        val startTime = app.unfrozenAt
        if (startTime <= 0L) return 0L

        return (SystemClock.elapsedRealtime() - startTime)
            .coerceAtLeast(0L)
    }

    fun formatDuration(durationMs: Long): String {
        if (durationMs <= 0L) return "0s"

        val totalSeconds = durationMs / 1000L

        val days = totalSeconds / 86400L
        val hours = (totalSeconds % 86400L) / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L

        return when {
            days > 0 -> "${days}d ${hours}h"
            hours > 0 -> "${hours}h ${minutes}m"
            minutes > 0 -> "${minutes}m ${seconds}s"
            else -> "${seconds}s"
        }
    }
}
