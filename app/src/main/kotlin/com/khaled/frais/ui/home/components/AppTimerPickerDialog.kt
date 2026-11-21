package com.khaled.frais.ui.home.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khaled.frais.ui.components.NothingDialog
import com.khaled.frais.ui.theme.NothingRed

@Composable
fun AppTimerPickerDialog(
    appName: String,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit
) {
    var customInputText by remember { mutableStateOf("15") }
    var isHoursUnit by remember { mutableStateOf(false) }

    val durationValue = customInputText.toLongOrNull() ?: 0L
    val durationMs = if (isHoursUnit) durationValue * 3600_000L else durationValue * 60_000L

    NothingDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Timer,
                    contentDescription = null,
                    tint = NothingRed,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "SET TIMER FOR ${appName.uppercase()}",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Quick Presets:",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        "5m" to (5L to false),
                        "15m" to (15L to false),
                        "30m" to (30L to false),
                        "1h" to (1L to true),
                        "2h" to (2L to true)
                    ).forEach { (label, config) ->
                        val (valNum, inHours) = config
                        val isSelected = (durationValue == valNum) && (isHoursUnit == inHours)
                        Surface(
                            onClick = {
                                customInputText = valNum.toString()
                                isHoursUnit = inHours
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) NothingRed else MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) NothingRed else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.2f),
                    thickness = 1.dp
                )

                Text(
                    text = "Custom Duration:",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = customInputText,
                        onValueChange = { input ->
                            if (input.all { it.isDigit() } && input.length <= 4) {
                                customInputText = input
                            }
                        },
                        modifier = Modifier.weight(1f),
                        label = { Text("Duration") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(12.dp)
                    )

                    // Unit Selector (MINUTES vs HOURS)
                    Row(
                        modifier = Modifier.height(52.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            onClick = { isHoursUnit = false },
                            shape = RoundedCornerShape(topStart = 12.dp, bottomStart = 12.dp),
                            color = if (!isHoursUnit) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)),
                            modifier = Modifier.height(44.dp)
                        ) {
                            Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                                Text("MINS", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium, fontSize = 11.sp)
                            }
                        }
                        Surface(
                            onClick = { isHoursUnit = true },
                            shape = RoundedCornerShape(topEnd = 12.dp, bottomEnd = 12.dp),
                            color = if (isHoursUnit) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)),
                            modifier = Modifier.height(44.dp)
                        ) {
                            Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                                Text("HOURS", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium, fontSize = 11.sp)
                            }
                        }
                    }
                }

                if (durationMs > 0L) {
                    val unitStr = if (isHoursUnit) if (durationValue == 1L) "hour" else "hours" else if (durationValue == 1L) "minute" else "minutes"
                    Text(
                        text = "App will highlight in red after $durationValue $unitStr",
                        style = MaterialTheme.typography.labelSmall,
                        color = NothingRed,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (durationMs > 0L) {
                        onConfirm(durationMs)
                        onDismiss()
                    }
                },
                enabled = durationMs > 0L,
                colors = ButtonDefaults.textButtonColors(contentColor = NothingRed)
            ) {
                Text("START TIMER", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("CANCEL") }
        }
    )
}
