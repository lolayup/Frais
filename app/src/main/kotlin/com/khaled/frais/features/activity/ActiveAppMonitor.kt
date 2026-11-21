package com.khaled.frais.features.activity

import android.app.ActivityManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.view.inputmethod.InputMethodManager
import com.khaled.frais.utils.HUsage

object ActiveAppMonitor {

    private fun getInputMethodPackages(context: Context): Set<String> {
        return runCatching {
            val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            imm.inputMethodList.mapTo(mutableSetOf()) { it.packageName }
        }.getOrDefault(emptySet())
    }

    fun getActiveBackgroundPackages(context: Context): List<String> {
        val inputMethodPkgs = getInputMethodPackages(context)
        // Try Shizuku first for high accuracy if available
        if (com.khaled.frais.app.AppManager.checkService()) {
            val shizukuActive = getActivePackagesViaShizuku()
            if (shizukuActive.isNotEmpty()) {
                return shizukuActive.filter { pkg ->
                    (pkg != context.packageName) && (pkg !in inputMethodPkgs)
                }
            }
        }

        // Fallback to UsageStats heuristic
        return getActivePackagesViaUsageStats(context, inputMethodPkgs)
    }

    private val getRunningAppProcessesMethod by lazy {
        runCatching {
            val amClass = Class.forName("android.app.IActivityManager")
            amClass.getMethod("getRunningAppProcesses")
        }.getOrNull()
    }

    private fun getActivePackagesViaShizuku(): List<String> {
        return runCatching {
            val am = com.khaled.frais.utils.HShizuku.asInterface("android.app.IActivityManager", Context.ACTIVITY_SERVICE) ?: return emptyList()
            val method = getRunningAppProcessesMethod ?: am::class.java.getMethod("getRunningAppProcesses")
            val processes = method.invoke(am) as? List<*> ?: return@runCatching emptyList()
            processes.asSequence().mapNotNull {
                val info = it as? ActivityManager.RunningAppProcessInfo ?: return@mapNotNull null
                if (info.importance <= 400) {
                    info.pkgList?.firstOrNull()
                } else null
            }.distinct().toList()
        }.getOrElse { emptyList() }
    }

    private fun getActivePackagesViaUsageStats(context: Context, inputMethodPkgs: Set<String>): List<String> {
        if (!HUsage.isPermissionGranted()) return emptyList()

        val usageStatsManager = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val endTime = System.currentTimeMillis()
        val startTime = endTime - 1000 * 60 * 30 // Last 30 minutes

        val events = usageStatsManager.queryEvents(startTime, endTime)
        val event = UsageEvents.Event()
        
        val lastEventTime = mutableMapOf<String, Long>()

        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            val pkg = event.packageName ?: continue
            lastEventTime[pkg] = event.timeStamp
        }

        return lastEventTime.keys.filter { pkg ->
            pkg != context.packageName &&
            pkg !in inputMethodPkgs &&
            (endTime - (lastEventTime[pkg] ?: 0L)) < 1000 * 60 * 30
        }.sortedByDescending { lastEventTime[it] }
    }
}
