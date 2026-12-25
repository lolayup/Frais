package com.khaled.frais.features.pinning

import com.khaled.frais.app.AppInfo
import com.khaled.frais.app.FraisData
import com.khaled.frais.ui.home.viewmodel.GridItem
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID





object AppStackManager {

    private val stackMutex = Mutex()





    suspend fun createStack(apps: List<AppInfo>) {
        if (apps.size < 2) return
        stackMutex.withLock {
            val current = FraisData.manualStacks.toMutableList()
            val id = "stack_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}"
            val shouldPin = apps.any { it.pinned }
            if (shouldPin) {
                apps.forEach { it.pinned = false }
            }
            current.add(FraisData.StackMetadata(id, apps.map { it.packageName }, isPinned = shouldPin))
            FraisData.manualStacks = current
        }
    }




    suspend fun deleteStack(stackId: String) {
        stackMutex.withLock {
            val current = FraisData.manualStacks.toMutableList()
            current.removeAll { it.id == stackId }
            FraisData.manualStacks = current
        }
    }




    suspend fun addAppToStack(stackId: String, packageName: String) {
        stackMutex.withLock {
            val current = FraisData.manualStacks.toMutableList()
            val index = current.indexOfFirst { it.id == stackId }
            if (index != -1) {
                val oldStack = current[index]
                if (packageName !in oldStack.packageNames) {
                    current[index] = oldStack.copy(packageNames = oldStack.packageNames + packageName)
                    FraisData.manualStacks = current
                }
            }
        }
    }




    suspend fun removeAppFromStack(stackId: String, packageName: String) {
        stackMutex.withLock {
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
            }
        }
    }

    suspend fun moveAppFromStack(stackId: String, app: AppInfo, pinned: Boolean) {
        stackMutex.withLock {
            val current = FraisData.manualStacks.toMutableList()
            val index = current.indexOfFirst { it.id == stackId }

            if (index != -1) {
                val stack = current[index]
                val remaining = stack.packageNames.filterNot {
                    it.equals(app.packageName, ignoreCase = true)
                }

                if (remaining.size < 2) current.removeAt(index)
                else current[index] = stack.copy(packageNames = remaining)

                FraisData.manualStacks = current
            }

            app.pinned = pinned
            FraisData.saveApps()
        }
    }

    suspend fun createStackFromApp(
        sourceStackId: String?,
        sourcePackageName: String,
        apps: List<AppInfo>
    ) {
        val uniqueApps = apps.distinctBy { it.packageName.lowercase() }
        if (uniqueApps.size < 2) return

        stackMutex.withLock {
            val current = FraisData.manualStacks.toMutableList()

            if (sourceStackId != null) {
                val sourceIndex = current.indexOfFirst { it.id == sourceStackId }

                if (sourceIndex != -1) {
                    val source = current[sourceIndex]
                    val remaining = source.packageNames.filterNot {
                        it.equals(sourcePackageName, ignoreCase = true)
                    }

                    if (remaining.size < 2) current.removeAt(sourceIndex)
                    else current[sourceIndex] = source.copy(packageNames = remaining)
                }
            }

            val id = "stack_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}"
            val shouldPin = uniqueApps.any { it.pinned }

            if (shouldPin) {
                uniqueApps.forEach { it.pinned = false }
            }

            current.add(
                FraisData.StackMetadata(
                    id,
                    uniqueApps.map { it.packageName },
                    isPinned = shouldPin
                )
            )

            FraisData.manualStacks = current
            FraisData.saveApps()
        }
    }

    suspend fun moveAppToStack(
        sourceStackId: String,
        targetStackId: String,
        packageName: String
    ) {
        if (sourceStackId == targetStackId) return

        stackMutex.withLock {
            val current = FraisData.manualStacks.toMutableList()
            val targetIndex = current.indexOfFirst { it.id == targetStackId }
            if (targetIndex == -1) return@withLock

            val target = current[targetIndex]
            if (packageName !in target.packageNames) {
                current[targetIndex] = target.copy(
                    packageNames = target.packageNames + packageName
                )
            }

            val sourceIndex = current.indexOfFirst { it.id == sourceStackId }
            if (sourceIndex != -1) {
                val source = current[sourceIndex]
                val remaining = source.packageNames.filterNot {
                    it.equals(packageName, ignoreCase = true)
                }

                if (remaining.size < 2) current.removeAt(sourceIndex)
                else current[sourceIndex] = source.copy(packageNames = remaining)
            }

            FraisData.manualStacks = current
        }
    }




    suspend fun handleAppPrivateToggled(app: AppInfo) {
        if (app.isPrivate) {
            app.pinned = false
            stackMutex.withLock {
                val currentStacks = FraisData.manualStacks.toMutableList()
                val updatedStacks = currentStacks.mapNotNull { stack ->
                    val updatedPkgs = stack.packageNames.filter { it != app.packageName }
                    if (updatedPkgs.size >= 2) {
                        stack.copy(packageNames = updatedPkgs)
                    } else null
                }
                FraisData.manualStacks = updatedStacks
            }
        }
        FraisData.saveApps()
    }





    suspend fun setStackPinned(stackId: String, pinned: Boolean) {
        stackMutex.withLock {
            val currentStacks = FraisData.manualStacks.toMutableList()
            val index = currentStacks.indexOfFirst { it.id == stackId }
            if (index != -1) {
                val stack = currentStacks[index]
                if (pinned) {
                    stack.packageNames.forEach { pkg ->
                        FraisData.getMetadata(pkg).pinned = false
                    }
                    FraisData.saveApps()
                }
                currentStacks[index] = stack.copy(isPinned = pinned)
                FraisData.manualStacks = currentStacks
            }
        }
    }




    fun toggleAppPinned(app: AppInfo, pinned: Boolean) {
        app.pinned = pinned
        FraisData.saveApps()
    }







    fun partitionGridItems(
        allApps: List<AppInfo>,
        manualStacks: List<FraisData.StackMetadata>,
        systemAppsFilter: (AppInfo) -> Boolean,
        launchableAppsFilter: (AppInfo) -> Boolean
    ): Pair<List<GridItem>, List<GridItem>> {
        val handledPackages = mutableSetOf<String>()
        val pinnedStacks = mutableListOf<GridItem.Group>()
        val mainStacks = mutableListOf<GridItem.Group>()

        manualStacks.forEach { stack ->
            handledPackages.addAll(stack.packageNames.map { it.lowercase() })


            val stackApps = stack.packageNames
                .mapNotNull { pkg -> allApps.find { it.packageName.equals(pkg, ignoreCase = true) } }
                .sortedWith(
                    compareBy<AppInfo> { it.state == AppInfo.State.FROZEN }
                        .thenByDescending { it.searchCount }
                        .thenByDescending { it.usageTime }
                        .thenByDescending { it.lastUsed }
                        .thenBy { it.name.lowercase() }
                )

            if (stackApps.isNotEmpty()) {
                val groupItem = GridItem.Group(
                    id = stack.id,
                    apps = stackApps,
                    title = stack.title,
                    isPinned = stack.isPinned
                )
                if (stack.isPinned) {
                    pinnedStacks.add(groupItem)
                } else {
                    mainStacks.add(groupItem)
                }
            }
        }


        val sortedPinnedStacks = pinnedStacks.sortedWith(
            compareByDescending<GridItem.Group> { group -> group.apps.sumOf { it.usageTime } }
                .thenByDescending { group -> group.apps.sumOf { it.lastUsed } }
                .thenBy { group -> group.title?.lowercase() ?: group.id }
        )

        val nonStackedApps = allApps.filter { it.packageName.lowercase() !in handledPackages }
        val pinnedApps = nonStackedApps.filter {
            it.pinned && systemAppsFilter(it) && launchableAppsFilter(it)
        }.map { GridItem.App(it) }


        val finalPinnedItems = sortedPinnedStacks + pinnedApps

        return Pair(finalPinnedItems, mainStacks)
    }
}
