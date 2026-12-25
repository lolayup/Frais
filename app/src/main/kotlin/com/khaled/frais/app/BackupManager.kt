package com.khaled.frais.app

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.provider.CallLog
import androidx.preference.PreferenceManager
import com.khaled.frais.FraisApp.Companion.app
import com.khaled.frais.utils.HFiles
import com.khaled.frais.utils.HUI
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

object BackupManager {

    suspend fun exportData(context: Context, uri: Uri): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val root = JSONObject()


            val appsJson = HFiles.read("${app.filesDir.path}/v1/apps.json")
            if (appsJson != null) root.put("apps", JSONArray(appsJson))


            val tagsJson = HFiles.read("${app.filesDir.path}/v1/tags.json")
            if (tagsJson != null) root.put("tags", JSONArray(tagsJson))


            val widgetsJson = HFiles.read("${app.filesDir.path}/v1/widgets.json")
            if (widgetsJson != null) root.put("widgets", JSONArray(widgetsJson))


            val stacksJson = HFiles.read("${app.filesDir.path}/v1/stacks.json")
            if (stacksJson != null) root.put("stacks", JSONArray(stacksJson))


            val recentsArray = getRecentsJsonArray()
            if (recentsArray.length() > 0) {
                root.put("recents", recentsArray)
            }


            val prefs = JSONObject()
            val sp = PreferenceManager.getDefaultSharedPreferences(app)
            sp.all.forEach { (key, value) ->
                if (value != null && key != "active_screen" && key != "is_initial_load") {
                    if (value is Set<*>) {
                        prefs.put(key, JSONArray(value))
                    } else {
                        prefs.put(key, value)
                    }
                }
            }
            root.put("prefs", prefs)

            context.contentResolver.openOutputStream(uri)?.use {
                it.write(root.toString(2).toByteArray())
            }
            true
        }.getOrDefault(false)
    }

    suspend fun importData(context: Context, uri: Uri): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val jsonText = context.contentResolver.openInputStream(uri)?.use {
                it.bufferedReader().readText()
            } ?: return@runCatching false

            val root = JSONObject(jsonText)
            val dir = "${app.filesDir.path}/v1"
            if (!HFiles.exists(dir)) HFiles.createDirectories(dir)


            if (root.has("apps")) {
                HFiles.write("$dir/apps.json", root.getJSONArray("apps").toString())
            }


            if (root.has("tags")) {
                HFiles.write("$dir/tags.json", root.getJSONArray("tags").toString())
            }


            if (root.has("widgets")) {
                HFiles.write("$dir/widgets.json", root.getJSONArray("widgets").toString())
            }


            if (root.has("stacks")) {
                HFiles.write("$dir/stacks.json", root.getJSONArray("stacks").toString())
            }


            if (root.has("recents")) {
                restoreRecentsFromJson(root.getJSONArray("recents"))
            }


            if (root.has("prefs")) {
                val prefs = root.getJSONObject("prefs")
                val sp = PreferenceManager.getDefaultSharedPreferences(app)
                sp.edit().apply {
                    prefs.keys().forEach { key ->
                        val value = prefs.get(key)
                        when (value) {
                            is Boolean -> putBoolean(key, value)
                            is Int -> putInt(key, value)
                            is Long -> putLong(key, value)
                            is Float -> putFloat(key, value)
                            is String -> putString(key, value)
                            is Double -> putFloat(key, value.toFloat())
                            is JSONArray -> {
                                val set = mutableSetOf<String>()
                                for (i in 0 until value.length()) {
                                    set.add(value.getString(i))
                                }
                                putStringSet(key, set)
                            }
                        }
                    }
                    apply()
                }
            }

            withContext(Dispatchers.Main) {
                HUI.showToast("Import successful. Restarting...")
                delay(1000)
                HUI.forceRestart()
            }
            true
        }.getOrDefault(false)
    }

    private fun getRecentsJsonArray(): JSONArray {
        val array = JSONArray()
        runCatching {
            val cursor = app.contentResolver.query(
                CallLog.Calls.CONTENT_URI,
                arrayOf(
                    CallLog.Calls.CACHED_NAME,
                    CallLog.Calls.NUMBER,
                    CallLog.Calls.TYPE,
                    CallLog.Calls.DATE,
                    CallLog.Calls.DURATION
                ),
                null, null,
                CallLog.Calls.DATE + " DESC LIMIT 50"
            )
            cursor?.use {
                val nameCol = it.getColumnIndex(CallLog.Calls.CACHED_NAME)
                val numCol = it.getColumnIndex(CallLog.Calls.NUMBER)
                val typeCol = it.getColumnIndex(CallLog.Calls.TYPE)
                val dateCol = it.getColumnIndex(CallLog.Calls.DATE)
                val durCol = it.getColumnIndex(CallLog.Calls.DURATION)

                while (it.moveToNext()) {
                    val name = if (nameCol != -1) it.getString(nameCol) ?: "" else ""
                    val number = if (numCol != -1) it.getString(numCol) ?: "" else ""
                    val type = if (typeCol != -1) it.getInt(typeCol) else CallLog.Calls.INCOMING_TYPE
                    val date = if (dateCol != -1) it.getLong(dateCol) else 0L
                    val duration = if (durCol != -1) it.getLong(durCol) else 0L

                    if (number.isNotBlank()) {
                        array.put(JSONObject().apply {
                            put("name", name)
                            put("number", number)
                            put("type", type)
                            put("date", date)
                            put("duration", duration)
                        })
                    }
                }
            }
        }
        return array
    }

    private fun restoreRecentsFromJson(jsonArray: JSONArray) {
        runCatching {
            val cr = app.contentResolver
            for (i in 0 until jsonArray.length()) {
                val obj = jsonArray.getJSONObject(i)
                val values = ContentValues().apply {
                    put(CallLog.Calls.CACHED_NAME, obj.optString("name"))
                    put(CallLog.Calls.NUMBER, obj.optString("number"))
                    put(CallLog.Calls.TYPE, obj.optInt("type", CallLog.Calls.INCOMING_TYPE))
                    put(CallLog.Calls.DATE, obj.optLong("date", System.currentTimeMillis()))
                    put(CallLog.Calls.DURATION, obj.optLong("duration", 0L))
                    put(CallLog.Calls.NEW, 0)
                }
                cr.insert(CallLog.Calls.CONTENT_URI, values)
            }
        }
    }
}
