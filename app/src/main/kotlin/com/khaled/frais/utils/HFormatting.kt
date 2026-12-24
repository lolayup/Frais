package com.khaled.frais.utils

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object HFormatting {
    fun formatPhoneNumber(rawNumber: String?): String {
        if (rawNumber.isNullOrBlank()) return ""
        val cleaned = rawNumber.trim()
        if (cleaned.contains("*") || cleaned.contains("#")) return cleaned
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

    fun formatPhoneNumberAnnotated(
        rawNumber: String?,
        baseColor: Color = Color.Unspecified,
        boldColor: Color = Color.Unspecified
    ): AnnotatedString {
        val formatted = formatPhoneNumber(rawNumber)
        if (formatted.isBlank()) return AnnotatedString("")

        val trimmed = formatted.trim()
        val digitsIndex = trimmed.indexOfLast { it.isDigit() }
        if (digitsIndex < 3) {
            return AnnotatedString(trimmed)
        }

        var digitCount = 0
        var splitIndex = trimmed.length
        for (i in trimmed.indices.reversed()) {
            if (trimmed[i].isDigit()) {
                digitCount++
                if (digitCount == 4) {
                    splitIndex = i
                    break
                }
            }
        }

        val prefix = trimmed.take(splitIndex)
        val lastFour = trimmed.drop(splitIndex)

        return buildAnnotatedString {
            withStyle(SpanStyle(color = baseColor)) {
                append(prefix)
            }
            withStyle(SpanStyle(color = boldColor, fontWeight = FontWeight.Bold)) {
                append(lastFour)
            }
        }
    }

    fun formatCallDate(timestampMs: Long): String {
        if (timestampMs <= 0L) return ""
        val now = System.currentTimeMillis()
        val diffMs = now - timestampMs

        // Within 12 hours -> "Since 15m", "Since 2h"
        if (diffMs in 0L..(12 * 3600 * 1000L)) {
            val minutes = diffMs / (60 * 1000L)
            val hours = diffMs / (3600 * 1000L)
            return when {
                minutes < 1L -> "Since 1m"
                hours < 1L -> "Since ${minutes}m"
                else -> "Since ${hours}h"
            }
        }

        val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
        val dateFormat = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())

        val nowCal = Calendar.getInstance()
        val itemCal = Calendar.getInstance().apply { timeInMillis = timestampMs }

        val timeStr = timeFormat.format(Date(timestampMs))

        val isToday = nowCal.get(Calendar.YEAR) == itemCal.get(Calendar.YEAR) &&
                nowCal.get(Calendar.DAY_OF_YEAR) == itemCal.get(Calendar.DAY_OF_YEAR)

        val yesterdayCal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
        val isYesterday = yesterdayCal.get(Calendar.YEAR) == itemCal.get(Calendar.YEAR) &&
                yesterdayCal.get(Calendar.DAY_OF_YEAR) == itemCal.get(Calendar.DAY_OF_YEAR)

        return when {
            isToday -> "$timeStr • Today"
            isYesterday -> "$timeStr • Yesterday"
            else -> "$timeStr • ${dateFormat.format(Date(timestampMs))}"
        }
    }
}
