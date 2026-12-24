/*
* Copyright (C) 2025 Baby Name Developers
* SPDX-License-Identifier: GPL-3.0-or-later
*/

package fr.hnit.babyname

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SavedRunPresentationTest {
    @Test
    fun progressIsBoundedAndEmptyRunsAreNotRated() {
        val empty = summary(totalNames = 0, ratedNames = 0)
        val overRated = summary(totalNames = 2, ratedNames = 4)

        assertEquals(0, empty.ratedPercent)
        assertFalse(empty.isRated)
        assertEquals(100, overRated.ratedPercent)
        assertEquals(2, overRated.reviewedNames)
        assertTrue(overRated.isRated)
    }

    @Test
    fun filtersDistinguishInProgressFromFullyRatedRuns() {
        val active = summary(totalNames = 4, ratedNames = 2)
        val rated = summary(totalNames = 3, ratedNames = 3)
        val empty = summary(totalNames = 0, ratedNames = 0)

        assertTrue(active.matches("", SavedRunFilter.ALL))
        assertTrue(active.matches("", SavedRunFilter.IN_PROGRESS))
        assertFalse(active.matches("", SavedRunFilter.RATED))
        assertTrue(rated.matches("", SavedRunFilter.RATED))
        assertFalse(rated.matches("", SavedRunFilter.IN_PROGRESS))
        assertTrue(empty.matches("", SavedRunFilter.IN_PROGRESS))
    }

    @Test
    fun searchTrimsAndIgnoresCaseAcrossCriteriaAndBestName() {
        val run = summary(
            title = "Female · France",
            criteria = "Pattern A.*",
            totalNames = 5,
            ratedNames = 3,
            bestName = "Adele"
        )

        assertTrue(run.matches("  FRANCE ", SavedRunFilter.ALL))
        assertTrue(run.matches("pattern a.*", SavedRunFilter.ALL))
        assertTrue(run.matches("adele", SavedRunFilter.ALL))
        assertFalse(run.matches("Ireland", SavedRunFilter.ALL))
    }

    private fun summary(
        title: String = "All · Any origin",
        criteria: String = "",
        totalNames: Int,
        ratedNames: Int,
        bestName: String? = null
    ) = SavedRunSummary(title, criteria, totalNames, ratedNames, bestName)
}
