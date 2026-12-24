/*
* Copyright (C) 2025 Baby Name Developers
* SPDX-License-Identifier: GPL-3.0-or-later
*/

package fr.hnit.babyname

import org.junit.Assert.assertEquals
import org.junit.Test

class TopNamesPresentationTest {
    @Test
    fun copyTextKeepsTheExistingNameAndScoreFormat() {
        val result = formatTopNames(
            listOf(
                TopNameRow(name = "Amina", origins = "Arabia/Persia", score = 4f),
                TopNameRow(name = "Noor", origins = "Arabia/Persia", score = 7f)
            ),
            emptyMessage = "No names rated"
        )

        assertEquals("Amina: 4.0\nNoor: 7.0\n", result)
    }

    @Test
    fun emptyTopNamesUseTheExistingEmptyMessage() {
        assertEquals(
            "No names rated",
            formatTopNames(emptyList(), emptyMessage = "No names rated")
        )
    }

    @Test
    fun reactionCopyUsesLocalizedLabelsRatherThanScores() {
        val names = listOf(TopNameRow("Amina", "", 0f, Reaction.LOVE))
        assertEquals("Amina: J’adore\n", formatTopNames(names, "Empty") { "J’adore" })
    }
}
