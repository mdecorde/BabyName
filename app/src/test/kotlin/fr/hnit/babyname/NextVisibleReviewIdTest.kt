/*
* Copyright (C) 2025 Baby Name Developers
* SPDX-License-Identifier: GPL-3.0-or-later
*/

package fr.hnit.babyname

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NextVisibleReviewIdTest {
    @Test
    fun advancesOnlyToNextVisibleItemWhenEnabled() {
        val visible = listOf(4, 8, 2)
        assertEquals(2, nextVisibleReviewId(visible, 8, true))
        assertNull(nextVisibleReviewId(visible, 8, false))
        assertNull(nextVisibleReviewId(visible, 2, true))
        assertNull(nextVisibleReviewId(visible, 9, true))
        assertNull(nextVisibleReviewId(emptyList(), 9, true))
    }
}
