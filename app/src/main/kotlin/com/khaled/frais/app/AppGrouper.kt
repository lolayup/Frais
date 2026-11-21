package com.khaled.frais.app

import com.khaled.frais.ui.home.viewmodel.GridItem

object AppGrouper {
    init {
        System.loadLibrary("frais-engine")
    }

    private external fun nativeGroupAndSort(indices: IntArray, usageTimes: LongArray, tagIds: IntArray): IntArray

    /**
     * Groups apps into folders and sorts them by the max usage time of apps inside each folder.
     * This ensures most used folders align to the left/top.
     */
    fun groupAndSort(apps: List<AppInfo>, selectedFilters: Set<Int> = emptySet()): List<GridItem> {
        if (apps.isEmpty()) return emptyList()

        val indices = IntArray(apps.size) { it }
        val usageTimes = LongArray(apps.size) { apps[it].usageTime }
        val tagIds = IntArray(apps.size) { i ->
            val app = apps[i]
            // Pick primary tag ID for grouping
            app.tagIds.firstOrNull { (selectedFilters.isEmpty() || it in selectedFilters) && (it != FraisData.TAG_ID_MOST_USED) }
                ?: app.tagIds.firstOrNull { it != FraisData.TAG_ID_MOST_USED }
                ?: FraisData.TAG_ID_OTHER
        }

        val flat = nativeGroupAndSort(indices, usageTimes, tagIds)
        val result = mutableListOf<GridItem>()
        
        var i = 0
        while (i + 1 < flat.size) {
            val tagId = flat[i++]
            val count = flat[i++]
            if (i + count > flat.size) break
            val groupApps = mutableListOf<AppInfo>()
            repeat(count) {
                val idx = flat[i++]
                if (idx in apps.indices) {
                    groupApps.add(apps[idx])
                }
            }
            
            // Sort group apps: Active first, then usage time & last used desc
            val sortedGroupApps = groupApps.sortedWith(
                compareBy<AppInfo> { it.state == AppInfo.State.FROZEN }
                    .thenByDescending { it.usageTime }
                    .thenByDescending { it.lastUsed }
                    .thenBy { it.name.lowercase() }
            )
            
            val tagName = FraisData.tags.find { it.id == tagId }?.name
            result.add(GridItem.Group("m_$tagId", sortedGroupApps, tagName))
        }
        
        return result
    }
}
