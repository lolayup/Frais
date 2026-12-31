package com.khaled.frais.ui

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.LauncherApps
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Handler
import android.os.Looper
import android.os.UserHandle
import com.khaled.frais.utils.AppIconCache
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import me.zhanghai.compose.preference.rememberPreferenceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.viewmodel.compose.viewModel
import com.khaled.frais.app.AppManager
import com.khaled.frais.features.faces.NotificationHubWidget
import com.khaled.frais.features.faces.TopWidgetContainer
import com.khaled.frais.features.faces.WidgetPage
import com.khaled.frais.ui.components.SearchPopup
import com.khaled.frais.ui.games.GamesLauncherScreen
import com.khaled.frais.ui.home.HomeScreen
import com.khaled.frais.ui.home.viewmodel.HomeViewModel
import com.khaled.frais.ui.home.viewmodel.HomeNavigationMode
import com.khaled.frais.ui.dialer.DialerScreen
import com.khaled.frais.ui.dialer.DialerKeypad
import com.khaled.frais.ui.dialer.CallInterfaceScreen
import com.khaled.frais.services.CallManager
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.Add
import com.khaled.frais.features.faces.AddWidgetDialog
import com.khaled.frais.ui.private.PrivateSpaceScreen
import com.khaled.frais.ui.settings.SettingsScreen
import com.khaled.frais.ui.theme.AppTheme
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import kotlin.time.Duration.Companion.milliseconds

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import com.khaled.frais.ui.components.QuickOrbitOverlay
import com.khaled.frais.ui.components.QuickOrbitMath
import com.khaled.frais.utils.HUI

import com.khaled.frais.ui.components.nothingNoise
import com.khaled.frais.ui.components.PlatformBackdrop
import com.khaled.frais.ui.components.layerBackdrop
import com.khaled.frais.ui.components.liquidGlass
import com.khaled.frais.ui.components.rememberBackdrop
import com.khaled.frais.ui.components.LoadingOverlay
import com.khaled.frais.ui.components.MediaArtworkBackground
import com.khaled.frais.utils.HMedia

import androidx.compose.foundation.shape.CircleShape
import androidx.activity.compose.BackHandler
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.Alignment
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.khaled.frais.app.AppInfo
import com.khaled.frais.features.faces.AutoMediaGlyphWidget
import com.khaled.frais.app.FraisData
import com.khaled.frais.ui.theme.NothingRed
import com.khaled.frais.ui.components.NothingDivider
import com.khaled.frais.ui.components.AppIcon
import com.khaled.frais.ui.home.components.AppOptionsDialog
import com.khaled.frais.ui.home.components.GroupFloatingWidget
import com.khaled.frais.utils.HIcon
import com.khaled.frais.utils.HPackages
import android.provider.Settings
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.ContentScale
import androidx.palette.graphics.Palette
import com.khaled.frais.ui.theme.LocalWallpaperInfo
import com.khaled.frais.ui.theme.WallpaperInfo
import kotlinx.coroutines.delay
import me.zhanghai.compose.preference.rememberPreferenceState
import rikka.shizuku.Shizuku

enum class SettingsState { Closed, Compact, Expanded }
enum class NavigationMode { Private, Widgets }

@Composable
fun FraisMainUI(
    homeViewModel: HomeViewModel = viewModel(),
) {
    val context = LocalContext.current
    val uiState by homeViewModel.uiState.collectAsState()
    val isPrivateSpaceAuthenticated by homeViewModel.isPrivateSpaceAuthenticated.collectAsState()

    DisposableEffect(Unit) {
        val permissionListener = Shizuku.OnRequestPermissionResultListener { _, _ ->
            homeViewModel.refresh(force = false)
        }
        val binderReceivedListener = Shizuku.OnBinderReceivedListener {
            homeViewModel.refresh(force = false)
        }
        val binderDeadListener = Shizuku.OnBinderDeadListener {
            homeViewModel.refresh(force = false)
        }

        Shizuku.addRequestPermissionResultListener(permissionListener)
        Shizuku.addBinderReceivedListener(binderReceivedListener)
        Shizuku.addBinderDeadListener(binderDeadListener)

        val packageReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                intent?.data?.schemeSpecificPart?.let { pkg ->
                    AppIconCache.invalidatePackage(pkg)
                }
                homeViewModel.refresh(force = true)
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addDataScheme("package")
        }
        context.registerReceiver(packageReceiver, filter)

        val launcherApps = context.applicationContext.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps
        val launcherAppsCallback = object : LauncherApps.Callback() {
            override fun onPackageRemoved(packageName: String, user: UserHandle) {
                AppIconCache.invalidatePackage(packageName)
                homeViewModel.refresh(force = true)
            }

            override fun onPackageAdded(packageName: String, user: UserHandle) {
                AppIconCache.invalidatePackage(packageName)
                homeViewModel.refresh(force = true)
            }

            override fun onPackageChanged(packageName: String, user: UserHandle) {
                AppIconCache.invalidatePackage(packageName)
                homeViewModel.refresh(force = true)
            }

            override fun onPackagesAvailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) {
                packageNames.forEach { AppIconCache.invalidatePackage(it) }
                homeViewModel.refresh(force = true)
            }

            override fun onPackagesUnavailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) {
                packageNames.forEach { AppIconCache.invalidatePackage(it) }
                homeViewModel.refresh(force = true)
            }
        }
        runCatching {
            launcherApps?.registerCallback(launcherAppsCallback, Handler(Looper.getMainLooper()))
        }

        onDispose {
            Shizuku.removeRequestPermissionResultListener(permissionListener)
            Shizuku.removeBinderReceivedListener(binderReceivedListener)
            Shizuku.removeBinderDeadListener(binderDeadListener)
            context.unregisterReceiver(packageReceiver)
            runCatching {
                launcherApps?.unregisterCallback(launcherAppsCallback)
            }
        }
    }

    val appTheme by rememberPreferenceState(
        FraisData.APP_THEME,
        FraisData.THEME_BLACK,
    )

    val grainIntensity by rememberPreferenceState(
        FraisData.GRAIN_INTENSITY,
        0.1f
    )

    val wallpaperUri by rememberPreferenceState(
        FraisData.WALLPAPER_URI,
        ""
    )

    val mediaState by HMedia.mediaState.collectAsState()
    val mediaPalette by com.khaled.frais.features.media.MediaAppIdentityManager.mediaPalette.collectAsState()
    val mediaBgBlurEnabled by rememberPreferenceState(
        FraisData.MEDIA_BG_BLUR_ENABLED,
        true
    )
    val mediaBgBlurIntensity by rememberPreferenceState(
        FraisData.MEDIA_BG_BLUR_INTENSITY,
        0.8f
    )
    val mediaBgSaturation by rememberPreferenceState(
        FraisData.MEDIA_BG_SATURATION,
        1.0f
    )

    var wallpaperBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isWallpaperLight by remember { mutableStateOf(false) }

    LaunchedEffect(wallpaperUri) {
        if (wallpaperUri.isNotEmpty()) {
            withContext(Dispatchers.IO) {
                val bitmap = try {
                    val inputStream = context.contentResolver.openInputStream(wallpaperUri.toUri())
                    BitmapFactory.decodeStream(inputStream)
                } catch (_: Exception) {
                    null
                }

                bitmap?.let {
                    val palette = Palette.from(it).generate()

                    val dominantColor = palette.getDominantColor(android.graphics.Color.WHITE)
                    val luminance = Color(dominantColor).luminance()

                    withContext(Dispatchers.Main) {
                        wallpaperBitmap = it
                        isWallpaperLight = luminance > 0.5f
                    }
                }
            }
        } else {
            wallpaperBitmap = null
            isWallpaperLight = false
        }
    }

    val screens = remember {
        listOf(
            Screen.Home,
            Screen.PrivateSpace,
            Screen.Games
        )
    }

    val isSearchActive by homeViewModel.isSearchActive.collectAsState()
    val activeScreenIndex by homeViewModel.activeScreenIndex.collectAsState()
    val navigationMode by homeViewModel.navigationMode.collectAsState()
    val homeNavigationMode by homeViewModel.homeNavigationMode.collectAsState()
    val selectedGroup by homeViewModel.selectedGroup.collectAsState()
    val selectedAppForDialog by homeViewModel.selectedAppForDialog.collectAsState()

    var settingsState by remember { mutableStateOf(SettingsState.Closed) }
    var showAddWidgetDialog by remember { mutableStateOf(false) }

    var isQuickOrbitActive by remember { mutableStateOf(false) }
    var quickOrbitSelectedIndex by remember { mutableStateOf<Int?>(null) }
    var showNumpadSheet by remember { mutableStateOf(false) }
    val quickOrbitApps by remember(uiState.allApps, isPrivateSpaceAuthenticated) {
        derivedStateOf {
            uiState.allApps.asSequence()
                .filter { !it.pinned && (!it.isPrivate || isPrivateSpaceAuthenticated) && (it.isLaunchable || FraisData.showNonLaunchableApps) }
                .sortedWith(
                    compareByDescending<AppInfo> { it.searchCount }
                        .thenByDescending { it.lastUsed }
                        .thenBy { it.name.lowercase() }
                )
                .take(5)
                .toList()
        }
    }


    LaunchedEffect(uiState.actionableAppsCount, isPrivateSpaceAuthenticated) {
        val newState = when {
            isPrivateSpaceAuthenticated -> HIcon.IconState.SECURED
            uiState.actionableAppsCount > 0 -> HIcon.IconState.AWAKE
            else -> HIcon.IconState.SLEEP
        }
        HIcon.setPendingIconState(newState)
    }


    LaunchedEffect(isSearchActive) {
        if (!isSearchActive) {
            homeViewModel.setSearchQuery("")
        }
    }

    val pagerState = rememberPagerState(
        initialPage = activeScreenIndex.coerceIn(0, screens.lastIndex),
    ) { screens.size }
    val coroutineScope = rememberCoroutineScope()


    LaunchedEffect(pagerState.settledPage) {
        homeViewModel.setActiveScreenIndex(pagerState.settledPage)
    }

    val homePageIndex = screens.indexOf(Screen.Home)


    LaunchedEffect(Unit) {
        homeViewModel.goHomeEvent.collect {

            if (selectedAppForDialog != null) homeViewModel.setSelectedAppForDialog(null)
            if (selectedGroup != null) homeViewModel.setSelectedGroup(null)
            if (isSearchActive) homeViewModel.setSearchActive(active = false)
            if (settingsState != SettingsState.Closed) settingsState = SettingsState.Closed

            if (pagerState.currentPage != homePageIndex) {
                coroutineScope.launch {
                    pagerState.animateScrollToPage(homePageIndex)
                }
            }
        }
    }


    BackHandler(enabled = true) {
        when {
            selectedAppForDialog != null -> homeViewModel.setSelectedAppForDialog(null)
            selectedGroup != null -> homeViewModel.setSelectedGroup(null)
            isSearchActive -> homeViewModel.setSearchActive(active = false)
            settingsState == SettingsState.Expanded -> settingsState = SettingsState.Compact
            settingsState == SettingsState.Compact -> settingsState = SettingsState.Closed
            pagerState.currentPage != homePageIndex -> {
                coroutineScope.launch { pagerState.animateScrollToPage(homePageIndex) }
            }
            else -> {


            }
        }
    }

    val currentScreen = screens[pagerState.currentPage.coerceIn(0, screens.lastIndex)]
    var hideDockOnScroll by rememberPreferenceState(FraisData.HIDE_DOCK_ON_SCROLL, true)
    var isDockVisible by remember { mutableStateOf(true) }

    LaunchedEffect(currentScreen, homeNavigationMode, hideDockOnScroll) {
        isDockVisible = true
    }

    val backdrop = rememberBackdrop()

    val isMediaBgActive = mediaBgBlurEnabled && mediaState.isPlaying && mediaState.artwork != null
    val mediaArtLuminance = mediaPalette?.artLuminance ?: 0.2f

    val scrimAlpha = when (appTheme) {
        FraisData.THEME_BLACK -> 0.70f
        FraisData.THEME_DARK -> 0.55f
        else -> 0.45f
    }

    val effectiveMediaLuminance = mediaArtLuminance * (1f - scrimAlpha)
    val isMediaBgLight = isMediaBgActive && (effectiveMediaLuminance > 0.45f)

    val effectiveWallpaperLight = if (isMediaBgActive) isMediaBgLight else isWallpaperLight
    val hasBackground = wallpaperUri.isNotEmpty() || isMediaBgActive

    AppTheme(appTheme = appTheme) {
        CompositionLocalProvider(
            LocalWallpaperInfo provides WallpaperInfo(
                hasWallpaper = hasBackground,
                isLight = effectiveWallpaperLight
            )
        ) {
            Box(modifier = Modifier.fillMaxSize()) {

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .layerBackdrop(backdrop)
            ) {

                wallpaperBitmap?.let {
                    Image(
                        bitmap = it.asImageBitmap(),
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                }


                MediaArtworkBackground(
                    artwork = mediaState.artwork,
                    isPlaying = mediaState.isPlaying,
                    modifier = Modifier.fillMaxSize(),
                    enabled = mediaBgBlurEnabled,
                    blurIntensity = mediaBgBlurIntensity,
                    saturation = mediaBgSaturation,
                    appTheme = appTheme
                )

                val isMediaBgActive = mediaBgBlurEnabled && mediaPalette != null

                Scaffold(
                    containerColor = if (isMediaBgActive) Color.Transparent else Color.Black,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    topBar = {
                        Column(
                            modifier = Modifier
                                .background(if (isMediaBgActive) Color.Transparent else Color.Black)
                                .statusBarsPadding()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Box(modifier = Modifier.weight(1f)) {
                                    if (isSearchActive) {
                                        val isDialerActive = currentScreen == Screen.Home && homeNavigationMode == HomeNavigationMode.Dialer
                                        SearchPopup(
                                            viewModel = homeViewModel,
                                            isDialerSearch = isDialerActive,
                                            onClose = { homeViewModel.setSearchActive(active = false) }
                                        )
                                    } else if (currentScreen != Screen.PrivateSpace || (currentScreen == Screen.PrivateSpace && navigationMode == NavigationMode.Widgets)) {
                                        TopWidgetContainer(
                                            isLoading = uiState.isLoading,
                                            isFreezing = uiState.isFreezing,
                                            transientState = uiState.transientGlyphState,
                                            currentFilter = when {
                                                currentScreen == Screen.Home && homeNavigationMode == HomeNavigationMode.Dialer -> "DIALER"
                                                currentScreen == Screen.Home -> null
                                                currentScreen == Screen.Games -> "GAMING HUB"
                                                currentScreen == Screen.PrivateSpace -> if (navigationMode == NavigationMode.Widgets) "FACES HUB" else "SECURE AREA"
                                                else -> "SECURE AREA"
                                            },
                                            appCount = uiState.totalUserAppsCount,
                                            isPrivateAuthenticated = isPrivateSpaceAuthenticated,
                                            filterAppCount = when {
                                                currentScreen == Screen.Home && homeNavigationMode == HomeNavigationMode.Dialer -> 0
                                                currentScreen == Screen.Home -> {
                                                    uiState.apps.count { app ->
                                                        if (FraisData.showSystemApps) true else !app.isSystemApp
                                                    }
                                                }
                                                currentScreen == Screen.Games -> uiState.games.size
                                                else -> uiState.privateApps.size
                                            },
                                            actionableAppsCount = uiState.actionableAppsCount,
                                            actionablePrivateAppsCount = uiState.actionablePrivateAppsCount,
                                            totalAppCount = uiState.totalAppsCount,
                                            totalFilterCount = uiState.filters.size,
                                            systemAppsCount = uiState.systemAppsCount,
                                            frozenAppsCount = uiState.frozenAppsCount,
                                            showStatusInfo = (currentScreen == Screen.Home)
                                        )
                                    }
                                }

                                if ((currentScreen == Screen.PrivateSpace) && isPrivateSpaceAuthenticated) {
                                    IconButton(
                                        onClick = {
                                            homeViewModel.setPrivateSpaceAuthenticated(false)
                                            HUI.showToast("PRIVATE SPACE LOCKED")
                                        },
                                        modifier = Modifier.padding(end = 16.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Lock,
                                            contentDescription = "Lock",
                                            tint = NothingRed
                                        )
                                    }
                                }
                            }

                            NothingDivider()
                        }
                    }
                ) { innerPadding ->
                    Box(modifier = Modifier.padding(innerPadding).fillMaxSize()) {

                        HorizontalPager(
                            state = pagerState,
                            modifier = Modifier
                                .fillMaxSize()
                                .clipToBounds(),
                            beyondViewportPageCount = 1,
                            userScrollEnabled = true,
                            overscrollEffect = null
                        ) { page ->
                            Box(
                                modifier = Modifier.fillMaxSize()
                            ) {
                                when (screens[page]) {
                                    Screen.Home -> {
                                        AnimatedContent(
                                            targetState = homeNavigationMode,
                                            transitionSpec = {
                                                if (targetState == HomeNavigationMode.Dialer) {
                                                    (slideInVertically(animationSpec = tween(350, easing = FastOutSlowInEasing)) { height -> height } + fadeIn()) togetherWith
                                                    (slideOutVertically(animationSpec = tween(350, easing = FastOutSlowInEasing)) { height -> -height } + fadeOut())
                                                } else {
                                                    (slideInVertically(animationSpec = tween(350, easing = FastOutSlowInEasing)) { height -> -height } + fadeIn()) togetherWith
                                                    (slideOutVertically(animationSpec = tween(350, easing = FastOutSlowInEasing)) { height -> height } + fadeOut())
                                                }.using(SizeTransform(clip = false))
                                            },
                                            label = "home_dialer_slide"
                                        ) { targetMode ->
                                            if (targetMode == HomeNavigationMode.Home) {
                                                HomeScreen(
                                                    viewModel = homeViewModel,
                                                    onScrollDirectionChange = { scrollingDown ->
                                                        if (currentScreen == Screen.Home && hideDockOnScroll) {
                                                            isDockVisible = !scrollingDown
                                                        }
                                                    }
                                                )
                                            } else {
                                                DialerScreen(
                                                    onScrollDirectionChange = { scrollingDown ->
                                                        if (
                                                            currentScreen == Screen.Home &&
                                                            homeNavigationMode == HomeNavigationMode.Dialer &&
                                                            hideDockOnScroll
                                                        ) {
                                                            isDockVisible = !scrollingDown
                                                        }
                                                    }
                                                )
                                            }
                                        }
                                    }
                                    Screen.Games -> GamesLauncherScreen(homeViewModel)
                                    Screen.PrivateSpace -> {
                                        AnimatedContent(
                                            targetState = navigationMode,
                                            transitionSpec = {
                                                if (targetState == NavigationMode.Widgets) {
                                                    (slideInVertically(animationSpec = tween(350, easing = FastOutSlowInEasing)) { height -> height } + fadeIn()) togetherWith
                                                    (slideOutVertically(animationSpec = tween(350, easing = FastOutSlowInEasing)) { height -> -height } + fadeOut())
                                                } else {
                                                    (slideInVertically(animationSpec = tween(350, easing = FastOutSlowInEasing)) { height -> -height } + fadeIn()) togetherWith
                                                    (slideOutVertically(animationSpec = tween(350, easing = FastOutSlowInEasing)) { height -> height } + fadeOut())
                                                }.using(SizeTransform(clip = false))
                                            },
                                            label = "private_widget_slide"
                                        ) { targetMode ->
                                            if (targetMode == NavigationMode.Private) {
                                                PrivateSpaceScreen(homeViewModel)
                                            } else {
                                                WidgetPage()
                                            }
                                        }
                                    }
                                    else -> {}
                                }
                            }
                        }
                    }
                }
            }




            if (settingsState != SettingsState.Closed) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectTapGestures {
                                if (settingsState != SettingsState.Closed) settingsState = SettingsState.Closed
                            }
                        }
                )
            }


            LaunchedEffect(uiState.actionablePrivateAppsCount) {
                if (uiState.actionablePrivateAppsCount > 0) {
                    homeViewModel.setPrivateSpaceAuthenticated(true)
                }
            }



            SettingsSheet(
                state = settingsState,
                viewModel = homeViewModel,
                onStateChange = { settingsState = it }
            )

            if (showAddWidgetDialog) {
                AddWidgetDialog(onDismiss = { showAddWidgetDialog = false })
            }


            QuickOrbitOverlay(
                isActive = isQuickOrbitActive,
                apps = quickOrbitApps,
                selectedIndex = quickOrbitSelectedIndex,
                modifier = Modifier.zIndex(2.5f)
            )


            AnimatedVisibility(
                visible = !hideDockOnScroll || isDockVisible,
                modifier = Modifier.align(Alignment.BottomCenter),
                enter = slideInVertically(
                    animationSpec = tween(220, easing = FastOutSlowInEasing)
                ) { it } + fadeIn(animationSpec = tween(180)),
                exit = slideOutVertically(
                    animationSpec = tween(220, easing = FastOutSlowInEasing)
                ) { it } + fadeOut(animationSpec = tween(180))
            ) {
                Box(
                    modifier = Modifier
                        .padding(bottom = 32.dp)
                        .navigationBarsPadding()
                        .pointerInput(Unit) {
                        detectVerticalDragGestures { _, dragAmount ->
                            if (dragAmount < -30f && pagerState.currentPage == 1) {
                                coroutineScope.launch { pagerState.animateScrollToPage(0) }
                            }
                        }
                    }
            ) {
                CompactDock(
                    currentScreen = currentScreen,
                    navigationMode = navigationMode,
                    onNavigationModeChange = { homeViewModel.setNavigationMode(it) },
                    homeNavigationMode = homeNavigationMode,
                    onHomeNavigationModeChange = { homeViewModel.setHomeNavigationMode(it) },
                    onScreenSelect = { screen ->
                        coroutineScope.launch {
                            val targetScreen = if (screen == Screen.Widgets) Screen.PrivateSpace else screen
                            pagerState.animateScrollToPage(screens.indexOf(targetScreen))
                        }
                    },
                    onSettingsClick = { settingsState = SettingsState.Compact },
                    onSearchClick = {
                        homeViewModel.setSearchActive(!isSearchActive)
                    },
                    onAddWidgetClick = {
                        showAddWidgetDialog = true
                    },
                    onNumpadClick = {
                        showNumpadSheet = true
                    },
                    orbitApps = quickOrbitApps,
                    onQuickOrbitStart = {
                        isQuickOrbitActive = true
                        quickOrbitSelectedIndex = null
                    },
                    onQuickOrbitSlotChange = { slot ->
                        val prev = quickOrbitSelectedIndex
                        quickOrbitSelectedIndex = slot
                        prev
                    },
                    onQuickOrbitEnd = {
                        val selected = quickOrbitSelectedIndex
                        isQuickOrbitActive = false
                        quickOrbitSelectedIndex = null
                        if (selected != null) {
                            quickOrbitApps.getOrNull(selected)?.let { appToLaunch ->
                                homeViewModel.launchApp(appToLaunch.packageName, context)
                            }
                        }
                    },
                    onQuickOrbitCancel = {
                        isQuickOrbitActive = false
                        quickOrbitSelectedIndex = null
                    },
                    viewModel = homeViewModel,
                    isPrivateAuthenticated = isPrivateSpaceAuthenticated,
                    backdrop = backdrop
                )
                }
            }


            LoadingOverlay(isVisible = uiState.isInitialLoad)

            val iconSizePref by rememberPreferenceState(FraisData.ICON_SIZE, "64")
            val iconSize = (iconSizePref.toFloatOrNull() ?: 64f).dp
            val showLabels by rememberPreferenceState(FraisData.SHOW_LABELS, true)

            AnimatedVisibility(
                visible = selectedGroup != null,
                enter = fadeIn() + scaleIn(initialScale = 0.9f),
                exit = fadeOut() + scaleOut(targetScale = 0.9f)
            ) {
                selectedGroup?.let { group ->
                    GroupFloatingWidget(
                        title = group.title,
                        apps = group.apps,
                        viewModel = homeViewModel,
                        iconSize = iconSize,
                        showLabels = showLabels,
                        onDismiss = { homeViewModel.setSelectedGroup(null) },
                        onAppLongClick = { homeViewModel.setSelectedAppForDialog(it) }
                    )
                }
            }

            if (selectedAppForDialog != null) {
                AppOptionsDialog(
                    app = selectedAppForDialog!!,
                    viewModel = homeViewModel,
                    onDismiss = { homeViewModel.setSelectedAppForDialog(null) },
                    onUpdate = { homeViewModel.updateFilteredApps() },
                    onFreezeToggle = { app, frozen ->
                        homeViewModel.setSelectedAppForDialog(null)
                        homeViewModel.setAppFrozen(app, frozen) { success ->
                            HUI.showToast(if (success) (if (frozen) "FROZEN ${app.name}" else "UNFROZEN ${app.name}") else "FAILED TO ${if (frozen) "FREEZE" else "UNFREEZE"} ${app.name}")
                        }
                    },
                    onDetails = {
                        HUI.startActivity(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, HPackages.packageUri(it.packageName))
                        homeViewModel.setSelectedAppForDialog(null)
                    }
                )
            }

            @OptIn(ExperimentalMaterial3Api::class)
            if (showNumpadSheet) {
                val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
                var enteredNumber by remember { mutableStateOf("") }
                ModalBottomSheet(
                    onDismissRequest = { showNumpadSheet = false },
                    sheetState = sheetState,
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(
                        topStart = 28.dp,
                        topEnd = 28.dp,
                        bottomEnd = 0.dp,
                        bottomStart = 0.dp
                    ),
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        DialerKeypad(
                            enteredNumber = enteredNumber,
                            onDigitClick = { enteredNumber += it },
                            onDeleteClick = { if (enteredNumber.isNotEmpty()) enteredNumber = enteredNumber.dropLast(1) },
                            onCallClick = {
                                if (enteredNumber.isNotBlank()) {
                                    CallManager.startCallByNumber(enteredNumber, context)
                                    enteredNumber = ""
                                    showNumpadSheet = false
                                }
                            },
                            onPasteNumber = { pasted ->
                                enteredNumber = pasted
                            },
                            onClearClick = {
                                enteredNumber = ""
                            }
                        )
                    }
                }
            }

            val activeCall by CallManager.activeCall.collectAsState()
            val isInCall = CallManager.isCallingActive || activeCall != null
            val isExpanded = CallManager.isCallScreenExpanded

            if (isInCall && isExpanded) {
                Box(modifier = Modifier.fillMaxSize().zIndex(100f)) {
                    CallInterfaceScreen(
                        contact = CallManager.outgoingContact,
                        onEndCall = { CallManager.endCall() }
                    )
                }
            }
        }
    }
}
}

@Composable
fun CompactDock(
    currentScreen: Screen,
    navigationMode: NavigationMode,
    onNavigationModeChange: (NavigationMode) -> Unit,
    homeNavigationMode: HomeNavigationMode,
    onHomeNavigationModeChange: (HomeNavigationMode) -> Unit,
    onScreenSelect: (Screen) -> Unit,
    onSettingsClick: () -> Unit,
    onSearchClick: () -> Unit,
    onAddWidgetClick: () -> Unit,
    onNumpadClick: () -> Unit = {},
    orbitApps: List<AppInfo>,
    onQuickOrbitStart: () -> Unit,
    onQuickOrbitSlotChange: (Int?) -> Int?,
    onQuickOrbitEnd: () -> Unit,
    onQuickOrbitCancel: () -> Unit,
    viewModel: HomeViewModel,
    isPrivateAuthenticated: Boolean,
    backdrop: PlatformBackdrop
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {

        Surface(
            onClick = onSettingsClick,
            color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.5f),
            shape = CircleShape,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
            modifier = Modifier.size(48.dp)
                .offset(y = 5.dp)
                .liquidGlass(backdrop)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = "Settings",
                    modifier = Modifier.size(21.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Box(
            modifier = Modifier
                .width(1.dp)
                .height(24.dp)
                .background(
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                    CircleShape
                )
        )


        Surface(
            color = Color.Transparent,
            shape = CircleShape,
            modifier = Modifier.height(56.dp).liquidGlass(backdrop)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val dockSlots = listOf(Screen.Games, Screen.PrivateSpace, Screen.Home)
                val haptics = LocalHapticFeedback.current

                dockSlots.forEach { slot ->
                    val isHomeSlot = slot == Screen.Home
                    val isSecondarySlot = slot == Screen.PrivateSpace
                    val isSelected = currentScreen == slot
                    val isDialerActive = currentScreen == Screen.Home && homeNavigationMode == HomeNavigationMode.Dialer

                    val scaleTarget = if (isSelected || (isDialerActive && (isHomeSlot || isSecondarySlot))) {
                        if (isDialerActive) 1.28f else 1.15f
                    } else 1f
                    val scale by animateFloatAsState(
                        targetValue = scaleTarget,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioLowBouncy,
                            stiffness = Spring.StiffnessLow
                        ),
                        label = "icon_scale"
                    )
                    val jumpOffset by animateDpAsState(
                        targetValue = if (isSelected) (-3).dp else 0.dp,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessLow
                        ),
                        label = "icon_jump"
                    )

                    Box(
                        modifier = Modifier
                            .offset(y = jumpOffset)
                            .graphicsLayer(scaleX = scale, scaleY = scale)
                            .pointerInput(isHomeSlot, homeNavigationMode, isSecondarySlot, navigationMode) {
                                if (isHomeSlot || isSecondarySlot) {
                                    var totalDragY = 0f
                                    var swipeHandled = false

                                    detectVerticalDragGestures(
                                        onDragStart = {
                                            totalDragY = 0f
                                            swipeHandled = false
                                        },
                                        onVerticalDrag = { change, dragAmount ->
                                            change.consume()
                                            totalDragY += dragAmount

                                            // Either direction triggers the same action.
                                            if (!swipeHandled &&
                                                kotlin.math.abs(totalDragY) >= 32f
                                            ) {
                                                swipeHandled = true

                                                if (isHomeSlot) {
                                                    val targetMode = if (
                                                        homeNavigationMode == HomeNavigationMode.Dialer
                                                    ) {
                                                        HomeNavigationMode.Home
                                                    } else {
                                                        HomeNavigationMode.Dialer
                                                    }
                                                    onHomeNavigationModeChange(targetMode)
                                                } else if (isSecondarySlot) {
                                                    val targetMode = if (
                                                        navigationMode == NavigationMode.Private
                                                    ) {
                                                        NavigationMode.Widgets
                                                    } else {
                                                        NavigationMode.Private
                                                    }
                                                    onNavigationModeChange(targetMode)
                                                }

                                                if (!isSelected) {
                                                    onScreenSelect(slot)
                                                }
                                            }
                                        }
                                    )
                                }
                            }
                            .clickable {
                                if (isDialerActive && isSecondarySlot) {
                                    onNumpadClick()
                                } else {
                                    onScreenSelect(slot)
                                }
                            }
                            .pointerInput(isDialerActive) {
                                detectTapGestures(
                                    onTap = {
                                        if (isDialerActive && isSecondarySlot) {
                                            onNumpadClick()
                                        } else {
                                            onScreenSelect(slot)
                                        }
                                    },
                                    onLongPress = {
                                        if (isSecondarySlot && !isDialerActive) {
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            val locked = AppManager.lockScreen
                                            if (!locked) {
                                                HUI.showToast("Lock requires Shizuku/Dhizuku working mode")
                                            }
                                        }
                                    }
                                )
                            }
                            .padding(horizontal = 18.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        AnimatedContent(
                            targetState = when {
                                isDialerActive && isSecondarySlot -> "dialpad"
                                isHomeSlot -> homeNavigationMode
                                isSecondarySlot -> navigationMode
                                else -> slot
                            },
                            transitionSpec = {
                                if (targetState is HomeNavigationMode || targetState is NavigationMode) {
                                    if (targetState == HomeNavigationMode.Dialer || targetState == NavigationMode.Widgets) {
                                        slideInVertically { height -> height } + fadeIn() togetherWith
                                                slideOutVertically { height -> -height } + fadeOut()
                                    } else {
                                        slideInVertically { height -> -height } + fadeIn() togetherWith
                                                slideOutVertically { height -> height } + fadeOut()
                                    }.using(SizeTransform(clip = false))
                                } else {
                                    fadeIn() togetherWith fadeOut()
                                }
                            },
                            label = "dock_icon_mode"
                        ) { target ->
                            val icon = when (target) {
                                "dialpad" -> Icons.Default.Dialpad
                                is HomeNavigationMode -> if (target == HomeNavigationMode.Dialer) Icons.Default.Phone else Icons.Default.Home
                                is NavigationMode -> if (target == NavigationMode.Private) {
                                    if (isPrivateAuthenticated) Icons.Default.LockOpen else Icons.Default.Lock
                                } else Icons.Default.Widgets
                                is Screen -> target.icon
                                else -> Icons.Default.Home
                            }

                            val tint = when {
                                isSecondarySlot && target == NavigationMode.Private && isPrivateAuthenticated -> NothingRed
                                isSelected -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.secondary
                            }

                            val indicatorWidth by animateDpAsState(
                                targetValue = if (isSelected) 8.dp else 0.dp,
                                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                                label = "indicator_width"
                            )

                            val iconSize = if (isDialerActive && (isHomeSlot || isSecondarySlot)) 22.dp else 19.dp

                            val notifications by com.khaled.frais.features.notifications.HNotificationHub.notifications.collectAsState()
                            val hasNotifications = notifications.isNotEmpty()

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Box(contentAlignment = Alignment.TopEnd) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        modifier = Modifier.size(iconSize),
                                        tint = tint
                                    )
                                    if (isSecondarySlot && target == NavigationMode.Widgets && hasNotifications) {
                                        Box(
                                            modifier = Modifier
                                                .size(6.dp)
                                                .background(NothingRed, CircleShape)
                                        )
                                    }
                                }

                                Spacer(Modifier.height(3.dp))

                                Box(
                                    modifier = Modifier
                                        .size(width = indicatorWidth, height = 3.dp)
                                        .background(
                                            color = if (isSelected) {
                                                if (isSecondarySlot && target == NavigationMode.Private && isPrivateAuthenticated) NothingRed else MaterialTheme.colorScheme.primary
                                            } else Color.Transparent,
                                            shape = CircleShape
                                        )
                                )
                            }
                        }
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .width(1.dp)
                .height(24.dp)
                .background(
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                    CircleShape
                )
        )


        val haptics = LocalHapticFeedback.current
        val density = LocalDensity.current
        val activationRadiusPx = with(density) { 24.dp.toPx() }

        val isFacesActive = currentScreen == Screen.PrivateSpace && navigationMode == NavigationMode.Widgets

        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.5f),
            shape = CircleShape,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
            modifier = Modifier
                .size(48.dp)
                .offset(y = 5.dp)
                .liquidGlass(backdrop)
                .pointerInput(orbitApps, isFacesActive) {
                    detectTapGestures(
                        onTap = {
                            if (isFacesActive) {
                                onAddWidgetClick()
                            } else {
                                onSearchClick()
                            }
                        }
                    )
                }
                .let { mod ->
                    if (!isFacesActive) {
                        mod.pointerInput(orbitApps) {
                            var accumulatedOffset = Offset.Zero
                            detectDragGesturesAfterLongPress(
                                onDragStart = {
                                    accumulatedOffset = Offset.Zero
                                    onQuickOrbitStart()
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    accumulatedOffset += dragAmount
                                    val slot = QuickOrbitMath.calculateSelectedIndex(
                                        accumulatedOffset,
                                        orbitApps.size,
                                        activationRadiusPx
                                    )
                                    val prevSlot = onQuickOrbitSlotChange(slot)
                                    if (slot != prevSlot && slot != null) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                },
                                onDragEnd = {
                                    onQuickOrbitEnd()
                                },
                                onDragCancel = {
                                    onQuickOrbitCancel()
                                }
                            )
                        }
                    } else mod
                }
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = if (isFacesActive) Icons.Default.Add else Icons.Default.Search,
                    contentDescription = if (isFacesActive) "Add Widget" else "Search",
                    modifier = Modifier.size(21.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun SettingsSheet(
    state: SettingsState,
    viewModel: HomeViewModel,
    onStateChange: (SettingsState) -> Unit
) {
    val grainIntensity by rememberPreferenceState(
        FraisData.GRAIN_INTENSITY,
        0.1f
    )

    val wallpaperUri by rememberPreferenceState(
        FraisData.WALLPAPER_URI,
        ""
    )

    val progress by animateFloatAsState(
        targetValue = when (state) {
            SettingsState.Closed -> 0f
            SettingsState.Compact -> 0.6f
            SettingsState.Expanded -> 1f
        },
        animationSpec = spring(
            stiffness = Spring.StiffnessLow,
            dampingRatio = Spring.DampingRatioNoBouncy
        ),
        label = "progress"
    )

    if (state != SettingsState.Closed) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {

                    translationY = (1f - progress) * size.height




                    val scaleX = 0.4f + (progress * 0.6f)
                    this.scaleX = scaleX


                    transformOrigin = TransformOrigin(0.5f, 1f)
                }
                .pointerInput(state) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        if (dragAmount.y < -20 && state == SettingsState.Compact) {
                            onStateChange(SettingsState.Expanded)
                        } else if (dragAmount.y > 20 && state == SettingsState.Expanded) {
                            onStateChange(SettingsState.Compact)
                        } else if (dragAmount.y > 50 && state == SettingsState.Compact) {
                            onStateChange(SettingsState.Closed)
                        }
                    }
                }
                .zIndex(2f),
            color = if (wallpaperUri.isNotEmpty()) Color.Transparent else MaterialTheme.colorScheme.background,
            shape = MaterialTheme.shapes.large,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (wallpaperUri.isNotEmpty()) Modifier.background(MaterialTheme.colorScheme.background.copy(alpha = 0.85f))
                        else Modifier
                    )
                    .nothingNoise(grainIntensity)
            ) {
                SettingsScreen(viewModel = viewModel)


                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 12.dp)
                        .width(40.dp)
                        .height(4.dp)
                        .background(MaterialTheme.colorScheme.outlineVariant, CircleShape)
                        .alpha(if (progress > 0.95f) 0.5f else 1f)
                )
            }
        }
    }
}
