/*
* Copyright (C) 2025 Baby Name Developers
* SPDX-License-Identifier: GPL-3.0-or-later
*/

package fr.hnit.babyname

import java.net.URLEncoder

internal fun wiktionarySearchUrl(name: String): String =
    "https://en.wiktionary.org/w/index.php?search=${URLEncoder.encode(name, "UTF-8")}"
