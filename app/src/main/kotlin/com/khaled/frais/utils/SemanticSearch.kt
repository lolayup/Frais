package com.khaled.frais.utils

import com.khaled.frais.app.AppInfo
import com.khaled.frais.app.FraisData
import java.util.Locale





object SemanticSearch {

    private val aliases = buildMap<String, Int> {
        fun add(tagId: Int, vararg words: String) {
            words.forEach { put(normalize(it), tagId) }
        }

        add(
            FraisData.TAG_ID_COMMUNICATION,
            "message", "messages", "messege", "mesage",
            "messaging", "messenger", "messangers", "msg",
            "chat", "chats", "text", "texts", "texting",
            "sms", "mms", "inbox", "talk", "calling"
        )

        add(
            FraisData.TAG_ID_SOCIAL,
            "social", "network", "networks", "friends",
            "community", "communities", "social media",
            "sharing", "followers"
        )

        add(
            FraisData.TAG_ID_MEDIA,
            "music", "song", "songs", "listen", "listening",
            "audio", "video", "videos", "movie", "movies",
            "watch", "watching", "stream", "streaming",
            "podcast", "podcasts", "entertainment"
        )

        add(
            FraisData.TAG_ID_PHOTOGRAPHY,
            "photo", "photos", "picture", "pictures",
            "image", "images", "camera", "photography",
            "selfie", "selfies", "gallery", "editing"
        )

        add(
            FraisData.TAG_ID_FINANCE,
            "money", "payment", "payments", "pay",
            "bank", "banking", "wallet", "finance",
            "financial", "transfer", "transfers",
            "budget", "investment", "investing"
        )

        add(
            FraisData.TAG_ID_PRODUCTIVITY,
            "notes", "note", "notepad", "tasks", "task",
            "todo", "to do", "calendar", "schedule",
            "reminder", "reminders", "documents",
            "office", "writing", "work", "productivity"
        )

        add(
            FraisData.TAG_ID_BROWSERS,
            "browser", "browsers", "browse", "browsing",
            "internet", "web", "surfing", "search engine"
        )

        add(
            FraisData.TAG_ID_SHOPPING,
            "shopping", "shop", "store", "buy", "buying",
            "orders", "marketplace", "market"
        )

        add(
            FraisData.TAG_ID_DEVELOPMENT,
            "code", "coding", "programming", "developer",
            "development", "ide", "terminal", "github"
        )

        add(
            FraisData.TAG_ID_EDUCATION,
            "learn", "learning", "study", "studying",
            "education", "school", "course", "courses",
            "dictionary", "translate", "translation"
        )

        add(
            FraisData.TAG_ID_TRAVEL,
            "travel", "navigation", "navigate", "directions",
            "maps", "map", "location", "taxi", "flight",
            "flights", "hotel", "hotels", "trip"
        )

        add(
            FraisData.TAG_ID_HEALTH,
            "health", "fitness", "workout", "workouts",
            "gym", "exercise", "running", "sleep",
            "meditation", "wellness"
        )

        add(
            FraisData.TAG_ID_TOOLS,
            "tools", "utility", "utilities", "calculator",
            "file manager", "cleaner", "backup",
            "settings", "weather"
        )
    }




    fun score(app: AppInfo, query: String): Int {
        val normalizedQuery = normalize(query)
        if (normalizedQuery.isBlank()) return 0

        val targetTag = aliases[normalizedQuery] ?: return 0

        val hasMatchingTag =
            targetTag in app.autoTagIds ||
            app.manualTagId == targetTag

        return if (hasMatchingTag) 5_500 else 0
    }

    private fun normalize(value: String): String {
        return value.trim()
            .lowercase(Locale.ROOT)
            .replace(Regex("[^\\p{L}\\p{N}]+"), " ")
            .trim()
            .replace(Regex("\\s+"), " ")
    }
}
