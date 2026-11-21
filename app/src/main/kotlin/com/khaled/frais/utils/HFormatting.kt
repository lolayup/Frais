package com.khaled.frais.utils

object HFormatting {
    fun formatPhoneNumber(rawNumber: String?): String {
        if (rawNumber.isNullOrBlank()) return ""
        val cleaned = rawNumber.trim()
        val digitsOnly = cleaned.replace(Regex("[^0-9+]"), "")

        var normalized = digitsOnly
        if (normalized.startsWith("+")) {
            normalized = when {
                normalized.startsWith("+20") -> "0" + normalized.removePrefix("+20")
                normalized.startsWith("+1") -> normalized.removePrefix("+1")
                else -> {
                    val sub = normalized.removePrefix("+")
                    if (sub.length > 10) sub.takeLast(10) else sub
                }
            }
        }

        val digits = normalized.replace(Regex("[^0-9]"), "")
        if (digits.length <= 3) return digits

        val prefix = digits.take(3)
        val rest = digits.drop(3)

        val pairs = rest.chunked(2).joinToString(" ")
        return if (pairs.isBlank()) prefix else "$prefix $pairs"
    }
}
