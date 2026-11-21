package com.khaled.frais.features.widgets

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import com.khaled.frais.FraisApp
import com.khaled.frais.app.FraisData
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class FraisWidgetHost(context: Context, hostId: Int) : AppWidgetHost(context, hostId)

object WidgetManager {
    private const val HOST_ID = 1024
    
    private val host by lazy { FraisWidgetHost(FraisApp.app, HOST_ID) }
    private val appWidgetManager by lazy { AppWidgetManager.getInstance(FraisApp.app) }

    private val _widgetsState = MutableStateFlow<List<FraisData.WidgetMetadata>>(emptyList())
    val widgetsState = _widgetsState.asStateFlow()

    init {
        _widgetsState.value = FraisData.widgets.toList()
    }

    fun startListening() {
        try {
            host.startListening()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun stopListening() {
        try {
            host.stopListening()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun allocateAppWidgetId(): Int {
        return runCatching { host.allocateAppWidgetId() }.getOrDefault(-1)
    }

    fun deleteAppWidgetId(appWidgetId: Int) {
        if (appWidgetId != -1) {
            runCatching { host.deleteAppWidgetId(appWidgetId) }
        }
        synchronized(FraisData.widgets) {
            FraisData.widgets.removeAll { it.appWidgetId == appWidgetId }
        }
        FraisData.saveWidgets()
        _widgetsState.value = FraisData.widgets.toList()
    }

    fun addWidget(appWidgetId: Int, provider: String, height: Int = -1) {
        synchronized(FraisData.widgets) {
            // Avoid duplicates
            if (FraisData.widgets.none { it.appWidgetId == appWidgetId }) {
                FraisData.widgets.add(FraisData.WidgetMetadata(appWidgetId, provider, height = height))
            }
        }
        FraisData.saveWidgets()
        _widgetsState.value = FraisData.widgets.toList()
    }

    fun updateWidgetHeight(appWidgetId: Int, newHeight: Int) {
        synchronized(FraisData.widgets) {
            val widget = FraisData.widgets.find { it.appWidgetId == appWidgetId }
            widget?.height = newHeight
        }
        FraisData.saveWidgets()
        _widgetsState.value = FraisData.widgets.toList()
    }

    fun createView(context: Context, appWidgetId: Int, providerInfo: AppWidgetProviderInfo): AppWidgetHostView {
        return host.createView(context, appWidgetId, providerInfo)
    }

    fun getAppWidgetInfo(appWidgetId: Int): AppWidgetProviderInfo? {
        return runCatching { appWidgetManager.getAppWidgetInfo(appWidgetId) }.getOrNull()
    }
    
    fun getInstalledProviders(): List<AppWidgetProviderInfo> {
        val pm = FraisApp.app.packageManager
        return runCatching {
            appWidgetManager.installedProviders
                .filter { provider ->
                    provider.provider != null &&
                    provider.provider.packageName.isNotBlank() &&
                    !provider.loadLabel(pm).isNullOrBlank() &&
                    (provider.widgetCategory and AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN) != 0
                }
                .sortedWith(
                    compareBy<AppWidgetProviderInfo> { provider ->
                        runCatching {
                            val appInfo = pm.getApplicationInfo(provider.provider.packageName, 0)
                            pm.getApplicationLabel(appInfo).toString().lowercase()
                        }.getOrDefault("")
                    }.thenBy { it.loadLabel(pm)?.toString()?.lowercase() ?: "" }
                )
        }.getOrDefault(emptyList())
    }
    
    fun findProvider(packageName: String): AppWidgetProviderInfo? {
        return getInstalledProviders().find { it.provider.packageName == packageName }
    }

    fun bindWidget(appWidgetId: Int, provider: ComponentName): Boolean {
        return runCatching {
            appWidgetManager.bindAppWidgetIdIfAllowed(appWidgetId, provider)
        }.getOrDefault(false)
    }

    fun getInitialProviders(): List<AppWidgetProviderInfo> {
        val targets = listOf("com.duolingo", "com.remember.app", "com.remember")
        return getInstalledProviders().filter { provider ->
            targets.any { provider.provider.packageName.contains(it, ignoreCase = true) }
        }
    }

    fun addBuiltInWidget(type: String) {
        synchronized(FraisData.widgets) {
            if (FraisData.widgets.none { it.provider == type }) {
                FraisData.widgets.add(FraisData.WidgetMetadata(-1, type))
            }
        }
        FraisData.saveWidgets()
        _widgetsState.value = FraisData.widgets.toList()
    }
}
