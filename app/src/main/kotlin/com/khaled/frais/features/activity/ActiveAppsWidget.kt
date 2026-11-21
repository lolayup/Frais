package com.khaled.frais.features.activity

import android.provider.Settings
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.gestures.DraggableAnchors
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.anchoredDraggable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.khaled.frais.app.AppInfo
import com.khaled.frais.app.FraisData
import com.khaled.frais.features.timer.UnfreezeTimerManager
import com.khaled.frais.ui.components.AppIcon
import com.khaled.frais.ui.components.adaptiveColor
import com.khaled.frais.ui.components.readability
import com.khaled.frais.ui.components.readabilityShadow
import com.khaled.frais.ui.home.components.AppOptionsDialog
import com.khaled.frais.ui.home.viewmodel.HomeViewModel
import com.khaled.frais.ui.theme.NothingRed
import com.khaled.frais.utils.HPackages
import com.khaled.frais.utils.HUI
import kotlin.math.abs
import kotlin.math.roundToInt

enum class DragDirection { Up, Center, Down }

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ActiveAppsWidget(
    homeViewModel: HomeViewModel,
    activeAppViewModel: ActiveAppViewModel = viewModel()
) {
    val uiState by homeViewModel.uiState.collectAsState()
    val activeApps by activeAppViewModel.activeApps.collectAsState()
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    var showProtectedDialog by remember { mutableStateOf(false) }
    var selectedAppForDialog by remember { mutableStateOf<AppInfo?>(null) }

    LaunchedEffect(uiState.allApps) {
        if (uiState.allApps.isNotEmpty()) {
            activeAppViewModel.startMonitoring(uiState.allApps)
        }
    }

    var collapsingBySwipe by remember { mutableStateOf(false) }
    val widgetVisible = activeApps.isNotEmpty() && !collapsingBySwipe

    LaunchedEffect(activeApps.size) {
        if (activeApps.isNotEmpty()) {
            collapsingBySwipe = false
        }
    }

    AnimatedVisibility(
        visible = widgetVisible,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically(animationSpec = tween(500, easing = FastOutSlowInEasing)) + fadeOut()
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                ) {
                    items(activeApps, key = { it.appInfo.packageName }) { activeApp ->
                        ActiveAppWindow(
                            activeApp = activeApp,
                            onClick = { homeViewModel.launchApp(activeApp.appInfo.packageName, context) },
                            onLongClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                selectedAppForDialog = activeApp.appInfo
                            },
                            onSwipeUp = { 
                                activeAppViewModel.removeAppLocally(activeApp.appInfo.packageName)
                                homeViewModel.setAppFrozen(activeApp.appInfo, true)
                                HUI.showToast("FROZEN ${activeApp.appInfo.name.uppercase()}")
                            },
                            onSwipeDown = {
                                activeAppViewModel.removeAppLocally(activeApp.appInfo.packageName)
                                val app = activeApp.appInfo
                                app.whitelisted = !app.whitelisted
                                homeViewModel.updateFilteredApps()
                                HUI.showToast(if (app.whitelisted) "TRUSTED ${app.name.uppercase()}" else "UNTRUSTED ${app.name.uppercase()}")
                            },
                            isLastApp = activeApps.size == 1,
                            onLastAppDismissing = { collapsingBySwipe = true }
                        )
                    }
                }
            }
        }
    }

    if (showProtectedDialog) {
        ProtectedAppsDialog(
            allApps = uiState.allApps,
            onDismiss = { showProtectedDialog = false }
        )
    }

    if (selectedAppForDialog != null) {
        AppOptionsDialog(
            app = selectedAppForDialog!!,
            viewModel = homeViewModel,
            onDismiss = { selectedAppForDialog = null },
            onUpdate = { homeViewModel.updateFilteredApps() },
            onFreezeToggle = { appInfo, frozen ->
                selectedAppForDialog = null
                homeViewModel.setAppFrozen(appInfo, frozen) { success ->
                    HUI.showToast(
                        if (success) (if (frozen) "FROZEN ${appInfo.name}" else "UNFROZEN ${appInfo.name}") 
                        else "FAILED TO ${if (frozen) "FREEZE" else "UNFREEZE"} ${appInfo.name}"
                    )
                }
            },
            onDetails = { appInfo ->
                HUI.startActivity(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, HPackages.packageUri(appInfo.packageName))
                selectedAppForDialog = null
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ActiveAppWindow(
    activeApp: ActiveApp,
    onClick: () -> Unit,
    onLongClick: () -> Unit = {},
    onSwipeUp: () -> Unit,
    onSwipeDown: () -> Unit,
    isLastApp: Boolean = false,
    onLastAppDismissing: () -> Unit = {}
) {
    val backgroundColor = activeApp.dominantColor
    val isLight = backgroundColor.luminance() > 0.5f
    val borderColor = if (isLight) Color.Black.copy(alpha = 0.1f) else Color.White.copy(alpha = 0.15f)
    val density = LocalDensity.current
    val decaySpec = rememberSplineBasedDecay<Float>()

    val anchoredDraggableState = remember {
        AnchoredDraggableState(
            initialValue = DragDirection.Center,
            positionalThreshold = { distance: Float -> distance * 0.4f },
            velocityThreshold = { with(density) { 100.dp.toPx() } },
            snapAnimationSpec = spring(stiffness = Spring.StiffnessMediumLow),
            decayAnimationSpec = decaySpec
        )
    }

    SideEffect {
        anchoredDraggableState.updateAnchors(
            DraggableAnchors {
                DragDirection.Up at with(density) { -150.dp.toPx() }
                DragDirection.Center at 0f
                DragDirection.Down at with(density) { 150.dp.toPx() }
            }
        )
    }

    LaunchedEffect(anchoredDraggableState.targetValue) {
        if (anchoredDraggableState.targetValue != DragDirection.Center && isLastApp) {
            onLastAppDismissing()
        }
    }

    LaunchedEffect(anchoredDraggableState.currentValue) {
        when (anchoredDraggableState.currentValue) {
            DragDirection.Up -> onSwipeUp()
            DragDirection.Down -> onSwipeDown()
            DragDirection.Center -> {}
        }
    }

    Column(
        horizontalAlignment = Alignment.Start,
        modifier = Modifier
            .width(88.dp)
            .offset {
                IntOffset(
                    x = 0,
                    y = anchoredDraggableState.offset.takeIf { !it.isNaN() }?.roundToInt() ?: 0
                )
            }
            .anchoredDraggable(
                state = anchoredDraggableState,
                orientation = Orientation.Vertical
            )
            .alpha(
                if (anchoredDraggableState.offset.isNaN()) 1f 
                else (1f - (abs(anchoredDraggableState.offset) / with(density) { 150.dp.toPx() })).coerceIn(0f, 1f)
            )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.9f)
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = onLongClick
                ),
            shape = MaterialTheme.shapes.medium,
            color = backgroundColor.copy(alpha = 0.15f),
            border = BorderStroke(1.dp, borderColor)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    backgroundColor.copy(alpha = 0.3f),
                                    backgroundColor.copy(alpha = 0.05f)
                                )
                            )
                        )
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .background(backgroundColor.copy(alpha = 0.2f))
                        .align(Alignment.TopCenter)
                )
                
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    AppIcon(
                        info = activeApp.appInfo.applicationInfo,
                        size = 36.dp
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .border(
                            width = 0.5.dp,
                            color = Color.White.copy(alpha = 0.1f),
                            shape = MaterialTheme.shapes.medium
                        )
                )
            }
        }
        
        Spacer(Modifier.height(2.dp))
        
        Text(
            text = activeApp.appInfo.name.uppercase(),
            style = MaterialTheme.typography.labelSmall.readability(),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Start,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp)
        )

        val unfrozenDurationMs = UnfreezeTimerManager.getUnfrozenDurationMs(activeApp.appInfo)
        if (unfrozenDurationMs > 0L) {
            Text(
                text = UnfreezeTimerManager.formatDuration(unfrozenDurationMs),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                fontSize = 8.sp,
                maxLines = 1,
                textAlign = TextAlign.Start,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp)
            )
        }
    }
}

@Composable
fun ProtectedAppsDialog(
    allApps: List<AppInfo>,
    onDismiss: () -> Unit
) {
    var protectedApps by remember { mutableStateOf(FraisData.closeAllProtectedApps) }
    var searchQuery by remember { mutableStateOf("") }
    
    val filteredApps = remember(allApps, searchQuery) {
        allApps.filter { it.isLaunchable && (searchQuery.isEmpty() || it.name.contains(searchQuery, ignoreCase = true)) }
            .sortedBy { it.name.lowercase() }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("PROTECTED FROM CLOSE ALL", style = MaterialTheme.typography.labelMedium) },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("SEARCH...", style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.extraSmall,
                    singleLine = true
                )
                
                Spacer(Modifier.height(16.dp))
                
                Box(modifier = Modifier.heightIn(max = 300.dp)) {
                    LazyColumn {
                        items(filteredApps) { app ->
                            val isProtected = app.packageName in protectedApps
                            ListItem(
                                headlineContent = { Text(app.name.uppercase(), style = MaterialTheme.typography.labelSmall) },
                                leadingContent = { AppIcon(info = app.applicationInfo, size = 32.dp) },
                                trailingContent = {
                                    Checkbox(
                                        checked = isProtected,
                                        onCheckedChange = { checked ->
                                            val newSet = protectedApps.toMutableSet()
                                            if (checked) newSet.add(app.packageName) else newSet.remove(app.packageName)
                                            protectedApps = newSet
                                            FraisData.closeAllProtectedApps = newSet
                                        }
                                    )
                                },
                                modifier = Modifier.clickable {
                                    val newSet = protectedApps.toMutableSet()
                                    if (!isProtected) newSet.add(app.packageName) else newSet.remove(app.packageName)
                                    protectedApps = newSet
                                    FraisData.closeAllProtectedApps = newSet
                                }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("DONE") }
        },
        shape = MaterialTheme.shapes.extraSmall
    )
}
