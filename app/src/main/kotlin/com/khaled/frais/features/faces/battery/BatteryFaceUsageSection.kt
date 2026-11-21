package com.khaled.frais.features.faces.battery

import android.content.pm.ApplicationInfo
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khaled.frais.ui.components.AppIcon
import com.khaled.frais.utils.HShizuku
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

data class AppBatteryMah(
    val packageName: String,
    val appName: String,
    val appInfo: ApplicationInfo?,
    val mah: Float
)

@Composable
fun BatteryFaceUsageSection(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var topApps by remember { mutableStateOf<List<AppBatteryMah>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            val hasShizuku = com.khaled.frais.utils.ShizukuHelper.isShizukuGranted()
            if (!hasShizuku) {
                withContext(Dispatchers.Main) {
                    errorMessage = "Shizuku permission required to retrieve per-app battery consumption (mAh)."
                    isLoading = false
                }
                return@withContext
            }

            val (exitCode, output) = HShizuku.execute("dumpsys batterystats")
            if (exitCode != 0 || output.isNullOrBlank()) {
                withContext(Dispatchers.Main) {
                    errorMessage = "Battery statistics unavailable from system."
                    isLoading = false
                }
                return@withContext
            }

            val pm = context.packageManager
            val installedPackages = runCatching { pm.getInstalledApplications(0) }.getOrDefault(emptyList())
            val pkgToMah = mutableMapOf<String, Float>()

            val lines = output.lines()
            var currentPkg: String? = null
            for (line in lines) {
                val lower = line.lowercase()
                for (app in installedPackages) {
                    if (lower.contains(app.packageName.lowercase())) {
                        currentPkg = app.packageName
                        break
                    }
                }
                if (currentPkg != null && (lower.contains("mah") || lower.contains("power"))) {
                    val regex = Regex("([0-9]+\\.[0-9]+|[0-9]+)\\s*mah", RegexOption.IGNORE_CASE)
                    val match = regex.find(line)
                    if (match != null) {
                        val mah = match.groupValues[1].toFloatOrNull() ?: 0f
                        if (mah > 0f) {
                            pkgToMah[currentPkg] = (pkgToMah[currentPkg] ?: 0f) + mah
                        }
                    }
                }
            }

            val resultList = pkgToMah.entries
                .sortedByDescending { it.value }
                .take(5)
                .map { entry ->
                    val appInfo = runCatching { pm.getApplicationInfo(entry.key, 0) }.getOrNull()
                    val name = if (appInfo != null) pm.getApplicationLabel(appInfo).toString() else entry.key.substringAfterLast('.')
                    AppBatteryMah(entry.key, name, appInfo, entry.value)
                }

            withContext(Dispatchers.Main) {
                topApps = resultList
                isLoading = false
            }
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)),
            color = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "TOP 5 BATTERY-CONSUMING APPS (mAh)",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )

                when {
                    isLoading -> {
                        Box(
                            modifier = Modifier.fillMaxWidth().height(80.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp))
                        }
                    }
                    errorMessage != null -> {
                        Text(
                            text = errorMessage ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    topApps.isEmpty() -> {
                        Text(
                            text = "No per-app battery consumption data found in system BatteryStats. (Shizuku permission required)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    else -> {
                        topApps.forEach { app ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    AppIcon(
                                        info = app.appInfo,
                                        modifier = Modifier.size(36.dp)
                                    )
                                    Column {
                                        Text(
                                            text = app.appName,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = String.format(Locale.US, "Estimated consumption: %.1f mAh", app.mah),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
