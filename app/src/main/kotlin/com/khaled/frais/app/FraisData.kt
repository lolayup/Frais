package com.khaled.frais.app

import android.content.pm.ApplicationInfo
import androidx.core.content.edit
import androidx.preference.PreferenceManager
import com.khaled.frais.BuildConfig
import com.khaled.frais.FraisApp.Companion.app
import com.khaled.frais.utils.HFiles
import com.khaled.frais.utils.HPackages
import org.json.JSONArray
import org.json.JSONObject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

object FraisData {
    const val URL_GITHUB = "https://github.com/khaled0528/Frais"
    val VERSION get() = BuildConfig.VERSION_NAME
    private const val KEY_ID = "id"
    private const val KEY_PINNED = "pinned"
    private const val KEY_WHITELISTED = "whitelisted"
    private const val KEY_PRIVATE = "private"
    private const val KEY_SAFE_TO_FREEZE = "safe_to_freeze"
    private const val KEY_EXCLUDE_MOST_USED = "exclude_most_used"
    private const val KEY_HIDDEN_FROM_HOME = "hidden_from_home"
    private const val KEY_HIDE_FROM_LAUNCHER = "hide_from_launcher"
    private const val KEY_UNFROZEN_AT = "unfrozen_at"
    const val BUILTIN_WIDGET_MEDIA = "builtin_media_control"
    const val BUILTIN_WIDGET_STATUS_INFO = "builtin_status_info"
    const val BUILTIN_WIDGET_NOTIFICATION = "builtin_notification_hub"
    const val BUILTIN_WIDGET_ACTIVE_CALL = "builtin_active_call"
    const val KEY_PACKAGE = "package"
    const val KEY_FROZEN = "frozen"
    private const val SORT_BY = "sort_by"
    const val SORT_NAME = "name"
    const val SORT_INSTALL = "install"
    const val SORT_UPDATE = "update"
    const val SORT_USAGE_TIME = "usage_time"
    const val SORT_LAST_USED = "last_used"

    const val SHIZUKU = "shizuku_"
    const val DHIZUKU = "dhizuku_"
    const val STOP = "stop"
    const val DISABLE = "disable"
    const val HIDE = "hide"
    const val SUSPEND = "suspend"
    const val WORKING_MODE = "working_mode"
    const val MODE_DEFAULT = SHIZUKU + SUSPEND
    const val MODE_SHIZUKU_STOP = SHIZUKU + STOP
    const val MODE_SHIZUKU_DISABLE = SHIZUKU + DISABLE
    const val MODE_SHIZUKU_HIDE = SHIZUKU + HIDE
    const val MODE_SHIZUKU_SUSPEND = SHIZUKU + SUSPEND
    const val MODE_DHIZUKU_HIDE = DHIZUKU + HIDE
    const val MODE_DHIZUKU_SUSPEND = DHIZUKU + SUSPEND

    val WORKING_MODE_VALUES = listOf(
        MODE_SHIZUKU_STOP,
        MODE_SHIZUKU_DISABLE,
        MODE_SHIZUKU_SUSPEND,
        MODE_DHIZUKU_SUSPEND
    )

    const val APP_THEME = "app_theme"
    const val FOLLOW_SYSTEM = "follow_system"
    const val THEME_DARK = "theme_dark"
    const val THEME_BLACK = "theme_black"
    val APP_THEME_VALUES = listOf(FOLLOW_SYSTEM, THEME_DARK, THEME_BLACK)
    const val FUZZY_SEARCH = "fuzzy_search"
    const val FLEXIBLE_FILTERS = "flexible_filters"

    const val GRID_COLUMNS = "grid_columns_f"
    const val ICON_SIZE = "icon_size_f"
    const val SHOW_LABELS = "show_labels"
    const val SHOW_FILTER_LABELS = "show_filter_labels"
    const val SPACING_TYPE = "spacing_type"
    const val SHOW_TAGS = "show_tags"
    const val SHOW_SYSTEM_APPS = "show_system_apps"
    const val SHOW_NON_LAUNCHABLE_APPS = "show_non_launchable_apps"
    const val HOME_TAGS_COLLAPSED = "home_tags_collapsed"
    const val HOME_FAVORITES_COLLAPSED = "home_favorites_collapsed"
    const val HIDE_FILTERS = "hide_filters"
    const val GROUP_BY_CATEGORY = "group_by_category"
    const val SHOW_PULSE_DOT = "show_pulse_dot"
    const val LEFT_HANDED = "left_handed"

    const val NEW_APP_BADGE_ENABLED = "new_app_badge_enabled"
    const val NEW_APP_BADGE_DURATION_DAYS = "new_app_badge_duration_days"
    const val NEW_APP_BADGE_STYLE = "new_app_badge_style"
    const val GRAIN_INTENSITY = "grain_intensity"
    const val AUTO_FREEZE_NOTIFICATION = "auto_freeze_notification"
    const val SMART_MAPPING_LOCATION = "smart_mapping_location"
    const val CLOCK_12_HOUR = "clock_12_hour"

    const val CLOCK_SHOW_SECONDS = "clock_show_seconds"
const val WALLPAPER_URI = "wallpaper_uri"
    const val USE_MATERIAL_YOU = "use_material_you"
    const val THEMED_APP_ICONS = "themed_app_icons"
    const val CUSTOM_ACCENT_COLOR = "custom_accent_color"
    const val HIDE_DOCK_ON_SCROLL = "hide_dock_on_scroll"
    const val PULL_TO_SEARCH = "pull_to_search"
    const val STATUS_WIDGET_MODE = "status_widget_mode"
    const val SHIZUKU_PACKAGE_NAME = "shizuku_package_name"
    const val MEDIA_BG_BLUR_ENABLED = "media_bg_blur_enabled"
    const val ELASTIC_CALL_RIBBON = "elastic_call_ribbon"
    const val DIALPAD_TONES = "dialpad_tones"
    const val MUTE_RINGTONE_WITH_VOLUME_BUTTONS =
        "mute_ringtone_with_volume_buttons"
    const val MEDIA_BG_BLUR_INTENSITY = "media_bg_blur_intensity"
    const val MEDIA_BG_SATURATION = "media_bg_saturation"
    const val PENDING_SYSTEM_DYNAMIC_COLOR = "pending_system_dynamic_color"
    const val PREFERRED_SIM_SLOT = "preferred_sim_slot"

    const val ACTION_NONE = "none"

    const val TILE_ACTION = "tile_action"
    val TILE_ACTION_VALUES = listOf(
        ACTION_NONE
    )

    const val LAST_SELECTED_TAG = "last_selected_tag"

    const val SETTINGS_FILTERS_EXPANDED = "settings_filters_expanded"
    const val SETTINGS_SMART_EXPANDED = "settings_smart_expanded"
    const val SETTINGS_APPEARANCE_EXPANDED = "settings_appearance_expanded"
    const val SETTINGS_DATA_EXPANDED = "settings_data_expanded"
    const val SETTINGS_CORE_EXPANDED = "settings_core_expanded"
    const val SETTINGS_EXPANDED_FILTER = "settings_expanded_filter"
    const val DELETED_TAGS = "deleted_tags"
    const val COLLAPSED_CATEGORIES = "collapsed_categories"
    const val CLOSE_ALL_PROTECTED = "close_all_protected"
    const val ACTIVE_SCREEN = "active_screen"
    const val MANUAL_STACKS = "manual_stacks"

    private val sp by lazy {
        PreferenceManager.getDefaultSharedPreferences(app).apply {
            registerOnSharedPreferenceChangeListener { _, _ ->
                kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
                    produceBackup()
                }
            }
        }
    }
    var sortBy: String
        get() = sp.getString(SORT_BY, SORT_NAME) ?: SORT_NAME
        set(value) = sp.edit { putString(SORT_BY, value) }
    val workingMode get() = sp.getString(WORKING_MODE, MODE_DEFAULT)!!
    val appTheme get() = sp.getString(APP_THEME, THEME_BLACK)!!

    const val MAIN_APPS_COLLAPSED = "main_apps_collapsed"
    var mainAppsCollapsed
        get() = sp.getBoolean(MAIN_APPS_COLLAPSED, false)
        set(value) = sp.edit { putBoolean(MAIN_APPS_COLLAPSED, value) }
    val fuzzySearch get() = sp.getBoolean(FUZZY_SEARCH, true)
    var flexibleFilters
        get() = sp.getBoolean(FLEXIBLE_FILTERS, true)
        set(value) = sp.edit { putBoolean(FLEXIBLE_FILTERS, value) }
    val tileAction get() = sp.getString(TILE_ACTION, ACTION_NONE)!!
    val iconPack get() = sp.getString("icon_pack", ACTION_NONE)!!

    var showPulseDot
        get() = sp.getBoolean(SHOW_PULSE_DOT, true)
        set(value) = sp.edit { putBoolean(SHOW_PULSE_DOT, value) }

    var grainIntensity
        get() = sp.getFloat(GRAIN_INTENSITY, 0.0f)
        set(value) = sp.edit { putFloat(GRAIN_INTENSITY, value) }

    var useMaterialYou
        get() = sp.getBoolean(USE_MATERIAL_YOU, false)
        set(value) = sp.edit { putBoolean(USE_MATERIAL_YOU, value) }

    var customAccentColor
        get() = sp.getString(CUSTOM_ACCENT_COLOR, "") ?: ""
        set(value) = sp.edit { putString(CUSTOM_ACCENT_COLOR, value) }

    var statusWidgetMode
        get() = sp.getString(STATUS_WIDGET_MODE, "NEUTRAL") ?: "NEUTRAL"
        set(value) = sp.edit { putString(STATUS_WIDGET_MODE, value) }

    var shizukuPackageName: String
        get() = sp.getString(SHIZUKU_PACKAGE_NAME, "rikka.app.shizuku") ?: "rikka.app.shizuku"
        set(value) = sp.edit { putString(SHIZUKU_PACKAGE_NAME, value) }



    var smartMappingLocation
        get() = sp.getBoolean(SMART_MAPPING_LOCATION, true)
        set(value) = sp.edit { putBoolean(SMART_MAPPING_LOCATION, value) }

    var clock12Hour
        get() = sp.getBoolean(CLOCK_12_HOUR, false)
        set(value) = sp.edit { putBoolean(CLOCK_12_HOUR, value) }
    var clockShowSeconds
        get() = sp.getBoolean(CLOCK_SHOW_SECONDS, false)
        set(value) = sp.edit { putBoolean(CLOCK_SHOW_SECONDS, value) }

    var wallpaperUri: String?
        get() = sp.getString(WALLPAPER_URI, null)
        set(value) = sp.edit { putString(WALLPAPER_URI, value) }

    var mediaBgBlurEnabled: Boolean
        get() = sp.getBoolean(MEDIA_BG_BLUR_ENABLED, true)
        set(value) = sp.edit { putBoolean(MEDIA_BG_BLUR_ENABLED, value) }

    var elasticCallRibbon: Boolean
        get() = sp.getBoolean(ELASTIC_CALL_RIBBON, false)
        set(value) = sp.edit { putBoolean(ELASTIC_CALL_RIBBON, value) }

    var muteRingtoneWithVolumeButtons: Boolean
        get() = sp.getBoolean(MUTE_RINGTONE_WITH_VOLUME_BUTTONS, false)
        set(value) = sp.edit {
            putBoolean(MUTE_RINGTONE_WITH_VOLUME_BUTTONS, value)
        }

    var mediaBgBlurIntensity: Float
        get() = sp.getFloat(MEDIA_BG_BLUR_INTENSITY, 0.8f)
        set(value) = sp.edit { putFloat(MEDIA_BG_BLUR_INTENSITY, value) }

    var mediaBgSaturation: Float
        get() = sp.getFloat(MEDIA_BG_SATURATION, 1.0f)
        set(value) = sp.edit { putFloat(MEDIA_BG_SATURATION, value) }

    var pendingSystemDynamicColor: String?
        get() = sp.getString(PENDING_SYSTEM_DYNAMIC_COLOR, null)
        set(value) = sp.edit { putString(PENDING_SYSTEM_DYNAMIC_COLOR, value) }

    var preferredSimSlot: Int
        get() = sp.getInt(PREFERRED_SIM_SLOT, -1)
        set(value) = sp.edit { putInt(PREFERRED_SIM_SLOT, value) }

    var lastSelectedTag: Int
        get() = sp.getInt(LAST_SELECTED_TAG, 0)
        set(value) = sp.edit { putInt(LAST_SELECTED_TAG, value) }

    val gridColumns get() = sp.getFloat(GRID_COLUMNS, 4f).toInt()
    val iconSize get() = sp.getFloat(ICON_SIZE, 64f)
    val showLabels get() = sp.getBoolean(SHOW_LABELS, true)
    var showFilterLabels
        get() = sp.getBoolean(SHOW_FILTER_LABELS, true)
        set(value) = sp.edit { putBoolean(SHOW_FILTER_LABELS, value) }
    val spacingType get() = sp.getString(SPACING_TYPE, "comfortable")!!

    var showTags
        get() = sp.getString(SHOW_TAGS, "always") ?: "always"
        set(value) = sp.edit { putString(SHOW_TAGS, value) }

    var showNonLaunchableApps
        get() = sp.getBoolean(SHOW_NON_LAUNCHABLE_APPS, false)
        set(value) = sp.edit { putBoolean(SHOW_NON_LAUNCHABLE_APPS, value) }

    var showSystemApps
        get() = sp.getBoolean(SHOW_SYSTEM_APPS, true)
        set(value) = sp.edit { putBoolean(SHOW_SYSTEM_APPS, value) }

    var homeTagsCollapsed
        get() = sp.getBoolean(HOME_TAGS_COLLAPSED, false)
        set(value) = sp.edit { putBoolean(HOME_TAGS_COLLAPSED, value) }

    var homeFavoritesCollapsed
        get() = sp.getBoolean(HOME_FAVORITES_COLLAPSED, false)
        set(value) = sp.edit { putBoolean(HOME_FAVORITES_COLLAPSED, value) }

    var hideFilters
        get() = sp.getBoolean(HIDE_FILTERS, false)
        set(value) = sp.edit { putBoolean(HIDE_FILTERS, value) }

    var groupByCategory
        get() = sp.getBoolean(GROUP_BY_CATEGORY, false)
        set(value) = sp.edit { putBoolean(GROUP_BY_CATEGORY, value) }

    var newAppBadgeEnabled
        get() = sp.getBoolean(NEW_APP_BADGE_ENABLED, true)
        set(value) = sp.edit { putBoolean(NEW_APP_BADGE_ENABLED, value) }

    var newAppBadgeDurationDays
        get() = sp.getInt(NEW_APP_BADGE_DURATION_DAYS, 2)
        set(value) = sp.edit { putInt(NEW_APP_BADGE_DURATION_DAYS, value) }

    var newAppBadgeStyle
        get() = sp.getString(NEW_APP_BADGE_STYLE, "PILL") ?: "PILL"
        set(value) = sp.edit { putString(NEW_APP_BADGE_STYLE, value) }

    var closeAllProtectedApps: Set<String>
        get() = sp.getStringSet(CLOSE_ALL_PROTECTED, emptySet()) ?: emptySet()
        set(value) = sp.edit { putStringSet(CLOSE_ALL_PROTECTED, value) }

    var collapsedCategories: Set<String>
        get() = sp.getStringSet(COLLAPSED_CATEGORIES, emptySet()) ?: emptySet()
        set(value) = sp.edit { putStringSet(COLLAPSED_CATEGORIES, value) }

    var activeScreen: Int
        get() = sp.getInt(ACTIVE_SCREEN, 0)
        set(value) = sp.edit { putInt(ACTIVE_SCREEN, value) }

    private val manualStacksLock = Any()

    var manualStacks: List<StackMetadata>
        get() = synchronized(manualStacksLock) {
            if (!HFiles.exists(stacksPath)) return@synchronized emptyList()

            val jsonText = HFiles.read(stacksPath)
            if (jsonText == null) {
                android.util.Log.e("FraisData", "Failed to read stacks.json.")
                return@synchronized emptyList()
            }

            parseManualStacks(jsonText) ?: emptyList()
        }
        set(value) {
            val saved = synchronized(manualStacksLock) {
                writeManualStacks(value)
            }

            if (saved) {
                runCatching { produceBackup() }
            }
        }

    private fun writeManualStacks(value: List<StackMetadata>): Boolean {
        if (HFiles.exists(stacksPath)) {
            val existingJson = HFiles.read(stacksPath)
            if (existingJson == null) {
                android.util.Log.e(
                    "FraisData",
                    "Refusing to overwrite stacks.json: read failed."
                )
                return false
            }

            if (parseManualStacks(existingJson) == null) {
                android.util.Log.e(
                    "FraisData",
                    "Refusing to overwrite invalid stacks.json."
                )
                return false
            }
        }

        if (!HFiles.exists(dir) && !HFiles.createDirectories(dir)) {
            android.util.Log.e(
                "FraisData",
                "Failed to create directory for stacks.json."
            )
            return false
        }

        val array = JSONArray()
        value.forEach { stack ->
            array.put(JSONObject().apply {
                put("id", stack.id)
                put("packageNames", JSONArray(stack.packageNames))
                stack.title?.let { put("title", it) }
                put("isPinned", stack.isPinned)
            })
        }

        val written = HFiles.write(stacksPath, array.toString())
        if (!written) {
            android.util.Log.e("FraisData", "Failed to write stacks.json.")
        }
        return written
    }

    /**
     * Saves stack metadata and optionally app metadata, then creates one backup.
     * Each file is written atomically, but the pair is not a single filesystem transaction.
     */
    fun saveStackAndApps(
        stacks: List<StackMetadata>,
        saveApps: Boolean = false
    ): Boolean {
        val saved = synchronized(manualStacksLock) {
            if (!writeManualStacks(stacks)) {
                return@synchronized false
            }

            if (saveApps && !writeAppsFile()) {
                android.util.Log.e(
                    "FraisData",
                    "Stack data was written, but apps.json could not be saved."
                )
                return@synchronized false
            }

            true
        }

        if (saved) {
            runCatching { produceBackup() }
        }

        return saved
    }

    private fun parseManualStacks(jsonText: String): List<StackMetadata>? =
        runCatching {
            val array = JSONArray(jsonText)
            List(array.length()) { i ->
                val obj = array.getJSONObject(i)
                val pkgs = obj.getJSONArray("packageNames")
                StackMetadata(
                    id = obj.getString("id"),
                    packageNames = List(pkgs.length()) { j -> pkgs.getString(j) },
                    title = obj.optString("title").takeIf { it.isNotEmpty() },
                    isPinned = obj.optBoolean("isPinned", false)
                )
            }
        }.onFailure {
            android.util.Log.e("FraisData", "Failed to parse stacks.json.", it)
        }.getOrNull()

    private val dir = "${app.filesDir.path}/v1"
    private val appsPath = "$dir/apps.json"
    private val tagsPath = "$dir/tags.json"
    private val widgetsPath = "$dir/widgets.json"
    private val stacksPath = "$dir/stacks.json"

    private val backupDir = "${app.getExternalFilesDir(android.os.Environment.DIRECTORY_DOCUMENTS)?.path ?: "${app.filesDir.path}/backup"}/Frais"
    private val backupPath = "$backupDir/config_backup.json"

    fun init() {
        if (!HFiles.exists(dir)) HFiles.createDirectories(dir)

        val firstInitialization = !sp.getBoolean("has_initialized", false)

        // Restore missing files individually. Never overwrite existing user data.
        if (HFiles.exists(backupPath)) {
            importBackup(restorePreferences = firstInitialization)
        }

        if (firstInitialization) {
            sp.edit(commit = true) {
                putBoolean("has_initialized", true)
            }
        }
    }

    @Synchronized
    private fun importBackup(restorePreferences: Boolean) {
        runCatching {
            val jsonText = HFiles.read(backupPath)
            if (jsonText.isNullOrEmpty()) return
            val root = JSONObject(jsonText)


            if (!HFiles.exists(dir)) HFiles.createDirectories(dir)
            if (root.has("apps") && (!HFiles.exists(appsPath) || HFiles.read(appsPath).isNullOrBlank())) {
                HFiles.write(appsPath, root.getJSONArray("apps").toString())
            }
            if (root.has("tags") && (!HFiles.exists(tagsPath) || HFiles.read(tagsPath).isNullOrBlank())) {
                HFiles.write(tagsPath, root.getJSONArray("tags").toString())
            }
            if (root.has("widgets") && (!HFiles.exists(widgetsPath) || HFiles.read(widgetsPath).isNullOrBlank())) {
                HFiles.write(widgetsPath, root.getJSONArray("widgets").toString())
            }
            if (root.has("stacks") && (!HFiles.exists(stacksPath) || HFiles.read(stacksPath).isNullOrBlank())) {
                HFiles.write(stacksPath, root.getJSONArray("stacks").toString())
            }


            if (restorePreferences && root.has("prefs")) {
                val prefs = root.getJSONObject("prefs")
                sp.edit(commit = true) {
                    prefs.keys().forEach { key ->
                        val value = prefs.get(key)
                        when (value) {
                            is Boolean -> putBoolean(key, value)
                            is Int -> putInt(key, value)
                            is Long -> putLong(key, value)
                            is Float -> putFloat(key, value)
                            is String -> putString(key, value)
                        }
                    }
                }
            }
        }
    }

    @Synchronized
    private fun produceBackup() {
        if (!sp.getBoolean("backup_enabled", true)) return

        runCatching {
            if (!HFiles.exists(backupDir)) {
                if (!HFiles.createDirectories(backupDir)) return
            }

            val root = JSONObject()

            val appsJsonText = HFiles.read(appsPath)
            if (!appsJsonText.isNullOrEmpty()) root.put("apps", JSONArray(appsJsonText))

            val tagsJsonText = HFiles.read(tagsPath)
            if (!tagsJsonText.isNullOrEmpty()) root.put("tags", JSONArray(tagsJsonText))

            val widgetsJsonText = HFiles.read(widgetsPath)
            if (!widgetsJsonText.isNullOrEmpty()) root.put("widgets", JSONArray(widgetsJsonText))

            val stacksJsonText = HFiles.read(stacksPath)
            if (!stacksJsonText.isNullOrEmpty()) root.put("stacks", JSONArray(stacksJsonText))

            val prefsJson = JSONObject()
            sp.all.forEach { (key, value) ->

                if (value != null && key != "active_screen" && key != "is_initial_load") {
                    prefsJson.put(key, value)
                }
            }
            root.put("prefs", prefsJson)

            HFiles.write(backupPath, root.toString())
        }
    }

    data class Tag(
        val id: Int,
        var name: String,
        var icon: String = "🏷️",
        var color: Int? = null,
        var isBuiltIn: Boolean = false,
        var isEnabled: Boolean = true,
        var order: Int = 0
    )

    data class StackMetadata(
        val id: String,
        val packageNames: List<String>,
        var title: String? = null,
        var isPinned: Boolean = false
    )

    data class WidgetMetadata(
        val appWidgetId: Int,
        val provider: String,
        var order: Int = 0,
        var height: Int = -1,
        var widthFraction: Float = 1.0f,
        var span: Int = 2,
        var isMinimized: Boolean = false
    )

    data class AppMetadata(
        val packageName: String,
        var pinned: Boolean = false,
        var whitelisted: Boolean = false,
        var isPrivate: Boolean = false,
        var isSafeToFreeze: Boolean = false,
        var excludeMostUsed: Boolean = false,
        var hiddenFromHome: Boolean = false,
        var hideFromLauncher: Boolean = false,
        var unfrozenAt: Long = 0L,
        var searchCount: Int = 0,
        var manualTagId: Int? = null,
        val excludedTagIds: MutableList<Int> = java.util.Collections.synchronizedList(mutableListOf())
    )

    private val metadataMap: java.util.concurrent.ConcurrentHashMap<String, AppMetadata> by lazy {
        java.util.concurrent.ConcurrentHashMap<String, AppMetadata>().apply {
            runCatching {
                val jsonText = HFiles.read(appsPath)
                if (jsonText.isNullOrEmpty()) return@apply
                val json = JSONArray(jsonText)
                for (i in 0 until json.length()) {
                    val obj = json.getJSONObject(i)
                    val pkg = obj.getString(KEY_PACKAGE)

                    put(pkg, AppMetadata(
                        packageName = pkg,
                        pinned = obj.optBoolean(KEY_PINNED),
                        whitelisted = obj.optBoolean(KEY_WHITELISTED),
                        isPrivate = obj.optBoolean(KEY_PRIVATE),
                        isSafeToFreeze = obj.optBoolean(KEY_SAFE_TO_FREEZE),
                        excludeMostUsed = obj.optBoolean(KEY_EXCLUDE_MOST_USED),
                        hiddenFromHome = obj.optBoolean(KEY_HIDDEN_FROM_HOME),
                        hideFromLauncher = obj.optBoolean(KEY_HIDE_FROM_LAUNCHER),
                        unfrozenAt = obj.optLong(KEY_UNFROZEN_AT, 0L),
                        searchCount = obj.optInt("searchCount", 0),
                        manualTagId = if (obj.has("manualTagId")) {
                            val id = obj.getInt("manualTagId")
                            if (id == -1) null else id
                        } else {
                            obj.optJSONArray("tagIds")?.let {
                                if (it.length() > 0) it.getInt(0) else null
                            }
                        },
                        excludedTagIds = java.util.Collections.synchronizedList(obj.optJSONArray("excludedTagIds")?.let {
                            MutableList(it.length()) { index -> it.getInt(index) }
                        } ?: mutableListOf())
                    ))
                }
            }
        }
    }

    fun getMetadata(packageName: String): AppMetadata {
        return metadataMap.getOrPut(packageName) { AppMetadata(packageName) }
    }

    private fun writeAppsFile(): Boolean {
        if (!HFiles.exists(dir) && !HFiles.createDirectories(dir)) {
            android.util.Log.e("FraisData", "Failed to create directory for apps.json.")
            return false
        }

        val list = metadataMap.values.toList()
        val json = JSONArray().run {
            list.forEach {
                if (
                    it.pinned ||
                    it.whitelisted ||
                    it.isPrivate ||
                    it.isSafeToFreeze ||
                    it.excludeMostUsed ||
                    it.hiddenFromHome ||
                    it.hideFromLauncher ||
                    it.unfrozenAt > 0L ||
                    it.searchCount > 0 ||
                    it.manualTagId != null ||
                    it.excludedTagIds.isNotEmpty()
                ) {
                    put(
                        JSONObject()
                            .put(KEY_PACKAGE, it.packageName)
                            .put(KEY_PINNED, it.pinned)
                            .put(KEY_WHITELISTED, it.whitelisted)
                            .put(KEY_PRIVATE, it.isPrivate)
                            .put(KEY_SAFE_TO_FREEZE, it.isSafeToFreeze)
                            .put(KEY_EXCLUDE_MOST_USED, it.excludeMostUsed)
                            .put(KEY_HIDDEN_FROM_HOME, it.hiddenFromHome)
                            .put(KEY_HIDE_FROM_LAUNCHER, it.hideFromLauncher)
                            .put(KEY_UNFROZEN_AT, it.unfrozenAt)
                            .put("searchCount", it.searchCount)
                            .put("manualTagId", it.manualTagId ?: -1)
                            .put(
                                "excludedTagIds",
                                JSONArray(
                                    synchronized(it.excludedTagIds) {
                                        it.excludedTagIds.toList()
                                    }
                                )
                            )
                    )
                }
            }
            toString()
        }

        val written = HFiles.write(appsPath, json)
        if (!written) {
            android.util.Log.e("FraisData", "Failed to write apps.json.")
        }
        return written
    }

    @Synchronized
    fun saveApps() {
        if (writeAppsFile()) {
            produceBackup()
        }
    }

    @Synchronized
    fun resetAllData() {
        runCatching {
            metadataMap.clear()
            HFiles.write(appsPath, "[]")
            HFiles.write(tagsPath, "[]")
            HFiles.write(widgetsPath, "[]")
            HFiles.write(stacksPath, "[]")
            sp.edit(commit = true) { clear() }
            saveApps()
        }
    }

    const val TAG_ID_MOST_USED = -15
    const val TAG_ID_GAMES = -1
    const val TAG_ID_SOCIAL = -2
    const val TAG_ID_COMMUNICATION = -3
    const val TAG_ID_PRODUCTIVITY = -4
    const val TAG_ID_MEDIA = -5
    const val TAG_ID_PHOTOGRAPHY = -6
    const val TAG_ID_FINANCE = -7
    const val TAG_ID_EDUCATION = -8
    const val TAG_ID_TOOLS = -9
    const val TAG_ID_BROWSERS = -10
    const val TAG_ID_SHOPPING = -11
    const val TAG_ID_DEVELOPMENT = -16
    const val TAG_ID_TRAVEL = -17
    const val TAG_ID_HEALTH = -18
    const val TAG_ID_SYSTEM = -12
    const val TAG_ID_USER = -13
    const val TAG_ID_OTHER = -14

    private val builtInTags = listOf(
        Tag(TAG_ID_MOST_USED, "Most Used", "🔥", isBuiltIn = true, order = -1),
        Tag(TAG_ID_SOCIAL, "Social", "👥", isBuiltIn = true),
        Tag(TAG_ID_COMMUNICATION, "Communication", "💬", isBuiltIn = true),
        Tag(TAG_ID_PRODUCTIVITY, "Productivity", "💼", isBuiltIn = true),
        Tag(TAG_ID_MEDIA, "Media", "🎬", isBuiltIn = true),
        Tag(TAG_ID_PHOTOGRAPHY, "Photography", "📷", isBuiltIn = true),
        Tag(TAG_ID_FINANCE, "Finance", "💰", isBuiltIn = true),
        Tag(TAG_ID_EDUCATION, "Education", "🎓", isBuiltIn = true),
        Tag(TAG_ID_TOOLS, "Tools", "🔧", isBuiltIn = true),
        Tag(TAG_ID_BROWSERS, "Browsers", "🌐", isBuiltIn = true),
        Tag(TAG_ID_SHOPPING, "Shopping", "🛍️", isBuiltIn = true),
        Tag(TAG_ID_DEVELOPMENT, "Development", "💻", isBuiltIn = true),
        Tag(TAG_ID_TRAVEL, "Travel", "✈️", isBuiltIn = true),
        Tag(TAG_ID_HEALTH, "Health", "❤️", isBuiltIn = true),
        Tag(TAG_ID_OTHER, "Other", "📦", isBuiltIn = true)
    )

    val tags: MutableList<Tag> by lazy {
        val deletedIds = sp.getStringSet(DELETED_TAGS, emptySet())?.mapNotNull { it.toIntOrNull() }?.toSet() ?: emptySet()
        java.util.Collections.synchronizedList(mutableListOf<Tag>().apply {
            addAll(builtInTags.filter { it.id !in deletedIds })
            runCatching {
                val jsonText = HFiles.read(tagsPath)
                if (jsonText.isNullOrEmpty()) return@apply
                val json = JSONArray(jsonText)
                for (i in 0 until json.length()) {
                    val obj = json.getJSONObject(i)
                    val id = obj.getInt(KEY_ID)
                    if (id in deletedIds) continue

                    val name = obj.getString("name")
                    val icon = obj.optString("icon", "🏷️")
                    val color = obj.optInt("color").takeIf { obj.has("color") }
                    val isEnabled = obj.optBoolean("isEnabled", true)
                    val order = obj.optInt("order", 0)

                    val existing = find { it.id == id }
                    if (existing != null) {
                        existing.name = name
                        existing.icon = icon
                        existing.color = color
                        existing.isEnabled = isEnabled
                        existing.order = order
                    } else {
                        add(Tag(id, name, icon, color, isBuiltIn = false, isEnabled, order))
                    }
                }
            }
            sortBy { it.order }
        })
    }

    val widgets: MutableList<WidgetMetadata> by lazy {
        java.util.Collections.synchronizedList(mutableListOf<WidgetMetadata>().apply {
            runCatching {
                val jsonText = HFiles.read(widgetsPath)
                if (jsonText.isNullOrEmpty()) return@apply
                val json = JSONArray(jsonText)
                for (i in 0 until json.length()) {
                    val obj = json.getJSONObject(i)
                    add(WidgetMetadata(
                        appWidgetId = obj.getInt("appWidgetId"),
                        provider = obj.getString("provider"),
                        order = obj.optInt("order", i),
                        height = obj.optInt("height", -1),
                        widthFraction = obj.optDouble("widthFraction", 1.0).toFloat(),
                        span = obj.optInt("span", 2).coerceIn(1, 2),
                        isMinimized = obj.optBoolean("isMinimized", false)
                    ))
                }
            }
            removeAll { it.provider == BUILTIN_WIDGET_STATUS_INFO }
            sortBy { it.order }
        })
    }

    @Synchronized
    fun saveWidgets() {
        if (!HFiles.exists(dir)) HFiles.createDirectories(dir)
        val list = synchronized(widgets) { widgets.toList() }
        HFiles.write(widgetsPath, JSONArray().run {
            list.forEach {
                put(JSONObject()
                    .put("appWidgetId", it.appWidgetId)
                    .put("provider", it.provider)
                    .put("order", it.order)
                    .put("height", it.height)
                    .put("widthFraction", it.widthFraction)
                    .put("span", it.span)
                    .put("isMinimized", it.isMinimized))
            }
            toString()
        })
        produceBackup()
    }

    @Synchronized
    fun saveTags() {
        if (!HFiles.exists(dir)) HFiles.createDirectories(dir)
        val list = synchronized(tags) { tags.toList() }
        HFiles.write(tagsPath, JSONArray().run {
            list.forEach {
                put(JSONObject()
                    .put(KEY_ID, it.id)
                    .put("name", it.name)
                    .put("icon", it.icon)
                    .put("isEnabled", it.isEnabled)
                    .put("order", it.order)
                    .apply {
                        it.color?.let { c -> put("color", c) }
                    })
            }
            toString()
        })
        produceBackup()
    }

    val dismissedMissedCallIds: MutableSet<String> by lazy {
        mutableSetOf<String>().apply {
            runCatching {
                val jsonText = HFiles.read("$dir/dismissed_missed.json")
                if (!jsonText.isNullOrEmpty()) {
                    val arr = JSONArray(jsonText)
                    for (i in 0 until arr.length()) {
                        add(arr.getString(i))
                    }
                }
            }
        }
    }

    @Synchronized
    fun saveDismissedMissedCalls() {
        if (!HFiles.exists(dir)) HFiles.createDirectories(dir)
        val list = synchronized(dismissedMissedCallIds) { dismissedMissedCallIds.toList() }
        HFiles.write("$dir/dismissed_missed.json", JSONArray(list).toString())
    }

    @Synchronized
    fun addTag(name: String, icon: String = "🏷️", color: Int? = null) {
        val nextId = (synchronized(tags) { tags.maxOfOrNull { it.id } } ?: 0) + 1
        tags.add(Tag(nextId, name, icon, color))
        saveTags()
    }

    @Synchronized
    fun deleteTag(id: Int) {
        tags.removeAll { it.id == id }
        val deletedIds = sp.getStringSet(DELETED_TAGS, emptySet())?.toMutableSet() ?: mutableSetOf()
        deletedIds.add(id.toString())
        sp.edit { putStringSet(DELETED_TAGS, deletedIds) }

        saveTags()
        val metadataList = synchronized(metadataMap) { metadataMap.values.toList() }
        metadataList.forEach {
            if (it.manualTagId == id) it.manualTagId = null
        }
        saveApps()
    }

    @Synchronized
    fun updateTag(tag: Tag) {
        val index = synchronized(tags) { tags.indexOfFirst { it.id == tag.id } }
        if (index != -1) {
            tags[index] = tag
            saveTags()
        }
    }

    private val tagColors = listOf(
        0xFFE57373.toInt(), 0xFFF06292.toInt(), 0xFFBA68C8.toInt(), 0xFF9575CD.toInt(),
        0xFF7986CB.toInt(), 0xFF64B5F6.toInt(), 0xFF4FC3F7.toInt(), 0xFF4DD0E1.toInt(),
        0xFF4DB6AC.toInt(), 0xFF81C784.toInt(), 0xFFAED581.toInt(), 0xFFDCE775.toInt(),
        0xFFFFF176.toInt(), 0xFFFFD54F.toInt(), 0xFFFFB74D.toInt(), 0xFFFF8A65.toInt()
    )

    fun getTagColor(tag: Tag): Int {
        return tag.color ?: tagColors[Math.abs(tag.name.hashCode()) % tagColors.size]
    }

    fun getQuickSettingClicks(typeName: String): Int {
        return sp.getInt("qs_clicks_$typeName", 0)
    }

    fun incrementQuickSettingClicks(typeName: String) {
        val current = getQuickSettingClicks(typeName)
        sp.edit { putInt("qs_clicks_$typeName", current + 1) }
    }
}
