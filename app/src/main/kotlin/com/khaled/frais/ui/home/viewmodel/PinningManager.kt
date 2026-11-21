package com.khaled.frais.ui.home.viewmodel

import com.khaled.frais.app.AppInfo
import com.khaled.frais.app.FraisData

/**
 * Modular Pinning Manager that decouples stack pinning from individual app pinning,
 * and handles automatic usage-based sorting for pinned stacks and their inner apps.
 */
object PinningManager {

    /**
     * Toggles or updates the stack pinning state independently of member apps.
     */
    fun setStackPinned(stackId: String, pinned: Boolean) {
        val currentStacks = FraisData.manualStacks.toMutableList()
        val index = currentStacks.indexOfFirst { it.id == stackId }
        if (index != -1) {
            val stack = currentStacks[index]
            currentStacks[index] = stack.copy(isPinned = pinned)
            FraisData.manualStacks = currentStacks
        }
    }

    /**
     * Partitions apps and manual stacks into pinned items and main grid items.
     * - Pinned stacks are sorted by combined usage time of their apps (highest usage first).
     * - Apps inside pinned stacks are sorted by actual usage time (most-used apps first, right-to-left metric sorting).
     * - Pinned stacks are prioritized first in the pinned section, followed by individual pinned apps.
     */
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

            // Sort apps within the stack: active first, usage time desc, last used desc, name asc (case-insensitive match across all apps)
            val stackApps = stack.packageNames
                .mapNotNull { pkg -> allApps.find { it.packageName.equals(pkg, ignoreCase = true) && it.isInstalled } }
                .sortedWith(
                    compareBy<AppInfo> { it.state == AppInfo.State.FROZEN }
                        .thenByDescending { it.usageTime }
                        .thenByDescending { it.lastUsed }
                        .thenBy { it.name.lowercase() }
                )

            if (stackApps.isNotEmpty()) {
                val isAnyVisible = stackApps.any { systemAppsFilter(it) && launchableAppsFilter(it) }
                if (isAnyVisible) {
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
        }

        // Sort pinned stacks by total aggregated usage time of their member apps (highest usage first)
        val sortedPinnedStacks = pinnedStacks.sortedWith(
            compareByDescending<GridItem.Group> { group -> group.apps.sumOf { it.usageTime } }
                .thenByDescending { group -> group.apps.sumOf { it.lastUsed } }
                .thenBy { group -> group.title?.lowercase() ?: group.id }
        )

        val nonStackedApps = allApps.filter { it.packageName.lowercase() !in handledPackages }
        val pinnedApps = nonStackedApps.filter { 
            it.pinned && systemAppsFilter(it) && launchableAppsFilter(it) 
        }.map { GridItem.App(it) }

        // Prioritize sorted pinned stacks first, followed by individual pinned apps
        val finalPinnedItems = sortedPinnedStacks + pinnedApps

        return Pair(finalPinnedItems, mainStacks)
    }
}
