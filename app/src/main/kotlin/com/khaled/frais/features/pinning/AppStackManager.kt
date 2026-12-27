package com.khaled.frais.features.pinning

import com.khaled.frais.app.AppInfo
import com.khaled.frais.app.FraisData
import com.khaled.frais.ui.home.viewmodel.GridItem
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID





object AppStackManager {

    private val stackMutex = Mutex()

    internal fun packageKey(packageName: String): String =
        packageName.lowercase(java.util.Locale.ROOT)

    internal fun samePackage(first: String, second: String): Boolean =
        first.equals(second, ignoreCase = true)

    internal fun removePackageFromStack(
        packageNames: List<String>,
        packageName: String
    ): List<String>? {
        if (packageNames.none { samePackage(it, packageName) }) return null
        return packageNames.filterNot { samePackage(it, packageName) }
    }

    internal fun canMovePackage(
        sourcePackages: List<String>,
        targetPackages: List<String>,
        otherStackPackages: List<List<String>>,
        packageName: String
    ): Boolean =
        sourcePackages.any { samePackage(it, packageName) } &&
            targetPackages.none { samePackage(it, packageName) } &&
            otherStackPackages.none { stack ->
                stack.any { samePackage(it, packageName) }
            }

    internal fun canCreateStackFromSource(
        selectedPackages: List<String>,
        sourcePackageName: String,
        sourcePackages: List<String>?,
        otherStackPackages: List<List<String>>
    ): Boolean {
        val unique = selectedPackages.distinctBy { packageKey(it) }
        if (unique.size < 2) return false
        if (unique.none { samePackage(it, sourcePackageName) }) return false
        if (sourcePackages != null &&
            sourcePackages.none { samePackage(it, sourcePackageName) }
        ) return false

        return unique.none { selected ->
            otherStackPackages.any { stack ->
                stack.any { samePackage(it, selected) }
            }
        }
    }

    internal fun canCreateStack(
        packageNames: List<String>,
        existingStacks: List<List<String>>
    ): Boolean {
        val uniquePackages = packageNames.distinctBy { packageKey(it) }

        if (uniquePackages.size < 2) return false

        return uniquePackages.none { packageName ->
            existingStacks.any { stack ->
                stack.any { samePackage(it, packageName) }
            }
        }
    }

    private fun applyPinnedStateToPackage(packageName: String, pinned: Boolean, allApps: List<AppInfo> = emptyList()) {
        val app = allApps.find { samePackage(it.packageName, packageName) }
        if (app != null) app.setPinned(pinned, save = false) else FraisData.getMetadata(packageName).pinned = pinned
    }

    private fun isPackageInStack(
        stacks: List<FraisData.StackMetadata>,
        packageName: String,
        excludingStackId: String? = null
    ): Boolean {
        return stacks.any { stack ->
            stack.id != excludingStackId &&
                stack.packageNames.any { samePackage(it, packageName) }
        }
    }





    suspend fun createStack(apps: List<AppInfo>) {
        val uniqueApps = apps.distinctBy { packageKey(it.packageName) }

        stackMutex.withLock {
            val current = FraisData.manualStacks.toMutableList()

            if (!canCreateStack(
                    uniqueApps.map { it.packageName },
                    current.map { it.packageNames }
                )) return@withLock

            val id = "stack_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}"
            val shouldPin = uniqueApps.any { it.pinned }

            if (shouldPin) {
                uniqueApps.forEach { it.setPinned(false, save = false) }
            }

            current.add(
                FraisData.StackMetadata(
                    id,
                    uniqueApps.map { it.packageName },
                    isPinned = shouldPin
                )
            )

            FraisData.saveStackAndApps(
                stacks = current,
                saveApps = shouldPin
            )
        }
    }

    suspend fun deleteStack(stackId: String, allApps: List<AppInfo> = emptyList()) {
        stackMutex.withLock {
            val current = FraisData.manualStacks.toMutableList()
            val targetStack = current.find { it.id == stackId }
            current.removeAll { it.id == stackId }
            if (targetStack != null) {
                targetStack.packageNames.forEach { applyPinnedStateToPackage(it, targetStack.isPinned, allApps) }
                FraisData.saveStackAndApps(stacks = current, saveApps = true)
            } else FraisData.manualStacks = current
        }
    }




    suspend fun addAppToStack(stackId: String, packageName: String) {
        stackMutex.withLock {
            val current = FraisData.manualStacks.toMutableList()
            val index = current.indexOfFirst { it.id == stackId }
            if (index == -1) return@withLock

            if (isPackageInStack(current, packageName)) {
                return@withLock
            }

            val stack = current[index]
            current[index] = stack.copy(
                packageNames = stack.packageNames + packageName
            )
            FraisData.manualStacks = current
        }
    }

    suspend fun removeAppFromStack(stackId: String, packageName: String, allApps: List<AppInfo> = emptyList()) {
        stackMutex.withLock {
            val current = FraisData.manualStacks.toMutableList()
            val index = current.indexOfFirst { it.id == stackId }
            if (index != -1) {
                val oldStack = current[index]
                val updatedPkgs = removePackageFromStack(oldStack.packageNames, packageName) ?: return@withLock
                val restorePinned = oldStack.isPinned
                applyPinnedStateToPackage(packageName, restorePinned, allApps)
                if (updatedPkgs.size < 2) {
                    updatedPkgs.firstOrNull()?.let { applyPinnedStateToPackage(it, restorePinned, allApps) }
                    current.removeAt(index)
                } else current[index] = oldStack.copy(packageNames = updatedPkgs)
                FraisData.saveStackAndApps(stacks = current, saveApps = true)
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
                    samePackage(it, app.packageName)
                }

                if (remaining.size < 2) current.removeAt(index)
                else current[index] = stack.copy(packageNames = remaining)

                app.setPinned(pinned, save = false)

                FraisData.saveStackAndApps(
                    stacks = current,
                    saveApps = true
                )
            } else {
                app.setPinned(pinned, save = false)
                FraisData.saveApps()
            }
        }
    }

    suspend fun createStackFromApp(
        sourceStackId: String?,
        sourcePackageName: String,
        apps: List<AppInfo>
    ) {
        val uniqueApps = apps.distinctBy { packageKey(it.packageName) }

        stackMutex.withLock {
            val current = FraisData.manualStacks.toMutableList()
            val sourceIndex = sourceStackId?.let { id ->
                current.indexOfFirst { it.id == id }.takeIf { it >= 0 }
                    ?: return@withLock
            }
            val sourcePackages = sourceIndex?.let { current[it].packageNames }
            val otherStacks = current.filterIndexed { index, _ ->
                sourceIndex == null || index != sourceIndex
            }.map { it.packageNames }

            if (!canCreateStackFromSource(
                    uniqueApps.map { it.packageName },
                    sourcePackageName,
                    sourcePackages,
                    otherStacks
                )) return@withLock

            if (sourceIndex != null) {
                val source = current[sourceIndex]
                val selectedPackages = uniqueApps.map { it.packageName }
                val remaining = source.packageNames.filterNot { pkg ->
                    selectedPackages.any { samePackage(it, pkg) }
                }

                if (remaining.size < 2) {
                    current.removeAt(sourceIndex)
                } else {
                    current[sourceIndex] = source.copy(packageNames = remaining)
                }
            }

            val id = "stack_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}"
            val shouldPin = uniqueApps.any { it.pinned }

            if (shouldPin) {
                uniqueApps.forEach { it.setPinned(false, save = false) }
            }

            current.add(
                FraisData.StackMetadata(
                    id,
                    uniqueApps.map { it.packageName },
                    isPinned = shouldPin
                )
            )

            FraisData.saveStackAndApps(
                stacks = current,
                saveApps = true
            )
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

            val sourceIndex = current.indexOfFirst { it.id == sourceStackId }
            val targetIndex = current.indexOfFirst { it.id == targetStackId }

            if (sourceIndex == -1 || targetIndex == -1) return@withLock

            val source = current[sourceIndex]
            val target = current[targetIndex]

            val otherStacks = current
                .filter { it.id != sourceStackId && it.id != targetStackId }
                .map { it.packageNames }

            if (!canMovePackage(
                    source.packageNames,
                    target.packageNames,
                    otherStacks,
                    packageName
                )) return@withLock

            // Update both stacks in one operation.
            val updated = current.mapNotNull { stack ->
                when (stack.id) {
                    sourceStackId -> {
                        val remaining = stack.packageNames.filterNot {
                            samePackage(it, packageName)
                        }

                        if (remaining.size < 2) null
                        else stack.copy(packageNames = remaining)
                    }

                    targetStackId -> stack.copy(
                        packageNames = stack.packageNames + packageName
                    )

                    else -> stack
                }
            }

            FraisData.manualStacks = updated
        }
    }

    suspend fun handleAppPrivateToggled(app: AppInfo) {
        stackMutex.withLock {
            val becomingPrivate = !app.isPrivate
            app.setPrivate(becomingPrivate, save = false)

            val currentStacks = FraisData.manualStacks.toMutableList()
            val updatedStacks = if (becomingPrivate) {
                currentStacks.mapNotNull { stack ->
                    val updatedPkgs = stack.packageNames.filterNot {
                        samePackage(it, app.packageName)
                    }

                    if (updatedPkgs.size >= 2) {
                        stack.copy(packageNames = updatedPkgs)
                    } else {
                        null
                    }
                }
            } else {
                currentStacks
            }

            if (becomingPrivate) {
                app.setPinned(false, save = false)
            }

            FraisData.saveStackAndApps(
                stacks = updatedStacks,
                saveApps = true
            )
        }
    }





    suspend fun setStackPinned(
        stackId: String,
        pinned: Boolean,
        allApps: List<AppInfo>
    ) {
        stackMutex.withLock {
            val currentStacks = FraisData.manualStacks.toMutableList()
            val index = currentStacks.indexOfFirst { it.id == stackId }

            if (index != -1) {
                val stack = currentStacks[index]

                if (pinned) {
                    stack.packageNames.forEach { pkg ->
                        val app = allApps.find { samePackage(it.packageName, pkg) }
                        if (app != null) {
                            app.setPinned(false, save = false)
                        } else {
                            FraisData.getMetadata(pkg).pinned = false
                        }
                    }
                }

                currentStacks[index] = stack.copy(isPinned = pinned)

                FraisData.saveStackAndApps(
                    stacks = currentStacks,
                    saveApps = pinned
                )
            }
        }
    }

    fun toggleAppPinned(app: AppInfo, pinned: Boolean) {
        app.pinned = pinned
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
            handledPackages.addAll(stack.packageNames.map { packageKey(it) })


            val stackApps = stack.packageNames
                .mapNotNull { pkg -> allApps.find { samePackage(it.packageName, pkg) } }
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

        val nonStackedApps = allApps.filter { packageKey(it.packageName) !in handledPackages }
        val pinnedApps = nonStackedApps.filter {
            it.pinned && systemAppsFilter(it) && launchableAppsFilter(it)
        }.map { GridItem.App(it) }


        val finalPinnedItems = sortedPinnedStacks + pinnedApps

        return Pair(finalPinnedItems, mainStacks)
    }
}
