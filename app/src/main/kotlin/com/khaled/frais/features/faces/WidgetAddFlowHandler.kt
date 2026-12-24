package com.khaled.frais.features.faces

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Process

object WidgetAddFlowHandler {

    const val REQUEST_BIND_APPWIDGET = 1001
    const val REQUEST_CREATE_APPWIDGET = 1002

    var activePendingWidgetId: Int = -1
    var activeProviderInfo: AppWidgetProviderInfo? = null

    fun getInstalledWidgets(context: Context): List<AppWidgetProviderInfo> {
        val appWidgetManager = AppWidgetManager.getInstance(context)
        return runCatching {
            appWidgetManager.getInstalledProvidersForProfile(Process.myUserHandle())
        }.getOrDefault(emptyList())
    }

    fun startWidgetAddFlow(
        activity: Activity,
        widgetHolder: LauncherWidgetHolder,
        providerInfo: AppWidgetProviderInfo,
        options: Bundle? = null
    ): Int {
        val appWidgetManager = AppWidgetManager.getInstance(activity)
        val appWidgetId = widgetHolder.allocateAppWidgetId()
        activePendingWidgetId = appWidgetId
        activeProviderInfo = providerInfo

        com.khaled.frais.utils.HLog.i("WidgetAddFlow", "Starting add flow: provider=${providerInfo.provider.flattenToString()}, widgetId=$appWidgetId")

        // Step 1: Attempt to bind widget ID to provider
        val isBound = runCatching {
            appWidgetManager.bindAppWidgetIdIfAllowed(
                appWidgetId,
                providerInfo.profile,
                providerInfo.provider,
                options
            )
        }.getOrDefault(false)

        android.util.Log.d("WidgetAddFlow", "Initial bind result for widgetId=$appWidgetId: isBound=$isBound")

        if (!isBound) {
            // Step 2: Request system permission to bind widget
            val intent = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, providerInfo.provider)
            }
            val started = runCatching {
                activity.startActivityForResult(intent, REQUEST_BIND_APPWIDGET)
                true
            }.getOrDefault(false)

            if (!started) {
                android.util.Log.w("WidgetAddFlow", "Failed to start ACTION_APPWIDGET_BIND activity for widgetId=$appWidgetId")
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                    runCatching {
                        appWidgetManager.requestPinAppWidget(providerInfo.provider, null, null)
                    }
                }
                if (appWidgetId != -1) {
                    widgetHolder.deleteAppWidgetId(appWidgetId)
                }
                activePendingWidgetId = -1
                activeProviderInfo = null
            }
            return appWidgetId
        }

        // Step 3: Check if provider requires a Configuration Activity
        checkConfigOrComplete(activity, appWidgetId, providerInfo)
        return appWidgetId
    }

    fun checkConfigOrComplete(
        activity: Activity,
        appWidgetId: Int,
        providerInfo: AppWidgetProviderInfo
    ) {
        if (providerInfo.configure != null) {
            // Launch widget provider's configuration activity
            val intent = Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE).apply {
                component = providerInfo.configure
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            }
            activity.startActivityForResult(intent, REQUEST_CREATE_APPWIDGET)
        } else {
            // No configuration needed -> Complete addition immediately
            onWidgetAddComplete(activity, appWidgetId, providerInfo)
        }
    }

    fun onWidgetAddComplete(activity: Activity, appWidgetId: Int, providerInfo: AppWidgetProviderInfo) {
        if (activity is WidgetAddCallback) {
            activity.onWidgetSuccessfullyAdded(appWidgetId, providerInfo)
        }
    }

    interface WidgetAddCallback {
        fun onWidgetSuccessfullyAdded(appWidgetId: Int, providerInfo: AppWidgetProviderInfo)
    }
}
