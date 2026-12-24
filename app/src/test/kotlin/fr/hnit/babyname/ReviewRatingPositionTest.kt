/*
* Copyright (C) 2025 Baby Name Developers
* SPDX-License-Identifier: GPL-3.0-or-later
*/

package fr.hnit.babyname

import org.junit.Assert.assertEquals
import org.junit.Test

class ReviewRatingPositionTest {
    @Test
    fun mapsPositionsToHalfStepsIncludingEndpointsAndRtl() {
        assertEquals(0f, ratingForPosition(0f, 280f, false))
        assertEquals(0.5f, ratingForPosition(20f, 280f, false))
        assertEquals(3.5f, ratingForPosition(140f, 280f, false))
        assertEquals(7f, ratingForPosition(280f, 280f, false))
        assertEquals(7f, ratingForPosition(0f, 280f, true))
        assertEquals(0f, ratingForPosition(280f, 280f, true))
        assertEquals(0f, ratingForPosition(0f, 0f, false))
    }
}
