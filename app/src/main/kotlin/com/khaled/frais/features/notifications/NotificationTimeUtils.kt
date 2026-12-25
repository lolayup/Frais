package com.khaled.frais.features.notifications

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object NotificationTimeUtils {
    fun formatRelativeTime(postTime: Long): String {
        val now = System.currentTimeMillis()
        val diffMs = (now - postTime).coerceAtLeast(0L)
        val diffSecs = diffMs / 1000L
        val diffMins = diffSecs / 60L
        val diffHours = diffMins / 60L

        return when {
            diffMins < 1 -> "NOW"
            diffMins < 60 -> "${diffMins}m ago"
            diffHours < 24 -> "${diffHours}h ago"
            else -> SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(postTime))
        }
    }
}
