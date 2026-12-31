package com.khaled.frais.features.quicksettings

import android.bluetooth.BluetoothAdapter
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.location.LocationManager
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.telephony.TelephonyManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.getSystemService
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.khaled.frais.features.faces.CircularBatteryIndicator
import com.khaled.frais.features.faces.CircularDualSimSignalIndicator
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.khaled.frais.app.FraisData
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@Composable
fun QuickSettingsRow(
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val coroutineScope = rememberCoroutineScope()

    val fixedTypes = remember {
        listOf(
            QuickSettingType.RINGER_MODE,
            QuickSettingType.BATTERY_SAVER,
            QuickSettingType.MOBILE_DATA,
            QuickSettingType.BLUETOOTH,
            QuickSettingType.WIFI,
            QuickSettingType.LOCATION,
            QuickSettingType.FLASHLIGHT,
        )
    }

    var statesMap by remember {
        mutableStateOf(
            fixedTypes.associateWith { QuickSettingsManager.isSettingActive(context, it) }
        )
    }

    var ringerInfo by remember {
        mutableStateOf(QuickSettingsManager.getRingerInfo(context))
    }

    var mobileSignalLevel by remember { mutableIntStateOf(3) }
    var wifiSignalLevel by remember { mutableIntStateOf(3) }
    var isWifiConnected by remember { mutableStateOf(false) }
    var batteryInfo by remember { mutableStateOf(getBatteryInfo(context)) }
    var isSuperFastCharging by remember { mutableStateOf(com.khaled.frais.utils.HSuperFastChargingManager.isEnabled(context)) }
    var btCategory by remember { mutableStateOf(com.khaled.frais.utils.BluetoothDeviceCategory.DISCONNECTED) }

    fun updateStates() {
        isWifiConnected = runCatching {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            val caps = cm?.getNetworkCapabilities(cm?.activeNetwork)
            caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        }.getOrDefault(false)
        statesMap = statesMap.keys.associateWith { QuickSettingsManager.isSettingActive(context, it) }
        ringerInfo = QuickSettingsManager.getRingerInfo(context)
        mobileSignalLevel = getCellularSignalLevel(context)
        wifiSignalLevel = getWifiSignalLevel(context)
        batteryInfo = getBatteryInfo(context)
        isSuperFastCharging = com.khaled.frais.utils.HSuperFastChargingManager.isEnabled(context)
    }

    LaunchedEffect(statesMap[QuickSettingType.BLUETOOTH]) {
        val isBtActive = statesMap[QuickSettingType.BLUETOOTH] == true
        if (isBtActive) {
            btCategory = com.khaled.frais.utils.HBluetoothDetector.getConnectedDeviceCategoryAsync(context)
        } else {
            btCategory = com.khaled.frais.utils.BluetoothDeviceCategory.DISABLED
        }
    }


    LaunchedEffect(Unit) {
        while (isActive) {
            mobileSignalLevel = getCellularSignalLevel(context)
            wifiSignalLevel = getWifiSignalLevel(context)
            if (statesMap[QuickSettingType.BLUETOOTH] == true) {
                btCategory = com.khaled.frais.utils.HBluetoothDetector.getConnectedDeviceCategoryAsync(context)
            }
            delay(3000)
        }
    }

    DisposableEffect(context, lifecycleOwner) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                updateStates()
            }
        }
        val filter = IntentFilter().apply {
            addAction(WifiManager.WIFI_STATE_CHANGED_ACTION)
            addAction(WifiManager.NETWORK_STATE_CHANGED_ACTION)
            addAction("android.net.wifi.WIFI_AP_STATE_CHANGED")
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
            addAction(BluetoothAdapter.ACTION_CONNECTION_STATE_CHANGED)
            addAction(android.bluetooth.BluetoothDevice.ACTION_ACL_CONNECTED)
            addAction(android.bluetooth.BluetoothDevice.ACTION_ACL_DISCONNECTED)
            addAction("android.bluetooth.headset.profile.action.CONNECTION_STATE_CHANGED")
            addAction("android.bluetooth.a2dp.profile.action.CONNECTION_STATE_CHANGED")
            addAction(LocationManager.PROVIDERS_CHANGED_ACTION)
            addAction(AudioManager.RINGER_MODE_CHANGED_ACTION)
            addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
            @Suppress("DEPRECATION")
            addAction(LocationManager.MODE_CHANGED_ACTION)
            addAction(Intent.ACTION_BATTERY_CHANGED)
        }
        runCatching { context.registerReceiver(receiver, filter) }

        val contentObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                updateStates()
            }
        }

        runCatching {
            val cr = context.contentResolver
            cr.registerContentObserver(Settings.Global.getUriFor(Settings.Global.WIFI_ON), false, contentObserver)
            cr.registerContentObserver(Settings.Global.getUriFor("wifi_on"), false, contentObserver)
            cr.registerContentObserver(Settings.Global.getUriFor(Settings.Global.BLUETOOTH_ON), false, contentObserver)
            cr.registerContentObserver(Settings.Secure.getUriFor(Settings.Secure.LOCATION_MODE), false, contentObserver)
            cr.registerContentObserver(Settings.Secure.getUriFor("night_display_activated"), false, contentObserver)
            cr.registerContentObserver(Settings.System.getUriFor("blue_light_filter"), false, contentObserver)
            cr.registerContentObserver(Settings.Secure.getUriFor("blue_light_filter"), false, contentObserver)
            cr.registerContentObserver(Settings.Secure.getUriFor("mipo_eye_comfort_shield"), false, contentObserver)
            cr.registerContentObserver(Settings.System.getUriFor("screen_paper_mode_enabled"), false, contentObserver)
            cr.registerContentObserver(Settings.System.getUriFor("eye_protection_mode"), false, contentObserver)
            cr.registerContentObserver(Settings.Global.getUriFor("low_power"), false, contentObserver)
        }

        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                updateStates()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
            runCatching { context.contentResolver.unregisterContentObserver(contentObserver) }
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    @Composable
    fun RenderButton(type: QuickSettingType) {
        val isActive = if (type == QuickSettingType.RINGER_MODE) ringerInfo.isActive else (statesMap[type] ?: false)

        when (type) {
            QuickSettingType.RINGER_MODE -> {
                QuickSettingButton(
                    title = ringerInfo.title,
                    icon = ringerInfo.icon,
                    isActive = ringerInfo.isActive,
                    onClick = {
                        FraisData.incrementQuickSettingClicks(type.name)
                        QuickSettingsManager.cycleRingerMode(context)
                        updateStates()
                    },
            showNotConnectedBadge = statesMap[QuickSettingType.WIFI] == true && !isWifiConnected
                )
            }
            QuickSettingType.MOBILE_DATA -> {
                QuickSettingButton(
                    title = type.title,
                    isActive = isActive,
                    onClick = {
                        FraisData.incrementQuickSettingClicks(type.name)
                        val targetActive = !isActive
                        statesMap = statesMap.toMutableMap().apply { put(type, targetActive) }
                        coroutineScope.launch {
                            QuickSettingsManager.toggleSetting(context, type, isActive)
                            delay(300)
                            updateStates()
                        }
                    },
                    customIcon = {
                        CircularDualSimSignalIndicator(size = 36.dp, showText = false)
                    },
            showNotConnectedBadge = statesMap[QuickSettingType.WIFI] == true && !isWifiConnected
                )
            }
            QuickSettingType.WIFI -> {
                QuickSettingButton(
                    title = type.title,
                    isActive = isActive,
                    onClick = {
                        FraisData.incrementQuickSettingClicks(type.name)
                        val targetActive = !isActive
                        statesMap = statesMap.toMutableMap().apply { put(type, targetActive) }
                        coroutineScope.launch {
                            QuickSettingsManager.toggleSetting(context, type, isActive)
                            delay(300)
                            updateStates()
                        }
                    },
                    customIcon = {
                        val tint = if (isActive) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                        IosWifiIcon(signalLevel = wifiSignalLevel, isActive = isActive, tint = tint, modifier = Modifier.size(36.dp))
                    },
            showNotConnectedBadge = statesMap[QuickSettingType.WIFI] == true && !isWifiConnected
                )
            }
            QuickSettingType.BATTERY_SAVER -> {
                QuickSettingButton(
                    title = type.title,
                    isActive = isActive,
                    onClick = {
                        FraisData.incrementQuickSettingClicks(type.name)
                        val targetActive = !isActive
                        statesMap = statesMap.toMutableMap().apply { put(type, targetActive) }
                        coroutineScope.launch {
                            QuickSettingsManager.toggleSetting(context, type, isActive)
                            delay(300)
                            updateStates()
                        }
                    },
                    onLongClick = {
                        if (com.khaled.frais.utils.HSuperFastChargingManager.isSupported(context)) {
                            val currentVal = com.khaled.frais.utils.HSuperFastChargingManager.isEnabled(context)
                            val newVal = !currentVal
                            val success = com.khaled.frais.utils.HSuperFastChargingManager.setEnabled(context, newVal)
                            if (success) {
                                com.khaled.frais.utils.HUI.showToast(if (newVal) "SUPER FAST CHARGING ENABLED" else "SUPER FAST CHARGING DISABLED")
                                updateStates()
                            } else {
                                com.khaled.frais.utils.HUI.showToast("PERMISSION REQUIRED TO TOGGLE CHARGING SPEED")
                            }
                        } else {
                            com.khaled.frais.utils.HUI.showToast("SUPER FAST CHARGING NOT SUPPORTED ON THIS DEVICE")
                        }
                    },
                    customIcon = {
                        CircularBatteryIndicator(
                            batteryLevel = batteryInfo.first,
                            isCharging = batteryInfo.second,
                            isSuperFastCharging = isSuperFastCharging,
                            size = 36.dp,
                            showText = false,
                isBatterySaverOn = statesMap[QuickSettingType.BATTERY_SAVER] == true
                        )
                    },
            showNotConnectedBadge = statesMap[QuickSettingType.WIFI] == true && !isWifiConnected
                )
            }
            QuickSettingType.BLUETOOTH -> {
                val icon = if (isActive) btCategory.icon else type.inactiveIcon
                QuickSettingButton(
                    title = type.title,
                    icon = icon,
                    isActive = isActive,
                    onClick = {
                        FraisData.incrementQuickSettingClicks(type.name)
                        val targetActive = !isActive
                        statesMap = statesMap.toMutableMap().apply { put(type, targetActive) }
                        coroutineScope.launch {
                            QuickSettingsManager.toggleSetting(context, type, isActive)
                            delay(300)
                            updateStates()
                        }
                    },
            showNotConnectedBadge = statesMap[QuickSettingType.WIFI] == true && !isWifiConnected
                )
            }
            else -> {
                val icon = if (isActive) type.activeIcon else type.inactiveIcon
                QuickSettingButton(
                    title = type.title,
                    icon = icon,
                    isActive = isActive,
                    onClick = {
                        FraisData.incrementQuickSettingClicks(type.name)
                        val targetActive = !isActive
                        statesMap = statesMap.toMutableMap().apply { put(type, targetActive) }
                        coroutineScope.launch {
                            QuickSettingsManager.toggleSetting(context, type, isActive)
                            delay(300)
                            updateStates()
                        }
                    },
            showNotConnectedBadge = statesMap[QuickSettingType.WIFI] == true && !isWifiConnected
                )
            }
        }
    }

    val scrollState = rememberScrollState()

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Box(
            modifier = modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            Row(
                modifier = Modifier
                    .horizontalScroll(scrollState)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                fixedTypes.forEach { type ->
                    RenderButton(type)
                }
            }
        }
    }
}



@Composable
fun IosWifiIcon(
    signalLevel: Int,
    isActive: Boolean,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(36.dp)) {
        val effectiveLevel = if (isActive) signalLevel.coerceIn(0, 4) else 0

        val radius = this.size.minDimension / 2f - 1.5.dp.toPx()
        val center = Offset(size.width / 2f, size.height / 2f)
        val diameter = radius * 2f
        val topLeft = Offset(center.x - radius, center.y - radius)

        val circlePath = Path().apply {
            addOval(
                androidx.compose.ui.geometry.Rect(
                    left = topLeft.x,
                    top = topLeft.y,
                    right = topLeft.x + diameter,
                    bottom = topLeft.y + diameter
                )
            )
        }

        val signalColors = listOf(
            Color(0xFF2196F3),
            Color(0xFF00B8D4),
            Color(0xFF00C8DC),
            Color(0xFF00D5E8)
        )

        // Subtle background matching the mobile data indicator.
        drawCircle(
            color = Color.White.copy(alpha = 0.10f),
            radius = radius,
            center = center
        )

        // Four colored horizontal signal levels.
        clipPath(circlePath) {
            val bandHeight = diameter / 4f
            val gap = 0.55.dp.toPx()

            for (level in 0 until effectiveLevel) {
                val bandTop = center.y + radius - (level + 1) * bandHeight

                drawRect(
                    color = signalColors[level],
                    topLeft = Offset(
                        center.x - radius,
                        bandTop + gap / 2f
                    ),
                    size = Size(
                        diameter,
                        bandHeight - gap
                    )
                )
            }
        }

        // Permanent white circular outline.
        drawCircle(
            color = Color.White,
            radius = radius,
            center = center,
            style = Stroke(width = 1.35.dp.toPx())
        )
    }
}
private fun getCellularSignalLevel(context: Context): Int {
    return runCatching {
        val telephonyManager = context.getSystemService<TelephonyManager>() ?: return 3
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signalStrength = telephonyManager.signalStrength
            if (signalStrength != null) {
                val level = signalStrength.level
                if (level in 0..4) return level
            }
        }
        3
    }.getOrDefault(3)
}

private fun getWifiSignalLevel(context: Context): Int {
    return runCatching {
        var rssi = -100

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val cm = context.getSystemService<ConnectivityManager>()
            val activeNetwork = cm?.activeNetwork
            val caps = activeNetwork?.let { cm.getNetworkCapabilities(it) }
            if (caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true) {
                val signal = caps.signalStrength
                if (signal != 0 && signal != -127 && signal != -100) {
                    rssi = signal
                }
            }
        }

        if (rssi == -100) {
            val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            @Suppress("DEPRECATION")
            val info = wifiManager?.connectionInfo
            @Suppress("DEPRECATION")
            val infoRssi = info?.rssi ?: -100
            if (infoRssi != -100 && infoRssi != -127) {
                rssi = infoRssi
            }
        }

        if (rssi == -100) {
            val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            return 0
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            val level = wifiManager?.calculateSignalLevel(rssi) ?: 0
            if (level in 0..4) return level
        }

        when {
            rssi >= -55 -> 4
            rssi >= -68 -> 3
            rssi >= -78 -> 2
            rssi >= -88 -> 1
            else -> 0
        }
    }.getOrDefault(0)
}

private fun getBatteryInfo(context: Context): Pair<Int, Boolean> {
    val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    val level = intent?.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1) ?: -1
    val scale = intent?.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, -1) ?: -1
    val pct = if (level >= 0 && scale > 0) (level * 100) / scale else 100
    val status = intent?.getIntExtra(android.os.BatteryManager.EXTRA_STATUS, -1) ?: -1
    val isCharging = status == android.os.BatteryManager.BATTERY_STATUS_CHARGING || status == android.os.BatteryManager.BATTERY_STATUS_FULL
    return pct to isCharging
}
