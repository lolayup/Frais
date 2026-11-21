package com.khaled.frais.features.faces

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetProviderInfo
import android.content.Context

class LauncherWidgetHolder(context: Context) {

    companion object {
        const val APPWIDGET_HOST_ID = 1024
    }

    val widgetHost: AppWidgetHost = AppWidgetHost(context.applicationContext, APPWIDGET_HOST_ID)
    var isListening = false
        private set

    fun startListening() {
        if (!isListening) {
            try {
                widgetHost.startListening()
                isListening = true
            } catch (e: Exception) {
                // Ignore binder size exceptions on legacy devices
            }
        }
    }

    fun stopListening() {
        if (isListening) {
            try {
                widgetHost.stopListening()
            } catch (_: Exception) {}
            isListening = false
        }
    }

    fun allocateAppWidgetId(): Int = widgetHost.allocateAppWidgetId()

    fun deleteAppWidgetId(appWidgetId: Int) {
        runCatching { widgetHost.deleteAppWidgetId(appWidgetId) }
    }

    fun createView(context: Context, appWidgetId: Int, info: AppWidgetProviderInfo): AppWidgetHostView {
        return widgetHost.createView(context, appWidgetId, info)
    }
}
