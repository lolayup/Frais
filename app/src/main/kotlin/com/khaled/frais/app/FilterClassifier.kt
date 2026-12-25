package com.khaled.frais.app

import android.os.Build

object FilterClassifier {
    init {
        System.loadLibrary("frais-engine")
    }

    private external fun nativeClassify(
        packageName: String,
        label: String,
        category: Int
    ): IntArray

    fun classify(appInfo: AppInfo): List<Int> {
        val info = appInfo.applicationInfo
            ?: return listOf(FraisData.TAG_ID_OTHER)

        val category = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            info.category
        } else {
            -1
        }

        return nativeClassify(
            appInfo.packageName,
            appInfo.name,
            category
        ).toList().distinct().ifEmpty {
            listOf(FraisData.TAG_ID_OTHER)
        }
    }
}
