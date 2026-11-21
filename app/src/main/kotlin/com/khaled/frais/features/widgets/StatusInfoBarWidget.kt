package com.khaled.frais.features.widgets

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.getSystemService
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import com.khaled.frais.app.FraisData
import com.khaled.frais.utils.BluetoothBatteryInfo
import com.khaled.frais.utils.HBluetoothDetector

@Composable
fun StatusInfoBarWidget(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var batteryLevel by remember { mutableIntStateOf(100) }
    var isCharging by remember { mutableStateOf(false) }
    var connectedBtInfo by remember { mutableStateOf<BluetoothBatteryInfo?>(null) }
    var dayProgressPct by remember { mutableIntStateOf(0) }
    var currentTimeStr by remember { mutableStateOf("") }
    var dayAbbrevStr by remember { mutableStateOf("") }

    val dayPeriod = remember(currentTimeStr) { getDayPeriod() }
    val dayProgressColor = dayPeriod.color
    val isSleeping = dayPeriod.isSleeping

    // Immediate Broadcast Receiver for Battery & Charger status
    DisposableEffect(context) {
        val (initialLevel, initialCharging) = getBatteryInfo(context)
        batteryLevel = initialLevel
        isCharging = initialCharging

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                val (level, charging) = getBatteryInfo(context)
                batteryLevel = level
                isCharging = charging
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
        }
        runCatching { context.registerReceiver(receiver, filter) }
        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    // Periodic updater for Connected Bluetooth Device battery, Day progress, & Clock time
    LaunchedEffect(Unit) {
        var loopCount = 0
        while (isActive) {
            // Query BT battery every 15s in IO thread to eliminate CPU/IPC battery drain and UI freeze
            if (loopCount % 15 == 0) {
                val bt = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    HBluetoothDetector.getConnectedDeviceBattery(context)
                }
                connectedBtInfo = bt
            }
            dayProgressPct = getDayProgressPercentage()
            currentTimeStr = getCurrentClockTime()
            dayAbbrevStr = getCurrentDayAbbreviation()
            loopCount++
            delay(1000)
        }
    }

    val chargingEstimateMs = remember(batteryLevel, isCharging) {
        com.khaled.frais.utils.HChargingEstimator.getChargingEstimateMs(context, batteryLevel, isCharging)
    }
    val fullChargeTimeStr = remember(chargingEstimateMs) {
        chargingEstimateMs?.let {
            com.khaled.frais.utils.HChargingEstimator.getFullChargeClockTime(it, FraisData.clock12Hour)
        }
    }
    val projectedClockProgress = remember(chargingEstimateMs) {
        chargingEstimateMs?.let {
            com.khaled.frais.utils.HChargingEstimator.getProjectedClockProgress(it)
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy((-2).dp) // Snap bars tightly together
        ) {
            // 1. Phone Battery Bar (Shown ONLY when the device is being charged)
            if (isCharging) {
                UnifiedStatusProgressBar(
                    level = batteryLevel,
                    pillText = "$batteryLevel%",
                    sideLabelText = fullChargeTimeStr?.let { "FULL $it" },
                    isCharging = isCharging,
                    projectedProgress = projectedClockProgress,
                    modifier = Modifier.fillMaxWidth(),
                    barHeight = 36.dp
                )
            }

            // 2. Bluetooth Battery Bar(s) (Shown if Bluetooth device has battery info)
            val btInfo = connectedBtInfo
            if (btInfo != null) {
                if (btInfo.isEarbudsWithCase) {
                    // Bar 1: Earbuds
                    val budsLabel = when {
                        btInfo.leftBudBattery != null && btInfo.rightBudBattery != null ->
                            "L ${btInfo.leftBudBattery}% R ${btInfo.rightBudBattery}%"
                        btInfo.leftBudBattery != null ->
                            "L ${btInfo.leftBudBattery}%"
                        btInfo.rightBudBattery != null ->
                            "R ${btInfo.rightBudBattery}%"
                        else ->
                            btInfo.deviceName
                    }

                    UnifiedStatusProgressBar(
                        level = btInfo.earbudsLevel,
                        pillText = "${btInfo.earbudsLevel}%",
                        sideLabelText = budsLabel,
                        isCharging = false,
                        customColor = Color(0xFF00E5FF),
                        modifier = Modifier.fillMaxWidth(),
                        barHeight = 36.dp
                    )

                    // Bar 2: Case
                    val caseLevel = btInfo.caseBattery ?: btInfo.earbudsLevel
                    UnifiedStatusProgressBar(
                        level = caseLevel,
                        pillText = "$caseLevel%",
                        sideLabelText = "${btInfo.deviceName} CASE",
                        isCharging = false,
                        customColor = Color(0xFF00E5FF).copy(alpha = 0.85f),
                        modifier = Modifier.fillMaxWidth(),
                        barHeight = 36.dp
                    )
                } else {
                    // Single Bluetooth device bar
                    UnifiedStatusProgressBar(
                        level = btInfo.mainBattery,
                        pillText = "${btInfo.mainBattery}%",
                        sideLabelText = btInfo.deviceName,
                        isCharging = false,
                        customColor = Color(0xFF00E5FF),
                        modifier = Modifier.fillMaxWidth(),
                        barHeight = 36.dp
                    )
                }
            }

            // 3. Day Completion Bar (Progressive day fill based on time of day)
            UnifiedStatusProgressBar(
                level = dayProgressPct,
                pillText = "$dayProgressPct%",
                sideLabelText = dayAbbrevStr.ifEmpty { "WED" },
                isCharging = false,
                customColor = dayProgressColor,
                showSleepIcon = isSleeping,
                modifier = Modifier.fillMaxWidth(),
                barHeight = 36.dp
            )
        }
    }
}

@Composable
fun UnifiedStatusProgressBar(
    level: Int,
    pillText: String,
    modifier: Modifier = Modifier,
    sideLabelText: String? = null,
    isCharging: Boolean = false,
    projectedProgress: Float? = null,
    barHeight: Dp = 36.dp,
    customColor: Color? = null,
    showSleepIcon: Boolean = false
) {
    val statusColor = customColor ?: rememberBatteryStatusColor(level = level, isCharging = isCharging)

    val animatedProgress by animateFloatAsState(
        targetValue = (level / 100f).coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 500, easing = FastOutSlowInEasing),
        label = "ProgressBarProgress"
    )

    val (leftText, rightText) = remember(pillText, sideLabelText) {
        if (sideLabelText.isNullOrBlank()) {
            pillText to ""
        } else {
            val isSideLabelCategory = sideLabelText == "DAY" || sideLabelText == "WEEK" ||
                    sideLabelText.endsWith("CASE") || (!sideLabelText.contains("%") && !sideLabelText.startsWith("FULL") && !sideLabelText.contains(":"))
            if (isSideLabelCategory) {
                sideLabelText to pillText
            } else if (sideLabelText.contains(":") && pillText.endsWith("%")) {
                "DAY $pillText" to sideLabelText
            } else {
                pillText to sideLabelText
            }
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(barHeight)
            .semantics {
                contentDescription = "${sideLabelText ?: "Progress"}, level $level percent"
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (leftText.isNotEmpty()) {
            Text(
                text = leftText,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = statusColor,
                fontSize = 11.sp,
                maxLines = 1
            )
        }

        Canvas(
            modifier = Modifier
                .weight(1f)
                .height(barHeight)
        ) {
            val width = size.width
            val height = size.height
            val cy = height / 2f

            val segmentCount = 10
            val segmentHeight = 2.5.dp.toPx()
            val segmentGap = 3.dp.toPx()
            val segCornerRadius = CornerRadius(segmentHeight / 2f, segmentHeight / 2f)

            if (width > 0f) {
                val totalGapsWidth = (segmentCount - 1) * segmentGap
                val availableWidth = (width - totalGapsWidth).coerceAtLeast(0f)
                val singleSegmentWidth = availableWidth / segmentCount
                val segTop = cy - segmentHeight / 2f

                val progress = animatedProgress.coerceIn(0f, 1f)
                val projProgress = if (isCharging && projectedProgress != null && projectedProgress > animatedProgress) {
                    projectedProgress.coerceIn(0f, 1f)
                } else null

                for (i in 0 until segmentCount) {
                    val segLeft = i * (singleSegmentWidth + segmentGap)

                    // 1. Unfilled Segment Background (Subtle dark gray)
                    drawRoundRect(
                        color = Color(0xFF333333),
                        topLeft = Offset(segLeft, segTop),
                        size = Size(singleSegmentWidth, segmentHeight),
                        cornerRadius = segCornerRadius
                    )

                    val startFrac = i.toFloat() / segmentCount
                    val endFrac = (i + 1).toFloat() / segmentCount

                    val activeSegFrac = ((progress - startFrac) / (endFrac - startFrac)).coerceIn(0f, 1f)

                    // 2. Active Progress Fill (Monochrome bright white)
                    if (activeSegFrac > 0f) {
                        val activeWidth = singleSegmentWidth * activeSegFrac
                        val fillColor = if (activeSegFrac >= 1.0f) Color.White else Color.White.copy(alpha = 0.9f)
                        drawRoundRect(
                            color = fillColor,
                            topLeft = Offset(segLeft, segTop),
                            size = Size(activeWidth, segmentHeight),
                            cornerRadius = segCornerRadius
                        )
                    }

                    // 3. Projected Progress Fill (Muted gray/white)
                    if (projProgress != null && projProgress > progress) {
                        val projSegFrac = ((projProgress - startFrac) / (endFrac - startFrac)).coerceIn(0f, 1f)
                        if (projSegFrac > activeSegFrac) {
                            val projLeft = segLeft + singleSegmentWidth * activeSegFrac
                            val projWidth = singleSegmentWidth * (projSegFrac - activeSegFrac)
                            drawRoundRect(
                                color = Color.White.copy(alpha = 0.45f),
                                topLeft = Offset(projLeft, segTop),
                                size = Size(projWidth, segmentHeight),
                                cornerRadius = segCornerRadius
                            )
                        }
                    }
                }
            }
        }

        if (rightText.isNotEmpty() || showSleepIcon) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (rightText.isNotEmpty()) {
                    Text(
                        text = rightText,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = statusColor,
                        fontSize = 11.sp,
                        maxLines = 1
                    )
                }
                if (showSleepIcon) {
                    Icon(
                        imageVector = Icons.Default.Bedtime,
                        contentDescription = null,
                        tint = statusColor,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun rememberBatteryStatusColor(level: Int, isCharging: Boolean): Color {
    val targetColor = when {
        isCharging -> Color(0xFF4CAF50)
        level <= 20 -> Color(0xFFE30613)
        level <= 50 -> Color(0xFFFF9800)
        else -> MaterialTheme.colorScheme.primary
    }
    return animateColorAsState(targetValue = targetColor, label = "BatteryStatusColor").value
}

private data class DayPeriodInfo(val color: Color, val isSleeping: Boolean)

private fun getDayPeriod(): DayPeriodInfo {
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    return when (hour) {
        in 6..11 -> DayPeriodInfo(Color(0xFFFFB74D), false)  // Morning: Gentle Orange
        in 12..17 -> DayPeriodInfo(Color(0xFF29B6F6), false) // Afternoon: Sky Blue
        in 18..21 -> DayPeriodInfo(Color(0xFFAB47BC), false) // Evening: Dusk Purple
        else -> DayPeriodInfo(Color(0xFF7E57C2), true)       // Night (22..5): Sleep Violet
    }
}

private fun getDayProgressPercentage(): Int {
    val cal = Calendar.getInstance()
    val currentMinutes = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    val totalMinutes = 24 * 60
    return ((currentMinutes.toFloat() / totalMinutes) * 100).toInt().coerceIn(0, 100)
}

private fun getCurrentDayAbbreviation(): String {
    return SimpleDateFormat("EEE", Locale.getDefault()).format(Calendar.getInstance().time).uppercase()
}

private fun getCurrentClockTime(): String {
    val cal = Calendar.getInstance()
    return if (FraisData.clock12Hour) {
        var hours = cal.get(Calendar.HOUR)
        if (hours == 0) hours = 12
        val minutes = cal.get(Calendar.MINUTE)
        val amPm = if (cal.get(Calendar.AM_PM) == Calendar.AM) "AM" else "PM"
        String.format(Locale.US, "%d:%02d %s", hours, minutes, amPm)
    } else {
        val hours = cal.get(Calendar.HOUR_OF_DAY)
        val minutes = cal.get(Calendar.MINUTE)
        String.format(Locale.US, "%02d:%02d", hours, minutes)
    }
}

private fun getBatteryInfo(context: Context): Pair<Int, Boolean> {
    val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
    val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
    val pct = if (level >= 0 && scale > 0) (level * 100) / scale else 100
    val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
    val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
    return pct to isCharging
}
