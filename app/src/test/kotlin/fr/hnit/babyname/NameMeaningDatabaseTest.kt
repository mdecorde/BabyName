/*
* Copyright (C) 2025 Baby Name Developers
* SPDX-License-Identifier: GPL-3.0-or-later
*/

package fr.hnit.babyname

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NameMeaningDatabaseTest {
    @Test
    fun canonicalNameTakesPrecedenceOverAliasAndVariant() {
        val database = NameMeaningDatabase(
            records = listOf(
                NameMeaningRecord("Ann", "Direct meaning", emptyList()),
                NameMeaningRecord("Anna", "Alias meaning", listOf("Ann"))
            ),
            variants = listOf(NameMeaningVariant("Ann", "Anna"))
        )

        val match = requireNotNull(database.find(" ANN "))

        assertEquals(NameMeaningMatchType.DIRECT, match.matchType)
        assertEquals("Direct meaning", match.meaning)
    }

    @Test
    fun uniqueAliasReturnsItsMeaning() {
        val database = NameMeaningDatabase(
            records = listOf(NameMeaningRecord("Elizabeth", "Promise of God", listOf("Liz")))
        )

        val match = requireNotNull(database.find("liz"))

        assertEquals(NameMeaningMatchType.ALIAS, match.matchType)
        assertEquals("Elizabeth", match.sourceName)
    }

    @Test
    fun ambiguousAliasDoesNotFallBackToVariant() {
        val database = NameMeaningDatabase(
            records = listOf(
                NameMeaningRecord("Samuel", "Meaning one", listOf("Sam")),
                NameMeaningRecord("Samantha", "Meaning two", listOf("Sam"))
            ),
            variants = listOf(NameMeaningVariant("Sam", "Samuel"))
        )

        assertNull(database.find("sam"))
    }

    @Test
    fun uniqueVariantIsMarkedAsRelated() {
        val database = NameMeaningDatabase(
            records = listOf(NameMeaningRecord("Alexander", "Defender", emptyList())),
            variants = listOf(NameMeaningVariant("Sasha", "Alexander"))
        )

        val match = requireNotNull(database.find("SASHA"))

        assertEquals(NameMeaningMatchType.VARIANT, match.matchType)
        assertEquals("Alexander", match.sourceName)
        assertEquals("Defender", match.meaning)
    }

    @Test
    fun ambiguousVariantDoesNotShowAMeaning() {
        val database = NameMeaningDatabase(
            records = listOf(
                NameMeaningRecord("Alexander", "Meaning one", emptyList()),
                NameMeaningRecord("Alexis", "Meaning two", emptyList())
            ),
            variants = listOf(
                NameMeaningVariant("Alex", "Alexander"),
                NameMeaningVariant("Alex", "Alexis")
            )
        )

        assertNull(database.find("Alex"))
    }

    @Test
    fun missingOrBlankNameHasNoMeaning() {
        val database = NameMeaningDatabase(
            records = listOf(NameMeaningRecord("Alexander", "Defender", emptyList()))
        )

        assertNull(database.find("Unknown"))
        assertNull(database.find("   "))
    }
}
