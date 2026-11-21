package com.khaled.frais.ui.main

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import com.khaled.frais.app.FraisData
import com.khaled.frais.features.activity.ActiveAppViewModel
import com.khaled.frais.features.faces.LauncherWidgetHolder
import com.khaled.frais.features.faces.WidgetAddFlowHandler
import com.khaled.frais.features.faces.WidgetManager
import com.khaled.frais.ui.FraisMainUI
import com.khaled.frais.ui.home.viewmodel.HomeViewModel
import com.khaled.frais.utils.HUI
import me.zhanghai.compose.preference.ProvidePreferenceLocals

class MainActivity : AppCompatActivity(), WidgetAddFlowHandler.WidgetAddCallback {
    private val homeViewModel: HomeViewModel by viewModels()
    private val activeAppViewModel: ActiveAppViewModel by viewModels()

    val widgetHolder by lazy { LauncherWidgetHolder(applicationContext) }
    private var pendingWidgetId = -1

    init {
        instance = this
    }

    companion object {
        var instance: MainActivity? = null
            private set
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        @Suppress("DEPRECATION")
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_PAN)

        updateStatusBarVisibility()

        WidgetManager.startListening()
        widgetHolder.startListening()

        setContent {
            ProvidePreferenceLocals {
                FraisMainUI(homeViewModel = homeViewModel)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        widgetHolder.startListening()
    }

    override fun onStop() {
        super.onStop()
        widgetHolder.stopListening()
    }

    override fun onDestroy() {
        super.onDestroy()
        WidgetManager.stopListening()
        widgetHolder.stopListening()
        if (instance == this) {
            instance = null
        }
    }

    override fun onResume() {
        super.onResume()
        updateStatusBarVisibility()
        activeAppViewModel.refresh()
        WidgetManager.startListening()
        widgetHolder.startListening()
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)

        val appWidgetId = data?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, -1) ?: pendingWidgetId

        when (requestCode) {
            WidgetAddFlowHandler.REQUEST_BIND_APPWIDGET -> {
                if (resultCode == RESULT_OK && appWidgetId != -1) {
                    val info = AppWidgetManager.getInstance(this).getAppWidgetInfo(appWidgetId)
                    WidgetAddFlowHandler.checkConfigOrComplete(this, appWidgetId, info)
                } else {
                    if (appWidgetId != -1) widgetHolder.deleteAppWidgetId(appWidgetId)
                }
            }
            WidgetAddFlowHandler.REQUEST_CREATE_APPWIDGET -> {
                if (resultCode == RESULT_OK && appWidgetId != -1) {
                    val info = AppWidgetManager.getInstance(this).getAppWidgetInfo(appWidgetId)
                    WidgetAddFlowHandler.onWidgetAddComplete(this, appWidgetId, info)
                } else {
                    if (appWidgetId != -1) widgetHolder.deleteAppWidgetId(appWidgetId)
                }
            }
        }
        pendingWidgetId = -1
    }

    override fun onWidgetSuccessfullyAdded(appWidgetId: Int, providerInfo: AppWidgetProviderInfo) {
        WidgetManager.addWidget(appWidgetId, providerInfo.provider.flattenToString())
        HUI.showToast("WIDGET ADDED")
    }

    fun startWidgetFlow(providerInfo: AppWidgetProviderInfo) {
        pendingWidgetId = WidgetAddFlowHandler.startWidgetAddFlow(this, widgetHolder, providerInfo)
    }

    private fun updateStatusBarVisibility() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        if (FraisData.hideStatusBar) {
            controller.hide(androidx.core.view.WindowInsetsCompat.Type.statusBars())
        } else {
            controller.show(androidx.core.view.WindowInsetsCompat.Type.statusBars())
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.hasCategory(Intent.CATEGORY_HOME) == true) {
            homeViewModel.triggerGoHome()
        }
    }
}
