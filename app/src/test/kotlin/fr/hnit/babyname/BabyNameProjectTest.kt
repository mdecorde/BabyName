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
        val previousScores = hashMapOf(4 to 3.5f, 5 to 2.0f)

        updateProjectCandidates(
            project,
            matchingNameIds = listOf(1, 2, 4),
            keepExistingNames = true,
            existingNexts = listOf(2, 3),
            existingScores = previousScores
        )

        assertEquals(setOf(1, 2, 3, 4, 5), project.nexts.toSet())
        assertEquals(previousScores, project.scores)
        assertEquals(-1, project.nextsIndex)
        assertTrue(project.needSaving)
    }

    @Test
    fun updatingCandidatesRebuildsListAndClearsRatingsWhenNotRequested() {
        val project = BabyNameProject()
        project.nextsIndex = 2
        project.scores[9] = 4.0f

        updateProjectCandidates(
            project,
            matchingNameIds = listOf(1, 2, 2),
            keepExistingNames = false,
            existingNexts = listOf(3, 4),
            existingScores = mapOf(9 to 4.0f)
        )

        assertEquals(setOf(1, 2), project.nexts.toSet())
        assertTrue(project.scores.isEmpty())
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
        project.nexts = listOf(2, 4, 6)
        project.nextsIndex = 1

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
        assertEquals(project.nexts, restored.nexts)
        assertEquals(project.nextsIndex, restored.nextsIndex)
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
