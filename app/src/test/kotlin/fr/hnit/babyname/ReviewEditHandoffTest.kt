/*
* Copyright (C) 2025 Baby Name Developers
* SPDX-License-Identifier: GPL-3.0-or-later
*/

package fr.hnit.babyname

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReviewEditHandoffTest {
    @Test
    fun bothReviewMenusOfferEditing() {
        for (mode in NameReviewMode.entries) {
            assertTrue(reviewMenuActions(mode).contains(ReviewMenuAction.EDIT_FILTERS))
        }
    }

    @Test
    fun handoffBlocksStopWritesAndInvalidatesPendingCallbacks() {
        val handoff = ReviewEditHandoff()
        val beforeEdit = handoff.generation
        handoff.begin()
        assertTrue(handoff.editorOpen)
        assertNotEquals(beforeEdit, handoff.generation)

        val duringEdit = handoff.generation
        handoff.finish()
        assertFalse(handoff.editorOpen)
        assertNotEquals(beforeEdit, handoff.generation)
        assertNotEquals(duringEdit, handoff.generation)
        assertTrue(ReviewEditHandoff(editorOpen = true).editorOpen)
    }

    @Test
    fun flipSnapshotSurvivesCancelAndDoesNotAliasReviewState() {
        val project = BabyNameProject()
        val names = arrayListOf(3, 1)
        val scores = hashMapOf(3 to 4f)
        saveFlipReview(project, names, scores, 1)

        names.clear()
        scores.clear()
        assertEquals(listOf(3, 1), project.nexts)
        assertEquals(mapOf(3 to 4f), project.scores)
        assertEquals(1, project.nextsIndex)
        assertTrue(project.needSaving)
    }

    @Test
    fun scrollSnapshotPreservesProjectOrderAndCurrentName() {
        val project = BabyNameProject()
        project.nexts = listOf(1, 2, 3)
        project.nextsIndex = 2
        saveScrollReview(project, listOf(3, 1), mapOf(3 to 2f))

        assertEquals(listOf(1, 3), project.nexts)
        assertEquals(1, project.nextsIndex)
        assertEquals(mapOf(3 to 2f), project.scores)
        saveScrollReview(project, listOf(1), emptyMap())
        assertEquals(-1, project.nextsIndex)
    }

    @Test
    fun editorSaveUsesSnapshotAndPreservesProjectIdentity() {
        for (keep in listOf(true, false)) {
            val project = BabyNameProject()
            val id = project.iD
            saveFlipReview(project, listOf(1, 2), mapOf(1 to 4f), 1)
            val edited = project.cloneProject()
            edited.title = "Updated"
            updateProjectCandidates(edited, listOf(3), keep, project.nexts, project.scores)
            applyEditedProject(project, edited)

            assertEquals(id, project.iD)
            assertEquals("Updated", project.title)
            assertEquals(if (keep) setOf(1, 2, 3) else setOf(3), project.nexts.toSet())
            assertEquals(if (keep) mapOf(1 to 4f) else emptyMap<Int, Float>(), project.scores)
            assertEquals(-1, project.nextsIndex)
        }
    }

    @Test
    fun discardedEmptyEditDoesNotChangeOriginalProject() {
        val project = BabyNameProject()
        project.title = "Original"
        saveFlipReview(project, listOf(1), mapOf(1 to 3f), 0)
        val edited = project.cloneProject()
        edited.title = "Invalid"
        updateProjectCandidates(edited, emptyList(), false, project.nexts, project.scores)

        assertTrue(edited.nexts.isEmpty())
        assertEquals("Original", project.title)
        assertEquals(listOf(1), project.nexts)
        assertEquals(mapOf(1 to 3f), project.scores)
        assertEquals(0, project.nextsIndex)
    }
}
