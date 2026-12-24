/*
* Copyright (C) 2025 Baby Name Developers
* SPDX-License-Identifier: GPL-3.0-or-later
*/

package fr.hnit.babyname

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScrollReviewSortingTest {
    private fun name(id: Int, value: String, vararg origins: Pair<String, BabyName.Gender>) =
        BabyName(id, value, origins.map { (origin, gender) ->
            BabyName.Origin(origin, gender, null)
        }.toTypedArray())

    @Test
    fun sortingSnapshotLeavesTheLiveReviewListUnchanged() {
        val liveReviewIds = arrayListOf(3, 1, 2)
        val sortInput = liveReviewIds.toList()

        val sortedIds = sortReviewSnapshot(sortInput) { left, right ->
            left.compareTo(right)
        }

        assertEquals(listOf(1, 2, 3), sortedIds)
        assertEquals(listOf(3, 1, 2), sortInput)
        assertEquals(listOf(3, 1, 2), liveReviewIds)
    }

    @Test
    fun filtersUseProjectGenderAndOriginSemantics() {
        val name = name(
            1, "Alex",
            "French" to BabyName.Gender.MALE,
            "Greek" to BabyName.Gender.FEMALE,
            "English" to BabyName.Gender.UNISEX
        )
        val male = ReviewFilters(gender = BabyNameProject.GenderSelection.MALE)
        assertTrue(male.copy(origins = setOf("French")).matcher()(name))
        assertFalse(male.copy(origins = setOf("Greek")).matcher()(name))
        assertFalse(male.copy(origins = setOf("English")).matcher()(name))
        assertTrue(male.copy(origins = setOf("English"), includeNeutral = true).matcher()(name))
        assertTrue(male.copy(origins = setOf("French", "Greek")).matcher()(name))
        assertFalse(male.copy(
            origins = setOf("French", "Greek"),
            originsLogic = BabyNameProject.OriginsLogic.AND
        ).matcher()(name))
        assertTrue(ReviewFilters().matcher()(name))
    }

    @Test
    fun reviewPatternRanksRatherThanFilteringAndKeepsMatchingRules() {
        val name = name(1, "Alice", "French" to BabyName.Gender.FEMALE)
        assertTrue(ReviewFilters(pattern = "zzz").matcher()(name))
        assertEquals(listOf(ReviewMatch(0, 2)), ScrollSearchActivity.getMatches("Alice", listOf("al")))
        assertTrue(ScrollSearchActivity.getMatches("Alice", listOf("AL")).isEmpty())
        assertTrue(ScrollSearchActivity.getMatches("Alice", listOf("ali", "zz")).isEmpty())
    }

    @Test
    fun sortsNamesAndRatingsWithDeterministicTies() {
        val names = listOf(
            name(1, "Zoe", "French" to BabyName.Gender.FEMALE),
            name(2, "Alice", "French" to BabyName.Gender.FEMALE),
            name(3, "Bob", "French" to BabyName.Gender.MALE)
        )
        val scores = mapOf(1 to 5f, 2 to 2f, 3 to 2f)
        fun sorted(sort: ReviewSort): List<Int> = names.sortedWith { a, b ->
            compareReviewItems(sort, a, b, scores.getValue(a.id), scores.getValue(b.id)) { 0 }
        }.map { it.id }
        assertEquals(listOf(2, 3, 1), sorted(ReviewSort.NAME_ASCENDING))
        assertEquals(listOf(1, 3, 2), sorted(ReviewSort.NAME_DESCENDING))
        assertEquals(listOf(1, 2, 3), sorted(ReviewSort.RATING_DESCENDING))
        assertEquals(listOf(2, 3, 1), sorted(ReviewSort.RATING_ASCENDING))
        assertEquals(listOf(1, 2, 3), sorted(ReviewSort.RELEVANCE))
    }
}
