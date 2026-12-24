/*
* Copyright (C) 2025 Baby Name Developers
* SPDX-License-Identifier: GPL-3.0-or-later
*/

package fr.hnit.babyname

import org.junit.Assert.assertEquals
import org.junit.Test
import java.net.URI
import java.net.URLDecoder

class WiktionarySearchTest {
    @Test
    fun searchUrlEncodesTheEntireNameAsOneQueryParameter() {
        val name = "Élodie + 李 & Jean"
        val uri = URI(wiktionarySearchUrl(name))

        assertEquals("https", uri.scheme)
        assertEquals("en.wiktionary.org", uri.host)
        assertEquals("/w/index.php", uri.path)
        assertEquals(1, uri.rawQuery.split("&").size)
        assertEquals(name, URLDecoder.decode(uri.rawQuery.removePrefix("search="), "UTF-8"))
    }
}
