/*
* Copyright (C) 2025 Baby Name Developers
* SPDX-License-Identifier: GPL-3.0-or-later
*/

package fr.hnit.babyname

internal enum class ReviewSort {
    RELEVANCE, NAME_ASCENDING, NAME_DESCENDING, RATING_DESCENDING, RATING_ASCENDING
}

internal data class ReviewFilters(
    val pattern: String = "",
    val gender: BabyNameProject.GenderSelection = BabyNameProject.GenderSelection.ALL,
    val includeNeutral: Boolean = false,
    val origins: Set<String> = emptySet(),
    val originsLogic: BabyNameProject.OriginsLogic = BabyNameProject.OriginsLogic.OR,
    val sort: ReviewSort = ReviewSort.RELEVANCE
) {
    fun matcher(): (BabyName) -> Boolean {
        val criteria = BabyNameProject().apply {
            genderSelection = gender
            includeNeutralNames = includeNeutral
            originsSelection = ArrayList(origins)
            originsSelectionLogic = originsLogic
        }
        return {
            if (it.origins.isEmpty()) {
                gender == BabyNameProject.GenderSelection.ALL && origins.isEmpty()
            } else {
                criteria.isNameValid(it)
            }
        }
    }

    fun hasChanges(): Boolean = this != ReviewFilters()
}

internal fun compareReviewItems(
    sort: ReviewSort,
    first: BabyName,
    second: BabyName,
    firstScore: Float,
    secondScore: Float,
    relevance: () -> Int
): Int {
    val result = when (sort) {
        ReviewSort.RELEVANCE -> relevance()
        ReviewSort.NAME_ASCENDING -> first.name.compareTo(second.name, ignoreCase = true)
        ReviewSort.NAME_DESCENDING -> second.name.compareTo(first.name, ignoreCase = true)
        ReviewSort.RATING_DESCENDING -> secondScore.compareTo(firstScore)
        ReviewSort.RATING_ASCENDING -> firstScore.compareTo(secondScore)
    }
    if (result != 0 || sort == ReviewSort.RELEVANCE) return result
    val nameOrder = first.name.compareTo(second.name, ignoreCase = true)
    return if (nameOrder != 0) nameOrder else first.id.compareTo(second.id)
}
