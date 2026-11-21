package com.khaled.frais.features.faces.battery

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

enum class BatteryTab(val title: String) {
    OVERVIEW("Overview"),
    USAGE("Usage"),
    HISTORY("History"),
    HEALTH("Health")
}

@Composable
fun BatteryFaceWidget(
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableStateOf(BatteryTab.OVERVIEW) }
    val context = LocalContext.current

    var batteryLevel by remember { mutableIntStateOf(100) }
    var isCharging by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf("Not Charging") }
    var tempC by remember { mutableFloatStateOf(25f) }
    var voltageV by remember { mutableFloatStateOf(4.0f) }
    var currentNowMa by remember { mutableIntStateOf(0) }
    var healthText by remember { mutableStateOf("Good") }
    var technology by remember { mutableStateOf("Li-ion") }
    var timeRemainingStr by remember { mutableStateOf("Calculated from usage") }

    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                intent?.let {
                    val level = it.getIntExtra(BatteryManager.EXTRA_LEVEL, 100)
                    val scale = it.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
                    batteryLevel = if (scale > 0) (level * 100) / scale else level

                    val status = it.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                    isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
                    statusText = when (status) {
                        BatteryManager.BATTERY_STATUS_CHARGING -> "Charging"
                        BatteryManager.BATTERY_STATUS_FULL -> "Full"
                        BatteryManager.BATTERY_STATUS_DISCHARGING -> "Discharging"
                        else -> "Not Charging"
                    }

                    val tempRaw = it.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 250)
                    tempC = tempRaw / 10f

                    val voltRaw = it.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 4000)
                    voltageV = voltRaw / 1000f

                    val health = it.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_GOOD)
                    healthText = when (health) {
                        BatteryManager.BATTERY_HEALTH_GOOD -> "Good"
                        BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Overheat"
                        BatteryManager.BATTERY_HEALTH_DEAD -> "Dead"
                        BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Over Voltage"
                        else -> "Normal"
                    }

                    technology = it.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY) ?: "Li-ion"

                    val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
                    currentNowMa = runCatching { (bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW) ?: 0) / 1000 }.getOrDefault(0)

                    BatteryFaceRepository.recordHistoryPoint(context, batteryLevel, isCharging)
                }
            }
        }
        val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        val initial = context.registerReceiver(receiver, filter)
        initial?.let { receiver.onReceive(context, it) }

        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        ScrollableTabRow(
            selectedTabIndex = selectedTab.ordinal,
            edgePadding = 0.dp,
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.primary
        ) {
            BatteryTab.entries.forEach { tab ->
                Tab(
                    selected = selectedTab == tab,
                    onClick = { selectedTab = tab },
                    text = {
                        Text(
                            text = tab.title,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                )
            }
        }

        when (selectedTab) {
            BatteryTab.OVERVIEW -> BatteryFaceOverviewSection(
                batteryLevel = batteryLevel,
                isCharging = isCharging,
                statusText = statusText,
                tempC = tempC,
                voltageV = voltageV,
                currentNowMa = currentNowMa,
                timeRemainingStr = timeRemainingStr
            )
            BatteryTab.USAGE -> BatteryFaceUsageSection()
            BatteryTab.HISTORY -> BatteryFaceHistorySection()
            BatteryTab.HEALTH -> BatteryFaceHealthSection(
                healthText = healthText,
                technology = technology,
                healthPct = 95
            )
        }
    }
}
