package com.khaled.frais.features.quicksettings

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.telephony.TelephonyManager
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.core.content.getSystemService
import com.khaled.frais.FraisApp
import com.khaled.frais.utils.HShizuku
import com.khaled.frais.utils.HSystemInfo
import com.khaled.frais.utils.HUI

object QuickSettingsManager {

    var isFlashlightActive by mutableStateOf(false)

    init {
        runCatching {
            val cm = FraisApp.app.getSystemService<CameraManager>()
            cm?.registerTorchCallback(object : CameraManager.TorchCallback() {
                override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                    isFlashlightActive = enabled
                }
            }, Handler(Looper.getMainLooper()))
        }
    }

    data class RingerInfo(
        val title: String,
        val icon: ImageVector,
        val isActive: Boolean,
    )

    fun getRingerInfo(context: Context): RingerInfo {
        val audioManager = context.getSystemService<AudioManager>()
        return when (audioManager?.ringerMode) {
            AudioManager.RINGER_MODE_NORMAL -> RingerInfo("Sound", Icons.AutoMirrored.Filled.VolumeUp, true)
            AudioManager.RINGER_MODE_VIBRATE -> RingerInfo("Vibrate", Icons.Default.Vibration, true)
            else -> RingerInfo("Silent", Icons.AutoMirrored.Filled.VolumeOff, false)
        }
    }

    fun cycleRingerMode(context: Context) {
        runCatching {
            val audioManager = context.getSystemService<AudioManager>() ?: return
            val nextMode = when (audioManager.ringerMode) {
                AudioManager.RINGER_MODE_NORMAL -> AudioManager.RINGER_MODE_VIBRATE
                AudioManager.RINGER_MODE_VIBRATE -> AudioManager.RINGER_MODE_SILENT
                else -> AudioManager.RINGER_MODE_NORMAL
            }
            audioManager.ringerMode = nextMode
        }.onFailure {
            HUI.showToast("Ringer mode restricted")
        }
    }

    @SuppressLint("MissingPermission")
    @Suppress("DEPRECATION")
    fun isSettingActive(context: Context, type: QuickSettingType): Boolean {
        return runCatching {
            when (type) {
                QuickSettingType.WIFI -> {
                    val wifiManager = context.applicationContext.getSystemService<WifiManager>()
                    when (runCatching { wifiManager?.wifiState }.getOrNull()) {
                        WifiManager.WIFI_STATE_ENABLED, WifiManager.WIFI_STATE_ENABLING -> true
                        WifiManager.WIFI_STATE_DISABLED, WifiManager.WIFI_STATE_DISABLING -> false
                        else -> {
                            val managerEnabled = runCatching { wifiManager?.isWifiEnabled == true }.getOrDefault(false)
                            val settingsEnabled = runCatching {
                                Settings.Global.getInt(context.contentResolver, Settings.Global.WIFI_ON, 0) != 0 ||
                                Settings.Global.getInt(context.contentResolver, "wifi_on", 0) != 0
                            }.getOrDefault(false)
                            managerEnabled || settingsEnabled
                        }
                    }
                }
                QuickSettingType.MOBILE_DATA -> {
                    val telephonyManager = context.getSystemService<TelephonyManager>()
                    val isDataOn = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        runCatching { telephonyManager?.isDataEnabled == true }.getOrDefault(false)
                    } else false

                    isDataOn || Settings.Global.getInt(context.contentResolver, "mobile_data", 0) == 1
                }
                QuickSettingType.RINGER_MODE -> {
                    getRingerInfo(context).isActive
                }
                QuickSettingType.BLUETOOTH -> {
                    val adapterEnabled = runCatching {
                        val adapter = BluetoothAdapter.getDefaultAdapter()
                        adapter?.isEnabled == true
                    }.getOrDefault(false)
                    val settingsEnabled = runCatching {
                        Settings.Global.getInt(context.contentResolver, Settings.Global.BLUETOOTH_ON, 0) != 0 ||
                        Settings.Global.getInt(context.contentResolver, "bluetooth_on", 0) != 0
                    }.getOrDefault(false)
                    adapterEnabled || settingsEnabled
                }
                QuickSettingType.LOCATION -> {
                    HSystemInfo.isLocationEnabled()
                }
                QuickSettingType.FLASHLIGHT -> {
                    isFlashlightActive
                }
                QuickSettingType.BATTERY_SAVER -> {
                    val powerManager = context.getSystemService<PowerManager>()
                    val isPowerSave = runCatching { powerManager?.isPowerSaveMode == true }.getOrDefault(false)
                    val settingsMode = runCatching {
                        Settings.Global.getInt(context.contentResolver, "low_power", 0) != 0
                    }.getOrDefault(false)
                    isPowerSave || settingsMode
                }
                QuickSettingType.HOTSPOT -> {
                    val wifiManager = context.applicationContext.getSystemService<WifiManager>()
                    val isApEnabled = runCatching {
                        val method = wifiManager?.javaClass?.getMethod("isWifiApEnabled")
                        method?.invoke(wifiManager) as? Boolean
                    }.getOrNull() == true

                    val apState = runCatching {
                        val method = wifiManager?.javaClass?.getMethod("getWifiApState")
                        (method?.invoke(wifiManager) as? Int) ?: 0
                    }.getOrDefault(0)
                    val isApStateActive = apState == 13 || apState == 12

                    val settingsAp = runCatching {
                        Settings.Global.getInt(context.contentResolver, "wifi_ap_enabled", 0) == 1 ||
                        Settings.Global.getInt(context.contentResolver, "softap_wifi_enabled", 0) == 1 ||
                        Settings.System.getInt(context.contentResolver, "wifi_hotspot_state", 0) == 1
                    }.getOrDefault(false)

                    isApEnabled || isApStateActive || settingsAp
                }
            }
        }.getOrDefault(false)
    }

    fun toggleSetting(context: Context, type: QuickSettingType, currentlyActive: Boolean) {
        if (type == QuickSettingType.RINGER_MODE) {
            cycleRingerMode(context)
            return
        }

        val targetState = !currentlyActive
        val hasShizuku = com.khaled.frais.utils.ShizukuHelper.isShizukuGranted()

        runCatching {
            when (type) {
                QuickSettingType.WIFI -> {
                    val wifiManager = context.applicationContext.getSystemService<WifiManager>()
                    val directSuccess = runCatching {
                        @Suppress("DEPRECATION")
                        wifiManager?.setWifiEnabled(targetState) == true
                    }.getOrDefault(false)

                    if (!directSuccess) {
                        if (hasShizuku) {
                            HShizuku.setWifiEnabled(targetState)
                        } else {
                            val panelActions = buildList {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                    add("android.settings.PANEL_INTERNET_CONNECTIVITY")
                                    add("android.settings.PANEL_WIFI")
                                }
                                add(Settings.ACTION_WIFI_SETTINGS)
                            }
                            launchPanel(context, panelActions)
                        }
                    }
                }
                QuickSettingType.MOBILE_DATA -> {
                    if (hasShizuku) {
                        HShizuku.setDataEnabled(targetState)
                    } else {
                        launchPanel(context, listOf(Settings.ACTION_DATA_ROAMING_SETTINGS))
                    }
                }
                QuickSettingType.BLUETOOTH -> {
                    if (hasShizuku) {
                        HShizuku.setBluetoothEnabled(targetState)
                    } else {
                        launchPanel(context, listOf(Settings.ACTION_BLUETOOTH_SETTINGS))
                    }
                }
                QuickSettingType.LOCATION -> {
                    if (hasShizuku) {
                        val mode = if (targetState) "3" else "0"
                        HShizuku.execute("settings put secure location_mode $mode")
                    } else {
                        launchPanel(context, listOf(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                    }
                }
                QuickSettingType.FLASHLIGHT -> {
                    val cameraManager = context.getSystemService<CameraManager>()
                    val cameraId = runCatching {
                        cameraManager?.cameraIdList?.firstOrNull { id ->
                            runCatching { cameraManager.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true }.getOrDefault(false)
                        } ?: cameraManager?.cameraIdList?.firstOrNull()
                    }.getOrNull()

                    if (cameraId != null) {
                        runCatching {
                            cameraManager?.setTorchMode(cameraId, targetState)
                            isFlashlightActive = targetState
                        }.onFailure {
                            if (hasShizuku) {
                                val cmd = if (targetState) "cmd flashlight on" else "cmd flashlight off"
                                HShizuku.execute(cmd)
                                isFlashlightActive = targetState
                            } else {
                                HUI.showToast("Flashlight restricted")
                            }
                        }
                    } else if (hasShizuku) {
                        val cmd = if (targetState) "cmd flashlight on" else "cmd flashlight off"
                        HShizuku.execute(cmd)
                        isFlashlightActive = targetState
                    } else {
                        HUI.showToast("Flashlight not available")
                    }
                }
                QuickSettingType.BATTERY_SAVER -> {
                    if (hasShizuku) {
                        HShizuku.setBatterySaverEnabled(targetState)
                        runCatching { HShizuku.execute("cmd power set-mode ${if (targetState) 1 else 0}") }
                    } else {
                        val saverActions = buildList {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP_MR1) {
                                add(Settings.ACTION_BATTERY_SAVER_SETTINGS)
                            }
                            add("android.intent.action.POWER_USAGE_SUMMARY")
                            add(Settings.ACTION_SETTINGS)
                        }
                        launchPanel(context, saverActions)
                    }
                }
                QuickSettingType.HOTSPOT -> {
                    if (hasShizuku) {
                        val action = if (targetState) "start" else "stop"
                        val enableStr = if (targetState) "enable" else "disable"
                        HShizuku.execute("cmd tethering $action wifi")
                        HShizuku.execute("cmd connectivity tethering $action wifi")
                        HShizuku.execute("svc wifi hotspot $enableStr")
                        HShizuku.execute("cmd statusbar click-tile com.android.systemui/.qs.tiles.HotspotTile")
                    } else {
                        val hotspotActions = buildList {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                add("android.settings.WIFI_TETHER_SETTINGS")
                            }
                            add("android.settings.TETHER_SETTINGS")
                            add(Settings.ACTION_WIRELESS_SETTINGS)
                        }
                        launchPanel(context, hotspotActions)
                    }
                }
            }
        }.onFailure {
            HUI.showToast("Settings panel restricted")
        }
    }

    private fun launchPanel(context: Context, actions: List<String>) {
        for (action in actions) {
            val success = runCatching {
                val intent = Intent(action).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                true
            }.getOrDefault(false)
            if (success) return
        }
    }
}
