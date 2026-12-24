package com.khaled.frais.utils

import android.app.AlarmManager
import android.location.LocationManager
import android.os.Build
import android.provider.Settings
import androidx.core.content.getSystemService
import com.khaled.frais.FraisApp.Companion.app
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object HSystemInfo {
    fun getNextAlarm(): String? {
        val alarmManager = app.getSystemService<AlarmManager>() ?: return null
        
        val nextAlarm = alarmManager.nextAlarmClock
        
        @Suppress("DEPRECATION")
        val settingsAlarm = Settings.System.getString(app.contentResolver, Settings.System.NEXT_ALARM_FORMATTED)
        
        if (nextAlarm == null) {
            return if (!settingsAlarm.isNullOrBlank()) {
                settingsAlarm.uppercase().split(" ").take(2).joinToString(" ")
            } else null
        }

        val triggerTime = nextAlarm.triggerTime
        val now = System.currentTimeMillis()
        val diff = triggerTime - now
        
        if (diff < -5000) return null
        
        val date = Date(triggerTime)
        val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault()).format(date)
        val dayFormat = SimpleDateFormat("EEE", Locale.getDefault()).format(date).uppercase()
        
        return when {
            diff < 60000 -> "RINGING"
            diff < 3600000 -> "${diff / 60000} MIN"
            diff < 43200000 -> timeFormat
            else -> "$dayFormat $timeFormat"
        }
    }

    fun isMobileDataEnabled(): Boolean {
        return try {
            Settings.Global.getInt(app.contentResolver, "mobile_data", 0) == 1
        } catch (e: Exception) {
            false
        }
    }

    fun isLocationEnabled(): Boolean {
        return try {
            val locationManager = app.getSystemService<LocationManager>()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                locationManager?.isLocationEnabled ?: false
            } else {
                @Suppress("DEPRECATION")
                val mode = Settings.Secure.getInt(app.contentResolver, Settings.Secure.LOCATION_MODE, Settings.Secure.LOCATION_MODE_OFF)
                mode != Settings.Secure.LOCATION_MODE_OFF
            }
        } catch (e: Exception) {
            false
        }
    }
}
