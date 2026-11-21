package com.khaled.frais.utils

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.os.Build
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.graphics.vector.ImageVector
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class BluetoothDeviceCategory(val icon: ImageVector) {
    EARBUDS(Icons.Default.BluetoothConnected),
    HEADPHONES(Icons.Default.Headphones),
    SPEAKER(Icons.Default.Speaker),
    WATCH(Icons.Default.Watch),
    CAR(Icons.Default.DirectionsCar),
    COMPUTER(Icons.Default.Laptop),
    PERIPHERAL(Icons.Default.Keyboard),
    GENERIC_CONNECTED(Icons.Default.BluetoothConnected),
    DISCONNECTED(Icons.Default.Bluetooth),
    DISABLED(Icons.Default.BluetoothDisabled)
}

data class BluetoothBatteryInfo(
    val deviceName: String = "",
    val mainBattery: Int = -1,
    val leftBudBattery: Int = -1,
    val rightBudBattery: Int = -1,
    val caseBattery: Int = -1,
    val isEarbudsWithCase: Boolean = false,
    val earbudsLevel: Int = -1
)

object HBluetoothDetector {

    @SuppressLint("MissingPermission")
    fun getConnectedDeviceCategory(context: Context): BluetoothDeviceCategory {
        val bluetoothManager = runCatching {
            context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        }.getOrNull() ?: return BluetoothDeviceCategory.DISCONNECTED

        val adapter = runCatching { bluetoothManager.adapter }.getOrNull()
            ?: return BluetoothDeviceCategory.DISCONNECTED

        if (!runCatching { adapter.isEnabled }.getOrDefault(false)) return BluetoothDeviceCategory.DISABLED

        val isA2dpConnected = runCatching {
            adapter.getProfileConnectionState(BluetoothProfile.A2DP) == BluetoothAdapter.STATE_CONNECTED
        }.getOrDefault(false)
        val isHeadsetConnected = runCatching {
            adapter.getProfileConnectionState(BluetoothProfile.HEADSET) == BluetoothAdapter.STATE_CONNECTED
        }.getOrDefault(false)

        val isAudioConnected = isA2dpConnected || isHeadsetConnected

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (context.checkSelfPermission(android.Manifest.permission.BLUETOOTH_CONNECT) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                return if (isAudioConnected) BluetoothDeviceCategory.GENERIC_CONNECTED else BluetoothDeviceCategory.DISCONNECTED
            }
        }

        val connectedDevices = mutableListOf<BluetoothDevice>()
        runCatching { bluetoothManager.getConnectedDevices(BluetoothProfile.A2DP) }
        runCatching { bluetoothManager.getConnectedDevices(BluetoothProfile.HEADSET) }

        val distinctDevices = connectedDevices.distinctBy { runCatching { it.address }.getOrDefault("") }
        if (distinctDevices.isEmpty()) {
            return if (isAudioConnected) BluetoothDeviceCategory.GENERIC_CONNECTED else BluetoothDeviceCategory.DISCONNECTED
        }

        val categories = distinctDevices.map { categorizeDevice(it) }
        return selectHighestPriorityCategory(categories)
    }

    suspend fun getConnectedDeviceCategoryAsync(context: Context): BluetoothDeviceCategory = withContext(Dispatchers.IO) {
        getConnectedDeviceCategory(context)
    }

    @SuppressLint("MissingPermission")
    fun getConnectedDeviceBattery(context: Context): BluetoothBatteryInfo? {
        val bluetoothManager = runCatching {
            context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        }.getOrNull() ?: return null

        val adapter = runCatching { bluetoothManager.adapter }.getOrNull() ?: return null
        if (!runCatching { adapter.isEnabled }.getOrDefault(false)) return null

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (context.checkSelfPermission(android.Manifest.permission.BLUETOOTH_CONNECT) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                return null
            }
        }

        val connectedDevices = mutableListOf<BluetoothDevice>()
        runCatching { connectedDevices.addAll(bluetoothManager.getConnectedDevices(BluetoothProfile.A2DP)) }
        runCatching { connectedDevices.addAll(bluetoothManager.getConnectedDevices(BluetoothProfile.HEADSET)) }

        val device = connectedDevices.firstOrNull() ?: return null
        val name = runCatching { device.name }.getOrNull() ?: "Bluetooth Device"

        var batteryLevel = -1
        runCatching {
            val method = device.javaClass.getMethod("getBatteryLevel")
            batteryLevel = (method.invoke(device) as? Int) ?: -1
        }

        return BluetoothBatteryInfo(
            deviceName = name,
            mainBattery = batteryLevel,
            leftBudBattery = -1,
            rightBudBattery = -1,
            caseBattery = -1,
            isEarbudsWithCase = false,
            earbudsLevel = batteryLevel
        )
    }

    @SuppressLint("MissingPermission")
    private fun categorizeDevice(device: BluetoothDevice): BluetoothDeviceCategory {
        val name = runCatching { device.name ?: "" }.getOrDefault("").uppercase()
        val btClass = runCatching { device.bluetoothClass }.getOrNull()

        when {
            name.contains("AIRPODS") || name.contains("EARBUDS") || name.contains("BUDS") ||
            name.contains("DOTS") || name.contains("TWS") || name.contains("EAR") ||
            name.contains("PODS") || name.contains("BEATS") || name.contains("BOSE") ||
            name.contains("SONY") || name.contains("JBL") || name.contains("SOUNDCORE") ||
            name.contains("ANKER") || name.contains("NOTHING") || name.contains("FREEBUDS") ||
            name.contains("GALAXY BUDS") || name.contains("PIXEL BUDS") || name.contains("HEADSET") ||
            name.contains("HEADPHONE") || name.contains("AUDIO") || name.contains("WIRELESS") -> return BluetoothDeviceCategory.EARBUDS

            name.contains("SPEAKER") || name.contains("SOUNDBAR") || name.contains("BOOMBOX") || name.contains("PILL") -> return BluetoothDeviceCategory.SPEAKER
            name.contains("WATCH") || name.contains("BAND") || name.contains("GALAXY WATCH") || name.contains("PIXEL WATCH") -> return BluetoothDeviceCategory.WATCH
            name.contains("CAR") || name.contains("AUTO") || name.contains("VEHICLE") -> return BluetoothDeviceCategory.CAR
        }

        if (btClass != null) {
            val devClass = runCatching { btClass.deviceClass }.getOrDefault(0)
            val majorClass = runCatching { btClass.majorDeviceClass }.getOrDefault(0)

            when (devClass) {
                BluetoothClass.Device.AUDIO_VIDEO_WEARABLE_HEADSET,
                BluetoothClass.Device.AUDIO_VIDEO_HEADPHONES,
                BluetoothClass.Device.AUDIO_VIDEO_HANDSFREE,
                BluetoothClass.Device.AUDIO_VIDEO_PORTABLE_AUDIO,
                BluetoothClass.Device.AUDIO_VIDEO_UNCATEGORIZED -> return BluetoothDeviceCategory.EARBUDS

                BluetoothClass.Device.AUDIO_VIDEO_LOUDSPEAKER -> return BluetoothDeviceCategory.SPEAKER
                BluetoothClass.Device.AUDIO_VIDEO_CAR_AUDIO -> return BluetoothDeviceCategory.CAR
                BluetoothClass.Device.WEARABLE_WRIST_WATCH -> return BluetoothDeviceCategory.WATCH
                BluetoothClass.Device.PERIPHERAL_KEYBOARD_POINTING, BluetoothClass.Device.PERIPHERAL_KEYBOARD -> return BluetoothDeviceCategory.PERIPHERAL
            }

            when (majorClass) {
                BluetoothClass.Device.Major.AUDIO_VIDEO -> return BluetoothDeviceCategory.EARBUDS
                BluetoothClass.Device.Major.WEARABLE -> return BluetoothDeviceCategory.WATCH
                BluetoothClass.Device.Major.COMPUTER -> return BluetoothDeviceCategory.COMPUTER
                BluetoothClass.Device.Major.PERIPHERAL -> return BluetoothDeviceCategory.PERIPHERAL
            }
        }

        return BluetoothDeviceCategory.GENERIC_CONNECTED
    }

    private fun selectHighestPriorityCategory(categories: List<BluetoothDeviceCategory>): BluetoothDeviceCategory {
        val priorityMap = mapOf(
            BluetoothDeviceCategory.EARBUDS to 1,
            BluetoothDeviceCategory.HEADPHONES to 2,
            BluetoothDeviceCategory.SPEAKER to 3,
            BluetoothDeviceCategory.WATCH to 4,
            BluetoothDeviceCategory.CAR to 5,
            BluetoothDeviceCategory.COMPUTER to 6,
            BluetoothDeviceCategory.PERIPHERAL to 7,
            BluetoothDeviceCategory.GENERIC_CONNECTED to 8,
            BluetoothDeviceCategory.DISCONNECTED to 9,
            BluetoothDeviceCategory.DISABLED to 10
        )
        return categories.minByOrNull { priorityMap[it] ?: 99 } ?: BluetoothDeviceCategory.GENERIC_CONNECTED
    }
}
