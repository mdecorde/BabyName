/*
* Copyright (C) 2025 Baby Name Developers
* SPDX-License-Identifier: GPL-3.0-or-later
*/

package fr.hnit.babyname

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class WindowInsetsLayoutTest {
    @Test
    fun systemInsetsAreAppliedAtScreenRootsInsteadOfGlobally() {
        val appDirectory = findAppDirectory()
        val styles = parseXml(File(appDirectory, "src/main/res/values/styles.xml"))
        val appTheme = (0 until styles.getElementsByTagName("style").length)
            .map { styles.getElementsByTagName("style").item(it) as Element }
            .single { it.getAttribute("name") == "AppTheme" }
        val appThemeItems = (0 until appTheme.getElementsByTagName("item").length)
            .map { appTheme.getElementsByTagName("item").item(it) as Element }

        assertFalse(
            appThemeItems.any {
                it.getAttribute("name") in setOf(
                    "android:fitsSystemWindows",
                    "android:windowTranslucentStatus",
                    "android:windowTranslucentNavigation"
                )
            }
        )

        val viewLayouts = listOf("activity_about.xml")
        for (layout in viewLayouts) {
            val root = parseXml(File(appDirectory, "src/main/res/layout/$layout")).documentElement
            assertEquals(
                "$layout root should fit system insets",
                "true",
                root.getAttributeNS(ANDROID_NAMESPACE, "fitsSystemWindows")
            )
            assertEquals(
                "$layout root should fill the available width",
                "match_parent",
                root.getAttributeNS(ANDROID_NAMESPACE, "layout_width")
            )
            assertEquals(
                "$layout root should fill the available height",
                "match_parent",
                root.getAttributeNS(ANDROID_NAMESPACE, "layout_height")
            )
        }

        val edgeToEdgeActivities = listOf(
            "AboutActivity.kt",
            "DatabaseActivity.kt",
            "FlipSearchActivity.kt",
            "MainActivity.kt",
            "ScrollSearchActivity.kt",
            "SettingsActivity.kt",
            "TopNamesActivity.kt"
        )
        for (activity in edgeToEdgeActivities) {
            val source = File(
                appDirectory,
                "src/main/kotlin/fr/hnit/babyname/$activity"
            ).readText()
            assertTrue(
                "$activity should enable edge-to-edge rendering",
                source.contains("enableEdgeToEdge()")
            )
        }
    }

    private fun findAppDirectory(): File =
        listOf(File("app"), File("."))
            .firstOrNull { File(it, "src/main/res/values/styles.xml").isFile }
            ?: error("Could not locate app/src/main/res/values/styles.xml")

    private fun parseXml(file: File) =
        DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
        }.newDocumentBuilder().parse(file)

    private companion object {
        const val ANDROID_NAMESPACE = "http://schemas.android.com/apk/res/android"
    }
}
