package com.khaled.frais.features.faces.battery

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class ChargingSession(
    val startTime: Long,
    val endTime: Long,
    val startPercent: Int,
    val endPercent: Int,
    val reachedFull: Boolean
)

data class BatteryHistoryPoint(
    val timestamp: Long,
    val percent: Int,
    val isCharging: Boolean
)

object BatteryFaceRepository {
    private const val PREF_NAME = "frais_battery_face_prefs"
    private const val KEY_SESSIONS = "charging_sessions"
    private const val KEY_HISTORY_POINTS = "battery_history_points"

    fun getChargingSessions(context: Context): List<ChargingSession> {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val jsonStr = prefs.getString(KEY_SESSIONS, "[]") ?: "[]"
        val list = mutableListOf<ChargingSession>()
        runCatching {
            val arr = JSONArray(jsonStr)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                list.add(
                    ChargingSession(
                        startTime = obj.optLong("start_time"),
                        endTime = obj.optLong("end_time"),
                        startPercent = obj.optInt("start_percent"),
                        endPercent = obj.optInt("end_percent"),
                        reachedFull = obj.optBoolean("reached_full")
                    )
                )
            }
        }
        return list
    }

    fun saveSession(context: Context, session: ChargingSession) {
        val sessions = getChargingSessions(context).toMutableList()
        sessions.add(0, session)
        if (sessions.size > 20) sessions.removeAt(sessions.size - 1)
        
        val arr = JSONArray()
        for (s in sessions) {
            val obj = JSONObject().apply {
                put("start_time", s.startTime)
                put("end_time", s.endTime)
                put("start_percent", s.startPercent)
                put("end_percent", s.endPercent)
                put("reached_full", s.reachedFull)
            }
            arr.put(obj)
        }
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_SESSIONS, arr.toString()).apply()
    }

    fun getBatteryHistory(context: Context): List<BatteryHistoryPoint> {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val jsonStr = prefs.getString(KEY_HISTORY_POINTS, "[]") ?: "[]"
        val list = mutableListOf<BatteryHistoryPoint>()
        runCatching {
            val arr = JSONArray(jsonStr)
            val now = System.currentTimeMillis()
            val cutoff = now - (24 * 3600 * 1000L) // last 24 hours
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val ts = obj.optLong("timestamp")
                if (ts >= cutoff) {
                    list.add(
                        BatteryHistoryPoint(
                            timestamp = ts,
                            percent = obj.optInt("percent"),
                            isCharging = obj.optBoolean("is_charging")
                        )
                    )
                }
            }
        }
        return list
    }

    fun recordHistoryPoint(context: Context, percent: Int, isCharging: Boolean) {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val points = getBatteryHistory(context).toMutableList()
        val now = System.currentTimeMillis()
        if (points.isNotEmpty() && (now - points.first().timestamp < 300000L) && points.first().percent == percent) {
            return
        }
        points.add(0, BatteryHistoryPoint(now, percent, isCharging))
        if (points.size > 100) points.removeAt(points.size - 1)

        val arr = JSONArray()
        for (p in points) {
            val obj = JSONObject().apply {
                put("timestamp", p.timestamp)
                put("percent", p.percent)
                put("is_charging", p.isCharging)
            }
            arr.put(obj)
        }
        prefs.edit().putString(KEY_HISTORY_POINTS, arr.toString()).apply()
    }
}
