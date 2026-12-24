/*
* Copyright (C) 2025 Baby Name Developers
* SPDX-License-Identifier: GPL-3.0-or-later
*/

package fr.hnit.babyname

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReviewSwipeActionTest {
    @Test
    fun swipeThresholdsSelectReactionsOrRemoveInEitherDirection() {
        assertNull(swipeReactionAction(24f, 100f))
        assertNull(swipeReactionAction(10f, 0f))
        assertEquals(ReviewSwipeAction.LOVE, swipeReactionAction(25f, 100f))
        assertEquals(ReviewSwipeAction.PASS, swipeReactionAction(-25f, 100f))
        assertEquals(ReviewSwipeAction.REMOVE, swipeReactionAction(75f, 100f))
        assertEquals(ReviewSwipeAction.REMOVE, swipeReactionAction(-75f, 100f))
    }
}
