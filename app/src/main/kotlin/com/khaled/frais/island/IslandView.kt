package com.khaled.frais.island

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.os.BatteryManager
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.khaled.frais.features.faces.CircularBatteryIndicator
import com.khaled.frais.island.model.IslandSettings
import com.khaled.frais.island.service.DownloadDetector
import com.khaled.frais.island.service.DownloadStatus
import kotlinx.coroutines.delay

@Composable
fun IslandOverlayRoot(
    settings: IslandSettings,
    onBoundsChange: (widthPx: Int, heightPx: Int) -> Unit = { _, _ -> },
    onCompactRectsChange: (rects: List<android.graphics.Rect>) -> Unit = {}
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    var isStatusBarExpanded by remember { mutableStateOf(false) }

    if (!settings.isEnabled) return
    if (isLandscape && !isStatusBarExpanded) return

    var batteryLevel by remember { mutableIntStateOf(50) }
    var isChargingNow by remember { mutableStateOf(false) }
    var downloadStatus by remember { mutableStateOf(DownloadStatus(false, null)) }

    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                intent?.let {
                    val level = it.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                    val scale = it.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
                    if (level >= 0 && scale > 0) {
                        batteryLevel = ((level.toFloat() / scale.toFloat()) * 100).toInt().coerceIn(0, 100)
                    }
                    val batteryStatus = it.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                    isChargingNow = batteryStatus == BatteryManager.BATTERY_STATUS_CHARGING || batteryStatus == BatteryManager.BATTERY_STATUS_FULL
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

    LaunchedEffect(Unit) {
        while (true) {
            downloadStatus = DownloadDetector.getActiveDownloadStatus(context)
            delay(1500)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 2.dp)
            .offset(x = settings.batteryRingOffsetX.dp, y = settings.batteryRingOffsetY.dp)
            .clickable {
                IslandActions.toggleBatterySaver(context)
            },
        contentAlignment = Alignment.TopCenter
    ) {
        CircularBatteryIndicator(
            batteryLevel = batteryLevel,
            isCharging = isChargingNow,
            size = settings.batteryRingSizeDp.dp,
            showText = false,
            downloadProgress = if (downloadStatus.hasActiveDownloads) downloadStatus.progress else null
        )
    }
}
