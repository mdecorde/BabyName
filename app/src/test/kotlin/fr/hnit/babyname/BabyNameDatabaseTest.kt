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
}
