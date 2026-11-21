package com.khaled.frais.utils

import android.content.Context
import android.provider.Settings

object HSuperFastChargingManager {

    fun isSupported(context: Context): Boolean {
        val cr = context.contentResolver
        val sf = runCatching { Settings.System.getInt(cr, "super_fast_charging", -1) }.getOrDefault(-1)
        val fc = runCatching { Settings.System.getInt(cr, "fast_charging", -1) }.getOrDefault(-1)
        val afc = runCatching { Settings.System.getInt(cr, "adaptive_fast_charging", -1) }.getOrDefault(-1)
        return sf != -1 || fc != -1 || afc != -1
    }

    fun isEnabled(context: Context): Boolean {
        val cr = context.contentResolver
        val sf = runCatching { Settings.System.getInt(cr, "super_fast_charging", -1) }.getOrDefault(-1)
        if (sf != -1) return sf == 1
        val fc = runCatching { Settings.System.getInt(cr, "fast_charging", -1) }.getOrDefault(-1)
        if (fc != -1) return fc == 1
        val afc = runCatching { Settings.System.getInt(cr, "adaptive_fast_charging", -1) }.getOrDefault(-1)
        if (afc != -1) return afc == 1
        return false
    }

    fun setEnabled(context: Context, enabled: Boolean): Boolean {
        val target = if (enabled) 1 else 0
        val cr = context.contentResolver
        var success = false

        runCatching {
            Settings.System.putInt(cr, "super_fast_charging", target)
            success = true
        }
        runCatching {
            Settings.System.putInt(cr, "fast_charging", target)
            success = true
        }
        runCatching {
            Settings.System.putInt(cr, "adaptive_fast_charging", target)
            success = true
        }

        if (!success && ShizukuHelper.isShizukuGranted()) {
            HShizuku.execute("settings put system super_fast_charging $target")
            HShizuku.execute("settings put system fast_charging $target")
            HShizuku.execute("settings put system adaptive_fast_charging $target")
            success = true
        }

        return success
    }
}
