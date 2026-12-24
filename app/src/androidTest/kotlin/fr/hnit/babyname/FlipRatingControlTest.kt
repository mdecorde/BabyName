/*
* Copyright (C) 2025 Baby Name Developers
* SPDX-License-Identifier: GPL-3.0-or-later
*/

package fr.hnit.babyname

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class FlipRatingControlTest {
    @get:Rule
    val compose = createComposeRule()

    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun adjustsDraftAndSavesHalfStarOnlyOnConfirmation() {
        val saved = mutableListOf<Float>()
        compose.setContent {
            MaterialTheme {
                Column {
                    FlipRatingControl(2f, 0, true, saved::add)
                }
            }
        }

        compose.onNodeWithContentDescription(context.getString(R.string.review_rating_select_star, 3))
            .performClick()
            .assertIsSelected()
        compose.onNodeWithContentDescription(context.getString(R.string.review_rating_increase))
            .performClick()
        compose.onNodeWithText(context.getString(R.string.review_rating_draft, 3.5f))
            .assertIsDisplayed()
        compose.runOnIdle { assertEquals(emptyList<Float>(), saved) }
        compose.onNodeWithText(context.getString(R.string.review_rating_save)).performClick()
        compose.runOnIdle { assertEquals(listOf(3.5f), saved) }
    }

    @Test
    fun supportsZeroAndSevenAndResetsDraftOnRevision() {
        val rating = mutableFloatStateOf(6.5f)
        val revision = mutableIntStateOf(0)
        val saved = mutableListOf<Float>()
        compose.setContent {
            MaterialTheme {
                Column {
                    FlipRatingControl(rating.floatValue, revision.intValue, true, saved::add)
                }
            }
        }

        compose.onNodeWithContentDescription(context.getString(R.string.review_rating_increase))
            .performClick()
            .assertIsNotEnabled()
        compose.onNodeWithText(context.getString(R.string.review_rating_draft, 7f))
            .assertIsDisplayed()
        compose.runOnIdle {
            rating.floatValue = 0f
            revision.intValue++
        }
        compose.onNodeWithText(context.getString(R.string.review_rating_draft, 0f))
            .assertIsDisplayed()
        compose.onNodeWithContentDescription(context.getString(R.string.review_rating_decrease))
            .assertIsNotEnabled()
        compose.onNodeWithText(context.getString(R.string.review_rating_save)).performClick()
        compose.runOnIdle { assertEquals(listOf(0f), saved) }
    }

    @Test
    fun disabledControlCannotChangeOrSaveExistingRating() {
        val saved = mutableListOf<Float>()
        compose.setContent {
            MaterialTheme {
                Column {
                    FlipRatingControl(3.5f, 0, false, saved::add)
                }
            }
        }

        compose.onNodeWithText(context.getString(R.string.review_rating_draft, 3.5f))
            .assertIsDisplayed()
        compose.onNodeWithContentDescription(context.getString(R.string.review_rating_select_star, 4))
            .assertIsNotEnabled()
        compose.onNodeWithContentDescription(context.getString(R.string.review_rating_decrease))
            .assertIsNotEnabled()
        compose.onNodeWithContentDescription(context.getString(R.string.review_rating_increase))
            .assertIsNotEnabled()
        compose.onNodeWithText(context.getString(R.string.review_rating_save)).assertIsNotEnabled()
        compose.runOnIdle { assertEquals(emptyList<Float>(), saved) }
    }

    @Test
    fun starsRemainAccessibleAtNarrowWidths() {
        compose.setContent {
            MaterialTheme {
                Column {
                    Box(Modifier.width(280.dp)) {
                        FlipRatingControl(3.5f, 0, true) {}
                    }
                }
            }
        }

        for (star in 1..7) {
            compose.onNodeWithContentDescription(context.getString(R.string.review_rating_select_star, star))
                .assertIsDisplayed()
                .assertWidthIsAtLeast(48.dp)
                .assertHeightIsAtLeast(48.dp)
        }
    }

    @Test
    fun savingWithoutAdjustingPreservesExistingValue() {
        val saved = mutableListOf<Float>()
        compose.setContent {
            MaterialTheme {
                Column {
                    FlipRatingControl(2.5f, 0, true, saved::add)
                }
            }
        }

        compose.onNodeWithText(context.getString(R.string.review_rating_save)).performClick()
        compose.runOnIdle { assertEquals(listOf(2.5f), saved) }
    }
}
