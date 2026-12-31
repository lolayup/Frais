package com.khaled.frais.utils

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherApps
import android.graphics.Bitmap
import android.os.Build
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.os.Looper
import android.os.Process
import android.widget.ImageView
import androidx.collection.LruCache
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.getSystemService
import androidx.core.graphics.drawable.toBitmap
import androidx.palette.graphics.Palette
import com.khaled.frais.R
import kotlinx.coroutines.*
import me.zhanghai.android.appiconloader.AppIconLoader
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executor
import java.util.concurrent.Executors
import kotlin.coroutines.CoroutineContext

/**
 * @author Rikka
 * Source
 * https://raw.githubusercontent.com/RikkaApps/Shizuku/master/manager/src/main/java/moe/shizuku/manager/utils/AppIconCache.kt
 */
object AppIconCache : CoroutineScope {

    private class AppIconLruCache(maxSize: Int) :
        LruCache<Triple<String, Int, Int>, Bitmap>(maxSize) {

        override fun sizeOf(key: Triple<String, Int, Int>, value: Bitmap): Int {
            return value.byteCount / 1024
        }
    }

    override val coroutineContext: CoroutineContext get() = Dispatchers.Main

    private val lruCache: LruCache<Triple<String, Int, Int>, Bitmap>
    private val monochromeLruCache: AppIconLruCache

    private val dispatcher: CoroutineDispatcher

    private val appIconLoaders = ConcurrentHashMap<Int, AppIconLoader>()

    private var shrinkNonAdaptiveIcons: Boolean

    private val cf by lazy { ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0f) }) }


    var iconVersion by mutableIntStateOf(0)
        private set

    init {

        val maxMemory = Runtime.getRuntime().maxMemory() / 1024
        val availableCacheSize = (maxMemory / 4).toInt()
        lruCache = AppIconLruCache(availableCacheSize)
        monochromeLruCache = AppIconLruCache((availableCacheSize / 4).coerceAtLeast(1024))


        val availableProcessorsCount = try {
            Runtime.getRuntime().availableProcessors()
        } catch (ignored: Exception) {
            1
        }
        val threadCount = 1.coerceAtLeast(availableProcessorsCount / 2)
        val loadIconExecutor: Executor = Executors.newFixedThreadPool(threadCount)
        dispatcher = loadIconExecutor.asCoroutineDispatcher()
        shrinkNonAdaptiveIcons = false
    }

    fun getCached(packageName: String, userId: Int, size: Int): Bitmap? = get(packageName, userId, size)

    private fun get(packageName: String, userId: Int, size: Int): Bitmap? {
        return lruCache[Triple(packageName, userId, size)]
    }

    private fun put(packageName: String, userId: Int, size: Int, bitmap: Bitmap) {
        if (get(packageName, userId, size) == null) {
            lruCache.put(Triple(packageName, userId, size), bitmap)
        }
    }

    private fun bumpVersion() {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            iconVersion++
        } else {
            launch { iconVersion++ }
        }
    }


    fun invalidatePackage(packageName: String) {
        val keysToRemove = lruCache.snapshot().keys.filter { it.first == packageName }
        keysToRemove.forEach { lruCache.remove(it) }
        val monochromeKeys = monochromeLruCache.snapshot().keys.filter { it.first == packageName }
        monochromeKeys.forEach { monochromeLruCache.remove(it) }
        dominantColorCache.remove(packageName)
        bumpVersion()
    }

    fun clear() {
        lruCache.evictAll()
        monochromeLruCache.evictAll()
        dominantColorCache.clear()
        bumpVersion()
    }

    private val dominantColorCache = ConcurrentHashMap<String, Int>()

    fun getDominantColor(bitmap: Bitmap, packageName: String): Int {
        return dominantColorCache.getOrPut(packageName) {
            val palette = Palette.from(bitmap).generate()
            palette.getDominantColor(0xFFFFFFFF.toInt())
        }
    }






    private fun loadActiveLauncherIcon(context: Context, packageName: String, size: Int): Bitmap? {
        val appContext = context.applicationContext
        val launcherApps = runCatching { appContext.getSystemService<LauncherApps>() }.getOrNull() ?: return null
        val userHandle = Process.myUserHandle()
        val activityInfo = runCatching {
            launcherApps.getActivityList(packageName, userHandle).firstOrNull()
        }.getOrNull() ?: return null

        val densityDpi = appContext.resources.displayMetrics.densityDpi
        val drawable = runCatching {
            activityInfo.getBadgedIcon(densityDpi)
        }.getOrNull() ?: return null

        return runCatching {
            drawable.toBitmap(width = size, height = size, config = Bitmap.Config.ARGB_8888)
        }.getOrNull()
    }

    @SuppressLint("NewApi")
    fun getOrLoadBitmap(context: Context, info: ApplicationInfo, userId: Int, size: Int): Bitmap {
        val cachedBitmap = get(info.packageName, userId, size)
        if (cachedBitmap != null) {
            return cachedBitmap
        }
        val appContext = context.applicationContext
        val bitmap = IconPack.loadIcon(info.packageName)
            ?: loadActiveLauncherIcon(appContext, info.packageName, size)
            ?: run {
                val loader = appIconLoaders.getOrPut(size) {
                    AppIconLoader(size, shrinkNonAdaptiveIcons, appContext)
                }
                loader.loadIcon(info, false)
            }
        put(info.packageName, userId, size, bitmap)
        return bitmap
    }

    @SuppressLint("NewApi")
    fun getOrLoadMonochromeBitmap(
        context: Context,
        info: ApplicationInfo,
        userId: Int,
        size: Int
    ): Bitmap? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            return null
        }

        if (IconPack.isEnabled()) {
            return null
        }

        val key = Triple(info.packageName, userId, size)
        monochromeLruCache[key]?.let { return it }

        val appContext = context.applicationContext
        val launcherApps = runCatching {
            appContext.getSystemService<LauncherApps>()
        }.getOrNull() ?: return null

        val activityInfo = runCatching {
            launcherApps.getActivityList(
                info.packageName,
                Process.myUserHandle()
            ).firstOrNull()
        }.getOrNull() ?: return null

        val adaptiveIcon = runCatching {
            activityInfo.getIcon(
                appContext.resources.displayMetrics.densityDpi
            ) as? AdaptiveIconDrawable
        }.getOrNull() ?: return null

        val monochromeDrawable = runCatching {
            adaptiveIcon.monochrome
        }.getOrNull() ?: return null

        val bitmap = runCatching {
            monochromeDrawable.toBitmap(
                width = size,
                height = size,
                config = Bitmap.Config.ARGB_8888
            )
        }.getOrNull() ?: return null

        monochromeLruCache.put(key, bitmap)
        return bitmap
    }

    @JvmStatic
    fun loadIconBitmapAsync(
        context: Context,
        info: ApplicationInfo,
        userId: Int,
        view: ImageView,
        setColorFilter: Boolean = false
    ): Job {
        return launch {
            val size = view.measuredWidth.let {
                if (it > 0) it else context.resources.getDimensionPixelSize(R.dimen.app_icon_size)
            }
            if (shrinkNonAdaptiveIcons) {
                lruCache.evictAll()
            } else {
                val cachedBitmap = get(info.packageName, userId, size)
                if (cachedBitmap != null) {
                    view.setImageBitmap(cachedBitmap)
                    view.colorFilter = if (setColorFilter) cf else null
                    return@launch
                }
            }

            val bitmap = try {
                withContext(dispatcher) {
                    getOrLoadBitmap(context, info, userId, size)
                }
            } catch (e: CancellationException) {

                return@launch
            } catch (e: Throwable) {
                null
            }

            if (bitmap != null) {
                view.setImageBitmap(bitmap)
            } else {
                view.setImageDrawable(if (HTarget.O) context.packageManager.defaultActivityIcon else null)
            }
            view.colorFilter = if (setColorFilter) cf else null
        }
    }
}
