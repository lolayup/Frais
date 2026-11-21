package com.khaled.frais.features.quicksettings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.graphics.vector.ImageVector

enum class QuickSettingType(
    val title: String,
    val activeIcon: ImageVector,
    val inactiveIcon: ImageVector,
) {
    RINGER_MODE("Sound", Icons.AutoMirrored.Filled.VolumeUp, Icons.AutoMirrored.Filled.VolumeOff),
    BATTERY_SAVER("Saver", Icons.Default.BatteryAlert, Icons.Default.BatteryFull),
    MOBILE_DATA("Data", Icons.Default.SignalCellular4Bar, Icons.Default.SignalCellularOff),
    BLUETOOTH("Bluetooth", Icons.Default.Bluetooth, Icons.Default.BluetoothDisabled),
    WIFI("Wi-Fi", Icons.Default.Wifi, Icons.Default.WifiOff),
    LOCATION("Location", Icons.Default.LocationOn, Icons.Default.LocationOff),
    FLASHLIGHT("Flash", Icons.Default.FlashlightOn, Icons.Default.FlashlightOff),
    HOTSPOT("Hotspot", Icons.Default.WifiTethering, Icons.Default.WifiTetheringOff)
}
