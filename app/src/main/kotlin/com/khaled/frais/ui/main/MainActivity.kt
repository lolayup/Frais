package com.khaled.frais.ui.main

import android.appwidget.AppWidgetManager
import android.view.animation.AccelerateInterpolator
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import android.appwidget.AppWidgetProviderInfo
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.khaled.frais.features.activity.ActiveAppViewModel
import com.khaled.frais.features.faces.WidgetAddFlowHandler
import com.khaled.frais.features.faces.WidgetManager
import com.khaled.frais.models.PhoneState
import com.khaled.frais.services.CallManager
import com.khaled.frais.ui.FraisMainUI
import com.khaled.frais.ui.home.viewmodel.HomeNavigationMode
import com.khaled.frais.ui.home.viewmodel.HomeViewModel
import com.khaled.frais.utils.HUI
import kotlinx.coroutines.launch
import me.zhanghai.compose.preference.ProvidePreferenceLocals

class MainActivity : AppCompatActivity(), WidgetAddFlowHandler.WidgetAddCallback {
    private val homeViewModel: HomeViewModel by viewModels()
    private val activeAppViewModel: ActiveAppViewModel by viewModels()

    private var pendingWidgetId = -1

    init {
        instance = this
    }

    companion object {
        var instance: MainActivity? = null
            private set
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()

        splashScreen.setOnExitAnimationListener { splashProvider ->
            val splashView = splashProvider.view
            val iconView = splashProvider.iconView

            val iconWidth = iconView.width.toFloat().coerceAtLeast(1f)
            val iconHeight = iconView.height.toFloat().coerceAtLeast(1f)

            val targetScale = maxOf(
                splashView.width.toFloat() * 1.12f / iconWidth,
                splashView.height.toFloat() * 1.12f / iconHeight
            )

            iconView.pivotX = iconView.width / 2f
            iconView.pivotY = iconView.height / 2f

            iconView.animate()
                .scaleX(targetScale)
                .scaleY(targetScale)
                .setDuration(750L)
                .setInterpolator(AccelerateInterpolator(1.35f))
                .withEndAction {
                    splashProvider.remove()
                }
                .start()
        }

        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        @Suppress("DEPRECATION")
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_PAN)


        WidgetManager.startListening()

        handleIncomingCallIntent(intent)

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.CREATED) {
                CallManager.phoneState.collect { state ->
                    val isInCall = state !is PhoneState.NoCall
                    updateLockscreenFlags(isInCall)
                }
            }
        }

        setContent {
            ProvidePreferenceLocals {
                FraisMainUI(homeViewModel = homeViewModel)
            }
        }
    }

    private fun updateLockscreenFlags(showOverLockscreen: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(showOverLockscreen)
            setTurnScreenOn(showOverLockscreen)
        }
        @Suppress("DEPRECATION")
        if (showOverLockscreen) {
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
                WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD
            )
        } else {
            window.clearFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
                WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD
            )
        }
    }

    override fun onStart() {
        super.onStart()
        WidgetManager.startListening()
    }

    override fun onStop() {
        super.onStop()
    }

    override fun onDestroy() {
        super.onDestroy()
        WidgetManager.stopListening()
        if (instance == this) {
            instance = null
        }
    }

    override fun onResume() {
        super.onResume()
        activeAppViewModel.refresh()
        WidgetManager.startListening()
        WidgetManager.recoverAvailableProviders()
    }

    override fun dispatchKeyEvent(event: android.view.KeyEvent): Boolean {
        val state = CallManager.getState()
        if (state == android.telecom.Call.STATE_RINGING) {
            if (event.keyCode == android.view.KeyEvent.KEYCODE_VOLUME_DOWN ||
                event.keyCode == android.view.KeyEvent.KEYCODE_VOLUME_UP) {
                if (event.action == android.view.KeyEvent.ACTION_DOWN) {
                    CallManager.muteRinging()
                }
                return true
            }
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)

        val appWidgetId = data?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, -1)
            .takeIf { it != null && it != -1 } ?: pendingWidgetId

        when (requestCode) {
            WidgetAddFlowHandler.REQUEST_BIND_APPWIDGET -> {
                if (resultCode == RESULT_OK && appWidgetId != -1) {
                    val info = AppWidgetManager.getInstance(this).getAppWidgetInfo(appWidgetId)
                    pendingWidgetId = appWidgetId
                    WidgetAddFlowHandler.checkConfigOrComplete(this, appWidgetId, info)
                } else {
                    if (appWidgetId != -1) WidgetManager.deleteAppWidgetId(appWidgetId)
                    pendingWidgetId = -1
                }
            }
            WidgetAddFlowHandler.REQUEST_CREATE_APPWIDGET -> {
                if (resultCode == RESULT_OK && appWidgetId != -1) {
                    val info = AppWidgetManager.getInstance(this).getAppWidgetInfo(appWidgetId)
                    WidgetAddFlowHandler.onWidgetAddComplete(this, appWidgetId, info)
                } else {
                    if (appWidgetId != -1) WidgetManager.deleteAppWidgetId(appWidgetId)
                }
                pendingWidgetId = -1
            }
        }
    }

    override fun onWidgetSuccessfullyAdded(appWidgetId: Int, providerInfo: AppWidgetProviderInfo) {
        WidgetManager.addWidget(appWidgetId, providerInfo.provider.flattenToString())
        HUI.showToast("WIDGET ADDED")
    }

    fun startWidgetFlow(providerInfo: AppWidgetProviderInfo) {
        pendingWidgetId = WidgetAddFlowHandler.startWidgetAddFlow(this, WidgetManager.widgetHolder, providerInfo)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.hasCategory(Intent.CATEGORY_HOME) == true) {
            homeViewModel.triggerGoHome()
        }
        handleIncomingCallIntent(intent)
    }

    private fun extractPhoneNumberFromIntent(intent: Intent): String? {
        val data = intent.data
        if (data != null && (data.scheme == "tel" || data.scheme == "voicemail")) {
            val ssp = data.schemeSpecificPart
            if (!ssp.isNullOrBlank()) return ssp.trim()
        }
        val extraNum = intent.getStringExtra(Intent.EXTRA_PHONE_NUMBER)
        if (!extraNum.isNullOrBlank()) return extraNum.trim()

        val dataStr = data?.toString() ?: ""
        if (dataStr.startsWith("tel:")) {
            return dataStr.removePrefix("tel:").trim()
        }
        return null
    }

    private fun handleIncomingCallIntent(intent: Intent?) {
        if (intent == null) return
        val action = intent.action ?: return
        if (action == Intent.ACTION_CALL || action == Intent.ACTION_DIAL || action == Intent.ACTION_VIEW) {
            val phoneNumber = extractPhoneNumberFromIntent(intent)
            if (!phoneNumber.isNullOrBlank()) {
                CallManager.isCallScreenExpanded = true
                CallManager.startCallByNumber(phoneNumber, this)
            }
        }
    }
}
