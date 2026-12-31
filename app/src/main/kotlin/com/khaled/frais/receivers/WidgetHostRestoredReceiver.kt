package com.khaled.frais.receivers

import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.khaled.frais.features.faces.LauncherWidgetHolder
import com.khaled.frais.features.faces.WidgetManager

class WidgetHostRestoredReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != AppWidgetManager.ACTION_APPWIDGET_HOST_RESTORED) {
            return
        }

        val hostId = intent.getIntExtra(
            AppWidgetManager.EXTRA_HOST_ID,
            -1
        )

        if (hostId != LauncherWidgetHolder.APPWIDGET_HOST_ID) return

        val oldIds = intent.getIntArrayExtra(
            AppWidgetManager.EXTRA_APPWIDGET_OLD_IDS
        ) ?: return

        val newIds = intent.getIntArrayExtra(
            AppWidgetManager.EXTRA_APPWIDGET_IDS
        ) ?: return

        if (oldIds.size != newIds.size) return

        WidgetManager.onHostWidgetIdsRestored(oldIds, newIds)
    }
}
