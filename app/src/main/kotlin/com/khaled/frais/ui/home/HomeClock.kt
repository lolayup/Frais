package com.khaled.frais.ui.home

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khaled.frais.app.FraisData
import kotlinx.coroutines.delay
import me.zhanghai.compose.preference.rememberPreferenceState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeClock(
    modifier: Modifier = Modifier
) {
    var currentTime by remember {
        mutableLongStateOf(System.currentTimeMillis())
    }

    var showSettings by remember {
        mutableStateOf(false)
    }

    var clock12Hour by rememberPreferenceState(
        FraisData.CLOCK_12_HOUR,
        false
    )

    LaunchedEffect(Unit) {
        while (true) {
            val now = System.currentTimeMillis()
            currentTime = now
            val delayMillis = 60_000L - (now % 60_000L)
            delay(delayMillis)
        }
    }

    val time = remember(currentTime, clock12Hour) {
        val pattern = if (clock12Hour) "hh:mm a" else "HH:mm"
        SimpleDateFormat(pattern, Locale.getDefault()).format(Date(currentTime))
    }

    val date = remember(currentTime) {
        SimpleDateFormat("EEEE, d MMMM", Locale.getDefault())
            .format(Date(currentTime))
    }

    Column(
        modifier = modifier.combinedClickable(
            onClick = {},
            onLongClick = { showSettings = true }
        ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = date.uppercase(Locale.getDefault()),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 1.5.sp,
            textAlign = TextAlign.Center
        )

        Text(
            text = time,
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 64.sp,
            fontWeight = FontWeight.Light,
            letterSpacing = (-2).sp,
            lineHeight = 68.sp,
            textAlign = TextAlign.Center
        )
    }

    if (showSettings) {
        AlertDialog(
            onDismissRequest = { showSettings = false },
            title = {
                Text("CLOCK SETTINGS")
            },
            text = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "12 HOUR FORMAT",
                        style = MaterialTheme.typography.bodyMedium
                    )

                    Switch(
                        checked = clock12Hour,
                        onCheckedChange = { clock12Hour = it }
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { showSettings = false }
                ) {
                    Text("DONE")
                }
            }
        )
    }
}
