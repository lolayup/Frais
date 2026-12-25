package com.khaled.frais.utils

import java.text.Normalizer
import java.util.Locale




object FuzzySearch {





    fun score(
        name: String?,
        packageName: String?,
        raw: String?,
        query: String?,
        useFuzzy: Boolean
    ): Int {
        if (query.isNullOrBlank()) return 1
        if (name.isNullOrBlank() && packageName.isNullOrBlank() && raw.isNullOrBlank()) {
            return 0
        }

        val q = normalize(query)
        if (q.isEmpty()) return 0

        val normalizedName = normalize(name.orEmpty())
        val normalizedPackage = normalize(packageName.orEmpty())
        val normalizedRaw = normalize(raw.orEmpty())

        val compactQuery = q.replace(" ", "")
        val compactName = normalizedName.replace(" ", "")
        val compactPackage = normalizedPackage.replace(" ", "")


        if (normalizedName == q) return 10_000
        if (normalizedName.startsWith(q)) return 9_000
        if (normalizedName.contains(q)) return 8_500
        if (compactName.contains(compactQuery)) return 8_200

        if (normalizedPackage == q) return 7_800
        if (normalizedPackage.startsWith(q)) return 7_500
        if (normalizedPackage.contains(q) || compactPackage.contains(compactQuery)) {
            return 7_000
        }

        if (!useFuzzy) {
            return if (normalizedRaw.contains(q) ||
                normalizedRaw.replace(" ", "").contains(compactQuery)
            ) 2_000 else 0
        }


        val nameTokens = tokens(name.orEmpty())
        val packageTokens = tokens(packageName.orEmpty())

        if (acronym(nameTokens) == compactQuery) return 8_000
        if (acronym(packageTokens) == compactQuery) return 6_800


        val nameScore = tokenMatchScore(q, nameTokens)
        if (nameScore > 0) return 6_000 + nameScore

        val packageScore = tokenMatchScore(q, packageTokens)
        if (packageScore > 0) return 4_500 + packageScore

        val rawTokens = tokens(raw.orEmpty())
        val rawScore = tokenMatchScore(q, rawTokens)
        if (rawScore > 0) return 2_000 + rawScore

        return 0
    }

    private fun normalize(value: String): String {
        val camelSeparated = value.replace(
            Regex("([a-z])([A-Z])"),
            "$1 $2"
        )

        val decomposed = Normalizer.normalize(
            camelSeparated,
            Normalizer.Form.NFD
        )

        return buildString {
            for (char in decomposed) {
                when {
                    Character.getType(char) == Character.NON_SPACING_MARK.toInt() -> Unit
                    char in "أإآٱ" -> append('ا')
                    char == 'ى' -> append('ي')
                    char == 'ؤ' -> append('و')
                    char == 'ئ' -> append('ي')
                    char.isLetterOrDigit() -> append(char.lowercaseChar())
                    else -> append(' ')
                }
            }
        }.trim().replace(Regex("\\s+"), " ")
    }

    private fun tokens(value: String): List<String> =
        normalize(value).split(' ').filter { it.isNotBlank() }

    private fun acronym(words: List<String>): String =
        words.mapNotNull { it.firstOrNull() }.joinToString("")

    private fun tokenMatchScore(query: String, candidates: List<String>): Int {
        val queryWords = query.split(' ').filter { it.isNotBlank() }
        if (queryWords.isEmpty() || candidates.isEmpty()) return 0

        var total = 0

        for (word in queryWords) {
            var best = 0

            for (candidate in candidates) {
                val current = wordScore(word, candidate)
                if (current > best) best = current
            }


            if (best == 0) return 0
            total += best
        }

        return total
    }

    private fun wordScore(query: String, candidate: String): Int {
        if (query == candidate) return 1_000
        if (candidate.startsWith(query)) return 850
        if (candidate.contains(query)) return 700


        if (query.length < 3 || candidate.length < 3) return 0

        val distance = levenshteinDistance(query, candidate)
        val allowedDistance = when {
            query.length <= 5 -> 1
            query.length <= 9 -> 2
            else -> 3
        }

        if (distance > allowedDistance) return 0

        return 500 - (distance * 50) +
            ((query.length - distance).coerceAtLeast(0) * 5)
    }

    private fun levenshteinDistance(first: String, second: String): Int {
        if (first == second) return 0
        if (first.isEmpty()) return second.length
        if (second.isEmpty()) return first.length

        val a = first.toCharArray()
        val b = second.toCharArray()

        var previous = IntArray(b.size + 1) { it }
        var current = IntArray(b.size + 1)

        for (i in a.indices) {
            current[0] = i + 1

            for (j in b.indices) {
                val cost = if (a[i] == b[j]) 0 else 1

                current[j + 1] = minOf(
                    current[j] + 1,
                    previous[j + 1] + 1,
                    previous[j] + cost
                )
            }

            val temp = previous
            previous = current
            current = temp
        }

        return previous[b.size]
    }
}
