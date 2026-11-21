package com.khaled.frais.features.widgets

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khaled.frais.services.SimInfo
import com.khaled.frais.services.SimManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun CircularDualSimSignalIndicator(
    modifier: Modifier = Modifier,
    size: Dp = 72.dp,
    showText: Boolean = size >= 36.dp
) {
    val context = LocalContext.current
    var sims by remember { mutableStateOf<List<SimInfo>>(emptyList()) }
    var sim1Signal by remember { mutableIntStateOf(3) }
    var sim2Signal by remember { mutableIntStateOf(3) }
    var activeDataSubId by remember { mutableIntStateOf(-1) }

    @SuppressLint("MissingPermission", "NewApi")
    fun updateSignalState() {
        val activeSims = SimManager.getActiveSims(context)
        sims = activeSims

        val telephonyManager = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
        
        activeDataSubId = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            runCatching { SubscriptionManager.getDefaultDataSubscriptionId() }.getOrDefault(-1)
        } else {
            -1
        }

        activeSims.getOrNull(0)?.let { sim1 ->
            val subTelephony = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                telephonyManager?.createForSubscriptionId(sim1.subscriptionId) ?: telephonyManager
            } else {
                telephonyManager
            }
            sim1Signal = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                runCatching { subTelephony?.signalStrength?.level ?: 3 }.getOrDefault(3).coerceIn(0, 4)
            } else {
                3
            }
        }
        activeSims.getOrNull(1)?.let { sim2 ->
            val subTelephony = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                telephonyManager?.createForSubscriptionId(sim2.subscriptionId) ?: telephonyManager
            } else {
                telephonyManager
            }
            sim2Signal = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                runCatching { subTelephony?.signalStrength?.level ?: 3 }.getOrDefault(3).coerceIn(0, 4)
            } else {
                3
            }
        }
    }

    LaunchedEffect(Unit) {
        while (isActive) {
            updateSignalState()
            delay(3000)
        }
    }

    val sim1 = sims.getOrNull(0)
    val sim2 = sims.getOrNull(1)

    val isSim1ActiveData = sim1 != null && sim1.subscriptionId == activeDataSubId
    val isSim2ActiveData = sim2 != null && sim2.subscriptionId == activeDataSubId

    val primaryColor = MaterialTheme.colorScheme.primary
    val trackColor = primaryColor.copy(alpha = 0.2f)

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = if (size < 36.dp) 2.5.dp.toPx() else 6.dp.toPx()
            val diameter = size.toPx() - strokeWidth
            val topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)
            val arcSize = Size(diameter, diameter)
            val center = Offset(size.toPx() / 2f, size.toPx() / 2f)
            val radius = diameter / 2f

            // Right Half: SIM 1 (-90deg to 90deg)
            val sim1Color = if (isSim1ActiveData) Color(0xFF00E5FF) else primaryColor
            drawArc(
                color = if (sim1 != null) trackColor else Color.Gray.copy(alpha = 0.1f),
                startAngle = -90f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
            if (sim1 != null) {
                val bars = 4
                for (i in 0 until bars) {
                    val angleDeg = -90f + (i * (180f / (bars - 1).coerceAtLeast(1)))
                    val angleRad = Math.toRadians(angleDeg.toDouble())
                    val x1 = center.x + (radius - strokeWidth / 2f) * cos(angleRad).toFloat()
                    val y1 = center.y + (radius - strokeWidth / 2f) * sin(angleRad).toFloat()
                    val x2 = center.x + (radius + strokeWidth / 2f) * cos(angleRad).toFloat()
                    val y2 = center.y + (radius + strokeWidth / 2f) * sin(angleRad).toFloat()

                    val isFilled = i < sim1Signal
                    val barColor = if (isFilled) sim1Color else trackColor
                    drawLine(color = barColor, start = Offset(x1, y1), end = Offset(x2, y2), strokeWidth = 1.5.dp.toPx(), cap = StrokeCap.Round)
                }
            }

            // Left Half: SIM 2 (90deg to 270deg)
            val sim2Color = if (isSim2ActiveData) Color(0xFF00E5FF) else primaryColor
            drawArc(
                color = if (sim2 != null) trackColor else Color.Gray.copy(alpha = 0.1f),
                startAngle = 90f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
            if (sim2 != null) {
                val bars = 4
                for (i in 0 until bars) {
                    val angleDeg = 90f + (i * (180f / (bars - 1).coerceAtLeast(1)))
                    val angleRad = Math.toRadians(angleDeg.toDouble())
                    val x1 = center.x + (radius - strokeWidth / 2f) * cos(angleRad).toFloat()
                    val y1 = center.y + (radius - strokeWidth / 2f) * sin(angleRad).toFloat()
                    val x2 = center.x + (radius + strokeWidth / 2f) * cos(angleRad).toFloat()
                    val y2 = center.y + (radius + strokeWidth / 2f) * sin(angleRad).toFloat()

                    val isFilled = i < sim2Signal
                    val barColor = if (isFilled) sim2Color else trackColor
                    drawLine(color = barColor, start = Offset(x1, y1), end = Offset(x2, y2), strokeWidth = 1.5.dp.toPx(), cap = StrokeCap.Round)
                }
            }
        }

        if (showText) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "${sims.size} SIM",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
                val activeDataName = when {
                    isSim1ActiveData -> "SIM 1 DATA"
                    isSim2ActiveData -> "SIM 2 DATA"
                    else -> "NO DATA"
                }
                Text(
                    text = activeDataName,
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 8.sp,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
