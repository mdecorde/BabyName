/*
* Copyright (C) 2025 Baby Name Developers
* SPDX-License-Identifier: GPL-3.0-or-later
*/

package fr.hnit.babyname

import fr.hnit.babyname.BabyName.Gender
import fr.hnit.babyname.BabyName.Origin
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.ObjectInputStream
import java.io.ObjectOutputStream
import java.io.ObjectStreamClass
import java.util.Base64
import java.util.regex.Pattern
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BabyNameProjectTest {
    @Test
    fun defaultFiltersMatchAnyNamedOrigin() {
        val project = BabyNameProject()

        assertTrue(project.isNameValid(name("Alex", origin("France", Gender.UNISEX))))
        assertFalse(project.isNameValid(null))
    }

    @Test
    fun genderFiltersKeepTheirExistingInclusiveRules() {
        val cases = listOf(
            BabyNameProject.GenderSelection.MALE to setOf(
                Gender.MALE,
                Gender.MOSTLY_MALE,
                Gender.SOMEWHAT_MALE
            ),
            BabyNameProject.GenderSelection.FEMALE to setOf(
                Gender.FEMALE,
                Gender.MOSTLY_FEMALE,
                Gender.SOMEWHAT_FEMALE
            ),
            BabyNameProject.GenderSelection.NEUTRAL to setOf(
                Gender.UNISEX,
                Gender.SOMEWHAT_MALE,
                Gender.SOMEWHAT_FEMALE
            )
        )

        for ((selection, matchingGenders) in cases) {
            val project = BabyNameProject()
            project.genderSelection = selection

            for (gender in Gender.entries) {
                assertEquals(
                    "$selection should ${if (gender in matchingGenders) "include" else "exclude"} $gender",
                    gender in matchingGenders,
                    project.isNameValid(name("Alex", origin("France", gender)))
                )
            }
        }
    }

    @Test
    fun genderFiltersCanAddNeutralNamesWithoutChangingLegacyDefaults() {
        val project = BabyNameProject()
        project.genderSelection = BabyNameProject.GenderSelection.MALE

        assertFalse(project.includeNeutralNames)
        assertFalse(project.isNameValid(name("Alex", origin("France", Gender.UNISEX))))
        assertTrue(project.isNameValid(name("Alex", origin("France", Gender.MALE))))

        project.includeNeutralNames = true
        assertTrue(project.isNameValid(name("Alex", origin("France", Gender.UNISEX))))
        assertTrue(project.isNameValid(name("Alex", origin("France", Gender.SOMEWHAT_FEMALE))))
        assertTrue(project.isNameValid(name("Alex", origin("France", Gender.SOMEWHAT_MALE))))
        assertFalse(project.isNameValid(name("Alex", origin("France", Gender.FEMALE))))

        project.genderSelection = BabyNameProject.GenderSelection.FEMALE
        assertTrue(project.isNameValid(name("Alex", origin("France", Gender.UNISEX))))
        assertTrue(project.isNameValid(name("Alex", origin("France", Gender.SOMEWHAT_MALE))))
        assertFalse(project.isNameValid(name("Alex", origin("France", Gender.MALE))))

        project.genderSelection = BabyNameProject.GenderSelection.NEUTRAL
        assertTrue(project.isNameValid(name("Alex", origin("France", Gender.UNISEX))))
        assertFalse(project.isNameValid(name("Alex", origin("France", Gender.MALE))))
    }

    @Test
    fun originSelectionSupportsOrAndAndRequiresSelectedGenderForEachOrigin() {
        val france = origin("France", Gender.FEMALE)
        val ireland = origin("Ireland", Gender.FEMALE)
        val project = BabyNameProject()
        project.originsSelection.addAll(listOf("France", "Ireland"))

        assertTrue(project.isNameValid(name("Adele", france)))
        assertFalse(project.isNameValid(name("Adele", origin("Germany", Gender.FEMALE))))

        project.originsSelectionLogic = BabyNameProject.OriginsLogic.AND
        assertFalse(project.isNameValid(name("Adele", france)))
        assertTrue(project.isNameValid(name("Adele", france, ireland)))

        project.genderSelection = BabyNameProject.GenderSelection.MALE
        assertFalse(project.isNameValid(name(
            "Alex",
            origin("France", Gender.FEMALE),
            origin("Ireland", Gender.MALE)
        )))
    }

    @Test
    fun regexUsesFullNameMatchingAndPreservesCaseSensitivity() {
        val project = BabyNameProject()
        project.pattern = Pattern.compile("A.*")

        assertTrue(project.isNameValid(name("Alice", origin("France", Gender.FEMALE))))
        assertFalse(project.isNameValid(name("Marie Alice", origin("France", Gender.FEMALE))))
        assertFalse(project.isNameValid(name("alice", origin("France", Gender.FEMALE))))
    }

    @Test
    fun updatingCandidatesKeepsPriorNamesAndRatingsWhenRequested() {
        val project = BabyNameProject()
        project.nextsIndex = 2
        project.removedNames[1] = RemovedName(4.5f, 0)
        project.removedNames[8] = RemovedName(null, 1)
        val previousScores = hashMapOf(4 to 3.5f, 5 to 2.0f)

        updateProjectCandidates(
            project,
            matchingNameIds = listOf(1, 2, 4),
            keepExistingNames = true,
            existingNexts = listOf(2, 3),
            existingScores = previousScores
        )

        assertEquals(setOf(1, 2, 3, 4, 5), project.nexts.toSet())
        assertEquals(previousScores + (1 to 4.5f), project.scores)
        assertEquals(setOf(8), project.removedNames.keys)
        assertEquals(-1, project.nextsIndex)
        assertTrue(project.needSaving)
    }

    @Test
    fun updatingCandidatesRebuildsListAndClearsRatingsWhenNotRequested() {
        val project = BabyNameProject()
        project.nextsIndex = 2
        project.scores[9] = 4.0f
        project.removedNames[7] = RemovedName(3f, 0)

        updateProjectCandidates(
            project,
            matchingNameIds = listOf(1, 2, 2),
            keepExistingNames = false,
            existingNexts = listOf(3, 4),
            existingScores = mapOf(9 to 4.0f)
        )

        assertEquals(setOf(1, 2), project.nexts.toSet())
        assertTrue(project.scores.isEmpty())
        assertTrue(project.removedNames.isEmpty())
        assertEquals(-1, project.nextsIndex)
        assertTrue(project.needSaving)
    }

    @Test
    fun runTitleFallsBackToLocalizedFilterSummaryWhenMissingOrBlank() {
        val fallback = {
            BabyNameProject.formatRunTitle(
                genderLabel = "Female",
                originLabels = listOf("France", "Ireland"),
                originsLogic = BabyNameProject.OriginsLogic.AND,
                anyOriginLabel = "Any origin",
                andLabel = "and",
                orLabel = "or",
                pattern = "A.*",
                patternLabelFormat = "Pattern %s"
            )
        }

        assertEquals(
            "Female · France and Ireland · Pattern A.*",
            BabyNameProject.resolveRunTitle(null, fallback)
        )
        assertEquals(
            "Female · France and Ireland · Pattern A.*",
            BabyNameProject.resolveRunTitle("  ", fallback)
        )
        assertEquals(
            "French favorites",
            BabyNameProject.resolveRunTitle(" French favorites ", fallback)
        )
        assertEquals(
            "All genders · Any origin",
            BabyNameProject.formatRunTitle(
                genderLabel = "All genders",
                originLabels = emptyList(),
                originsLogic = BabyNameProject.OriginsLogic.OR,
                anyOriginLabel = "Any origin",
                andLabel = "and",
                orLabel = "or",
                pattern = ".*",
                patternLabelFormat = "Pattern %s"
            )
        )
        assertEquals(
            "Female · France or Ireland",
            BabyNameProject.formatRunTitle(
                genderLabel = "Female",
                originLabels = listOf("France", "Ireland"),
                originsLogic = BabyNameProject.OriginsLogic.OR,
                anyOriginLabel = "Any origin",
                andLabel = "and",
                orLabel = "or",
                pattern = ".*",
                patternLabelFormat = "Pattern %s"
            )
        )
        assertEquals(
            "Male + neutral names · Any origin",
            BabyNameProject.formatRunTitle(
                genderLabel = "Male",
                originLabels = emptyList(),
                originsLogic = BabyNameProject.OriginsLogic.OR,
                anyOriginLabel = "Any origin",
                andLabel = "and",
                orLabel = "or",
                pattern = ".*",
                patternLabelFormat = "Pattern %s",
                includeNeutralNames = true
            )
        )
    }

    @Test
    fun clonedProjectKeepsItsFriendlyTitle() {
        val project = BabyNameProject()
        project.title = "French favorites"
        project.includeNeutralNames = true

        val cloned = project.cloneProject()
        assertEquals(project.title, cloned.title)
        assertTrue(cloned.includeNeutralNames)
    }

    @Test
    fun topNamesAreOrderedByScoreAndLimitedToTen() {
        val project = BabyNameProject()
        for (nameId in 0..11) {
            project.scores[nameId] = nameId.toFloat()
        }

        assertEquals((11 downTo 2).toList(), project.getTop10())
    }

    @Test
    fun serializedProjectRoundTripPreservesSavedRunState() {
        val project = BabyNameProject()
        project.title = "French favorites"
        project.includeNeutralNames = true
        project.genderSelection = BabyNameProject.GenderSelection.FEMALE
        project.originsSelection.addAll(listOf("France", "Ireland"))
        project.originsSelectionLogic = BabyNameProject.OriginsLogic.AND
        project.pattern = Pattern.compile("A.*")
        project.scores[2] = 4.5f
        project.reactions[2] = Reaction.MAYBE
        project.nexts = listOf(2, 4, 6)
        project.nextsIndex = 1
        project.removedNames[8] = RemovedName(3.5f, 2)
        project.removedNames[9] = RemovedName(null, 0, Reaction.PASS)

        val bytes = ByteArrayOutputStream().use { output ->
            ObjectOutputStream(output).use { it.writeObject(project) }
            output.toByteArray()
        }
        val restored = ObjectInputStream(ByteArrayInputStream(bytes)).use {
            it.readObject() as BabyNameProject
        }

        assertEquals(project.iD, restored.iD)
        assertEquals(project.title, restored.title)
        assertTrue(restored.includeNeutralNames)
        assertEquals(project.genderSelection, restored.genderSelection)
        assertEquals(project.originsSelection, restored.originsSelection)
        assertEquals(project.originsSelectionLogic, restored.originsSelectionLogic)
        assertEquals(project.pattern.toString(), restored.pattern.toString())
        assertEquals(project.scores, restored.scores)
        assertEquals(project.reactions, restored.reactions)
        assertEquals(project.nexts, restored.nexts)
        assertEquals(project.nextsIndex, restored.nextsIndex)
        assertEquals(BabyNameProject.CURRENT_NAME_ID_LAYOUT_VERSION, restored.nameIdLayoutVersion)
        assertEquals(project.removedNames, restored.removedNames)
    }

    @Test
    fun legacySerializedProjectDefaultsNeutralAdditionToFalse() {
        val encodedFixture = checkNotNull(javaClass.getResourceAsStream("/legacy-project.b64"))
            .bufferedReader()
            .use { it.readText().trim() }
        val legacyBytes = Base64.getDecoder().decode(encodedFixture)
        val restored = ObjectInputStream(ByteArrayInputStream(legacyBytes)).use {
            it.readObject() as BabyNameProject
        }

        assertEquals("legacy-id", restored.iD)
        assertEquals(BabyNameProject.GenderSelection.MALE, restored.genderSelection)
        assertFalse(restored.includeNeutralNames)
        assertEquals(0, restored.nameIdLayoutVersion)
        assertTrue(restored.removedNames.isEmpty())
        assertTrue(restored.reactions.isEmpty())
        restored.removedNames[1] = RemovedName(2f, 0)
        assertEquals(2f, restored.removedNames[1]?.score)
    }

    @Test
    fun removingAndRestoringNamesPreservesRatingsAndAvoidsDuplicates() {
        val active = mutableListOf(1, 2, 3)
        val scores = hashMapOf(2 to 4.5f)
        val removed = hashMapOf<Int, RemovedName>()
        val state = ReviewRemovalState(active, scores, removed)

        assertTrue(state.remove(2))
        assertTrue(state.remove(3))
        assertFalse(state.remove(2))
        assertEquals(listOf(1), active)
        assertTrue(scores.isEmpty())
        assertEquals(RemovedName(4.5f, 1), removed[2])
        assertTrue(state.restore(2))
        assertFalse(state.restore(2))
        assertTrue(state.restore(3))
        assertEquals(listOf(1, 3, 2), active)
        assertEquals(mapOf(2 to 4.5f), scores)
        assertTrue(removed.isEmpty())
    }

    @Test
    fun restoringAlreadyActiveNameDoesNotDuplicateOrOverwriteScore() {
        val active = mutableListOf(2)
        val scores = hashMapOf(2 to 1f)
        val removed = hashMapOf(2 to RemovedName(5f, 0))
        assertFalse(ReviewRemovalState(active, scores, removed).restore(2))
        assertEquals(listOf(2), active)
        assertEquals(1f, scores[2])
    }

    @Test
    fun bulkRemovalRetainsEachRatingAndOriginalPosition() {
        val active = mutableListOf(1, 2, 3, 4)
        val scores = hashMapOf(2 to 4f, 4 to 1f)
        val removed = hashMapOf<Int, RemovedName>()
        val state = ReviewRemovalState(active, scores, removed)
        state.removeAll(setOf(2, 3, 4))

        assertEquals(listOf(1), active)
        assertEquals(RemovedName(4f, 1), removed[2])
        assertEquals(RemovedName(null, 2), removed[3])
        assertEquals(RemovedName(1f, 3), removed[4])
        assertTrue(state.restore(2))
        assertTrue(state.restore(3))
        assertTrue(state.restore(4))
        assertEquals(listOf(1, 2, 3, 4), active)
        assertEquals(mapOf(2 to 4f, 4 to 1f), scores)
    }

    @Test
    fun lastRemovedNameCanBeRestoredAfterSerialization() {
        val project = BabyNameProject()
        val active = mutableListOf(4)
        val scores = hashMapOf(4 to 3.5f)
        val state = ReviewRemovalState(active, scores, project.removedNames)
        assertTrue(state.remove(4))
        project.nexts = active.toList()
        project.scores = scores

        val bytes = ByteArrayOutputStream().use { output ->
            ObjectOutputStream(output).use { it.writeObject(project) }
            output.toByteArray()
        }
        val loaded = ObjectInputStream(ByteArrayInputStream(bytes)).use {
            it.readObject() as BabyNameProject
        }
        val restoredActive = loaded.nexts.toMutableList()
        assertTrue(ReviewRemovalState(restoredActive, loaded.scores, loaded.removedNames).restore(4))
        assertEquals(listOf(4), restoredActive)
        assertEquals(3.5f, loaded.scores[4])
        assertTrue(loaded.removedNames.isEmpty())
    }

    @Test
    fun cloneRemapAndResetPreserveRestoreStateCorrectly() {
        val project = BabyNameProject()
        project.nexts = listOf(1)
        project.scores[1] = 2f
        project.removedNames[2] = RemovedName(4f, 1)
        project.removedNames[3] = RemovedName(null, 0)
        val clone = project.cloneProject()
        clone.removedNames.remove(2)
        assertTrue(project.removedNames.containsKey(2))

        project.updateIDs(hashMapOf(1 to 10, 2 to 20, 3 to -1))
        assertEquals(mapOf(20 to RemovedName(4f, 1)), project.removedNames)
        project.resetScores()
        assertTrue(project.scores.isEmpty())
        assertEquals(RemovedName(null, 1), project.removedNames[20])
    }

    @Test
    fun reactionRankingAndResetDoNotAlterStars() {
        val project = BabyNameProject()
        project.scores.putAll(mapOf(1 to 5f, 2 to 3f))
        project.reactions.putAll(mapOf(1 to Reaction.PASS, 2 to Reaction.MAYBE, 3 to Reaction.LOVE))
        project.removedNames[4] = RemovedName(4f, 0, Reaction.LOVE)

        assertEquals(listOf(3, 2), project.getTop10(ReviewJudgmentMode.REACTIONS))
        assertEquals(listOf(1, 2), project.getTop10(ReviewJudgmentMode.STARS))
        project.resetReactions()
        assertEquals(mapOf(1 to 5f, 2 to 3f), project.scores)
        assertEquals(RemovedName(4f, 0), project.removedNames[4])
    }

    @Test
    fun removingAndRestoringKeepsBothJudgments() {
        val names = mutableListOf(1)
        val scores = hashMapOf(1 to 4f)
        val reactions = hashMapOf(1 to Reaction.PASS)
        val removed = hashMapOf<Int, RemovedName>()
        val state = ReviewRemovalState(names, scores, removed, reactions)
        assertTrue(state.remove(1))
        assertTrue(scores.isEmpty())
        assertTrue(reactions.isEmpty())
        assertTrue(state.restore(1))
        assertEquals(4f, scores[1])
        assertEquals(Reaction.PASS, reactions[1])
    }

    @Test
    fun clonedAndRemappedReactionsRemainIndependent() {
        val project = BabyNameProject()
        project.nexts = listOf(1, 2)
        project.scores.putAll(mapOf(1 to 2f, 2 to 4f))
        project.reactions.putAll(mapOf(1 to Reaction.LOVE, 2 to Reaction.MAYBE))
        val clone = project.cloneProject()
        clone.reactions.remove(1)
        assertEquals(Reaction.LOVE, project.reactions[1])
        project.updateIDs(hashMapOf(1 to 7))
        assertEquals(mapOf(7 to Reaction.LOVE, 2 to Reaction.MAYBE), project.reactions)
        assertEquals(mapOf(7 to 2f, 2 to 4f), project.scores)
    }

    @Test
    fun initialModeDistinguishesExistingDataFromNewInstall() {
        assertEquals(ReviewJudgmentMode.STARS, initialJudgmentMode(true))
        assertEquals(ReviewJudgmentMode.REACTIONS, initialJudgmentMode(false))
        assertEquals(ReviewJudgmentMode.STARS, savedJudgmentMode(null))
        assertEquals(ReviewJudgmentMode.REACTIONS, savedJudgmentMode("REACTIONS"))
        assertEquals(ReviewJudgmentMode.STARS, savedJudgmentMode("STARS"))
        assertEquals("run.baby", projectFileName("run.baby.bak"))
        assertEquals("run.baby", projectFileName("run.baby"))
        assertEquals(null, projectFileName("settings.json"))
    }

    @Test
    fun editingAndSavingAReviewPreservesBothModes() {
        val project = BabyNameProject()
        project.nexts = listOf(1, 2)
        project.scores[1] = 4f
        project.reactions[1] = Reaction.MAYBE
        val edited = project.cloneProject()
        updateProjectCandidates(edited, listOf(2, 3), true, project.nexts, project.scores)
        applyEditedProject(project, edited)
        assertEquals(4f, project.scores[1])
        assertEquals(Reaction.MAYBE, project.reactions[1])

        saveFlipReview(project, listOf(1, 2), project.scores, 0, project.removedNames, project.reactions)
        saveScrollReview(project, listOf(1, 2), project.scores, project.removedNames, project.reactions)
        assertEquals(4f, project.scores[1])
        assertEquals(Reaction.MAYBE, project.reactions[1])
    }

    @Test
    fun serializedProjectKeepsItsLegacyVersionIdentifier() {
        assertEquals(
            -8303271013051883667L,
            ObjectStreamClass.lookup(BabyNameProject::class.java).serialVersionUID
        )
    }

    private fun name(name: String, vararg origins: Origin): BabyName {
        return BabyName(0, name, arrayOf(*origins))
    }

    private fun origin(name: String, gender: Gender): Origin {
        return Origin(name, gender, null)
    }
}
