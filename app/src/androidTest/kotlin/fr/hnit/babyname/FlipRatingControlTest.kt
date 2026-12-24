/*
* Copyright (C) 2025 Baby Name Developers
* SPDX-License-Identifier: GPL-3.0-or-later
*/

package fr.hnit.babyname

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class FlipRatingControlTest {
    @get:Rule val compose = createComposeRule()
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val description get() = context.getString(R.string.review_rating_accessibility, "Alex")

    @Test
    fun tapAndDragCommitHalfStarsAndEndpoints() {
        val saved = mutableListOf<Float>()
        compose.setContent {
            MaterialTheme {
                Box(Modifier.width(280.dp)) {
                    FlipRatingControl(0f, 0, true, "Alex", saved::add)
                }
            }
        }
        val control = compose.onNodeWithContentDescription(description)
        control.assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        control.performTouchInput { click(Offset(width * 0.25f, height / 2f)) }
        control.performTouchInput {
            down(Offset(width * 0.25f, height / 2f))
            moveTo(Offset(width * 0.75f, height / 2f))
            up()
        }
        control.performTouchInput { click(Offset(0f, height / 2f)) }
        control.performTouchInput { click(Offset(width - 1f, height / 2f)) }
        compose.runOnIdle { assertEquals(listOf(2f, 5.5f, 0f, 7f), saved) }
    }

    @Test
    fun accessibilityCanSetHalfStarsAndDisabledControlCannotChange() {
        val saved = mutableListOf<Float>()
        val enabled = mutableStateOf(true)
        compose.setContent {
            MaterialTheme {
                FlipRatingControl(2f, 0, enabled.value, "Alex", saved::add)
            }
        }
        compose.onNodeWithContentDescription(description)
            .performSemanticsAction(SemanticsActions.SetProgress) { it(3.5f) }
        compose.runOnIdle {
            assertEquals(listOf(3.5f), saved)
            enabled.value = false
        }
        compose.onNodeWithContentDescription(description).assertIsNotEnabled()
        compose.runOnIdle { assertEquals(listOf(3.5f), saved) }
    }
}
