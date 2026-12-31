package com.khaled.frais.receivers

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.khaled.frais.features.faces.WidgetManager

class WidgetPackageRecoveryReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_PACKAGE_ADDED,
            Intent.ACTION_PACKAGE_REPLACED -> {
                val packageName = intent.data?.schemeSpecificPart ?: return

                if (packageName == context.packageName) return

                WidgetManager.onProviderPackageAvailable(packageName)
            }
        }
    }
}
