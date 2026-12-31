package com.khaled.frais.ui.settings

import android.Manifest
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.khaled.frais.app.AppManager
import com.khaled.frais.app.FraisData
import com.khaled.frais.ui.components.AppIcon
import com.khaled.frais.ui.components.NothingCard
import com.khaled.frais.ui.components.NothingDialog
import com.khaled.frais.ui.components.NothingDivider
import com.khaled.frais.ui.home.viewmodel.HomeViewModel
import com.khaled.frais.ui.theme.NothingRed
import com.khaled.frais.utils.HPackages
import com.khaled.frais.utils.HStorage
import com.khaled.frais.utils.HUI
import me.zhanghai.compose.preference.rememberPreferenceState
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    viewModel: HomeViewModel = viewModel(),
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()


    var isAppearanceExpanded by rememberPreferenceState(FraisData.SETTINGS_APPEARANCE_EXPANDED, false)
    var isLayoutExpanded by rememberPreferenceState(FraisData.SETTINGS_FILTERS_EXPANDED, false)
    var isAppsExpanded by rememberPreferenceState(FraisData.SETTINGS_SMART_EXPANDED, false)
    var isPermissionsExpanded by rememberPreferenceState(FraisData.SETTINGS_CORE_EXPANDED, false)
    var isMaintenanceExpanded by rememberPreferenceState(FraisData.SETTINGS_DATA_EXPANDED, false)
    var isHiddenAppsExpanded by remember { mutableStateOf(false) }


    var showResetConfirm by remember { mutableStateOf(false) }
    var showShizukuManualDialog by remember { mutableStateOf(false) }


    var appTheme by rememberPreferenceState(FraisData.APP_THEME, FraisData.THEME_BLACK)
    var useMaterialYou by rememberPreferenceState(FraisData.USE_MATERIAL_YOU, false)
    var themedAppIcons by rememberPreferenceState(FraisData.THEMED_APP_ICONS, false)
    var customAccentColor by rememberPreferenceState(FraisData.CUSTOM_ACCENT_COLOR, "")
    var wallpaperUri by rememberPreferenceState(FraisData.WALLPAPER_URI, "")
    var mediaBgBlurEnabled by rememberPreferenceState(FraisData.MEDIA_BG_BLUR_ENABLED, true)
    var elasticCallRibbon by rememberPreferenceState(FraisData.ELASTIC_CALL_RIBBON, false)
    var dialpadTonesEnabled by rememberPreferenceState(FraisData.DIALPAD_TONES, true)
    var muteRingtoneWithVolumeButtons by rememberPreferenceState(
        FraisData.MUTE_RINGTONE_WITH_VOLUME_BUTTONS,
        false
    )
    var mediaBgBlurIntensity by rememberPreferenceState(FraisData.MEDIA_BG_BLUR_INTENSITY, 0.8f)
    var mediaBgSaturation by rememberPreferenceState(FraisData.MEDIA_BG_SATURATION, 1.0f)


    var gridColumns by rememberPreferenceState(FraisData.GRID_COLUMNS, "4")
    var iconSize by rememberPreferenceState(FraisData.ICON_SIZE, "64")
    var spacingType by rememberPreferenceState(FraisData.SPACING_TYPE, "comfortable")
    var showLabels by rememberPreferenceState(FraisData.SHOW_LABELS, true)
    var newAppBadgeEnabled by rememberPreferenceState(FraisData.NEW_APP_BADGE_ENABLED, true)
    var newAppBadgeDurationDays by rememberPreferenceState(FraisData.NEW_APP_BADGE_DURATION_DAYS, 2)
    var newAppBadgeStyle by rememberPreferenceState(FraisData.NEW_APP_BADGE_STYLE, "PILL")
    var hideDockOnScroll by rememberPreferenceState(FraisData.HIDE_DOCK_ON_SCROLL, true)
    var pullToSearchEnabled by rememberPreferenceState(FraisData.PULL_TO_SEARCH, false)
    var clock12Hour by rememberPreferenceState(FraisData.CLOCK_12_HOUR, false)


    var smartMappingLocation by rememberPreferenceState(FraisData.SMART_MAPPING_LOCATION, true)
    var showNonLaunchable by rememberPreferenceState(FraisData.SHOW_NON_LAUNCHABLE_APPS, false)


    var shizukuPackageName by rememberPreferenceState(FraisData.SHIZUKU_PACKAGE_NAME, "rikka.app.shizuku")

    val roleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = context.getSystemService(Context.ROLE_SERVICE) as? RoleManager
            val isHeld = roleManager?.isRoleHeld(RoleManager.ROLE_DIALER) == true
            HUI.showToast(if (isHeld) "FRAIS IS NOW THE DEFAULT DIALER" else "DEFAULT DIALER ROLE NOT GRANTED")
        }
    }

    val callPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { permissions ->
        if (permissions.values.all { it }) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val roleManager = context.getSystemService(Context.ROLE_SERVICE) as? RoleManager
                if (roleManager?.isRoleAvailable(RoleManager.ROLE_DIALER) == true) {
                    if (roleManager.isRoleHeld(RoleManager.ROLE_DIALER)) {
                        HUI.showToast("FRAIS IS ALREADY THE DEFAULT DIALER")
                    } else {
                        val intent = roleManager.createRequestRoleIntent(RoleManager.ROLE_DIALER)
                        runCatching { roleLauncher.launch(intent) }.onFailure {
                            HUI.showToast("FAILED TO LAUNCH ROLE REQUEST")
                        }
                    }
                } else {
                    HUI.showToast("ROLE_DIALER NOT AVAILABLE ON THIS DEVICE")
                }
            } else {
                HUI.showToast("PERMISSIONS GRANTED")
            }
        } else {
            HUI.showToast("CALL PERMISSIONS ARE REQUIRED")
        }
    }

    val wallpaperLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri ->
        uri?.let {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    it,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            wallpaperUri = it.toString()
            HUI.showToast("WALLPAPER UPDATED")
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            isAppearanceExpanded = false
            isLayoutExpanded = false
            isAppsExpanded = false
            isPermissionsExpanded = false
            isMaintenanceExpanded = false
        }
    }

    val appMetrics = remember(context) {
        runCatching {
            val pInfo = HPackages.getUnhiddenPackageInfoOrNull(context.packageName)
            val aInfo = HPackages.getApplicationInfoOrNull(context.packageName)
            val sizeBytes = aInfo?.sourceDir?.let { File(it).length() } ?: 0L
            val cacheBytes = context.cacheDir.walk().filter { it.isFile }.sumOf { it.length() }
            val formattedSize = HStorage.formatSize(sizeBytes)
            val formattedCache = HStorage.formatSize(cacheBytes)
            val lastUpdateMs = pInfo?.lastUpdateTime ?: System.currentTimeMillis()
            val formattedDate = SimpleDateFormat("MMM d, yyyy", Locale.US).format(Date(lastUpdateMs))
            Triple(formattedSize, formattedCache, formattedDate)
        }.getOrDefault(Triple("UNKNOWN", "0 B", "UNKNOWN"))
    }

    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Scaffold(
        topBar = {
            Column(
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.background)
                    .statusBarsPadding(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                ) {
                    Text(
                        text = "SETTINGS",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 2.sp,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "CUSTOMIZE YOUR LAUNCHER",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                NothingDivider(modifier = Modifier.padding(horizontal = 16.dp))
            }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(
                start = 16.dp,
                top = 12.dp,
                end = 16.dp,
                bottom = 120.dp + navBarBottom,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {

            item {
                SettingsSection(
                    title = "APPEARANCE",
                    description = "Theme, colors, wallpaper & media backdrop",
                    icon = Icons.Default.Palette,
                    isExpanded = isAppearanceExpanded,
                    onToggle = { isAppearanceExpanded = !isAppearanceExpanded },
                ) {
                    SettingsSegmentedRow(
                        title = "THEME",
                        options = FraisData.APP_THEME_VALUES.map { theme ->
                            val label = when (theme) {
                                FraisData.FOLLOW_SYSTEM -> "SYSTEM"
                                FraisData.THEME_DARK -> "DARK"
                                FraisData.THEME_BLACK -> "BLACK"
                                else -> theme.replace("theme_", "").uppercase()
                            }
                            theme to label
                        },
                        selectedKey = appTheme,
                        onSelect = { appTheme = it },
                    )

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        SettingsDivider()
                        SettingsItem(
                            title = "DYNAMIC COLORS",
                            description = "Use Material You palette from wallpaper",
                        ) {
                            Switch(checked = useMaterialYou, onCheckedChange = { useMaterialYou = it })
                        }
                    }

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        SettingsDivider()
                        SettingsItem(
                            title = "THEMED APP ICONS",
                            description = "Use Material 3 colors for supported app icons",
                        ) {
                            Switch(
                                checked = themedAppIcons,
                                onCheckedChange = { themedAppIcons = it }
                            )
                        }
                    }

                    if (!useMaterialYou) {
                        SettingsDivider()
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "ACCENT COLOR",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "Highlight color for controls & accents",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(10.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                val presets = listOf(
                                    "" to NothingRed,
                                    "#FF1744" to Color(0xFFFF1744),
                                    "#FF6B00" to Color(0xFFFF6B00),
                                    "#00E676" to Color(0xFF00E676),
                                    "#2979FF" to Color(0xFF2979FF),
                                    "#D500F9" to Color(0xFFD500F9),
                                )
                                presets.forEach { (colorHex, colorValue) ->
                                    val isSelected = customAccentColor == colorHex
                                    Surface(
                                        onClick = { customAccentColor = colorHex },
                                        shape = CircleShape,
                                        color = colorValue,
                                        border = if (isSelected) BorderStroke(2.dp, MaterialTheme.colorScheme.onSurface) else null,
                                        modifier = Modifier.size(32.dp),
                                    ) {}
                                }
                            }
                        }
                    }

                    SettingsDivider()
                    SettingsItem(
                        title = "ELASTIC CALL RIBBON",
                        description = "Connect call avatars with a soft animated light ribbon",
                    ) {
                        Switch(
                            checked = elasticCallRibbon,
                            onCheckedChange = { elasticCallRibbon = it }
                        )
                    }

                                        SettingsDivider()
                    SettingsItem(
                        title = "DIALPAD TONES",
                        description = "Play a short tone when pressing digits in the normal dialer",
                    ) {
                        Switch(
                            checked = dialpadTonesEnabled,
                            onCheckedChange = { dialpadTonesEnabled = it }
                        )
                    }

                    SettingsDivider()
                    SettingsItem(
                        title = "MUTE RINGTONE WITH VOLUME BUTTONS",
                        description = "Silence incoming ringtone using either volume button",
                    ) {
                        Switch(
                            checked = muteRingtoneWithVolumeButtons,
                            onCheckedChange = {
                                muteRingtoneWithVolumeButtons = it
                            }
                        )
                    }

SettingsDivider()
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "WALLPAPER",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(
                                onClick = { wallpaperLauncher.launch("image/*") },
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                                contentColor = MaterialTheme.colorScheme.primary,
                                shape = MaterialTheme.shapes.extraSmall,
                                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.primary),
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(
                                    text = "SELECT WALLPAPER",
                                    modifier = Modifier.padding(vertical = 10.dp),
                                    textAlign = TextAlign.Center,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            if (wallpaperUri.isNotEmpty()) {
                                Surface(
                                    onClick = { wallpaperUri = "" },
                                    color = Color.Transparent,
                                    contentColor = NothingRed,
                                    shape = MaterialTheme.shapes.extraSmall,
                                    border = BorderStroke(0.5.dp, NothingRed.copy(alpha = 0.5f)),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text(
                                        text = "CLEAR",
                                        modifier = Modifier.padding(vertical = 10.dp),
                                        textAlign = TextAlign.Center,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                    }

                    SettingsDivider()
                    SettingsItem(
                        title = "MEDIA BACKGROUND",
                        description = "Blurred artwork behind home while playing",
                    ) {
                        Switch(checked = mediaBgBlurEnabled, onCheckedChange = { mediaBgBlurEnabled = it })
                    }

                    if (mediaBgBlurEnabled) {
                        SettingsDivider()
                        SettingsSliderItem(
                            title = "BLUR INTENSITY",
                            description = "Amount of background artwork blur",
                            valueLabel = "${(mediaBgBlurIntensity * 100).roundToInt()}%",
                            value = mediaBgBlurIntensity,
                            onValueChange = { mediaBgBlurIntensity = it },
                            valueRange = 0f..1f,
                        )
                        SettingsDivider()
                        SettingsSliderItem(
                            title = "COLOR SATURATION",
                            description = "Intensity of background artwork colors",
                            valueLabel = "${(mediaBgSaturation * 100).roundToInt()}%",
                            value = mediaBgSaturation,
                            onValueChange = { mediaBgSaturation = it },
                            valueRange = 0f..2f,
                        )
                    }
                }
            }


            item {
                SettingsSection(
                    title = "HOME & LAYOUT",
                    description = "Grid, icon size, labels, badges & status bar",
                    icon = Icons.Default.GridView,
                    isExpanded = isLayoutExpanded,
                    onToggle = { isLayoutExpanded = !isLayoutExpanded },
                ) {
                    SettingsSliderItem(
                        title = "GRID COLUMNS",
                        description = "Number of apps per row",
                        valueLabel = gridColumns,
                        value = gridColumns.toFloatOrNull() ?: 4f,
                        onValueChange = { gridColumns = it.toInt().toString() },
                        valueRange = 2f..6f,
                        steps = 3,
                    )

                    SettingsDivider()
                    SettingsSliderItem(
                        title = "ICON SIZE",
                        description = "Scale of application icons",
                        valueLabel = "${iconSize}DP",
                        value = iconSize.toFloatOrNull() ?: 64f,
                        onValueChange = { iconSize = it.toInt().toString() },
                        valueRange = 40f..96f,
                    )

                    SettingsDivider()
                    SettingsSegmentedRow(
                        title = "SPACING",
                        options = listOf(
                            "compact" to "COMPACT",
                            "comfortable" to "COMFORTABLE",
                            "spacious" to "SPACIOUS",
                        ),
                        selectedKey = spacingType,
                        onSelect = { spacingType = it },
                    )

                    SettingsDivider()
                    SettingsItem(
                        title = "SHOW LABELS",
                        description = "Display app names below icons",
                    ) {
                        Switch(checked = showLabels, onCheckedChange = { showLabels = it })
                    }

                    SettingsDivider()
                    SettingsItem(
                        title = "HIDE DOCK ON SCROLL",
                        description = "Hide the navigation dock while scrolling through apps",
                    ) {
                        Switch(
                            checked = hideDockOnScroll,
                            onCheckedChange = { hideDockOnScroll = it }
                        )
                    }

                    SettingsDivider()
                    SettingsItem(
                        title = "PULL TO SEARCH",
                        description = "Stretch the home screen at the bottom to open search",
                    ) {
                        Switch(
                            checked = pullToSearchEnabled,
                            onCheckedChange = { pullToSearchEnabled = it }
                        )
                    }

                    SettingsDivider()
                    SettingsItem(
                        title = "NEW APP BADGES",
                        description = "Highlight recently installed apps",
                    ) {
                        Switch(checked = newAppBadgeEnabled, onCheckedChange = { newAppBadgeEnabled = it })
                    }

                    if (newAppBadgeEnabled) {
                        SettingsDivider()
                        SettingsSliderItem(
                            title = "BADGE DURATION",
                            description = "Days to show the new indicator",
                            valueLabel = "$newAppBadgeDurationDays DAYS",
                            value = newAppBadgeDurationDays.toFloat(),
                            onValueChange = { newAppBadgeDurationDays = it.toInt() },
                            valueRange = 1f..7f,
                            steps = 5,
                        )
                        SettingsDivider()
                        SettingsSegmentedRow(
                            title = "BADGE STYLE",
                            options = listOf("PILL" to "PILL", "DOT" to "DOT"),
                            selectedKey = newAppBadgeStyle.uppercase(),
                            onSelect = { newAppBadgeStyle = it },
                        )
                    }

                    SettingsDivider()
                    SettingsItem(
                        title = "12-HOUR CLOCK",
                        description = "Show AM/PM time format in day bar",
                    ) {
                        Switch(
                            checked = clock12Hour,
                            onCheckedChange = {
                                clock12Hour = it
                                FraisData.clock12Hour = it
                            },
                        )
                    }
                }
            }


            item {
                SettingsSection(
                    title = "APPS & BEHAVIOR",
                    description = "Hidden apps, packages & smart actions",
                    icon = Icons.Default.Apps,
                    isExpanded = isAppsExpanded,
                    onToggle = { isAppsExpanded = !isAppsExpanded },
                ) {
                    SettingsItem(
                        title = "AUTO-LOCATION",
                        description = "Enable GPS only while using mapping apps",
                    ) {
                        Switch(
                            checked = smartMappingLocation,
                            onCheckedChange = {
                                smartMappingLocation = it
                                FraisData.smartMappingLocation = it
                            },
                        )
                    }

                    SettingsDivider()
                    SettingsItem(
                        title = "NON-LAUNCHABLE PACKAGES",
                        description = "Include services and apps without icons",
                    ) {
                        Switch(
                            checked = showNonLaunchable,
                            onCheckedChange = {
                                showNonLaunchable = it
                                FraisData.showNonLaunchableApps = it
                                viewModel.updateFilteredApps()
                            },
                        )
                    }

                    SettingsDivider()
                    SettingsItem(
                        title = "HIDDEN APPS (${uiState.hiddenApps.size})",
                        description = "Manage apps hidden from home screen",
                    ) {
                        IconButton(onClick = { isHiddenAppsExpanded = !isHiddenAppsExpanded }) {
                            Icon(
                                imageVector = if (isHiddenAppsExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = null,
                            )
                        }
                    }

                    AnimatedVisibility(visible = isHiddenAppsExpanded) {
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                            if (uiState.hiddenApps.isEmpty()) {
                                Text(
                                    text = "NO HIDDEN APPS",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(8.dp),
                                )
                            } else {
                                uiState.hiddenApps.forEach { app ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        AppIcon(info = app.applicationInfo, size = 24.dp)
                                        Spacer(Modifier.width(12.dp))
                                        Text(
                                            text = app.name.uppercase(),
                                            style = MaterialTheme.typography.labelSmall,
                                            modifier = Modifier.weight(1f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        IconButton(
                                            onClick = {
                                                app.hiddenFromHome = false
                                                viewModel.updateFilteredApps()
                                            },
                                            modifier = Modifier.size(32.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Visibility,
                                                contentDescription = "Unhide",
                                                modifier = Modifier.size(18.dp),
                                                tint = MaterialTheme.colorScheme.primary,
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
                    title = "PERMISSIONS",
                    description = "Default roles, Shizuku & system access",
                    icon = Icons.Default.Security,
                    isExpanded = isPermissionsExpanded,
                    onToggle = { isPermissionsExpanded = !isPermissionsExpanded },
                ) {
                    SettingsItem(
                        title = "DEFAULT HOME SCREEN",
                        description = "Set Frais as the system launcher",
                    ) {
                        Button(
                            onClick = { HUI.openHomeSettings() },
                            shape = MaterialTheme.shapes.extraSmall,
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        ) {
                            Text("SET", style = MaterialTheme.typography.labelSmall)
                        }
                    }

                    SettingsDivider()
                    val isDefaultDialerHeld = remember(uiState) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            val roleManager = context.getSystemService(Context.ROLE_SERVICE) as? RoleManager
                            roleManager?.isRoleHeld(RoleManager.ROLE_DIALER) == true
                        } else {
                            false
                        }
                    }
                    SettingsItem(
                        title = "DEFAULT DIALER",
                        description = if (isDefaultDialerHeld) "Active as system phone app" else "Set Frais as the system phone app",
                    ) {
                        Button(
                            onClick = {
                                callPermissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.CALL_PHONE,
                                        Manifest.permission.ANSWER_PHONE_CALLS,
                                        Manifest.permission.READ_PHONE_STATE,
                                        Manifest.permission.READ_CONTACTS,
                                        Manifest.permission.READ_CALL_LOG,
                                        Manifest.permission.WRITE_CALL_LOG,
                                    ),
                                )
                            },
                            shape = MaterialTheme.shapes.extraSmall,
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        ) {
                            Text(if (isDefaultDialerHeld) "OPEN" else "SET", style = MaterialTheme.typography.labelSmall)
                        }
                    }

                    SettingsDivider()
                    SettingsItem(
                        title = "SHIZUKU",
                        description = if (uiState.isShizukuPermissionGranted) "Authorized ($shizukuPackageName)" else "Permission required for freeze/lock",
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(
                                onClick = { showShizukuManualDialog = true },
                                modifier = Modifier.size(36.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = "Define Shizuku Manually",
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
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
                                        AppManager.requestShizukuPermission(1001)
                                    }
                                },
                                shape = MaterialTheme.shapes.extraSmall,
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            ) {
                                if (!uiState.isShizukuPermissionGranted) {
                                    Text("GRANT", style = MaterialTheme.typography.labelSmall)
                                } else {
                                    Icon(Icons.AutoMirrored.Filled.OpenInNew, null, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }

                    SettingsDivider()
                    SettingsItem(
                        title = "USAGE ACCESS",
                        description = if (uiState.isUsagePermissionGranted) "Granted" else "Required for most-used & screen time",
                    ) {
                        if (!uiState.isUsagePermissionGranted) {
                            Button(
                                onClick = { context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) },
                                shape = MaterialTheme.shapes.extraSmall,
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            ) {
                                Text("GRANT", style = MaterialTheme.typography.labelSmall)
                            }
                        } else {
                            Icon(Icons.Default.CheckCircle, contentDescription = "Granted", tint = MaterialTheme.colorScheme.primary)
                        }
                    }

                    SettingsDivider()
                    val isNotifGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
                    } else {
                        true
                    }
                    SettingsItem(
                        title = "NOTIFICATIONS",
                        description = if (isNotifGranted) "Granted" else "Required for smart alerts",
                    ) {
                        if (!isNotifGranted) {
                            Button(
                                onClick = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                        }
                                        context.startActivity(intent)
                                    }
                                },
                                shape = MaterialTheme.shapes.extraSmall,
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            ) {
                                Text("GRANT", style = MaterialTheme.typography.labelSmall)
                            }
                        } else {
                            Icon(Icons.Default.CheckCircle, contentDescription = "Granted", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }


            item {
                SettingsSection(
                    title = "MAINTENANCE",
                    description = "Restart launcher or reset configuration",
                    icon = Icons.Default.Build,
                    isExpanded = isMaintenanceExpanded,
                    onToggle = { isMaintenanceExpanded = !isMaintenanceExpanded },
                ) {
                    SettingsItem(
                        title = "CLEAN RESTART",
                        description = "Clear cache and force restart launcher",
                    ) {
                        Button(
                            onClick = { HUI.forceRestart() },
                            shape = MaterialTheme.shapes.extraSmall,
                            colors = ButtonDefaults.buttonColors(containerColor = NothingRed),
                        ) {
                            Text("RESTART", style = MaterialTheme.typography.labelSmall, color = Color.White)
                        }
                    }

                    SettingsDivider()
                    SettingsItem(
                        title = "RESET DATA",
                        description = "Clear all app metadata, stacks & settings",
                    ) {
                        IconButton(onClick = { showResetConfirm = true }) {
                            Icon(Icons.Default.RestartAlt, contentDescription = "Reset", tint = NothingRed)
                        }
                    }
                }
            }


            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "FRAIS ${FraisData.VERSION}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "SIZE: ${appMetrics.first}  •  CACHE: ${appMetrics.second}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 10.sp,
                    )
                    Text(
                        text = "UPDATED: ${appMetrics.third.uppercase()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 10.sp,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "DESIGNED BY KHALED",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 2.sp,
                    )
                }
            }
        }
    }

    if (showShizukuManualDialog) {
        var tempPkg by remember { mutableStateOf(shizukuPackageName) }
        NothingDialog(
            onDismissRequest = { showShizukuManualDialog = false },
            title = { Text("DEFINE SHIZUKU APP", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        "Enter the package name of the Shizuku app manually (e.g. rikka.app.shizuku):",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    OutlinedTextField(
                        value = tempPkg,
                        onValueChange = { tempPkg = it },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Shizuku Package Name") },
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
                    },
                ) { Text("SAVE & OPEN") }
            },
            dismissButton = {
                TextButton(onClick = { showShizukuManualDialog = false }) { Text("CANCEL") }
            },
            shape = RoundedCornerShape(24.dp),
        )
    }

    if (showResetConfirm) {
        NothingDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text("RESET APPS CONFIG & DATA", fontWeight = FontWeight.Bold) },
            text = { Text("Are you sure you want to reset all app metadata, pinned stacks, and configuration?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetConfirm = false
                        FraisData.resetAllData()
                        viewModel.refresh()
                        HUI.showToast("ALL APP DATA & CONFIG RESET SUCCESSFULLY")
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = NothingRed),
                ) { Text("RESET") }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) { Text("CANCEL") }
            },
            shape = RoundedCornerShape(24.dp),
        )
    }
}

@Composable
private fun SettingsDivider() {
    NothingDivider(modifier = Modifier.padding(horizontal = 16.dp))
}

@Composable
fun SettingsSection(
    title: String,
    icon: ImageVector? = null,
    description: String? = null,
    isExpanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val rotation by animateFloatAsState(if (isExpanded) 180f else 0f, label = "section_chevron")
    val backgroundColor by animateColorAsState(
        targetValue = if (isExpanded) MaterialTheme.colorScheme.primary.copy(alpha = 0.08f) else Color.Transparent,
        label = "section_bg",
    )

    NothingCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.background(backgroundColor)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggle)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp),
                        tint = if (isExpanded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.width(14.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title.uppercase(),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isExpanded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        letterSpacing = 1.sp,
                    )
                    if (description != null) {
                        Text(
                            text = description,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Icon(
                    imageVector = Icons.Default.ExpandMore,
                    contentDescription = null,
                    modifier = Modifier
                        .size(20.dp)
                        .rotate(rotation),
                    tint = if (isExpanded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            AnimatedVisibility(
                visible = isExpanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                Column {
                    SettingsDivider()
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
    trailingContent: @Composable () -> Unit = {},
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title.uppercase(),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
            )
            if (description != null) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        trailingContent()
    }
}

@Composable
private fun SettingsSliderItem(
    title: String,
    description: String,
    valueLabel: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int = 0,
) {
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title.uppercase(),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = valueLabel,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = steps,
        )
    }
}

@Composable
private fun SettingsSegmentedRow(
    title: String,
    options: List<Pair<String, String>>,
    selectedKey: String,
    onSelect: (String) -> Unit,
) {
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { (key, label) ->
                val isSelected = selectedKey.equals(key, ignoreCase = true)
                Surface(
                    onClick = { onSelect(key) },
                    color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                    contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                    shape = MaterialTheme.shapes.extraSmall,
                    border = if (isSelected) null else BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = label,
                        modifier = Modifier.padding(vertical = 9.dp, horizontal = 4.dp),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
fun Switch(checked: Boolean, onCheckedChange: (Boolean) -> Unit, scale: Float = 1f) {
    androidx.compose.material3.Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = Modifier.scale(scale),
    )
}
