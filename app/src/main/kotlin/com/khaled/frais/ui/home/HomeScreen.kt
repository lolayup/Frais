package com.khaled.frais.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.khaled.frais.app.AppInfo
import com.khaled.frais.app.FraisData
import com.khaled.frais.features.activity.ActiveAppsWidget
import com.khaled.frais.features.quicksettings.QuickSettingsRow
import com.khaled.frais.ui.components.*
import com.khaled.frais.ui.home.components.*
import com.khaled.frais.ui.home.viewmodel.GridItem
import com.khaled.frais.ui.home.viewmodel.HomeViewModel
import kotlinx.coroutines.delay
import me.zhanghai.compose.preference.rememberPreferenceState
import kotlin.time.Duration.Companion.seconds

@Composable
fun HomeScreen(
    viewModel: HomeViewModel = viewModel(),
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()
    var selectedStackForDialog by remember { mutableStateOf<GridItem.Group?>(null) }

    val gridColumnsPref by rememberPreferenceState(FraisData.GRID_COLUMNS, "4")
    val iconSizePref by rememberPreferenceState(FraisData.ICON_SIZE, "64")
    val iconSize = (iconSizePref.toFloatOrNull() ?: 64f).dp
    val showLabelsPref by rememberPreferenceState(FraisData.SHOW_LABELS, true)
    val leftHanded by rememberPreferenceState(FraisData.LEFT_HANDED, false)
    val spacingTypePref by rememberPreferenceState(FraisData.SPACING_TYPE, "comfortable")
    var isFavoritesCollapsed by rememberPreferenceState(FraisData.HOME_FAVORITES_COLLAPSED, false)
    var isMostUsedCollapsed by rememberPreferenceState("home_most_used_collapsed", false)
    var isMainAppsCollapsed by rememberPreferenceState(FraisData.MAIN_APPS_COLLAPSED, false)

    val listState = rememberLazyListState()

    Box(
        modifier = Modifier.fillMaxSize()
    ) {
        val direction = if (leftHanded) LayoutDirection.Ltr else LayoutDirection.Rtl
        CompositionLocalProvider(LocalLayoutDirection provides direction) {
            val gridColumns = gridColumnsPref.toIntOrNull() ?: 4
            val showLabels = showLabelsPref
            val itemSpacing = when (spacingTypePref) {
                "compact" -> 2.dp
                "spacious" -> 16.dp
                else -> 8.dp
            }

            var showUsageWarning by remember { mutableStateOf(false) }
            LaunchedEffect(uiState.isUsagePermissionGranted) {
                showUsageWarning = if (!uiState.isUsagePermissionGranted) {
                    delay(1.seconds)
                    true
                } else {
                    false
                }
            }

            val canScroll by remember { derivedStateOf { listState.canScrollForward || listState.canScrollBackward } }

            LazyColumn(
                state = listState,
                userScrollEnabled = canScroll,
                contentPadding = PaddingValues(
                    top = 8.dp,
                    bottom = 24.dp
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                // 1. QUICK SETTINGS, ACTIVE APPS & STATUS CARDS
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        QuickSettingsRow()
                        ActiveAppsWidget(
                            homeViewModel = viewModel
                        )
                        StatusCards(
                            uiState = uiState,
                            viewModel = viewModel,
                            context = context,
                            showUsageWarning = showUsageWarning
                        )
                    }
                }

                if (uiState.pinnedGridItems.isEmpty() && uiState.mainGridItems.isEmpty() && uiState.mostUsedApps.isEmpty()) {
                    item {
                        Box(modifier = Modifier.fillMaxWidth().height(300.dp), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Default.Inbox, null, modifier = Modifier.size(64.dp), tint = MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f))
                                Spacer(Modifier.height(16.dp))
                                Text(text = "NO APPLICATIONS FOUND", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                
                                if (uiState.searchQuery.isNotEmpty()) {
                                    Spacer(Modifier.height(12.dp))
                                    TextButton(onClick = { 
                                        viewModel.setSearchQuery("")
                                    }) {
                                        Text("CLEAR SEARCH")
                                    }
                                }
                            }
                        }
                    }
                } else {
                    if (uiState.pinnedGridItems.isNotEmpty()) {
                        item {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp),
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.5f)
                                ),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
                            ) {
                                Column(
                                    modifier = Modifier.padding(bottom = 12.dp)
                                ) {
                                    CategoryHeader(
                                        title = "",
                                        isCollapsed = isFavoritesCollapsed,
                                        onToggle = { isFavoritesCollapsed = !isFavoritesCollapsed }
                                    )

                                    AnimatedVisibility(visible = !isFavoritesCollapsed) {
                                        val chunked = uiState.pinnedGridItems.chunked(gridColumns)
                                        Column(
                                            verticalArrangement = Arrangement.spacedBy(itemSpacing),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = itemSpacing)
                                                .padding(top = 4.dp)
                                        ) {
                                            chunked.forEach { rowItems ->
                                                Row(
                                                    horizontalArrangement = Arrangement.spacedBy(itemSpacing),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    rowItems.forEach { item ->
                                                        Box(
                                                            modifier = Modifier.weight(1f),
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            when (item) {
                                                                is GridItem.App -> {
                                                                    FavoriteAppItem(
                                                                        app = item.app,
                                                                        iconSize = iconSize,
                                                                        showLabel = showLabels,
                                                                        onClick = { viewModel.launchApp(item.app.packageName, context) },
                                                                        onLongClick = { viewModel.setSelectedAppForDialog(item.app) },
                                                                        isGlyphActive = (uiState.actionableAppsCount > 0) || (uiState.actionablePrivateAppsCount > 0)
                                                                    )
                                                                }
                                                                is GridItem.Group -> {
                                                                    if (item.id.startsWith("stack_")) {
                                                                        FavoriteSwipableAppStack(
                                                                            apps = item.apps,
                                                                            iconSize = iconSize,
                                                                            showLabel = showLabels,
                                                                            onClick = { app -> viewModel.launchApp(app.packageName, context) },
                                                                            onLongClick = { selectedStackForDialog = item },
                                                                            onAppLongClick = { app -> selectedStackForDialog = item },
                                                                            isGlyphActive = (uiState.actionableAppsCount > 0) || (uiState.actionablePrivateAppsCount > 0)
                                                                        )
                                                                    } else {
                                                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                                            StackedAppToggle(
                                                                                items = item.apps.asSequence().take(4).map { app ->
                                                                                    @Composable {
                                                                                        AppIcon(
                                                                                            info = app.applicationInfo,
                                                                                            size = iconSize / 2f,
                                                                                            grayscale = app.state == AppInfo.State.FROZEN
                                                                                        )
                                                                                    }
                                                                                }.toList(),
                                                                                isGlyphActive = item.apps.any { a -> 
                                                                                    a.packageName !in FraisData.closeAllProtectedApps && 
                                                                                    !a.isWhitelisted && 
                                                                                    a.state != AppInfo.State.FROZEN
                                                                                },
                                                                                onToggle = { viewModel.setSelectedGroup(item) },
                                                                                size = iconSize
                                                                            )
                                                                            item.title?.let {
                                                                                Text(it.uppercase(), style = MaterialTheme.typography.labelSmall, fontSize = 8.sp)
                                                                            }
                                                                        }
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    }
                                                    repeat(gridColumns - rowItems.size) {
                                                        Spacer(modifier = Modifier.weight(1f))
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (uiState.searchQuery.isEmpty() && uiState.mostUsedApps.isNotEmpty()) {
                        item {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp),
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.5f)
                                ),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
                            ) {
                                Column(
                                    modifier = Modifier.padding(bottom = 12.dp)
                                ) {
                                    CategoryHeader(
                                        title = "MOST USED",
                                        isCollapsed = isMostUsedCollapsed,
                                        onToggle = { isMostUsedCollapsed = !isMostUsedCollapsed }
                                    )

                                    AnimatedVisibility(visible = !isMostUsedCollapsed) {
                                        val chunked = uiState.mostUsedApps.chunked(gridColumns)
                                        Column(
                                            verticalArrangement = Arrangement.spacedBy(itemSpacing),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = itemSpacing)
                                                .padding(top = 8.dp)
                                        ) {
                                            chunked.forEach { rowApps ->
                                                Row(
                                                    horizontalArrangement = Arrangement.spacedBy(itemSpacing),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    rowApps.forEach { app ->
                                                        Box(
                                                            modifier = Modifier.weight(1f),
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            AppItem(
                                                                app = app,
                                                                iconSize = iconSize,
                                                                showLabel = showLabels,
                                                                onClick = { viewModel.launchApp(app.packageName, context) },
                                                                onLongClick = { viewModel.setSelectedAppForDialog(app) },
                                                                isGlyphActive = (uiState.actionableAppsCount > 0) || (uiState.actionablePrivateAppsCount > 0)
                                                            )
                                                        }
                                                    }
                                                    repeat(gridColumns - rowApps.size) {
                                                        Spacer(modifier = Modifier.weight(1f))
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (uiState.mainGridItems.isNotEmpty()) {
                        item {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp),
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.5f)
                                ),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
                            ) {
                                Column(
                                    modifier = Modifier.padding(bottom = 12.dp)
                                ) {
                                    CategoryHeader(
                                        title = "",
                                        isCollapsed = isMainAppsCollapsed,
                                        onToggle = { isMainAppsCollapsed = !isMainAppsCollapsed }
                                    )

                                    AnimatedVisibility(visible = !isMainAppsCollapsed) {
                                        val chunked = uiState.mainGridItems.chunked(gridColumns)
                                        Column(
                                            verticalArrangement = Arrangement.spacedBy(itemSpacing),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = itemSpacing)
                                                .padding(top = 4.dp)
                                        ) {
                                            chunked.forEach { rowItems ->
                                                Row(
                                                    horizontalArrangement = Arrangement.spacedBy(itemSpacing),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    rowItems.forEach { item ->
                                                        Box(
                                                            modifier = Modifier.weight(1f),
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            when (item) {
                                                                is GridItem.App -> {
                                                                    AppItem(
                                                                        app = item.app,
                                                                        iconSize = iconSize,
                                                                        showLabel = showLabels,
                                                                        onClick = { viewModel.launchApp(item.app.packageName, context) },
                                                                        onLongClick = { viewModel.setSelectedAppForDialog(item.app) },
                                                                        isGlyphActive = (uiState.actionableAppsCount > 0) || (uiState.actionablePrivateAppsCount > 0)
                                                                    )
                                                                }
                                                                is GridItem.Group -> {
                                                                    if (item.id.startsWith("stack_")) {
                                                                        SwipableAppStack(
                                                                            apps = item.apps,
                                                                            iconSize = iconSize,
                                                                            showLabel = showLabels,
                                                                            onClick = { app -> viewModel.launchApp(app.packageName, context) },
                                                                            onLongClick = { selectedStackForDialog = item },
                                                                            onAppLongClick = { _ -> selectedStackForDialog = item },
                                                                            isGlyphActive = (uiState.actionableAppsCount > 0) || (uiState.actionablePrivateAppsCount > 0)
                                                                        )
                                                                    } else {
                                                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                                            StackedAppToggle(
                                                                                items = item.apps.asSequence().take(4).map { app ->
                                                                                    @Composable {
                                                                                        AppIcon(
                                                                                            info = app.applicationInfo,
                                                                                            size = iconSize / 2f,
                                                                                            grayscale = app.state == AppInfo.State.FROZEN
                                                                                        )
                                                                                    }
                                                                                }.toList(),
                                                                                isGlyphActive = item.apps.any { a -> 
                                                                                    a.packageName !in FraisData.closeAllProtectedApps && 
                                                                                    !a.isWhitelisted && 
                                                                                    a.state != AppInfo.State.FROZEN
                                                                                },
                                                                                onToggle = { viewModel.setSelectedGroup(item) },
                                                                                size = iconSize
                                                                            )
                                                                            item.title?.let {
                                                                                Text(it.uppercase(), style = MaterialTheme.typography.labelSmall, fontSize = 8.sp)
                                                                            }
                                                                        }
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    }
                                                    repeat(gridColumns - rowItems.size) {
                                                        Spacer(modifier = Modifier.weight(1f))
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
                

                
                item { Spacer(Modifier.height(16.dp)) }
            }
        }

        selectedStackForDialog?.let { current ->
            val liveGroup = (uiState.pinnedGridItems + uiState.mainGridItems)
                .filterIsInstance<GridItem.Group>()
                .find { it.id == current.id }

            if (liveGroup != null) {
                val isPinned = liveGroup.isPinned
                StackOptionsDialog(
                    group = liveGroup,
                    allApps = uiState.allApps,
                    isPinned = isPinned,
                    onDismiss = { selectedStackForDialog = null },
                    onAddApp = { pkg -> viewModel.addAppToStack(liveGroup.id, pkg) },
                    onRemoveApp = { pkg -> viewModel.removeAppFromStack(liveGroup.id, pkg) },
                    onSelectApp = { app -> viewModel.setSelectedAppForDialog(app) },
                    onTogglePin = { pin -> viewModel.setStackPinned(liveGroup.id, pin) },
                    onDeleteStack = { viewModel.deleteStack(liveGroup.id) }
                )
            } else {
                selectedStackForDialog = null
            }
        }
    }
}
