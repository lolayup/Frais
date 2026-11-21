package com.khaled.frais.island

import android.content.Context
import android.content.Intent
import android.os.PowerManager
import android.provider.AlarmClock
import android.provider.Settings
import android.media.AudioManager
import com.khaled.frais.features.quicksettings.QuickSettingType
import com.khaled.frais.features.quicksettings.QuickSettingsManager
import com.khaled.frais.utils.HUI

object IslandActions {

    fun toggleBatterySaver(context: Context) {
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val isPowerSave = powerManager?.isPowerSaveMode == true
        QuickSettingsManager.toggleSetting(context, QuickSettingType.BATTERY_SAVER, isPowerSave)
        HUI.showToast(if (!isPowerSave) "Battery Saver Enabled" else "Battery Saver Disabled")
    }

    fun toggleMobileData(context: Context) {
        val isActive = QuickSettingsManager.isSettingActive(context, QuickSettingType.MOBILE_DATA)
        QuickSettingsManager.toggleSetting(context, QuickSettingType.MOBILE_DATA, isActive)
        HUI.showToast(if (!isActive) "Mobile Data Enabled" else "Mobile Data Disabled")
    }

    fun openDefaultClock(context: Context) {
        val intents = listOf(
            Intent(AlarmClock.ACTION_SHOW_ALARMS),
            Intent(Intent.ACTION_MAIN).addCategory("android.intent.category.DESK_CLOCK"),
            context.packageManager.getLaunchIntentForPackage("com.google.android.deskclock") ?: Intent(),
            context.packageManager.getLaunchIntentForPackage("com.sec.android.app.clockpackage") ?: Intent(),
            Intent(Settings.ACTION_DATE_SETTINGS)
        )
        for (intent in intents) {
            val resolved = intent.resolveActivity(context.packageManager)
            if (resolved != null || intent.action != null || intent.`package` != null) {
                runCatching {
                    context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    return
                }
            }
        }
        runCatching {
            val alarmIntent = Intent(AlarmClock.ACTION_SHOW_ALARMS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(alarmIntent)
        }.onFailure {
            HUI.showToast("No clock application found")
        }
    }

    fun setVolume(context: Context, progress: Float) {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val targetVol = (progress * maxVol).toInt().coerceIn(0, maxVol)
        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetVol, 0)
    }

    fun getVolume(context: Context): Float {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return 0f
        val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).toFloat()
        val curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat()
        return if (maxVol > 0f) curVol / maxVol else 0f
    }

    fun setBrightness(context: Context, progress: Float) {
        val target = (progress.coerceIn(0f, 1f) * 255).toInt()
        runCatching {
            if (Settings.System.canWrite(context)) {
                Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, target)
            } else {
                val intent = Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, android.net.Uri.parse("package:${context.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                HUI.showToast("Grant Modify System Settings permission for brightness")
            }
        }
    }

    fun getBrightness(context: Context): Float {
        return runCatching {
            val current = Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 125)
            current / 255f
        }.getOrDefault(0.5f)
    }
}
