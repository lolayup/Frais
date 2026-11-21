package com.khaled.frais.features.faces

import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import com.khaled.frais.FraisApp
import com.khaled.frais.app.FraisData
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

object WidgetManager {
    val widgetHolder by lazy { LauncherWidgetHolder(FraisApp.app) }
    private val appWidgetManager by lazy { AppWidgetManager.getInstance(FraisApp.app) }

    private val _widgetsState = MutableStateFlow<List<FraisData.WidgetMetadata>>(emptyList())
    val widgetsState = _widgetsState.asStateFlow()

    init {
        runCatching {
            _widgetsState.value = FraisData.widgets.toList()
        }.onFailure {
            _widgetsState.value = emptyList()
        }
    }

    fun startListening() {
        runCatching { widgetHolder.startListening() }
    }

    fun stopListening() {
        runCatching { widgetHolder.stopListening() }
    }

    fun removeWidget(widget: FraisData.WidgetMetadata) {
        if (widget.appWidgetId != -1) {
            runCatching { widgetHolder.deleteAppWidgetId(widget.appWidgetId) }
        }
        synchronized(FraisData.widgets) {
            FraisData.widgets.remove(widget)
        }
        runCatching { FraisData.saveWidgets() }
        _widgetsState.value = FraisData.widgets.toList()
    }

    fun deleteAppWidgetId(appWidgetId: Int) {
        if (appWidgetId != -1) {
            runCatching { widgetHolder.deleteAppWidgetId(appWidgetId) }
        }
        synchronized(FraisData.widgets) {
            FraisData.widgets.removeAll { it.appWidgetId == appWidgetId }
        }
        runCatching { FraisData.saveWidgets() }
        _widgetsState.value = FraisData.widgets.toList()
    }

    fun allocateAppWidgetId(): Int {
        return runCatching { widgetHolder.allocateAppWidgetId() }.getOrDefault(-1)
    }

    fun addWidget(appWidgetId: Int, provider: String, height: Int = 200) {
        synchronized(FraisData.widgets) {
            if (FraisData.widgets.none { it.appWidgetId == appWidgetId }) {
                FraisData.widgets.add(FraisData.WidgetMetadata(appWidgetId, provider, height = height))
            }
        }
        runCatching { FraisData.saveWidgets() }
        _widgetsState.value = FraisData.widgets.toList()
    }

    fun updateWidgetHeight(widget: FraisData.WidgetMetadata, newHeight: Int) {
        synchronized(FraisData.widgets) {
            val item = if (widget.appWidgetId != -1) {
                FraisData.widgets.find { it.appWidgetId == widget.appWidgetId }
            } else {
                FraisData.widgets.find { it.provider == widget.provider }
            }
            if (item != null) {
                item.height = newHeight
            } else {
                widget.height = newHeight
            }
        }
        runCatching { FraisData.saveWidgets() }
        _widgetsState.value = FraisData.widgets.toList()
    }

    fun addBuiltInWidget(type: String) {
        synchronized(FraisData.widgets) {
            if (FraisData.widgets.none { it.provider == type }) {
                FraisData.widgets.add(FraisData.WidgetMetadata(-1, type, height = 200))
            }
        }
        runCatching { FraisData.saveWidgets() }
        _widgetsState.value = FraisData.widgets.toList()
    }

    fun getAppWidgetInfo(appWidgetId: Int): AppWidgetProviderInfo? {
        return runCatching { appWidgetManager?.getAppWidgetInfo(appWidgetId) }.getOrNull()
    }

    fun createView(context: Context, appWidgetId: Int, info: AppWidgetProviderInfo): AppWidgetHostView {
        return runCatching { widgetHolder.createView(context, appWidgetId, info) }.getOrNull() ?: AppWidgetHostView(context)
    }

    fun bindWidget(appWidgetId: Int, provider: ComponentName): Boolean {
        return runCatching {
            appWidgetManager?.bindAppWidgetIdIfAllowed(appWidgetId, provider) == true
        }.getOrDefault(false)
    }

    fun getInstalledProviders(): List<AppWidgetProviderInfo> {
        val pm = FraisApp.app.packageManager
        return runCatching {
            appWidgetManager?.installedProviders
                ?.filter { provider ->
                    provider.provider != null &&
                    provider.provider.packageName.isNotBlank() &&
                    !provider.loadLabel(pm).isNullOrBlank() &&
                    (provider.widgetCategory and AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN) != 0
                }
                ?.sortedWith(
                    compareBy<AppWidgetProviderInfo> { provider ->
                        runCatching {
                            val appInfo = pm.getApplicationInfo(provider.provider.packageName, 0)
                            pm.getApplicationLabel(appInfo).toString().lowercase()
                        }.getOrDefault("")
                    }.thenBy { it.loadLabel(pm)?.toString()?.lowercase() ?: "" }
                ) ?: emptyList()
        }.getOrDefault(emptyList())
    }
}
