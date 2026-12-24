/*
* Copyright (C) 2025 Baby Name Developers
* SPDX-License-Identifier: GPL-3.0-or-later
*/

package fr.hnit.babyname

import java.util.Locale

internal enum class SavedRunFilter {
    ALL,
    IN_PROGRESS,
    RATED
}

internal data class SavedRunSummary(
    val title: String,
    val criteria: String,
    val totalNames: Int,
    val ratedNames: Int,
    val bestName: String?
) {
    val reviewedNames: Int
        get() = ratedNames.coerceIn(0, totalNames)

    val ratedPercent: Int
        get() = if (totalNames == 0) 0 else (reviewedNames * 100) / totalNames

    val isRated: Boolean
        get() = totalNames > 0 && reviewedNames == totalNames

    fun matches(query: String, filter: SavedRunFilter): Boolean {
        val matchesFilter = when (filter) {
            SavedRunFilter.ALL -> true
            SavedRunFilter.IN_PROGRESS -> !isRated
            SavedRunFilter.RATED -> isRated
        }
        if (!matchesFilter) return false

        val normalizedQuery = query.trim().lowercase(Locale.ROOT)
        if (normalizedQuery.isEmpty()) return true

        return listOfNotNull(title, criteria, bestName)
            .any { normalizedQuery in it.lowercase(Locale.ROOT) }
    }
}
