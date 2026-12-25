package com.khaled.frais.utils

import android.content.Context
import android.content.pm.PackageManager
import rikka.shizuku.Shizuku

enum class ShizukuStatus {
    AVAILABLE_AND_GRANTED,
    PERMISSION_DENIED,
    SERVICE_NOT_RUNNING
}

object ShizukuHelper {

    fun isShizukuAvailable(): Boolean {
        return runCatching {
            (Shizuku.pingBinder() && Shizuku.getBinder() != null) || RootHelper.isRootAvailable()
        }.getOrDefault(false)
    }

    fun isShizukuGranted(): Boolean {
        return runCatching {
            RootHelper.isRootAvailable() || (isShizukuAvailable() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED)
        }.getOrDefault(false)
    }

    fun getStatus(): ShizukuStatus {
        if (!isShizukuAvailable()) return ShizukuStatus.SERVICE_NOT_RUNNING
        if (!isShizukuGranted()) return ShizukuStatus.PERMISSION_DENIED
        return ShizukuStatus.AVAILABLE_AND_GRANTED
    }

    fun requestPermissionSafely(requestCode: Int = 1001): Boolean {
        if (isShizukuAvailable()) {
            runCatching { Shizuku.requestPermission(requestCode) }
            return true
        }
        return false
    }

    fun promptPermissionOrShowError(context: Context, actionDescription: String): Boolean {
        return when (getStatus()) {
            ShizukuStatus.AVAILABLE_AND_GRANTED -> true
            ShizukuStatus.PERMISSION_DENIED -> {
                requestPermissionSafely(1001)
                HUI.showToast("SHIZUKU PERMISSION REQUIRED FOR $actionDescription")
                false
            }
            ShizukuStatus.SERVICE_NOT_RUNNING -> {
                HUI.showToast("SHIZUKU SERVICE NOT RUNNING ($actionDescription)")
                false
            }
        }
    }
}
