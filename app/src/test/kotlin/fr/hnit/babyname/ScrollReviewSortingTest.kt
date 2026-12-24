/*
* Copyright (C) 2025 Baby Name Developers
* SPDX-License-Identifier: GPL-3.0-or-later
*/

package fr.hnit.babyname

import org.junit.Assert.assertEquals
import org.junit.Test

class ScrollReviewSortingTest {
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
}
