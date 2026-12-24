/*
* Copyright (C) 2025 Baby Name Developers
* SPDX-License-Identifier: GPL-3.0-or-later
*/

package fr.hnit.babyname

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class NameIdRecoveryTest {
    private val corrected = listOf("Alice", "Bob", "Zoë")
    private val faulty = listOf("Alice", "Zoë", "Bob")

    @Test
    fun recoveryRemapsCandidatesScoresAndRemovedNamesWithoutMovingSelection() {
        val project = BabyNameProject().apply {
            nexts = listOf(1, 0)
            nextsIndex = 0
            scores[1] = 4f
            reactions[1] = Reaction.LOVE
            reactions[0] = Reaction.PASS
            removedNames[2] = RemovedName(3f, 1, Reaction.MAYBE)
            nameIdLayoutVersion = 0
        }
        remapRecoveredProject(project, faulty, corrected)
        assertEquals(listOf(2, 0), project.nexts)
        assertEquals(0, project.nextsIndex)
        assertEquals(mapOf(2 to 4f), project.scores)
        assertEquals(mapOf(2 to Reaction.LOVE, 0 to Reaction.PASS), project.reactions)
        assertEquals(mapOf(1 to RemovedName(3f, 1, Reaction.MAYBE)), project.removedNames)
        assertEquals(1, project.nameIdLayoutVersion)
    }

    @Test
    fun preRestartLayoutKeepsExistingIds() {
        val project = BabyNameProject().apply { nexts = listOf(2, 1) }
        remapRecoveredProject(project, corrected, corrected)
        assertEquals(listOf(2, 1), project.nexts)
    }

    @Test
    fun previewIncludesActiveRemovedAndReactionOnlyEntries() {
        val project = BabyNameProject().apply {
            nexts = listOf(1)
            reactions[1] = Reaction.LOVE
            reactions[0] = Reaction.PASS
            removedNames[2] = RemovedName(null, 0, Reaction.MAYBE)
        }
        val preview = previewNameIdRecovery(
            project, faulty, corrected,
            unknownName = { "unknown $it" },
            candidateRow = { _, name, _, reaction -> "$name:$reaction" },
            removedRow = { _, name, _, reaction -> "removed $name:$reaction" }
        )
        assertEquals(listOf("Zoë:LOVE", "removed Bob:MAYBE", "Alice:PASS"), preview.rows)
        assertEquals(true, preview.canRecover)
    }

    @Test
    fun ambiguousDuplicateOrMissingIdsDoNotMutateTheProject() {
        val project = BabyNameProject().apply {
            nexts = listOf(1, 2)
            scores[1] = 2f
            nameIdLayoutVersion = 0
        }
        assertThrows(IllegalArgumentException::class.java) {
            remapRecoveredProject(project, listOf("Alice", "Bob", "Bob"), corrected)
        }
        assertEquals(listOf(1, 2), project.nexts)
        assertEquals(mapOf(1 to 2f), project.scores)
        assertEquals(0, project.nameIdLayoutVersion)
        assertThrows(IllegalArgumentException::class.java) {
            remapRecoveredProject(project, listOf("Alice"), corrected)
        }
        assertEquals(listOf(1, 2), project.nexts)
    }

    @Test
    fun duplicateIdentitiesAcrossRatingsAndReactionsFailClosed() {
        val project = BabyNameProject().apply {
            scores[1] = 4f
            reactions[2] = Reaction.LOVE
            nameIdLayoutVersion = 0
        }
        assertThrows(IllegalArgumentException::class.java) {
            remapRecoveredProject(project, listOf("Alice", "Bob", "Bob"), corrected)
        }
        assertEquals(mapOf(1 to 4f), project.scores)
        assertEquals(mapOf(2 to Reaction.LOVE), project.reactions)
        assertEquals(0, project.nameIdLayoutVersion)
    }
}
