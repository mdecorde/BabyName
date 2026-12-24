/*
* Copyright (C) 2025 Baby Name Developers
* SPDX-License-Identifier: GPL-3.0-or-later
*/

package fr.hnit.babyname

import org.junit.Assert.assertEquals
import org.junit.Test

class BabyNameDatabaseTest {
    @Test
    fun deserializeNamesSkipsBlankLinesInCrLfDatabase() {
        val names = BabyNameDatabase.deserializeNames(
            "Alice;France:F;\r\n\r\n# source note\r\nBob;Ireland:M;\r\n"
        )

        assertEquals(listOf("Alice", "Bob"), names.map { it.name })
    }

    @Test
    fun customNamesRemainAfterDatabaseEntriesOnReload() {
        val database = BabyNameDatabase()
        val customNames = BabyNameDatabase::class.java.getDeclaredField("customNames")
        customNames.isAccessible = true
        customNames.set(database, listOf("Zoë", "Ari"))
        database.setNames(BabyNameDatabase.deserializeNames("Bob;Ireland:M;\nAlice;France:F;\n"))

        assertEquals(listOf("Alice", "Bob", "Zoë", "Ari"), database.namesInIdOrder())
        assertEquals(listOf("Alice", "Zoë", "Ari", "Bob"), database.legacyReloadNames)
    }

    @Test
    fun customNameAlsoInDatabaseIsNotDuplicatedOnReload() {
        val database = BabyNameDatabase()
        val customNames = BabyNameDatabase::class.java.getDeclaredField("customNames")
        customNames.isAccessible = true
        customNames.set(database, listOf("Charlie"))
        database.setNames(BabyNameDatabase.deserializeNames("Alice;France:F;\nBob;Ireland:M;\nCharlie;France:M;\n"))

        assertEquals(listOf("Alice", "Bob", "Charlie"), database.namesInIdOrder())
        assertEquals(listOf("Alice", "Charlie", "Bob", "Charlie"), database.legacyReloadNames)
    }
}
