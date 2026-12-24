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
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ReviewScreenInteractionTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun scrollRatingDragDoesNotDismissAndMeaningPrecedesOrigins() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val saved = mutableListOf<Float>()
        var removed = false
        compose.setContent {
            MaterialTheme {
                Box(Modifier.width(280.dp)) {
                    ListReviewScreen(
                        title = "Review",
                        filters = ReviewFilters(),
                        origins = emptyList(),
                        matchCount = 1,
                        total = 1,
                        sortRevision = 0,
                        items = listOf(ReviewListItem(
                            id = 1, name = "Alex", origins = "Origin", details = "Country: Male (1:100)",
                            score = 0f, matchRanges = emptyList(),
                            meaning = NameMeaningMatch("Alex", "Defender", NameMeaningMatchType.DIRECT)
                        )),
                        judgmentMode = ReviewJudgmentMode.STARS,
                        candidates = emptyList(),
                        scrollTarget = null,
                        onSelectCandidate = {},
                        onAddCandidate = { false },
                        onBack = {},
                        onFiltersChange = {},
                        onRatingChange = { _, value -> saved.add(value) },
                        onReactionChange = { _, _ -> },
                        onDetails = { _, _ -> },
                        onSpeak = {},
                        onRemove = { removed = true; null },
                        onMenuAction = {}
                    )
                }
            }
        }
        val meaning = compose.onNodeWithText(context.getString(R.string.review_name_meaning, "Defender"))
        val origin = compose.onNodeWithText("Origin")
        val details = compose.onNodeWithText("Country: Male (1:100)")
        meaning.assertIsDisplayed()
        origin.assertIsDisplayed()
        details.assertIsDisplayed()
        assertTrue(meaning.getUnclippedBoundsInRoot().top < details.getUnclippedBoundsInRoot().top)
        assertTrue(details.getUnclippedBoundsInRoot().top < origin.getUnclippedBoundsInRoot().top)
        compose.onNodeWithText(context.getString(R.string.review_visible_count, 1, 1)).assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.review_title)).assertDoesNotExist()
        compose.onNodeWithContentDescription(context.getString(R.string.review_rating_accessibility, "Alex"))
            .performTouchInput {
                down(Offset(width * 0.8f, height / 2f))
                moveTo(Offset(width * 0.25f, height / 2f))
                up()
            }
        compose.runOnIdle {
            assertEquals(listOf(2f), saved)
            assertEquals(false, removed)
        }
    }

    @Test
    fun flipShowsCountsAndDetailsBeforeOriginsWithoutReactionHeader() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        compose.setContent {
            MaterialTheme {
                FlipReviewScreen(
                    title = "A very long review title that should not overlap the action icons",
                    name = "Alex",
                    origins = "Origin",
                    details = "Country: Male (1:100)",
                    meaning = NameMeaningMatch("Alex", "Defender", NameMeaningMatchType.DIRECT),
                    position = 1, total = 4, revision = 0, rating = 0f,
                    judgmentMode = ReviewJudgmentMode.REACTIONS, reaction = null,
                    canGoPrevious = false, canGoNext = true,
                    candidates = emptyList(), onSelectCandidate = {}, onAddCandidate = { false },
                    onBack = {}, onPrevious = {}, onNext = {}, onRemove = { {} },
                    onSpeak = {}, onSearchWiktionary = {}, onRatingChange = {},
                    onReactionChange = {}, onMenuAction = {}
                )
            }
        }
        compose.onNodeWithText(context.getString(R.string.review_visible_count, 1, 4)).assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.settings_reactions)).assertDoesNotExist()
        val details = compose.onNodeWithText("Country: Male (1:100)")
        val origins = compose.onNodeWithText("Origin")
        assertTrue(details.getUnclippedBoundsInRoot().top < origins.getUnclippedBoundsInRoot().top)
        compose.onNodeWithContentDescription(context.getString(R.string.review_search_action)).performClick()
        compose.onNodeWithText(context.getString(R.string.review_search_title)).assertIsDisplayed()
    }

    @Test
    fun reactionSwipesSelectOrRemoveWithUndo() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val reactions = mutableListOf<Reaction>()
        var removed = false
        compose.setContent {
            MaterialTheme {
                ListReviewScreen(
                    title = "Review", filters = ReviewFilters(), origins = emptyList(),
                    matchCount = 1, total = 1, sortRevision = 0,
                    items = listOf(ReviewListItem(1, "Alex", "", "", 0f, emptyList())),
                    judgmentMode = ReviewJudgmentMode.REACTIONS,
                    candidates = emptyList(), scrollTarget = null,
                    onSelectCandidate = {}, onAddCandidate = { false }, onBack = {},
                    onFiltersChange = {}, onRatingChange = { _, _ -> },
                    onReactionChange = { _, reaction -> reactions.add(reaction) },
                    onDetails = { _, _ -> }, onSpeak = {},
                    onRemove = { removed = true; { removed = false } }, onMenuAction = {}
                )
            }
        }
        val card = compose.onNodeWithTag("reactionSwipe")
        card.performTouchInput {
            down(Offset(width * 0.1f, height * 0.5f))
            moveTo(Offset(width * 0.55f, height * 0.5f))
            up()
        }
        card.performTouchInput {
            down(Offset(width * 0.9f, height * 0.5f))
            moveTo(Offset(width * 0.45f, height * 0.5f))
            up()
        }
        compose.runOnIdle {
            assertEquals(listOf(Reaction.LOVE, Reaction.PASS), reactions)
            assertEquals(false, removed)
        }
        card.performTouchInput {
            down(Offset(width * 0.05f, height * 0.5f))
            moveTo(Offset(width * 0.97f, height * 0.5f))
            up()
        }
        compose.runOnIdle { assertEquals(true, removed) }
        compose.onNodeWithText(context.getString(R.string.undo)).assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals(false, removed) }
        card.performTouchInput {
            down(Offset(width * 0.95f, height * 0.5f))
            moveTo(Offset(width * 0.03f, height * 0.5f))
            up()
        }
        compose.runOnIdle { assertEquals(true, removed) }
    }

    @Test
    fun scrollTargetUsesCurrentSortedItems() {
        val items = mutableStateOf((1..12).map {
            ReviewListItem(it, "Name $it", "", "", 0f, emptyList())
        })
        val target = mutableStateOf<Pair<Int, Int>?>(null)
        compose.setContent {
            MaterialTheme {
                ListReviewScreen(
                    title = "Review", filters = ReviewFilters(), origins = emptyList(),
                    matchCount = 12, total = 12, sortRevision = 0,
                    items = items.value, judgmentMode = ReviewJudgmentMode.REACTIONS,
                    candidates = emptyList(), scrollTarget = target.value,
                    onSelectCandidate = {}, onAddCandidate = { false }, onBack = {},
                    onFiltersChange = {}, onRatingChange = { _, _ -> },
                    onReactionChange = { _, _ -> }, onDetails = { _, _ -> },
                    onSpeak = {}, onRemove = { null }, onMenuAction = {}
                )
            }
        }
        compose.runOnIdle {
            items.value = items.value.reversed()
            target.value = 6 to 1
        }
        compose.onNodeWithText("Name 6").assertIsDisplayed()
    }
}
