package com.khaled.frais.ui.home.viewmodel

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.khaled.frais.FraisApp.Companion.app
import com.khaled.frais.R
import com.khaled.frais.app.AppInfo
import com.khaled.frais.app.AppManager
import com.khaled.frais.app.FraisData
import com.khaled.frais.app.AppGrouper
import com.khaled.frais.features.timer.UnfreezeTimerManager
import com.khaled.frais.ui.NavigationMode
import com.khaled.frais.ui.components.GlyphState
import com.khaled.frais.utils.HPackages
import com.khaled.frais.utils.HShizuku
import com.khaled.frais.utils.HStorage
import com.khaled.frais.utils.HUI
import com.khaled.frais.utils.HUsage
import com.khaled.frais.utils.ShizukuHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import rikka.shizuku.Shizuku
import kotlin.time.Duration.Companion.milliseconds

enum class HomeNavigationMode { Home, Dialer }

class HomeViewModel(private val savedStateHandle: SavedStateHandle) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState(
        searchQuery = savedStateHandle.get<String>("search_query") ?: "",
    ))
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private val appsMutex = Mutex()

    private val _isPrivateSpaceAuthenticated = MutableStateFlow(value = false)
    val isPrivateSpaceAuthenticated: StateFlow<Boolean> = _isPrivateSpaceAuthenticated.asStateFlow()

    private val _isSearchActive = MutableStateFlow(savedStateHandle.get<Boolean>("is_search_active") ?: false)
    val isSearchActive = _isSearchActive.asStateFlow()

    private val _activeScreenIndex = MutableStateFlow(FraisData.activeScreen)
    val activeScreenIndex = _activeScreenIndex.asStateFlow()

    private val _navigationMode = MutableStateFlow(
        savedStateHandle.get<NavigationMode>("navigation_mode") ?: NavigationMode.Widgets,
    )
    val navigationMode = _navigationMode.asStateFlow()

    private val _homeNavigationMode = MutableStateFlow(HomeNavigationMode.Home)
    val homeNavigationMode = _homeNavigationMode.asStateFlow()

    fun setHomeNavigationMode(mode: HomeNavigationMode) {
        _homeNavigationMode.value = mode
    }

    private val _selectedGroup = MutableStateFlow<GridItem.Group?>(null)
    val selectedGroup = _selectedGroup.asStateFlow()

    private val _selectedAppForDialog = MutableStateFlow<AppInfo?>(null)
    val selectedAppForDialog = _selectedAppForDialog.asStateFlow()

    private val _goHomeEvent = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val goHomeEvent = _goHomeEvent.asSharedFlow()

    private var allAppsCached: List<AppInfo> = emptyList()

    init { refresh() }

    fun setSearchActive(active: Boolean) {
        _isSearchActive.value = active
        savedStateHandle["is_search_active"] = active
    }

    fun setActiveScreenIndex(index: Int) {
        _activeScreenIndex.value = index
        FraisData.activeScreen = index
    }

    fun setNavigationMode(mode: NavigationMode) {
        _navigationMode.value = mode
        savedStateHandle["navigation_mode"] = mode
    }

    fun setSelectedGroup(group: GridItem.Group?) { _selectedGroup.value = group }
    fun setSelectedAppForDialog(app: AppInfo?) { _selectedAppForDialog.value = app }

    fun triggerGoHome() { _goHomeEvent.tryEmit(Unit) }

    fun setPrivateSpaceAuthenticated(authenticated: Boolean) {
        _isPrivateSpaceAuthenticated.value = authenticated
        if (!authenticated) {
            val privateAppsToFreeze = allAppsCached.filter { it.isPrivate && (it.state != AppInfo.State.FROZEN) }
            if (privateAppsToFreeze.isNotEmpty()) setAppsFrozen(privateAppsToFreeze, f = true)
        }
        updateFilteredApps()
    }

    fun refresh(force: Boolean = false) {
        viewModelScope.launch(Dispatchers.IO) {
            appsMutex.withLock {
                if (force || allAppsCached.isEmpty()) {
                    _uiState.update { it.copy(isLoading = true) }
                    val pm = app.packageManager
                    val usageStats = HUsage.getUsageStats()
                    val installed = HPackages.getInstalledApplications()
                    
                    val launcherPkgs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        val flags = PackageManager.MATCH_DISABLED_COMPONENTS or 
                                   PackageManager.MATCH_UNINSTALLED_PACKAGES or 
                                   PackageManager.MATCH_DISABLED_UNTIL_USED_COMPONENTS
                        pm.queryIntentActivities(
                            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),
                            PackageManager.ResolveInfoFlags.of(flags.toLong())
                        ).asSequence()
                    } else {
                        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                            PackageManager.MATCH_DISABLED_COMPONENTS or 
                            PackageManager.MATCH_UNINSTALLED_PACKAGES or
                            PackageManager.MATCH_DISABLED_UNTIL_USED_COMPONENTS
                        } else {
                            @Suppress("DEPRECATION")
                            PackageManager.GET_DISABLED_COMPONENTS or PackageManager.GET_UNINSTALLED_PACKAGES
                        }
                        @Suppress("DEPRECATION")
                        pm.queryIntentActivities(
                            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),
                            flags
                        ).asSequence()
                    }.map { it.activityInfo.packageName }.toSet()

                    allAppsCached = installed
                        .filter { info -> info.packageName != app.packageName }
                        .map { info ->
                        async {
                            AppInfo(info, info.loadLabel(pm).toString()).apply {
                                description = try { info.loadDescription(pm)?.toString() } catch (_: Exception) { null }
                                lastUsed = HUsage.getLastUsedTime(packageName, usageStats)
                                usageTime = HUsage.getTotalForegroundTime(packageName, usageStats)
                                installTime = HPackages.getFirstInstallTime(packageName)
                                storageSize = HStorage.getAppSize(packageName)
                                isLaunchable = (packageName in launcherPkgs) || (pm.getLaunchIntentForPackage(packageName) != null)
                                updateIsGame()
                                updateSearchRaw()
                            }
                        }
                    }.awaitAll()

                    allAppsCached.forEach { appInfo ->
                        val isLauncher = listOf("launcher", "home", "setupwizard", "frais").any { appInfo.packageName.contains(it, ignoreCase = true) }
                        if (isLauncher && !appInfo.excludeMostUsed) appInfo.setExcludeMostUsed(value = true, save = false)
                    }
                    FraisData.saveApps()
                }
                updateFilteredAppsInternal()
            }
        }
    }

    fun updateFilteredApps() {
        viewModelScope.launch(Dispatchers.IO) {
            appsMutex.withLock {
                updateFilteredAppsInternal()
            }
        }
    }

    private fun updateFilteredAppsInternal() {
        val allApps = allAppsCached
        if (allApps.isEmpty() && !_uiState.value.isInitialLoad) return
        
        val groupByCategory = FraisData.groupByCategory

        allApps.forEach { it.updateState(); it.updateSearchRaw() }

        val showNonLaunchable = FraisData.showNonLaunchableApps
        val tenHoursMs = 10 * 60 * 60 * 1000L
        val mostUsedApps = allApps.asSequence()
            .filter { !it.isPrivate && (it.usageTime >= tenHoursMs) && !it.excludeMostUsed && (it.isLaunchable || showNonLaunchable) }
            .sortedWith(compareBy<AppInfo> { it.state == AppInfo.State.FROZEN }.thenByDescending { it.usageTime })
            .toList()
        
        allApps.forEach { appInfo ->
            if (appInfo.isTimerExpired && appInfo.state == AppInfo.State.FROZEN) {
                viewModelScope.launch(Dispatchers.IO) {
                    if (AppManager.setAppFrozen(appInfo.packageName, false)) {
                        appInfo.applicationInfo?.enabled = true
                        refresh()
                    }
                }
            }
            val tags = mutableListOf<Int>()
            if (appInfo in mostUsedApps) tags.add(FraisData.TAG_ID_MOST_USED)
            appInfo.autoTagIds = tags
            appInfo.updateSearchRaw()
        }

        val manualStacks = FraisData.manualStacks
        val handledPackages = manualStacks.flatMap { stack -> stack.packageNames.map { it.lowercase() } }.toSet()

        val appsPool = mutableListOf<AppInfo>()
        val privateApps = mutableListOf<AppInfo>()
        val games = mutableListOf<AppInfo>()
        val hiddenApps = mutableListOf<AppInfo>()

        allApps.forEach {
            if (it.isInstalled) {
                if (it.hiddenFromHome) {
                    hiddenApps.add(it)
                } else if (it.isLaunchable || showNonLaunchable) {
                    if (it.isPrivate) {
                        privateApps.add(it)
                    } else if (it.isGame) {
                        games.add(it)
                    } else {
                        appsPool.add(it)
                    }
                }
            }
        }

        val filterCounts = mutableMapOf<Int, Int>()
        val actionableCounts = mutableMapOf<Int, Int>()
        appsPool.forEach { appInfo ->
            appInfo.tagIds.forEach { tagId ->
                filterCounts[tagId] = (filterCounts[tagId] ?: 0) + (if (appInfo.state != AppInfo.State.FROZEN) 1 else 0)
                if (tagId != FraisData.TAG_ID_MOST_USED && appInfo.state != AppInfo.State.FROZEN && !appInfo.isWhitelisted) {
                    actionableCounts[tagId] = (actionableCounts[tagId] ?: 0) + 1
                }
            }
        }

        val filtersWithCounts = FraisData.tags.filter { it.id != FraisData.TAG_ID_MOST_USED }.map { tag ->
            FilterWithCount(tag, filterCounts[tag.id] ?: 0, actionableCounts[tag.id] ?: 0)
        }

        val matchesFilter = { a: AppInfo ->
            val systemMatch = if (FraisData.showSystemApps) true else !a.isSystemApp
            val launchableMatch = a.isLaunchable || showNonLaunchable
            systemMatch && launchableMatch
        }

        val systemAppsFilter = { a: AppInfo -> if (FraisData.showSystemApps) true else !a.isSystemApp }
        val launchableAppsFilter = { a: AppInfo -> a.isLaunchable || showNonLaunchable }

        val (finalPinnedItems, mainStackItems) = PinningManager.partitionGridItems(
            allApps = allApps.filter { !it.isPrivate },
            manualStacks = manualStacks,
            systemAppsFilter = systemAppsFilter,
            launchableAppsFilter = launchableAppsFilter
        )

        val nonStackedAppsPool = appsPool.filter { it.packageName.lowercase() !in handledPackages }
        val filteredApps = nonStackedAppsPool.filter(matchesFilter)
        
        val pinnedApps = sortApps(appsPool.filter { 
            it.packageName.lowercase() !in handledPackages && it.pinned && systemAppsFilter(it) && launchableAppsFilter(it)
        })
        
        val mostUsed = if (!groupByCategory) {
            mostUsedApps.filter { !it.isPrivate && systemAppsFilter(it) && it.packageName.lowercase() !in handledPackages } 
        } else emptyList()
        
        val otherApps = sortApps(filteredApps.filter { it !in pinnedApps && it !in mostUsed })

        val mainAutoGridItems = if (groupByCategory) {
            AppGrouper.groupAndSort(otherApps)
        } else {
            otherApps.map { GridItem.App(it) }
        }

        val finalMainItems = (mainStackItems + mainAutoGridItems).toMutableList()

        // Fix: Update currently selected group to reflect filtered changes
        _selectedGroup.value?.let { current ->
            val updated = (finalPinnedItems + finalMainItems)
                .filterIsInstance<GridItem.Group>()
                .find { it.id == current.id }
            if (updated != null) {
                _selectedGroup.value = updated
            } else if (current.id.startsWith("m_")) {
                // If the auto-generated group no longer exists, close it
                _selectedGroup.value = null
            }
        }

        val validApps = allApps.filter { 
            (it.isLaunchable || showNonLaunchable) && 
            (FraisData.showSystemApps || !it.isSystemApp) && 
            !it.isPrivate 
        }

        val totalValidCount = validApps.size
        val installedValidCount = allApps.count { (it.isLaunchable || showNonLaunchable) && !it.isPrivate }
        val systemValidCount = validApps.count { it.isSystemApp }
        val activeValidCount = validApps.count { a -> 
            a.state != AppInfo.State.FROZEN && 
            !a.isWhitelisted
        }
        val frozenValidCount = validApps.count { a -> 
            a.state == AppInfo.State.FROZEN
        }

        _uiState.update { state -> 
            state.copy(
                apps = sortApps(appsPool.filter { !it.isGame && !it.isPrivate }),
                privateApps = sortApps(privateApps),
                games = sortApps(games),
                filters = filtersWithCounts,
                isLoading = false,
                isShizukuAvailable = Shizuku.pingBinder() && (Shizuku.getBinder() != null),
                isShizukuPermissionGranted = Shizuku.pingBinder() && (Shizuku.getBinder() != null) && (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED),
                isUsagePermissionGranted = HUsage.isPermissionGranted(),
                totalPlayTime = games.sumOf { g -> g.usageTime },
                lastPlayedGame = games.filter { g -> g.lastUsed > 0 }.maxByOrNull { g -> g.lastUsed },
                favoriteGame = games.maxByOrNull { g -> g.usageTime }?.takeIf { g -> g.usageTime > 0 },
                suggestedForRemoval = games.filter { g -> (g.usageTime == 0L && g.installTime < (System.currentTimeMillis() - 2592000000L)) || (g.lastUsed > 0 && g.lastUsed < (System.currentTimeMillis() - 2592000000L)) }.sortedBy { g -> g.lastUsed },
                isTagAreaCollapsed = FraisData.homeTagsCollapsed,
                actionableAppsCount = activeValidCount,
                actionablePrivateAppsCount = privateApps.count { a -> a.state != AppInfo.State.FROZEN },
                totalUserAppsCount = installedValidCount,
                totalAppsCount = totalValidCount,
                systemAppsCount = systemValidCount,
                frozenAppsCount = frozenValidCount,
                runningServices = if (AppManager.checkService()) HShizuku.getRunningServices() else emptyList(),
                allApps = allApps.filter { (it.isLaunchable || showNonLaunchable) && !it.isPrivate },
                mostUsedApps = sortApps(mostUsed),
                hiddenApps = hiddenApps,
                pinnedGridItems = finalPinnedItems,
                mainGridItems = finalMainItems,
                isInitialLoad = false,
                isServiceRunning = AppManager.checkService(),
                groupByCategory = groupByCategory
            )
        }
    }

    private fun sortApps(apps: List<AppInfo>): List<AppInfo> {
        return apps.sortedWith(
            compareByDescending<AppInfo> { it.pinned }
                .thenByDescending { it.isNew }
                .thenBy { it.state == AppInfo.State.FROZEN }
                .thenByDescending { if (!it.excludeMostUsed) it.usageTime else 0L }
                .thenByDescending { it.usageTime }
                .thenBy { it.name.lowercase() }
        )
    }

    fun setSearchQuery(q: String) { _uiState.update { it.copy(searchQuery = q) }; savedStateHandle["search_query"] = q }

    fun triggerTransientGlyph(state: GlyphState) {
        viewModelScope.launch {
            _uiState.update { it.copy(transientGlyphState = state) }
            delay(2000.milliseconds)
            _uiState.update { it.copy(transientGlyphState = null) }
        }
    }

    fun launchApp(packageName: String, context: Context) {
        viewModelScope.launch(Dispatchers.IO) {
            val a = allAppsCached.find { it.packageName == packageName } ?: return@launch
            if (a.timerExpiresAt > 0L) {
                a.timerExpiresAt = 0L
            }
            if (!a.isLaunchable && a.state != AppInfo.State.FROZEN) {
                withContext(Dispatchers.Main) {
                    HUI.startActivity(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, HPackages.packageUri(packageName))
                }
                return@launch
            }
            if (a.state == AppInfo.State.FROZEN) {
                if (!ShizukuHelper.isShizukuGranted() && FraisData.workingMode.startsWith(FraisData.SHIZUKU)) {
                    withContext(Dispatchers.Main) {
                        ShizukuHelper.promptPermissionOrShowError(context, "UNFREEZE ${a.name.uppercase()}")
                    }
                    return@launch
                }
                if (!AppManager.setAppFrozen(packageName, false)) {
                    withContext(Dispatchers.Main) {
                        HUI.showToast(app.getString(R.string.operation_failed, a.name))
                    }
                    return@launch
                }
                a.applicationInfo?.enabled = true
                refresh()
            }
            if (FraisData.smartMappingLocation && isMappingApp(a)) {
                if (ShizukuHelper.isShizukuGranted()) {
                    HShizuku.setLocationEnabled(true)
                } else {
                    withContext(Dispatchers.Main) {
                        HUI.showToast("AUTO-LOCATION REQUIRES SHIZUKU PERMISSION")
                    }
                }
            }

            withContext(Dispatchers.Main) {
                if (a.isTimerExpired) {
                    val randomMessages = listOf(
                        "Haaa!",
                        "Hey! Open me!",
                        "Look who's back!",
                        "Finally! Welcome back!",
                        "Hey! You noticed me!",
                        "Boom! Let's do this!",
                        "Ready to go!"
                    )
                    HUI.showToast(randomMessages.random())
                }

                var intent: Intent? = null
                val start = System.currentTimeMillis()
                while (intent == null && System.currentTimeMillis() - start < 1000) {
                    intent = context.packageManager.getLaunchIntentForPackage(packageName)
                    if (intent == null) delay(50.milliseconds)
                }
                intent?.let { 
                    it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
                    context.startActivity(it) 
                } ?: HUI.showToast(R.string.activity_not_found)
            }
        }
    }

    fun setAppFrozen(a: AppInfo, f: Boolean, onResult: (Boolean) -> Unit = {}) {
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(isFreezing = true) }
            val s = AppManager.setAppFrozen(a.packageName, f)
            if (s) {
                if (f) UnfreezeTimerManager.onAppFrozen(a) else UnfreezeTimerManager.onAppUnfrozen(a)
                refresh()
            }
            _uiState.update { it.copy(isFreezing = false) }
            withContext(Dispatchers.Main) { onResult(s) }
        }
    }

    fun setAppsFrozen(apps: List<AppInfo>, f: Boolean, onResult: (String?) -> Unit = {}) {
        if (apps.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(isFreezing = true) }
            val r = AppManager.setListFrozen(f, *apps.toTypedArray())
            apps.forEach { a ->
                if (f) UnfreezeTimerManager.onAppFrozen(a) else UnfreezeTimerManager.onAppUnfrozen(a)
            }
            refresh()
            _uiState.update { it.copy(isFreezing = false) }
            withContext(Dispatchers.Main) { onResult(r) }
        }
    }

    fun createStack(apps: List<AppInfo>) {
        if (apps.size < 2) return
        val current = FraisData.manualStacks.toMutableList()
        val id = "stack_${System.currentTimeMillis()}"
        current.add(FraisData.StackMetadata(id, apps.map { it.packageName }, isPinned = false))
        FraisData.manualStacks = current
        refresh()
    }

    fun deleteStack(stackId: String) {
        val current = FraisData.manualStacks.toMutableList()
        current.removeAll { it.id == stackId }
        FraisData.manualStacks = current
        refresh()
    }

    fun addAppToStack(stackId: String, packageName: String) {
        val current = FraisData.manualStacks.toMutableList()
        val index = current.indexOfFirst { it.id == stackId }
        if (index != -1) {
            val oldStack = current[index]
            if (packageName !in oldStack.packageNames) {
                current[index] = oldStack.copy(packageNames = oldStack.packageNames + packageName)
                FraisData.manualStacks = current
                refresh()
            }
        }
    }

    fun recordAppSearch(packageName: String) {
        val appInfo = allAppsCached.find { it.packageName == packageName }
        if (appInfo != null) {
            appInfo.searchCount++
            updateFilteredApps()
        }
    }

    fun removeAppFromStack(stackId: String, packageName: String) {
        val current = FraisData.manualStacks.toMutableList()
        val index = current.indexOfFirst { it.id == stackId }
        if (index != -1) {
            val oldStack = current[index]
            val updatedPkgs = oldStack.packageNames.filter { it != packageName }
            if (updatedPkgs.size < 2) {
                current.removeAt(index)
            } else {
                current[index] = oldStack.copy(packageNames = updatedPkgs)
            }
            FraisData.manualStacks = current
            refresh()
        }
    }

    fun toggleAppPrivate(app: AppInfo) {
        app.isPrivate = !app.isPrivate
        if (app.isPrivate) {
            app.pinned = false
            val currentStacks = FraisData.manualStacks.toMutableList()
            val updatedStacks = currentStacks.mapNotNull { stack ->
                val updatedPkgs = stack.packageNames.filter { it != app.packageName }
                if (updatedPkgs.size >= 2) {
                    stack.copy(packageNames = updatedPkgs)
                } else null
            }
            FraisData.manualStacks = updatedStacks

            if (!_isPrivateSpaceAuthenticated.value && app.state != AppInfo.State.FROZEN) {
                setAppFrozen(app, true)
            }
        }
        FraisData.saveApps()
        updateFilteredApps()
    }

    fun setStackPinned(stackId: String, pinned: Boolean) {
        PinningManager.setStackPinned(stackId, pinned)
        refresh()
    }

    fun toggleAppPinned(app: AppInfo, pinned: Boolean) {
        app.pinned = pinned
        FraisData.saveApps()
        refresh()
    }

    fun clearFilters() {
        _uiState.update { it.copy(selectedFilters = emptySet()) }
        FraisData.lastSelectedTag = 0
        updateFilteredApps()
    }

    private fun isMappingApp(app: AppInfo): Boolean {
        val pkg = app.packageName.lowercase()
        val name = app.name.lowercase()
        val keywords = listOf("map", "maps", "navigation", "navi", "waze", "osmand", "sygic", "komoot", "garmin", "alltrails", "gps")
        return keywords.any { pkg.contains(it) || name.contains(it) }
    }
}
