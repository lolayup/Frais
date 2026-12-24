package com.khaled.frais.ui.home.viewmodel

import com.khaled.frais.app.AppInfo
import com.khaled.frais.app.FraisData
import com.khaled.frais.features.pinning.AppStackManager

/**
 * Legacy delegate forwarding calls to the isolated feature manager [AppStackManager].
 */
object PinningManager {

    fun setStackPinned(stackId: String, pinned: Boolean) {
        val currentStacks = FraisData.manualStacks.toMutableList()
        val index = currentStacks.indexOfFirst { it.id == stackId }
        if (index != -1) {
            val stack = currentStacks[index]
            currentStacks[index] = stack.copy(isPinned = pinned)
            FraisData.manualStacks = currentStacks
        }
    }

    fun partitionGridItems(
        allApps: List<AppInfo>,
        manualStacks: List<FraisData.StackMetadata>,
        systemAppsFilter: (AppInfo) -> Boolean,
        launchableAppsFilter: (AppInfo) -> Boolean
    ): Pair<List<GridItem>, List<GridItem>> {
        return AppStackManager.partitionGridItems(
            allApps = allApps,
            manualStacks = manualStacks,
            systemAppsFilter = systemAppsFilter,
            launchableAppsFilter = launchableAppsFilter
        )
    }
}
