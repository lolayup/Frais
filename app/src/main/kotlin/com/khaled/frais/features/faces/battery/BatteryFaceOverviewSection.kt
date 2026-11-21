
package com.khaled.frais.features.faces.battery

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.stringResource
import com.khaled.frais.R
import com.khaled.frais.features.faces.CircularBatteryIndicator
import java.text.NumberFormat
import java.util.Locale

@Composable
fun BatteryFaceOverviewSection(
    batteryLevel: Int,
    isCharging: Boolean,
    statusText: String,
    tempC: Float,
    voltageV: Float,
    currentNowMa: Int,
    timeRemainingStr: String,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val compact = maxWidth < 360.dp

        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 2.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(if (compact) 16.dp else 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.battery_status),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )

                        Text(
                            text = statusText.ifBlank {
                                stringResource(R.string.battery_unknown_status)
                            },
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )

                        Text(
                            text = if (isCharging) {
                                stringResource(
                                    R.string.battery_charging_current,
                                    formatInteger(currentNowMa.toLong().let { kotlin.math.abs(it) })
                                )
                            } else {
                                stringResource(
                                    R.string.battery_remaining,
                                    timeRemainingStr.ifBlank {
                                        stringResource(R.string.battery_calculating)
                                    }
                                )
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(Modifier.width(12.dp))

                    CircularBatteryIndicator(
                        batteryLevel = batteryLevel.coerceIn(0, 100),
                        isCharging = isCharging,
                        size = if (compact) 64.dp else 76.dp
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BatteryStatCard(
                    title = stringResource(R.string.battery_temperature),
                    value = formatSensorValue(tempC, 1, "°C"),
                    compact = compact,
                    modifier = Modifier.weight(1f)
                )

                BatteryStatCard(
                    title = stringResource(R.string.battery_voltage),
                    value = formatSensorValue(voltageV, 2, "V"),
                    compact = compact,
                    modifier = Modifier.weight(1f)
                )

                BatteryStatCard(
                    title = stringResource(
                        if (isCharging) R.string.battery_charging_current_label
                        else R.string.battery_discharging_current_label
                    ),
                    value = "${formatInteger(kotlin.math.abs(currentNowMa.toLong()))} mA",
                    compact = compact,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
fun BatteryStatCard(
    title: String,
    value: String,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = if (compact) 6.dp else 10.dp,
                    vertical = 14.dp
                ),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                fontSize = if (compact) 9.sp else 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )

            Text(
                text = value,
                style = if (compact) {
                    MaterialTheme.typography.titleSmall
                } else {
                    MaterialTheme.typography.titleMedium
                },
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}

private fun formatSensorValue(
    value: Float,
    decimals: Int,
    unit: String
): String {
    if (!value.isFinite()) return "—"

    val formatter = NumberFormat.getNumberInstance(Locale.getDefault()).apply {
        minimumFractionDigits = decimals
        maximumFractionDigits = decimals
    }

    return "${formatter.format(value)} $unit"
}

private fun formatInteger(value: Long): String {
    return NumberFormat.getIntegerInstance(Locale.getDefault()).format(value)
}
