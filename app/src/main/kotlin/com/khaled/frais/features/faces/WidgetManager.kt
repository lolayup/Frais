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
    private val activeHostViews = java.util.concurrent.ConcurrentHashMap<Int, AppWidgetHostView>()

    val frameworkWidgetContext by lazy {
        android.view.ContextThemeWrapper(
            FraisApp.app,
            android.R.style.Theme_DeviceDefault
        )
    }

    private val _widgetsState = MutableStateFlow<List<FraisData.WidgetMetadata>>(emptyList())
    val widgetsState = _widgetsState.asStateFlow()

    private val _refreshVersion = MutableStateFlow(0L)
    val refreshVersion = _refreshVersion.asStateFlow()

    private fun publishWidgetsChanged() {
        activeHostViews.clear()
        _widgetsState.value = synchronized(FraisData.widgets) {
            FraisData.widgets.toList()
        }
        _refreshVersion.value++
    }

    init {
        runCatching {
            _widgetsState.value = FraisData.widgets.toList()
            startListening()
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
            activeHostViews.remove(widget.appWidgetId)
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
            activeHostViews.remove(appWidgetId)
            runCatching { widgetHolder.deleteAppWidgetId(appWidgetId) }
        }
        synchronized(FraisData.widgets) {
            FraisData.widgets.removeAll { it.appWidgetId == appWidgetId }
        }
        runCatching { FraisData.saveWidgets() }
        _widgetsState.value = FraisData.widgets.toList()
    }


    /**
     * Remap widget IDs supplied by Android after host backup restoration.
     * Metadata and layout settings are preserved.
     */
    fun onHostWidgetIdsRestored(oldIds: IntArray, newIds: IntArray) {
        if (oldIds.size != newIds.size || oldIds.isEmpty()) return

        val mapping = oldIds.indices.associate {
            oldIds[it] to newIds[it]
        }

        var changed = false

        synchronized(FraisData.widgets) {
            for (index in FraisData.widgets.indices) {
                val widget = FraisData.widgets[index]
                val newId = mapping[widget.appWidgetId] ?: continue

                if (newId != widget.appWidgetId) {
                    FraisData.widgets[index] = widget.copy(appWidgetId = newId)
                    changed = true
                }
            }
        }

        if (changed) {
            FraisData.saveWidgets()
        }

        publishWidgetsChanged()

        android.util.Log.i(
            "WidgetRecovery",
            "Host IDs restored: ${oldIds.size} mappings, changed=$changed"
        )
    }

    /**
     * Recheck all saved widget providers when Frais returns to foreground.
     */
    fun recoverAvailableProviders() {
        val packages = synchronized(FraisData.widgets) {
            FraisData.widgets.mapNotNull {
                ComponentName.unflattenFromString(it.provider)?.packageName
            }.toSet()
        }

        packages.forEach { onProviderPackageAvailable(it) }
    }

    /**
     * Recover widgets after their provider package is installed or replaced.
     * Existing valid IDs are preferred. New bindings are attempted only when
     * Android permits them without a user-facing bind/configuration flow.
     */
    fun onProviderPackageAvailable(packageName: String) {
        val installedProviders = getInstalledProviders()
            .filter { it.provider.packageName == packageName }
            .associateBy { it.provider }

        if (installedProviders.isEmpty()) return

        val hostIds = if (
            android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O
        ) {
            runCatching {
                widgetHolder.widgetHost.appWidgetIds.toSet()
            }.getOrDefault(emptySet())
        } else {
            emptySet()
        }

        var changed = false
        var affected = false

        synchronized(FraisData.widgets) {
            val updated = FraisData.widgets.map { widget ->
                if (widget.appWidgetId == -1) return@map widget

                val component =
                    ComponentName.unflattenFromString(widget.provider)
                        ?: return@map widget

                if (component.packageName != packageName) return@map widget

                affected = true

                val info = installedProviders[component] ?: return@map widget

                val currentInfo = getAppWidgetInfo(widget.appWidgetId)

                if (currentInfo?.provider == component) {
                    return@map widget
                }

                // Search for an already-bound instance belonging to this host.
                val providerIds = runCatching {
                    appWidgetManager.getAppWidgetIds(component).toSet()
                }.getOrDefault(emptySet())

                val matchingId = if (
                    android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O
                ) {
                    providerIds.intersect(hostIds).firstOrNull()
                } else {
                    providerIds.firstOrNull { it == widget.appWidgetId }
                }

                if (matchingId != null) {
                    if (matchingId != widget.appWidgetId) changed = true
                    return@map widget.copy(appWidgetId = matchingId)
                }

                // A provider with a configuration screen needs a foreground
                // configuration flow; do not silently create an unusable instance.
                if (info.configure != null) {
                    android.util.Log.i(
                        "WidgetRecovery",
                        "Configuration required for ${widget.provider}"
                    )
                    return@map widget
                }

                // Try reusing the previous ID if Android still recognizes it.
                val oldIdUsable = (
                    android.os.Build.VERSION.SDK_INT <
                        android.os.Build.VERSION_CODES.O ||
                    widget.appWidgetId in hostIds
                )

                val oldIdBound = if (oldIdUsable) {
                    runCatching {
                        appWidgetManager.bindAppWidgetIdIfAllowed(
                            widget.appWidgetId,
                            info.profile,
                            component,
                            null
                        )
                    }.getOrDefault(false)
                } else {
                    false
                }

                if (oldIdBound) {
                    android.util.Log.i(
                        "WidgetRecovery",
                        "Rebound existing ID ${widget.appWidgetId}"
                    )
                    return@map widget
                }

                // Allocate a new ID only if the previous binding was lost.
                val newId = allocateAppWidgetId()
                if (newId == -1) return@map widget

                val newIdBound = runCatching {
                    appWidgetManager.bindAppWidgetIdIfAllowed(
                        newId,
                        info.profile,
                        component,
                        null
                    )
                }.getOrDefault(false)

                if (newIdBound) {
                    changed = true

                    android.util.Log.i(
                        "WidgetRecovery",
                        "Rebound ${widget.provider}: ${widget.appWidgetId} -> $newId"
                    )

                    widget.copy(appWidgetId = newId)
                } else {
                    // Binding permission is unavailable. Keep saved metadata.
                    widgetHolder.deleteAppWidgetId(newId)

                    android.util.Log.w(
                        "WidgetRecovery",
                        "Android permission required for ${widget.provider}"
                    )

                    widget
                }
            }

            if (changed) {
                FraisData.widgets.clear()
                FraisData.widgets.addAll(updated)
            }
        }

        if (affected) {
            if (changed) FraisData.saveWidgets()
            publishWidgetsChanged()
        }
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
        updateWidgetDimensions(widget, newHeight, widget.widthFraction)
    }

    fun updateWidgetDimensions(widget: FraisData.WidgetMetadata, newHeight: Int, newWidthFraction: Float) {
        updateWidgetGridConfig(widget, newHeight, widget.span, newWidthFraction)
    }

    fun updateWidgetGridConfig(widget: FraisData.WidgetMetadata, newHeight: Int, newSpan: Int, newWidthFraction: Float = 1.0f) {
        synchronized(FraisData.widgets) {
            val item = if (widget.appWidgetId != -1) {
                FraisData.widgets.find { it.appWidgetId == widget.appWidgetId }
            } else {
                FraisData.widgets.find { it.provider == widget.provider }
            }
            if (item != null) {
                item.height = newHeight
                item.span = newSpan.coerceIn(1, 2)
                item.widthFraction = newWidthFraction
            } else {
                widget.height = newHeight
                widget.span = newSpan.coerceIn(1, 2)
                widget.widthFraction = newWidthFraction
            }
        }
        runCatching { FraisData.saveWidgets() }
        _widgetsState.value = FraisData.widgets.toList()
    }

    fun updateWidgetMinimized(widget: FraisData.WidgetMetadata, isMinimized: Boolean) {
        synchronized(FraisData.widgets) {
            val item = if (widget.appWidgetId != -1) {
                FraisData.widgets.find { it.appWidgetId == widget.appWidgetId }
            } else {
                FraisData.widgets.find { it.provider == widget.provider }
            }
            if (item != null) {
                item.isMinimized = isMinimized
            } else {
                widget.isMinimized = isMinimized
            }
        }
        runCatching { FraisData.saveWidgets() }
        _widgetsState.value = FraisData.widgets.toList()
    }

    fun moveWidgetUp(widget: FraisData.WidgetMetadata) {
        synchronized(FraisData.widgets) {
            val index = FraisData.widgets.indexOfFirst {
                if (widget.appWidgetId != -1) it.appWidgetId == widget.appWidgetId else it.provider == widget.provider
            }
            if (index > 0) {
                val item = FraisData.widgets.removeAt(index)
                FraisData.widgets.add(index - 1, item)
                FraisData.widgets.forEachIndexed { i, m -> m.order = i }
            }
        }
        runCatching { FraisData.saveWidgets() }
        _widgetsState.value = FraisData.widgets.toList()
    }

    fun moveWidgetDown(widget: FraisData.WidgetMetadata) {
        synchronized(FraisData.widgets) {
            val index = FraisData.widgets.indexOfFirst {
                if (widget.appWidgetId != -1) it.appWidgetId == widget.appWidgetId else it.provider == widget.provider
            }
            if (index >= 0 && index < FraisData.widgets.size - 1) {
                val item = FraisData.widgets.removeAt(index)
                FraisData.widgets.add(index + 1, item)
                FraisData.widgets.forEachIndexed { i, m -> m.order = i }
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
        startListening()
        val cached = activeHostViews[appWidgetId]
        if (cached != null) return cached

        val targetContext = frameworkWidgetContext
        val view = runCatching {
            widgetHolder.createView(targetContext, appWidgetId, info).apply {
                setAppWidget(appWidgetId, info)
            }
        }.getOrNull() ?: AppWidgetHostView(targetContext)

        activeHostViews[appWidgetId] = view
        return view
    }

    fun bindWidget(appWidgetId: Int, provider: ComponentName): Boolean {
        return runCatching {
            appWidgetManager?.bindAppWidgetIdIfAllowed(appWidgetId, provider) == true
        }.getOrDefault(false)
    }

    fun updateWidgetOptions(context: Context, appWidgetId: Int, widthPx: Int, heightPx: Int, providerInfo: AppWidgetProviderInfo) {
        if (appWidgetId == -1) return
        val density = context.resources.displayMetrics.density
        val widthDp = (widthPx / density).toInt()
        val heightDp = (heightPx / density).toInt()

        val minWidth = providerInfo.minWidth.coerceAtLeast(40)
        val minHeight = providerInfo.minHeight.coerceAtLeast(40)
        val maxWidth = widthDp.coerceAtLeast(minWidth)
        val maxHeight = heightDp.coerceAtLeast(minHeight)

        val options = android.os.Bundle().apply {
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, minWidth)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, maxWidth)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, minHeight)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, maxHeight)
        }

        runCatching {
            appWidgetManager?.updateAppWidgetOptions(appWidgetId, options)
            android.util.Log.d("WidgetManager", "Updated AppWidgetOptions for ID $appWidgetId: minW=$minWidth, maxW=$maxWidth, minH=$minHeight, maxH=$maxHeight (px: ${widthPx}x${heightPx})")
        }.onFailure { err ->
            android.util.Log.e("WidgetManager", "Failed to update AppWidgetOptions for ID $appWidgetId", err)
        }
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
