package com.khaled.frais.ui.home

import androidx.compose.ui.zIndex

import androidx.compose.ui.platform.LocalDensity

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt

import androidx.compose.animation.*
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
import kotlinx.coroutines.flow.distinctUntilChanged
import me.zhanghai.compose.preference.rememberPreferenceState
import kotlin.time.Duration.Companion.seconds

@Composable
fun HomeScreen(
    viewModel: HomeViewModel = viewModel(),
    onScrollDirectionChange: (Boolean) -> Unit = {},
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()
    var selectedStackForDialog by remember { mutableStateOf<GridItem.Group?>(null) }
    var draggingApp by remember { mutableStateOf<AppInfo?>(null) }
    var dragSourceStackId by remember { mutableStateOf<String?>(null) }
    var dragStartRoot by remember { mutableStateOf(Offset.Zero) }
    var dragCurrentRoot by remember { mutableStateOf(Offset.Zero) }
    var dragOriginTopLeft by remember { mutableStateOf(Offset.Zero) }

    val appDropBounds = remember { mutableStateMapOf<String, Pair<AppInfo, Rect>>() }
    val stackDropBounds = remember { mutableStateMapOf<String, Rect>() }
    var pinnedDropBounds by remember { mutableStateOf<Rect?>(null) }
    var applicationsDropBounds by remember { mutableStateOf<Rect?>(null) }

    fun finishHomeDrag() {
        val app = draggingApp
        if (app == null) {
            dragSourceStackId = null
            return
        }

        val point = dragCurrentRoot
        val sourceStackId = dragSourceStackId

        if (sourceStackId != null && stackDropBounds[sourceStackId]?.contains(point) == true) {
            draggingApp = null
            dragSourceStackId = null
            return
        }

        val targetStackId = stackDropBounds.entries.firstOrNull { (id, bounds) ->
            id != sourceStackId && bounds.contains(point)
        }?.key

        if (targetStackId != null) {
            if (sourceStackId != null) {
                viewModel.moveAppToStack(sourceStackId, targetStackId, app.packageName)
            } else {
                viewModel.toggleAppPinned(app, false)
                viewModel.addAppToStack(targetStackId, app.packageName)
            }
        } else {
            val targetApp = appDropBounds.values.firstOrNull { (_, bounds) ->
                bounds.contains(point)
            }?.first?.takeUnless {
                it.packageName.equals(app.packageName, ignoreCase = true)
            }

            if (targetApp != null) {
                viewModel.createStackFromApp(
                    sourceStackId = sourceStackId,
                    sourcePackageName = app.packageName,
                    apps = listOf(app, targetApp)
                )
            } else {
                when {
                    pinnedDropBounds?.contains(point) == true && sourceStackId != null ->
                        viewModel.moveAppFromStack(sourceStackId, app, true)

                    applicationsDropBounds?.contains(point) == true && sourceStackId != null ->
                        viewModel.moveAppFromStack(sourceStackId, app, false)

                    pinnedDropBounds?.contains(point) == true && !app.pinned ->
                        viewModel.toggleAppPinned(app, true)

                    applicationsDropBounds?.contains(point) == true && app.pinned ->
                        viewModel.toggleAppPinned(app, false)
                }
            }
        }

        draggingApp = null
        dragSourceStackId = null
    }


    val gridColumnsPref by rememberPreferenceState(FraisData.GRID_COLUMNS, "4")
    val iconSizePref by rememberPreferenceState(FraisData.ICON_SIZE, "64")
    val iconSize = (iconSizePref.toFloatOrNull() ?: 64f).dp
    val showLabelsPref by rememberPreferenceState(FraisData.SHOW_LABELS, true)
    val leftHanded by rememberPreferenceState(FraisData.LEFT_HANDED, false)
    val spacingTypePref by rememberPreferenceState(FraisData.SPACING_TYPE, "comfortable")
    var isMostUsedCollapsed by rememberPreferenceState("home_most_used_collapsed", false)
    var isMainAppsCollapsed by rememberPreferenceState(FraisData.MAIN_APPS_COLLAPSED, false)

    val listState = rememberLazyListState()

    LaunchedEffect(listState) {
        var previousIndex = listState.firstVisibleItemIndex
        var previousOffset = listState.firstVisibleItemScrollOffset

        snapshotFlow {
            listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset
        }.distinctUntilChanged().collect { (index, offset) ->
            val scrollingDown = index > previousIndex ||
                (index == previousIndex && offset > previousOffset)

            val scrollingUp = index < previousIndex ||
                (index == previousIndex && offset < previousOffset)

            if (scrollingDown) {
                onScrollDirectionChange(true)
            } else if (scrollingUp) {
                onScrollDirectionChange(false)
            }

            previousIndex = index
            previousOffset = offset
        }
    }

    val density = LocalDensity.current
    val rootCoordinates = remember { mutableStateOf<LayoutCoordinates?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { rootCoordinates.value = it }
    ) {
        val direction = if (leftHanded) LayoutDirection.Ltr else LayoutDirection.Rtl
        CompositionLocalProvider(LocalLayoutDirection provides direction) {
            val gridColumns = (gridColumnsPref.toIntOrNull() ?: 4).coerceAtLeast(1)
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

            val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(
                    top = 8.dp,
                    bottom = 120.dp + navBarBottom
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize()
            ) {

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
                                    .onGloballyPositioned { pinnedDropBounds = it.boundsInRoot() }
                                    .padding(horizontal = 8.dp),
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.5f)
                                ),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = itemSpacing, vertical = 12.dp)
                                ) {
                                    val chunked = uiState.pinnedGridItems.chunked(gridColumns).reversed()
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(itemSpacing),
                                        modifier = Modifier.fillMaxWidth()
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
                                                                val coordinates = remember(item.app.packageName) {
                                                                    mutableStateOf<LayoutCoordinates?>(null)
                                                                }

                                                                FavoriteAppItem(
                                                                    app = item.app,
                                                                    modifier = Modifier
                                                                        .onGloballyPositioned { coordinates.value = it; appDropBounds[item.app.packageName.lowercase()] = item.app to it.boundsInRoot() }
                                                                        .homeDragGesture(
                                                                            key = item.app.packageName,
                                                                            toRoot = { offset ->
                                                                                coordinates.value?.localToRoot(offset) ?: offset
                                                                            },
                                                                            onLongPress = { viewModel.setSelectedAppForDialog(item.app) },
                                                                            onDragStart = { position ->
                                                                                draggingApp = item.app
                                                                                dragSourceStackId = null
                                                                                dragCurrentRoot = position
                                                                            },
                                                                            onDrag = { position ->
                                                                                dragCurrentRoot = position
                                                                            },
                                                                            onDragEnd = { finishHomeDrag() }
                                                                        ),
                                                                    iconSize = iconSize,
                                                                    showLabel = showLabels,
                                                                    onClick = {
                                                                        viewModel.launchApp(item.app.packageName, context)
                                                                    },
                                                                    onLongClick = {
                                                                        viewModel.setSelectedAppForDialog(item.app)
                                                                    },
                                                                    isGlyphActive = (uiState.actionableAppsCount > 0) ||
                                                                        (uiState.actionablePrivateAppsCount > 0),
                                                                    enableLongClick = false
                                                                )
                                                            }
                                                            is GridItem.Group -> {
                                                                if (item.id.startsWith("stack_")) {
                                                                    val stackCoords = remember(item.id) { mutableStateOf<LayoutCoordinates?>(null) }
                                                                    val previewApp = item.apps.firstOrNull()
                                                                    Box(
                                                                        modifier = Modifier
                                                                            .onGloballyPositioned { stackCoords.value = it; stackDropBounds[item.id] = it.boundsInRoot() }
                                                                            .homeDragGesture(
                                                                                key = item.id,
                                                                                enabled = false,
                                                                                toRoot = { offset ->
                                                                                    stackCoords.value?.localToRoot(offset) ?: offset
                                                                                },
                                                                                onLongPress = { selectedStackForDialog = item },
                                                                                onDragStart = { position ->
                                                                                    val app = previewApp ?: return@homeDragGesture
                                                                                    dragStartRoot = position
                                                                                    dragCurrentRoot = position
                                                                                    draggingApp = app
                                                                                },
                                                                                onDrag = { position ->
                                                                                    dragCurrentRoot = position
                                                                                },
                                                                                onDragEnd = {
                                                                                    draggingApp = null
                                                                                }
                                                                            )
                                                                    ) {
                                                                    FavoriteSwipableAppStack(
                                                                        apps = item.apps,
                                                                        iconSize = iconSize,
                                                                        showLabel = showLabels,
                                                                        onClick = { app -> viewModel.launchApp(app.packageName, context) },
                                                                        onLongClick = { selectedStackForDialog = item },
                                                                        onAppLongClick = { selectedStackForDialog = item },
                                                                        isGlyphActive = (uiState.actionableAppsCount > 0) || (uiState.actionablePrivateAppsCount > 0),
                                                                        enableLongClick = false,
                                                                        enableStackLongClick = true,
                                                                        onAppDragStart = { app, position ->
                                                                            dragStartRoot = position
                                                                            dragCurrentRoot = position
                                                                            draggingApp = app
                                                                            dragSourceStackId = item.id
                                                                        },
                                                                        onAppDrag = { position ->
                                                                            dragCurrentRoot = position
                                                                        },
                                                                        onAppDragEnd = { finishHomeDrag() }
                                                                    )
                                                                    }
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

                                    AnimatedVisibility(
                                        visible = !isMostUsedCollapsed,
                                        enter = fadeIn() + expandVertically(),
                                        exit = fadeOut() + shrinkVertically()
                                    ) {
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
                                    .onGloballyPositioned { applicationsDropBounds = it.boundsInRoot() }
                                    .padding(horizontal = 8.dp),
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.5f)
                                ),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
                            ) {
                                Column(
                                    modifier = Modifier.padding(bottom = 16.dp)
                                ) {
                                    CategoryHeader(
                                        title = "APPLICATIONS",
                                        isCollapsed = isMainAppsCollapsed,
                                        onToggle = { isMainAppsCollapsed = !isMainAppsCollapsed }
                                    )

                                    AnimatedVisibility(
                                        visible = !isMainAppsCollapsed,
                                        enter = fadeIn() + expandVertically(),
                                        exit = fadeOut() + shrinkVertically()
                                    ) {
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
                                                                    val coordinates = remember(item.app.packageName) {
                                                                        mutableStateOf<LayoutCoordinates?>(null)
                                                                    }

                                                                    AppItem(
                                                                        app = item.app,
                                                                        modifier = Modifier
                                                                            .onGloballyPositioned { coordinates.value = it; appDropBounds[item.app.packageName.lowercase()] = item.app to it.boundsInRoot() }
                                                                            .homeDragGesture(
                                                                                key = item.app.packageName,
                                                                                toRoot = { offset ->
                                                                                    coordinates.value?.localToRoot(offset) ?: offset
                                                                                },
                                                                                onLongPress = { viewModel.setSelectedAppForDialog(item.app) },
                                                                                onDragStart = { position ->
                                                                                    val itemCoords = coordinates.value
                                                                                    val rootCoords = rootCoordinates.value
                                                                                    val halfPx = with(density) { (iconSize / 2f).toPx() }
                                                                                    dragOriginTopLeft = if (itemCoords != null && rootCoords != null) {
                                                                                        rootCoords.localPositionOf(itemCoords, Offset.Zero)
                                                                                    } else {
                                                                                        position - Offset(halfPx, halfPx)
                                                                                    }
                                                                                    dragStartRoot = position
                                                                                    dragCurrentRoot = position
                                                                                    draggingApp = item.app
                                                                                dragSourceStackId = null
                                                                                },
                                                                                onDrag = { position ->
                                                                                    dragCurrentRoot = position
                                                                                },
                                                                                onDragEnd = { finishHomeDrag() }
                                                                            ),
                                                                        iconSize = iconSize,
                                                                        showLabel = showLabels,
                                                                        onClick = {
                                                                            viewModel.launchApp(item.app.packageName, context)
                                                                        },
                                                                        onLongClick = {
                                                                            viewModel.setSelectedAppForDialog(item.app)
                                                                        },
                                                                        isGlyphActive = (uiState.actionableAppsCount > 0) ||
                                                                            (uiState.actionablePrivateAppsCount > 0),
                                                                        enableLongClick = false
                                                                    )
                                                                }
                                                                is GridItem.Group -> {
                                                                    if (item.id.startsWith("stack_")) {
                                                                        val stackCoords = remember(item.id) { mutableStateOf<LayoutCoordinates?>(null) }
                                                                        val previewApp = item.apps.firstOrNull()
                                                                        Box(
                                                                            modifier = Modifier
                                                                                .onGloballyPositioned { stackCoords.value = it; stackDropBounds[item.id] = it.boundsInRoot() }
                                                                                .homeDragGesture(
                                                                                    key = item.id,
                                                                                    enabled = false,
                                                                                    toRoot = { offset ->
                                                                                        stackCoords.value?.localToRoot(offset) ?: offset
                                                                                    },
                                                                                    onLongPress = { selectedStackForDialog = item },
                                                                                    onDragStart = { position ->
                                                                                        val app = previewApp ?: return@homeDragGesture
                                                                                        dragStartRoot = position
                                                                                        dragCurrentRoot = position
                                                                                        draggingApp = app
                                                                                    },
                                                                                    onDrag = { position ->
                                                                                        dragCurrentRoot = position
                                                                                    },
                                                                                    onDragEnd = {
                                                                                        draggingApp = null
                                                                                    }
                                                                                )
                                                                        ) {
                                                                        SwipableAppStack(
                                                                            apps = item.apps,
                                                                            iconSize = iconSize,
                                                                            showLabel = showLabels,
                                                                            onClick = { app -> viewModel.launchApp(app.packageName, context) },
                                                                            onLongClick = { selectedStackForDialog = item },
                                                                            onAppLongClick = { selectedStackForDialog = item },
                                                                            isGlyphActive = (uiState.actionableAppsCount > 0) || (uiState.actionablePrivateAppsCount > 0),
                                                                            enableLongClick = false,
                                                                            enableStackLongClick = true,
                                                                            onAppDragStart = { app, position ->
                                                                                dragStartRoot = position
                                                                                dragCurrentRoot = position
                                                                                draggingApp = app
                                                                                dragSourceStackId = item.id
                                                                            },
                                                                            onAppDrag = { position ->
                                                                                dragCurrentRoot = position
                                                                            },
                                                                            onAppDragEnd = { finishHomeDrag() }
                                                                        )
                                                                        }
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

                item { Spacer(Modifier.height(24.dp)) }
            }
        }

        draggingApp?.let { app ->
            val rootTopLeft = rootCoordinates.value?.localToRoot(Offset.Zero) ?: Offset.Zero
            val localPos = dragCurrentRoot - rootTopLeft
            val halfPx = with(density) { (iconSize / 2f).toPx() }
            Box(
                modifier = Modifier
                    .zIndex(20f)
                    .offset {
                        IntOffset(
                            x = (localPos.x - halfPx).roundToInt(),
                            y = (localPos.y - halfPx).roundToInt()
                        )
                    }
                    .size(iconSize)
            ) {
                AppIcon(
                    info = app.applicationInfo,
                    size = iconSize,
                    grayscale = app.state == AppInfo.State.FROZEN,
                    isWhitelisted = app.isWhitelisted
                )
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
