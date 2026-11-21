package com.khaled.frais

import android.app.Application
import android.app.UiModeManager
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.getSystemService
import com.khaled.frais.app.FraisData
import com.khaled.frais.utils.HDhizuku
import com.khaled.frais.utils.HTarget
import com.khaled.frais.utils.HIcon
import com.khaled.frais.utils.HMedia

class FraisApp : Application() {
    override fun onCreate() {
        super.onCreate()
        app = this
        FraisData.init()
        if (!HTarget.S) setAppTheme(FraisData.appTheme)
        if (FraisData.workingMode.startsWith(FraisData.DHIZUKU)) HDhizuku.init()
        HMedia.init()
        runCatching {
            androidx.work.WorkManager.getInstance(this).cancelUniqueWork("FreezeNotificationWork")
        }

        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            private var activeActivities = 0
            override fun onActivityStarted(activity: android.app.Activity) {
                activeActivities++
            }
            override fun onActivityStopped(activity: android.app.Activity) {
                activeActivities--
                if (activeActivities == 0) {
                    // App went to background / closed
                    // HIcon.applyPendingIconState() // TEMPORARILY DISABLED TO FIX NAVIGATION
                }
            }
            override fun onActivityCreated(activity: android.app.Activity, savedInstanceState: android.os.Bundle?) {}
            override fun onActivityResumed(activity: android.app.Activity) {}
            override fun onActivityPaused(activity: android.app.Activity) {}
            override fun onActivitySaveInstanceState(activity: android.app.Activity, outState: android.os.Bundle) {}
            override fun onActivityDestroyed(activity: android.app.Activity) {}
        })
    }

    fun setAppTheme(theme: String) {
        if (HTarget.S) getSystemService<UiModeManager>()?.setApplicationNightMode(
            when (theme) {
                FraisData.THEME_DARK, FraisData.THEME_BLACK -> UiModeManager.MODE_NIGHT_YES
                else -> UiModeManager.MODE_NIGHT_AUTO
            }
        )
        else AppCompatDelegate.setDefaultNightMode(
            when (theme) {
                FraisData.THEME_DARK, FraisData.THEME_BLACK -> AppCompatDelegate.MODE_NIGHT_YES
                else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
            }
        )
    }

    companion object {
        lateinit var app: FraisApp private set
    }
}