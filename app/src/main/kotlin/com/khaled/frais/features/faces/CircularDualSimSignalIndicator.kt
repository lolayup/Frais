package com.khaled.frais.features.faces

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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khaled.frais.services.SimInfo
import com.khaled.frais.services.SimManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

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
    var isDataEnabled by remember { mutableStateOf(false) }

    @SuppressLint("MissingPermission", "NewApi")
    fun updateSignalState() {
        val activeSims = SimManager.getActiveSims(context)
        sims = activeSims

        val telephonyManager =
            context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager

        activeDataSubId = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            runCatching {
                SubscriptionManager.getDefaultDataSubscriptionId()
            }.getOrDefault(-1)
        } else {
            -1
        }
        isDataEnabled = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                telephonyManager?.isDataEnabled == true
            } else {
                android.provider.Settings.Global.getInt(
                    context.contentResolver,
                    "mobile_data",
                    0
                ) != 0
            }
        }.getOrDefault(false)

        activeSims.getOrNull(0)?.let { sim1 ->
            val subTelephony =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    telephonyManager?.createForSubscriptionId(sim1.subscriptionId)
                        ?: telephonyManager
                } else {
                    telephonyManager
                }

            sim1Signal = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                runCatching {
                    subTelephony?.signalStrength?.level ?: 3
                }.getOrDefault(3).coerceIn(0, 4)
            } else {
                3
            }
        } ?: run {
            sim1Signal = 0
        }

        activeSims.getOrNull(1)?.let { sim2 ->
            val subTelephony =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    telephonyManager?.createForSubscriptionId(sim2.subscriptionId)
                        ?: telephonyManager
                } else {
                    telephonyManager
                }

            sim2Signal = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                runCatching {
                    subTelephony?.signalStrength?.level ?: 3
                }.getOrDefault(3).coerceIn(0, 4)
            } else {
                3
            }
        } ?: run {
            sim2Signal = 0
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

    val grayColor = Color(0xFF8E8E93)
    val sim1Colored = isSim1ActiveData && isDataEnabled
    val sim2Colored = isSim2ActiveData && isDataEnabled
    val sim1Color = if (sim1Colored) Color(0xFF00D5E8) else grayColor
    val sim2Color = if (sim2Colored) Color(0xFF2196F3) else grayColor
    val anyDataActive = sim1Colored || sim2Colored
    val outlineColor = if (anyDataActive) Color.White else Color.White.copy(alpha = 0.4f)

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = 1.35.dp.toPx()
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val radius = (this.size.minDimension - strokeWidth) / 2f
            val circleRect = Rect(
                center.x - radius,
                center.y - radius,
                center.x + radius,
                center.y + radius
            )

            val bandHeight = (radius * 2f) / 4f
            val bandGap = if (size < 36.dp) 0.45.dp.toPx() else 0.8.dp.toPx()

            fun drawHalfSignal(level: Int, isRight: Boolean, color: Color) {
                val halfPath = Path().apply {
                    moveTo(center.x, center.y - radius)
                    arcTo(
                        rect = circleRect,
                        startAngleDegrees = -90f,
                        sweepAngleDegrees = if (isRight) 180f else -180f,
                        forceMoveTo = false
                    )
                    close()
                }

                clipPath(halfPath) {
                    for (band in 0 until level.coerceIn(0, 4)) {
                        val top = center.y + radius - (band + 1) * bandHeight

                        drawRect(
                            color = color,
                            topLeft = Offset(
                                x = center.x - radius,
                                y = top + bandGap / 2f
                            ),
                            size = Size(
                                width = radius * 2f,
                                height = bandHeight - bandGap
                            )
                        )
                    }
                }
            }

            // SIM 2: left half.
            if (sim2 != null) {
                drawHalfSignal(
                    level = sim2Signal,
                    isRight = false,
                    color = sim2Color
                )
            }

            // SIM 1: right half.
            if (sim1 != null) {
                drawHalfSignal(
                    level = sim1Signal,
                    isRight = true,
                    color = sim1Color
                )
            }

            // Outer circular outline.
            drawCircle(
                color = outlineColor,
                radius = radius,
                center = center,
                style = Stroke(width = strokeWidth)
            )

            // Vertical divider.
            drawLine(
                color = outlineColor,
                start = Offset(center.x, center.y - radius),
                end = Offset(center.x, center.y + radius),
                strokeWidth = strokeWidth
            )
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
