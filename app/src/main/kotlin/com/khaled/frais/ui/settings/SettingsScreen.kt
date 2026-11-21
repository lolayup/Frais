package com.khaled.frais.ui.settings

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import com.khaled.frais.utils.HPackages
import com.khaled.frais.utils.HStorage
import java.io.File
import kotlin.math.roundToInt
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
// BackupManager removed
import com.khaled.frais.app.FraisData
import com.khaled.frais.ui.components.*
import com.khaled.frais.ui.home.components.FilterEditDialog
import com.khaled.frais.ui.home.viewmodel.HomeViewModel
import com.khaled.frais.ui.theme.NothingRed
import com.khaled.frais.utils.HUI
import kotlinx.coroutines.launch
import me.zhanghai.compose.preference.rememberPreferenceState

@Composable
fun SettingsScreen(
    viewModel: HomeViewModel = viewModel()
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()
    val coroutineScope = rememberCoroutineScope()
    var isSmartExpanded by rememberPreferenceState(FraisData.SETTINGS_SMART_EXPANDED, false)
    var isFiltersExpanded by rememberPreferenceState(FraisData.SETTINGS_FILTERS_EXPANDED, false)
    var isCoreExpanded by rememberPreferenceState(FraisData.SETTINGS_CORE_EXPANDED, false)
    var isAppearanceExpanded by rememberPreferenceState(FraisData.SETTINGS_APPEARANCE_EXPANDED, false)
    var isDataExpanded by rememberPreferenceState(FraisData.SETTINGS_DATA_EXPANDED, false)
    var isDroidBubbleEnabled by rememberPreferenceState("settings_droidbubble_enabled", false)
    var batteryRingOffsetX by rememberPreferenceState("settings_battery_ring_offset_x", 0)
    var batteryRingOffsetY by rememberPreferenceState("settings_battery_ring_offset_y", 0)
    var batteryRingSize by rememberPreferenceState("settings_battery_ring_size", 24)
    var expandedFilterId by rememberPreferenceState(FraisData.SETTINGS_EXPANDED_FILTER, -1)
    var filterToDelete by remember { mutableStateOf<FraisData.Tag?>(null) }
    var showResetConfirm by remember { mutableStateOf(false) }
    var shizukuPackageName by rememberPreferenceState(FraisData.SHIZUKU_PACKAGE_NAME, "rikka.app.shizuku")
    var showShizukuManualDialog by remember { mutableStateOf(false) }
    val roleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            val roleManager = context.getSystemService(android.content.Context.ROLE_SERVICE) as? android.app.role.RoleManager
            val isHeld = roleManager?.isRoleHeld(android.app.role.RoleManager.ROLE_DIALER) == true
            if (isHeld) {
                HUI.showToast("FRAIS IS NOW THE DEFAULT DIALER")
            } else {
                HUI.showToast("DEFAULT DIALER ROLE NOT GRANTED")
            }
        }
    }

    val callPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val allGranted = permissions.values.all { it }
        if (allGranted) {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                val roleManager = context.getSystemService(android.content.Context.ROLE_SERVICE) as? android.app.role.RoleManager
                if (roleManager?.isRoleAvailable(android.app.role.RoleManager.ROLE_DIALER) == true) {
                    if (roleManager.isRoleHeld(android.app.role.RoleManager.ROLE_DIALER)) {
                        HUI.showToast("FRAIS IS ALREADY THE DEFAULT DIALER")
                    } else {
                        val intent = roleManager.createRequestRoleIntent(android.app.role.RoleManager.ROLE_DIALER)
                        runCatching { roleLauncher.launch(intent) }.onFailure {
                            HUI.showToast("FAILED TO LAUNCH ROLE REQUEST")
                        }
                    }
                } else {
                    HUI.showToast("ROLE_DIALER NOT AVAILABLE ON THIS DEVICE/MANIFEST")
                }
            } else {
                val intent = android.content.Intent(android.telecom.TelecomManager.ACTION_CHANGE_DEFAULT_DIALER).apply {
                    putExtra(android.telecom.TelecomManager.EXTRA_CHANGE_DEFAULT_DIALER_PACKAGE_NAME, context.packageName)
                }
                runCatching { context.startActivity(intent) }
            }
        } else {
            HUI.showToast("PERMISSIONS REQUIRED TO BE DEFAULT DIALER")
        }
    }

    var gridColumns by rememberPreferenceState(FraisData.GRID_COLUMNS, "4")
    var iconSize by rememberPreferenceState(FraisData.ICON_SIZE, "64")
    var showLabels by rememberPreferenceState(FraisData.SHOW_LABELS, true)
    var leftHanded by rememberPreferenceState(FraisData.LEFT_HANDED, false)
    var newAppBadgeEnabled by rememberPreferenceState(FraisData.NEW_APP_BADGE_ENABLED, true)
    var newAppBadgeDurationDays by rememberPreferenceState(FraisData.NEW_APP_BADGE_DURATION_DAYS, 2)
    var newAppBadgeStyle by rememberPreferenceState(FraisData.NEW_APP_BADGE_STYLE, "PILL")
    var spacingType by rememberPreferenceState(FraisData.SPACING_TYPE, "comfortable")
    var appTheme by rememberPreferenceState(FraisData.APP_THEME, FraisData.THEME_BLACK)
    var useMaterialYou by rememberPreferenceState(FraisData.USE_MATERIAL_YOU, false)
    var customAccentColor by rememberPreferenceState(FraisData.CUSTOM_ACCENT_COLOR, "")
    var hideStatusBar by rememberPreferenceState(FraisData.HIDE_STATUS_BAR, false)
    var mediaBgBlurEnabled by rememberPreferenceState(FraisData.MEDIA_BG_BLUR_ENABLED, true)
    var mediaBgBlurIntensity by rememberPreferenceState(FraisData.MEDIA_BG_BLUR_INTENSITY, 0.8f)
    var mediaBgSaturation by rememberPreferenceState(FraisData.MEDIA_BG_SATURATION, 1.0f)
    var isHiddenAppsExpanded by remember { mutableStateOf(false) }
    var showNonLaunchable by rememberPreferenceState(FraisData.SHOW_NON_LAUNCHABLE_APPS, false)
    var smartMappingLocation by rememberPreferenceState(FraisData.SMART_MAPPING_LOCATION, true)
    var clock12Hour by rememberPreferenceState(FraisData.CLOCK_12_HOUR, false)
    var wallpaperUri by rememberPreferenceState(FraisData.WALLPAPER_URI, "")

    DisposableEffect(Unit) {
        onDispose {
            isSmartExpanded = false
            isFiltersExpanded = false
            isCoreExpanded = false
            isAppearanceExpanded = false
            isDataExpanded = false
        }
    }

    val appMetrics = remember(context) {
        runCatching {
            val pInfo = HPackages.getUnhiddenPackageInfoOrNull(context.packageName)
            val aInfo = HPackages.getApplicationInfoOrNull(context.packageName)
            val sizeBytes = aInfo?.sourceDir?.let { java.io.File(it).length() } ?: 0L
            val cacheBytes = context.cacheDir.walk().filter { it.isFile }.sumOf { it.length() }
            val formattedSize = HStorage.formatSize(sizeBytes)
            val formattedCache = HStorage.formatSize(cacheBytes)
            val lastUpdateMs = pInfo?.lastUpdateTime ?: System.currentTimeMillis()
            val dateFormat = java.text.SimpleDateFormat("MMM d, yyyy", java.util.Locale.US)
            val formattedDate = dateFormat.format(java.util.Date(lastUpdateMs))
            
            Triple(formattedSize, formattedCache, formattedDate)
        }.getOrDefault(Triple("UNKNOWN", "0 B", "UNKNOWN"))
    }

    val wallpaperLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let {
            // Persist permission for the URI if needed, though usually for launcher background
            // simple string storage is enough if we use it with appropriate flags later or just load it.
            // On Android 11+ we might need to take persistable URI permission if it's from a document provider.
            try {
                context.contentResolver.takePersistableUriPermission(
                    it,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (e: Exception) {
                // Ignore if not persistable
            }
            wallpaperUri = it.toString()
            HUI.showToast("WALLPAPER UPDATED")
        }
    }

    // Export and import launchers removed

    val isAnySectionExpanded = isCoreExpanded || isSmartExpanded || isFiltersExpanded || isAppearanceExpanded || isDataExpanded

    Scaffold(
        topBar = {
            Column(modifier = Modifier.background(MaterialTheme.colorScheme.background).statusBarsPadding()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "SYSTEM CONFIG",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 2.sp
                    )
                }
                NothingDivider(modifier = Modifier.padding(horizontal = 16.dp))
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                SettingsSection(
                    title = "CORE",
                    description = "SYSTEM PERMISSIONS & PACKAGES",
                    icon = Icons.Default.Settings,
                    isExpanded = isCoreExpanded,
                    onToggle = { isCoreExpanded = !isCoreExpanded },
                    isAnyExpanded = isAnySectionExpanded
                ) {
                    SettingsItem(
                        title = "DEFAULT HOME SCREEN",
                        description = "SET FRAIS AS THE SYSTEM LAUNCHER"
                    ) {
                        Button(
                            onClick = { HUI.openHomeSettings() },
                            shape = MaterialTheme.shapes.extraSmall,
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                        ) {
                            Text("CONFIGURE", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    NothingDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    val isDefaultDialerHeld = remember(uiState) {
                        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                            val roleManager = context.getSystemService(android.content.Context.ROLE_SERVICE) as? android.app.role.RoleManager
                            roleManager?.isRoleHeld(android.app.role.RoleManager.ROLE_DIALER) == true
                        } else false
                    }

                    SettingsItem(
                        title = "DEFAULT DIALER APP",
                        description = if (isDefaultDialerHeld) "DEFAULT DIALER ACTIVE" else "SET FRAIS AS THE SYSTEM PHONE APP"
                    ) {
                        Button(
                            onClick = {
                                callPermissionLauncher.launch(
                                    arrayOf(
                                        android.Manifest.permission.CALL_PHONE,
                                        android.Manifest.permission.ANSWER_PHONE_CALLS,
                                        android.Manifest.permission.READ_PHONE_STATE,
                                        android.Manifest.permission.READ_CONTACTS,
                                        android.Manifest.permission.READ_CALL_LOG,
                                        android.Manifest.permission.WRITE_CALL_LOG
                                    )
                                )
                            },
                            shape = MaterialTheme.shapes.extraSmall,
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                        ) {
                            Text("CONFIGURE", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    NothingDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsItem(
                        title = "SHIZUKU PERMISSION",
                        description = if (uiState.isShizukuPermissionGranted) "AUTHORIZED (${shizukuPackageName})" else "PERMISSION REQUIRED"
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { showShizukuManualDialog = true },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = "Define Shizuku Manually", modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Button(
                                onClick = { 
                                    if (uiState.isShizukuPermissionGranted) {
                                        val pkg = shizukuPackageName.ifEmpty { "rikka.app.shizuku" }
                                        val launchIntent = context.packageManager.getLaunchIntentForPackage(pkg)
                                        if (launchIntent != null) {
                                            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            context.startActivity(launchIntent)
                                        } else {
                                            showShizukuManualDialog = true
                                        }
                                    } else {
                                        com.khaled.frais.app.AppManager.requestShizukuPermission(1001)
                                    }
                                },
                                shape = MaterialTheme.shapes.extraSmall,
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                            ) {
                                if (!uiState.isShizukuPermissionGranted) {
                                    Text("REQUEST", style = MaterialTheme.typography.labelSmall)
                                } else {
                                    Icon(Icons.AutoMirrored.Filled.OpenInNew, null, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                    NothingDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsItem(
                        title = "USAGE METRICS",
                        description = if (uiState.isUsagePermissionGranted) "GRANTED" else "ACCESS REQUIRED FOR TRACKING"
                    ) {
                        if (!uiState.isUsagePermissionGranted) {
                            Button(
                                onClick = { context.startActivity(Intent(android.provider.Settings.ACTION_USAGE_ACCESS_SETTINGS)) },
                                shape = MaterialTheme.shapes.extraSmall,
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                            ) {
                                Text("GRANT", style = MaterialTheme.typography.labelSmall)
                            }
                        } else {
                            Icon(Icons.Default.CheckCircle, null, tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                    NothingDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsItem(
                        title = "NOTIFICATION PERMISSION",
                        description = "REQUIRED FOR SMART ALERTS"
                    ) {
                        val isGranted = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                            context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) == android.content.pm.PackageManager.PERMISSION_GRANTED
                        } else true

                        if (!isGranted) {
                            Button(
                                onClick = { 
                                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                                        val intent = Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                            putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName)
                                        }
                                        context.startActivity(intent)
                                    }
                                },
                                shape = MaterialTheme.shapes.extraSmall,
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                            ) {
                                Text("GRANT", style = MaterialTheme.typography.labelSmall)
                            }
                        } else {
                            Icon(Icons.Default.CheckCircle, null, tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                    NothingDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsItem(
                        title = "NON-LAUNCHABLE PACKAGES",
                        description = "INCLUDE SERVICES AND APPS WITHOUT ICONS"
                    ) {
                        Switch(checked = showNonLaunchable, onCheckedChange = { 
                            showNonLaunchable = it
                            FraisData.showNonLaunchableApps = it
                            viewModel.updateFilteredApps()
                        })
                    }
                    NothingDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsItem(
                        title = "CLEAN RESTART",
                        description = "CLEAR CACHE AND FORCE RESTART LAUNCHER"
                    ) {
                        Button(
                            onClick = { HUI.forceRestart() },
                            shape = MaterialTheme.shapes.extraSmall,
                            colors = ButtonDefaults.buttonColors(containerColor = NothingRed)
                        ) {
                            Text("FORCE RESTART", style = MaterialTheme.typography.labelSmall, color = Color.White)
                        }
                    }
                }
            }

            item {
                SettingsSection(
                    title = "SMART FEATURES",
                    description = "INTELLIGENT CATEGORIZATION",
                    icon = Icons.Default.AutoAwesome,
                    isExpanded = isSmartExpanded,
                    onToggle = { isSmartExpanded = !isSmartExpanded },
                    isAnyExpanded = isAnySectionExpanded
                ) {
                    SettingsItem(
                        title = "AUTO-LOCATION",
                        description = "ENABLE GPS EXCLUSIVELY FOR MAPPING APPS"
                    ) {
                        Switch(checked = smartMappingLocation, onCheckedChange = { 
                            smartMappingLocation = it
                            FraisData.smartMappingLocation = it
                        })
                    }

                    NothingDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsItem(
                        title = "12-HOUR CLOCK FORMAT",
                        description = "USE 12-HOUR TIME FORMAT (AM/PM) IN DAY BAR"
                    ) {
                        Switch(checked = clock12Hour, onCheckedChange = { 
                            clock12Hour = it
                            FraisData.clock12Hour = it
                        })
                    }

                    NothingDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsItem(
                        title = "CLEAN RESTART",
                        description = "CLEAR CACHE AND FORCE RESTART LAUNCHER"
                    ) {
                        Button(
                            onClick = { HUI.forceRestart() },
                            shape = MaterialTheme.shapes.extraSmall,
                            colors = ButtonDefaults.buttonColors(containerColor = NothingRed)
                        ) {
                            Text("FORCE RESTART", style = MaterialTheme.typography.labelSmall, color = Color.White)
                        }
                    }
                }
            }

            item {
                SettingsSection(
                    title = "APPEARANCE",
                    description = "UI & VISUAL PREFERENCES",
                    icon = Icons.Default.Palette,
                    isExpanded = isAppearanceExpanded,
                    onToggle = { isAppearanceExpanded = !isAppearanceExpanded },
                    isAnyExpanded = isAnySectionExpanded
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("THEME", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FraisData.APP_THEME_VALUES.forEach { theme ->
                                val isSelected = appTheme == theme
                                val label = when (theme) {
                                    FraisData.FOLLOW_SYSTEM -> "SYSTEM"
                                    FraisData.THEME_DARK -> "DARK"
                                    FraisData.THEME_BLACK -> "BLACK"
                                    else -> theme.replace("theme_", "").uppercase()
                                }
                                Surface(
                                    onClick = { appTheme = theme },
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                    contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                    shape = MaterialTheme.shapes.extraSmall,
                                    border = if (isSelected) null else BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = label,
                                        modifier = Modifier.padding(vertical = 8.dp, horizontal = 2.dp),
                                        textAlign = TextAlign.Center,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontSize = 8.5.sp,
                                        maxLines = 1,
                                        softWrap = false,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                        NothingDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        SettingsItem(
                            title = "MATERIAL YOU DYNAMIC COLORS",
                            description = "INHERIT SYSTEM PALETTE COLORS FROM WALLPAPER"
                        ) {
                            Switch(checked = useMaterialYou, onCheckedChange = { useMaterialYou = it })
                        }
                    }



                    if (!useMaterialYou) {
                        NothingDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("CUSTOM ACCENT COLOR", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(2.dp))
                            Text("CHOOSE ACCENT HIGHLIGHT FOR APPS & TEXT", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(10.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val presets = listOf(
                                    "" to NothingRed,
                                    "#FF1744" to Color(0xFFFF1744),
                                    "#FF6B00" to Color(0xFFFF6B00),
                                    "#00E676" to Color(0xFF00E676),
                                    "#2979FF" to Color(0xFF2979FF),
                                    "#D500F9" to Color(0xFFD500F9)
                                )
                                presets.forEach { (colorHex, colorValue) ->
                                    val isSelected = customAccentColor == colorHex
                                    Surface(
                                        onClick = { customAccentColor = colorHex },
                                        shape = CircleShape,
                                        color = colorValue,
                                        border = if (isSelected) BorderStroke(2.dp, Color.White) else null,
                                        modifier = Modifier.size(32.dp)
                                    ) {}
                                }
                            }
                        }
                    }
                    NothingDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("GRID COLUMNS", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("NUMBER OF APPS PER ROW", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(gridColumns, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        }
                        Slider(
                            value = gridColumns.toFloatOrNull() ?: 4f,
                            onValueChange = { gridColumns = it.toInt().toString() },
                            valueRange = 2f..6f,
                            steps = 3
                        )
                    }
                    NothingDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("ICON SIZE", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("SCALE OF APPLICATION ICONS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text("${iconSize}DP", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        }
                        Slider(
                            value = iconSize.toFloatOrNull() ?: 64f,
                            onValueChange = { iconSize = it.toInt().toString() },
                            valueRange = 40f..96f
                        )
                    }
                    NothingDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsItem(
                        title = "SHOW LABELS",
                        description = "DISPLAY APP NAMES BELOW ICONS"
                    ) {
                        Switch(checked = showLabels, onCheckedChange = { showLabels = it })
                    }
                    NothingDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsItem(
                        title = "DROIDBUBBLE CUTOUT ISLAND",
                        description = "ENABLE DYNAMIC CUTOUT ISLAND OVERLAY FOR CALLS, MEDIA & STATUS"
                    ) {
                        Switch(
                            checked = isDroidBubbleEnabled,
                            onCheckedChange = { checked ->
                                if (checked) {
                                    if (com.khaled.frais.services.CallManager.hasSystemAlertPermission(context)) {
                                        isDroidBubbleEnabled = true
                                        com.khaled.frais.island.service.IslandOverlayService.start(context)
                                    } else {
                                        com.khaled.frais.services.CallManager.requestSystemAlertPermission(context)
                                        HUI.showToast("PLEASE GRANT DISPLAY OVER OTHER APPS PERMISSION")
                                    }
                                } else {
                                    isDroidBubbleEnabled = false
                                    com.khaled.frais.island.service.IslandOverlayService.stop(context)
                                }
                            }
                        )
                    }
                    if (isDroidBubbleEnabled) {
                        NothingDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("BATTERY RING OFFSET X", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text("PRECISE HORIZONTAL ALIGNMENT", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text("${batteryRingOffsetX} DP", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            }
                            Slider(
                                value = batteryRingOffsetX.toFloat(),
                                onValueChange = { batteryRingOffsetX = it.toInt() },
                                valueRange = -50f..50f
                            )
                        }
                        NothingDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("BATTERY RING OFFSET Y", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text("PRECISE VERTICAL ALIGNMENT", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text("${batteryRingOffsetY} DP", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            }
                            Slider(
                                value = batteryRingOffsetY.toFloat(),
                                onValueChange = { batteryRingOffsetY = it.toInt() },
                                valueRange = -30f..30f
                            )
                        }
                        NothingDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("BATTERY RING SIZE", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text("DIAMETER OF THE BATTERY RING", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text("${batteryRingSize} DP", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            }
                            Slider(
                                value = batteryRingSize.toFloat(),
                                onValueChange = { batteryRingSize = it.toInt() },
                                valueRange = 16f..40f
                            )
                        }
                    }
                    NothingDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsItem(
                        title = "NEW APP BADGES",
                        description = "HIGHLIGHT RECENTLY INSTALLED APPS"
                    ) {
                        Switch(checked = newAppBadgeEnabled, onCheckedChange = { newAppBadgeEnabled = it })
                    }
                    if (newAppBadgeEnabled) {
                        NothingDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("BADGE DURATION", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text("DAYS TO DISPLAY NEW INDICATOR", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text("${newAppBadgeDurationDays} DAYS", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            }
                            Slider(
                                value = newAppBadgeDurationDays.toFloat(),
                                onValueChange = { newAppBadgeDurationDays = it.toInt() },
                                valueRange = 1f..7f,
                                steps = 5
                            )
                        }
                        NothingDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("BADGE STYLE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("PILL", "DOT").forEach { style ->
                                    val isSelected = newAppBadgeStyle.equals(style, ignoreCase = true)
                                    Surface(
                                        onClick = { newAppBadgeStyle = style },
                                        shape = MaterialTheme.shapes.extraSmall,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                        contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                    ) {
                                        Text(
                                            text = style,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                    NothingDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("SPACING TYPE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("compact", "comfortable", "spacious").forEach { type ->
                                val isSelected = spacingType == type
                                Surface(
                                    onClick = { spacingType = type },
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                    contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                    shape = MaterialTheme.shapes.extraSmall,
                                    border = if (isSelected) null else BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = type.uppercase(),
                                        modifier = Modifier.padding(vertical = 8.dp),
                                        textAlign = TextAlign.Center,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                    NothingDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("WALLPAPER", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(
                                onClick = { wallpaperLauncher.launch("image/*") },
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                                contentColor = MaterialTheme.colorScheme.primary,
                                shape = MaterialTheme.shapes.extraSmall,
                                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.primary),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = "SELECT WALLPAPER",
                                    modifier = Modifier.padding(vertical = 12.dp),
                                    textAlign = TextAlign.Center,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (wallpaperUri.isNotEmpty()) {
                                Surface(
                                    onClick = { wallpaperUri = "" },
                                    color = Color.Transparent,
                                    contentColor = NothingRed,
                                    shape = MaterialTheme.shapes.extraSmall,
                                    border = BorderStroke(0.5.dp, NothingRed.copy(alpha = 0.5f)),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = "CLEAR",
                                        modifier = Modifier.padding(vertical = 12.dp),
                                        textAlign = TextAlign.Center,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                    NothingDivider(modifier = Modifier.padding(horizontal = 16.dp))

                    SettingsItem(
                        title = "MEDIA ARTWORK BACKGROUND",
                        description = "INHERIT ATMOSPHERIC BLUR FROM PLAYING MEDIA"
                    ) {
                        Switch(
                            checked = mediaBgBlurEnabled,
                            onCheckedChange = { mediaBgBlurEnabled = it }
                        )
                    }

                    if (mediaBgBlurEnabled) {
                        NothingDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("BLUR INTENSITY", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text("ATMOSPHERIC BACKGROUND BLUR AMOUNT", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text("${(mediaBgBlurIntensity * 100).roundToInt()}%", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            }
                            Slider(
                                value = mediaBgBlurIntensity,
                                onValueChange = { mediaBgBlurIntensity = it },
                                valueRange = 0f..1f
                            )
                        }

                        NothingDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("COLOR SATURATION", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text("BOOST OR DESATURATE BACKGROUND COLORS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text("${(mediaBgSaturation * 100).roundToInt()}%", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            }
                            Slider(
                                value = mediaBgSaturation,
                                onValueChange = { mediaBgSaturation = it },
                                valueRange = 0f..2f
                            )
                        }
                    }
                    NothingDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsItem(
                        title = "HIDE STATUS BAR",
                        description = "TOGGLE SYSTEM STATUS BAR VISIBILITY"
                    ) {
                        Switch(checked = hideStatusBar, onCheckedChange = { hideStatusBar = it })
                    }
                    NothingDivider(modifier = Modifier.padding(horizontal = 16.dp))

                    SettingsItem(
                        title = "HIDDEN APPS",
                        description = "APPS REMOVED FROM HOME SCREEN"
                    ) {
                        IconButton(onClick = { isHiddenAppsExpanded = !isHiddenAppsExpanded }) {
                            Icon(
                                if (isHiddenAppsExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                null
                            )
                        }
                    }

                    AnimatedVisibility(visible = isHiddenAppsExpanded) {
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                            if (uiState.hiddenApps.isEmpty()) {
                                Text(
                                    "NO HIDDEN APPS",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(8.dp)
                                )
                            } else {
                                uiState.hiddenApps.forEach { app ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        AppIcon(info = app.applicationInfo, size = 24.dp)
                                        Spacer(Modifier.width(12.dp))
                                        Text(
                                            app.name.uppercase(),
                                            style = MaterialTheme.typography.labelSmall,
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButton(
                                            onClick = {
                                                app.hiddenFromHome = false
                                                viewModel.updateFilteredApps()
                                            },
                                            modifier = Modifier.size(24.dp)
                                        ) {
                                            Icon(
                                                Icons.Default.Visibility,
                                                null,
                                                modifier = Modifier.size(16.dp),
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                SettingsSection(
                    title = "DATA",
                    description = "BACKUP & RESTORE",
                    icon = Icons.Default.Storage,
                    isExpanded = isDataExpanded,
                    onToggle = { isDataExpanded = !isDataExpanded },
                    isAnyExpanded = isAnySectionExpanded
                ) {
                    // Export and import items removed
                    SettingsItem(
                        title = "RESET APPS CONFIG & DATA",
                        description = "CLEAR ALL APP METADATA, STACKS & CONFIGURATION"
                    ) {
                        IconButton(onClick = { showResetConfirm = true }) {
                            Icon(Icons.Default.RestartAlt, null, tint = NothingRed)
                        }
                    }
                }
            }

            item {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("FRAIS VERSION ${FraisData.VERSION}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    Text("SIZE: ${appMetrics.first}  •  CACHE: ${appMetrics.second}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 9.5.sp)
                    Text("LAST UPDATE: ${appMetrics.third.uppercase()}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 9.5.sp)
                    Spacer(Modifier.height(4.dp))
                    Text("DESIGNED BY KHALED", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                }
            }
        }
    }

    if (filterToDelete != null) {
        AlertDialog(
            onDismissRequest = { filterToDelete = null },
            shape = MaterialTheme.shapes.extraSmall,
            title = { Text("DELETE FILTER", fontWeight = FontWeight.Bold) },
            text = { Text("ARE YOU SURE YOU WANT TO DELETE '${filterToDelete?.name?.uppercase()}'?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        filterToDelete?.let {
                            FraisData.deleteTag(it.id)
                            viewModel.refresh(force = false)
                        }
                        filterToDelete = null
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = NothingRed)
                ) { Text("DELETE") }
            },
            dismissButton = {
                TextButton(onClick = { filterToDelete = null }) { Text("CANCEL") }
            }
        )
    }

    if (showShizukuManualDialog) {
        var tempPkg by remember { mutableStateOf(shizukuPackageName) }
        NothingDialog(
            onDismissRequest = { showShizukuManualDialog = false },
            title = { Text("DEFINE SHIZUKU APP", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Enter the package name of the Shizuku app manually (e.g. rikka.app.shizuku):", style = MaterialTheme.typography.bodyMedium)
                    OutlinedTextField(
                        value = tempPkg,
                        onValueChange = { tempPkg = it },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Shizuku Package Name") }
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        shizukuPackageName = tempPkg.trim().ifEmpty { "rikka.app.shizuku" }
                        showShizukuManualDialog = false
                        val pkg = shizukuPackageName
                        val launchIntent = context.packageManager.getLaunchIntentForPackage(pkg)
                        if (launchIntent != null) {
                            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            context.startActivity(launchIntent)
                        } else {
                            HUI.showToast("PACKAGE NOT FOUND: $pkg")
                        }
                    }
                ) { Text("SAVE & OPEN") }
            },
            dismissButton = {
                TextButton(onClick = { showShizukuManualDialog = false }) { Text("CANCEL") }
            },
            shape = RoundedCornerShape(24.dp)
        )
    }

    if (showResetConfirm) {
        NothingDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text("RESET APPS CONFIG & DATA", fontWeight = FontWeight.Bold) },
            text = { Text("ARE YOU SURE YOU WANT TO RESET ALL APP METADATA, PINNED STACKS, AND CONFIGURATION?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetConfirm = false
                        FraisData.resetAllData()
                        viewModel.refresh()
                        HUI.showToast("ALL APP DATA & CONFIG RESET SUCCESSFULLY")
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = NothingRed)
                ) { Text("RESET") }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) { Text("CANCEL") }
            },
            shape = RoundedCornerShape(24.dp)
        )
    }
}

@Composable
fun SettingsSection(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    description: String? = null,
    isExpanded: Boolean,
    onToggle: () -> Unit,
    isAnyExpanded: Boolean,
    content: @Composable ColumnScope.() -> Unit
) {
    val alpha by animateFloatAsState(if (isAnyExpanded && !isExpanded) 0.4f else 1f)
    val rotation by animateFloatAsState(if (isExpanded) 180f else 0f)
    val backgroundColor by animateColorAsState(
        if (isExpanded) MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)
        else Color.Transparent
    )

    NothingCard(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer(alpha = alpha)
    ) {
        Column(modifier = Modifier.background(backgroundColor)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggle() }
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        modifier = Modifier.size(24.dp),
                        tint = if (isExpanded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.width(16.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title.uppercase(),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (isExpanded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        letterSpacing = 1.sp
                    )
                    if (description != null) {
                        Text(
                            text = description.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Icon(
                    imageVector = Icons.Default.ExpandMore,
                    contentDescription = null,
                    modifier = Modifier
                        .size(20.dp)
                        .rotate(rotation),
                    tint = if (isExpanded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            
            AnimatedVisibility(
                visible = isExpanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column {
                    NothingDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    content()
                }
            }
        }
    }
}

@Composable
fun SettingsItem(
    title: String,
    description: String? = null,
    trailingContent: @Composable () -> Unit = {}
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title.uppercase(),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold
            )
            if (description != null) {
                Text(
                    text = description.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        trailingContent()
    }
}

@Composable
fun Switch(checked: Boolean, onCheckedChange: (Boolean) -> Unit, scale: Float = 1f) {
    androidx.compose.material3.Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = Modifier.scale(scale)
    )
}
