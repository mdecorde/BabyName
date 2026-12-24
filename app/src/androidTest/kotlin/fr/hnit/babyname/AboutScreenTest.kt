/*
* Copyright (C) 2025 Baby Name Developers
* SPDX-License-Identifier: GPL-3.0-or-later
*/

package fr.hnit.babyname

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class AboutScreenTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun showsAboutAndNotesWithWorkingBack() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        var wentBack = false
        compose.setContent {
            MaterialTheme { AboutScreen { wentBack = true } }
        }
        compose.onNodeWithText(context.getString(R.string.menu_about)).assertIsDisplayed()
        val heading = compose.onNodeWithText(context.getString(R.string.about_app_title, BuildConfig.VERSION_NAME))
        heading.assertIsDisplayed()
        heading.assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
        compose.onNodeWithText(context.getString(R.string.about_notes_title)).assertIsDisplayed()
        compose.onNodeWithContentDescription(context.getString(R.string.navigate_back)).performClick()
        compose.runOnIdle { assertTrue(wentBack) }
    }
}
