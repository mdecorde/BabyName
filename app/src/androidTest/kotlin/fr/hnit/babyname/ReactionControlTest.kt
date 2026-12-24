/*
* Copyright (C) 2025 Baby Name Developers
* SPDX-License-Identifier: GPL-3.0-or-later
*/

package fr.hnit.babyname

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class ReactionControlTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun reactionSelectionIsAccessibleAtNarrowWidths() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        var reaction by mutableStateOf<Reaction?>(null)
        compose.setContent {
            MaterialTheme {
                Box(Modifier.width(280.dp)) {
                    ReactionControl("Alex", reaction, true) { reaction = it }
                }
            }
        }
        for (value in listOf(Reaction.LOVE, Reaction.MAYBE, Reaction.PASS)) {
            val label = context.getString(reactionLabel(value))
            compose.onNodeWithContentDescription(
                context.getString(R.string.reaction_accessibility, label, "Alex")
            ).assertIsDisplayed().assertHeightIsAtLeast(48.dp).performClick().assertIsSelected()
            compose.runOnIdle { assertEquals(value, reaction) }
        }
    }
}
